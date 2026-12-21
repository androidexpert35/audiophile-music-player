// ─────────────────────────────────────────────────────────────────────────────
// quality_analyzer_test.cpp
//
// Host-side tests for the quality-check DSP core (SPEC §11). Synthetic
// signals only — white and pink noise, frame-aligned frequency-domain
// brick-walls, continuous windowed-sinc FIR low-passes with and without
// lossy-style holes, bit-padded noise, a sine/impulse mix with a known TT DR
// and digital silence — so the suite builds without Android, JNI or FFmpeg
// and runs under ASan+UBSan (see tests/CMakeLists.txt).
//
// Band-limited signals are synthesised one 4096-sample frame at a time with a
// test-local inverse FFT. The analyzer's frames start at sample 0 with
// hop = N, so every analysis frame sees exactly one periodic synthesis frame
// and a zeroed bin stays zero apart from the Hann window's ±1-bin leakage.
// ─────────────────────────────────────────────────────────────────────────────

#include "quality_analyzer.h"

#include <algorithm>
#include <cmath>
#include <complex>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <iostream>
#include <memory>
#include <random>
#include <utility>
#include <vector>

namespace {

using Complex = std::complex<double>;

constexpr double kPi = 3.14159265358979323846;
constexpr int    kN  = kQualityFftSize;

int g_failures = 0;

void expect(bool condition, const char *test, const char *what, double value)
{
    if (!condition) {
        std::cerr << "FAIL " << test << ": " << what << " (value " << value << ")\n";
        ++g_failures;
    }
}

/** Analysis result of one synthetic run. */
struct Run {
    std::vector<float>   features = std::vector<float>(kQualityFeatureCount, 0.0f);
    std::vector<uint8_t> cells    = std::vector<uint8_t>(kQualitySpectrogramCells, 0);
    std::vector<uint8_t> average  = std::vector<uint8_t>(kQualityAveragePoints, 0);

