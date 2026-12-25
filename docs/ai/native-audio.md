# Native Audio — C++/JNI, FFmpeg, libusb, DSD/DoP

> Part of the Audiophile AI guide. Start at [`/AGENTS.md`](../../AGENTS.md).
> Kotlin-side orchestration is in [`playback.md`](playback.md). Platform ceilings and
> the rationale behind every constraint here are in
> [`/docs/BIT_PERFECT_LIMITATIONS.md`](../BIT_PERFECT_LIMITATIONS.md) — read it before
> changing anything in this layer.

The native layer (`app/src/main/cpp/`) is the heart of bit-perfect playback. It is
C++17, built with CMake, and exposed to Kotlin via JNI. **Audio correctness is
load-bearing here** — a careless change silently degrades sound quality without a
compile error.

---

## Pipeline (Step-15 architecture)

Legacy `AudioTrack` output is severed from the FFmpeg decode path. Decoded PCM/DSD now
flows:

```
FfmpegAudioDecoder (IAudioDecoder)
   └─ DecoderToRingBridge (pump thread)
        └─ SpscRingBuffer
             └─ IsoTransferPool ISO callback → USB DAC (libusb UAC2)
```

When an app-owned PCM enhancement is active, the transport branch is:

```
FFmpegDecoder → SUE / Hi-Res / explicit SoXR → equalizer (Kotlin-owned loop, float32)
   └─ EngineSwapBridge.nativeWriteToRingBuffer
        └─ finite clamp + direct-USB volume + S32LE packing
             └─ SpscRingBuffer → IsoTransferPool → USB DAC (libusb UAC2)
```

A seek that exists before the pump attaches (track reload from a settings
toggle, resume after pause-time sink release) must be applied with
`nativeSeekUsbDecoder` **before** `nativeAttachUsbEngine`: the attach pre-fills
the ring from the decoder's current position, so
a post-attach seek audibly replays the start of the track before jumping to the
target. Both `LibusbPcmAudioSink.play()` and `LibusbDsdAudioSink.play()` follow
this order.

`nativeStartPlayback()` prepares the ring and event thread but does not submit PCM
transfers into an empty ring. The native decoder-pump route submits after its prefill;
the enhanced writer submits after one queue of audio or earlier at EOF. Both
preload the OUT buffers before submitting any slot. The event thread waits
outside libusb for the entire initial batch, including partial failure, so an
early callback cannot queue later audio ahead of the first batch. Release the
startup gate on every submission path and when stopping without playback.
The enhanced selector
must negotiate an exact Type-I PCM four-byte subslot. The writer honours the
endpoint's advertised valid-bit resolution (for example 24-in-32) by clearing low
padding bits. The endpoint selector returns both `bSubslotSize` and
`bBitResolution` to Kotlin so telemetry reports the post-DSP USB precision rather
than the decoder's original source depth. It must never copy raw IEEE-float bytes
into an integer UAC endpoint.

Key source files:
- `i_audio_decoder.h` — pure C++ decoder interface.
- `ffmpeg_session.h` — the single non-JNI FFmpeg session API. Both output engines
  delegate open/read/seek/close to this boundary.
- `ffmpeg_audio_decoder.{h,cpp}` — thin `IAudioDecoder` adapter over `FfmpegSession`.
- `ffmpeg_bridge.cpp` / `ffmpeg_bridge_stub.cpp` — full vs. stub JNI bridge (see below).
- `fd_trampoline_path.h` — recognises the `/proc/self/fd/<n>` paths Kotlin produces
  for `content://` tracks. Such a source is opened through a `dup()`ed descriptor and
  a custom `AVIOContext` (`pread` + session-local cursor), **never** by re-opening the
  path: a path re-open is re-checked by MediaProvider's FUSE layer under the app's uid,
  where `READ_MEDIA_AUDIO` does not cover `.dsf`/`.dff` — that is what made every
  SAF-granted DSD file fail with `EACCES` ("avformat_open_input: Permission denied")
  while MediaStore FLAC on the same volume played. Do not "simplify" this back to a
  path open. See [`/docs/BIT_PERFECT_LIMITATIONS.md`](../BIT_PERFECT_LIMITATIONS.md) §7.
- `cpu_affinity_policy.{h,cpp}` — decode-load classification (host-testable) and
  CPU cluster pinning / priority for the decode thread.
