# Parametric equalizer: specification

What to build. The order of work, models and reviews are in
[`IMPLEMENTATION_PLAN.md`](IMPLEMENTATION_PLAN.md). Read only the sections your ticket names.

Visual source: `canvas/Main.dc.html` (all states share this one file; `Otto` = 8 bands, `Preset`,
`Spento` = off, `Dsd`). It is a spec, not code to port: `{{…}}`, `<sc-for>`, `<sc-if>` are template
syntax, values and behaviour are in its `<script>`. 1 px = 1 dp, 1 px of font = 1 sp.
Where the canvas and this file disagree, **this file wins**.

## 1. Scope

**In:** one parametric EQ, 0–8 bands, on both playback engines (USB direct included), presets,
ParametricEQ import, automatic or manual preamp, level-matched comparison, telemetry row.

**Out, do not build or prepare for it:** headphone profile layer, dynamic normalizer, crossfeed,
per-device presets, EQ on DSD, preset export, a live spectrum (see §7.4).

## 2. Decisions that are already taken

| # | Decision | Reason |
|---|---|---|
| D1 | The DSP is **pure Kotlin**, no C++/JNI, no `libavfilter` | At most 8 filters: light work. One implementation serves both engines and the drawn curve, and runs in plain JVM tests. §4.6 is the gate that can reverse this |
| D2 | Filters are state-variable (Cytomic/Zavalishin trapezoidal SVF), not Direct Form biquads | Same magnitude as the RBJ biquad, but stable while parameters move |
| D3 | EQ sits **after** `SueStage`, before the sink, at the stage's output rate | One place, always float32, no effect on rate planning |
| D4 | One input frame gives exactly one output frame, with zero added latency | Position, seek, EOF tail and gapless arithmetic stay untouched |
| D5 | EQ off = today's path, byte for byte. On direct USB that means the native pump sink | The bit-perfect guarantee is load-bearing |
| D6 | EQ on = float carrier always, even with a flat curve | Editing the first band must not rebuild the sink |
| D7 | Only the on/off switch reloads the track, and only on the Audiophile engine | Every other edit is live |
| D8 | No EQ on DSD transport (native or DoP). DSD already decoded to PCM is PCM: EQ applies | DSD cannot be filtered without converting it |

## 3. Domain (`domain/model/audio/eq/`, pure Kotlin)

```kotlin
enum class EqFilterType { PEAK, LOW_SHELF, HIGH_SHELF, HIGH_PASS, LOW_PASS }

data class EqBand(
    val id: Int,                 // stable within a curve; never shown
    val type: EqFilterType,
    val frequencyHz: Float,      // 20..20000
    val gainDb: Float,           // -12..12, ignored by HIGH_PASS / LOW_PASS
    val q: Float,                // 0.1..10
    val isEnabled: Boolean = true,
)

sealed interface EqPreamp { data object Auto : EqPreamp; data class Manual(val db: Float) : EqPreamp } // -18..6

data class EqCurve(val bands: List<EqBand>, val preamp: EqPreamp = EqPreamp.Auto)
data class EqPreset(val id: String, val name: String, val curve: EqCurve, val isFactory: Boolean)
data class EqState(val isEnabled: Boolean, val curve: EqCurve, val activePresetId: String?, val isModified: Boolean)
```

Limits live in one `EqLimits` object (`MAX_BANDS = 8`). Constructors do not throw: a `sanitized()`
extension clamps, drops non-finite values and keeps the first 8 bands. Call it at every boundary
(persistence, import).

**`EqResponse`** (object, no allocation per frequency beyond the result array):
- `magnitudeDb(band, frequencyHz, sampleRateHz): Double`: RBJ Audio EQ Cookbook formulas. Shelves use
  `alpha = sin(w0) / (2Q)`. This is the function the UI draws and the reference the DSP is tested against.
