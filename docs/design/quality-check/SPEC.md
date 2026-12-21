# Quality check ("Verifica qualità"): specification

Design canvas: https://claude.ai/artifact/4WrMo7cVK3CPEvNgPRHTru (pages Brano, Album, Specifiche).
The canvas sources are copied in `canvas/` (`QualitySheet.dc.html` holds every sheet state in one
component, its `renderVals()` holds the sample data of each state). Read **this file**; open a canvas
file only to `grep` a value that is missing here. Sample names, numbers and spectrogram pictures in the
canvas are illustrative.

Each section is self-contained. Read §0 and the sections of your own task, nothing else.

---

## 0. Rules for every part

### 0.1 Scope
- **In:** check one track from the song ⋮ menu and from the player ⋯ menu; check one album from the album
  ⋯ menu; Room summary of every result; spectrogram cache with a 50 MB cap.
- **Out:** whole-library analysis, a "to verify" filter, badges in lists, DSD, lossy files. Do not build
  them, not even hidden.
- **Never touch** the playback engines, the bit-perfect / USB / DSD path, the scanner, or the
  user-granted folder logic. The analysis opens its **own** decoder session on a dedicated low-priority
  thread (§6.4) and never shares a handle with playback.

### 0.2 Layout (same rules as the other Editorial surfaces)
- 390 dp is the only reference width. The sheet is its own window: wrap its content in `AppViewport`
  exactly once, inside the window, as the other Editorial sheets do. Never read `screenWidthDp`.
- Bundled fonts only: `EditorialRoboto`, `EditorialRobotoMono` for specs, numbers on charts and
  axis labels. No `MaterialTheme.typography`.
- Numbers below are dp/sp on the 390 artboard. Put them in a new `QualityCheckTokens` object; reuse
  `EditorialMenuTokens` where the value already exists there.
- Insets and touch targets stay in system dp; targets ≥ 48 system dp. Keep the user's font scale: at
  larger scales text wraps and the sheet scrolls, nothing is clipped.

### 0.3 Colours
| Token | Value | Use |
|---|---|---|
| ground | `#090B10` (`AudiophileBlack`) | sheet fill |
| text | `#F4F7FF` (`AudiophileOnSurface`) | titles, values |
| text-2 | `#BCC6D8` (`AudiophileOnSurfaceVariant`) | subtitles, labels |
| muted | `#9EA7B8` | axis labels, footer, chevrons |
| ok | `#6AE7D4` (`AudiophilePrimary`) | Lossless autentico |
| warn | `#F0C96C` | Hi-res da sorgente CD; reference line on charts |
| bad | `#FF9E8A` | Probabile origine lossy |
| neutral | `#9EA7B8` | Inconcludente, error card |
| not verifiable | `#3A4150` | album distribution bar |
| tile | `#F4F7FF` at 7 % | metric tiles, tabs track |
| hairline | white 8 % (rows in album list: white 6 %) | |

Verdict card fill = verdict colour at 12 %, border 1 dp at 30 %. Analysing card: white 6 %, border white 10 %.
**Colour never says it alone:** every verdict, evidence line and list row also carries its word.

### 0.4 Copy rules
Always "probabile", never "falso", "fake" or "contraffatto". Percent values are never shown as 100: the
maximum is 99. Until the score is calibrated (§5.4) the UI shows a **level word** instead of a percent.

---

## 1. When the entry appears

`QualityEligibility.isVerifiable(format: AudioFormat): Boolean` (Domain, pure):
`true` for `AudioCodec.FLAC`, `ALAC`, `WAV`, `AIFF`, `WMA_LOSSLESS`; `false` for `DSD_64/128/256`,
every lossy codec and `UNKNOWN`.

| Surface | Rule |
|---|---|
| Song ⋮ menu (`TrackOptionsMenu` with a `track`) | row present only if the track is verifiable |
| Player ⋯ menu (`PlayerHeader` → `PlayerGoToContent`) | row present only if the current track is verifiable |
| Album ⋯ menu (`TrackOptionsMenu` with an `album`, caller `AlbumEditorialTopBar`) | row present if ≥ 1 album track is verifiable |

Hide, never disable: no grey row. Row subtitle (`value` line):

| State | Subtitle | Style |
|---|---|---|
| track, no valid report | `quality_check_hint` "Spettro, lossless, hi-res" | text-2, regular |
| album, nothing analysed | `quality_album_hint` "%d brani lossless da analizzare" (verifiable count) | text-2, regular |
| track with a valid report | verdict + " · " + value (§5.4), e.g. "Lossless autentico · Alta" | verdict colour, SemiBold |
| album, all verifiable tracks have valid reports | album verdict + " · " + "N di M brani" | verdict colour, SemiBold |
| analysis running for this target | `quality_analyzing` + " · NN%" | text, regular |

---

## 2. Menu rows

