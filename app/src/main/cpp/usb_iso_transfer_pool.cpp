// ─────────────────────────────────────────────────────────────────────────────
// usb_iso_transfer_pool.cpp
//
// RAII pool of pre-allocated libusb isochronous OUT transfer descriptors.
//
// See usb_iso_transfer_pool.h for design rationale, microframe arithmetic,
// pool sizing, memory alignment, and thread-safety contract.
// ─────────────────────────────────────────────────────────────────────────────

#include "usb_iso_transfer_pool.h"
#include "spsc_ring_buffer.h"
#include "usb_timing_history.h"

#include <algorithm>   // std::min — used in underrun partial-fill path
#include <android/log.h>
#include <cerrno>
#include <chrono>      // steady_clock — DSD stall observation window timing
#include <cstdlib>     // posix_memalign, free
#include <sys/ioctl.h>
#include <linux/usbdevice_fs.h>
#include <linux/usb/ch9.h>
#include <cstring>     // memset, strerror
#include <new>         // bad_alloc, nothrow
#include <sstream>     // std::ostringstream

#include "libusb/libusb.h"

// ─── Logging macros ───────────────────────────────────────────────────────────

static constexpr const char *POOL_TAG = "IsoTransferPool";

#define PLOGD(...) __android_log_print(ANDROID_LOG_DEBUG, POOL_TAG, __VA_ARGS__)
#define PLOGI(...) __android_log_print(ANDROID_LOG_INFO,  POOL_TAG, __VA_ARGS__)
#define PLOGW(...) __android_log_print(ANDROID_LOG_WARN,  POOL_TAG, __VA_ARGS__)
#define PLOGE(...) __android_log_print(ANDROID_LOG_ERROR, POOL_TAG, __VA_ARGS__)

// ─────────────────────────────────────────────────────────────────────────────
// Compile-time and run-time constants
// ─────────────────────────────────────────────────────────────────────────────

// Resolve the exact active alternate. Endpoint addresses are reused between
// alternates, including Native DSD and DoP with different capacities.
static bool resolve_transport(libusb_device_handle *handle, IsoTransferPoolConfig &cfg) {
    auto *device = libusb_get_device(handle);
    if (!device) return false;
    int speed = libusb_get_device_speed(device);
    if (speed == LIBUSB_SPEED_UNKNOWN && cfg.device_fd >= 0) {
        // Wrapped Android descriptors may lack sysfs speed metadata.
        const int bus = ioctl(cfg.device_fd, USBDEVFS_GET_SPEED);
        if (bus == USB_SPEED_FULL) speed = LIBUSB_SPEED_FULL;
        if (bus >= USB_SPEED_HIGH && bus != USB_SPEED_WIRELESS) speed = LIBUSB_SPEED_HIGH;
    }
    if (speed < LIBUSB_SPEED_FULL) return false;
    cfg.high_speed = speed >= LIBUSB_SPEED_HIGH;
    cfg.feedback_endpoint = 0;
    cfg.feedback_bytes = 0;
    libusb_config_descriptor *raw = nullptr;
    if (libusb_get_active_config_descriptor(device, &raw) != LIBUSB_SUCCESS || !raw) return false;
    std::unique_ptr<libusb_config_descriptor, decltype(&libusb_free_config_descriptor)>
            config(raw, libusb_free_config_descriptor);
    for (unsigned i = 0; i < config->bNumInterfaces; ++i) {
        const auto &iface = config->interface[i];
        for (int a = 0; a < iface.num_altsetting; ++a) {
            const auto &alt = iface.altsetting[a];
            if (alt.bInterfaceNumber != cfg.interface_number ||
                alt.bAlternateSetting != cfg.alternate_setting) continue;
            const libusb_endpoint_descriptor *out = nullptr;
            const libusb_endpoint_descriptor *sync = nullptr;
            bool implicit = false;
            for (unsigned j = 0; j < alt.bNumEndpoints; ++j) {
                const auto &ep = alt.endpoint[j];
                if ((ep.bmAttributes & LIBUSB_TRANSFER_TYPE_MASK) != LIBUSB_TRANSFER_TYPE_ISOCHRONOUS)
                    continue;
                if (!(ep.bEndpointAddress & LIBUSB_ENDPOINT_IN)) {
                    if (ep.bEndpointAddress == cfg.endpoint_address) out = &ep;
                    continue;
                }
                const auto usage = (ep.bmAttributes & LIBUSB_ISO_USAGE_TYPE_MASK) >> 4;
                if (usage == LIBUSB_ISO_USAGE_TYPE_IMPLICIT) implicit = true;
                if (usage == LIBUSB_ISO_USAGE_TYPE_FEEDBACK) {
                    if (sync) return false;
                    sync = &ep;
                }
            }
            if (!out) return false;
            cfg.intervals_per_second = UsbPacketClock::intervals_per_second(
                    cfg.high_speed, out->bInterval);
            if (!cfg.intervals_per_second) return false;
            const auto scale = 8000U / cfg.intervals_per_second;
            if (cfg.packets_per_transfer % scale) return false;
            cfg.packets_per_transfer /= scale;
            const unsigned transactions = 1U + ((out->wMaxPacketSize >> 11U) & 3U);
            const unsigned payload = out->wMaxPacketSize & 0x7ffU;
            if (transactions > 3 || (!cfg.high_speed && transactions != 1) ||
                payload > (cfg.high_speed ? 1024U : 1023U)) return false;
            cfg.max_frames = payload * transactions / cfg.bytes_per_audio_frame;
            if (cfg.sample_rate_hz > cfg.max_frames * cfg.intervals_per_second) return false;
            if (((out->bmAttributes & LIBUSB_ISO_SYNC_TYPE_MASK) >> 2) == LIBUSB_ISO_SYNC_TYPE_ASYNC) {
                // Implicit sync requires a companion capture stream. Leave it to
                // the platform driver rather than interpreting audio as a clock.
                if (!sync && (implicit || out->bSynchAddress)) return false;
                if (sync) {
                    if (out->bSynchAddress && out->bSynchAddress != sync->bEndpointAddress)
                        return false;
                    const unsigned length = sync->wMaxPacketSize;
                    if (length != 4 && (cfg.high_speed || length != 3)) return false;
                    cfg.feedback_endpoint = sync->bEndpointAddress;
                    cfg.feedback_bytes = static_cast<uint8_t>(length);
                }
            }
            return true;
        }
    }
    return false;
}

