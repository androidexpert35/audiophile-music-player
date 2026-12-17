#include "usb_session_transport.h"

#include <android/log.h>
#include <string>

#include "usb_driver_context.h"

static constexpr const char *TRANSPORT_TAG = "UsbAudioBridge";

#define TRLOGD(...) __android_log_print(ANDROID_LOG_DEBUG, TRANSPORT_TAG, __VA_ARGS__)
#define TRLOGI(...) __android_log_print(ANDROID_LOG_INFO,  TRANSPORT_TAG, __VA_ARGS__)
#define TRLOGE(...) __android_log_print(ANDROID_LOG_ERROR, TRANSPORT_TAG, __VA_ARGS__)

int usb_transport_prepare(UsbDriverContext *ctx, const char *log_tag) noexcept
{
    if (ctx == nullptr) return -2;

    if (!ctx->transfer_pool) {
        TRLOGE("%s: transfer pool not allocated — call nativeAllocateTransferPool first",
               log_tag);
        return -2;
    }

    // ── Ring buffer ──────────────────────────────────────────────────────────
    const auto &config = ctx->transfer_pool->config();
    const auto ring_bytes = usb_transport_ring_bytes(
            config.sample_rate_hz, config.bytes_per_audio_frame);
    std::string ring_error;
    ctx->ring_buffer = SpscRingBuffer::create(ring_bytes, &ring_error);
    if (!ctx->ring_buffer) {
        TRLOGE("%s: SpscRingBuffer::create failed — %s", log_tag, ring_error.c_str());
        return -3;
    }
    const auto bytes_per_second = static_cast<uint64_t>(config.sample_rate_hz) *
            config.bytes_per_audio_frame;
    TRLOGI("%s: %zu KiB ring holds %.0f ms at %u frames/s × %u bytes/frame",
           log_tag, ring_bytes / 1024U,
           1000.0 * static_cast<double>(ring_bytes) / bytes_per_second,
           config.sample_rate_hz, config.bytes_per_audio_frame);

    // ── Attach ring to the transfer pool ─────────────────────────────────────
    // From this point the ISO callback pops audio bytes from the ring on every
    // completed transfer (or outputs silence when the ring is empty).
    ctx->transfer_pool->attach_ring_buffer(ctx->ring_buffer.get());
    TRLOGD("%s: ring buffer attached to transfer pool", log_tag);

    // ── libusb event thread ──────────────────────────────────────────────────
    // Prepare the thread before submitting. It stays behind its startup gate
    // until the submission batch finishes, even if a callback is already due.
    std::string evt_error;
    ctx->event_thread = LibusbEventThread::create(ctx->usb_ctx, &evt_error);
    if (!ctx->event_thread) {
        TRLOGE("%s: LibusbEventThread::create failed — %s", log_tag, evt_error.c_str());
        ctx->transfer_pool->attach_ring_buffer(nullptr);
        ctx->ring_buffer.reset();
        return -4;
    }
    TRLOGI("%s: event thread started", log_tag);

    return 0;
}

void usb_transport_abort(UsbDriverContext *ctx) noexcept
{
    if (ctx == nullptr) return;
    ctx->event_thread.reset();
    if (ctx->transfer_pool) {
        ctx->transfer_pool->attach_ring_buffer(nullptr);
    }
    ctx->ring_buffer.reset();
}
