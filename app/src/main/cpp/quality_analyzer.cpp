// ─────────────────────────────────────────────────────────────────────────────
// quality_analyzer.cpp
//
// Quality check — implementation of the pure DSP core (SPEC §6.3).
//
// FFT choice: a small in-file radix-2 real FFT (an N/2-point complex FFT plus
// the standard even/odd split), NOT libavutil's av_tx. Keeping FFmpeg out of
// this file is what makes the whole analysis host-testable under ASan/UBSan.
// N is fixed at 4096, so the cost is one 2048-point complex FFT per frame.
//
// Everything is allocated in create(); consume() / finish() never allocate,
// never throw and never log (the JNI bridge owns logging).
// ─────────────────────────────────────────────────────────────────────────────

#include "quality_analyzer.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <functional>
#include <new>

namespace {

constexpr int    kHalf          = kQualityFftSize / 2;                    // bins / complex FFT size
constexpr int    kBinsPerRow    = kHalf / kQualitySpectrogramRows;        // 16
constexpr int    kBinsPerPoint  = kHalf / kQualityAveragePoints;          // 4
constexpr int    kMaxChannels   = 32;
constexpr int    kMaxSampleRate = 1'536'000;

/** Rows kept by the hole store before it decimates itself by two. */
constexpr int64_t kMaxHoleRows  = 16'384;
/** 3 s DR blocks kept per channel (4 h); later blocks are ignored. */
constexpr int64_t kMaxDrBlocks  = 4'800;

constexpr double kPi            = 3.14159265358979323846;
constexpr float  kMinDb         = -200.0f;   // floor of every internal dB value
constexpr float  kMaxDb         = 20.0f;
constexpr float  kDisplayMinDb  = -120.0f;   // spectrogram / average / noise floor clamp
constexpr float  kClipLevel     = 0.9999f;   // full-scale threshold for clipping
constexpr int    kClipRun       = 3;         // consecutive samples that make a clip

// Hole test geometry (SPEC §6.3): 250 Hz bands from 11 kHz to min(22 050, Nyquist).
constexpr double kHoleStartHz   = 11'000.0;
constexpr double kHoleTopHz     = 22'050.0;
constexpr double kHoleBandHz    = 250.0;
constexpr int    kHoleCodeBias  = 230;       // u8 code = round(dB + 230), 1 dB steps
constexpr float  kHoleDropDb    = 30.0f;     // dip below the reference band
constexpr float  kHoleDipDb     = 20.0f;     // dip below the strongest band above it

constexpr double kUltrasonicHz  = 22'050.0;

/** Power → dB, floored at kMinDb so silence never yields −inf / NaN. */
inline float power_to_db(double power) noexcept {
    if (!(power > 1e-20)) return kMinDb;
    const double db = 10.0 * std::log10(power);
    return static_cast<float>(std::min<double>(db, kMaxDb));
}

/** dB → spectrogram / average byte: round((clamp(dB, −120, 0) + 120) / 120 × 255). */
inline uint8_t encode_display(float db) noexcept {
    const float clamped = std::min(0.0f, std::max(kDisplayMinDb, db));
    const float scaled  = (clamped - kDisplayMinDb) / -kDisplayMinDb * 255.0f;
    return static_cast<uint8_t>(std::lround(scaled));
}

inline uint8_t encode_hole(float db) noexcept {
    const long code = std::lround(static_cast<double>(db) + kHoleCodeBias);
    return static_cast<uint8_t>(std::min(255L, std::max(0L, code)));
}

inline float decode_hole(uint8_t code) noexcept {
    return static_cast<float>(static_cast<int>(code) - kHoleCodeBias);
}

/** Trailing zero bits of a non-zero word. */
inline int trailing_zeros(uint32_t value) noexcept {
    int count = 0;
    while ((value & 1u) == 0u && count < 32) {
        value >>= 1;
        ++count;
    }
    return count;
}

}  // namespace

// ─────────────────────────────────────────────────────────────────────────────
// Lifecycle
// ─────────────────────────────────────────────────────────────────────────────

std::unique_ptr<QualityAnalyzer> QualityAnalyzer::create(
        const QualityInputFormat &format,
        std::string              *error_out) noexcept
{
    auto fail = [error_out](const char *reason) -> std::unique_ptr<QualityAnalyzer> {
        if (error_out != nullptr) {
            try { *error_out = reason; } catch (...) {}
        }
        return nullptr;
    };

    if (format.sample_rate_hz <= 0 || format.sample_rate_hz > kMaxSampleRate) {
        return fail("unsupported sample rate");
    }
    if (format.channels <= 0 || format.channels > kMaxChannels) {
        return fail("unsupported channel count");
    }
    if (format.declared_bits <= 0 || format.declared_bits > 32) {
        return fail("unsupported bit depth");
    }
    if (format.android_pcm_encoding != kQualityEncodingPcm16 &&
        format.android_pcm_encoding != kQualityEncodingPcm32 &&
        format.android_pcm_encoding != kQualityEncodingPcmFloat) {
        return fail("unsupported PCM encoding");
    }
    if (format.expected_frames < 0) {
        return fail("negative expected length");
    }

    std::unique_ptr<QualityAnalyzer> analyzer(new (std::nothrow) QualityAnalyzer(format));
    if (analyzer == nullptr || !analyzer->allocate()) {
        return fail("out of memory allocating the quality analyzer");
    }
    return analyzer;
}