// Only the OUT completion path starts reads. The IN callback never resubmits,
// so draining OUT before checking feedback_pending closes the late-submit race.
void IsoTransferPool::poll_feedback() noexcept {
    if (!feedback_ || feedback_stopped_.load(std::memory_order_acquire)) return;
    intervals_without_feedback_ += cfg_.packets_per_transfer;
    if (intervals_without_feedback_ >= cfg_.intervals_per_second / 4U) {
        clock_.reset_feedback();
        set_timing_feedback(0, feedback_rejections_);
        intervals_without_feedback_ = 0;
    }
    if (feedback_pending()) return;
    if (libusb_submit_transfer(feedback_) != LIBUSB_SUCCESS) {
        set_timing_feedback(0, ++feedback_rejections_);
        return;
    }
    // IN completions cannot run until this OUT callback returns. Publish only
    // after submit and pair the two sequentially consistent operations with
    // stop_feedback: either the stopper observes the pending read, or this
    // thread observes the stop and cancels the just-submitted transfer.
    feedback_pending_.store(true, std::memory_order_seq_cst);
    if (feedback_stopped_.load(std::memory_order_seq_cst))
        (void)libusb_cancel_transfer(feedback_);
}

void IsoTransferPool::feedback_complete(libusb_transfer *transfer) noexcept {
    auto &pool = *static_cast<IsoTransferPool *>(transfer->user_data);
    const auto &packet = transfer->iso_packet_desc[0];
    if (!pool.feedback_stopped_.load(std::memory_order_acquire)) {
        if (transfer->status == LIBUSB_TRANSFER_COMPLETED &&
            packet.status == LIBUSB_TRANSFER_COMPLETED && packet.actual_length <= packet.length &&
            pool.clock_.feedback(transfer->buffer, packet.actual_length, pool.cfg_.high_speed)) {
            pool.intervals_without_feedback_ = 0;
            pool.set_timing_feedback(pool.clock_.rate_hz(), pool.feedback_rejections_);
        } else {
            pool.set_timing_feedback(0, ++pool.feedback_rejections_);
        }
    }
    pool.feedback_pending_.store(false, std::memory_order_release);
}

void IsoTransferPool::stop_feedback() noexcept {
    feedback_stopped_.store(true, std::memory_order_seq_cst);
    if (feedback_pending_.load(std::memory_order_seq_cst))
        (void)libusb_cancel_transfer(feedback_);
}

/// Payload buffer alignment in bytes.
/// 64 bytes matches the ARM64 L1 cache line size and is a conservative lower
/// bound for DMA alignment requirements on Android SoCs.
static constexpr std::size_t BUFFER_ALIGNMENT = 64U;

/// Isochronous transfer timeout value.
/// 0 = no timeout.  Real-time audio requires that the host never cancel a
/// transfer due to a timeout — missed deliveries appear as LIBUSB_TRANSFER_ERROR
/// in the callback, which Step 5 handles by resubmitting without stalling.
static constexpr unsigned int ISO_TRANSFER_TIMEOUT_MS = 0U;

// ─────────────────────────────────────────────────────────────────────────────
// Packet sizing is shared between initial submission and every refill.
static constexpr uint32_t kMaxBresPackets = 64U;
uint32_t IsoTransferPool::compute_next_transfer_lengths(
        uint32_t *packet_lengths_out) noexcept
{
    uint32_t total = 0;
    for (uint32_t p = 0; p < cfg_.packets_per_transfer; ++p) {
        const auto bytes = clock_.next_frames() * cfg_.bytes_per_audio_frame;
        packet_lengths_out[p] = bytes;
        total += bytes;
    }
    return total;
}

// ─────────────────────────────────────────────────────────────────────────────
// Production isochronous completion callback
// ─────────────────────────────────────────────────────────────────────────────
//
// DESIGN MANDATE: This function is the innermost hot loop of the entire audio
// driver. The standard 2 ms queue slots produce 500 OUT callbacks/s.
// At 384 kHz each carries twice as much data as at 192 kHz. Every microsecond
// spent here is a microsecond not available to the USB host controller's
// isochronous scheduler.
//
// Rules enforced in this function — any violation produces glitches or crashes:
//
//   ✅ Only lock-free atomics.  std::atomic<bool> store/load with explicit
//      memory_order.  No std::mutex, no spinlock, no OS futex.
//   ✅ memset() for buffer zero-fill — ARM64 NEON makes this ~1 ns/64 B.
//   ✅ libusb_submit_transfer() — safe from callback on threaded backend.
//      Android's libusb always uses the threaded (POSIX) backend.
//   ✅ Conditional __android_log_print ONLY on exceptional (non-hot) paths.
//      The COMPLETED branch emits zero log output.
//   ❌ NO heap allocation.  malloc/new/std::string are all forbidden.
//   ❌ NO printf / sprintf / std::to_string — all touch the heap internally.
//   ❌ NO blocking calls: no sleep, no mutex, no condition_variable::wait.
//   ❌ NO libusb_cancel_transfer() from inside the callback — it can deadlock
//      libusb's internal transfer list spinlock on some Android kernels.
//
// Transfer-level error triage:
//
//   Status               | Action        | Rationale
//   ─────────────────────┼───────────────┼────────────────────────────────────
//   COMPLETED            | walk + resubmit| Normal path — ~99.9% of callbacks
//   ERROR                | walk + resubmit| Transient CRC/babble; DAC PLL holds
//   TIMED_OUT            | walk + resubmit| Impossible (timeout=0), treat as transient
//   STALL                | shutdown       | Endpoint stalled, needs clear_halt
//   NO_DEVICE            | shutdown       | DAC physically removed
//   OVERFLOW             | shutdown       | Impossible for OUT, treat as fatal
//   CANCELLED            | drain only     | Ordered by teardown, never resubmit
//
// Consecutive-error guard:
//   Transient errors (ERROR, TIMED_OUT) increment slot->consecutive_errors.
//   COMPLETED resets it to 0.  At MAX_CONSECUTIVE_ERRORS the slot shuts down.
//   Without this guard a sustained bus fault would re-submit in a tight ~1 ms
//   loop consuming 100% of the libusb event thread.

/**
 * Triage result: tells the callback which action to take after status dispatch.
 */
enum class Triage : uint8_t {
    WalkAndResubmit,   ///< iterate packets, zero-fill buffer, call libusb_submit_transfer
    DrainOnly,         ///< clear in_flight, do not resubmit (CANCELLED path)
    Shutdown,          ///< set slot->shutdown, clear in_flight, do not resubmit
};

