// ─────────────────────────────────────────────────────────────────────────────
// quality_bridge.cpp
//
// Quality check — JNI bridge for NativeQualityAnalyzer.kt (SPEC §6.2).
//
// Opens its OWN FfmpegAudioDecoder session (force_pcm = false) for the file
// under analysis and streams `read_pcm` chunks into the pure-DSP
// QualityAnalyzer. It never touches a playback session, the libusb sink or the
// DSD path: DSD sessions are rejected right after open (DSD is out of scope).
//
// ### Handles
//
// Every handle is a heap QualityHandle registered in a process-wide set; each
// entry point looks the handle up before touching it, so a stale, double-closed
// or forged value is rejected instead of dereferenced. Handles are single-owner
// and not thread-safe (the Kotlin side drives them from one dedicated
// low-priority thread); the registry mutex only protects the set itself.
//
// ### Duration
//
// FfmpegAudioDecoder exposes no duration, yet the spectrogram's fixed time
// axis and the progress value need the expected length up front. A second,
// demux-only avformat context reads it; `/proc/self/fd/<n>` trampoline paths
// are read through a dup()'d descriptor with pread() (same reason as in
// ffmpeg_bridge.cpp: re-opening the path loses the SAF grant), so the probe
// never moves the decoder's file position.
//
// Never throws through JNI; never logs file paths or URIs.
// ─────────────────────────────────────────────────────────────────────────────

#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <cerrno>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <unordered_set>
#include <vector>

#include <fcntl.h>
#include <sched.h>
#include <sys/resource.h>
#include <sys/stat.h>
#include <unistd.h>

extern "C" {
#include <libavformat/avformat.h>
#include <libavutil/mem.h>
}

#include "fd_trampoline_path.h"
#include "ffmpeg_audio_decoder.h"
#include "quality_analyzer.h"

#define QLOG_TAG "QualityAnalyzer"
#define QLOGD(...) __android_log_print(ANDROID_LOG_DEBUG, QLOG_TAG, __VA_ARGS__)
#define QLOGW(...) __android_log_print(ANDROID_LOG_WARN,  QLOG_TAG, __VA_ARGS__)