- `curveDb(bands, frequencies, sampleRateHz, out)`: sum over enabled bands.
- `autoPreampDb(bands, sampleRateHz)`: `-ceil(peak * 10 - 0.001) / 10` with
  `peak = max(0, highest curve value)` on 256 log-spaced points from 20 Hz to 20 kHz, plus the
  summit of every band (its centre; for shelves the pole, `f/√A` low and `f·√A` high, `A = 10^(g/40)`, bilinear-warped):
  a narrow peak can fall between grid points.
- `levelMatchDb(bands, sampleRateHz)`: `10·log10(mean(10^(dB/10)))` over the 256 log-spaced points.
- A band with `frequencyHz >= 0.49 * sampleRateHz` counts as disabled, here and in the DSP.

Golden values, sum in dB, tolerance ±0.01. Curve: LS 70 Hz +4 Q0.7; PK 230 −2.5 Q1.1; PK 1400 +1.5
Q1.2; PK 4200 −3.5 Q2.4; HS 9500 +2.5 Q0.7.

| fs \ Hz | 20 | 70 | 230 | 1000 | 1400 | 4200 | 9500 | 16000 | 20000 |
|---|---|---|---|---|---|---|---|---|---|
| 44100 | 3.950 | 1.788 | −2.430 | 0.737 | 1.364 | −3.319 | 1.144 | 2.436 | 2.498 |
| 48000 | 3.950 | 1.788 | −2.430 | 0.738 | 1.363 | −3.312 | 1.137 | 2.405 | 2.492 |
| 96000 | 3.950 | 1.788 | −2.430 | 0.738 | 1.360 | −3.281 | 1.105 | 2.234 | 2.398 |

High-pass 80 Hz Q0.7071 at 48 kHz: 20 Hz → −24.099, 70 Hz → −4.323, 230 Hz → −0.063.

**`ParametricEqParser`**: text → `Result`: `Success(curve)`, `TooManyBands(count)`, `NoBands`.
- Lines `Filter N: ON|OFF <type> Fc <f> Hz [Gain <g> dB] [Q <q>]`, case-insensitive, any whitespace,
  CRLF, BOM. Types: `PK`/`PEQ`, `LSC`/`LS`, `HSC`/`HS`, `HP`/`HPQ`, `LP`/`LPQ`. Missing Q = 0.7071.
- `Preamp: <g> dB` → `Manual`; missing → `Auto`. Decimal separator is always a dot, whatever the locale.
- Unknown lines are ignored; a filter or preamp with an unreadable number (`2,5`) refuses the file as `NoBands`. An `OFF` filter is kept, disabled.
- More than 8 filters: `TooManyBands`, never a silent cut (AutoEq files often hold 10).
- Input over 64 KB is refused as `NoBands`.

## 4. DSP core (`data/playback/eq/EqProcessor.kt`)

Single-threaded by contract: the owner calls everything from its audio thread. No Android imports.

```kotlin
internal class EqProcessor(sampleRateHz: Int, channelCount: Int) {
    fun setTarget(settings: EqRuntimeSettings)              // cheap when unchanged (reference check first)
    fun process(samples: FloatArray, frames: Int)           // interleaved, in place
    fun reset()                                             // clear filter state, jump to target
}
```

`EqRuntimeSettings` is immutable: curve, `isComparing`.

1. **Fixed slots.** 8 preallocated band slots, state per slot and channel in `DoubleArray`s. **No
   allocation, lock, log or I/O in `process`.** Same filters on every channel.
2. **Smoothing.** Work in blocks of 32 frames. Per block, move frequency (log), gain and Q (log) towards
   the target with a one-pole of 20 ms, and recompute coefficients only while something is moving.
3. **Slot mix.** Each slot has a dry/wet mix, 0…1, linear over 20 ms. Enabling/disabling, adding and
   removing use it. A change of **type**: mix to 0, swap type and clear state, mix to 1. Match slots to
   bands by `EqBand.id`, so removing band 2 does not disturb band 3.
