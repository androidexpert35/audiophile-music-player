// ─────────────────────────────────────────────────────────────────────────────
// usb_session_transport.h
//
// Shared transport preparation for nativeStartPlayback (PCM) and
// nativeStartDsdPlayback (DSD): both entry points need the identical
// ring-buffer + libusb-event-thread bring-up with identical rollback, so the
// sequence lives here exactly once.
// ─────────────────────────────────────────────────────────────────────────────

#pragma once

#include <cstddef>
#include <cstdint>
#include <limits>

struct UsbDriverContext;

/// Prime about one ISO queue of audio or formatted silence at startup.
inline constexpr uint32_t kUsbStartupPrefillMs = 64;

// PCM volume is baked into the wire bytes. Limit queued, already-scaled PCM
// independently of the physical ring capacity to keep volume changes responsive.
inline constexpr uint32_t kUsbPcmReadAheadMs = 128;

/**
 * Converts a duration at the negotiated wire format to a whole-frame byte count.
 * The duration rounds up to the next frame and the byte count saturates at SIZE_MAX.
 */
constexpr std::size_t usb_transport_buffer_bytes(
        uint32_t sample_rate_hz, uint32_t bytes_per_frame, uint32_t duration_ms) noexcept
{
    const uint64_t frames =
            (static_cast<uint64_t>(sample_rate_hz) * duration_ms + 999U) / 1000U;
    constexpr auto max_bytes = std::numeric_limits<std::size_t>::max();
    return bytes_per_frame != 0 && frames > max_bytes / bytes_per_frame
            ? max_bytes
            : static_cast<std::size_t>(frames * bytes_per_frame);
}

/**
 * Sizes the power-of-two USB ring for roughly 500 ms of decoded audio.
 * Keep at least 64 KiB for decoder chunks and cap the allocation at 16 MiB.
 */
constexpr std::size_t usb_transport_ring_bytes(
        uint32_t sample_rate_hz, uint32_t bytes_per_frame) noexcept
{
    constexpr uint32_t kRingDurationMs = 500;
    constexpr std::size_t kMaxRingBytes = 16U * 1024U * 1024U;
    const auto target = usb_transport_buffer_bytes(
            sample_rate_hz, bytes_per_frame, kRingDurationMs);
    std::size_t capacity = 64U * 1024U;
    while (capacity < target && capacity < kMaxRingBytes) {
        capacity *= 2;
    }
    return capacity;
}

/**
 * Prepares the isochronous transport for a playback session:
 *
 *   1. Sizes and creates the SPSC ring from the negotiated wire format.
 *   2. Attaches it to the transfer pool so the ISO callback can pop bytes.
 *   3. Starts the dedicated libusb thread behind its initial submission gate.
 *      The submitter must release it even on partial submission failure.
 *
 * Does NOT submit ISO transfers — submission timing differs per session type
 * (PCM defers until the ring holds real audio; DSD submits silence-primed
 * slots itself).
 *
 * On failure everything newly created here is rolled back; the transfer pool
 * is left untouched for nativeRelease().
 *
 * @param ctx      Driver context with a non-null transfer_pool.
 * @param log_tag  Caller name used as the log prefix.
 * @return 0 on success; -2 pool missing, -3 ring creation failed,
 *         -4 event thread failed (same codes both JNI callers return).
 */
int usb_transport_prepare(UsbDriverContext *ctx, const char *log_tag) noexcept;

/**
 * Rolls back a successful usb_transport_prepare(): stops the event thread,
 * detaches the ring from the pool, and destroys the ring.  Used by error
 * paths that fail after transport preparation (e.g. DSD manager creation).
 */
void usb_transport_abort(UsbDriverContext *ctx) noexcept;
