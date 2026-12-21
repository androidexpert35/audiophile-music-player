// ─────────────────────────────────────────────────────────────────────────────
// quality_analyzer.h
//
// Quality check — pure DSP core that tells a genuine lossless / hi-res file
// apart from an upsampled, bit-padded or lossy-sourced one.
//
// This file is deliberately free of FFmpeg, JNI and Android types so the whole
// analysis can be unit-tested on the host (cpp/tests/quality_analyzer_test.cpp,
// ASan + UBSan). quality_bridge.cpp owns the decoder session and feeds the
// decoded PCM in here; NativeQualityAnalyzer.kt is the Kotlin owner of the
// JNI contract (SPEC §6.2).
//
// ### Input
//
// Interleaved PCM chunks in one of the three shapes FfmpegAudioDecoder emits
// (`DecoderFormat::android_pcm_encoding`):
//
//   2  ENCODING_PCM_16BIT  — int16, sources ≤ 16 bit and every lossy codec.
//   22 ENCODING_PCM_32BIT  — int32, sources of 17–32 bit. A 24-bit FLAC (also
//                            ALAC / WAV 24) arrives here LEFT-JUSTIFIED: the
//                            FFmpeg decoder already shifts the 24 significant
//                            bits to the top of the S32 word (low 8 bits zero),
//                            and `DecoderFormat::bit_depth` reports 24
//                            (`bits_per_raw_sample`). The bit test therefore
//                            counts against the 32-bit container and caps the
//                            result at the declared depth.
//   4  ENCODING_PCM_FLOAT  — 32-bit float sources; no integer view, the bit
//                            test is uninformative (feature slot 14 = 1).
//
// Chunks may end in the middle of a frame; the remainder is carried over.
//
// ### Output (SPEC §6.2 feature vector, 16 floats)
//
//   0 sampleRateHz        1 channels            2 declaredBits
//   3 effectiveBits       4 durationSec         5 bandwidthHz
//   6 cutoffSteepnessDb   7 holeRatio           8 ultrasonicEnergyDb
//   9 noiseFloorDb       10 dynamicRange (−1 when unknown)
//  11 clippedSamples     12 analysedFrames (PCM frames, i.e. samples per
//                           channel, actually consumed)
//  13 meanLevelDb        14 isFloatSource (1 when the decoder delivered float
//                           samples, encoding 4, else 0)
//  15 mirror coherence at the 29/32 subband boundary (44.1 kHz only)
//
// plus a 256 × 128 spectrogram (column-major u8, rows from 0 Hz up) and a
// 512-point average spectrum, both encoded as
// `round((clamp(dB, −120, 0) + 120) / 120 × 255)`.
//
// ### Deliberate deviations from SPEC §6.3 (orchestrator-approved)
//
//   • Noise floor: min(p10 of the average dB above 1 kHz, p10 of the top 10 %
//     of bins below Nyquist), clamped at −120. The SPEC's p10-above-1 kHz alone
//     lands inside the music when the stopband is narrower than 10 % of the
//     band (a 20 kHz brick wall at 44.1 kHz) and cuts the bandwidth short; the
//     top-10 % term finds the stopband there.
//   • Bandwidth fallback: when the spectrum above 1 kHz spans < 12 dB above
//     that floor (p90 − floor) the signal fills the band and no floor is
//     observable, so the threshold becomes floor − 12 dB instead of + 12 dB.
//   • Hole test: per 250 Hz band the MEDIAN bin power (robust to the Hann
//     window leaking the hole's neighbours into its edge bins). Only bands
//     inside [bw − 1500, bw − 250] are candidates, so the filter slope of a
//     genuine brick wall is never mistaken for a hole, and a candidate counts
//     only as a real dip: > 30 dB below the [bw − 4000, bw − 2500] reference
//     AND ≥ 20 dB below the strongest band above it up to bw. The ratio is
//     over frames whose reference band is ≥ 30 dB above the floor (fades and
//     silence cannot show a 30 dB dip).
//   • Steepness means use the average dB clamped at −120.
//   • Unknown length (expected_frames == 0): the spectrogram starts at one
//     FFT frame per column and, whenever the 256 columns fill, merges column
//     pairs and doubles the frames per column; finish() stretches the used
//     columns over all 256. Progress is then an asymptotic estimate.
//
// ### Thread model
//
// Single owner, not thread-safe: every method must be called from the same
// thread (the dedicated quality-analysis thread in the Data layer). No method
// throws; all buffers are allocated once by create().
// ─────────────────────────────────────────────────────────────────────────────