4. **Gain.** Preamp (auto value computed at this sample rate) smoothed over 20 ms, with
   `1 / gain` growing linearly when it falls and a glide in dB when it rises, so that attenuation is complete as soon as a new boost is. While `isComparing`,
   crossfade in 20 ms to the dry signal × (`levelMatchDb` + preamp); filters keep running.
5. **Safety limiter**, last: channel-linked, ceiling 1.0, instant attack, 50 ms release, unity gain when
   nothing exceeds 1.0 (then samples must pass unchanged). Auto preamp bounds the frequency response, not
   every waveform peak, and manual preamp can clip: this replaces hard clipping. It is not a loudness tool.
6. **Cost gate.** On a real device, 1 s of 192 kHz stereo with 8 active bands must take < 100 ms
   on an efficiency core. If it fails, stop and report: only then consider moving `process` to C++.
7. Non-finite input samples become 0 before filtering, so one NaN cannot poison the filter state.
   Flush denormals (add/remove 1e-20 or zero states below 1e-15).

## 5. Settings and data

- `domain/repository/EqualizerRepository`, `data/repository/EqualizerRepositoryImpl` (`@Singleton`).
  Not more code in `SettingsRepository`.
- The in-memory `MutableStateFlow` is the truth and updates at once. Persistence is debounced by 300 ms
  and flushed when a preset is saved or the switch changes.
- Store: the existing `audiophile_settings` `SharedPreferences`; keys and defaults in
  `SettingsPreferences` (`KEY_EQ_ENABLED` default **false**, `KEY_EQ_STATE`, `KEY_EQ_PRESETS`). JSON with
  the existing Gson through private DTOs with nullable fields and a `version`. Corrupt or unknown
  JSON → defaults, never a crash. **No Room table, no migration.**
- `isComparing` is a separate in-memory flow: never persisted, reset when the EQ is turned off, when the
  screen closes and on process start.
- Use cases without `@Inject`, provided in `UseCaseModule`: `ObserveEqualizerUseCase`,
  `SetEqualizerEnabledUseCase`, `UpdateEqCurveUseCase`, `SetEqComparingUseCase`,
  `ManageEqPresetsUseCase` (load, save, rename, delete), `ImportEqCurveUseCase`.
- Saving under a name that already exists (trimmed, case-insensitive) overwrites that user preset.
  Factory presets cannot be renamed, deleted or overwritten. Deleting the preset in use keeps the curve.
- Factory presets: values in the canvas (`FACTORY`): flat, extended bass, vocal, low volume. Their
  names are string resources; the domain carries an id. First launch: EQ off, flat curve.

## 6. Engine integration

### 6.1 Shared
- `EqRuntimeHolder` (`@Singleton`): one `@Volatile` immutable `EqRuntimeSettings` plus `isEnabled`.
  Audio threads read it once per chunk. Nothing else crosses threads.
- `EqualizerSettingsCoordinator`, same shape and start-up as `HiResRemasterSettingsCoordinator`: collects
  the repository, writes the holder, then, **only for on/off**, calls
  `AudioEngineManager.reloadCurrentTrack()` when the Audiophile engine is active and the track is not on
  DSD transport. Order matters: holder first, reload second.

### 6.2 Audiophile engine
`EqStage` (`engine/audiophile/`) owns an `EqProcessor`, a reusable `FloatArray` and a reusable **direct,
native-order** output `ByteBuffer`. It accepts every PCM encoding `AudioFormatInfo.androidPcmEncoding` can
carry (16, 24 packed, 32, float) and always outputs float32. Buffers grow when needed, never per chunk.

Today "a float carrier is active" is written as `sueStage?.isActive == true`. Introduce one helper,
`usesFloatCarrier(sueStage, eqStage)`, and apply it at each decision site:

| Site | Change |
|---|---|
| `BitPerfectEnhancementPipeline.kt:106` `pipelineOutputFormat` | EQ on without SUE → float format at the **source** rate |
| `BitPerfectSinkRouter.kt:215` | EQ active → `createLibusbPcmEnhancedSink` |
| `BitPerfectSessionLoader.kt:113` and `:258` | build `EqStage` next to the SUE stage; add it to `LoadedAudioSession` |
| `BitPerfectSessionLoader.kt:281` | enhanced sink refused by the DAC → with SUE and EQ both on, first try EQ alone at the source rate; then the existing retry on the passthrough sink, also for EQ alone, and report `UNSUPPORTED_BY_DAC` |
| `BitPerfectPlaybackEngine.kt:695` `areGaplessPipelinesCompatible` | both sides use the helper |
| `BitPerfectPlaybackEngine.kt:724` `preparePcmWritePayload` | EQ processes SUE's output, or the decoder buffer |
| `BitPerfectPlaybackEngine.kt:758` `drainEnhancementStagesAtEndOfStream` | the SUE tail goes through EQ too |
| `BitPerfectPlaybackEngine.kt:775` `refreshGaplessStages` | **keep** the EQ state when rate and channels match, else rebuild |
| `BitPerfectPlaybackEngine.kt:358` seek | `eqStage.reset()` next to `activeSueStage?.reset()` |
| `BitPerfectPlaybackEngine.kt:1247` direct USB write recovery | carry the EQ stage into the new sink |
| `BitPerfectPlaybackEngine.kt:1191`, `:1327` | store and release the stage |

Not touched: `BitPerfectPcmRatePolicy`, `PlaybackSampleRatePlanner` (EQ never changes a rate), every C++
file, the DSD branches, `LibusbPcmAudioSink`, `LibusbDsdAudioSink`.

When `SueStage.process` fails, the current code falls back to the raw decoder buffer. With EQ on, feed
that buffer to `EqStage` in its own encoding. If SUE was also changing the rate, output silence for that
chunk instead: wrong-rate audio is worse.

### 6.3 Standard engine
- `EqAudioProcessor : BaseAudioProcessor`, installed through a `DefaultRenderersFactory` that overrides
  `buildAudioSink` and uses `DefaultAudioSink.Builder.setAudioProcessors` (both exist in the project's
  Media3 1.10.0). Change only that in `StandardEngine.ensurePlayer`.
- Always active for PCM 16 and float, output encoding = input encoding. EQ off = plain copy, so the
  switch works live with no flush. Other encodings: `AudioFormat.NOT_SET` (inactive).
- 16-bit output while the EQ is on: TPDF dither from an allocation-free xorshift. Never dither when off.
- `onFlush` resets the processor. On/off crossfades in 20 ms.

### 6.4 Latency
A live edit is heard after the audio already buffered. Direct USB reads ahead 128 ms, so expect
100–300 ms. That is accepted: **do not shrink any buffer** for the EQ.

### 6.5 Telemetry
`EqStatus` in the domain: `OFF`, `ACTIVE(bandCount, preampDb)`, `BYPASSED_DSD`, `UNSUPPORTED_BY_DAC`. Add
it to the path report and `AudioTelemetry`, include `ACTIVE` in the "app processing" getter
(`AudioTelemetry.kt:69`) and show its own row in the telemetry dialog. It does not downgrade the
bit-perfect verdict (product definition in `docs/ai/native-audio.md`), but it must always be visible.

## 7. Interface

### 7.1 Entry and frame
- New route `settings_equalizer_screen`, opened by an "Equalizzatore" card in "Motore audio e DSP" →
  Effetti audio: title, one-line description, live status pill, switch, tap to open.
- Full screen: the shell's mini player and tab bar are hidden here. 390 dp is the only reference width;
  use the existing viewport and `EditorialRoboto` / `EditorialRobotoMono`.
- `EqualizerViewModel : BaseViewModel`, `EqualizerUiModel` / `UiEvent` / `UiEffect`. New sizes and
  colours go in `EqualizerTokens`; reuse theme colours.

### 7.2 Layout, top to bottom
1. Back, title, subtitle, switch. Subtitle: "5 bande su 8" / "Spento · il segnale non viene toccato" /
   "In pausa · DSD diretto al DAC" / "Non disponibile con questo DAC".