- `decoder_to_ring_bridge.{h,cpp}` — pump thread (decoder → ring buffer).
- `audio_gain.h` — the single quadratic UI-position → gain taper shared by the
  decoder pump (`set_volume`) and the enhanced float writer
  (`nativeWriteToRingBuffer`). Never reimplement the taper locally.
- `usb_handle_validation.h` — shared jlong handle validation (MTE/HWASan-safe
  tagged-pointer contract) with the per-bridge error-sentinel bounds; the
  bridges `static_assert` their error codes against it.
- `jni_global_ref.h` — RAII global-ref holder for native callbacks; releases the
  ref when the callback object is destroyed, not when it fires (EOF is not
  guaranteed to fire).
- `pcm_wire_formatter.{h,cpp}` / `usb_pcm_wire_format.h` — shared PCM gain,
  quantisation, endpoint-valid-bit rounding, and explicit little-endian packing for
  both the decoder pump and enhanced writer.
- `usb_playback_state.{h,cpp}` / `usb_producer_coordinator.{h,cpp}` — legal session
  transitions and single-producer ownership during start, seek, fallback, and teardown.
- `spsc_ring_buffer.cpp` — lock-free single-producer/single-consumer buffer.
- `usb_session_transport.{h,cpp}` — shared ring-buffer + libusb-event-thread
  bring-up/rollback used by both `nativeStartPlayback` and
  `nativeStartDsdPlayback` (transfer submission stays per-session).
- `usb_audio_bridge.cpp`, `usb_device_controller.cpp`, `usb_iso_transfer_pool.cpp`,
  `usb_teardown.cpp`, `libusb_event_thread.cpp` — libusb UAC2 transfer + lifecycle.
- `usb_packet_clock.h` — fixed-point frame scheduling. Resolve speed, endpoint
  payload and interval from the selected alternate, including on DoP fallback.
  The 32-slot queue requests 16 units of 125 µs per transfer (64 ms total).
  Full-speed interval 1 and high-speed intervals 1–4 are supported. An async
  alternate with explicit feedback uses a bounded IN read and rejects malformed,
  out-of-capacity or out-of-range updates (±1%). After 250 ms of scheduled
  audio without valid feedback the clock returns to nominal, retaining phase.
  Stop feedback before draining OUT and wait for IN completion before freeing
  the pool. Do not treat implicit feedback audio as a clock word.
- `usb_session_transport.h` sizes the ring for 500 ms of wire audio rounded
  to a power of two (64 KiB to 16 MiB). PCM producers target 128 ms of
  read-ahead plus decoder chunk granularity to bound software volume latency.
  Initial Native DSD read-ahead is bounded during the fallback window.
  During seek, the producer requests discard and the sole consumer advances
  the read cursor. Only reset a stopped ring with no concurrent consumer.
- `usb_timing_history.{h,cpp}` and `usb_timing_report.cpp` — preallocated,
  per-pool timing history and JNI export. The OUT callback updates 100 ms
  buckets using lock-free atomics. Rows contain callback and resubmit timing,
  ring occupancy, active slots, cumulative byte loss and errors, and feedback.
  JNI retains only the diagnostic history so exporting after teardown does not
  borrow a live USB context.
- `uac2_descriptor_parser.cpp`, `uac2_dsd_detector.cpp` — UAC2 parsing + DSD capability.
- `uac2_clock_control.{h,cpp}` — the ONLY encoder of the UAC2 SET_CUR clock
  transfer (bmRequestType `0x21`, Interface recipient), plus Clock Source
  discovery. The descriptor walk returns both the `bClockID` and the Audio
  Control `bInterfaceNumber` (composite BT/USB DACs do not keep Audio Control
  at interface 0). Session setup tries the parsed `bClockID` first and then the
  other Clock Source entities the descriptor **declares** (multi-clock DACs put
  an internal PLL next to an S/PDIF or word-clock source, and the first
  descriptor is not always the one feeding the USB stream); the UAC2 reference
  default (1) is used only when the walk finds no Clock Source at all —
  **never** add speculative IDs, and never append a bare 1 behind a parsed ID:
  a SET_CUR to a non-existent clock entity stalls EP0 and, on XMOS/FiiO
  firmware, wedges the control pipe until the DAC is re-plugged (field bug:
  distortion after rapid track skips). Each candidate is retried
  `kClockSetAttemptsPerId` times with a `kClockRetryDelayMs` pause, so a DAC
  still re-locking its PLL from the previous track's teardown is not mistaken
  for one refusing the rate. Only after that is a clock-set failure fatal for
  the libusb PCM session; the Kotlin factory then falls back to AudioTrack
  rather than stream against an unprogrammed PLL — a correct but audibly
  degraded outcome, which is why the transient must be retried rather than
  reported. Every clock transfer (setup, DSD switch, teardown soft-reset) must
  go through this module.
