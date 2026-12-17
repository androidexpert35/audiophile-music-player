#pragma once

#include <cstdint>

/**
 * Schedules complete source frames without changing their order or sample values.
 * The phase is expressed in 1/65536 Hz ticks so both integer nominal rates and
 * UAC feedback share a denominator, even across a loss of synchronisation.
 * Owned by the libusb event thread after the initial OUT queue is prepared.
 */
class UsbPacketClock {
public:
    /** Supported UAC service intervals, in packets/s. Zero rejects unsupported descriptors. */
    static constexpr uint32_t intervals_per_second(bool high_speed, unsigned interval) noexcept {
        if (!high_speed) return interval == 1 ? 1000U : 0U;
        return interval >= 1 && interval <= 4 ? 8000U >> (interval - 1) : 0U;
    }

    UsbPacketClock(uint32_t rate_hz, uint32_t intervals, uint32_t max_frames) noexcept
        : nominal_(uint64_t{rate_hz} << 16U), rate_(nominal_),
          divisor_(uint64_t{intervals} << 16U), capacity_(max_frames * divisor_) {}

    /** Consume one service interval. Carry fractional frames into the next packet. */
    uint32_t next_frames() noexcept {
        phase_ += rate_;
        const auto frames = static_cast<uint32_t>(phase_ / divisor_);
        phase_ %= divisor_;
        return frames;
    }

    /** Reject malformed, implausible or unrepresentable observations without clipping samples. */
    bool feedback(const uint8_t *data, unsigned length, bool high_speed) noexcept {
        if (!data || (length != 4 && (high_speed || length != 3))) return false;
        uint64_t value = data[0] | (uint64_t{data[1]} << 8U) | (uint64_t{data[2]} << 16U);
        if (length == 4) value |= uint64_t{data[3]} << 24U;
        else value <<= 2U; // Full-speed 10.14 -> 16.16
        // Feedback is per USB (micro)frame, independent of the OUT endpoint's bInterval.
        const uint64_t measured = value * (high_speed ? 8000U : 1000U);
        if (!measured || measured > capacity_ || measured < nominal_ - nominal_ / 100U ||
            measured > nominal_ + nominal_ / 100U) return false;
        rate_ = measured;
        return true;
    }

    void reset_feedback() noexcept { rate_ = nominal_; }
    uint32_t rate_hz() const noexcept { return static_cast<uint32_t>((rate_ + 32768U) >> 16U); }

private:
    const uint64_t nominal_;
    uint64_t rate_;
    const uint64_t divisor_;
    const uint64_t capacity_;
    uint64_t phase_ = 0;
};
