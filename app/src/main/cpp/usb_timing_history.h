#pragma once

#include <array>
#include <atomic>
#include <cstdint>
#include <iosfwd>
#include <memory>

namespace usb_timing {

/** Duration of one row in the exported USB timeline, in monotonic microseconds. */
inline constexpr int64_t kBucketUs = 100'000;

/** Reads the same monotonic clock for callbacks, markers, and exports. */
int64_t now_us() noexcept;

/** Measurements from one OUT completion and its optional resubmission. */
struct Completion {
    int64_t start_us;
    int64_t submit_us = 0;
    int64_t ring_bytes = -1;
    uint32_t packet_errors = 0;
    uint32_t short_packets = 0;
    uint32_t wire_lost_bytes = 0;
    uint32_t silence_bytes = 0;
    uint32_t submit_lost_bytes = 0;
    bool transfer_error = false;
    bool submit_error = false;
};

/** Retains USB timing and loss without allocating or locking on the event thread. */
class History {
public:
    History(uint32_t rate_hz, uint32_t slots, uint32_t packets, uint32_t intervals_per_second) noexcept;

    /** Selects whether the current completion needs to sample the active slot count. */
    bool starts_bucket(int64_t start_us) const noexcept;

    /** Records measurements from the sole libusb event thread for this session. */
    void record(const Completion &completion, int64_t end_us, int64_t active_slots) noexcept;

    /** Updates the estimated feedback rate and cumulative count of rejected updates. */
    void set_feedback(uint32_t rate_hz, uint32_t rejected_updates) noexcept;

    /** Counts an ISO transfer that failed on its initial submission. */
    void note_initial_submit_failure() noexcept;

    /** Returns the last observed completion time, or zero before the first completion. */
    int64_t last_completion_us() const noexcept;

    /** Appends time-filtered rows to a report on a non-audio thread. */
    void append_report(std::ostream &out, int64_t origin_us, int64_t from_us, int64_t to_us) const;

private:
    enum Field {
        StartUs, Callbacks, GapMaxUs, CallbackMaxUs, SubmitMaxUs, RingMinBytes, ActiveMin,
        TransferErrors, PacketErrors, ShortPackets, WireLostBytes, SilenceBytes, SubmitErrors,
        SubmitLostBytes, FeedbackHz, FeedbackRejected, Count,
    };
    using Values = std::array<int64_t, Count>;

    struct Row {
        std::atomic<uint64_t> version{0};
        std::array<std::atomic<int64_t>, Count> fields{};

        void publish(const Values &values) noexcept;
        bool read(Values &values) const noexcept;
    };

    // At 100 ms per bucket this retains 51.2 seconds even at the highest callback rate.
    static constexpr int64_t kHistoryRows = 512;
    std::array<Row, kHistoryRows> history_{};
    Values current_{};
    int64_t previous_start_us_ = 0;
    std::atomic<uint64_t> feedback_{0};
    std::atomic<int64_t> last_completion_us_{0};
    std::atomic<uint32_t> initial_submit_failures_{0};
    const uint32_t rate_hz_;
    const uint32_t slots_;
    const uint32_t packets_;
    const uint32_t intervals_per_second_;
};

/** Retains the latest submitted history independently from the transfer pool's lifetime. */
void select_history(const std::shared_ptr<History> &history) noexcept;

} // namespace usb_timing