namespace {

/** Bytes pulled from the decoder per read_pcm call. */
constexpr int kChunkBytes = 64 * 1024;

/** Consecutive recoverable decode errors tolerated before the run fails. */
constexpr int kMaxConsecutiveErrors = 64;

constexpr int kProbeBufferBytes = 65536;

/** Last failure of nativeOpen / nativeStep on this thread (consumed once). */
thread_local std::string g_last_error;

void set_last_error(const char *message) noexcept {
    try { g_last_error = message; } catch (...) {}
}

/** One analysis run: the private decoder session plus the DSP state. */
struct QualityHandle {
    std::unique_ptr<FfmpegAudioDecoder> decoder;
    std::unique_ptr<QualityAnalyzer>    analyzer;
    std::vector<uint8_t>                chunk;
    std::vector<uint8_t>                cells;   ///< snapshot / result staging, 256 × 128
    int                                 consecutive_errors = 0;
    bool                                failed             = false;
};

std::mutex                         g_registry_mutex;
std::unordered_set<QualityHandle*> g_registry;

/** Returns the live handle for [value], or nullptr when it is not registered. */
QualityHandle *lookup(jlong value) noexcept {
    if (value == 0) return nullptr;
    auto *handle = reinterpret_cast<QualityHandle *>(static_cast<intptr_t>(value));
    std::lock_guard<std::mutex> lock(g_registry_mutex);
    return g_registry.count(handle) != 0 ? handle : nullptr;
}

// ── Duration probe ───────────────────────────────────────────────────────────

struct ProbeIo {
    int     fd   = -1;
    int64_t pos  = 0;
    int64_t size = -1;
};

int probe_read(void *opaque, uint8_t *buf, int buf_size) {
    auto *io = static_cast<ProbeIo *>(opaque);
    if (io == nullptr || io->fd < 0 || buf_size <= 0) return AVERROR(EINVAL);
    ssize_t n;
    do {
        n = pread(io->fd, buf, static_cast<size_t>(buf_size), io->pos);
    } while (n < 0 && errno == EINTR);
    if (n < 0) return AVERROR(errno);
    if (n == 0) return AVERROR_EOF;
    io->pos += n;
    return static_cast<int>(n);
}

int64_t probe_seek(void *opaque, int64_t offset, int whence) {
    auto *io = static_cast<ProbeIo *>(opaque);
    if (io == nullptr || io->fd < 0) return AVERROR(EINVAL);
    if ((whence & AVSEEK_SIZE) != 0) return io->size >= 0 ? io->size : AVERROR(ENOSYS);
    int64_t target;
    switch (whence & ~AVSEEK_FORCE) {
        case SEEK_SET: target = offset;            break;
        case SEEK_CUR: target = io->pos + offset;  break;
        case SEEK_END:
            if (io->size < 0) return AVERROR(ENOSYS);
            target = io->size + offset;
            break;
        default:       return AVERROR(EINVAL);
    }
    if (target < 0) return AVERROR(EINVAL);
    io->pos = target;
    return target;
}

/**
 * Reads the container duration of [path] in microseconds without decoding.
 *
 * @return The duration, or 0 when it cannot be determined (the analysis then
 *         runs with an unknown length).
 */
int64_t probe_duration_us(const char *path) noexcept {
    AVFormatContext *fmt = nullptr;
    AVIOContext     *avio = nullptr;
    ProbeIo          io;

    const int trampoline_fd = parse_fd_trampoline_path(path);
    int rc;
    if (trampoline_fd >= 0) {
        io.fd = fcntl(trampoline_fd, F_DUPFD_CLOEXEC, 0);
        if (io.fd < 0) return 0;
        struct stat st = {};
        io.size = (fstat(io.fd, &st) == 0 && S_ISREG(st.st_mode))
                  ? static_cast<int64_t>(st.st_size) : -1;
        auto *buffer = static_cast<uint8_t *>(av_malloc(kProbeBufferBytes));
        if (buffer != nullptr) {
            avio = avio_alloc_context(buffer, kProbeBufferBytes, 0, &io,
                                      &probe_read, nullptr, &probe_seek);
            if (avio == nullptr) av_free(buffer);
        }
        fmt = (avio != nullptr) ? avformat_alloc_context() : nullptr;
        if (fmt == nullptr) {
            if (avio != nullptr) {
                av_freep(&avio->buffer);
                avio_context_free(&avio);
            }
            close(io.fd);
            return 0;
        }
        avio->seekable = (io.size >= 0) ? AVIO_SEEKABLE_NORMAL : 0;
        fmt->pb     = avio;
        fmt->flags |= AVFMT_FLAG_CUSTOM_IO;
        rc = avformat_open_input(&fmt, nullptr, nullptr, nullptr);
    } else {
        rc = avformat_open_input(&fmt, path, nullptr, nullptr);
    }

    int64_t duration_us = 0;
    if (rc >= 0 && fmt != nullptr) {
        if (fmt->duration == AV_NOPTS_VALUE || fmt->duration <= 0) {
            avformat_find_stream_info(fmt, nullptr);
        }
        if (fmt->duration != AV_NOPTS_VALUE && fmt->duration > 0) {
            duration_us = fmt->duration;
        }
    }

    // avformat_open_input frees the context on failure; close only when open.
    if (rc >= 0) avformat_close_input(&fmt);
    else if (fmt != nullptr) avformat_free_context(fmt);
    if (avio != nullptr) {
        av_freep(&avio->buffer);
        avio_context_free(&avio);
    }
    if (io.fd >= 0) close(io.fd);
    return duration_us;
}

/** Longest duration taken at face value; anything above is treated as unknown. */
constexpr double kMaxDurationUs = 48.0 * 3600.0 * 1e6;

/**
 * Converts the probed duration into expected PCM frames, or 0 (unknown) when
 * the duration is missing, non-finite or implausible (> 48 h), so the
 * double → int64 cast can never overflow.
 */
int64_t expected_frames_for(int64_t duration_us, int sample_rate_hz) noexcept {
    if (duration_us <= 0 || sample_rate_hz <= 0) return 0;
    const double us = static_cast<double>(duration_us);
    if (!std::isfinite(us) || us > kMaxDurationUs) return 0;
    const double frames = us * sample_rate_hz / 1e6;
    if (!std::isfinite(frames) || frames < 1.0) return 0;
    return static_cast<int64_t>(frames);
}

/**
 * Puts the calling (analysis) thread back at background priority.
 *
 * `FfmpegAudioDecoder::open` goes through `ffmpeg_session_open`, which raises the
 * caller to the playback decode priority (nice -16) because playback opens on its
 * pump thread. The analysis thread is created at THREAD_PRIORITY_BACKGROUND (nice
 * 10) and must stay there, or a full-file decode would compete with the playback
 * and USB threads. Failures are logged and ignored.
 */
void restore_background_priority() noexcept {
    constexpr int kAndroidPriorityBackground = 10;  // android.os.Process.THREAD_PRIORITY_BACKGROUND
    if (setpriority(PRIO_PROCESS, static_cast<id_t>(gettid()), kAndroidPriorityBackground) != 0) {
        QLOGW("restore_background_priority: setpriority failed (errno %d)", errno);
    }
}

/** Lets the calling (analysis) thread run on every CPU again; failures are logged and ignored. */
void release_decode_affinity() noexcept {
    const long cpus = sysconf(_SC_NPROCESSORS_CONF);
    cpu_set_t all;
    CPU_ZERO(&all);
    const long limit = std::min<long>(cpus > 0 ? cpus : CPU_SETSIZE, CPU_SETSIZE);
    for (long cpu = 0; cpu < limit; ++cpu) CPU_SET(static_cast<int>(cpu), &all);
    if (sched_setaffinity(0, sizeof(all), &all) != 0) {
        QLOGW("release_decode_affinity: sched_setaffinity failed (errno %d)", errno);
    }
}

}  // namespace

