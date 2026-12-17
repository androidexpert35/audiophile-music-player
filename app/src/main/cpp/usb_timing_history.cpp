#include "usb_timing_history.h"

#include <algorithm>
#include <chrono>
#include <ostream>

namespace usb_timing {
static_assert(std::atomic<uint64_t>::is_always_lock_free);
static_assert(std::atomic<int64_t>::is_always_lock_free);

int64_t now_us() noexcept {
    return std::chrono::duration_cast<std::chrono::microseconds>(
            std::chrono::steady_clock::now().time_since_epoch()).count();
}

History::History(uint32_t rate_hz, uint32_t slots, uint32_t packets, uint32_t intervals_per_second) noexcept
    : rate_hz_(rate_hz), slots_(slots), packets_(packets), intervals_per_second_(intervals_per_second) {}

bool History::starts_bucket(int64_t start_us) const noexcept {
    return current_[Callbacks] == 0 || current_[StartUs] / kBucketUs != start_us / kBucketUs;
}

void History::Row::publish(const Values &values) noexcept {
    const uint64_t previous = version.load(std::memory_order_relaxed);
    version.store(previous + 1, std::memory_order_relaxed);
    // If a reader sees any new field, its trailing acquire fence must also see the
    // odd version (or its successor). Atomic fields avoid data races on rejected reads.
    std::atomic_thread_fence(std::memory_order_release);
    for (size_t field = 0; field < Count; ++field) {
        fields[field].store(values[field], std::memory_order_relaxed);
    }
    version.store(previous + 2, std::memory_order_release);
}

bool History::Row::read(Values &values) const noexcept {
    for (int attempt = 0; attempt < 3; ++attempt) {
        const uint64_t first = version.load(std::memory_order_acquire);
        if (first == 0) return false;
        if (first % 2 != 0) continue;
        for (size_t field = 0; field < Count; ++field) {
            values[field] = fields[field].load(std::memory_order_relaxed);
        }
        std::atomic_thread_fence(std::memory_order_acquire);
        if (version.load(std::memory_order_relaxed) == first) return true;
    }
    return false;
}

void History::record(const Completion &completion, int64_t end_us, int64_t active_slots) noexcept {
    const int64_t bucket = completion.start_us / kBucketUs;
    if (starts_bucket(completion.start_us)) {
        // The loss counters remain cumulative when we rotate into a new bucket.
        current_[StartUs] = bucket * kBucketUs;
        current_[Callbacks] = 0;
        current_[GapMaxUs] = 0;
        current_[CallbackMaxUs] = 0;
        current_[SubmitMaxUs] = 0;
        current_[RingMinBytes] = -1;
        current_[ActiveMin] = -1;
    }
    if (previous_start_us_ != 0) {
        current_[GapMaxUs] = std::max(current_[GapMaxUs], completion.start_us - previous_start_us_);
    }
    previous_start_us_ = completion.start_us;
    ++current_[Callbacks];
    current_[CallbackMaxUs] = std::max(current_[CallbackMaxUs], end_us - completion.start_us);
    current_[SubmitMaxUs] = std::max(current_[SubmitMaxUs], completion.submit_us);
    if (completion.ring_bytes >= 0) {
        current_[RingMinBytes] = current_[RingMinBytes] < 0 ?
                completion.ring_bytes : std::min(current_[RingMinBytes], completion.ring_bytes);
    }
    if (active_slots >= 0) {
        current_[ActiveMin] = current_[ActiveMin] < 0 ?
                active_slots : std::min(current_[ActiveMin], active_slots);
    }
    current_[TransferErrors] += completion.transfer_error;
    current_[PacketErrors] += completion.packet_errors;
    current_[ShortPackets] += completion.short_packets;
    current_[WireLostBytes] += completion.wire_lost_bytes;
    current_[SilenceBytes] += completion.silence_bytes;
    current_[SubmitErrors] += completion.submit_error;
    current_[SubmitLostBytes] += completion.submit_lost_bytes;
    const uint64_t feedback = feedback_.load(std::memory_order_relaxed);
    current_[FeedbackHz] = static_cast<uint32_t>(feedback >> 32);
    current_[FeedbackRejected] = static_cast<uint32_t>(feedback);
    history_[bucket % kHistoryRows].publish(current_);
    last_completion_us_.store(completion.start_us, std::memory_order_relaxed);
}

void History::set_feedback(uint32_t rate_hz, uint32_t rejected_updates) noexcept {
    feedback_.store((static_cast<uint64_t>(rate_hz) << 32) | rejected_updates,
                    std::memory_order_relaxed);
}

void History::note_initial_submit_failure() noexcept {
    initial_submit_failures_.fetch_add(1, std::memory_order_relaxed);
}

int64_t History::last_completion_us() const noexcept {
    return last_completion_us_.load(std::memory_order_relaxed);
}

void History::append_report(std::ostream &out, int64_t origin_us, int64_t from_us, int64_t to_us) const {
    out << "nominal_hz=" << rate_hz_ << ",configured_slots=" << slots_
        << ",packets_per_transfer=" << packets_ << ",intervals_per_second=" << intervals_per_second_
        << ",initial_submit_failures=" << initial_submit_failures_.load(std::memory_order_relaxed) << '\n';
    out << "timings are maxima within each bucket. ring/active minima use -1 for no sample."
        << " loss/error counters are cumulative. feedback_hz=0 means unavailable.\n";
    out << "relative_ms,callbacks,max_gap_us,max_callback_us,max_submit_us,"
        << "min_ring_bytes,min_active_slots,transfer_errors,packet_errors,short_packets,"
        << "wire_lost_bytes,silence_bytes,submit_errors,submit_lost_bytes,"
        << "feedback_hz,feedback_rejected\n";

    bool any = false;
    for (int64_t bucket = std::max<int64_t>(0, from_us / kBucketUs);
         bucket <= to_us / kBucketUs; ++bucket) {
        Values values{};
        if (!history_[bucket % kHistoryRows].read(values) ||
            values[StartUs] != bucket * kBucketUs) continue;
        any = true;
        out << (values[StartUs] - origin_us) / 1000;
        for (size_t field = Callbacks; field < Count; ++field) out << ',' << values[field];
        out << '\n';
    }
    if (!any) out << "No direct USB completions in this interval.\n";
}

} // namespace usb_timing
