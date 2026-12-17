#pragma once

#include <algorithm>
#include <array>
#include <cmath>
#include <complex>

namespace adaptive {

/** Estimates restoration strength from decoded PCM and gently expands lossless transients. */
class Restoration {
public:
    /**
     * Starts a fresh analysis timeline after opening or repositioning a stream.
     * @param sampleRate PCM sampling rate in Hz.
     * @param channels Number of interleaved PCM channels.
     * @param lossy True to analyze for SUE, false to expand lossless PCM in place.
     */
    void reset(int sampleRate, int channels, bool lossy) {
        *this = Restoration{};
        if (sampleRate <= 0 || channels <= 0 || channels > kMaxChannels) return;
        channels_ = channels;
        lossy_ = lossy;
        spectrumSupported_ = sampleRate >= 32000;
        windowFrames_ = std::max(1, lossy ? sampleRate / 50 : sampleRate / 5 * 2);
        const float windowSeconds = static_cast<float>(windowFrames_) / sampleRate;
        confidenceAttack_ = -std::expm1(-windowSeconds / 2.4f);
        confidenceRelease_ = -std::expm1(-windowSeconds / 0.60f);
        cutoffRate_ = -std::expm1(-windowSeconds / 0.32f);
        fastRate_ = smoothingRate(sampleRate, 0.003f);
        slowRate_ = smoothingRate(sampleRate, 0.075f);
        holdFrames_ = std::max(1, sampleRate / 40);
        attackRate_ = smoothingRate(sampleRate, lossy ? 0.080f : 0.001f);
        releaseRate_ = smoothingRate(sampleRate, lossy ? 0.150f : 0.035f);
        if (lossy && spectrumSupported_) {
            sampleRate_ = sampleRate;
            for (int i = 0; i < kSize / 2; ++i) {
                roots_[i] = std::polar(1.0f, -2.0f * kPi * i / kSize);
            }
        }
    }

    /**
     * Carries analysis and gain smoothing across consecutive PCM blocks.
     * @param interleaved Writable interleaved float PCM. Lossy analysis only reads it.
     * @param frames Number of complete frames available at interleaved.
     */
    void process(float* interleaved, int frames) {
        if (!interleaved || channels_ == 0) return;
        for (int frame = 0; frame < frames; ++frame, interleaved += channels_) {
            if (lossy_) {
                if (spectrumSupported_) analyzeLossy(interleaved);
            } else {
                expand(interleaved);
            }
        }
    }

    /** @return Current smoothed SUE intensity in [0, 1], or zero in lossless mode. */
    float intensity() const { return intensity_; }

private:
    static constexpr int kMaxChannels = 64;
    static constexpr float kSilencePower = 1.0e-8f; // -80 dBFS
    static constexpr float kMaxBoost = 0.3335214f; // +2.5 dB as gain above unity
    static constexpr float kPi = 3.141592654f;

    // One fixed Hann-windowed FFT per 20 ms. Alternating channels avoids
    // mid-channel cancellation on wide or polarity-inverted recordings.
    static constexpr int kSize = 512;
    using Bin = std::complex<float>;
    std::array<Bin, kSize / 2> roots_{};
    std::array<Bin, kSize> spectrum_{};
    int sampleRate_ = 0;
    int analysisChannel_ = 0;

    static float smoothingRate(int sampleRate, float seconds) {
        return -std::expm1(-1.0f / (sampleRate * seconds));
    }

    static float unit(float value) { return std::clamp(value, 0.0f, 1.0f); }

    // Estimate a sustained spectral edge, not the original mastering intent.
    // Ratios below are conservative heuristics, not perceptual thresholds.
    float spectralEdge() {
        for (int i = 1, reversed = 0; i < kSize; ++i) {
            int bit = kSize / 2;
            while (reversed & bit) {
                reversed ^= bit;
                bit >>= 1;
            }
            reversed ^= bit;
            if (i < reversed) std::swap(spectrum_[i], spectrum_[reversed]);
        }
        for (int half = 1; half < kSize; half *= 2) {
            const int stride = kSize / (2 * half);
            for (int base = 0; base < kSize; base += 2 * half) {
                for (int i = 0; i < half; ++i) {
                    const Bin odd = spectrum_[base + i + half] * roots_[i * stride];
                    spectrum_[base + i + half] = spectrum_[base + i] - odd;
                    spectrum_[base + i] += odd;
                }
            }
        }
        std::array<float, 21> bands{};
        float total = 0.0f;
        for (int bin = 1; bin < kSize / 2; ++bin) {
            const int band = bin * sampleRate_ / (kSize * 1000);
            if (band >= static_cast<int>(bands.size())) break;
            const float power = std::norm(spectrum_[bin]);
            total += power;
            bands[band] += power;
        }
        if (total < kSilencePower * kSize * kSize) return 0.0f;

        // Require energy in three adjacent bands below the edge. A single
        // harmonic, a gradual treble slope or a narrow notch is weak evidence.
        // Leave a transition band for encoder roll-off and FFT leakage.
        float best = 0.0f;
        float above = 0.0f;
        for (int edge = std::min(19, sampleRate_ / 2000 - 2); edge >= 9; --edge) {
            above += bands[edge + 1];
            const float below = std::min({bands[edge - 1], bands[edge - 2], bands[edge - 3]});
            if (below <= total * 0.0001f) continue;
            const float contrast = unit((0.10f - above / below) / 0.09f);
            const float support = unit((below / total - 0.0001f) / 0.001f);
            const float missing = unit((20.0f - edge) / 5.0f);
            best = std::max(best, contrast * support * missing);
        }
        return best;
    }

