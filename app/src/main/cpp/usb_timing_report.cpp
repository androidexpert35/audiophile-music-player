#include "usb_timing_history.h"

#include <algorithm>
#include <exception>
#include <jni.h>
#include <locale>
#include <mutex>
#include <sstream>

namespace usb_timing {
namespace {

constexpr int64_t kBeforeMarkerUs = 30'000'000;
constexpr int64_t kAfterMarkerUs = 5'000'000;

// A retained timeline owns only observations and survives release of the audio session.
struct Registry {
    std::mutex mutex;
    std::shared_ptr<History> latest;
    std::shared_ptr<History> marked;
    int64_t marked_us = 0;
};

Registry &registry() {
    static Registry instance;
    return instance;
}

int64_t mark_history() {
    auto &state = registry();
    const std::lock_guard lock(state.mutex);
    if (!state.latest) return 0;
    const int64_t last_us = state.latest->last_completion_us();
    const int64_t marker_us = now_us();
    if (last_us == 0 || marker_us - last_us > kBeforeMarkerUs) return 0;
    state.marked = state.latest;
    state.marked_us = marker_us;
    return state.marked_us;
}

std::string report(int64_t marker_us) {
    std::shared_ptr<History> history;
    {
        auto &state = registry();
        const std::lock_guard lock(state.mutex);
        if (marker_us != 0 && marker_us != state.marked_us) return {};
        history = marker_us == 0 ? state.latest : state.marked;
    }
    if (!history) return {};

    const int64_t last_us = history->last_completion_us();
    const int64_t current_us = now_us();
    const int64_t origin_us = marker_us != 0 ? marker_us : (last_us != 0 ? last_us : current_us);
    const int64_t end_us = marker_us == 0 ? origin_us :
            std::min(current_us, marker_us + kAfterMarkerUs);
    std::ostringstream out;
    out.imbue(std::locale::classic());
    out << "Direct USB timing (" << (marker_us == 0 ? "latest session" : "marked stutter")
        << ", 100 ms buckets, time relative to "
        << (marker_us == 0 ? "last completion" : "marker") << ")\n";
    if (marker_us != 0 && current_us < marker_us + kAfterMarkerUs) {
        out << "The five-second post-marker window is still in progress.\n";
    }
    if (last_us != 0) out << "last_completion_age_ms=" << (current_us - last_us) / 1000 << '\n';
    history->append_report(out, origin_us, origin_us - kBeforeMarkerUs, end_us);
    return out.str();
}

} // namespace

void select_history(const std::shared_ptr<History> &history) noexcept {
    auto &state = registry();
    const std::lock_guard lock(state.mutex);
    state.latest = history;
}

} // namespace usb_timing

extern "C" JNIEXPORT jlong JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_playback_usb_UsbTimingDiagnostics_nativeMark(
        JNIEnv *, jobject) {
    return usb_timing::mark_history();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_playback_usb_UsbTimingDiagnostics_nativeSnapshot(
        JNIEnv *env, jobject, jlong marker_us) {
    try {
        const auto text = usb_timing::report(marker_us);
        return env->NewStringUTF(text.c_str());
    } catch (const std::exception &) {
        return nullptr;
    }
}