### 2.1 Song ⋮ and album ⋯ (`TrackOptionsContent`)
- New last row, after "Vai all'artista" for tracks (spacing `OptionNavGap`), after the three tiles for
  albums (spacing `OptionSmallGap`). Reuse `OptionNavigationRow`, extended with an optional value colour
  and weight; do not write a second row component.
- Icon: new `EditorialMenuIcons.Spectrum`, 22 dp, `MutedIcon`, stroke 2, round caps, 24-unit grid:
  `M4 10v4 M8 6v12 M12 3v18 M16 7v10 M20 10v4`.
- Label `quality_check_action` "Verifica qualità". Chevron as the other rows.
- Tap: the panel closes with its normal animation, **then** the quality sheet opens (§3 or §4).
- Album callers pass the album's tracks: add `albumTracks: List<Track> = emptyList()` to
  `TrackOptionsMenu`; only `AlbumEditorialTopBar` fills it (its screen model already has the tracks).

### 2.2 Player ⋯ (`PlayerGoToContent`)
After the artist rows: the existing divider style (`GoToDividerGap`, `Hairline`), then one row with the
same look as `OptionNavigationRow` (icon, label, subtitle, chevron) at the popover width. Tap closes the
popover, then opens the track sheet for the current track.

---

## 3. Track sheet

Container: `EditorialContentSheet(tag = "quality-check", artwork = <track artwork>)` (same family as the
DSP "Come funziona" sheet: top 64, corner 28, handle, close button). Content is a scrollable `Column`.
Sizes and vertical gaps (sheet-relative; the canvas coordinates in brackets):

| # | Element | Spec |
|---|---|---|
| 1 | Eyebrow [y 33] | "Verifica qualità" 13/600, line 15, ok colour |
| 2 | Title [y 50] | track title 32/800, tracking −0.9, line 38, 1 line, ellipsis before the close button |
| 3 | Close | the sheet's own close button (44 × 44 at x 326, y 34) |
| 4 | Meta [y 94] | "Artist · " 13/line 16 text-2 + format in Roboto Mono 12, e.g. "FLAC · 24 bit · 96 kHz" |
| 5 | Verdict card [y 124] | 350 × 96, radius 22, fill/border per §0.3 |
| 5a | verdict | x 18, y 16, width 240, 19/800, tracking −0.4, line 24, verdict colour |
| 5b | subtitle | x 18, y 44, width 228, 13/line 18, text-2, max 2 lines |
| 5c | value | right-aligned in x 246…332, y 14, 32/800, tracking −0.9, line 38, text |
| 5d | value label | right-aligned, y 54, 12/line 14, text-2 ("fiducia" or "completato") |
| 5e | progress (analysing only) | x 18, y 80, 314 × 4, radius 2, track white 12 %, fill ok |
| 6 | Tabs [y 236] | 350 × 36, radius 18, fill tile. Two tabs 173 × 32 at x 2 / 175, y 2, radius 16, 13/600. Selected: fill text, label ground. Other: label text-2. Labels `quality_tab_spectrogram`, `quality_tab_average`. Tab semantics |
| 7 | Chart [y 288] | 350 × 180, radius 14, fill `#0B0E14`, border 1 white 8 %. §3.2 |
| 8 | Axis row [y 476] | left and right labels Roboto Mono 11/line 13 muted. Spectrogram: "0:00" and the duration. Average: "0 Hz" and Nyquist in kHz. Centre (spectrogram only): legend 154 × 12 at x 118: "−120" mono 10, gradient bar 6 high radius 3 (§3.3), "0 dB" |
| 9 | Metrics [y 508] | 3 equal tiles, gap 10, height 64, radius 16, fill tile, padding 11 / 12. Label 12/line 14 text-2; value 16/700/line 19, 6 below. Labels: Banda, Bit effettivi, Dynamic range. Values: "40,2 kHz", "24", "DR 11"; "—" while analysing or unknown |
| 10 | Why [hairline y 588] | hairline 350 × 1, then a 48-high button: title 15/600 ("Perché" + " " + value when a value is shown), chevron 16 muted at the right, rotates 180° when open. Closed by default |
| 11 | Why list | 3 below the button, gap 12. Item: dot 20, radius 10, filled with the evidence colour, glyph 12/800 ground (`✓` ok, `!` warn/bad, `–` neutral); text 14/line 20 text, starting with the word in bold evidence colour: "Sì:", "Sospetto:", "Neutro:" |
| 12 | Footer | 16 below the list (15 below the closed Why button). 12/line 18 muted, two lines: `quality_disclaimer`, then "Analizzato il 21 dic · " + link `quality_reanalyze` (ok, 600) |

Locale formatting: decimal comma in Italian/Spanish, point in English (`String.format(Locale, …)`),
date with the device locale, short month.