/**
 * Map a libusb_transfer_status to the Triage action.
 * Called once per callback; evaluated at compile time on O2/O3.
 */
static inline Triage triage_transfer_status(libusb_transfer_status s) noexcept {
    switch (s) {
        case LIBUSB_TRANSFER_COMPLETED:
        case LIBUSB_TRANSFER_ERROR:
        case LIBUSB_TRANSFER_TIMED_OUT:
            return Triage::WalkAndResubmit;

        case LIBUSB_TRANSFER_CANCELLED:
            return Triage::DrainOnly;

        case LIBUSB_TRANSFER_STALL:
        case LIBUSB_TRANSFER_NO_DEVICE:
        case LIBUSB_TRANSFER_OVERFLOW:
        default:
            return Triage::Shutdown;
    }
}

/**
 * Walk the iso_packet_desc[] array for a completed/error transfer.
 *
 * For each packet:
 *   • LIBUSB_TRANSFER_COMPLETED with actual_length == descriptor length → perfect.
 *   • LIBUSB_TRANSFER_COMPLETED with actual_length < descriptor length  → short
 *     packet. The descriptor already reflects the fractional-rate packet size.
 *   • Any error status on an individual packet → counted in error_packets.
 *
 * Returns the number of packets that reported an error status.
 * This value is used only for the consecutive-error counter; it is NOT logged
 * on the hot path.
 *
 * @param transfer     Completed transfer with populated iso_packet_desc[].
 * @param buf_end      One-past-the-end of the buffer (for bounds assertions).
 * @param timing       Counts packet-level bytes the controller did not report as delivered.
 * @return             Count of packets whose individual status != COMPLETED.
 */
static inline uint32_t walk_iso_packets(const libusb_transfer *transfer,
                                        const uint8_t         *buf_end,
                                        usb_timing::Completion &timing) noexcept
{
    uint32_t       error_packets = 0;
    const uint8_t *pkt_base      = transfer->buffer;

    for (int p = 0; p < transfer->num_iso_packets; ++p) {
        const libusb_iso_packet_descriptor &desc = transfer->iso_packet_desc[p];

        if (desc.status != LIBUSB_TRANSFER_COMPLETED) {
            ++error_packets;
            timing.wire_lost_bytes += desc.length;
        } else if (desc.actual_length < desc.length) {
            ++timing.short_packets;
            timing.wire_lost_bytes += desc.length - desc.actual_length;
        }

        // Advance past this packet's allocated slice.
        // pkt_base + desc.length must not exceed buf_end.
        // (Defensive: the pool guarantees continuous layout, but guard against
        // a malformed descriptor reported by a buggy USB host controller.)
        if (pkt_base + static_cast<ptrdiff_t>(desc.length) <= buf_end) {
            pkt_base += desc.length;
        }
    }

    return error_packets;
}

/**
 * iso_transfer_callback — production isochronous OUT completion handler.
 *
 * See usb_iso_transfer_pool.h for the full contract, threading rules, and
 * status dispatch table.
 *
 * @param transfer  Completed libusb_transfer.  transfer->user_data is
 *                  a non-null TransferSlot* set during pool construction.
 */