#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <complex>
#include <memory>
#include <string>
#include <vector>

// ─────────────────────────────────────────────────────────────────────────────
// Layout constants shared with the JNI bridge and the Kotlin owner
// ─────────────────────────────────────────────────────────────────────────────

/** Number of floats in the feature vector exchanged with Kotlin (SPEC §6.2). */
inline constexpr int kQualityFeatureCount = 16;

/** Spectrogram columns (time axis); mirrors `Spectrogram.COLUMNS`. */
inline constexpr int kQualitySpectrogramColumns = 256;

/** Spectrogram rows (frequency axis, 0 Hz → Nyquist); mirrors `Spectrogram.ROWS`. */
inline constexpr int kQualitySpectrogramRows = 128;

/** Byte size of the column-major spectrogram cell array. */
inline constexpr int kQualitySpectrogramCells =
        kQualitySpectrogramColumns * kQualitySpectrogramRows;

/** Points of the average spectrum; mirrors `Spectrogram.AVERAGE_POINTS`. */
inline constexpr int kQualityAveragePoints = 512;

/** FFT size and hop (Hann window, hop = N, every frame analysed). */
inline constexpr int kQualityFftSize = 4096;

/** Android `AudioFormat` encodings accepted as input (see header comment). */
inline constexpr int kQualityEncodingPcm16    = 2;
inline constexpr int kQualityEncodingPcmFloat = 4;
inline constexpr int kQualityEncodingPcm32    = 22;

/** Slot indices of the feature vector; the Kotlin owner mirrors these. */
enum QualityFeatureSlot : int {
    kSlotSampleRateHz       = 0,
    kSlotChannels           = 1,
    kSlotDeclaredBits       = 2,
    kSlotEffectiveBits      = 3,
    kSlotDurationSec        = 4,
    kSlotBandwidthHz        = 5,
    kSlotCutoffSteepnessDb  = 6,
    kSlotHoleRatio          = 7,
    kSlotUltrasonicEnergyDb = 8,
    kSlotNoiseFloorDb       = 9,
    kSlotDynamicRange       = 10,
    kSlotClippedSamples     = 11,
    kSlotAnalysedFrames     = 12,
    kSlotMeanLevelDb        = 13,
    kSlotIsFloatSource      = 14,
    kSlotMirrorCoherence    = 15,
};

/**
 * Declared shape of the PCM stream handed to QualityAnalyzer.
 *
 * Mirrors the subset of `DecoderFormat` the analysis needs, plus the expected
 * length used to place frames on the fixed 256-column time axis and to report
 * progress.
 */
struct QualityInputFormat {
    /** Output sample rate of the decoder, in Hz. */
    int     sample_rate_hz       = 0;
    /** Interleaved channel count (1…32). */
    int     channels             = 0;
    /** Source bit depth reported by the decoder (`DecoderFormat::bit_depth`). */
    int     declared_bits        = 0;
    /** One of kQualityEncodingPcm16 / kQualityEncodingPcm32 / kQualityEncodingPcmFloat. */
    int     android_pcm_encoding = 0;
    /**
     * Expected PCM frames (samples per channel) from the container duration;
     * `0` when unknown — the spectrogram then uses the doubling-stride column
     * scheme and progress an asymptotic estimate (never 1000 before finish()).
     */
    int64_t expected_frames      = 0;
};