### 3.1 States
| State | Card | Body |
|---|---|---|
| Analysing | white card; verdict `quality_analyzing`; subtitle `quality_analyzing_detail` "Calcolo lo spettro…"; value "NN%"; label `quality_progress_label` "completato"; progress bar | tabs; chart draws the spectrogram up to the progress (§3.2); metrics "—"; **no** Why or footer; instead a 350 × 48 outlined button `quality_cancel` (radius 24, border white 14 %, 15/600) 24 below the metrics, and 16 below it `quality_keep_running` centred, 13/line 18 muted |
| Result | verdict colour card (§5) | everything in the table above |
| Inconclusive | neutral card; value = level word `quality_confidence_low` | marker hidden; image as usual |
| Error | neutral card; verdict `quality_error` "Analisi non riuscita"; subtitle = reason (`quality_error_unreadable` "Il file non è leggibile o è stato spostato"); no value | only a 350 × 48 filled button `quality_retry` (radius 24, fill ok, label `#06231F` 15/700) 16 below the card. Nothing is cached |

Closing the sheet during analysis does **not** cancel it (§8). Reopening shows the live state.

### 3.2 Chart
- **Spectrogram:** a 256 × 128 `ImageBitmap` built once per result from the u8 matrix (§7.2) through a
  256-entry colour LUT (§3.3), drawn into the box with bilinear filtering. Time left→right, frequency
  bottom (0) → top (Nyquist), linear.
- **Labels** (mono 11/line 13 on a pill: padding 1 × 5, radius 4, fill ground at 75 %): top-right
  (8 from the right, 6 from the top) Nyquist as "48k", "22k" (`%dk`, rounded); bottom-right "0".
- **Reference line:** dashed 1.5 dp, warn colour, dash 5 gap 4, full width, at
  `y = (1 − f / nyquist) × height`, label at the right 5 below the line in warn colour.
  `LIKELY_LOSSY`: f = detected cutoff. `AUTHENTIC` / `CD_SOURCE`: f = 22 050 Hz, only when the sample
  rate is > 48 kHz. `INCONCLUSIVE`: none.
- **Analysing:** draw only the columns already computed (§6.3 snapshot) and a 2 dp vertical line in
  text colour at the drawing front.
- **Average spectrum:** grid lines at ¼, ½, ¾ height (white 6 %); the 512-point curve (x linear
  0…Nyquist, y −120…0 dB) stroked 2 dp ok, area below at ok 16 %; labels "0 dB" top-left and "−120"
  bottom-left (mono 11 muted); the reference line drawn **vertical** at the same f, label at its top.
- Accessibility: one `contentDescription` for the chart that says what it shows in words, e.g.
  "Spettrogramma: energia fino a 40 kHz" / "…tagliato di netto a 16 kHz" (`quality_chart_description_*`).
- The selected tab is kept by the ViewModel for the screen's lifetime.

### 3.3 Colour scale (spectrogram, legend)
Linear interpolation between stops; below −120 dB = ground.

| dB | −120 | −95 | −70 | −48 | −30 | −16 | 0 |
|---|---|---|---|---|---|---|---|
| colour | `#090B10` | `#121E30` | `#164E60` | `#40BEB2` | `#6AE7D4` | `#F0C96C` | `#FAF6E8` |

Legend gradient stops at 0, 21, 42, 60, 75, 87, 100 %.

---

## 4. Album sheet

Same container and header as §3 (title = album title; meta = "Artist · %1$d brani, %2$d verificabili").

| # | Element | Spec |
|---|---|---|
| 1 | Card [y 124] | as §3 #5. Result: album verdict, subtitle "N brani su M" + exceptions ("1 con probabile origine lossy"), value = album level/percent. Analysing: verdict `quality_album_progress` "Analizzo %1$d di %2$d", subtitle "NN% · " + `quality_album_keep_running` "puoi chiudere, l'analisi continua" (width 210), an outlined `quality_cancel` pill 94 × 36 at x 238, y 18 (radius 18, border white 14 %, 13/600) in place of the value, progress bar at y 80 |
| 2 | Distribution [y 236] (result only) | 350 × 8, one segment per verdict, width ∝ count, gap 2, outer ends radius 4. Colours: ok, warn, bad, neutral, not-verifiable. Then at y 252 a legend line 12/line 14 text-2 with coloured 600 words: "7 autentici · 1 probabile lossy · 1 non verificabile" (plurals) |
| 3 | List [y 284 result, y 236 analysing] | one 56-high row per album track in album order, top hairline white 6 %. Number mono 12 muted at x 0, y 19, width 22; title 15/600/line 18 at x 30, y 9; status 12/600/line 14 at x 30, y 30; chevron 16 muted at the right (top 20) |
| 4 | Footer (result only) | 18 below the list, as §3 #12 with link `quality_reanalyze_album` |

Row status:

| Track state | Status text | Colour | Tappable |
|---|---|---|---|
| valid report | verdict · value | verdict colour | yes → track sheet |
| running | `quality_running` "In corso" + mini bar 70 × 4 at x 250, y 26 | text | no |
| queued | `quality_waiting` "In attesa", weight 400 | muted | no |
| not verifiable (DSD, lossy) | `quality_not_verifiable` + " · " + codec display name | muted, title in text-2 | no, no chevron |
| failed | `quality_error` | neutral | yes → track sheet in error state |