// ─────────────────────────────────────────────────────────────────────────────
// JNI entry points — com.androidexpert35.audiophilemusicplayer.data.quality.NativeQualityAnalyzer
// ─────────────────────────────────────────────────────────────────────────────

extern "C" JNIEXPORT jlong JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_quality_NativeQualityAnalyzer_nativeOpen(
    JNIEnv *env, jclass, jstring jpath)
{
    g_last_error.clear();
    if (jpath == nullptr) {
        set_last_error("no source path");
        return 0;
    }
    const char *path = env->GetStringUTFChars(jpath, nullptr);
    if (path == nullptr) {
        set_last_error("could not read the source path");
        return 0;
    }

    const int64_t duration_us = probe_duration_us(path);

    std::string decoder_error;
    std::unique_ptr<FfmpegAudioDecoder> decoder =
            FfmpegAudioDecoder::open(path, /*force_pcm=*/false, &decoder_error);
    env->ReleaseStringUTFChars(jpath, path);

    // open() raised this thread to playback decode priority and pinned it to the
    // cluster chosen for real-time playback decode (often the faster cores), also
    // when it then failed. The analysis is background work on its own
    // low-priority thread: restore its priority and hand the scheduler every CPU
    // back instead of competing with playback. Playback threads are untouched.
    restore_background_priority();
    release_decode_affinity();

    if (decoder == nullptr) {
        QLOGW("nativeOpen: decoder open failed");
        set_last_error(decoder_error.empty() ? "decoder open failed" : decoder_error.c_str());
        return 0;
    }

    const DecoderFormat &fmt = decoder->format();
    if (fmt.is_dsd) {
        set_last_error("DSD sources are not analysed");
        return 0;
    }

    QualityInputFormat input;
    input.sample_rate_hz       = fmt.sample_rate_hz;
    input.channels             = fmt.channel_count;
    input.declared_bits        = fmt.bit_depth;
    input.android_pcm_encoding = fmt.android_pcm_encoding;
    input.expected_frames      = expected_frames_for(duration_us, fmt.sample_rate_hz);

    std::string analyzer_error;
    std::unique_ptr<QualityAnalyzer> analyzer = QualityAnalyzer::create(input, &analyzer_error);
    if (analyzer == nullptr) {
        QLOGW("nativeOpen: analyzer rejected %dHz %dch enc=%d bits=%d",
              input.sample_rate_hz, input.channels, input.android_pcm_encoding, input.declared_bits);
        set_last_error(analyzer_error.empty() ? "analyzer init failed" : analyzer_error.c_str());
        return 0;
    }

    QualityHandle *handle = nullptr;
    try {
        auto owned = std::make_unique<QualityHandle>();
        owned->decoder  = std::move(decoder);
        owned->analyzer = std::move(analyzer);
        owned->chunk.resize(kChunkBytes);
        owned->cells.resize(kQualitySpectrogramCells);
        handle = owned.get();
        std::lock_guard<std::mutex> lock(g_registry_mutex);
        g_registry.insert(handle);
        owned.release();
    } catch (...) {
        set_last_error("out of memory allocating the analysis handle");
        return 0;
    }

    QLOGD("nativeOpen: %dHz %dch enc=%d bits=%d expected_frames=%lld",
          input.sample_rate_hz, input.channels, input.android_pcm_encoding,
          input.declared_bits, static_cast<long long>(input.expected_frames));
    return static_cast<jlong>(reinterpret_cast<intptr_t>(handle));
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_quality_NativeQualityAnalyzer_nativeConsumeLastError(
    JNIEnv *env, jclass)
{
    std::string message;
    message.swap(g_last_error);
    return env->NewStringUTF(message.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_quality_NativeQualityAnalyzer_nativeStep(
    JNIEnv *, jclass, jlong value, jint budget_ms)
{
    QualityHandle *h = lookup(value);
    if (h == nullptr) {
        set_last_error("invalid analysis handle");
        return -1;
    }
    if (h->failed) return -1;
    if (h->analyzer->finished()) return 1000;

    const auto budget   = std::chrono::milliseconds(std::max(1, std::min<int>(budget_ms, 60'000)));
    const auto deadline = std::chrono::steady_clock::now() + budget;

    do {
        const int n = h->decoder->read_pcm(h->chunk.data(), static_cast<int>(h->chunk.size()));
        if (n > 0) {
            h->consecutive_errors = 0;
            h->analyzer->consume(h->chunk.data(), static_cast<size_t>(n));
        } else if (n == kDecoderEof) {
            h->analyzer->finish();
            QLOGD("nativeStep: done after %lld frames",
                  static_cast<long long>(h->analyzer->consumed_frames()));
            return 1000;
        } else if (++h->consecutive_errors > kMaxConsecutiveErrors) {
            h->failed = true;
            QLOGW("nativeStep: giving up after %d consecutive decode errors", kMaxConsecutiveErrors);
            set_last_error("decode error");
            return -1;
        }
    } while (std::chrono::steady_clock::now() < deadline);

    return h->analyzer->progress_permille();
}

extern "C" JNIEXPORT jint JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_quality_NativeQualityAnalyzer_nativeSnapshot(
    JNIEnv *env, jclass, jlong value, jbyteArray jcells)
{
    QualityHandle *h = lookup(value);
    if (h == nullptr || jcells == nullptr) return -1;
    if (env->GetArrayLength(jcells) < kQualitySpectrogramCells) return -1;

    const int done = h->analyzer->snapshot(h->cells.data(), h->cells.size());
    if (done < 0) return -1;
    env->SetByteArrayRegion(jcells, 0, kQualitySpectrogramCells,
                            reinterpret_cast<const jbyte *>(h->cells.data()));
    return done;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_quality_NativeQualityAnalyzer_nativeResult(
    JNIEnv *env, jclass, jlong value, jfloatArray jfeatures, jbyteArray jcells, jbyteArray javerage)
{
    QualityHandle *h = lookup(value);
    if (h == nullptr || h->failed || jfeatures == nullptr || jcells == nullptr || javerage == nullptr) {
        return JNI_FALSE;
    }
    if (env->GetArrayLength(jfeatures) < kQualityFeatureCount ||
        env->GetArrayLength(jcells)    < kQualitySpectrogramCells ||
        env->GetArrayLength(javerage)  < kQualityAveragePoints) {
        return JNI_FALSE;
    }

    float   features[kQualityFeatureCount];
    uint8_t average[kQualityAveragePoints];
    if (!h->analyzer->result(features, kQualityFeatureCount,
                             h->cells.data(), h->cells.size(), average, sizeof(average))) {
        return JNI_FALSE;
    }
    env->SetFloatArrayRegion(jfeatures, 0, kQualityFeatureCount, features);
    env->SetByteArrayRegion(jcells, 0, kQualitySpectrogramCells,
                            reinterpret_cast<const jbyte *>(h->cells.data()));
    env->SetByteArrayRegion(javerage, 0, kQualityAveragePoints,
                            reinterpret_cast<const jbyte *>(average));
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_androidexpert35_audiophilemusicplayer_data_quality_NativeQualityAnalyzer_nativeClose(
    JNIEnv *, jclass, jlong value)
{
    if (value == 0) return;
    auto *handle = reinterpret_cast<QualityHandle *>(static_cast<intptr_t>(value));
    {
        std::lock_guard<std::mutex> lock(g_registry_mutex);
        if (g_registry.erase(handle) == 0) return;   // unknown or already closed
    }
    delete handle;   // closes the private decoder session
}