void iso_transfer_callback(libusb_transfer *transfer)
{
    // ── 0. Null-guard ─────────────────────────────────────────────────────────
    // user_data is set unconditionally during pool construction, so null here
    // means the transfer was submitted outside the pool — a programming error.
    if (__builtin_expect(transfer->user_data == nullptr, 0)) {
        // Cannot log slot index — use a minimal fixed string that avoids heap.
        __android_log_write(ANDROID_LOG_ERROR, POOL_TAG,
                            "iso_transfer_callback: null user_data");
        return;
    }

    auto *slot = static_cast<TransferSlot *>(transfer->user_data);
    auto *const history = slot->pool->timing_history_.get();
    usb_timing::Completion timing{history ? usb_timing::now_us() : 0};
    const auto finish_timing = [&](bool retiring, int64_t end_us) noexcept {
        if (!history) return;
        int64_t active_slots = -1;
        if (retiring || history->starts_bucket(timing.start_us)) {
            active_slots = 0;
            for (const auto &candidate : slot->pool->slots()) {
                if ((!retiring || &candidate != slot) &&
                    candidate.in_flight.load(std::memory_order_relaxed)) ++active_slots;
            }
        }
        history->record(timing, end_us, active_slots);
    };


    // ── 1. Shutdown guard ─────────────────────────────────────────────────────
    // The producer thread / teardown path sets slot->shutdown = true before
    // calling libusb_cancel_transfer().  CANCELLED callbacks will arrive here
    // after that.  For all statuses: if shutdown is already set, drain and exit.
    //
    // memory_order_acquire: pairs with the release store in the teardown path,
    // ensuring we see all memory writes the teardown thread made before setting
    // shutdown (e.g., the pool's destructor marking transfers as invalid).
    if (slot->shutdown.load(std::memory_order_acquire)) {
        // release: ensures the producer sees the cleared flag after we return.
        slot->in_flight.store(false, std::memory_order_release);
        return;
    }

    // ── 2. Transfer-level status triage ──────────────────────────────────────
    const Triage action = triage_transfer_status(transfer->status);

    if (action == Triage::DrainOnly) {
        // Planned cancellation during teardown — expected, not an error.
        // Log at INFO; this fires at most N times (pool_size) during shutdown.
        __android_log_print(ANDROID_LOG_INFO, POOL_TAG,
                            "slot[%u] CANCELLED", slot->index);
        slot->in_flight.store(false, std::memory_order_release);
        return;
    }

    if (action == Triage::Shutdown) {
        timing.transfer_error = true;
        timing.wire_lost_bytes = static_cast<uint32_t>(transfer->length);
        // Fatal condition: STALL, NO_DEVICE, or OVERFLOW.
        // Log at ERROR; fires at most once per slot before shutdown silences it.
        __android_log_print(ANDROID_LOG_ERROR, POOL_TAG,
                            "slot[%u] fatal status=%d — shutting down slot",
                            slot->index, static_cast<int>(transfer->status));

        // ── DSD stall observation window (Step 13) ────────────────────────────
        // If a LIBUSB_TRANSFER_STALL fires while the 200 ms Native DSD observation
        // window is armed, record it so the DsdPlaybackManager monitor thread can
        // trigger the DoP fallback.  The timing check is lock-free:
        //   • dsd_window_active_ is loaded with acquire, pairing with the release-
        //     store in begin_dsd_observation_window(), which guarantees
        //     dsd_window_start_ns_ is visible to this thread.
        //   • set_dsd_stall_in_window() uses release-store so the monitor's
        //     acquire-load sees all state that existed before the stall.
        if (transfer->status == LIBUSB_TRANSFER_STALL &&
            slot->pool->is_dsd_observation_active())
        {
            const int64_t now_ns =
                std::chrono::duration_cast<std::chrono::nanoseconds>(
                    std::chrono::steady_clock::now().time_since_epoch())
                .count();

            const int64_t elapsed_ns = now_ns - slot->pool->dsd_window_start_ns();

            if (elapsed_ns >= 0 &&
                elapsed_ns < IsoTransferPool::kDsdObservationWindowNs)
            {
                slot->pool->set_dsd_stall_in_window();
                __android_log_print(ANDROID_LOG_WARN, POOL_TAG,
                                    "slot[%u] STALL within DSD observation window "
                                    "(elapsed=%.1f ms) — fallback flag set",
                                    slot->index,
                                    static_cast<double>(elapsed_ns) / 1'000'000.0);
            }
        }

        // memory_order_release: teardown observer sees shutdown after in_flight.
        finish_timing(true, history ? usb_timing::now_us() : 0);
        slot->shutdown.store(true,  std::memory_order_release);
        slot->in_flight.store(false, std::memory_order_release);
        return;
    }

    // action == Triage::WalkAndResubmit for COMPLETED, ERROR, or TIMED_OUT.

    // ── 3. iso_packet_desc walk ───────────────────────────────────────────────
    // Walk every packet's individual status and accumulate per-packet errors.
    // On the hot path (all packets COMPLETED) this is a tight branch-free loop
    // that ARM64 executes in ~8 ns for 8 packets (one cache line of descriptors).
    //
    // buf_end is computed once to bound the packet-base advancement in
    // walk_iso_packets().
    const uint8_t *buf_end =
        transfer->buffer + static_cast<ptrdiff_t>(transfer->length);

    const uint32_t packet_errors = walk_iso_packets(transfer, buf_end, timing);
    timing.packet_errors = packet_errors;
    timing.transfer_error = transfer->status != LIBUSB_TRANSFER_COMPLETED;

    // ── 4. Consecutive error accounting ──────────────────────────────────────
    // COMPLETED with zero packet errors resets the counter (healthy stream).
    // Any non-zero error count or a transfer-level ERROR/TIMED_OUT increments it.
    //
    // This is executed ONLY on the event thread for this slot — no contention.
    if (transfer->status == LIBUSB_TRANSFER_COMPLETED && packet_errors == 0) {
        slot->consecutive_errors = 0;
    } else {
        ++slot->consecutive_errors;

        if (slot->consecutive_errors >= TransferSlot::MAX_CONSECUTIVE_ERRORS) {
            // Sustained bus fault — stop re-submitting to prevent a tight loop.
            // Log once; subsequent callbacks on this slot will hit the shutdown
            // guard at step 1 and return silently.
            __android_log_print(ANDROID_LOG_ERROR, POOL_TAG,
                                "slot[%u] %u consecutive errors — shutting down slot "
                                "(transfer status=%d  packet_errors=%u)",
                                slot->index,
                                slot->consecutive_errors,
                                static_cast<int>(transfer->status),
                                packet_errors);
            finish_timing(true, history ? usb_timing::now_us() : 0);
            slot->shutdown.store(true,  std::memory_order_release);
            slot->in_flight.store(false, std::memory_order_release);
            return;
        }
    }

    // Read the latest clock estimate before consuming exactly one transfer
    // of whole frames. Feedback changes only the next packet lengths.
    slot->pool->poll_feedback();
    uint32_t bres_pkt_lens[kMaxBresPackets];
    const uint32_t new_total =
        slot->pool->compute_next_transfer_lengths(bres_pkt_lens);

    // ── 6. Fill transfer buffer from ring buffer (or silence on underrun) ────
    //
    // ### Why transfer->length must never shrink
    //
    //   The DAC recovers its USB clock from the isochronous schedule's timing,
    //   not from the payload content.  Submitting a shorter transfer would create
    //   a gap in the 125 µs microframe grid, causing the DAC's PLL to lose lock
    //   and producing a loud click or endpoint STALL.  We always fill exactly
    //   `new_total` bytes — silence when live data is unavailable.
    //
    //   "Silence" is the pool's configured idle byte, NOT a hardcoded zero: a
    //   native DSD stream idles at 0x69, because zeros in a 1-bit stream are a
    //   full-scale negative DC rather than silence. See set_silence_byte().
    //
    // ### Normal path (ring has enough data)
    //
    //   ring->pop() performs at most two memcpy calls (one if no wrap-around)
    //   and a single release-store of read_idx_.  This is the hot path and
    //   executes in ~200 ns for a 1 536-byte 192 kHz transfer on ARM64 NEON.
    //
    // ### Underrun path (ring is partially or completely empty)
    //
    //   1. Pop as many bytes as are currently available (partial fill).
    //   2. Pad the remainder with the idle byte to keep the transfer length.
    //   3. Increment the underrun counter for out-of-band monitoring.

    // Reinterpret libusb's unsigned char* as uint8_t* for pop().
    // uint8_t is guaranteed to be unsigned char on all Android/ARM targets.
    auto *const buf8     = reinterpret_cast<uint8_t *>(transfer->buffer);
    const auto  required = static_cast<std::size_t>(new_total);  // Bresenham-exact

    SpscRingBuffer *const ring = slot->pool->ring_buffer();
    if (ring) ring->apply_pending_discard();

    // Idle pattern for every path below that has no audio to send. Relaxed load
    // is correct: the value is set once during bring-up while this pool has no
    // transfer in flight, so no happens-before with audio data is required.
    const int silence = static_cast<int>(slot->pool->silence_byte());

    if (__builtin_expect(ring != nullptr, 1)) {
        // ── Fast path: ring has a full transfer's worth of decoded audio ──────
        if (!ring->pop(buf8, required)) {
            // ── Underrun path ─────────────────────────────────────────────────
            // The ring could not satisfy a full `required`-byte pop.  Determine
            // how many bytes are actually available right now.
            //
            // Cap at `required`: ring->size() may return > required if the
            // producer pushed data between the failed pop() and this size() call.
            // Writing more than `required` bytes into the transfer buffer is a
            // memory safety violation; the cap makes the partial pop safe.
            const std::size_t partial = std::min(ring->size(), required);
            timing.silence_bytes = static_cast<uint32_t>(required - partial);

            if (partial > 0) {
                // Partial fill: copy available bytes to the front of the buffer.
                ring->pop(buf8, partial);
                // Pad the unfilled tail so the DAC receives a valid-length
                // transfer carrying silence for the missing samples.
                std::memset(buf8 + partial, silence, required - partial);
            } else {
                // Ring is completely empty — output a full silence frame.
                std::memset(buf8, silence, required);
            }

            // Signal the monitoring layer.  relaxed ordering is correct: this
            // counter has no happens-before relationship with audio data.
            slot->pool->increment_underrun_count();
        }
        // On successful pop(): buf8 holds exactly `required` bytes of
        // decoded PCM / DoP audio, DMA-ready for the USB host controller.
        if (history) timing.ring_bytes = static_cast<int64_t>(ring->size());
    } else {
        // Ring not yet attached (pre-playback or post-teardown state).
        // Output silence so the DAC clock keeps running cleanly.
        std::memset(buf8, silence, required);
    }

    // ── 7. Apply Bresenham packet lengths to the transfer descriptor ──────────
    //
    // Set each iso_packet_desc[k].length to the Bresenham-computed value and
    // update transfer->length to the new total.  Both must be consistent before
    // calling libusb_submit_transfer() — libusb uses transfer->length as the
    // total DMA size and each iso_packet_desc[k].length as the per-µframe budget.
    //
    // The negotiated whole-frame ceiling also bounds positive clock drift.
    transfer->length = static_cast<int>(new_total);
    for (int p = 0; p < transfer->num_iso_packets; ++p) {
        transfer->iso_packet_desc[p].length =
            bres_pkt_lens[static_cast<uint32_t>(p)];
    }

    // ── 8. Re-submit ─────────────────────────────────────────────────────────
    // libusb_submit_transfer() is safe to call from inside a callback on
    // libusb's threaded event backend (which Android always uses).  It appends
    // the transfer to the host controller's isochronous OUT schedule for the
    // next available microframe and returns immediately (non-blocking).
    //
    // The transfer is considered in-flight again from this point.  We do NOT
    // clear in_flight here; it remains true.
    const int64_t submit_start_us = history ? usb_timing::now_us() : 0;
    const int submit_ret = libusb_submit_transfer(transfer);
    const int64_t submit_end_us = history ? usb_timing::now_us() : 0;
    timing.submit_us = submit_end_us - submit_start_us;
    timing.submit_error = submit_ret != LIBUSB_SUCCESS;
    if (timing.submit_error) timing.submit_lost_bytes = new_total;
    finish_timing(timing.submit_error, submit_end_us);

    if (__builtin_expect(submit_ret != LIBUSB_SUCCESS, 0)) {
        // Submit failure here means the device was removed between the triage
        // check and the submit call (race window ~200 ns), or the libusb
        // context is being shut down.  Either way, shut down this slot.
        __android_log_print(ANDROID_LOG_ERROR, POOL_TAG,
                            "slot[%u] libusb_submit_transfer failed: %s (%d) — "
                            "shutting down slot",
                            slot->index,
                            libusb_error_name(submit_ret),
                            submit_ret);
        slot->shutdown.store(true,  std::memory_order_release);
        slot->in_flight.store(false, std::memory_order_release);
    }
    // On submit success: in_flight remains true (set by the producer at submit
    // time); the next callback invocation will clear it again.
}


// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool — private constructor
// ─────────────────────────────────────────────────────────────────────────────

IsoTransferPool::IsoTransferPool(const IsoTransferPoolConfig &cfg) noexcept
    : cfg_(cfg), clock_(cfg.sample_rate_hz, cfg.intervals_per_second, cfg.max_frames)
{
    bytes_per_uframe_ = cfg.max_frames * cfg.bytes_per_audio_frame;
    buffer_size_per_xfer_ = bytes_per_uframe_ * cfg_.packets_per_transfer;
}

// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool — factory
// ─────────────────────────────────────────────────────────────────────────────

std::unique_ptr<IsoTransferPool> IsoTransferPool::create(
        libusb_device_handle        *handle,
        const IsoTransferPoolConfig &requested,
        std::string                 *error_out)
{
    auto cfg = requested;
    auto fail = [&](const char *msg) -> std::unique_ptr<IsoTransferPool> {
        PLOGE("IsoTransferPool::create: %s", msg);
        if (error_out) *error_out = msg;
        return nullptr;
    };

    if (handle == nullptr)
        return fail("device handle is null");
    if (cfg.sample_rate_hz == 0)
        return fail("sample_rate_hz must be > 0");
    if (cfg.bytes_per_audio_frame == 0)
        return fail("bytes_per_audio_frame must be > 0");
    if (cfg.endpoint_address == 0)
        return fail("endpoint_address must be non-zero");
    if (cfg.pool_size == 0)
        return fail("pool_size must be > 0");
    if (!cfg.packets_per_transfer || cfg.packets_per_transfer > kMaxBresPackets)
        return fail("unsupported transfer duration");
    if (!resolve_transport(handle, cfg))
        return fail("unsupported ISO interval, sync endpoint or bandwidth");

    // ── Construct object (no allocation yet) ──────────────────────────────────
    // Use new(std::nothrow) so factory can return nullptr on OOM instead of
    // throwing across the JNI boundary.
    auto *raw = new (std::nothrow) IsoTransferPool(cfg);
    if (raw == nullptr)
        return fail("out of memory allocating IsoTransferPool");

    std::unique_ptr<IsoTransferPool> pool(raw);

    // ── Log the configuration summary ─────────────────────────────────────────
    PLOGI("IsoTransferPool::create: "
          "sampleRate=%u Hz  bytesPerFrame=%u  endpoint=0x%02X  "
          "poolSize=%u  packetsPerTransfer=%u  "
          "bytesPerUframe=%u  bufferPerTransfer=%u B  totalBuffer=%u B",
          cfg.sample_rate_hz,
          cfg.bytes_per_audio_frame,
          static_cast<unsigned int>(cfg.endpoint_address),
          cfg.pool_size,
          cfg.packets_per_transfer,
          pool->bytes_per_uframe_,
          pool->buffer_size_per_xfer_,
          pool->buffer_size_per_xfer_ * cfg.pool_size);

    PLOGI("USB clock: %u service intervals/s, feedback endpoint=0x%02x",
          cfg.intervals_per_second, cfg.feedback_endpoint);
    if (cfg.feedback_endpoint) {
        auto *feedback = pool->feedback_ = libusb_alloc_transfer(1);
        if (!feedback) return fail("feedback transfer allocation failed");
        libusb_fill_iso_transfer(feedback, handle, cfg.feedback_endpoint,
                pool->feedback_data_, cfg.feedback_bytes, 1, feedback_complete, pool.get(), 100);
        feedback->iso_packet_desc[0].length = cfg.feedback_bytes;
    }

    // ── Perform all fallible allocations ──────────────────────────────────────
    if (!pool->allocate(handle, error_out)) {
        // allocate() already called release_all() for partial cleanup.
        return nullptr;
    }
    try {
        pool->timing_history_ = std::make_shared<usb_timing::History>(
                cfg.sample_rate_hz, cfg.pool_size, cfg.packets_per_transfer, cfg.intervals_per_second);
    } catch (const std::bad_alloc &) {
        PLOGW("IsoTransferPool::create: USB timing diagnostics allocation failed");
    }

    PLOGI("IsoTransferPool::create: SUCCESS — %u transfer slots ready, "
          "all buffers idle-filled with 0x%02X",
          cfg.pool_size, static_cast<unsigned>(pool->silence_byte()));
    return pool;
}

// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool::allocate — all fallible resource acquisition
// ─────────────────────────────────────────────────────────────────────────────

bool IsoTransferPool::allocate(libusb_device_handle *handle, std::string *error_out)
{
    const uint32_t N = cfg_.pool_size;
    const int      P = static_cast<int>(cfg_.packets_per_transfer);

    // Pre-size the vectors to avoid partial-push_back state during the loop.
    // We reserve N capacity and default-construct the slot vector; transfer and
    // buffer vectors start empty and are grown one entry at a time so that
    // release_all() knows exactly how many valid entries exist.
    transfers_.reserve(N);
    buffers_.reserve(N);
    slots_.resize(N);   // default-initialised TransferSlot (pool=null, index=0)

    for (uint32_t i = 0; i < N; ++i) {

        // ── 1. Initialise the slot back-pointer ───────────────────────────────
        slots_[i].pool      = this;
        slots_[i].index     = i;
        slots_[i].in_flight = false;

        // ── 2. Allocate the aligned payload buffer ────────────────────────────
        //
        // posix_memalign() requirements:
        //   • alignment must be a power of two and a multiple of sizeof(void*).
        //   • BUFFER_ALIGNMENT = 64 satisfies both (64 is 2^6; ≥ sizeof(void*) on all targets).
        //   • Returns memory freeable with free().
        //   • Returns ENOMEM on allocation failure (not errno — the return value IS the error).
        //
        // We do NOT use new / aligned_alloc without the C11 _Alignas extension
        // because Android's NDK only guarantees posix_memalign universally.
        void *buf = nullptr;
        {
            const int pm_ret = posix_memalign(&buf,
                                              BUFFER_ALIGNMENT,
                                              static_cast<std::size_t>(buffer_size_per_xfer_));
            if (pm_ret != 0 || buf == nullptr) {
                std::ostringstream oss;
                oss << "posix_memalign failed for slot " << i
                    << " (size=" << buffer_size_per_xfer_
                    << " align=" << BUFFER_ALIGNMENT
                    << "): " << strerror(pm_ret);
                const std::string msg = oss.str();
                PLOGE("%s", msg.c_str());
                if (error_out) *error_out = msg;
                release_all();
                return false;
            }
            buffers_.push_back(buf);
        }

        // ── 3. Fill the entire buffer with the idle pattern (silence) ─────────
        //
        // For PCM audio, all-zeros is bit-perfect digital silence for all
        // common formats (S16LE, S24LE, S32LE, F32LE).
        //
        // For DoP (DSD-over-PCM) the silence pattern is also 0x00...0x00:
        // a DoP frame needs the DoP marker bytes (0x05 / 0xFA) in the MSBs of
        // each sample, but since we are not yet playing DSD, zeroing the buffer
        // is safe — Step 5 will overwrite with properly framed DoP data before
        // the first submission.
        //
        // For **native DSD** zero is NOT silence — it is a full-scale negative
        // DC in the 1-bit domain.  That case is handled by set_silence_byte(),
        // which the DSD bring-up calls before the first submission and which
        // rewrites these buffers to 0x69.  The default below stays correct for
        // every PCM and DoP session.
        //
        // Note: filling after posix_memalign is mandatory.  The allocator does
        // NOT clear the memory (unlike calloc), so uninitialised bytes could
        // contain arbitrary data from a previous allocation.  Sending random
        // bytes as audio would produce a loud pop through the DAC.
        memset(buf, silence_byte(), static_cast<std::size_t>(buffer_size_per_xfer_));

        PLOGD("  slot[%u]: buffer=%p size=%u B aligned=%zu B (idle-filled)",
              i, buf, buffer_size_per_xfer_,
              reinterpret_cast<uintptr_t>(buf) % BUFFER_ALIGNMENT == 0
                  ? BUFFER_ALIGNMENT : 0U);

        // ── 4. Allocate the libusb_transfer struct ────────────────────────────
        //
        // libusb_alloc_transfer(P) allocates a struct with room for P
        // iso_packet_desc[] entries in a flexible array at the end.
        // Memory layout (libusb internal):
        //   [ libusb_transfer fixed fields ][ iso_packet_desc[0..P-1] ]
        //
        // The struct is owned by us and freed with libusb_free_transfer().
        // Passing iso_packets=0 would make this a non-isochronous transfer;
        // P must match packets_per_transfer.
        libusb_transfer *xfr = libusb_alloc_transfer(P);
        if (xfr == nullptr) {
            std::ostringstream oss;
            oss << "libusb_alloc_transfer(" << P << ") returned null for slot " << i
                << " — out of memory";
            const std::string msg = oss.str();
            PLOGE("%s", msg.c_str());
            if (error_out) *error_out = msg;
            // buffers_[i] was just pushed; release_all() will free it along with
            // all previously allocated transfers and buffers.
            release_all();
            return false;
        }
        transfers_.push_back(xfr);

        // ── 5. Configure the transfer via libusb_fill_iso_transfer ────────────
        //
        // libusb_fill_iso_transfer() populates:
        //   • dev_handle   → the open device handle (used internally by libusb)
        //   • endpoint     → isochronous OUT endpoint address from Step 2
        //   • buffer       → our aligned zero-filled payload buffer
        //   • length       → total transfer length (P × bytes_per_uframe)
        //   • num_iso_packets → P
        //   • callback     → iso_transfer_callback (production Step 5 implementation)
        //   • user_data    → &slots_[i]  (pool back-pointer + slot index)
        //   • timeout      → 0 (no timeout — mandatory for real-time audio)
        //
        // It does NOT set the individual iso_packet_desc[].length values —
        // that requires a separate libusb_set_iso_packet_lengths() call.
        libusb_fill_iso_transfer(
            xfr,
            handle,
            cfg_.endpoint_address,
            static_cast<unsigned char *>(buf),
            static_cast<int>(buffer_size_per_xfer_),  // total length = P × bytes_per_uframe
            P,
            iso_transfer_callback,                    // production completion handler
            &slots_[i],                               // non-null user_data
            ISO_TRANSFER_TIMEOUT_MS);

        // ── 6. Compute initial Bresenham per-packet lengths ───────────────────
        //
        // Unlike libusb_set_iso_packet_lengths() which assigns the same ceiling
        // value to every packet, the Bresenham accumulator assigns floor/ceil
        // values that average to the exact nominal sample rate.  This ensures the
        // VERY FIRST batch of transfers already has the correct per-µframe sizing,
        // so there is no "ceiling burst" at the start of playback.
        //
        // The buffer was allocated for buffer_size_per_xfer_ bytes (ceiling × P),
        // which is always ≥ Bresenham total, so no overflow can occur.
        {
            uint32_t pkt_lens[kMaxBresPackets];
            const uint32_t bres_total = compute_next_transfer_lengths(pkt_lens);

            // Override transfer->length with Bresenham total (libusb_fill_iso_transfer
            // set it to buffer_size_per_xfer_; we replace it now).
            xfr->length = static_cast<int>(bres_total);

            // Set individual per-packet descriptor lengths.
            for (int p = 0; p < P; ++p) {
                xfr->iso_packet_desc[p].length =
                    pkt_lens[static_cast<uint32_t>(p)];
            }

            PLOGD("  slot[%u]: Bresenham initial total=%u B  "
                  "(ceiling=%u B, saved %d B/transfer)",
                  i, bres_total, buffer_size_per_xfer_,
                  static_cast<int>(buffer_size_per_xfer_) - static_cast<int>(bres_total));
        }

        // ── 7. Transfer flags ─────────────────────────────────────────────────
        //
        // LIBUSB_TRANSFER_FREE_BUFFER is intentionally NOT set.
        // The pool owns `buf` (allocated with posix_memalign) and must call
        // free(buf) explicitly in release_all().  Letting libusb free it would
        // call free() a second time in release_all(), causing a heap-use-after-free.
        //
        // LIBUSB_TRANSFER_FREE_TRANSFER is also NOT set.
        // libusb_free_transfer() is called explicitly in release_all().
        xfr->flags = 0;

        PLOGD("  slot[%u]: transfer=%p  ep=0x%02X  packets=%d  "
              "totalLen=%d B  bufCap=%u B  timeout=%u  callback=%p",
              i,
              static_cast<void *>(xfr),
              static_cast<unsigned int>(xfr->endpoint),
              xfr->num_iso_packets,
              xfr->length,
              buffer_size_per_xfer_,
              xfr->timeout,
              reinterpret_cast<void *>(xfr->callback));
    }

    return true;
}

// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool::submit_all_transfers
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Submit all pre-configured transfer slots to the USB host controller.
 *
 * Sets `in_flight = true` with release ordering BEFORE calling
 * libusb_submit_transfer() so that if the callback fires before we finish
 * this loop (possible on a busy host controller) it always sees `in_flight`
 * as true for every slot it touches.
 *
 * On any submit failure: clears `in_flight` for the failed slot, marks all
 * remaining slots as shutdown (so teardown_context() does not attempt to
 * cancel transfers that were never submitted), then returns -1.
 *
 * @return  Number of successfully submitted slots, or -1 on the first failure.
 */
int IsoTransferPool::submit_all_transfers() noexcept
{
    begin_timing_capture();
    int submitted = 0;
    const auto n = transfers_.size();

    // Both PCM producers defer submission until prefill or EOF. Move that audio
    // into the initial queue before handing sole consumer ownership to usb_ev.
    // Filling slots interleaved with submission would race the first callback.
    if (auto *ring = ring_buffer()) {
        for (auto *transfer : transfers_) {
            const auto length = static_cast<std::size_t>(transfer->length);
            const auto available = std::min(length, ring->size());
            if (available && !ring->pop(transfer->buffer, available)) return -1;
            if (available < length) {
                std::memset(transfer->buffer + available, silence_byte(), length - available);
            }
        }
    }

    for (std::size_t i = 0; i < n; ++i) {
        // Arm the slot BEFORE submission — the callback may fire before the
        // next iteration of this loop.
        slots_[i].in_flight.store(true, std::memory_order_release);

        const int rc = libusb_submit_transfer(transfers_[i]);
        if (rc != LIBUSB_SUCCESS) {
            note_initial_submit_failure();
            PLOGE("submit_all_transfers: slot[%zu] libusb_submit_transfer failed: "
                  "%s (%d) — aborting",
                  i, libusb_error_name(rc), rc);

            // The submit failed; undo the in_flight flag for this slot.
            slots_[i].in_flight.store(false, std::memory_order_release);

            // Mark all remaining (never-submitted) slots as shutdown so that
            // the teardown path does not try to cancel them.
            for (std::size_t j = i; j < n; ++j) {
                slots_[j].shutdown.store(true, std::memory_order_release);
            }
            return -1;
        }
        ++submitted;
    }

    PLOGI("submit_all_transfers: %d slot(s) submitted and in flight — "
          "isochronous schedule armed",
          submitted);
    return submitted;
}

void IsoTransferPool::set_timing_feedback(uint32_t rate_hz, uint32_t rejected_updates) noexcept {
    if (timing_history_) timing_history_->set_feedback(rate_hz, rejected_updates);
}