Tapping a row replaces the sheet content with the §3 track sheet; its close button becomes a back
arrow (`quality_back`) that returns to the album list; system Back does the same before closing.

Album verdict: §5.5.

---

## 5. Verdict model (Domain, pure Kotlin)

### 5.1 Types (`domain/model/quality/`, one public type per file)
- `QualityVerdict { AUTHENTIC, CD_SOURCE, LIKELY_LOSSY, INCONCLUSIVE }`
- `QualityEvidence(code: QualityEvidenceCode, tone: QualityTone, hz: Int? = null, bits: Int? = null)`;
  `QualityTone { OK, WARN, BAD, NEUTRAL }`.
- `QualityEvidenceCode`: `CONTENT_ABOVE_22K`, `NO_SHARP_CUTOFF`, `FULL_BIT_DEPTH`,
  `LOW_ULTRASONIC_ENERGY`, `SHARP_CUTOFF`, `SPECTRAL_HOLES`, `BIT_DEPTH_UNINFORMATIVE`,
  `NO_CONTENT_ABOVE_22K`, `STEEP_ANTI_ALIAS`, `PADDED_LOW_BITS`, `GENTLE_ROLLOFF`, `NO_ENCODER_HOLES`,
  `QUIET_TRACK`, `SHORT_TRACK`. Stored as codes; text is resolved in Presentation (§9).
- `SpectralFeatures`: the native feature vector (§6.2) as named fields.
- `QualityReport(trackId, verdict, score: Float /*0..1*/, sourceGuess: LossySourceGuess?, features, evidence: List<QualityEvidence>, analyzedAtMs, analyzerVersion)`.
- `LossySourceGuess { MP3_128, MP3_160, MP3_192_256, MP3_320_OR_AAC }`.
- `Spectrogram(columns = 256, rows = 128, cells: ByteArray, average: ByteArray /*512*/, nyquistHz, durationMs)`.
- `QualityRun` (what is running now): `Idle` | `Running(trackId, progress: Float, partial: Spectrogram?, queue: List<Long>)` | `Failed(trackId, reason)`.
- `AlbumQualitySummary(verdict, score, counts: Map<QualityVerdict, Int>, notVerifiable: Int, analysed: Int, verifiable: Int)`.

### 5.2 Classifier: `QualityClassifier.classify(features, declared: AudioFormat): QualityReport` (pure)
Constants live in one `QualityThresholds` object. Let `nyq = sampleRate / 2`, `bw = bandwidthHz`,
`steep = cutoffSteepnessDb`, `holes = holeRatio`, `sharp = steep >= 25`.

Evaluated in this order; the first that matches wins:
1. **Too little data:** duration < 10 s → `INCONCLUSIVE` (`SHORT_TRACK`); mean level < −50 dBFS →
   `INCONCLUSIVE` (`QUIET_TRACK`).
2. **Lossy:** `sharp && bw <= 20 500 && (holes >= 0.15 || bw <= 19 500)` → `LIKELY_LOSSY`.
   Integer 16-bit 44.1 kHz audio also qualifies when `20 000 <= bw < 20 500`, the broad
   drop is at least 20 dB, the local drop defined in rule 4 is at least 8 dB and mirror
   coherence is at least 0.35. Include `MIRRORED_BANDS` for this additional evidence.
   At each offset 2 through 8 from FFT bin 1856, average the unit complex products of
   the mirrored bins over time. Take the mean of the seven magnitudes. Silent pairs
   contribute zero. A steep mastering filter alone cannot trigger this rule.
   Evidence: `SHARP_CUTOFF(hz = bw)` BAD; `SPECTRAL_HOLES(hz = bw)` BAD if holes ≥ 0.15;
   `BIT_DEPTH_UNINFORMATIVE` NEUTRAL when declared bits = 16. Source guess by `bw`:
   ≤ 16 500 MP3_128, ≤ 17 500 MP3_160, ≤ 19 200 MP3_192_256, else MP3_320_OR_AAC.
3. **CD source** (only when sample rate > 48 000 or declared bits > 16):
   (a) sample rate > 48 000 and `bw <= 22 500` and `steep >= 20` → evidence `NO_CONTENT_ABOVE_22K` WARN,
   `STEEP_ANTI_ALIAS(hz = bw)` WARN; (b) declared bits > 16 and effective bits ≤ 16 →
   `PADDED_LOW_BITS(bits = declared − effective)` WARN. Either → `CD_SOURCE`.