- `dop_formatter.cpp`, `native_dsd_formatter.cpp`, `dsd_playback_manager.cpp` —
  DoP encoding, native DSD_U32LE formatting, and native-DSD→DoP automatic fallback.
- `engine_swap_bridge.cpp` — JNI for `ACTION_USB_DEVICE_ATTACHED` hot-plug engine swap
  and the enhanced float32-to-S32LE direct-ring writer.
- `sue_bridge.cpp` — JNI implementation of the Sonic Upscaling Enhancer (SUE): builds an
  `libavfilter` lavfi graph (≥2× oversampled harmonic excitation tuned near the codec's
  expected low-pass cutoff, high-band contouring, stereo widening gated to
  AGGRESSIVE/MODERATE profiles only, soft low-pass, true-peak limiter, anti-alias
  downsample back to the target carrier) for lossy-compressed sources only. The
  sample-smoothed blend applies only the difference between processed and dry
  PCM before limiting. A second abuffer carries per-frame strength. Feed and
  flush both sources together. The intensity matrix lives both here (`PROFILE_MATRIX`) and in `SueProfileResolver.kt` —
  keep them in sync. Kotlin counterpart is `SueBridge`/`SueStage` — see
  [`playback.md`](playback.md).

- `adaptive_restoration.h` — per-session PCM analysis before processing. SUE
  checks one 512-point Hann FFT every 20 ms at 32 kHz and above. Three
  adjacent occupied bands must support the edge. Below 32 kHz the blend
  stays dry. The shared limiter and any negotiated rate conversion still run.
  Remaster uses 400 ms crest estimates and linked fast/slow envelopes. A
  25 ms peak hold prevents repeated bass triggers before peak attenuation,
  SoXR and limiting. Both graphs use `alimiter` with `latency=1` to compensate
  for lookahead and flush the last 5 ms at EOF before the Kotlin EQ.
  Confidence rises over 2.4 s and falls over 0.6 s. Reset on seek or track change.
  Resample-only and bypass routes skip analysis. No library reads or stored state.

The Kotlin counterparts live in `data/playback/native_/` (`FFmpegDecoder`,
`AudioTrackSink`, `DsdPipelineInfo`, `PipelinePathReport`, …) and
`data/playback/usb/`.

Raw DSD seeks use a two-stage exact-position contract: `av_seek_frame` first
lands on the preceding DSF/DSDIFF packet boundary, then `ffmpeg_bridge.cpp`
converts the remaining timestamp delta to channel-aligned DSD bytes and trims
that prefix from the first normalized post-seek spill. Do not remove the trim or
seek accuracy will regress to the container block size.

### Native ownership and state model

`UsbDriverContext` is the session aggregate and owns the libusb handle, transfer
pool, ring, event thread, playback-state machine, producer coordinator, and optional
DSD fallback manager. Ownership is one-way: JNI entry points borrow the context;
the context owns transport resources; `UsbProducerCoordinator` holds the sole
non-owning producer pointer and is shared with that producer only to make detach safe.

The legal happy paths are:

```
Created → Configured → Priming → StreamingPcm
Created → Configured → Priming → StreamingNativeDsd
Created → Configured → Priming → StreamingDop
StreamingNativeDsd → SwitchingToDop → Priming → StreamingDop
any live state → Stopping → Stopped
```

Illegal cross-mode transitions fail closed. Teardown first quiesces the producer,
then drains/cancels transfers, joins the event thread, and only then destroys the
pool/ring/libusb resources.

### PCM volume and wire precision

The UI supplies a position in `[0, 1]`; native code applies one quadratic taper
(`gain = position²`). There is no hidden pre-amplifier. At position `1.0`, integer
PCM follows an exact integer-only unity path.

`PcmWireFormatter` is the only PCM-to-USB quantisation boundary:

- S16 is widened before gain. Under attenuation, precision is retained in the low
  bits of the 32-bit USB subslot instead of being requantised to `int16_t`.
- S32 and float enhanced output use the same rounding, clamp, valid-bit mask, and
  explicit little-endian writer.
- A 24-valid-bit endpoint clears only its eight declared padding bits; a 32-valid-bit
  endpoint retains all available attenuation precision.