void IsoTransferPool::begin_timing_capture() noexcept {
    if (timing_history_) usb_timing::select_history(timing_history_);
}

void IsoTransferPool::note_initial_submit_failure() noexcept {
    if (timing_history_) timing_history_->note_initial_submit_failure();
}

// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool::reset_for_retry
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Reset all transfer slots to their pre-submission state so that
 * `submit_all_transfers()` can be safely invoked a second time after a
 * recoverable LIBUSB_ERROR_BUSY failure.
 *
 * When `submit_all_transfers()` fails on slot 0 (no transfers were ever
 * successfully submitted), the slot array is left in a partially-poisoned
 * state: `in_flight = false, shutdown = true` for all slots ≥ the failure
 * point.  This function evicts that poison so the pool looks newly allocated
 * and a fresh submission pass can proceed.
 *
 * ### Thread safety
 * Must be called from the same thread that will call `submit_all_transfers()`
 * immediately after.  The event thread must NOT be running concurrently —
 * the intended call site is the JNI init thread before the event loop starts,
 * or after `libusb_handle_events` has returned and the transfer pipeline is
 * known to be idle.
 */
void IsoTransferPool::reset_for_retry() noexcept
{
    const auto n = slots_.size();
    PLOGI("reset_for_retry: resetting %zu slot(s) to pre-submission state "
          "for BUSY-retry re-submission",
          n);

    for (std::size_t i = 0; i < n; ++i) {
        // Release-store so the subsequent acquire-load in submit_all_transfers()
        // sees a fully cleared slot (no stale in_flight / shutdown state).
        slots_[i].in_flight.store(false, std::memory_order_release);
        slots_[i].shutdown.store(false, std::memory_order_release);
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool::release_all — symmetric cleanup
// ─────────────────────────────────────────────────────────────────────────────

void IsoTransferPool::release_all() noexcept
{
    // Process in reverse-construction order (transfers_ then buffers_) so that
    // any internal libusb structure pointing at the buffer is freed first.
    //
    // PRECONDITION: No transfer in transfers_[] may be in-flight.
    // Freeing an in-flight libusb_transfer is undefined behaviour — libusb's
    // event handler will dereference the freed memory in the callback.
    // The caller (Step 5 teardown) must cancel and await all in-flight
    // transfers before calling the destructor or the factory error path.

    if (feedback_) {
        libusb_free_transfer(feedback_);
        feedback_ = nullptr;
    }
    for (auto *xfr : transfers_) {
        if (xfr != nullptr) {
            // nullify the buffer pointer before freeing to prevent double-free
            // if libusb ever inspects the buffer after libusb_free_transfer
            // (it shouldn't, but defensive programming is warranted here).
            xfr->buffer = nullptr;
            libusb_free_transfer(xfr);
        }
    }
    transfers_.clear();

    for (auto *buf : buffers_) {
        if (buf != nullptr) {
            free(buf);   // posix_memalign memory is free()-compatible
        }
    }
    buffers_.clear();

    // slots_ holds no heap allocations; clear() drops the vector's size without
    // triggering any destructor side-effects.
    slots_.clear();

    PLOGD("release_all: all %u transfer structs and payload buffers freed",
          cfg_.pool_size);
}

// ─────────────────────────────────────────────────────────────────────────────
// DSD stall observation window — Step 13
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Arm the 200 ms DSD stall observation window.
 *
 * Captures the current steady_clock timestamp as a nanosecond integer for
 * lock-free access from the callback, then sets dsd_window_active_ with
 * memory_order_release so the callback's acquire-load guarantees the epoch
 * value is visible before any stall flag is evaluated.
 */
void IsoTransferPool::begin_dsd_observation_window() noexcept
{
    dsd_stall_in_window_.store(false, std::memory_order_relaxed);

    dsd_window_start_ns_ =
        std::chrono::duration_cast<std::chrono::nanoseconds>(
            std::chrono::steady_clock::now().time_since_epoch())
        .count();

    // Release-store: pairs with the acquire-load in iso_transfer_callback,
    // ensuring dsd_window_start_ns_ is visible before the window flag is seen.
    dsd_window_active_.store(true, std::memory_order_release);

    PLOGI("IsoTransferPool: DSD observation window armed (200 ms)");
}

/**
 * Disarm the DSD stall observation window.
 *
 * Clears both the active flag and the stall flag so the callback stops
 * recording stalls and the monitor thread stops polling.
 */
void IsoTransferPool::clear_dsd_observation_window() noexcept
{
    // Disable window first so callback stops recording new stalls.
    dsd_window_active_.store(false, std::memory_order_release);
    dsd_stall_in_window_.store(false, std::memory_order_relaxed);

    PLOGI("IsoTransferPool: DSD observation window cleared");
}

// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool — idle (silence) pattern
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Sets the idle byte and re-primes every allocated transfer buffer with it.
 *
 * The re-prime is what actually fixes the cold-boot tick: the pool pre-fills
 * its buffers at allocation time, and a native DSD session submits all N of
 * them before the decoder pump has produced its first byte. Without this the
 * DAC's first ~100 ms of native DSD is a run of 0x00 — full-scale negative DC.
 *
 * Precondition (documented on the declaration): no transfer in flight.
 */
void IsoTransferPool::set_silence_byte(uint8_t value) noexcept
{
    const uint8_t previous = silence_byte_.exchange(value, std::memory_order_relaxed);

    for (void *const buf : buffers_) {
        if (buf != nullptr) {
            memset(buf, value, static_cast<std::size_t>(buffer_size_per_xfer_));
        }
    }

    PLOGI("IsoTransferPool::set_silence_byte: 0x%02X → 0x%02X — %zu buffer(s) re-primed",
          static_cast<unsigned>(previous),
          static_cast<unsigned>(value),
          buffers_.size());
}

// ─────────────────────────────────────────────────────────────────────────────
// IsoTransferPool — destructor
// ─────────────────────────────────────────────────────────────────────────────

IsoTransferPool::~IsoTransferPool() noexcept
{
    // Log a warning if transfers are still populated at destruction time.
    // This indicates a missing teardown step in Step 5 and would be a bug
    // because any in-flight transfers' callbacks would dereference freed memory.
    if (!transfers_.empty()) {
        PLOGW("~IsoTransferPool: %zu transfer slot(s) still present at destruction — "
              "ensure all in-flight transfers are cancelled before destroying the pool",
              transfers_.size());
    }

    release_all();
}