4. **Authentic:** (sample rate ≤ 48 000 and (`bw >= 20 500` or sample rate = 44 100, integer 16-bit, `20 000 <= bw < 20 500`, `steep < 25`, `holes < 0.05` and a gradual local drop)) or (sample rate > 48 000 and `bw > 22 500`
   and effective bits = declared bits). For the CD exception require a drop strictly between 0 and
   6 dB in the 512-point average spectrum. Compare the mean dB of the two points immediately before
   and after `floor(bw × 512 / nyq)`, excluding that point. Missing data cannot qualify.
   Evidence: `CONTENT_ABOVE_22K` OK (hi-res only),
   `NO_SHARP_CUTOFF` OK when `steep < 25` or `bw >= 0.9 × nyq`, `FULL_BIT_DEPTH` OK (declared > 16),
   `NO_ENCODER_HOLES` OK, `LOW_ULTRASONIC_ENERGY` NEUTRAL when hi-res and `bw < 0.85 × nyq`.
5. Otherwise → `INCONCLUSIVE` with `GENTLE_ROLLOFF(hz = bw)` NEUTRAL and `NO_ENCODER_HOLES` OK when
   holes < 0.05.

### 5.3 Score (uncalibrated, deterministic)
`s(x, a, b) = clamp((x − a) / (b − a), 0, 1)`.
- LIKELY_LOSSY: `0.60 + 0.20·s(steep, 25, 45) + 0.19·s(holes, 0.15, 0.40)`
- CD_SOURCE: (b) alone or with (a) `0.97`; (a) alone `0.62 + 0.25·s(steep, 20, 40) + 0.12·s(22 500 − bw, 0, 1 500)`
- AUTHENTIC: `0.62 + bandwidthBonus + 0.15·(1 − s(holes, 0.02, 0.15))`; bandwidthBonus is zero for the narrow 44.1 kHz exception below 20 500 Hz, otherwise `0.22·s(bw, 20 500, 0.9·nyq)`.
- Rule 1 or 5: `0.40`. Any score < 0.60 → verdict `INCONCLUSIVE` (keep the evidence). Clamp to ≤ 0.99.

### 5.4 Shown value
`QualityConfidencePolicy.SHOW_PERCENT = false` until a calibration task replaces §5.3 with a fitted
model. When false the value is a level word: ≥ 0.85 `quality_confidence_high` "Alta", 0.60–0.84
`quality_confidence_medium` "Media", < 0.60 `quality_confidence_low` "Bassa"; value label "fiducia".
When true: `round(score × 100)` + "%", max 99. Debug builds may show the raw score in the footer.

### 5.5 Album aggregation: `AlbumQualityAggregator.aggregate(reports, verifiable, notVerifiable)` (pure)
Only valid reports of verifiable tracks count. Verdict = the most frequent verdict; a tie or a majority
of `INCONCLUSIVE` → `INCONCLUSIVE`. Score = mean score of the majority tracks. Subtitle data: majority
count, analysed count, and one exception clause per other verdict with its count.

### 5.6 Use cases (`domain/usecase/quality/`, no `@Inject`, wired in `UseCaseModule`)
`ObserveQualityReportUseCase(track)`, `ObserveQualityReportsUseCase(tracks)`, `ObserveQualityRunUseCase()`,
`StartQualityCheckUseCase(tracks: List<Track>, force: Boolean)` (filters ineligible tracks; skips tracks
with a valid report unless `force`), `CancelQualityCheckUseCase()`, `LoadSpectrogramUseCase(track)`.
Repository interface `QualityRepository` in `domain/repository/` with the matching members; errors as
`Resource.Error(ResourceError.*)`.

---

## 6. Native analysis

### 6.1 Files
- `app/src/main/cpp/quality_analyzer.h/.cpp`: pure DSP, **no FFmpeg, no JNI** (host-testable). Input:
  interleaved PCM chunks plus the declared format; output: features, spectrogram, average.
  FFT through `libavutil/tx.h` is **not** allowed here (keeps the file host-testable): use a small
  in-file radix-2 real FFT, or inject an FFT interface whose Android implementation uses `av_tx`
  (`AV_TX_FLOAT_RDFT`) and whose host implementation is the radix-2 one. Pick one and say which.
- `app/src/main/cpp/quality_bridge.cpp`: JNI; opens `FfmpegAudioDecoder::open(path, /*force_pcm=*/false)`,
  rejects DSD sessions, pulls `read_pcm` chunks into the analyzer.
- `ffmpeg_bridge_stub.cpp`: the same JNI symbols, failing with "FFmpeg not bundled".
- `CMakeLists.txt`: add both files to the full build and update the header comment; add
  `quality_analyzer.cpp` and a new `quality_analyzer_test.cpp` to `cpp/tests/CMakeLists.txt`.

### 6.2 JNI contract
Kotlin owner: `data/quality/NativeQualityAnalyzer.kt` (`internal object`), library loaded the same way
as `FFmpegDecoder` (`usb1.0` then `audiophile_native`).