    static float analysisSample(float sample) {
        // Keep malformed PCM from poisoning the persistent detectors.
        return std::isfinite(sample) ? std::clamp(sample, -4.0f, 4.0f) : 0.0f;
    }

    void analyzeLossy(const float* pcm) {
        float framePower = 0.0f;
        for (int channel = 0; channel < channels_; ++channel) {
            const float sample = analysisSample(pcm[channel]);
            framePower += sample * sample;
        }
        if (framesInWindow_ < kSize) {
            const int i = framesInWindow_;
            const float cosine = i < kSize / 2 ? roots_[i].real() : -roots_[i - kSize / 2].real();
            spectrum_[i] = analysisSample(pcm[analysisChannel_]) * (0.5f - 0.5f * cosine);
        }

        windowPower_ += framePower;
        if (channels_ == 2) {
            const float side = analysisSample(pcm[0]) - analysisSample(pcm[1]);
            sidePower_ += 0.5f * side * side;
        }
        fastPower_ += fastRate_ * (framePower / channels_ - fastPower_);
        if (++framesInWindow_ == windowFrames_) updateSpectrum();

        // Decay through a pause even if the last complete window held loud audio.
        const float gate = unit((fastPower_ - kSilencePower) / (9.0f * kSilencePower));
        const float target = gate * targetIntensity_;
        intensity_ += (target > intensity_ ? attackRate_ : releaseRate_)
                * (target - intensity_);
    }

    void updateSpectrum() {
        targetIntensity_ = 0.0f;
        if (windowPower_ > kSilencePower * windowFrames_ * channels_) {
            const float cutoff = spectralEdge();
            const float width = unit(sidePower_ / windowPower_);
            smoothedCutoff_ += cutoffRate_ * (cutoff - smoothedCutoff_);
            updateConfidence(unit(smoothedCutoff_ * 2.0f));
            targetIntensity_ = smoothedCutoff_ * confidence_ * (1.0f - 0.45f * width);
        } else {
            updateConfidence(0.0f);
            smoothedCutoff_ += cutoffRate_ * -smoothedCutoff_;
        }
        analysisChannel_ = (analysisChannel_ + 1) % channels_;
        clearWindow();
    }

    void expand(float* pcm) {
        float peak = 0.0f;
        for (int channel = 0; channel < channels_; ++channel) {
            peak = std::max(peak, std::abs(analysisSample(pcm[channel])));
        }

        // A shared peak envelope keeps stereo and multichannel imaging intact.
        const float power = peak * peak;
        fastPower_ += fastRate_ * (power - fastPower_);
        // A 20 Hz sine has power peaks 25 ms apart. Hold the envelope
        // through a full power cycle so bass does not retrigger expansion
        // every half-wave. Follow its decay smoothly after the hold.
        if (fastPower_ >= heldPower_) {
            heldPower_ = fastPower_;
            remainingHold_ = holdFrames_;
        } else if (remainingHold_ > 0) {
            --remainingHold_;
        } else {
            heldPower_ += releaseRate_ * (fastPower_ - heldPower_);
        }
        slowPower_ += slowRate_ * (heldPower_ - slowPower_);
        windowPeakPower_ = std::max(windowPeakPower_, power);
        windowPower_ += power;
        if (++framesInWindow_ == windowFrames_) updateCrest();

        // Use the transient envelope for the -30 dBFS floor so a quiet bed
        // remains unchanged while a sufficiently loud transient can still open the gate.
        const float gate = unit((fastPower_ - 0.001f) / 0.003f);
        const float transient = unit((fastPower_ - 1.20f * slowPower_) /
                                     (2.0f * slowPower_ + kSilencePower));
        const float target = kMaxBoost * gate * confidence_ * transient;
        boost_ += (target > boost_ ? attackRate_ : releaseRate_) * (target - boost_);
        if (boost_ > 0.0f) {
            const float gain = 1.0f + boost_;
            for (int channel = 0; channel < channels_; ++channel) pcm[channel] *= gain;
        }
    }

    void updateCrest() {
        const float averagePower = windowPower_ / windowFrames_;
        float compressed = 0.0f;
        if (averagePower > kSilencePower) {
            const float crestSquared = windowPeakPower_ / averagePower;
            // Blend out by ~9 dB of crest so lively material retains its existing dynamics.
            compressed = unit((8.0f - crestSquared) / 5.0f);
        }
        updateConfidence(compressed);
        clearWindow();
    }

    void updateConfidence(float observed) {
        confidence_ += (observed > confidence_ ? confidenceAttack_ : confidenceRelease_)
                * (observed - confidence_);
    }

    void clearWindow() {
        framesInWindow_ = 0;
        windowPower_ = 0.0f;
        windowPeakPower_ = 0.0f;
        sidePower_ = 0.0f;
    }

    int channels_ = 0;
    int windowFrames_ = 0;
    int framesInWindow_ = 0;
    bool lossy_ = false;
    bool spectrumSupported_ = false;
    float fastRate_ = 0.0f;
    float slowRate_ = 0.0f;
    float attackRate_ = 0.0f;
    float releaseRate_ = 0.0f;
    float fastPower_ = 0.0f;
    float slowPower_ = 0.0f;
    float heldPower_ = 0.0f;
    int holdFrames_ = 0;
    int remainingHold_ = 0;
    float windowPower_ = 0.0f;
    float windowPeakPower_ = 0.0f;
    float sidePower_ = 0.0f;
    float confidence_ = 0.0f;
    float confidenceAttack_ = 0.0f;
    float confidenceRelease_ = 0.0f;
    float cutoffRate_ = 0.0f;
    float smoothedCutoff_ = 0.0f;
    float targetIntensity_ = 0.0f;
    float intensity_ = 0.0f;
    float boost_ = 0.0f;
};

} // namespace adaptive