// ─────────────────────────────────────────────────────────────────────────────
// QualityAnalyzer
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Streams a whole file's PCM once and measures the evidence the Domain
 * classifier needs to judge whether the declared quality is genuine:
 * real bandwidth and how steep its cutoff is, lossy-style spectral holes,
 * ultrasonic energy, the bits actually used, noise floor, dynamic range,
 * clipping and loudness — plus the spectrogram shown to the user.
 *
 * Algorithm (SPEC §6.3): mono float mix for the spectrum, Hann window,
 * N = 4096, hop = N, in-file radix-2 real FFT, power normalised so a
 * full-scale sine reads 0 dBFS; integer OR of every sample for the bit test;
 * TT DR meter (3 s blocks per channel) for the dynamic range.
 *
 * Memory is bounded and allocated once in create(): the per-frame 250 Hz band
 * energies used by the hole test are stored as 1 dB u8 codes and decimated by
 * two whenever the store fills, so arbitrarily long files keep a fixed budget.
 */
class QualityAnalyzer final {
public:
    /**
     * Validates [format] and allocates every buffer the analysis needs.
     *
     * @param format     Declared PCM shape; rejected when the encoding is not
     *                   one of the three supported or a field is out of range.
     * @param error_out  Optional human-readable reason when creation fails.
     * @return           A ready analyzer, or nullptr (never throws).
     */
    static std::unique_ptr<QualityAnalyzer> create(
            const QualityInputFormat &format,
            std::string              *error_out = nullptr) noexcept;

    ~QualityAnalyzer();

    QualityAnalyzer(const QualityAnalyzer &)            = delete;
    QualityAnalyzer &operator=(const QualityAnalyzer &) = delete;

    /**
     * Feeds the next chunk of interleaved PCM bytes. Partial frames at the
     * end of the chunk are carried into the next call. Ignored after finish().
     */
    void consume(const uint8_t *bytes, size_t length) noexcept;

    /**
     * Ends the stream: flushes the last spectrogram column, fills empty
     * columns, and computes the feature vector and the average spectrum.
     * Idempotent.
     */
    void finish() noexcept;

    /** True once finish() has run. */
    bool finished() const noexcept { return finished_; }

    /**
     * Progress in permille: consumed / expected frames, capped at 999 until
     * finish() (then 1000). With an unknown length an asymptotic estimate
     * (half-way after four minutes of audio, never above 950) keeps it moving.
     */
    int progress_permille() const noexcept;

    /** PCM frames (samples per channel) consumed so far. */
    int64_t consumed_frames() const noexcept { return total_frames_; }

    /**
     * Copies the spectrogram columns completed so far into [cells]
     * (column-major, kQualitySpectrogramCells bytes); columns not yet reached
     * are written as 0.
     *
     * @return Number of completed columns (256 after finish()), or −1 when
     *         [cells] is null or shorter than kQualitySpectrogramCells.
     */
    int snapshot(uint8_t *cells, size_t cells_length) const noexcept;

    /**
     * Copies the final result. Only valid after finish().
     *
     * @param features  kQualityFeatureCount floats (layout in the header comment).
     * @param cells     kQualitySpectrogramCells bytes, column-major.
     * @param average   kQualityAveragePoints bytes.
     * @return false when finish() has not run or a buffer is null / too short.
     */
    bool result(float   *features, size_t features_length,
                uint8_t *cells,    size_t cells_length,
                uint8_t *average,  size_t average_length) const noexcept;

private:
    explicit QualityAnalyzer(const QualityInputFormat &format) noexcept;

    /** Allocates and precomputes every table; false on allocation failure. */
    bool allocate() noexcept;

    /** Processes one complete interleaved PCM frame. */
    void consume_frame(const uint8_t *frame) noexcept;

    /** Runs the FFT on the filled mono frame and accumulates every spectral statistic. */
    void analyse_fft_frame() noexcept;

    /** In-place radix-2 complex FFT of size N/2 over re_/im_. */
    void complex_fft() noexcept;

    /** Moves the open spectrogram column into cell_power_. */
    void flush_column() noexcept;

    /** Unknown length: merges column pairs into 0…127 and doubles frames per column. */
    void merge_column_pairs() noexcept;

    /** Unknown length, at finish(): spreads the [used] columns over all 256. */
    void stretch_columns(int used) noexcept;

    /** Encodes the cells into [dst], copying the previous filled column into gaps. */
    void copy_cells_filled(uint8_t *dst, int columns_done) const noexcept;