```kotlin
@JvmStatic external fun nativeOpen(path: String): Long          // 0 on failure
@JvmStatic external fun nativeConsumeLastError(): String
@JvmStatic external fun nativeStep(handle: Long, budgetMs: Int): Int   // 0..1000 permille, 1000 = done, < 0 = error
@JvmStatic external fun nativeSnapshot(handle: Long, cells: ByteArray): Int  // fills cells, returns columns done
@JvmStatic external fun nativeResult(handle: Long, features: FloatArray, cells: ByteArray, average: ByteArray): Boolean
@JvmStatic external fun nativeClose(handle: Long)
```
`features` has 16 slots: 0 sampleRateHz · 1 channels · 2 declaredBits · 3 effectiveBits ·
4 durationSec · 5 bandwidthHz · 6 cutoffSteepnessDb · 7 holeRatio · 8 ultrasonicEnergyDb (energy above
22 050 Hz relative to total, −200 when none or sample rate ≤ 48 kHz) · 9 noiseFloorDb · 10 dynamicRange
(−1 if unknown) · 11 clippedSamples · 12 analysedFrames · 13 meanLevelDb · 14 isFloatSource · 15 mirrorCoherence.
Handles are single-owner, not thread-safe; every entry point validates the handle and never throws
through JNI. No file paths or URIs in logs.

### 6.3 Algorithm (per file)
- **Formats:** handle the decoder's `android_pcm_encoding` 2 (int16), 22 (int32) and 4 (float). Check in
  `ffmpeg_audio_decoder.cpp` what a 24-bit FLAC yields and document it in the header.
- **Mono mix** of all channels in float for the spectral part; integer view for the bit test.
- **Frames:** Hann window, N = 4096, hop = N, every frame analysed. Power normalised so a full-scale
  sine reads 0 dBFS.
- **Average spectrum:** mean power per bin over all frames → dB → 512 points (groups of N/2/512 bins).
- **Spectrogram:** 256 columns (`col = frame × 256 / expectedFrames`, expected from the duration),
  128 rows (equal groups of bins, 0 Hz → Nyquist), mean power per cell → dB → u8
  `round((clamp(db, −120, 0) + 120) / 120 × 255)`. Column-major: for each column, rows from 0 Hz up.
  `nativeSnapshot` returns the columns already complete.
- **Noise floor:** 10th percentile of the average dB over bins above 1 kHz.
- **Bandwidth:** highest frequency whose average dB, smoothed over 5 bins, is above floor + 12 dB.
- **Steepness:** mean dB in [bw − 1 000, bw − 250] minus mean dB in [bw + 250, bw + 1 000] (clamped to
  Nyquist).
- **Hole ratio:** per frame keep 250 Hz band energies from 11 kHz to min(22 050, Nyquist) (bounded
  memory); after the pass, ratio of frames where the band [bw − 1 500, bw] is > 30 dB below the band
  [bw − 4 000, bw − 2 500]. 0 when bw < 5 kHz.
- **Effective bits:** OR of all integer samples, trailing zero bits = padding; effective = container
  bits − trailing zeros (int32 containers include the decoder's left-justification), capped at the
  declared depth. Float sources: effective = declared and the classifier adds `BIT_DEPTH_UNINFORMATIVE`.
- **Dynamic range:** TT DR meter: 3 s blocks per channel, RMS × √2 and peak per block; RMS of the loudest
  20 % of blocks; second-highest peak; DR = 20·log10(peak₂ / rms₂₀), mean over channels, rounded.
- **Clipped samples:** runs of ≥ 3 consecutive samples at ≥ 0.9999 full scale, counted as samples.
- **Mean level:** mean RMS dBFS over frames.
- **Progress:** decoded frames / expected frames, in permille; `nativeStep` returns after `budgetMs`.

### 6.4 Thread and priority
`FfmpegAudioDecoder::open` binds the calling thread's CPU affinity for decode load. The analysis must
therefore run on a **dedicated single thread** owned by the Data layer, created once, with
`Process.THREAD_PRIORITY_BACKGROUND`, exposed to Hilt as a qualified dispatcher
(`@QualityAnalysisDispatcher`, declared in `DispatcherModule`, provided in `AppModule`). Never run
`nativeOpen`/`nativeStep` on `Dispatchers.Default`/`IO` threads. One analysis at a time.

---

## 7. Persistence and cache (Data)

### 7.1 Room: `quality_reports`, schema 17 → 18
Entity `QualityReportEntity` (`data/local/entity/`), DAO `QualityReportDao` (`data/local/dao/`),
`MIGRATION_17_18` registered in `AudiophileDatabase` and `AppModule`, KDoc schema history updated.

```sql
CREATE TABLE IF NOT EXISTS `quality_reports` (
  `trackId` INTEGER NOT NULL, `uri` TEXT NOT NULL, `fileSizeBytes` INTEGER NOT NULL,
  `durationMs` INTEGER NOT NULL, `analyzerVersion` INTEGER NOT NULL, `verdict` TEXT NOT NULL,
  `score` REAL NOT NULL, `sourceGuess` TEXT, `sampleRateHz` INTEGER NOT NULL,
  `declaredBits` INTEGER NOT NULL, `effectiveBits` INTEGER NOT NULL, `bandwidthHz` INTEGER NOT NULL,
  `cutoffSteepnessDb` REAL NOT NULL, `holeRatio` REAL NOT NULL, `dynamicRange` INTEGER,
  `clippedSamples` INTEGER NOT NULL, `meanLevelDb` REAL NOT NULL, `evidence` TEXT NOT NULL,
  `analyzedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))