QualityAnalyzer::QualityAnalyzer(const QualityInputFormat &format) noexcept
    : format_(format) {}

QualityAnalyzer::~QualityAnalyzer() = default;

bool QualityAnalyzer::allocate() noexcept
{
    try {
        const int channels = format_.channels;
        bytes_per_sample_ = (format_.android_pcm_encoding == kQualityEncodingPcm16) ? 2 : 4;
        frame_bytes_      = bytes_per_sample_ * channels;

        if (format_.expected_frames > 0) {
            // The trailing partial FFT frame is dropped, so the last full frame
            // must land on column 255.
            expected_fft_frames_ = std::max<int64_t>(1, format_.expected_frames / kQualityFftSize);
        }

        // Periodic Hann: a sinusoid on an exact bin leaks into its two
        // neighbours only, which keeps synthetic holes and cutoffs sharp.
        window_.resize(kQualityFftSize);
        double window_sum = 0.0;
        for (int n = 0; n < kQualityFftSize; ++n) {
            const double w = 0.5 - 0.5 * std::cos(2.0 * kPi * n / kQualityFftSize);
            window_[n]  = static_cast<float>(w);
            window_sum += w;
        }
        // |X|² · 4 / (Σw)² puts a full-scale sine's peak bin at 0 dBFS.
        power_norm_ = static_cast<float>(4.0 / (window_sum * window_sum));

        frame_.assign(kQualityFftSize, 0.0f);
        re_.assign(kHalf, 0.0f);
        im_.assign(kHalf, 0.0f);

        cos_m_.resize(kHalf / 2);
        sin_m_.resize(kHalf / 2);
        for (int k = 0; k < kHalf / 2; ++k) {
            const double a = 2.0 * kPi * k / kHalf;
            cos_m_[k] = static_cast<float>(std::cos(a));
            sin_m_[k] = static_cast<float>(std::sin(a));
        }
        cos_n_.resize(kHalf + 1);
        sin_n_.resize(kHalf + 1);
        for (int k = 0; k <= kHalf; ++k) {
            const double a = 2.0 * kPi * k / kQualityFftSize;
            cos_n_[k] = static_cast<float>(std::cos(a));
            sin_n_[k] = static_cast<float>(std::sin(a));
        }
        bit_reverse_.resize(kHalf);
        int log2_half = 0;
        while ((1 << log2_half) < kHalf) ++log2_half;
        for (int i = 0; i < kHalf; ++i) {
            int reversed = 0;
            for (int b = 0; b < log2_half; ++b) {
                if ((i >> b) & 1) reversed |= 1 << (log2_half - 1 - b);
            }
            bit_reverse_[i] = reversed;
        }

        power_.assign(kHalf, 0.0f);
        avg_power_sum_.assign(kHalf, 0.0);
        scratch_.assign(kHalf, 0.0f);

        cell_power_.assign(kQualitySpectrogramCells, 0.0f);
        column_power_.assign(kQualitySpectrogramRows, 0.0);

        // Hole bands: only bands that hold at least one bin; at extreme rates
        // (bin width > 250 Hz) the test is disabled rather than approximated.
        const double nyquist = format_.sample_rate_hz / 2.0;
        const double top_hz  = std::min(kHoleTopHz, nyquist);
        const double bin_hz  = static_cast<double>(format_.sample_rate_hz) / kQualityFftSize;
        int bands = (top_hz > kHoleStartHz)
                    ? static_cast<int>(std::floor((top_hz - kHoleStartHz) / kHoleBandHz))
                    : 0;
        hole_band_lo_bin_.assign(static_cast<size_t>(bands), 0);
        hole_band_hi_bin_.assign(static_cast<size_t>(bands), 0);
        for (int b = 0; b < bands; ++b) {
            const double lo_hz = kHoleStartHz + kHoleBandHz * b;
            const int lo = std::min(kHalf, static_cast<int>(std::ceil(lo_hz / bin_hz)));
            const int hi = std::min(kHalf, static_cast<int>(std::ceil((lo_hz + kHoleBandHz) / bin_hz)));
            if (hi <= lo) {
                bands = 0;
                break;
            }
            hole_band_lo_bin_[b] = lo;
            hole_band_hi_bin_[b] = hi;
        }
        hole_bands_ = bands;
        int widest = 1;
        for (int b = 0; b < bands; ++b) {
            widest = std::max(widest, hole_band_hi_bin_[b] - hole_band_lo_bin_[b]);
        }
        hole_band_scratch_.assign(static_cast<size_t>(std::max(1, bands)), 0.0f);
        hole_bin_scratch_.assign(static_cast<size_t>(widest), 0.0f);
        hole_store_.assign(static_cast<size_t>(kMaxHoleRows * std::max(1, bands)), 0);

        dr_block_length_ = static_cast<int64_t>(format_.sample_rate_hz) * 3;
        dr_sum_sq_.assign(static_cast<size_t>(channels), 0.0);
        dr_peak_.assign(static_cast<size_t>(channels), 0.0f);
        dr_block_rms_.assign(static_cast<size_t>(kMaxDrBlocks * channels), 0.0f);
        dr_block_peak_.assign(static_cast<size_t>(kMaxDrBlocks * channels), 0.0f);
        dr_scratch_.assign(static_cast<size_t>(kMaxDrBlocks), 0.0f);

        clip_run_.assign(static_cast<size_t>(channels), 0u);
        return true;
    } catch (...) {
        return false;
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Streaming
// ─────────────────────────────────────────────────────────────────────────────

void QualityAnalyzer::consume(const uint8_t *bytes, size_t length) noexcept
{
    if (finished_ || bytes == nullptr || length == 0) return;
    const size_t frame_bytes = static_cast<size_t>(frame_bytes_);

    if (carry_length_ > 0) {
        const size_t need = frame_bytes - static_cast<size_t>(carry_length_);
        const size_t take = std::min(need, length);
        std::memcpy(carry_.data() + carry_length_, bytes, take);
        carry_length_ += static_cast<int>(take);
        bytes  += take;
        length -= take;
        if (static_cast<size_t>(carry_length_) < frame_bytes) return;
        consume_frame(carry_.data());
        carry_length_ = 0;
    }

    while (length >= frame_bytes) {
        consume_frame(bytes);
        bytes  += frame_bytes;
        length -= frame_bytes;
    }

    if (length > 0) {
        std::memcpy(carry_.data(), bytes, length);
        carry_length_ = static_cast<int>(length);
    }
}

void QualityAnalyzer::consume_frame(const uint8_t *frame) noexcept
{
    const int channels = format_.channels;
    float mono = 0.0f;

    for (int c = 0; c < channels; ++c) {
        const uint8_t *src = frame + static_cast<size_t>(c) * bytes_per_sample_;
        float x = 0.0f;
        switch (format_.android_pcm_encoding) {
            case kQualityEncodingPcm16: {
                int16_t v;
                std::memcpy(&v, src, sizeof(v));
                or_bits_ |= static_cast<uint16_t>(v);
                x = static_cast<float>(v) * (1.0f / 32768.0f);
                break;
            }
            case kQualityEncodingPcm32: {
                int32_t v;
                std::memcpy(&v, src, sizeof(v));
                or_bits_ |= static_cast<uint32_t>(v);
                x = static_cast<float>(static_cast<double>(v) * (1.0 / 2147483648.0));
                break;
            }
            default: {
                float v;
                std::memcpy(&v, src, sizeof(v));
                x = std::isfinite(v) ? v : 0.0f;
                break;
            }
        }
        mono += x;

        const float magnitude = std::fabs(x);
        dr_sum_sq_[c] += static_cast<double>(x) * x;
        if (magnitude > dr_peak_[c]) dr_peak_[c] = magnitude;

        // Runs of ≥ 3 samples at full scale, counted as samples.
        if (magnitude >= kClipLevel) {
            const uint32_t run = ++clip_run_[c];
            if (run == static_cast<uint32_t>(kClipRun)) {
                clipped_samples_ += kClipRun;
            } else if (run > static_cast<uint32_t>(kClipRun)) {
                ++clipped_samples_;
            }
        } else {
            clip_run_[c] = 0;
        }
    }

    frame_[frame_fill_++] = mono / static_cast<float>(channels);
    if (frame_fill_ == kQualityFftSize) {
        analyse_fft_frame();
        frame_fill_ = 0;
    }

    if (++dr_block_fill_ == dr_block_length_) {
        if (dr_blocks_ < kMaxDrBlocks) {
            const size_t base = static_cast<size_t>(dr_blocks_ * channels);
            for (int c = 0; c < channels; ++c) {
                const double mean_sq = dr_sum_sq_[c] / static_cast<double>(dr_block_length_);
                dr_block_rms_[base + c]  = static_cast<float>(std::sqrt(2.0 * mean_sq));
                dr_block_peak_[base + c] = dr_peak_[c];
            }
            ++dr_blocks_;
        }
        std::fill(dr_sum_sq_.begin(), dr_sum_sq_.end(), 0.0);
        std::fill(dr_peak_.begin(), dr_peak_.end(), 0.0f);
        dr_block_fill_ = 0;
    }

    ++total_frames_;
}

void QualityAnalyzer::complex_fft() noexcept
{
    // Iterative decimation-in-time; inputs are already in bit-reversed order.
    for (int len = 2; len <= kHalf; len <<= 1) {
        const int half = len >> 1;
        const int step = kHalf / len;
        for (int start = 0; start < kHalf; start += len) {
            for (int j = 0; j < half; ++j) {
                const float wr = cos_m_[j * step];
                const float wi = -sin_m_[j * step];
                const int   a  = start + j;
                const int   b  = a + half;
                const float vr = re_[b] * wr - im_[b] * wi;
                const float vi = re_[b] * wi + im_[b] * wr;
                re_[b] = re_[a] - vr;
                im_[b] = im_[a] - vi;
                re_[a] += vr;
                im_[a] += vi;
            }
        }
    }
}

void QualityAnalyzer::analyse_fft_frame() noexcept
{
    // ── Level of the unwindowed mono frame ────────────────────────────────────
    double sum_sq = 0.0;
    for (int n = 0; n < kQualityFftSize; ++n) {
        sum_sq += static_cast<double>(frame_[n]) * frame_[n];
    }
    level_db_sum_ += std::max(kDisplayMinDb, power_to_db(sum_sq / kQualityFftSize));

    // ── Real FFT: pack even/odd samples as one complex sequence ───────────────
    for (int n = 0; n < kHalf; ++n) {
        const int dst = bit_reverse_[n];
        re_[dst] = frame_[2 * n]     * window_[2 * n];
        im_[dst] = frame_[2 * n + 1] * window_[2 * n + 1];
    }
    complex_fft();

    // When the last active MP3 subband borders an empty one, its synthesis filter
    // can leave phase-locked spectral images around 29/32 of Nyquist. A normal
    // low-pass can have the same slope without this mirror relationship.
    constexpr int boundary = kHalf * 29 / 32;
    std::array<std::complex<double>, kMirrorPairs> lower{};

    for (int k = 0; k < kHalf; ++k) {
        const int   j  = (kHalf - k) & (kHalf - 1);
        const float zr = re_[k], zi = im_[k];
        const float cr = re_[j], ci = -im_[j];            // conj(Z[M − k])
        const float er = 0.5f * (zr + cr), ei = 0.5f * (zi + ci);   // even part
        const float or_ = 0.5f * (zi - ci), oi = -0.5f * (zr - cr); // odd part (−i·D/2)
        const float wr = cos_n_[k], wi = -sin_n_[k];       // e^{−2πik/N}
        const float xr = er + wr * or_ - wi * oi;
        const float xi = ei + wr * oi + wi * or_;
        power_[k] = (xr * xr + xi * xi) * power_norm_;
        if (format_.sample_rate_hz == 44'100 && std::abs(k - boundary) <= kMirrorPairs + 1) {
            // Skip adjacent bins (Hann leakage). Multiplication adds the two phases.
            // Normalize per frame so one loud transient cannot dominate the result.
            const int pair = std::abs(k - boundary) - 2;
            if (pair < 0) continue;
            const std::complex<double> bin(xr, xi);
            if (k < boundary) {
                lower[pair] = bin;
            } else {
                const auto product = lower[pair] * bin;
                const double magnitude = std::abs(product);
                if (magnitude > 1e-12) mirror_sum_[pair] += product / magnitude;
            }
        }
    }

    // ── Average spectrum ──────────────────────────────────────────────────────
    for (int k = 0; k < kHalf; ++k) avg_power_sum_[k] += power_[k];

    // ── Spectrogram column ────────────────────────────────────────────────────
    int column;
    if (expected_fft_frames_ > 0) {
        column = static_cast<int>(std::min<int64_t>(
                kQualitySpectrogramColumns - 1,
                fft_frames_ * kQualitySpectrogramColumns / expected_fft_frames_));
    } else {
        // Unknown length: doubling stride, so the whole file always fits.
        int64_t column64 = fft_frames_ / frames_per_column_;
        if (column64 >= kQualitySpectrogramColumns) {
            flush_column();
            merge_column_pairs();
            column64 = fft_frames_ / frames_per_column_;
        }
        column = static_cast<int>(std::min<int64_t>(kQualitySpectrogramColumns - 1, column64));
    }
    if (column != current_column_) {
        flush_column();
        current_column_ = column;
    }
    for (int r = 0; r < kQualitySpectrogramRows; ++r) {
        double row = 0.0;
        for (int k = r * kBinsPerRow; k < (r + 1) * kBinsPerRow; ++k) row += power_[k];
        column_power_[r] += row / kBinsPerRow;
    }
    ++column_frames_;

    // ── Hole test band energies ───────────────────────────────────────────────
    if (hole_bands_ > 0) {
        for (int b = 0; b < hole_bands_; ++b) {
            const int lo = hole_band_lo_bin_[b];
            const int hi = hole_band_hi_bin_[b];
            // Median, not mean: the Hann window leaks a hole's neighbours into
            // its edge bins, which would fill a mean but not the median.
            const int  width = hi - lo;
            const auto first = hole_bin_scratch_.begin();
            std::copy(power_.begin() + lo, power_.begin() + hi, first);
            std::nth_element(first, first + width / 2, first + width);
            hole_band_scratch_[b] = power_to_db(hole_bin_scratch_[static_cast<size_t>(width / 2)]);
        }
        store_hole_row(hole_band_scratch_.data());
    }

    ++fft_frames_;
}

void QualityAnalyzer::flush_column() noexcept
{
    if (column_frames_ <= 0) return;
    float *dst = cell_power_.data() + static_cast<size_t>(current_column_) * kQualitySpectrogramRows;
    for (int r = 0; r < kQualitySpectrogramRows; ++r) {
        dst[r] = static_cast<float>(column_power_[r] / static_cast<double>(column_frames_));
    }
    column_count_[current_column_] = column_frames_;
    std::fill(column_power_.begin(), column_power_.end(), 0.0);
    column_frames_ = 0;
}

void QualityAnalyzer::merge_column_pairs() noexcept
{
    constexpr int kHalfColumns = kQualitySpectrogramColumns / 2;
    for (int c = 0; c < kHalfColumns; ++c) {
        const int64_t n0 = column_count_[2 * c], n1 = column_count_[2 * c + 1];
        float       *dst = cell_power_.data() + static_cast<size_t>(c) * kQualitySpectrogramRows;
        const float *a   = cell_power_.data() + static_cast<size_t>(2 * c) * kQualitySpectrogramRows;
        const float *b   = cell_power_.data() + static_cast<size_t>(2 * c + 1) * kQualitySpectrogramRows;
        for (int r = 0; r < kQualitySpectrogramRows; ++r) {
            const double sum = static_cast<double>(a[r]) * n0 + static_cast<double>(b[r]) * n1;
            dst[r] = (n0 + n1 > 0) ? static_cast<float>(sum / static_cast<double>(n0 + n1)) : 0.0f;
        }
        column_count_[c] = n0 + n1;
    }
    std::fill(cell_power_.begin() + static_cast<std::ptrdiff_t>(kHalfColumns) * kQualitySpectrogramRows,
              cell_power_.end(), 0.0f);
    std::fill(column_count_.begin() + kHalfColumns, column_count_.end(), 0);
    frames_per_column_ *= 2;
    current_column_ = kHalfColumns;
}

void QualityAnalyzer::stretch_columns(int used) noexcept
{
    // Descending, so a source column (always <= its target) is read before
    // anything overwrites it.
    for (int c = kQualitySpectrogramColumns - 1; c >= 0; --c) {
        const int src = c * used / kQualitySpectrogramColumns;
        if (src == c) continue;
        std::memcpy(cell_power_.data() + static_cast<size_t>(c) * kQualitySpectrogramRows,
                    cell_power_.data() + static_cast<size_t>(src) * kQualitySpectrogramRows,
                    sizeof(float) * kQualitySpectrogramRows);
        column_count_[c] = column_count_[src];
    }
}

void QualityAnalyzer::store_hole_row(const float *band_db) noexcept
{
    if (hole_seen_ % hole_stride_ == 0) {
        if (hole_rows_ == kMaxHoleRows) {
            // Keep every other row and halve the sampling rate from now on.
            const size_t width = static_cast<size_t>(hole_bands_);
            for (int64_t i = 1; i < kMaxHoleRows / 2; ++i) {
                std::memcpy(hole_store_.data() + static_cast<size_t>(i) * width,
                            hole_store_.data() + static_cast<size_t>(2 * i) * width,
                            width);
            }
            hole_rows_    = kMaxHoleRows / 2;
            hole_stride_ *= 2;
        }
        if (hole_seen_ % hole_stride_ == 0) {
            uint8_t *row = hole_store_.data() + static_cast<size_t>(hole_rows_) * hole_bands_;
            for (int b = 0; b < hole_bands_; ++b) row[b] = encode_hole(band_db[b]);
            ++hole_rows_;
        }
    }
    ++hole_seen_;
}

// ─────────────────────────────────────────────────────────────────────────────
// Progress / snapshot / result
// ─────────────────────────────────────────────────────────────────────────────

int QualityAnalyzer::progress_permille() const noexcept
{
    if (finished_) return 1000;
    if (format_.expected_frames <= 0) {
        // Unknown length: half-way after four minutes of audio, capped at 950.
        const double reference = 240.0 * format_.sample_rate_hz;
        const double frames    = static_cast<double>(total_frames_);
        return static_cast<int>(std::min(950.0, 950.0 * frames / (frames + reference)));
    }
    const int64_t permille = total_frames_ * 1000 / format_.expected_frames;
    return static_cast<int>(std::min<int64_t>(999, std::max<int64_t>(0, permille)));
}

void QualityAnalyzer::copy_cells_filled(uint8_t *dst, int columns_done) const noexcept
{
    // Short files (fewer FFT frames than columns) skip columns; repeat the
    // previous filled column so the picture has no black stripes.
    int last_filled = -1;
    for (int c = 0; c < kQualitySpectrogramColumns; ++c) {
        uint8_t *out = dst + static_cast<size_t>(c) * kQualitySpectrogramRows;
        if (c < columns_done && column_count_[c] > 0) {
            last_filled = c;
        }
        if (c < columns_done && last_filled >= 0) {
            const float *src = cell_power_.data() + static_cast<size_t>(last_filled) * kQualitySpectrogramRows;
            for (int r = 0; r < kQualitySpectrogramRows; ++r) out[r] = encode_display(power_to_db(src[r]));
        } else {
            std::memset(out, 0, kQualitySpectrogramRows);
        }
    }
}

int QualityAnalyzer::snapshot(uint8_t *cells, size_t cells_length) const noexcept
{
    if (cells == nullptr || cells_length < static_cast<size_t>(kQualitySpectrogramCells)) return -1;
    const int done = finished_ ? kQualitySpectrogramColumns : current_column_;
    copy_cells_filled(cells, done);
    return done;
}

bool QualityAnalyzer::result(float   *features, size_t features_length,
                             uint8_t *cells,    size_t cells_length,
                             uint8_t *average,  size_t average_length) const noexcept
{
    if (!finished_) return false;
    if (features == nullptr || features_length < static_cast<size_t>(kQualityFeatureCount)) return false;
    if (cells == nullptr || cells_length < static_cast<size_t>(kQualitySpectrogramCells)) return false;
    if (average == nullptr || average_length < static_cast<size_t>(kQualityAveragePoints)) return false;

    std::copy(features_.begin(), features_.end(), features);
    copy_cells_filled(cells, kQualitySpectrogramColumns);
    std::copy(average_.begin(), average_.end(), average);
    return true;
}

void QualityAnalyzer::finish() noexcept
{
    if (finished_) return;

    // A file shorter than one FFT frame still gets a (zero-padded) spectrum;
    // otherwise the trailing partial frame is dropped (hop = N, full frames only).
    if (fft_frames_ == 0 && frame_fill_ > 0) {
        std::fill(frame_.begin() + frame_fill_, frame_.end(), 0.0f);
        analyse_fft_frame();
    }
    frame_fill_ = 0;
    flush_column();

    if (expected_fft_frames_ == 0) {
        int used = 0;
        for (int c = 0; c < kQualitySpectrogramColumns; ++c) {
            if (column_count_[c] > 0) used = c + 1;
        }
        if (used > 0 && used < kQualitySpectrogramColumns) stretch_columns(used);
    }

    compute_features();
    finished_ = true;
}

// ─────────────────────────────────────────────────────────────────────────────
// Feature extraction
// ─────────────────────────────────────────────────────────────────────────────

float QualityAnalyzer::compute_hole_ratio(int bandwidth_hz, float floor_db) const noexcept
{
    if (hole_bands_ == 0 || hole_rows_ == 0 || bandwidth_hz < 5'000) return 0.0f;

    // Candidates lie wholly inside [bw − 1500, bw − 250]: the top 250 Hz sit on
    // the slope of a genuine brick wall and must never read as a hole. The
    // "above" neighbours used to confirm a dip reach up to bands centred ≤ bw.
    int hi_first = -1, hi_last = -1, above_last = -1, ref_first = -1, ref_last = -1;
    for (int b = 0; b < hole_bands_; ++b) {
        const double lo_hz  = kHoleStartHz + kHoleBandHz * b;
        const double hi_hz  = lo_hz + kHoleBandHz;
        const double centre = lo_hz + kHoleBandHz / 2.0;
        if (lo_hz >= bandwidth_hz - 1'500.0 && hi_hz <= bandwidth_hz - 250.0) {
            if (hi_first < 0) hi_first = b;
            hi_last = b;
        }
        if (centre <= bandwidth_hz) above_last = b;
        if (centre >= bandwidth_hz - 4'000.0 && centre <= bandwidth_hz - 2'500.0) {
            if (ref_first < 0) ref_first = b;
            ref_last = b;
        }
    }
    if (hi_first < 0 || ref_first < 0) return 0.0f;

    int64_t eligible = 0, holed = 0;
    for (int64_t row = 0; row < hole_rows_; ++row) {
        const uint8_t *codes = hole_store_.data() + static_cast<size_t>(row) * hole_bands_;

        double ref_power = 0.0;
        for (int b = ref_first; b <= ref_last; ++b) {
            ref_power += std::pow(10.0, decode_hole(codes[b]) / 10.0);
        }
        const float ref_db = power_to_db(ref_power / (ref_last - ref_first + 1));
        // A 30 dB drop is only measurable when the reference band sits at least
        // 30 dB above the floor; quieter frames (fades, silence) do not count.
        if (ref_db < floor_db + kHoleDropDb) continue;
        ++eligible;

        // A real dip: far below the reference AND well below the strongest band
        // above it (a falling slope has only weaker bands above).
        for (int b = hi_first; b <= hi_last; ++b) {
            const float level = decode_hole(codes[b]);
            if (level >= ref_db - kHoleDropDb) continue;
            float strongest_above = kMinDb;
            for (int a = b + 1; a <= above_last; ++a) {
                strongest_above = std::max(strongest_above, decode_hole(codes[a]));
            }
            if (strongest_above >= level + kHoleDipDb) {
                ++holed;
                break;
            }
        }
    }
    return eligible > 0 ? static_cast<float>(holed) / static_cast<float>(eligible) : 0.0f;
}

float QualityAnalyzer::compute_dynamic_range() noexcept
{
    if (dr_blocks_ <= 0) return -1.0f;
    const int     channels = format_.channels;
    const int64_t blocks   = dr_blocks_;
    const auto    first    = dr_scratch_.begin();
    const auto    last     = dr_scratch_.begin() + static_cast<std::ptrdiff_t>(blocks);

    double sum = 0.0;
    int    valid = 0;
    for (int c = 0; c < channels; ++c) {
        // RMS of the loudest 20 % of blocks.
        for (int64_t b = 0; b < blocks; ++b) {
            dr_scratch_[static_cast<size_t>(b)] = dr_block_rms_[static_cast<size_t>(b * channels + c)];
        }
        std::sort(first, last, std::greater<float>());
        const int64_t top = std::max<int64_t>(1, std::llround(blocks * 0.2));
        double sum_sq = 0.0;
        for (int64_t b = 0; b < top; ++b) {
            const double v = dr_scratch_[static_cast<size_t>(b)];
            sum_sq += v * v;
        }
        const double rms20 = std::sqrt(sum_sq / static_cast<double>(top));

        // Second-highest block peak (the highest when only one block exists).
        for (int64_t b = 0; b < blocks; ++b) {
            dr_scratch_[static_cast<size_t>(b)] = dr_block_peak_[static_cast<size_t>(b * channels + c)];
        }
        std::sort(first, last, std::greater<float>());
        const double peak2 = dr_scratch_[blocks >= 2 ? 1 : 0];

        if (rms20 > 1e-9 && peak2 > 0.0) {
            sum += 20.0 * std::log10(peak2 / rms20);
            ++valid;
        }
    }
    if (valid == 0) return -1.0f;
    return static_cast<float>(std::max(0L, std::lround(sum / valid)));
}

void QualityAnalyzer::compute_features() noexcept
{
    const int    rate    = format_.sample_rate_hz;
    const double bin_hz  = static_cast<double>(rate) / kQualityFftSize;
    const double nyquist = rate / 2.0;

    // ── Average spectrum in dB (power_ is reused as the per-bin dB array) ─────
    float *avg_db = power_.data();
    for (int k = 0; k < kHalf; ++k) {
        avg_db[k] = (fft_frames_ > 0)
                ? power_to_db(avg_power_sum_[k] / static_cast<double>(fft_frames_))
                : kMinDb;
    }
    for (int p = 0; p < kQualityAveragePoints; ++p) {
        double group = 0.0;
        for (int k = p * kBinsPerPoint; k < (p + 1) * kBinsPerPoint; ++k) {
            group += (fft_frames_ > 0) ? avg_power_sum_[k] / static_cast<double>(fft_frames_) : 0.0;
        }
        average_[p] = encode_display(power_to_db(group / kBinsPerPoint));
    }

    // ── Noise floor: min(p10 above 1 kHz, p10 of the top 10 % of bins) ───────
    int count = 0;
    for (int k = 0; k < kHalf; ++k) {
        if (k * bin_hz > 1'000.0) scratch_[count++] = avg_db[k];
    }
    float p10 = kMinDb, p90 = kMinDb;
    if (count > 0) {
        const auto begin = scratch_.begin();
        const auto end   = scratch_.begin() + count;
        std::nth_element(begin, begin + count / 10, end);
        p10 = scratch_[count / 10];
        std::nth_element(begin, begin + (count * 9) / 10, end);
        p90 = scratch_[(count * 9) / 10];
    }
    // A stopband narrower than 10 % of the band (20 kHz brick wall at 44.1 kHz)
    // hides from the p10 above 1 kHz; the top 10 % of bins finds it.
    const int top_first = (kHalf * 9) / 10;
    const int top_count = kHalf - top_first;
    std::copy(avg_db + top_first, avg_db + kHalf, scratch_.begin());
    std::nth_element(scratch_.begin(), scratch_.begin() + top_count / 10, scratch_.begin() + top_count);
    const float top_p10   = scratch_[static_cast<size_t>(top_count / 10)];
    const float raw_floor = std::min(p10, top_p10);
    const float floor_db  = std::max(kDisplayMinDb, raw_floor);

    // ── Bandwidth: highest bin whose 5-bin smoothed dB clears floor + 12 dB ──
    // When the band above 1 kHz spans < 12 dB above the floor the signal itself
    // fills the band and no floor is observable, so the threshold drops 12 dB
    // below it instead.
    const bool  flat      = raw_floor > kDisplayMinDb && (p90 - raw_floor) < 12.0f;
    const float threshold = flat ? raw_floor - 12.0f : floor_db + 12.0f;
    int bandwidth_hz = 0;
    for (int k = kHalf - 1; k >= 1; --k) {
        const int lo = std::max(0, k - 2);
        const int hi = std::min(kHalf - 1, k + 2);
        float smooth = 0.0f;
        for (int i = lo; i <= hi; ++i) smooth += avg_db[i];
        smooth /= static_cast<float>(hi - lo + 1);
        if (smooth > threshold) {
            bandwidth_hz = static_cast<int>(std::lround(k * bin_hz));
            break;
        }
    }

    // ── Steepness of the cutoff ───────────────────────────────────────────────
    float steepness = 0.0f;
    if (bandwidth_hz > 0) {
        double below = 0.0, above = 0.0;
        int    below_n = 0, above_n = 0;
        const double upper_limit = std::min(bandwidth_hz + 1'000.0, nyquist);
        for (int k = 0; k < kHalf; ++k) {
            const double f = k * bin_hz;
            if (f >= bandwidth_hz - 1'000.0 && f <= bandwidth_hz - 250.0) {
                below += std::max(kDisplayMinDb, avg_db[k]);
                ++below_n;
            } else if (f >= bandwidth_hz + 250.0 && f <= upper_limit) {
                above += std::max(kDisplayMinDb, avg_db[k]);
                ++above_n;
            }
        }
        if (below_n > 0 && above_n > 0) {
            steepness = static_cast<float>(below / below_n - above / above_n);
        }
    }

    // ── Ultrasonic energy (> 22 050 Hz) relative to the total ────────────────
    float ultrasonic_db = kMinDb;
    if (rate > 48'000 && fft_frames_ > 0) {
        double total = 0.0, upper = 0.0;
        for (int k = 0; k < kHalf; ++k) {
            total += avg_power_sum_[k];
            if (k * bin_hz > kUltrasonicHz) upper += avg_power_sum_[k];
        }
        if (total > 0.0 && upper > 0.0) {
            ultrasonic_db = std::max(kMinDb, power_to_db(upper / total));
        }
    }

    // ── Effective bits: trailing zero bits of the OR of every integer sample ─
    int effective_bits = format_.declared_bits;
    const bool is_float = format_.android_pcm_encoding == kQualityEncodingPcmFloat;
    if (!is_float && or_bits_ != 0u) {
        const int container = (format_.android_pcm_encoding == kQualityEncodingPcm16) ? 16 : 32;
        effective_bits = std::min(format_.declared_bits,
                                  std::max(1, container - trailing_zeros(or_bits_)));
    }
    // Digital silence (OR == 0) proves nothing about padding: keep the declared depth.

    const float hole_ratio    = compute_hole_ratio(bandwidth_hz, floor_db);
    const float dynamic_range = compute_dynamic_range();
    const float mean_level    = (fft_frames_ > 0)
            ? static_cast<float>(level_db_sum_ / static_cast<double>(fft_frames_))
            : kDisplayMinDb;

    features_.fill(0.0f);
    features_[kSlotSampleRateHz]       = static_cast<float>(rate);
    features_[kSlotChannels]           = static_cast<float>(format_.channels);
    features_[kSlotDeclaredBits]       = static_cast<float>(format_.declared_bits);
    features_[kSlotEffectiveBits]      = static_cast<float>(effective_bits);
    features_[kSlotDurationSec]        = static_cast<float>(static_cast<double>(total_frames_) / rate);
    features_[kSlotBandwidthHz]        = static_cast<float>(bandwidth_hz);
    features_[kSlotCutoffSteepnessDb]  = steepness;
    features_[kSlotHoleRatio]          = hole_ratio;
    features_[kSlotUltrasonicEnergyDb] = ultrasonic_db;
    features_[kSlotNoiseFloorDb]       = floor_db;
    features_[kSlotDynamicRange]       = dynamic_range;
    features_[kSlotClippedSamples]     = static_cast<float>(clipped_samples_);
    features_[kSlotAnalysedFrames]     = static_cast<float>(total_frames_);
    features_[kSlotMeanLevelDb]        = mean_level;
    features_[kSlotIsFloatSource]      = is_float ? 1.0f : 0.0f;
    double coherence = 0.0;
    for (const auto &sum : mirror_sum_) coherence += std::abs(sum);
    features_[kSlotMirrorCoherence] = fft_frames_ > 0
            ? static_cast<float>(coherence / kMirrorPairs / fft_frames_) : 0.0f;
}