- Buffer shape and capacity are validated before any destination byte is written.

Full volume can therefore be sample-exact for an unprocessed PCM path. Software
attenuation is not mathematically bit-perfect relative to the source, but it is
performed once at the maximum precision the negotiated DAC container exposes.

Because position `1.0` is the *only* bit-perfect position, the stored level is
part of the bit-perfect contract, not a cosmetic preference. Levels persist per
DAC under `KEY_USB_VOLUME_PCT_PREFIX + sha256(vendor:product:serial|name)`;
`UsbVolumeController.seedVolumePct()` seeds any device with no stored level from
the pre-1.1 global key (`LEGACY_KEY_USB_VOLUME_PCT`) before falling back to
`DEFAULT_USB_VOLUME_PCT`. Never drop that read: shipping the per-device keys
without it reset every upgrading listener to the default, which silently
inserted a −8.9 dB digital multiply into the one path whose purpose is to avoid
one.

### DSD transport selection and fallback

DoP-only DACs start directly in DoP with the correct `DSD bit rate / 16` carrier;
they no longer provoke a Native DSD STALL as a mode-selection mechanism. When both
targets exist, Native DSD starts at `DSD bit rate / 32`. A detected early STALL:

1. stops and joins the sole decoder producer;
2. drains all ISO callbacks before touching the ring or pool;
3. allocates a new transfer pool for the DoP endpoint at exactly twice the native
   USB frame rate and validates endpoint microframe bandwidth;
4. switches alt-setting, replaces the drained pool, seeds valid marker-bearing DoP
   silence, and restarts the same producer in DoP mode;
5. updates the state machine and Kotlin telemetry only after submissions succeed.

Incomplete DSD input frames are carried into the next decoder read; no tail bytes
are silently discarded. DoP marker phase is chained across every formatted chunk.

### Silence is format-dependent — never memset(0) an audio buffer

`IsoTransferPool` writes `silence_byte()` — not a literal `0` — wherever it has no
audio: the buffers pre-filled at allocation, the tail of a partial underrun, a
fully empty ring, and the pre-playback window before a ring is attached.

- PCM and DoP idle at `kPcmSilenceByte` (`0x00`), the pool default. A marker-less
  zero DoP frame drops the DAC back to PCM, which is silence.
- **Native DSD idles at `kNativeDsdSilenceByte` (`0x69`).** A 1-bit stream encodes
  amplitude as the density of ones, so a run of `0x00` is a full-scale *negative
  DC*, not silence. `nativeStartDsdPlayback` calls `set_silence_byte()` once the
  transport is known and before the cold-boot burst, which also re-primes the
  already-allocated buffers. Bit order is irrelevant — `0x96` is equally balanced.

Getting this wrong is not subtle: the pool submits all N transfers before the
decoder pump produces its first byte, so the DAC receives ~100 ms of DC and steps
its output rail. DACs with an internal DSD soft-mute (XMOS, e.g. FiiO KA5) hide
it; Cirrus-based dongles (Snowsky Tiny B) reproduce it as a loud tick at the start
of every DSD track. It is at full analogue scale whatever the volume setting says,
because `DecoderToRingBridge` deliberately never applies the volume multiply to a
1-bit stream.

---

## Build (CMake — `app/src/main/cpp/CMakeLists.txt`)

- **Two-mode build, by feature detection:**
  - If `app/src/main/jniLibs/<ABI>/libavformat.so` exists → the **full bridge** compiles
    (FFmpeg + Step-15 + USB sources), linking `avformat avcodec avfilter swresample
    avutil libusb`.
  - Otherwise → the **stub** (`ffmpeg_bridge_stub.cpp`) compiles so the APK still
    assembles; decoding fails at runtime with a clear `FFmpegDecoderException`.
- **ABIs shipped:** `arm64-v8a`, `x86_64` (set in `app/build.gradle.kts`).
- **STL:** `c++_shared`, `-std=c++17`, hidden visibility, function/data sections.
  Release adds `-O3 -flto`. Warnings: `-Wall -Wextra -Werror=return-type`.
- **SoX resampler is embedded in ARM64 FFmpeg** (`--enable-libsoxr`) and used via the lavfi
  `aresample=...:resampler=soxr:precision=33` graph. There is **no** separate soxr JNI
  bridge — resampling lives inside the decoder's lavfi graph. The checked-in x86_64
  libswresample lacks SoXR. Graphs that request it fail configuration on that ABI.
  Run `NativeDspChainTest` on ARM64. On a compatible emulator, install the debug APK
  with `adb install -r --abi arm64-v8a`, install the test APK with `adb install -r -t`,
  then use `adb shell am instrument --abi arm64-v8a` with the class filter.