    float operator[](QualityFeatureSlot slot) const { return features[slot]; }
};

/** Interleaved PCM bytes plus their declared format. */
struct Pcm {
    QualityInputFormat   format;
    std::vector<uint8_t> bytes;
};

/** Streams [pcm] through a fresh analyzer in [chunk]-byte pieces. */
Run analyse(const Pcm &pcm, size_t chunk = 65536)
{
    Run run;
    std::unique_ptr<QualityAnalyzer> analyzer = QualityAnalyzer::create(pcm.format);
    if (analyzer == nullptr) {
        std::cerr << "FAIL create\n";
        ++g_failures;
        return run;
    }
    for (size_t off = 0; off < pcm.bytes.size(); off += chunk) {
        const size_t n = std::min(chunk, pcm.bytes.size() - off);
        analyzer->consume(pcm.bytes.data() + off, n);
    }
    analyzer->finish();
    if (!analyzer->result(run.features.data(), run.features.size(),
                          run.cells.data(), run.cells.size(),
                          run.average.data(), run.average.size())) {
        std::cerr << "FAIL result\n";
        ++g_failures;
    }
    return run;
}

/** In-place radix-2 complex FFT; [inverse] applies the 1/N scale. */
void fft(std::vector<Complex> &a, bool inverse)
{
    const size_t n = a.size();
    for (size_t i = 1, j = 0; i < n; ++i) {
        size_t bit = n >> 1;
        for (; j & bit; bit >>= 1) j ^= bit;
        j ^= bit;
        if (i < j) std::swap(a[i], a[j]);
    }
    for (size_t len = 2; len <= n; len <<= 1) {
        const double angle = 2.0 * kPi / static_cast<double>(len) * (inverse ? 1.0 : -1.0);
        const Complex step(std::cos(angle), std::sin(angle));
        for (size_t i = 0; i < n; i += len) {
            Complex w(1.0, 0.0);
            for (size_t j = 0; j < len / 2; ++j) {
                const Complex u = a[i + j];
                const Complex v = a[i + j + len / 2] * w;
                a[i + j]           = u + v;
                a[i + j + len / 2] = u - v;
                w *= step;
            }
        }
    }
    if (inverse) {
        for (Complex &c : a) c /= static_cast<double>(n);
    }
}

/**
 * One periodic frame of random-phase noise holding bins 1 … cutoff − 1,
 * minus the bins in [hole_lo, hole_hi), normalised to RMS 0.1.
 */
std::vector<double> band_limited_frame(int cutoff_bin, int hole_lo, int hole_hi, std::mt19937 &rng)
{
    std::uniform_real_distribution<double> phase(0.0, 2.0 * kPi);
    std::vector<Complex> spectrum(kN, Complex(0.0, 0.0));
    for (int k = 1; k < cutoff_bin && k < kN / 2; ++k) {
        if (k >= hole_lo && k < hole_hi) continue;
        spectrum[k]      = std::polar(1.0, phase(rng));
        spectrum[kN - k] = std::conj(spectrum[k]);
    }
    fft(spectrum, /*inverse=*/true);
    std::vector<double> out(kN);
    double sum_sq = 0.0;
    for (int n = 0; n < kN; ++n) {
        out[n] = spectrum[n].real();
        sum_sq += out[n] * out[n];
    }
    const double rms = std::sqrt(sum_sq / kN);
    if (rms > 0.0) {
        for (double &v : out) v *= 0.1 / rms;
    }
    return out;
}

/** Appends one sample as a left-justified 24-bit value in an S32 container. */
void push_s24_in_s32(std::vector<uint8_t> &bytes, double x)
{
    long v = std::lround(x * 8'388'607.0);
    v = std::max(-8'388'608L, std::min(8'388'607L, v));
    const uint32_t word = static_cast<uint32_t>(static_cast<int32_t>(v)) << 8;
    const int32_t  s    = static_cast<int32_t>(word);
    uint8_t raw[4];
    std::memcpy(raw, &s, 4);
    bytes.insert(bytes.end(), raw, raw + 4);
}

void push_raw(std::vector<uint8_t> &bytes, const void *value, size_t size)
{
    const auto *p = static_cast<const uint8_t *>(value);
    bytes.insert(bytes.end(), p, p + size);
}

QualityInputFormat format_of(int rate, int channels, int bits, int encoding, int64_t frames)
{
    QualityInputFormat f;
    f.sample_rate_hz       = rate;
    f.channels             = channels;
    f.declared_bits        = bits;
    f.android_pcm_encoding = encoding;
    f.expected_frames      = frames;
    return f;
}

/** Mono, 24-bit-in-S32 band-limited noise; [hole_probability] of the frames get a hole. */
Pcm brick_wall(int rate, double cutoff_hz, int frames, double hole_probability, std::mt19937 &rng)
{
    const double bin_hz     = static_cast<double>(rate) / kN;
    const int    cutoff_bin = static_cast<int>(std::lround(cutoff_hz / bin_hz));
    std::uniform_real_distribution<double> coin(0.0, 1.0);
    std::uniform_int_distribution<int>     band(0, 5);

    Pcm pcm;
    pcm.format = format_of(rate, 1, 24, kQualityEncodingPcm32, static_cast<int64_t>(frames) * kN);
    for (int f = 0; f < frames; ++f) {
        int hole_lo = 0, hole_hi = 0;
        if (coin(rng) < hole_probability) {
            // A random 250 Hz band in 14.5–16 kHz, widened by 3 bins per side so
            // the window's ±1-bin leakage cannot refill it.
            const double lo_hz = 14'500.0 + 250.0 * band(rng);
            hole_lo = static_cast<int>(std::floor(lo_hz / bin_hz)) - 3;
            hole_hi = static_cast<int>(std::ceil((lo_hz + 250.0) / bin_hz)) + 3;
        }
        for (double x : band_limited_frame(cutoff_bin, hole_lo, hole_hi, rng)) {
            push_s24_in_s32(pcm.bytes, x);
        }
    }
    return pcm;
}

// ── Tests ────────────────────────────────────────────────────────────────────

void test_white_noise_hires_is_full_band()
{
    const char *t = "white_noise_96k_24";
    std::mt19937 rng(1);
    std::uniform_real_distribution<double> noise(-0.5, 0.5);
    const int rate = 96'000, frames = rate * 10;
    Pcm pcm;
    pcm.format = format_of(rate, 2, 24, kQualityEncodingPcm32, frames);
    for (int i = 0; i < frames * 2; ++i) push_s24_in_s32(pcm.bytes, noise(rng));

    // Odd chunk size: exercises the partial-frame carry.
    const Run r = analyse(pcm, 1001);
    expect(r[kSlotBandwidthHz] > 40'000.0f, t, "bandwidth > 40 kHz", r[kSlotBandwidthHz]);
    expect(r[kSlotEffectiveBits] == 24.0f, t, "effective bits 24", r[kSlotEffectiveBits]);
    expect(r[kSlotDeclaredBits] == 24.0f, t, "declared bits 24", r[kSlotDeclaredBits]);
    expect(r[kSlotUltrasonicEnergyDb] > -6.0f, t, "ultrasonic energy present", r[kSlotUltrasonicEnergyDb]);
    expect(r[kSlotAnalysedFrames] == static_cast<float>(frames), t, "analysed frames", r[kSlotAnalysedFrames]);
    expect(std::fabs(r[kSlotDurationSec] - 10.0f) < 1e-3f, t, "duration 10 s", r[kSlotDurationSec]);
    expect(r[kSlotIsFloatSource] == 0.0f, t, "integer source", r[kSlotIsFloatSource]);
    expect(r[kSlotMirrorCoherence] == 0.0f, t, "mirror coherence disabled at 96 kHz",
           r[kSlotMirrorCoherence]);
    expect(r[kSlotClippedSamples] == 0.0f, t, "no clipping", r[kSlotClippedSamples]);
}

/** Synthesises FFT frames with either coherent or independent phases mirrored around 20 kHz. */
Pcm mirrored_phase_frames(bool coherent)
{
    constexpr int rate = 44'100;
    constexpr int frame_count = 180;
    constexpr int center_bin = 1856;
    std::mt19937 rng(coherent ? 401 : 402);
    std::uniform_real_distribution<double> phase(0.0, 2.0 * kPi);
    Pcm pcm;
    pcm.format = format_of(rate, 1, 24, kQualityEncodingPcm32, frame_count * kN);
    pcm.bytes.reserve(static_cast<size_t>(frame_count) * kN * 4);
    for (int frame = 0; frame < frame_count; ++frame) {
        std::vector<Complex> spectrum(kN, Complex(0.0, 0.0));
        for (int offset = 2; offset <= 8; ++offset) {
            const double left_phase = phase(rng);
            const double right_phase = coherent ? -left_phase : phase(rng);
            spectrum[center_bin - offset] = std::polar(1.0, left_phase);
            spectrum[center_bin + offset] = std::polar(1.0, right_phase);
            spectrum[kN - (center_bin - offset)] = std::conj(spectrum[center_bin - offset]);
            spectrum[kN - (center_bin + offset)] = std::conj(spectrum[center_bin + offset]);
        }
        fft(spectrum, /*inverse=*/true);
        for (const Complex &sample : spectrum) push_s24_in_s32(pcm.bytes, sample.real() * 0.2);
    }
    return pcm;
}

void test_mirror_coherence_tracks_symmetric_phase()
{
    const char *t = "mirror_coherence";
    const Run coherent = analyse(mirrored_phase_frames(true));
    const Run independent = analyse(mirrored_phase_frames(false));
    expect(coherent[kSlotMirrorCoherence] > 0.8f, t, "symmetric mirrored phases are coherent",
           coherent[kSlotMirrorCoherence]);
    expect(independent[kSlotMirrorCoherence] < 0.25f, t, "independent mirrored phases are incoherent",
           independent[kSlotMirrorCoherence]);
}

void test_low_passed_noise_has_cd_bandwidth_and_steep_cutoff()
{
    const char *t = "low_pass_20k_96k";
    std::mt19937 rng(2);
    const int frames = 200;
    const Pcm pcm = brick_wall(96'000, 20'000.0, frames, 0.0, rng);

    // Progress and snapshot halfway through.
    std::unique_ptr<QualityAnalyzer> analyzer = QualityAnalyzer::create(pcm.format);
    expect(analyzer != nullptr, t, "create", 0.0);
    if (analyzer == nullptr) return;
    const size_t half = pcm.bytes.size() / 2;
    analyzer->consume(pcm.bytes.data(), half);
    const int progress = analyzer->progress_permille();
    expect(progress >= 490 && progress <= 510, t, "progress ~500", progress);
    std::vector<uint8_t> cells(kQualitySpectrogramCells, 0);
    const int columns = analyzer->snapshot(cells.data(), cells.size());
    expect(columns >= 120 && columns <= 128, t, "snapshot ~half the columns", columns);
    expect(analyzer->snapshot(cells.data(), cells.size() - 1) == -1, t, "short snapshot buffer rejected", 0.0);
    analyzer->consume(pcm.bytes.data() + half, pcm.bytes.size() - half);
    analyzer->finish();
    expect(analyzer->progress_permille() == 1000, t, "progress 1000 when done", analyzer->progress_permille());
    expect(analyzer->snapshot(cells.data(), cells.size()) == kQualitySpectrogramColumns, t,
           "all columns after finish", 0.0);

    const Run r = analyse(pcm);
    expect(std::fabs(r[kSlotBandwidthHz] - 20'000.0f) <= 500.0f, t, "bandwidth 20 kHz ± 500", r[kSlotBandwidthHz]);
    expect(r[kSlotCutoffSteepnessDb] >= 20.0f, t, "steepness >= 20 dB", r[kSlotCutoffSteepnessDb]);
    expect(r[kSlotEffectiveBits] == 24.0f, t, "effective bits 24", r[kSlotEffectiveBits]);
    expect(r[kSlotHoleRatio] < 0.05f, t, "no holes", r[kSlotHoleRatio]);
    expect(r[kSlotUltrasonicEnergyDb] < -60.0f, t, "no ultrasonic energy", r[kSlotUltrasonicEnergyDb]);

    // Spectrogram: low rows lit, rows above 20 kHz dark (row = 375 Hz at 96 kHz).
    const uint8_t *col = r.cells.data() + 100 * kQualitySpectrogramRows;
    expect(col[10] > 100, t, "passband cell lit", col[10]);
    expect(col[100] == 0, t, "stopband cell dark", col[100]);
}

void test_padded_16_bit_reads_16_effective_bits()
{
    const char *t = "padded_16_in_24";
    std::mt19937 rng(3);
    std::uniform_int_distribution<int> sample(-20'000, 20'000);
    const int rate = 44'100, frames = rate * 2;
    Pcm pcm;
    pcm.format = format_of(rate, 2, 24, kQualityEncodingPcm32, frames);
    for (int i = 0; i < frames * 2; ++i) {
        // 16-bit value → 24-bit word (<< 8) → left-justified in S32 (<< 8).
        const int32_t s = static_cast<int32_t>(static_cast<uint32_t>(sample(rng)) << 16);
        push_raw(pcm.bytes, &s, 4);
    }
    const Run r = analyse(pcm);
    expect(r[kSlotEffectiveBits] == 16.0f, t, "effective bits 16", r[kSlotEffectiveBits]);
    expect(r[kSlotDeclaredBits] == 24.0f, t, "declared bits 24", r[kSlotDeclaredBits]);
}

void test_dynamic_range_of_sine_with_peaks()
{
    const char *t = "dr_sine_noise";
    std::mt19937 rng(6);
    std::uniform_real_distribution<double> noise(-0.001, 0.001);
    const int rate = 44'100, seconds = 30, frames = rate * seconds;
    Pcm pcm;
    pcm.format = format_of(rate, 2, 24, kQualityEncodingPcm32, frames);
    for (int i = 0; i < frames; ++i) {
        // Sine at 0.25 → block RMS × √2 = 0.25; two isolated near-full-scale
        // peaks in different blocks → second peak ≈ 1 → DR = 20·log10(4) ≈ 12.
        double x = 0.25 * std::sin(2.0 * kPi * 1'000.0 * i / rate);
        for (int c = 0; c < 2; ++c) {
            double y = x + noise(rng);
            if (i == rate * 4 + 17 || i == rate * 19 + 3) y = 8'388'607.0 / 8'388'608.0;
            push_s24_in_s32(pcm.bytes, y);
        }
    }
    const Run r = analyse(pcm);
    expect(r[kSlotDynamicRange] == 12.0f, t, "DR 12", r[kSlotDynamicRange]);
    expect(r[kSlotClippedSamples] == 0.0f, t, "single peaks are not clipping", r[kSlotClippedSamples]);
    // 1 kHz sine at 0.25 → RMS ≈ −15 dBFS.
    expect(std::fabs(r[kSlotMeanLevelDb] + 15.05f) < 0.5f, t, "mean level ≈ −15 dBFS", r[kSlotMeanLevelDb]);
}

void test_clipping_counts_runs_of_three_or_more()
{
    const char *t = "clipping";
    const int rate = 44'100, frames = rate;
    Pcm pcm;
    pcm.format = format_of(rate, 1, 16, kQualityEncodingPcm16, frames);
    for (int i = 0; i < frames; ++i) {
        int16_t s = 1'000;
        if (i >= 100 && i < 105) s = 32'767;    // run of 5 → 5 clipped samples
        if (i >= 200 && i < 202) s = -32'768;   // run of 2 → not clipping
        push_raw(pcm.bytes, &s, 2);
    }
    const Run r = analyse(pcm);
    expect(r[kSlotClippedSamples] == 5.0f, t, "5 clipped samples", r[kSlotClippedSamples]);
    expect(r[kSlotEffectiveBits] == 16.0f, t, "int16 effective 16 (bit 0 set by -32768 / 32767)",
           r[kSlotEffectiveBits]);
}

void test_float_sine_reads_zero_dbfs()
{
    const char *t = "float_sine";
    const int rate = 48'000, frames = kN * 20;
    Pcm pcm;
    pcm.format = format_of(rate, 1, 32, kQualityEncodingPcmFloat, frames);
    for (int i = 0; i < frames; ++i) {
        // Exactly on bin 128 → average point 32 holds bins 128…131:
        // (1 + 0.25 Hann neighbour) / 4 → −5.05 dB → byte 244.
        const float x = static_cast<float>(std::sin(2.0 * kPi * 128.0 * i / kN));
        push_raw(pcm.bytes, &x, 4);
    }
    const Run r = analyse(pcm);
    expect(std::abs(static_cast<int>(r.average[32]) - 244) <= 1, t, "full-scale sine normalisation",
           r.average[32]);
    expect(r[kSlotIsFloatSource] == 1.0f, t, "float source flagged", r[kSlotIsFloatSource]);
    expect(r[kSlotEffectiveBits] == 32.0f, t, "float effective = declared", r[kSlotEffectiveBits]);
}

void test_silence_does_not_crash()
{
    const char *t = "silence";
    const int rate = 44'100, frames = rate * 5;
    Pcm pcm;
    pcm.format = format_of(rate, 2, 24, kQualityEncodingPcm32, frames);
    pcm.bytes.assign(static_cast<size_t>(frames) * 2 * 4, 0);
    const Run r = analyse(pcm);
    expect(r[kSlotNoiseFloorDb] == -120.0f, t, "floor −120", r[kSlotNoiseFloorDb]);
    expect(r[kSlotBandwidthHz] == 0.0f, t, "bandwidth 0", r[kSlotBandwidthHz]);
    expect(r[kSlotHoleRatio] == 0.0f, t, "holes 0", r[kSlotHoleRatio]);
    expect(r[kSlotDynamicRange] == -1.0f, t, "DR unknown", r[kSlotDynamicRange]);
    expect(r[kSlotEffectiveBits] == 24.0f, t, "silence keeps declared bits", r[kSlotEffectiveBits]);
    expect(r[kSlotMeanLevelDb] == -120.0f, t, "mean level −120", r[kSlotMeanLevelDb]);
    for (float v : r.features) expect(std::isfinite(v), t, "finite feature", v);

    // Empty stream and invalid formats.
    const Run empty = analyse(Pcm{format_of(rate, 2, 24, kQualityEncodingPcm32, 0), {}});
    expect(empty[kSlotAnalysedFrames] == 0.0f, t, "empty stream", empty[kSlotAnalysedFrames]);
    expect(QualityAnalyzer::create(format_of(rate, 2, 24, 3, 0)) == nullptr, t, "bad encoding rejected", 0.0);
    expect(QualityAnalyzer::create(format_of(0, 2, 24, kQualityEncodingPcm16, 0)) == nullptr, t,
           "bad rate rejected", 0.0);
    expect(QualityAnalyzer::create(format_of(rate, 0, 24, kQualityEncodingPcm16, 0)) == nullptr, t,
           "bad channels rejected", 0.0);
}

// ── Continuous (not frame-aligned) signal helpers ────────────────────────────

/** Samples of the continuous signals: 2^20 − 4096, so one 2^20 FFT convolves linearly. */
constexpr size_t kContinuousFft     = size_t{1} << 20;
constexpr int    kFirTaps           = 2047;
constexpr size_t kContinuousSamples = kContinuousFft - 4096;

/** Blackman-windowed sinc low-pass, unity DC gain. */
std::vector<double> windowed_sinc_lowpass(double cutoff_hz, double rate)
{
    std::vector<double> h(kFirTaps);
    const double fc  = cutoff_hz / rate;
    const int    mid = kFirTaps / 2;
    double sum = 0.0;
    for (int n = 0; n < kFirTaps; ++n) {
        const int    m    = n - mid;
        const double sinc = (m == 0) ? 2.0 * fc : std::sin(2.0 * kPi * fc * m) / (kPi * m);
        const double w    = 0.42 - 0.5 * std::cos(2.0 * kPi * n / (kFirTaps - 1))
                          + 0.08 * std::cos(4.0 * kPi * n / (kFirTaps - 1));
        h[n] = sinc * w;
        sum += h[n];
    }
    for (double &v : h) v /= sum;
    return h;
}

/** Linear convolution of [x] with every filter in [filters] (first x.size() outputs each). */
std::vector<std::vector<double>> filter_many(const std::vector<double> &x,
                                             const std::vector<std::vector<double>> &filters)
{
    std::vector<Complex> spectrum(kContinuousFft, Complex(0.0, 0.0));
    for (size_t i = 0; i < x.size(); ++i) spectrum[i] = Complex(x[i], 0.0);
    fft(spectrum, /*inverse=*/false);

    std::vector<std::vector<double>> out;
    for (const std::vector<double> &h : filters) {
        std::vector<Complex> response(kContinuousFft, Complex(0.0, 0.0));
        for (size_t i = 0; i < h.size(); ++i) response[i] = Complex(h[i], 0.0);
        fft(response, /*inverse=*/false);
        for (size_t i = 0; i < kContinuousFft; ++i) response[i] *= spectrum[i];
        fft(response, /*inverse=*/true);
        std::vector<double> y(x.size());
        for (size_t i = 0; i < x.size(); ++i) y[i] = response[i].real();
        out.push_back(std::move(y));
    }
    return out;
}

std::vector<double> white_noise(size_t samples, std::mt19937 &rng)
{
    std::uniform_real_distribution<double> noise(-0.5, 0.5);
    std::vector<double> x(samples);
    for (double &v : x) v = noise(rng);
    return x;
}

/** Normalises [x] to RMS 0.1 and packs it as mono 24-bit-in-S32 PCM. */
Pcm mono_s24(const std::vector<double> &x, int rate)
{
    double sum_sq = 0.0;
    for (double v : x) sum_sq += v * v;
    const double scale = 0.1 / std::sqrt(sum_sq / static_cast<double>(x.size()));
    Pcm pcm;
    pcm.format = format_of(rate, 1, 24, kQualityEncodingPcm32, static_cast<int64_t>(x.size()));
    pcm.bytes.reserve(x.size() * 4);
    for (double v : x) push_s24_in_s32(pcm.bytes, v * scale);
    return pcm;
}

void test_fir_brick_wall_cd_master_has_no_holes()
{
    const char *t = "fir_20k_44k1";
    std::mt19937 rng(7);
    const int rate = 44'100;
    const std::vector<double> x = white_noise(kContinuousSamples, rng);
    const auto y = filter_many(x, {windowed_sinc_lowpass(20'000.0, rate)});
    const Run r = analyse(mono_s24(y[0], rate));
    expect(std::fabs(r[kSlotBandwidthHz] - 20'000.0f) <= 500.0f, t, "bandwidth 20 kHz ± 500", r[kSlotBandwidthHz]);
    expect(r[kSlotHoleRatio] < 0.05f, t, "genuine brick wall has no holes", r[kSlotHoleRatio]);
    expect(r[kSlotCutoffSteepnessDb] >= 20.0f, t, "steep cutoff", r[kSlotCutoffSteepnessDb]);
}

void test_lossy_holes_are_detected()
{
    const char *t = "holes_16k";
    std::mt19937 rng(4);
    const int rate = 44'100;
    const std::vector<double> x = white_noise(kContinuousSamples, rng);

    // Low-pass at 16 kHz plus band-passes for four candidate 250 Hz holes in
    // 14.5–16 kHz (passband widened by the FIR transition so the 250 Hz band
    // is fully removed). Holes last 3–5 FFT frames and start anywhere, like a
    // lossy encoder dropping a scalefactor band for a stretch of granules.
    std::vector<std::vector<double>> filters{windowed_sinc_lowpass(16'000.0, rate)};
    for (int j = 0; j < 4; ++j) {
        const double lo = 14'750.0 + 250.0 * j;
        std::vector<double> bp = windowed_sinc_lowpass(lo + 250.0 + 70.0, rate);
        const std::vector<double> below = windowed_sinc_lowpass(lo - 70.0, rate);
        for (int n = 0; n < kFirTaps; ++n) bp[n] -= below[n];
        filters.push_back(std::move(bp));
    }
    const auto y = filter_many(x, filters);

    std::uniform_real_distribution<double> coin(0.0, 1.0);
    std::uniform_int_distribution<int>     band(1, 4);
    std::uniform_int_distribution<int>     extra(0, 8'191);
    std::vector<double> signal(y[0]);
    for (size_t pos = 0; pos < signal.size();) {
        const size_t length = 3 * 4096 + static_cast<size_t>(extra(rng));
        const bool   holed  = coin(rng) < 0.40;
        const int    which  = band(rng);
        for (size_t i = pos; i < std::min(signal.size(), pos + length); ++i) {
            if (holed) signal[i] -= y[static_cast<size_t>(which)][i];
        }
        pos += length;
    }
    const Run r = analyse(mono_s24(signal, rate));
    expect(std::fabs(r[kSlotBandwidthHz] - 16'000.0f) <= 500.0f, t, "bandwidth 16 kHz ± 500", r[kSlotBandwidthHz]);
    expect(r[kSlotHoleRatio] >= 0.15f, t, "hole ratio >= 0.15", r[kSlotHoleRatio]);
    expect(r[kSlotUltrasonicEnergyDb] == -200.0f, t, "ultrasonic −200 at 44.1 kHz", r[kSlotUltrasonicEnergyDb]);

    const Run clean = analyse(mono_s24(y[0], rate));
    expect(clean[kSlotHoleRatio] < 0.05f, t, "no holes without holes", clean[kSlotHoleRatio]);
}

void test_tilted_full_band_noise_keeps_full_bandwidth()
{
    const char *t = "pink_44k1";
    std::mt19937 rng(8);
    std::uniform_real_distribution<double> phase(0.0, 2.0 * kPi);
    // −3 dB/octave (power ∝ 1/f) noise filling 0…Nyquist, one long IFFT.
    std::vector<Complex> spectrum(kContinuousFft, Complex(0.0, 0.0));
    for (size_t k = 1; k < kContinuousFft / 2; ++k) {
        spectrum[k] = std::polar(1.0 / std::sqrt(static_cast<double>(k)), phase(rng));
        spectrum[kContinuousFft - k] = std::conj(spectrum[k]);
    }
    fft(spectrum, /*inverse=*/true);
    std::vector<double> x(kContinuousSamples);
    for (size_t i = 0; i < x.size(); ++i) x[i] = spectrum[i].real();

    const Run r = analyse(mono_s24(x, 44'100));
    expect(r[kSlotBandwidthHz] >= 21'000.0f, t, "bandwidth >= 21 kHz", r[kSlotBandwidthHz]);
    expect(r[kSlotHoleRatio] < 0.05f, t, "no holes", r[kSlotHoleRatio]);
}

void test_unknown_length_spreads_the_spectrogram()
{
    const char *t = "unknown_length";
    std::mt19937 rng(9);
    std::uniform_int_distribution<int> sample(-16'000, 16'000);
    const int frames = 600;   // FFT frames: noise for the first half, then silence
    std::unique_ptr<QualityAnalyzer> analyzer =
            QualityAnalyzer::create(format_of(44'100, 1, 16, kQualityEncodingPcm16, 0));
    expect(analyzer != nullptr, t, "create", 0.0);
    if (analyzer == nullptr) return;

    std::vector<uint8_t> frame(static_cast<size_t>(kN) * 2);
    std::vector<uint8_t> cells(kQualitySpectrogramCells, 0);
    int last_progress = 0;
    for (int f = 0; f < frames; ++f) {
        for (int n = 0; n < kN; ++n) {
            const int16_t s = (f < frames / 2) ? static_cast<int16_t>(sample(rng)) : int16_t{0};
            std::memcpy(frame.data() + 2 * n, &s, 2);
        }
        analyzer->consume(frame.data(), frame.size());
        if (f == 99 || f == 299 || f == 599) {
            const int progress = analyzer->progress_permille();
            expect(progress > last_progress && progress <= 950, t, "progress moves, never done early", progress);
            last_progress = progress;
            const int columns = analyzer->snapshot(cells.data(), cells.size());
            expect(columns > 0 && columns < kQualitySpectrogramColumns, t, "snapshot columns", columns);
        }
    }
    analyzer->finish();
    expect(analyzer->progress_permille() == 1000, t, "1000 after finish", 0.0);
    Run r;
    analyzer->result(r.features.data(), r.features.size(), r.cells.data(), r.cells.size(),
                     r.average.data(), r.average.size());
    // Time is spread over all 256 columns, not squeezed into the last one.
    expect(r.cells[0 * kQualitySpectrogramRows + 20] > 100, t, "column 0 lit", r.cells[20]);
    expect(r.cells[60 * kQualitySpectrogramRows + 20] > 100, t, "column 60 lit",
           r.cells[60 * kQualitySpectrogramRows + 20]);
    expect(r.cells[200 * kQualitySpectrogramRows + 20] == 0, t, "column 200 dark (silence)",
           r.cells[200 * kQualitySpectrogramRows + 20]);
    expect(r.cells[255 * kQualitySpectrogramRows + 20] == 0, t, "column 255 dark (silence)",
           r.cells[255 * kQualitySpectrogramRows + 20]);
}

void test_hole_store_halving_keeps_the_ratio()
{
    const char *t = "hole_store_halving";
    std::mt19937 rng(10);
    const int    rate       = 32'000;
    const double bin_hz     = static_cast<double>(rate) / kN;
    const int    cutoff_bin = static_cast<int>(std::lround(15'000.0 / bin_hz));
    const int    hole_lo    = static_cast<int>(std::floor(14'000.0 / bin_hz)) - 3;
    const int    hole_hi    = static_cast<int>(std::ceil(14'250.0 / bin_hz)) + 3;

    // Eight periodic frames (four holed) reused in a 2-in-5 holed pattern.
    std::vector<std::vector<uint8_t>> clean(4), holed(4);
    for (int v = 0; v < 4; ++v) {
        for (int pass = 0; pass < 2; ++pass) {
            std::vector<uint8_t> &dst = pass == 0 ? clean[v] : holed[v];
            for (double x : band_limited_frame(cutoff_bin, pass == 0 ? 0 : hole_lo, pass == 0 ? 0 : hole_hi, rng)) {
                const int16_t s = static_cast<int16_t>(std::lround(x * 32'767.0));
                push_raw(dst, &s, 2);
            }
        }
    }
    const int frames = 17'000;   // > 16 384 rows: the store halves once
    std::unique_ptr<QualityAnalyzer> analyzer = QualityAnalyzer::create(
            format_of(rate, 1, 16, kQualityEncodingPcm16, static_cast<int64_t>(frames) * kN));
    expect(analyzer != nullptr, t, "create", 0.0);
    if (analyzer == nullptr) return;
    for (int f = 0; f < frames; ++f) {
        const std::vector<uint8_t> &src = (f % 5 < 2) ? holed[f % 4] : clean[f % 4];
        analyzer->consume(src.data(), src.size());
    }
    analyzer->finish();
    Run r;
    analyzer->result(r.features.data(), r.features.size(), r.cells.data(), r.cells.size(),
                     r.average.data(), r.average.size());
    expect(std::fabs(r[kSlotBandwidthHz] - 15'000.0f) <= 500.0f, t, "bandwidth 15 kHz ± 500", r[kSlotBandwidthHz]);
    expect(r[kSlotHoleRatio] >= 0.3f && r[kSlotHoleRatio] <= 0.5f, t, "hole ratio ≈ 0.4 after halving",
           r[kSlotHoleRatio]);
    expect(r[kSlotAnalysedFrames] == static_cast<float>(static_cast<int64_t>(frames) * kN), t,
           "analysed frames", r[kSlotAnalysedFrames]);
}

void test_padded_8_bit_in_int16_reads_8_effective_bits()
{
    const char *t = "padded_8_in_16";
    std::mt19937 rng(11);
    std::uniform_int_distribution<int> sample(-100, 100);
    const int rate = 44'100, frames = rate;
    Pcm pcm;
    pcm.format = format_of(rate, 2, 16, kQualityEncodingPcm16, frames);
    for (int i = 0; i < frames * 2; ++i) {
        const int16_t s = static_cast<int16_t>(static_cast<uint16_t>(sample(rng)) << 8);
        push_raw(pcm.bytes, &s, 2);
    }
    const Run r = analyse(pcm);
    expect(r[kSlotEffectiveBits] == 8.0f, t, "effective bits 8", r[kSlotEffectiveBits]);
}

void test_multichannel_odd_chunks_match_one_chunk()
{
    const char *t = "six_channels";
    std::mt19937 rng(12);
    std::uniform_real_distribution<double> noise(-0.4, 0.4);
    const int rate = 48'000, frames = rate * 2;
    Pcm pcm;
    pcm.format = format_of(rate, 6, 24, kQualityEncodingPcm32, frames);
    for (int i = 0; i < frames; ++i) {
        for (int c = 0; c < 6; ++c) push_s24_in_s32(pcm.bytes, noise(rng) * (c + 1) / 6.0);
    }
    const Run whole = analyse(pcm, pcm.bytes.size());
    const Run odd   = analyse(pcm, 997);
    const Run tiny  = analyse(pcm, 7);
    for (int i = 0; i < kQualityFeatureCount; ++i) {
        expect(whole.features[i] == odd.features[i], t, "997-byte chunks give identical features", i);
        expect(whole.features[i] == tiny.features[i], t, "7-byte chunks give identical features", i);
    }
    expect(whole.cells == odd.cells && whole.average == odd.average, t, "identical spectrogram", 0.0);
    expect(whole[kSlotChannels] == 6.0f, t, "six channels", whole[kSlotChannels]);
    expect(whole[kSlotAnalysedFrames] == static_cast<float>(frames), t, "analysed frames",
           whole[kSlotAnalysedFrames]);
}

}  // namespace

int main()
{
    test_white_noise_hires_is_full_band();
    test_mirror_coherence_tracks_symmetric_phase();
    test_low_passed_noise_has_cd_bandwidth_and_steep_cutoff();
    test_padded_16_bit_reads_16_effective_bits();
    test_fir_brick_wall_cd_master_has_no_holes();
    test_lossy_holes_are_detected();
    test_tilted_full_band_noise_keeps_full_bandwidth();
    test_unknown_length_spreads_the_spectrogram();
    test_hole_store_halving_keeps_the_ratio();
    test_padded_8_bit_in_int16_reads_8_effective_bits();
    test_multichannel_odd_chunks_match_one_chunk();
    test_dynamic_range_of_sine_with_peaks();
    test_clipping_counts_runs_of_three_or_more();
    test_float_sine_reads_zero_dbfs();
    test_silence_does_not_crash();

    if (g_failures != 0) {
        std::cerr << g_failures << " quality analyzer check(s) failed\n";
        return EXIT_FAILURE;
    }
    std::cout << "quality_analyzer_test: all checks passed\n";
    return EXIT_SUCCESS;
}
