# Playback — Engines, Media3 Service, Telemetry, USB Routing

> Part of the Audiophile AI guide. Start at [`/AGENTS.md`](../../AGENTS.md).
> The C++/JNI internals are in [`native-audio.md`](native-audio.md); platform ceilings
> are in [`/docs/BIT_PERFECT_LIMITATIONS.md`](../BIT_PERFECT_LIMITATIONS.md).

All playback code lives in the **Data layer** under `data/playback/`. The UI only ever
sees domain models (`PlaybackState`, `QueueState`, `AudioTelemetry`) via use cases.

---

## The MediaSessionService

`data/playback/service/AudioPlaybackService` is a foreground Media3
`MediaSessionService` (`foregroundServiceType="mediaPlayback"`). Keep it **thin**: it
hosts the session and wires the player; all real logic lives in controllers, the engine
manager, telemetry, and factories.

- ✅ Use Media3 abstractions (`MediaSession`, `MediaController`); the app UI talks to
  playback through the controller/repository, not the service directly.
- ✅ Clean up explicitly in `onDestroy()`; collect flows on a service scope that's
  cancelled there.
- ❌ Never run MediaStore scans on the main thread from the service.
- ❌ Never leak `Player`/`MediaSession` into Domain or Presentation.

`BecomingNoisyReceiver` pauses on a physical output disconnect. Both engines use
one service-owned `AudioFocusController` request scoped to a callbackFlow. Loss
and denial pause playback and await the same output release as explicit controls.
On transient loss (including duck), Standard and Audiophile AudioTrack retain
the request and signal temporary Media3 suppression. Gain resumes only after a
successful pause. Pause, stop, track replacement, disconnect, explicit release,
engine change, permanent loss and teardown cancel recovery. Raw USB and unknown
Audiophile routes require explicit Play. An attached USB audio device also
blocks Audiophile recovery at gain. The audio thread enforces platform-only
routing throughout that synchronous reload even if a DAC appears mid-load. Session restore is handled by
`PlaybackControllerSessionRestorer` + `PlaybackPersistenceRepository`.
The listener may disable that restore through the **Clear queue when closing the app**
setting: task removal from Recents removes every Media3 item except the current one and
persists that one-track session before the service releases the audio path. The Queue
sheet uses the same operation manually, with confirmation, without interrupting audio.

---

## Dual-engine architecture

`data/playback/engine/AudioEngineManager` (`@Singleton`) is the runtime coordinator. It
implements `AudioPlayerEngine` so everything downstream depends on one stable type.

| Engine | Backing | Use |
|--------|---------|-----|
| `StandardEngine` | ExoPlayer (**offload disabled**, `WAKE_MODE_LOCAL` so background track boundaries survive CPU suspend) | Default; battery-friendly |
| `AudiophileEngine` | FFmpeg JNI decoder → `AudioTrack` (`FLAG_DIRECT`) **or** libusb UAC2 | Bit-perfect / DSD / USB DAC |

**Hot-swap contract** (`switchTo`): capture active engine's URI + playhead +
play-when-ready → stop/detach it → load the same URI into the target engine at the
saved position → resume if the user was playing. Runs under a `Mutex` so concurrent
toggles serialize and only one engine holds audio focus at a time. The manager mirrors
the active engine's `StateFlow`s onto its own, so consumers never re-subscribe across a
swap. Default at app start is `EngineType.STANDARD`.

When the user enables the audiophile engine, the manager activates it **regardless** of
USB DAC presence — the engine itself decides between direct USB output and an
`AudioTrack` fallback.