```
`evidence` = list of `CODE:TONE:hz:bits` strings through the existing `StringListTypeConverter`.
No foreign key to `tracks` (a re-index must never cascade-delete reports).

**Valid report** = same `uri`, `fileSizeBytes` and `durationMs` as the current `Track`, and
`analyzerVersion == QualityAnalyzerVersion.CURRENT` (an `Int` constant, start at 1; bump it whenever
§5 or §6 change). Invalid rows are ignored on read and replaced by the next analysis.
**Orphans:** once per process, on the first repository use,
`DELETE FROM quality_reports WHERE trackId NOT IN (SELECT id FROM tracks)` and delete spectrogram
files without a row.

### 7.2 Spectrogram files
`SpectrogramFileCache` (`data/quality/`): one file per track in
`context.cacheDir/quality-spectrograms/<trackId>.aqs`. Format: magic `AQS1`, version `1` (u8),
columns u16, rows u16, averageLength u16, nyquistHz i32, durationMs i64, analyzerVersion i32, then the
payload (cells column-major, then average) compressed with `java.util.zip.Deflater`. Write to a temp
file and rename. Reading touches `lastModified`.
**Cap 50 MB:** after each write, if the folder exceeds 50 × 1024 × 1024 bytes delete files by oldest
`lastModified` until it fits. A missing or unreadable file is not an error: the repository re-runs the
analysis for that track (the report row stays valid and is shown meanwhile).

---

## 8. Execution (Data)

`QualityAnalysisCoordinator` (`@Singleton`, `data/quality/`), running in `@ApplicationScope` on
`@QualityAnalysisDispatcher`:
- A FIFO queue of track requests; a request for a track already queued or running is ignored.
- For each track: resolve the source with `resolveUriToSource` (`BitPerfectUriResolver.kt`, keep the
  handle open for the whole analysis and close it after), `nativeOpen`, loop `nativeStep(handle, 100)`
  checking cancellation, after each step `nativeSnapshot` and emit `QualityRun.Running`, then
  `nativeResult` → `QualityClassifier` → Room row + spectrogram file, then the next track.
- Cancel stops after the current step, closes the handle, clears the queue, writes nothing for the
  interrupted track. Failures emit `QualityRun.Failed` and continue with the queue.
- Emissions are conflated; the partial spectrogram is copied, never shared with native memory.
- Closing the sheet or leaving the screen does not cancel.
- Opening a sheet from a menu row **is** the start: the track sheet enqueues its track, the album sheet
  enqueues every verifiable track, both without `force`, so tracks with a valid report are skipped and
  show their result at once. "Rianalizza" enqueues with `force = true`. After a process death the
  queue is gone; reopening the sheet resumes the missing tracks by the same rule.

`QualityRepositoryImpl` (`data/repository/`) owns the coordinator, the DAO and the cache, maps rows ↔
domain, applies validity, and is bound in `RepositoryModule`.

---

## 9. Strings (`values`, `values-it`, `values-es`)
| Key | English | Italiano | Español |
|---|---|---|---|
| `quality_check_action` | Quality check | Verifica qualità | Comprobar calidad |
| `quality_check_hint` | Spectrum, lossless, hi-res | Spettro, lossless, hi-res | Espectro, lossless, hi-res |
| `quality_album_hint` (plurals) | %d lossless track(s) to analyse | %d brano/i lossless da analizzare | %d pista(s) lossless por analizar |
| `quality_verdict_authentic` | Genuine lossless | Lossless autentico | Lossless auténtico |
| `quality_verdict_cd_source` | Hi-res from a CD source | Hi-res da sorgente CD | Hi-res de origen CD |
| `quality_verdict_lossy` | Likely lossy source | Probabile origine lossy | Probable origen lossy |
| `quality_verdict_inconclusive` | Inconclusive | Inconcludente | No concluyente |
| `quality_confidence_label` | confidence | fiducia | confianza |
| `quality_confidence_high` / `_medium` / `_low` | High / Medium / Low | Alta / Media / Bassa | Alta / Media / Baja |
| `quality_progress_label` | done | completato | completado |
| `quality_tab_spectrogram` | Spectrogram | Spettrogramma | Espectrograma |
| `quality_tab_average` | Average spectrum | Spettro medio | Espectro medio |
| `quality_metric_bandwidth` | Bandwidth | Banda | Ancho de banda |
| `quality_metric_bits` | Effective bits | Bit effettivi | Bits efectivos |
| `quality_metric_dr` | Dynamic range | Dynamic range | Rango dinámico |
| `quality_why` | Why | Perché | Por qué |
| `quality_analyzing` | Analysing | Analisi in corso | Analizando |
| `quality_analyzing_detail` | Computing the spectrum… | Calcolo lo spettro… | Calculando el espectro… |
| `quality_keep_running` | You can close this: the analysis keeps running and the result will show in the menu. | Puoi chiudere la sheet: l'analisi continua e il risultato comparirà nel menu. | Puedes cerrar: el análisis continúa y el resultado aparecerá en el menú. |
| `quality_album_progress` | Analysing %1$d of %2$d | Analizzo %1$d di %2$d | Analizando %1$d de %2$d |
| `quality_album_keep_running` | you can close, it keeps running | puoi chiudere, l'analisi continua | puedes cerrar, el análisis continúa |
| `quality_album_meta` | %1$s · %2$d tracks, %3$d verifiable | %1$s · %2$d brani, %3$d verificabili | %1$s · %2$d pistas, %3$d verificables |
| `quality_running` / `quality_waiting` | Running / Waiting | In corso / In attesa | En curso / En espera |
| `quality_not_verifiable` | Not verifiable | Non verificabile | No verificable |
| `quality_error` | Analysis failed | Analisi non riuscita | Análisis fallido |
| `quality_error_unreadable` | The file can't be read or has been moved | Il file non è leggibile o è stato spostato | El archivo no se puede leer o se ha movido |
| `quality_disclaimer` | Heuristic estimate, not a certification | Stima euristica, non una certificazione | Estimación heurística, no una certificación |
| `quality_analyzed_on` | Analysed on %s | Analizzato il %s | Analizado el %s |
| `quality_reanalyze` / `quality_reanalyze_album` | Analyse again / Analyse album again | Rianalizza / Rianalizza album | Volver a analizar / Volver a analizar el álbum |
| `quality_cancel` / `quality_retry` / `quality_back` | Cancel / Try again / Back | Annulla / Riprova / Indietro | Cancelar / Reintentar / Atrás |

Plus: verdict subtitles (one per verdict, with `%s` kHz / source guess), album summary and exception
plurals, distribution legend plurals, evidence texts (one per `QualityEvidenceCode`, with `%s` kHz or
`%d` bits), evidence words "Sì:/Sospetto:/Neutro:", lossy source guesses ("MP3 a ~128 kbps", …), chart
descriptions. Write them in the three languages in the tone of the canvas samples; English is the base.

---

## 10. Accessibility
- Verdict, evidence and row status always readable without colour (§0.3).
- Chart: one content description (§3.2). Tabs: tab semantics with selected state.
- Progress bars: `progressBarRangeInfo`. The album list row: one merged description
  ("Copper Rain, Probabile origine lossy, Media. Apri il dettaglio").
- Close / back buttons labelled; touch targets ≥ 48 dp.

## 11. Tests (minimum)
| Layer | Test |
|---|---|
| Native host (`cpp/tests`) | `quality_analyzer_test.cpp`: white noise at 96 kHz/24-bit → bw > 40 kHz, effective 24; same noise low-passed at 20 kHz → bw ≈ 20 kHz ± 500, steep ≥ 20; 16-bit values left-shifted into 24-bit → effective 16; noise brick-walled at 16 kHz with random 250 Hz holes in 14.5–16 kHz on 40 % of frames → bw ≈ 16 kHz, holes ≥ 0.15; DR of a known sine/noise mix; silence → no crash, floor −120. ASan + UBSan |
| Domain unit | `QualityClassifierTest` (each rule, order, thresholds at the edges, score clamps, `INCONCLUSIVE` below 0.60), `AlbumQualityAggregatorTest` (majority, tie, all inconclusive, not-verifiable excluded), `QualityEligibilityTest`, use-case tests |
| Data unit | `Migration17To18Test` (same style and folder as `Migration16To17Test`), `SpectrogramFileCacheTest` (round trip, corrupt file, 50 MB eviction order), `QualityReportMapperTest` (evidence encoding), `QualityAnalysisCoordinatorTest` with a fake analyzer (queue dedupe, cancel writes nothing, failure continues) |
| Data instrumented | `QualityAnalyzerInstrumentedTest`: writes the four synthetic signals above as WAV files into `cacheDir` (Kotlin, no fixtures in the repo), runs the real native analyzer + classifier, asserts AUTHENTIC / CD_SOURCE (twice: band-limited and padded) / LIKELY_LOSSY |
| Presentation unit | `QualityCheckViewModelTest` (bind track, start, progress, result, cancel, retry, tab, why toggle, album drill-down and back) |
| Compose (androidTest) | `QualityCheckSheetTest`: each state renders its texts; Why opens; tabs switch; album row opens the track sheet and back returns |