- **Single Source of Truth layout:** shared libs → `jniLibs/<ABI>/lib<name>.so`,
  headers → `cpp/include/` (ABI-agnostic). Drop `.so` files in and rebuild; CMake
  auto-detects.

> The `prebuilt/` FFmpeg tree is intentionally **excluded from version control**. CI is
> expected to rebuild FFmpeg from pinned sources (audio-only config) so upstream
> security patches are tracked. See `app/src/main/cpp/prebuilt/README.md`.

### Quality check analyzer (not on the playback path)

The "Verifica qualità" sheet measures lossless files offline; it never touches playback.
- `quality_analyzer.h/.cpp`: pure DSP (no FFmpeg, no JNI, host-testable). In-file radix-2 real
  FFT, Hann N = 4096, hop = N; features, 256×128 spectrogram, 512-point average. Deviations from
  the spec (floor from the stopband, hole test outside the transition band, unknown-duration
  column merging) are documented in the header. At 44.1 kHz, slot 15 measures phase agreement
  for seven mirrored FFT pairs around bin 1856. The classifier checks this transient value
  alongside the broad and local drops. Only the finding is stored with the report.
- `quality_bridge.cpp`: JNI for `data/quality/NativeQualityAnalyzer` — `nativeOpen`,
  `nativeConsumeLastError`, `nativeStep`, `nativeSnapshot`, `nativeResult`, `nativeClose`.
  Opens its **own** `FfmpegAudioDecoder` session, rejects DSD, reads the duration through a
  separate demux-only context (pread on a dup'd fd, the decoder's offset never moves). Handles
  are single-owner and validated; nothing throws through JNI; no paths in logs.
- **Thread rule:** called only on the Data layer's single `@QualityAnalysisDispatcher` thread
  (`THREAD_PRIORITY_BACKGROUND`). `FfmpegAudioDecoder::open` raises the caller to playback decode
  priority and pins its affinity, so `nativeOpen` restores background priority and all-CPU
  affinity right after opening.
- `ffmpeg_bridge_stub.cpp` exports the same symbols and fails with "FFmpeg not bundled".

---

## Rules for native changes

- ✅ **Keep the data path sample-exact.** No hidden resampling, gain, dithering, or
  channel remap on the bit-perfect/USB path beyond the explicitly intended FFmpeg lavfi
  stages (SoX resample when a rate change is genuinely required; SUE only for lossy) and
  the listener's equalizer, which is Kotlin (`EqStage`) and absent when switched off.
- ✅ **Match the existing DSD discipline.** DSD framing (DoP vs. native DSD_U32LE,
  bit-order per DAC) is subtle; follow `dsd_playback_manager` / `native_dsd_formatter`
  and the comments there. Wrong framing produces loud noise on real hardware.
- ✅ **Respect the cold-boot / teardown sequences** for USB endpoints
  (`usb_teardown.cpp`, the ISO cold-boot logic) — they exist to avoid
  `LIBUSB_ERROR_BUSY` and audible glitches on first play / device re-attach.
- ✅ Keep JNI signatures in sync on both sides; update the Kotlin `native_`/`usb`
  classes when you change an `extern "C"` entry point.
- ✅ Add host-side tests under `cpp/tests/` for pure wire-format/state logic. Run
  them with ASan+UBSan as well as the Android CMake build.
- ✅ **Product definition:** the bit-perfect verdict means the custom libusb route
  drives the DAC directly, bypassing AudioFlinger. SUE, Hi-Res Dynamic Remaster,
  explicit resampling, the equalizer and software volume modify samples but do not downgrade that
  verdict; they must stay visible through their own telemetry rows. Never insert
  *implicit* processing into this path.
- ✅ Log through the Android `log` lib with the established path tags; keep diagnostics
  rich (this layer is hard to debug on-device) but don't log full file paths/URIs.
- ❌ Don't add new third-party native deps without updating CMake's SSoT layout and the
  ABI list, and confirming licensing.
- ❌ Don't reintroduce ExoPlayer offload or a parallel output path.

When you change this layer, update [`playback.md`](playback.md),
[`/docs/BIT_PERFECT_LIMITATIONS.md`](../BIT_PERFECT_LIMITATIONS.md) (if a limitation
changes), and the CMake header comment if the source set changes.
