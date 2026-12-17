// ─────────────────────────────────────────────────────────────────────────────
// native_core_tests.cpp
//
// Host-side tests for the pure wire-format / state / policy logic of the
// native audio layer.  Everything here builds without Android, JNI, FFmpeg or
// libusb, and runs under ASan+UBSan (see tests/CMakeLists.txt).
// ─────────────────────────────────────────────────────────────────────────────

#include "audio_gain.h"
#include "cpu_affinity_policy.h"
#include "dop_formatter.h"
#include "fd_trampoline_path.h"
#include "native_dsd_formatter.h"
#include "pcm_wire_formatter.h"
#include "spsc_ring_buffer.h"
#include "usb_handle_validation.h"
#include "usb_packet_clock.h"
#include "usb_playback_state.h"
#include "usb_timing_history.h"
#include "usb_session_transport.h"

#include <array>
#include <cassert>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <iostream>
#include <limits>
#include <sstream>

namespace {

void test_usb_timing_history_retains_bucket_extrema_and_cumulative_loss()
{
    usb_timing::History history(48'000, 8, 8, 8'000);
    history.set_feedback(47'999, 3);
    history.note_initial_submit_failure();
    usb_timing::Completion first{1'001'000};
    first.submit_us = 5;
    first.ring_bytes = 800;
    history.record(first, first.start_us + 24, 8);

    usb_timing::Completion second{1'015'000};
    second.submit_us = 7;
    second.ring_bytes = 120;
    second.transfer_error = true;
    second.packet_errors = 2;
    second.short_packets = 1;
    second.wire_lost_bytes = 64;
    second.silence_bytes = 16;
    second.submit_error = true;
    second.submit_lost_bytes = 96;
    history.record(second, second.start_us + 19, 7);

    usb_timing::Completion next{1'101'002};
    history.record(next, next.start_us + 8, 7);
    assert(history.last_completion_us() == next.start_us);
    std::ostringstream report;
    history.append_report(report, 1'000'000, first.start_us, next.start_us);
    const std::string text = report.str();
    assert(text.find("intervals_per_second=8000,initial_submit_failures=1\n") != std::string::npos);
    assert(text.find("\n0,2,14000,24,7,120,7,1,2,1,64,16,1,96,47999,3\n") != std::string::npos);
    assert(text.find("\n100,1,86002,8,0,-1,7,1,2,1,64,16,1,96,47999,3\n") != std::string::npos);
}

void test_usb_timing_history_ignores_rows_overwritten_by_the_circular_buffer()
{
    usb_timing::History history(48'000, 8, 8, 8'000);
    usb_timing::Completion old{1'001'000};
    history.record(old, old.start_us + 10, 8);
    usb_timing::Completion latest{old.start_us + 52'000'000};
    // Populate more than the history's 51.2-second retention.
    for (int64_t start = old.start_us + usb_timing::kBucketUs; start <= latest.start_us;
         start += usb_timing::kBucketUs) {
        history.record(usb_timing::Completion{start}, start + 10, 8);
    }

    std::ostringstream report;
    history.append_report(report, old.start_us, old.start_us, old.start_us);
    assert(report.str().find("No direct USB completions in this interval.") != std::string::npos);
}

int32_t read_s32le(const uint8_t *source)
{
    uint32_t bits =
            static_cast<uint32_t>(source[0]) |
            (static_cast<uint32_t>(source[1]) << 8U) |
            (static_cast<uint32_t>(source[2]) << 16U) |
            (static_cast<uint32_t>(source[3]) << 24U);
    return static_cast<int32_t>(bits);
}

// ── PcmWireFormatter ─────────────────────────────────────────────────────────

void test_s16_unity_is_exact()
{
    const UsbPcmWireFormat wire{44100U, 2U, 4U, 32U};
    const PcmWireFormatter formatter(wire);
    const std::array<uint8_t, 8> input{
        0x00, 0x80,
        0xFF, 0xFF,
        0x01, 0x00,
        0xFF, 0x7F,
    };
    std::array<uint8_t, 16> output{};

    const auto result = formatter.format(
            input.data(), input.size(), PcmSourceEncoding::S16Le, 1.0,
            output.data(), output.size());

    assert(result.success);
    assert(result.bytes_written == output.size());
    assert(read_s32le(output.data()) == INT32_MIN);
    assert(read_s32le(output.data() + 4) == -65536);
    assert(read_s32le(output.data() + 8) == 65536);
    assert(read_s32le(output.data() + 12) == 2147418112);
}

void test_s32_unity_is_exact()
{
    const UsbPcmWireFormat wire{192000U, 2U, 4U, 32U};
    const PcmWireFormatter formatter(wire);
    // Two S32LE samples: 0x12345678 and INT32_MIN.
    const std::array<uint8_t, 8> input{
        0x78, 0x56, 0x34, 0x12,
        0x00, 0x00, 0x00, 0x80,
    };
    std::array<uint8_t, 8> output{};

    const auto result = formatter.format(
            input.data(), input.size(), PcmSourceEncoding::S32Le, 1.0,
            output.data(), output.size());

    assert(result.success);
    assert(result.bytes_written == output.size());
    // Full-scale unity on a 32-valid-bit endpoint must be a byte-exact copy.
    assert(std::memcmp(input.data(), output.data(), input.size()) == 0);
}

void test_s16_attenuation_uses_extra_bits()
{
    const UsbPcmWireFormat wire{44100U, 2U, 4U, 32U};
    const PcmWireFormatter formatter(wire);
    const std::array<uint8_t, 2> input{0x01, 0x00};
    std::array<uint8_t, 4> output{};

    const auto result = formatter.format(
            input.data(), input.size(), PcmSourceEncoding::S16Le, 0.5,
            output.data(), output.size());

    assert(result.success);
    assert(read_s32le(output.data()) == 32768);
}

void test_endpoint_padding_is_honoured()
{
    const UsbPcmWireFormat wire{48000U, 2U, 4U, 24U};
    const PcmWireFormatter formatter(wire);
    const std::array<uint8_t, 2> input{0x01, 0x00};
    std::array<uint8_t, 4> output{};

    const auto result = formatter.format(
            input.data(), input.size(), PcmSourceEncoding::S16Le, 0.5,
            output.data(), output.size());

    assert(result.success);
    assert((static_cast<uint32_t>(read_s32le(output.data())) & 0xFFU) == 0U);
}

void test_float_writer_uses_same_endpoint_quantization()
{
    const UsbPcmWireFormat wire{48000U, 2U, 4U, 24U};
    const PcmWireFormatter formatter(wire);
    const float input_sample = 0.5F;
    std::array<uint8_t, sizeof(float)> input{};
    std::memcpy(input.data(), &input_sample, sizeof(input_sample));
    std::array<uint8_t, 4> output{};

    const auto result = formatter.format_float32(
            input.data(), input.size(), 1.0, output.data(), output.size());

    assert(result.success);
    const auto sample = static_cast<uint32_t>(read_s32le(output.data()));
    assert((sample & 0xFFU) == 0U);
}

void test_float_writer_replaces_nan_with_silence()
{
    const UsbPcmWireFormat wire{48000U, 2U, 4U, 32U};
    const PcmWireFormatter formatter(wire);
    const float nan_sample = std::numeric_limits<float>::quiet_NaN();
    std::array<uint8_t, sizeof(float)> input{};
    std::memcpy(input.data(), &nan_sample, sizeof(nan_sample));
    std::array<uint8_t, 4> output{0xAA, 0xAA, 0xAA, 0xAA};

    const auto result = formatter.format_float32(
            input.data(), input.size(), 1.0, output.data(), output.size());

    assert(result.success);
    // A NaN bit pattern must never reach the DAC — it becomes digital silence.
    assert(read_s32le(output.data()) == 0);
}

void test_float_writer_saturates_out_of_range()
{
    const UsbPcmWireFormat wire{48000U, 2U, 4U, 32U};
    const PcmWireFormatter formatter(wire);
    const float loud = 2.0F;   // > full scale
    std::array<uint8_t, sizeof(float)> input{};
    std::memcpy(input.data(), &loud, sizeof(loud));
    std::array<uint8_t, 4> output{};

    const auto result = formatter.format_float32(
            input.data(), input.size(), 1.0, output.data(), output.size());

    assert(result.success);
    assert(read_s32le(output.data()) == INT32_MAX);
}

void test_invalid_buffer_is_rejected_atomically()
{
    const UsbPcmWireFormat wire{48000U, 2U, 4U, 32U};
    const PcmWireFormatter formatter(wire);
    const std::array<uint8_t, 2> input{0x01, 0x00};
    std::array<uint8_t, 3> output{0xAA, 0xAA, 0xAA};

    const auto result = formatter.format(
            input.data(), input.size(), PcmSourceEncoding::S16Le, 1.0,
            output.data(), output.size());

    assert(!result.success);
    assert(output[0] == 0xAA);
}

// ── UsbPlaybackStateMachine ──────────────────────────────────────────────────

void test_playback_state_machine()
{
    UsbPlaybackStateMachine machine;
    assert(machine.transition_to(UsbPlaybackState::Configured));
    assert(machine.transition_to(UsbPlaybackState::Priming));
    assert(machine.transition_to(UsbPlaybackState::StreamingNativeDsd));
    assert(machine.transition_to(UsbPlaybackState::SwitchingToDop));
    assert(machine.transition_to(UsbPlaybackState::Priming));
    assert(machine.transition_to(UsbPlaybackState::StreamingDop));
    assert(!machine.transition_to(UsbPlaybackState::StreamingPcm));
    assert(machine.transition_to(UsbPlaybackState::Stopping));
    assert(machine.transition_to(UsbPlaybackState::Stopped));
}

void test_playback_state_machine_rejects_cross_mode_jumps()
{
    // A PCM stream must not silently morph into a DSD transport.
    UsbPlaybackStateMachine machine;
    assert(machine.transition_to(UsbPlaybackState::Configured));
    assert(machine.transition_to(UsbPlaybackState::Priming));
    assert(machine.transition_to(UsbPlaybackState::StreamingPcm));
    assert(!machine.transition_to(UsbPlaybackState::StreamingNativeDsd));
    assert(!machine.transition_to(UsbPlaybackState::StreamingDop));
    assert(!machine.transition_to(UsbPlaybackState::SwitchingToDop));
    // Fail-closed: the illegal attempts must not have changed the state.
    assert(machine.state() == UsbPlaybackState::StreamingPcm);
}

// ── USB packet clock ─────────────────────────────────────────────────────────

std::array<uint8_t, 4> feedback_le(uint32_t value)
{
    return {static_cast<uint8_t>(value), static_cast<uint8_t>(value >> 8U),
            static_cast<uint8_t>(value >> 16U), static_cast<uint8_t>(value >> 24U)};
}

void test_usb_packet_clock_uses_output_service_interval()
{
    assert(UsbPacketClock::intervals_per_second(true, 1U) == 8000U);
    assert(UsbPacketClock::intervals_per_second(true, 2U) == 4000U);
    assert(UsbPacketClock::intervals_per_second(true, 3U) == 2000U);
    assert(UsbPacketClock::intervals_per_second(true, 4U) == 1000U);
    assert(UsbPacketClock::intervals_per_second(false, 1U) == 1000U);
    assert(UsbPacketClock::intervals_per_second(false, 2U) == 0U);
    assert(UsbPacketClock::intervals_per_second(true, 0U) == 0U);
    assert(UsbPacketClock::intervals_per_second(true, 17U) == 0U);
}

void test_usb_packet_clock_delivers_nominal_frames_without_drift()
{
    struct Timing {
        uint32_t rate_hz;
        uint32_t intervals;
        uint32_t floor_frames;
        uint32_t ceiling_frames;
    };
    constexpr std::array<Timing, 5> timings{{
        {44'100U, 8'000U, 5U, 6U},
        {44'100U, 4'000U, 11U, 12U},
        {44'100U, 1'000U, 44U, 45U},
        {48'000U, 8'000U, 6U, 6U},
        {192'000U, 2'000U, 96U, 96U},
    }};

    for (const auto &timing : timings) {
        UsbPacketClock clock(timing.rate_hz, timing.intervals, timing.ceiling_frames);
        for (unsigned second = 0; second < 3U; ++second) {
            uint32_t frames = 0U;
            for (unsigned interval = 0; interval < timing.intervals; ++interval) {
                const uint32_t packet_frames = clock.next_frames();
                assert(packet_frames >= timing.floor_frames);
                assert(packet_frames <= timing.ceiling_frames);
                frames += packet_frames;
            }
            assert(frames == timing.rate_hz);
        }
    }
}

void test_usb_packet_clock_scales_high_speed_feedback_to_output_interval()
{
    // At 8,000 microframes/s, 6 + 1/32 frames per microframe equals 48,250 Hz.
    // bInterval = 2 gives two microframes per OUT packet, requiring 12/13 frames.
    const auto feedback = feedback_le((6U << 16U) + (1U << 11U));
    UsbPacketClock clock(48'000U, 4'000U, 13U);
    assert(clock.feedback(feedback.data(), feedback.size(), true));
    uint32_t frames = 0U;
    for (unsigned interval = 0; interval < 4'000U; ++interval) {
        const uint32_t packet_frames = clock.next_frames();
        assert(packet_frames == 12U || packet_frames == 13U);
        frames += packet_frames;
    }
    assert(frames == 48'250U);
}

void test_usb_clock_tracks_small_drift_without_resetting_phase()
{
    // Ten minutes of 2 ms transfers. A DAC alternating around 50 ppm fast
    // occasionally needs a seventh frame even at integer 48 kHz / 8 kHz.
    UsbPacketClock clock(48'000U, 8'000U, 7U);
    uint64_t expected_q16 = 0;
    uint64_t scheduled = 0;
    for (unsigned transfer = 0; transfer < 600U * 500U; ++transfer) {
        const auto rate = (6U << 16U) + 19U + (transfer & 1U);
        const auto feedback = feedback_le(rate);
        assert(clock.feedback(feedback.data(), feedback.size(), true));
        for (unsigned packet = 0; packet < 16U; ++packet) {
            const auto frames = clock.next_frames();
            assert(frames == 6U || frames == 7U);
            scheduled += frames;
            expected_q16 += rate;
        }
        assert(scheduled == (expected_q16 >> 16U));
    }
    assert(scheduled > 600ULL * 48'000U);
}

void test_usb_packet_clock_accepts_full_speed_feedback_encodings()
{
    // Both encodings report 47 + 7/8 frames per one-millisecond USB frame.
    const auto q10_14 = feedback_le((47U << 14U) + (7U << 11U));
    const auto q16_16 = feedback_le((47U << 16U) + (7U << 13U));
    UsbPacketClock clock_10_14(48'000U, 1'000U, 49U);
    UsbPacketClock clock_16_16(48'000U, 1'000U, 49U);
    assert(clock_10_14.feedback(q10_14.data(), 3U, false));
    assert(clock_16_16.feedback(q16_16.data(), q16_16.size(), false));

    uint32_t frames = 0U;
    for (unsigned interval = 0; interval < 1'000U; ++interval) {
        const uint32_t packet_frames = clock_10_14.next_frames();
        assert(packet_frames == 47U || packet_frames == 48U);
        assert(clock_16_16.next_frames() == packet_frames);
        frames += packet_frames;
    }
    assert(frames == 47'875U);
}

void test_usb_packet_clock_rejects_invalid_or_over_capacity_feedback()
{
    const auto nominal = feedback_le(6U << 16U);
    const auto zero = feedback_le(0U);
    const auto fast_outlier = feedback_le((6U << 16U) + (1U << 12U));
    const auto slow_outlier = feedback_le((6U << 16U) - (1U << 12U));
    const auto valid_drift = feedback_le((6U << 16U) + (1U << 11U));
    UsbPacketClock clock(48'000U, 8'000U, 8U);

    assert(!clock.feedback(nullptr, nominal.size(), true));
    assert(!clock.feedback(nominal.data(), 3U, true));
    assert(!clock.feedback(nominal.data(), 2U, false));
    assert(!clock.feedback(zero.data(), zero.size(), true));
    assert(!clock.feedback(fast_outlier.data(), fast_outlier.size(), true));
    assert(!clock.feedback(slow_outlier.data(), slow_outlier.size(), true));
    assert(clock.feedback(valid_drift.data(), valid_drift.size(), true));
    assert(!clock.feedback(fast_outlier.data(), fast_outlier.size(), true));
    assert(clock.rate_hz() == 48'250U);

    // Rate is plausible, but its eventual 7-frame packet cannot fit the endpoint.
    UsbPacketClock tightly_sized_clock(48'000U, 8'000U, 6U);
    assert(!tightly_sized_clock.feedback(valid_drift.data(), valid_drift.size(), true));
    for (unsigned interval = 0; interval < 64U; ++interval) {
        assert(tightly_sized_clock.next_frames() == 6U);
    }
}

void test_usb_packet_clock_preserves_fractional_phase_across_feedback_reset()
{
    const auto feedback = feedback_le((6U << 16U) + (1U << 11U));
    UsbPacketClock clock(48'000U, 8'000U, 7U);
    assert(clock.feedback(feedback.data(), feedback.size(), true));
    for (unsigned interval = 0; interval < 16U; ++interval) {
        assert(clock.next_frames() == 6U);
    }

    clock.reset_feedback();
    for (unsigned interval = 0; interval < 32U; ++interval) {
        assert(clock.next_frames() == 6U);
    }

    // The accumulated half-frame survives the nominal-rate window. The next
    // half-frame reaches one full frame exactly 16 intervals after feedback resumes.
    assert(clock.feedback(feedback.data(), feedback.size(), true));
    for (unsigned interval = 0; interval < 15U; ++interval) {
        assert(clock.next_frames() == 6U);
    }
    assert(clock.next_frames() == 7U);
}

// ── USB buffering and seek discard ───────────────────────────────────────────

void test_usb_transport_prefill_sizes_whole_wire_frames()
{
    assert(usb_transport_buffer_bytes(48'000U, 8U, kUsbStartupPrefillMs) == 24'576U);
    // At 44.1 kHz, round the 2,822.4-frame target up before converting to bytes.
    assert(usb_transport_buffer_bytes(44'100U, 6U, kUsbStartupPrefillMs) == 16'938U);
    assert(usb_transport_buffer_bytes(192'000U, 8U, 0U) == 0U);
    assert(usb_transport_buffer_bytes(192'000U, 0U, kUsbStartupPrefillMs) == 0U);
    constexpr uint32_t max = std::numeric_limits<uint32_t>::max();
    assert(usb_transport_buffer_bytes(max, max, max) == std::numeric_limits<std::size_t>::max());
}

void test_usb_transport_scales_ring_capacity_with_wire_rate()
{
    assert(usb_transport_ring_bytes(8'000U, 2U) == 64U * 1024U);
    assert(usb_transport_ring_bytes(44'100U, 8U) == 256U * 1024U);
    assert(usb_transport_ring_bytes(192'000U, 8U) == 1024U * 1024U);
    assert(usb_transport_ring_bytes(768'000U, 32U) == 16U * 1024U * 1024U);
    constexpr uint32_t max = std::numeric_limits<uint32_t>::max();
    assert(usb_transport_ring_bytes(max, max) == 16U * 1024U * 1024U);
}

void test_usb_ring_seek_discard_preserves_post_seek_audio()
{
    auto ring = SpscRingBuffer::create(16U);
    assert(ring);
    const std::array<uint8_t, 12> before_seek{0x11};
    const std::array<uint8_t, 6> after_seek{0xAA, 0xBB, 0xCC, 0xDD, 0xEE, 0xFF};
    std::array<uint8_t, 6> output{};

    assert(ring->push(before_seek.data(), before_seek.size()));
    assert(ring->pop(output.data(), 2U));
    ring->request_discard();
    // The write spans the physical wrap, but still follows the seek cursor.
    assert(ring->push(after_seek.data(), after_seek.size()));
    ring->apply_pending_discard();
    ring->apply_pending_discard();

    assert(ring->size() == after_seek.size());
    assert(ring->pop(output.data(), output.size()));
    assert(output == after_seek);
}

void test_usb_ring_dop_seek_discard_preserves_marker_parity()
{
    constexpr std::size_t bytes_per_frame = 8U;
    auto ring = SpscRingBuffer::create(64U);
    assert(ring);
    std::array<uint8_t, 3U * bytes_per_frame> before_seek{};
    before_seek[3U] = kDopMarkerA;
    before_seek[11U] = kDopMarkerB;
    before_seek[19U] = kDopMarkerA;
    std::array<uint8_t, bytes_per_frame> after_seek{};
    after_seek[3U] = kDopMarkerB;
    std::array<uint8_t, 2U * bytes_per_frame> output{};

    assert(ring->push(before_seek.data(), before_seek.size()));
    ring->request_discard(2U * bytes_per_frame);
    assert(ring->push(after_seek.data(), after_seek.size()));
    ring->apply_pending_discard();

    assert(ring->size() == output.size());
    assert(ring->pop(output.data(), output.size()));
    assert(output[3U] == kDopMarkerA);
    assert(output[11U] == kDopMarkerB);
}

// ── DoP framing ──────────────────────────────────────────────────────────────

void test_dop_markers_chain_across_chunks()
{
    const std::array<uint8_t, 8> input{
        0x11, 0x22, 0x33, 0x44,
        0x55, 0x66, 0x77, 0x88,
    };
    std::array<uint8_t, 16> output{};

    auto marker = format_dop_from_interleaved_dsd(
            input.data(), output.data(), 1U, kDopMarkerA);
    assert(marker == kDopMarkerB);
    marker = format_dop_from_interleaved_dsd(
            input.data() + 4U, output.data() + 8U, 1U, marker);
    assert(marker == kDopMarkerA);
    assert(output[3] == kDopMarkerA);
    assert(output[7] == kDopMarkerA);
    assert(output[11] == kDopMarkerB);
    assert(output[15] == kDopMarkerB);
}

// ── Native DSD_U32LE framing ─────────────────────────────────────────────────

void test_native_dsd_planar_msbf_is_chronological_copy()
{
    const std::array<uint8_t, 4> left{0x10, 0x20, 0x30, 0x40};
    const std::array<uint8_t, 4> right{0x50, 0x60, 0x70, 0x80};
    std::array<uint8_t, 8> output{};

    format_native_dsd_stereo_msbf(left.data(), right.data(), output.data(), 1U);

    // MSBF output is a straight chronological copy: first DSD byte in time at
    // the lowest output address, left slot then right slot.
    assert(std::memcmp(output.data(),     left.data(),  4U) == 0);
    assert(std::memcmp(output.data() + 4, right.data(), 4U) == 0);
}

void test_native_dsd_lsbf_bit_reverses_every_byte()
{
    const std::array<uint8_t, 4> left{0x80, 0x01, 0xF0, 0xAA};
    const std::array<uint8_t, 4> right{0x0F, 0x55, 0xC3, 0x3C};
    std::array<uint8_t, 8> output{};

    format_native_dsd_stereo_lsbf(left.data(), right.data(), output.data(), 1U);

    for (std::size_t i = 0; i < 4U; ++i) {
        assert(output[i]     == bit_reverse_byte(left[i]));
        assert(output[4 + i] == bit_reverse_byte(right[i]));
    }
    // Spot-check the reversal itself.
    assert(bit_reverse_byte(0x80U) == 0x01U);
    assert(bit_reverse_byte(0xF0U) == 0x0FU);
    assert(bit_reverse_byte(0xAAU) == 0x55U);
}

void test_native_dsd_interleaved_deinterleaves_channels()
{
    // Interleaved layout: L0 R0 L1 R1 L2 R2 L3 R3.
    const std::array<uint8_t, 8> input{
        0x10, 0x50, 0x20, 0x60, 0x30, 0x70, 0x40, 0x80,
    };
    std::array<uint8_t, 8> output{};

    format_native_dsd_from_interleaved_msbf(input.data(), output.data(), 1U);

    const std::array<uint8_t, 8> expected{
        0x10, 0x20, 0x30, 0x40,   // left slot, chronological
        0x50, 0x60, 0x70, 0x80,   // right slot, chronological
    };
    assert(output == expected);
}

// ── Shared volume taper ──────────────────────────────────────────────────────

void test_ui_position_to_gain_quadratic_taper()
{
    // Endpoints are exact so mute stays a strict zero and full volume keeps
    // the integer-only unity path bit-perfect.
    assert(ui_position_to_gain(0.0) == 0.0);
    assert(ui_position_to_gain(1.0) == 1.0);
    assert(ui_position_to_gain(-0.5) == 0.0);
    assert(ui_position_to_gain(1.5) == 1.0);
    assert(std::fabs(ui_position_to_gain(0.5) - 0.25) < 1e-12);
    assert(std::fabs(ui_position_to_gain(0.25) - 0.0625) < 1e-12);
    // Float overload matches the double overload semantics.
    assert(ui_position_to_gain(0.5f) == 0.25f);
    assert(ui_position_to_gain(2.0f) == 1.0f);
}

// ── Handle validation ────────────────────────────────────────────────────────

void test_native_handle_validation()
{
    // Null and error sentinels are rejected.
    assert(!is_valid_native_handle(0, kUsbDriverLowestErrorSentinel));
    for (int64_t code = -1; code >= kUsbDriverLowestErrorSentinel; --code) {
        assert(!is_valid_native_handle(code, kUsbDriverLowestErrorSentinel));
    }
    // Values below the sentinel range are pointers, not errors.
    assert(is_valid_native_handle(kUsbDriverLowestErrorSentinel - 1,
                                  kUsbDriverLowestErrorSentinel));
    // Positive heap pointers are accepted.
    assert(is_valid_native_handle(0x7000'0000'1000LL, kUsbDriverLowestErrorSentinel));
    // ARM64 MTE-tagged pointers appear as large-negative jlongs and MUST be
    // accepted — this is the regression the shared helper exists to prevent.
    assert(is_valid_native_handle(static_cast<int64_t>(0xb4000075'1ff31100ULL),
                                  kUsbDriverLowestErrorSentinel));
    // The engine-swap sentinel range is wider (-6..-1).
    assert(!is_valid_native_handle(-6, kEngineSwapLowestErrorSentinel));
    assert(is_valid_native_handle(-7, kEngineSwapLowestErrorSentinel));
}

// ── Decode-load classification ───────────────────────────────────────────────

void test_classify_decode_load()
{
    assert(classify_decode_load(/*is_dsd=*/true, 2'822'400) == DecodeLoad::HEAVY);
    assert(classify_decode_load(/*is_dsd=*/true, 44'100) == DecodeLoad::HEAVY);
    assert(classify_decode_load(false, 44'100) == DecodeLoad::LIGHT);
    assert(classify_decode_load(false, 96'000) == DecodeLoad::LIGHT);
    assert(classify_decode_load(false, 192'000) == DecodeLoad::HEAVY);
    assert(classify_decode_load(false, 384'000) == DecodeLoad::HEAVY);
}

// ── content:// descriptor trampoline ───────────────────────────────────

void test_parse_fd_trampoline_path()
{
    // Trampoline paths yield their descriptor number — these must read through
    // the open fd, never through a path re-open (SAF-granted DSD is EACCES).
    assert(parse_fd_trampoline_path("/proc/self/fd/0") == 0);
    assert(parse_fd_trampoline_path("/proc/self/fd/411") == 411);
    assert(parse_fd_trampoline_path("/proc/self/fd/2147483647") == 2147483647);

    // Ordinary paths keep the path-based open.
    assert(parse_fd_trampoline_path(nullptr) == -1);
    assert(parse_fd_trampoline_path("") == -1);
    assert(parse_fd_trampoline_path("/storage/emulated/0/Music/a.dsf") == -1);
    assert(parse_fd_trampoline_path("/proc/self/fdinfo/12") == -1);

    // Malformed suffixes must not be mistaken for a descriptor.
    assert(parse_fd_trampoline_path("/proc/self/fd/") == -1);
    assert(parse_fd_trampoline_path("/proc/self/fd/12/track.dsf") == -1);
    assert(parse_fd_trampoline_path("/proc/self/fd/-3") == -1);
    assert(parse_fd_trampoline_path("/proc/self/fd/12abc") == -1);
    assert(parse_fd_trampoline_path("/proc/self/fd/99999999999") == -1);
}

} // namespace

int main()
{
    test_s16_unity_is_exact();
    test_s32_unity_is_exact();
    test_s16_attenuation_uses_extra_bits();
    test_endpoint_padding_is_honoured();
    test_float_writer_uses_same_endpoint_quantization();
    test_float_writer_replaces_nan_with_silence();
    test_float_writer_saturates_out_of_range();
    test_invalid_buffer_is_rejected_atomically();
    test_playback_state_machine();
    test_playback_state_machine_rejects_cross_mode_jumps();
    test_usb_timing_history_retains_bucket_extrema_and_cumulative_loss();
    test_usb_timing_history_ignores_rows_overwritten_by_the_circular_buffer();
    test_usb_packet_clock_uses_output_service_interval();
    test_usb_packet_clock_delivers_nominal_frames_without_drift();
    test_usb_packet_clock_scales_high_speed_feedback_to_output_interval();
    test_usb_clock_tracks_small_drift_without_resetting_phase();
    test_usb_packet_clock_accepts_full_speed_feedback_encodings();
    test_usb_packet_clock_rejects_invalid_or_over_capacity_feedback();
    test_usb_packet_clock_preserves_fractional_phase_across_feedback_reset();
    test_usb_transport_prefill_sizes_whole_wire_frames();
    test_usb_transport_scales_ring_capacity_with_wire_rate();
    test_usb_ring_seek_discard_preserves_post_seek_audio();
    test_usb_ring_dop_seek_discard_preserves_marker_parity();
    test_dop_markers_chain_across_chunks();
    test_native_dsd_planar_msbf_is_chronological_copy();
    test_native_dsd_lsbf_bit_reverses_every_byte();
    test_native_dsd_interleaved_deinterleaves_channels();
    test_ui_position_to_gain_quadratic_taper();
    test_native_handle_validation();
    test_classify_decode_load();
    test_parse_fd_trampoline_path();
    std::cout << "audiophile_native_core_tests: all tests passed\n";
    return 0;
}