### Engine settings coordinators
`AudioEngineSettingsCoordinator`, `SueSettingsCoordinator`,
`HiResRemasterSettingsCoordinator`, `EqualizerSettingsCoordinator` bridge the reactive settings flows
([`data.md`](data.md)) to engine behavior. The **SUE** (Sonic Upscaling Enhancer) stage
inserts a conditional filter graph (≥2× oversampled harmonic excitation with anti-alias
downsample, cutoff-aware high-band contouring, bitrate-gated stereo widening, soft
low-pass, true-peak limiter) **only for lossy sources** — it is silently bypassed for
lossless even when enabled. `SueProfileResolver`
resolves a `SueProfileResolution` (codec `SueCodecTier` × bitrate → `SueIntensityProfile`
+ `SueSpecialFlags` bitmask) per track; `SueStage` wraps the JNI bridge (`SueBridge`,
implemented natively in `sue_bridge.cpp` — see [`native-audio.md`](native-audio.md)) and
is a zero-cost no-op for lossless/DSD sources. Insertion order in the pipeline is
`FFmpegDecoder → SueStage → SoxResamplerStage → AudiophileOutputSink` (enhancement runs
on full-precision float32 before any resample).

### Equalizer
The parametric equalizer ([`domain.md`](domain.md), [`data.md`](data.md)) runs on both engines with the
same Kotlin DSP, `data/playback/eq/EqProcessor`. `EqRuntimeHolder` is the only state that reaches the audio
threads: an immutable curve and the switch, read once per chunk. `EqualizerSettingsCoordinator` is its only
writer.

- **Off is the previous path, byte for byte.** On the Audiophile engine there is then no `EqStage`, and
  direct USB keeps the native pump sink. `BitPerfectSinkRouterTest` and `BitPerfectPipelineOutputFormatTest`
  pin this.
- **On means a float32 carrier, even with a flat curve** (`usesFloatCarrier`), so only the switch reloads the
  track, and only on the Audiophile engine. Write the holder first, reload second. Every other edit is live.
- Order: `FFmpegDecoder → SueStage → EqStage → AudiophileOutputSink`. The equalizer never changes the rate
  or the number of frames, so rate planning, playhead and seek ignore it.
- A gapless join needs both stages to match (`sharesCarrierWithNext`): an enhanced and an equalized track are
  both float but may differ in rate. The join keeps the filter state; a seek clears it.
- A DAC that refuses the float format gets the plain passthrough sink, reported as
  `EqStatus.UnsupportedByDac`. Native DSD and DoP are never equalized (`BypassedDsd`); DSD decoded to PCM is.
- The legacy `UsbAudioSink` (UAC1 DACs) sends integers, so equalized audio takes the platform `AudioTrack`.
- Standard engine: `EqAudioProcessor`, installed by `EqRenderersFactory`, always sits in ExoPlayer's sink. Off
  it copies the bytes; the switch cross-fades in 20 ms. 16-bit output is dithered only while it is heard.
- `PipelinePathReport.eqStatus` is what the Audiophile engine did at load; `AudioTelemetry.eqStatus` is the
  current state on either engine, and the one the interface reads.

### `BitPerfectPlaybackEngine` — internal decomposition
`engine/audiophile/BitPerfectPlaybackEngine` owns a single `FFmpegDecoder` feeding a
single `AudiophileOutputSink` on a dedicated `THREAD_PRIORITY_AUDIO` thread; all state
mutation happens there, with public methods posting through a `Handler`. It is the
coordinator only — each concern is delegated to a dedicated helper in the same package:

| Helper | Responsibility |
|--------|-----------------|
| `BitPerfectSessionLoader` | Tiered decoder + sink session build (T1–T3) into a `LoadedAudioSession` |
| `BitPerfectSinkRouter` | Picks the output sink (USB direct vs. `AudioTrack`) and builds the DSD transport context from USB hardware state |
| `BitPerfectPcmRatePolicy` | Resolves PCM sample-rate ownership for the enhancement stage per track load |
| `BitPerfectRoutingDiagnostics` | Stateless logcat routing banners (`adb logcat -s AudiophileRouting`) |
| `BitPerfectGaplessQueue` | Preloaded next-track state for gapless / non-gapless auto-advance. Sink-preserving decoder swaps are limited to engine-fed sinks; `LibusbOutputSink` owns an independent native decoder and therefore uses the URI-only EOF reload path. |
| — auto-advance resilience | Every `doEnqueueNext` failure path downgrades to a URI-only entry (load deferred to EOF) instead of returning empty-handed; at EOF an empty queue re-asks `Listener.onNextTrackUriRequested()` (answered by `AudioEngineManager` from its cached follower URI) and the EOF-time load retries once on ERROR. Playback must never end silently while the playlist still has a follower. |
| `BitPerfectWriteLoop` | Keeps one pending write, USB poll or retry. Cancel before replacing the sink, pausing or restarting after seek. PCM blocks target 20 ms, independently of scratch and EOF capacity. |
| `BitPerfectTransportBuffers` | Reusable, grow-only PCM/DSD scratch buffers (direct `ByteBuffer` for the JNI boundary) |
| `BitPerfectWakeLockController` | `PARTIAL_WAKE_LOCK` lifecycle across play/pause/stop/error |
| — pause-time output release | Every audiophile-engine pause closes the USB sink immediately plus any platform mixer preference. Decoder metadata and the exact playhead survive; Play transparently rebuilds output at that position. `pauseAndReleaseOutput()` is the awaited boundary used by focus loss and explicit release commands. |
| `BitPerfectDsdSupport` (`DsdPlaybackContext`) | Immutable DSD transport context (source/effective rate, output mode, DoP encoder) |
| `BitPerfectUriResolver` | `content://` → `/proc/self/fd/<fd>` trampoline resolution for FFmpeg (the native session reads the descriptor itself — never re-opens the path; see [`native-audio.md`](native-audio.md)). Returns a **closable `BitPerfectSourceHandle`** the engine owns for the loaded track — see the ownership rule below |
| `BitPerfectPlaybackMath` | Pure sink-playhead → playback-position-ms conversion |
| — seek/reload anchoring | Libusb sinks expose an absolute post-seek playhead; the engine captures that value as `sinkStartFrames` and snapshots the live head before pause/DSP/routing reloads so the target is never added twice or rounded back to the last UI tick |
| `BitPerfectDiagnosticsLogger` | Structured `[BP]` failure-mode logging (`adb logcat -s AudiophileDiag`) |
| `PlaybackSampleRatePlanner` (`PlaybackSampleRatePlan`) | Final resampling negotiation result combining SUE/Hi-Res/standalone-SoXR outcomes |
| `BitPerfectPcmChain` | Runs one decoded chunk, or the end-of-track tail, through `SueStage` then `EqStage` |
| `EqStage` | Equalizer step: any PCM layout in, float32 out, same rate and frame count |
| `BitPerfectEnhancementPipeline` | Routing predicates (`shouldUseSueStage`, …) deciding whether SUE/Hi-Res Remaster applies to a format |

When adding a new concern to this engine, add a new helper rather than growing
`BitPerfectPlaybackEngine` itself, and list it in the table above.

### Source-descriptor ownership

A `content://` track's `/proc/self/fd/<n>` path only names a descriptor the app
holds open; nothing else in the process closes it, and the number is meaningless
once it is gone. `resolveUriToSource` therefore returns a closable
`BitPerfectSourceHandle`, and **exactly one owner holds it at a time**:

- The engine's `currentSourceHandle`, set in `applyLoadedTrack` and released in
  `releaseCurrentPlaybackResources` — so `doStopInternal`, track replacement, and
  the failed-autoplay rollback all free it.
- `BitPerfectGaplessQueue`, for a preloaded next track. `clear()` releases it when
  the preload is discarded; `consumeCompatibleEntry()` transfers it to the engine
  at the gapless swap, which closes the outgoing handle and adopts the incoming
  one rather than re-resolving the URI.