    /** Stores the band energies of one FFT frame for the hole test. */
    void store_hole_row(const float *band_db) noexcept;

    float compute_hole_ratio(int bandwidth_hz, float floor_db) const noexcept;
    float compute_dynamic_range() noexcept;
    void  compute_features() noexcept;

    // ── Declared format ──────────────────────────────────────────────────────
    QualityInputFormat format_{};
    int                bytes_per_sample_ = 0;
    int                frame_bytes_      = 0;
    int64_t            expected_fft_frames_ = 0;

    // ── Partial-frame carry between chunks ───────────────────────────────────
    std::array<uint8_t, 32 * 4> carry_{};
    int                         carry_length_ = 0;

    // ── FFT state ────────────────────────────────────────────────────────────
    std::vector<float> window_;        ///< periodic Hann, N
    std::vector<float> frame_;         ///< mono mix being filled, N
    int                frame_fill_ = 0;
    std::vector<float> re_, im_;       ///< complex work buffers, N/2
    std::vector<float> cos_m_, sin_m_; ///< twiddles of the N/2 complex FFT
    std::vector<float> cos_n_, sin_n_; ///< twiddles of the real-FFT split, N/2 + 1
    std::vector<int>   bit_reverse_;   ///< permutation for N/2
    std::vector<float> power_;         ///< normalised power, N/2 bins
    float              power_norm_ = 0.0f;
    std::vector<double> avg_power_sum_;///< Σ power per bin, N/2
    int64_t            fft_frames_ = 0;
    // Phase sums for mirrored pairs 2..8 bins either side of the subband edge.
    static constexpr int kMirrorPairs = 7;
    std::array<std::complex<double>, kMirrorPairs> mirror_sum_{};

    // ── Spectrogram ──────────────────────────────────────────────────────────
    std::vector<float>   cell_power_;  ///< mean power per cell, 256 × 128, column-major
    std::array<int64_t, kQualitySpectrogramColumns> column_count_{};  ///< FFT frames per column (0 = empty)
    std::vector<double>  column_power_;///< Σ row power of the open column, 128
    int64_t              column_frames_ = 0;
    int                  current_column_ = 0;
    int64_t              frames_per_column_ = 1;  ///< unknown-length mode only

    // ── Hole test (bounded store of 250 Hz band energies, 11 kHz → 22.05 kHz) ─
    int                  hole_bands_ = 0;
    std::vector<int>     hole_band_lo_bin_, hole_band_hi_bin_;
    std::vector<float>   hole_band_scratch_;
    std::vector<float>   hole_bin_scratch_;  ///< one band's bin powers, for the median
    std::vector<uint8_t> hole_store_;
    int64_t              hole_rows_   = 0;
    int64_t              hole_stride_ = 1;
    int64_t              hole_seen_   = 0;

    // ── Bit test ─────────────────────────────────────────────────────────────
    uint32_t or_bits_ = 0;

    // ── Dynamic range (TT DR, 3 s blocks per channel) ────────────────────────
    int64_t             dr_block_length_ = 0;
    int64_t             dr_block_fill_   = 0;
    std::vector<double> dr_sum_sq_;    ///< per channel, open block
    std::vector<float>  dr_peak_;      ///< per channel, open block
    std::vector<float>  dr_block_rms_; ///< [block][channel], RMS × √2
    std::vector<float>  dr_block_peak_;///< [block][channel]
    std::vector<float>  dr_scratch_;   ///< one channel's blocks, sorted in finish()
    int64_t             dr_blocks_ = 0;

    // ── Clipping ─────────────────────────────────────────────────────────────
    std::vector<uint32_t> clip_run_;   ///< per channel
    int64_t               clipped_samples_ = 0;

    // ── Level / totals ───────────────────────────────────────────────────────
    double  level_db_sum_ = 0.0;
    int64_t total_frames_ = 0;

    // ── Result ───────────────────────────────────────────────────────────────
    bool                                    finished_ = false;
    std::array<float, kQualityFeatureCount> features_{};
    std::array<uint8_t, kQualityAveragePoints> average_{};
    std::vector<float>                      scratch_;  ///< percentile work, N/2
};
