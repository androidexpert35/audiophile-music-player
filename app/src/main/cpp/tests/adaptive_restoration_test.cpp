#include "../adaptive_restoration.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <vector>

namespace {

constexpr int kRate = 48000;
constexpr int kChannels = 2;
constexpr int kDuration = 6;
constexpr int kTransientStart = 3 * kRate;
constexpr float kTwoPi = 6.283185307f;

void check(bool passed, const char* message) {
    if (!passed) {
        std::fprintf(stderr, "%s\n", message);
        std::exit(EXIT_FAILURE);
    }
}

std::vector<float> makeSignal(float frequency, bool transients, int rate = kRate, float scale = 1.0f) {
    std::vector<float> pcm(rate * kDuration * kChannels);
    for (int frame = 0; frame < static_cast<int>(pcm.size()) / kChannels; ++frame) {
        const float amplitude = transients && frame > 3 * rate && frame < 3 * rate + rate / 5
                ? 0.30f : 0.10f;
        const float sample = scale * amplitude * std::sin(kTwoPi * frequency * frame / rate);
        pcm[frame * kChannels] = sample;
        pcm[frame * kChannels + 1] = -0.5f * sample;
    }
    return pcm;
}

void processPartitioned(adaptive::Restoration& stage, std::vector<float>& pcm) {
    constexpr std::array<int, 6> kChunks{1, 512, 17, 2007, 960, 67};
    const int frames = static_cast<int>(pcm.size()) / kChannels;
    int offset = 0;
    for (int chunk = 0; offset < frames; ++chunk) {
        const int length = std::min(frames - offset, kChunks[chunk % kChunks.size()]);
        stage.process(pcm.data() + offset * kChannels, length);
        offset += length;
    }
}

bool sameBytes(const std::vector<float>& left, const std::vector<float>& right) {
    return left.size() == right.size() &&
           std::memcmp(left.data(), right.data(), left.size() * sizeof(float)) == 0;
}

// Repeat a deterministic pink-spectrum block with a known upper edge.
// Bin-aligned partials make the reference periodic across block boundaries.
std::vector<float> bandLimited(int rate, int cutoff) {
    constexpr int size = 1024;
    std::array<float, size> block{};
    for (int bin = 1; bin * rate < cutoff * size; ++bin) {
        const double phase = bin * bin * 0.731;
        for (int i = 0; i < size; ++i) {
            block[i] += 0.05 * std::sin(6.283185307179586 * i * bin / size + phase) / std::sqrt(bin);
        }
    }
    std::vector<float> pcm(rate * kDuration * kChannels);
    for (int i = 0; i < rate * kDuration; ++i) {
        pcm[i * 2] = block[i % size];
        pcm[i * 2 + 1] = -block[i % size];
    }
    return pcm;
}

void checkLossyAnalysis() {
    const auto source = bandLimited(kRate, 15000);
    auto wholePcm = source;
    auto partitionedPcm = source;
    adaptive::Restoration whole;
    adaptive::Restoration partitioned;
    whole.reset(kRate, kChannels, true);
    partitioned.reset(kRate, kChannels, true);
    whole.process(wholePcm.data(), kRate * kDuration);
    processPartitioned(partitioned, partitionedPcm);
    check(sameBytes(wholePcm, source) && sameBytes(partitionedPcm, source),
          "Lossy analysis must leave PCM byte-identical");
    check(whole.intensity() == partitioned.intensity(), "Lossy result depends on block sizes");
    check(whole.intensity() > 0.20f && whole.intensity() <= 1.0f,
          "Band-limited signal should request restoration");

    for (const int rate : {44100, 96000}) {
        auto comparison = bandLimited(rate, 15000);
        whole.reset(rate, kChannels, true);
        whole.process(comparison.data(), rate * kDuration);
        check(std::abs(whole.intensity() - partitioned.intensity()) < 0.24f,
              "The same spectral content should produce similar intensity across rates");
    }

    auto tone = makeSignal(3200.0f, false);
    whole.reset(kRate, kChannels, true);
    whole.process(tone.data(), kRate * kDuration);
    check(whole.intensity() < 0.01f, "An isolated tone is not evidence of a codec cutoff");
    auto full = bandLimited(kRate, 22000);
    whole.reset(kRate, kChannels, true);
    whole.process(full.data(), kRate * kDuration);
    check(whole.intensity() < 0.01f, "Full bandwidth should suppress restoration");

    auto high = makeSignal(15000.0f, false);
    whole.reset(kRate, kChannels, true);
    check(whole.intensity() == 0.0f, "Reset must clear accumulated intensity");
    whole.process(high.data(), kRate * kDuration);
    check(whole.intensity() < 0.01f, "A bright signal should suppress enhancement");

    std::vector<float> silence(kRate * kChannels, 0.0f);
    whole.process(silence.data(), kRate);
    partitioned.process(silence.data(), kRate);
    check(partitioned.intensity() < 0.01f, "Previous audio must not maintain SUE during silence");
    check(std::all_of(silence.begin(), silence.end(), [](float sample) { return sample == 0.0f; }),
          "Lossy analysis must preserve silence");
}

void checkLosslessExpansion() {
    const auto source = makeSignal(1000.0f, true);
    auto wholePcm = source;
    auto partitionedPcm = source;
    adaptive::Restoration whole;
    adaptive::Restoration partitioned;
    whole.reset(kRate, kChannels, false);
    partitioned.reset(kRate, kChannels, false);
    whole.process(wholePcm.data(), kRate * kDuration);
    processPartitioned(partitioned, partitionedPcm);
    check(sameBytes(wholePcm, partitionedPcm), "Lossless result depends on block sizes");
    check(whole.intensity() == 0.0f, "Lossless expansion must not request SUE");

    float maxGain = 1.0f;
    float previousGain = 1.0f;
    for (int frame = 0; frame < kRate * kDuration; ++frame) {
        const int offset = frame * kChannels;
        check(wholePcm[offset + 1] == -0.5f * wholePcm[offset], "Stereo gain must be linked");
        if (std::abs(source[offset]) < 0.001f) continue;
        const float gain = wholePcm[offset] / source[offset];
        check(gain >= 0.999999f && gain <= 1.333523f, "Gain outside safe expansion range");
        check(std::abs(gain - previousGain) < 0.02f, "Expansion gain should ramp smoothly");
        if (frame == kTransientStart - 1) check(gain == 1.0f, "Steady tone should have settled");
        previousGain = gain;
        maxGain = std::max(maxGain, gain);
    }
    check(maxGain > 1.10f, "Dense material with a transient should receive audible expansion");

    auto afterReset = source;
    whole.reset(kRate, kChannels, false);
    whole.process(afterReset.data(), kRate * kDuration);
    check(sameBytes(wholePcm, afterReset), "Reset must clear lossless detector and gain history");

    for (int hz : {20, 40, 80, 120}) {
        auto bass = makeSignal(static_cast<float>(hz), false);
        const auto reference = bass;
        whole.reset(kRate, kChannels, false);
        whole.process(bass.data(), kRate * kDuration);
        check(sameBytes(bass, reference), "Sustained bass must not retrigger expansion");
    }

    auto quiet = makeSignal(1000.0f, true, kRate, 0.10f);
    const auto untouchedQuiet = quiet;
    whole.reset(kRate, kChannels, false);
    whole.process(quiet.data(), kRate * kDuration);
    check(sameBytes(quiet, untouchedQuiet), "Transients below -30 dBFS should pass unchanged");

    std::vector<float> dynamic(kRate * kChannels, 0.0f);
    for (int frame = 0; frame < kRate; frame += 480) {
        dynamic[frame * kChannels] = 0.7f;
        dynamic[frame * kChannels + 1] = -0.35f;
    }
    const auto untouched = dynamic;
    whole.reset(kRate, kChannels, false);
    whole.process(dynamic.data(), kRate);
    check(sameBytes(untouched, dynamic), "Sparse dynamic material and silence should pass unchanged");
}

} // namespace

int main() {
    checkLossyAnalysis();
    checkLosslessExpansion();
}