- `doLoadTrack` / `doEnqueueNext` themselves, between resolution and hand-off:
  every failure exit in between (all tiers exhausted, preload open failed, format
  incompatible) must close the handle before it downgrades or returns.

The handle only has to outlive **session building**, not the sessions: each
decoder session `dup()`s the descriptor (`ffmpeg_session_open`). But it must
outlive *all* of it — the tier-1 probe, the tier-3 fallback, and the libusb sink's
own native decoder, which is opened last, inside `UsbAudioSinkFactory`. Never
close it right after the first open, and never hand the bare `path` string
anywhere that outlives the handle.

---

## Path classification & static output-rate policy

`data/playback/` (one level above `engine/`) hosts the shared path-classification layer
consumed by both `AudioPathValidator` (diagnostics, below) and
`BitPerfectPcmRatePolicy` (the engine's own rate decision):

- **`PathType`** — enum of the six mutually-exclusive playback paths
  (`USB_DAC_LIBUSB`, `USB_DAC_ANDROID_HAL`, `SUE_LOSSY`, `HI_RES_DAR`, `DSD`,
  `STANDARD_PCM`). Only `STANDARD_PCM` is eligible for the static resolver below.
- **`PathClassifier`** (`@Singleton`) — the single exclusion gate. Ordering is fixed and
  load-bearing: DSD bypasses first, then USB DAC routes (libusb, then Android USB HAL),
  then SUE/Hi-Res Remaster ownership, and only then `STANDARD_PCM`.
- **`StaticOutputRateResolver`** (`@Singleton`) — a pure, **device-agnostic** function of
  the source sample rate only, called strictly after classification confirms
  `STANDARD_PCM`: 44.1 kHz always upsamples to 48 kHz via SoXR VHQ (AudioFlinger's
  160:147 resampler is avoided); 48 kHz passes through untouched; hi-res (>48 kHz)
  passes through at the source rate. Returns a `Decision` (`Decision.Bypass` /
  `Decision.Apply(targetSampleRate, resamplingActive, reason)`).
- **`OutputDeviceHelper`** / **`AudioFormatConverter`** — stateless helpers (device
  priority ranking excluding USB; bit-depth → `AudioFormat` encoding and channel-mask
  mapping) shared by the classifier, the resolver, and `AudioPathValidator`.
- **`PlaybackRuntimeExt`** — small cross-engine utilities (`AUDIPHILE_PATH_TAG`,
  `USB_CLASS_AUDIO_SENTINEL`, the position-ticker interval, `Handler.runOrPost`,
  `CoroutineScope.restartTicker`).

**Rule:** if you add a new `PathType` or change the 44.1/48 kHz rule, update
`PathClassifier`/`StaticOutputRateResolver` **and** this section together — this is
exactly the sample-rate ownership logic the "never break bit-perfect" rule in
[`/AGENTS.md`](../../AGENTS.md) protects.

---

## Telemetry

`AudioTelemetryCollector` observes the active engine/decoder and produces
`AudioTelemetry` (sample rate, bit depth, codec, channels, output path, DSD info,
bit-perfect status). `AudioTelemetryRepositoryImpl` exposes it as a domain `Flow`
consumed by `ObserveAudioTelemetryUseCase` and the player telemetry UI.

- ✅ Telemetry is **diagnostic infrastructure**, never UI logic.
- ✅ Output routing crosses into Domain as a framework-free transport family
  (`Bluetooth`, `USB`, `wired`, `built-in`, …). Bluetooth telemetry labels the
  engine PCM shape separately from the final wireless format, which Android does
  not expose reliably to ordinary applications.
- ✅ The `isBitPerfect` flag is `true` when the Android 14+ mixer preference was
  confirmed or the custom libusb UAC2 path is active. **Product definition:** direct
  USB bypass *is* bit-perfect, regardless of app-owned DSP (SUE, Hi-Res Dynamic
  Remaster, explicit SoXR, equalizer) or software volume — those stay visible through their own
  telemetry rows. Both `AudioPathValidator` and `AudioTelemetryCollector` detect the
  route with the shared `PipelinePathReport.isCustomUsbSinkReport()`. On non-USB
  routes app-owned processing still makes the verdict inactive. Read
  [`/docs/BIT_PERFECT_LIMITATIONS.md`](../BIT_PERFECT_LIMITATIONS.md) before touching it.
- ✅ `AudioPathValidator` / `PipelinePathReport` classify the actual negotiated path
  (`DIRECT_SUPPORTED`, `OEM_WARNING`, …). Keep that classification honest. This is a
  **read-only diagnostic observer**, distinct from `PathClassifier` below, which makes
  the **routing decision** the engine actually acts on — don't conflate the two.
- ✅ Enhanced libusb telemetry uses the selected UAC2 endpoint's `bBitResolution`.
  A lossy 16-bit decoder feeding float32 SUE therefore reports the DAC-facing
  post-quantisation depth (for example 24-in-32 or 32-in-32), while unprocessed
  S16 widened only for transport continues to report 16-bit source precision.

---

## USB DAC routing (Kotlin side — `data/playback/usb/`)

This is the bit-perfect path. The Kotlin layer negotiates and supervises; the actual
isochronous transfer happens in native code ([`native-audio.md`](native-audio.md)).

- `UsbDeviceScanner` + `UsbAudioBridge` — discover/attach DACs, request
  `UsbManager` permission, observe hot-plug.
  **Never scan from the main thread.** Descriptor reads still block in USB
  `ioctl`s, so all scans go through `rescanAndPublish()` (`@IoDispatcher`,
  serialised by a `Mutex`), broadcasts use a private `HandlerThread`, and
  `refreshDeviceState()` is `suspend`. Discovery must never call
  `claimInterface(force=true)` or switch alt-settings: the first destructive
  claim is deferred until actual playback so a scan cannot steal the DAC from
  Android or reacquire it after pause.
- `UsbAudioDescriptorParser` / `UsbAudioDeviceDescriptor` — parse UAC2 descriptors to
  learn supported formats, alt-settings, and DSD capability.
- `UsbBitPerfectRouter` — applies `AudioManager.setPreferredMixerAttributes(BIT_PERFECT)`
  on API 34+ (needs `MODIFY_AUDIO_SETTINGS`) and reports confirmation.
- `LibusbPcmAudioSink` / `LibusbDsdAudioSink` / `LibusbOutputSink` — drive the native
  decoder-pump libusb sink for PCM and DSD (DoP / native passthrough).
- `LibusbPcmEnhancedSink` — keeps the Kotlin DSP write loop active for SUE and
  Hi-Res Dynamic Remaster, then sends float32 output through a JNI float-to-S32LE
  formatter into the same native ring and libusb ISO endpoint. The selected
  subslot width and valid resolution are retained in `PipelinePathReport` for
  output telemetry. It never uses `AudioTrack` while the custom USB transport
  remains healthy.
- `UsbStreamingTargetSelector`, `UsbAudioSinkFactory`, `UsbAudioLifecycleManager`,
  `UsbVolumeController`, `EngineSwapBridge` — selection, lifecycle, volume, and the
  hot-plug engine swap.
- Direct PCM format negotiation is automatic and source-native. The sink accepts
  the decoded track shape only when the DAC advertises it; otherwise playback
  falls back to the Android audio path without inserting conversion.

Rules:
- ✅ Wrap every USB/audio callback (`UsbManager` broadcasts, `AudioDeviceCallback`) in a
  `callbackFlow` with `awaitClose` cleanup — see [`conventions.md`](conventions.md).
- ✅ Surface USB permission/attach state as domain models (`UsbAudioStatus`,
  `UsbAudioFormat`), never raw `UsbDevice`.
- ✅ Software volume remains available for every direct-USB PCM DAC, including DACs
  with their own hardware buttons. Each DAC has an independent persisted level;
  a newly encountered device starts at the safe 60% fallback before the first PCM
  sample. The UI sends a linear position to native code, where one quadratic taper
  is applied. At 100% it is exact unity; do not add a pre-amplifier or apply the
  curve a second time. Native DSD remains unattenuated.
- ✅ Without a libusb-ready DAC, the enhancement graph continues through the platform
  `AudioTrack` sink; USB availability changes only the final transport.
- ✅ Enhanced libusb PCM requires an exact Type-I linear-PCM four-byte subslot;
  honour its advertised valid-bit resolution (including 24-in-32) and fail the USB
  route rather than sending incompatible bytes to a differently packed endpoint.
- ❌ Don't add implicit resampling or mixing in the USB/DSD path. Explicit user-enabled
  enhancement stages are allowed only when telemetry shows them in their own SUE /
  Hi-Res Remaster / SoXR rows (the route verdict itself stays bit-perfect on direct USB).

### USB ownership controls

- Enhanced USB writes wait for one transport queue before the first submit.
  At non-gapless EOF, poll `nativeEnhancedIsoTailMs` on the playback handler.
  It submits short streams, reports pending ring audio or a bounded ISO tail,
  and reports transport failure separately for write recovery. Cancel the poll
  before pause, seek or release. Flush uses `nativeDiscardEnhancedRing`.

- Pausing always returns the active exclusive USB interface immediately.
- The Media3 notification exposes a persistent **Release DAC** custom command.
- Debug builds expose **Mark USB stutter** in the notification. The bug report
  includes the marked USB session from 30 seconds before through five seconds
  after the marker, to the nearest 100 ms history bucket. Without a marker the
  report includes the last 30 seconds of the latest direct USB session.
- The player overflow menu exposes both **Release DAC** and **Exit and release DAC**;
  both wait for native teardown before reporting success, and Exit removes the app
  task only afterward.
- Removing the task from Recents also waits for the bounded release operation before
  stopping the service. `session.player.release()` remains final cleanup, not the
  ownership guarantee.
- Playback can claim USB again only after an explicit Play/load command; focus gain,
  scanning, and lifecycle callbacks never reacquire it.

---

## Active queue mutations

Track-level presentation menus reach the active Media3 queue through the domain
`PlayNextUseCase` and `AddTrackToQueueUseCase`; album-level menus use the atomic,
order-preserving `PlayTracksNextUseCase` and `AddTracksToQueueUseCase`. The player
queue editor uses `MoveQueueItemUseCase`. `PlaybackController` is the single mutation boundary:

- **Play next** inserts at `currentMediaItemIndex + 1`.
- **Add to queue** appends at `mediaItemCount`.
- **Collection mutations** submit the complete ordered `MediaItem` list under one
  command lock, so album order cannot reverse or interleave with another mutation.
- **Move** preserves the active media item and playhead while changing its queue index.
- **Clear queue** removes every past and upcoming item while retaining the active media item,
  decoder, and playhead; manual clearing and task removal use the same `PlaybackQueueClearer`.

`AudiophileSimpleBasePlayer.handleMoveMediaItems` must keep the adapter playlist,
original queue order, active index, and gapless next-track preload synchronized. Do not
rebuild or restart the active engine for a queue-only reorder.

---

## Hard rules for any playback change

- ❌ Never create a second ad-hoc playback stack outside the engine/manager pipeline.
- ❌ Never re-enable ExoPlayer audio **offload** (it caused the documented
  fresh-install/resume deadlocks; the native pipeline deliberately avoids it).
- ✅ Keep DSD/DoP, 24-bit→32-bit routing, and gapless behavior consistent with the
  decisions recorded in `BIT_PERFECT_LIMITATIONS.md`.
- ✅ When adding a JNI entry point or a new native sink, update both this file and
  [`native-audio.md`](native-audio.md).