2. Preset button (gold dot = modified), Undo, "Confronta".
3. Graph 358 × 290: log 20 Hz–20 kHz, ±15 dB view, grid and labels as in the canvas. Curve 2.5 dp teal;
   dashed grey when off or comparing. Faint fill for the selected band.
4. Band buttons, all visible at once, equal width, max 58 dp, number and frequency. "+" at the end; at 8
   bands it is removed and the buttons take its space.
5. Band card: five filter types, band on/off, delete; rows Frequency, Gain, Q with slider and exact field.
   Gain is disabled for high-pass and low-pass. No bands: the "Curva piatta" text.
6. Preamp: value, slider (disabled in Auto), clip message, Auto button.

### 7.3 Behaviour
- **Numbers follow frequency**, left to right, on the graph and in the buttons, and renumber live while a
  point crosses another. Selection follows `EqBand.id`, never the number.
- **"+"** adds a flat peak (0 dB, Q 1) in the middle, on a log scale, of the widest gap between bands,
  counting only 40 Hz–16 kHz. From the default canvas curve it gives 567, 127, 2425 Hz.
- **Double tap** on empty graph adds a peak there. On a point it does nothing.
- **Drag:** touch within 30 dp of a point, the selected one wins ties; 4 dp slop; the point keeps its offset
  from the finger; a bubble above shows frequency and gain. HP/LP points move only sideways, on 0 dB.
- **Exact field:** accepts comma or dot and a `k` suffix ("1,5k"). Commit on Done or focus loss; clamp;
  invalid text restores the old value.
- **Undo:** one step per gesture (drag, slider hold, typed value, type, add, delete, preset load), 40
  steps, in memory. Not for on/off or comparison.
- **Compare:** toggle. Banner "Originale, volume pareggiato (−2,8 dB)". Any edit ends the comparison.
- **Clip message** from curve peak + preamp: > +0.05 "Può superare 0 dB di X dB" in `#FF9E8A`; > −0.1
  "Nessun clipping dall'EQ"; else "Margine X dB".
- **DSD transport:** switch, graph and controls disabled; the card explains it. Curve untouched.
- The curve is drawn at the playing track's DSP rate, 48 kHz when nothing is loaded.
- Drag updates go to the use case on every frame; the repository's conflated flow absorbs them.

### 7.4 Differences from the canvas
- **No spectrum behind the curve.** In the canvas it is simulated; showing invented data would break the
  app's honesty rule, and a real one needs a tap on every audio path. Keep the plain grid.
- Presets also get **Rename** (missing in the canvas): the trailing icon opens Rename / Delete.
- Import opens the system document picker (text), then shows the canvas's import sheet with the file's
  text, editable, so pasting also works. `TooManyBands`: "Il file ha 10 bande: qui se ne possono
  modificare al massimo 8."
- Clip message wording as in §7.3, because of the safety limiter.

### 7.5 Accessibility and strings
- Touch targets ≥ 48 system dp in height. At 8 bands the buttons are about 41 dp wide: accepted.
- The graph has one description; every action on it is also possible with buttons, sliders and fields.
  Sliders expose value and unit. Honour reduced motion.
- Strings in English, Italian, Spanish. Numbers use the locale's decimal separator (file import does not).

## 8. Acceptance

1. EQ off on direct USB: `LibusbPcmAudioSink` is chosen and output is byte-identical to today.
2. Measured response of `EqProcessor` (impulse → DFT) within ±0.05 dB of `EqResponse` from 20 Hz to
   0.45 × fs, for every filter type, at 44.1, 96 and 192 kHz.
3. A 1 kHz sine during a fast parameter sweep, a type change and on/off: no sample-to-sample step above
   1.5 × the steady-state maximum.
4. Flat curve: output equals input exactly.
5. Gapless between two tracks of the same format with EQ on: no gap, no click.
6. Seek, pause/resume, track change, DAC unplug, engine switch: EQ stays applied.
7. A full-scale file with +12 dB and manual preamp 0: no output sample above 1.0.
