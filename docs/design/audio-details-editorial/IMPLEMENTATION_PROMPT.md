# Implementation prompt — Audio details "Editorial" (audiophile-music-player)

Reply to the user in **Italian**. Work through every phase without stopping to ask, commit after
each phase, and push only at the end (branch `feature/new-ui-v2`).

## Goal
Rebuild the audio telemetry sheet (`AudioTelemetryDialog`, package
`presentation/screen/player/components/telemetrydialog/`) so that it is **identical to the
mockups**: same elements, same order, same sizes, colours, weights and spacing. Nothing missing,
nothing added. Where code and mockup disagree, the mockup wins for **layout and style**; the
existing mappers win for **what the telemetry says** (see "Content rules").

The sheet drops the Liquid Glass look (refracting panel, wave ribbon, glass icon discs) and adopts
the Editorial language already used by Library, Search, Album and Artist: flat dark surface,
cover-colour wash at the top, ExtraBold headings with a hairline, Roboto Mono for specs.

Presentation only. Do **not** touch the domain model, the telemetry collectors, playback, scanning
or the bit-perfect / USB / DSD audio path. The working tree may hold the user's uncommitted
changes in `data/playback/` and `docs/` — never stage, revert or reformat them; always
`git add` explicit paths.

## Design source
`docs/design/audio-details-editorial/` (Claude Design canvas:
https://claude.ai/artifact/SpCSErrxk59zTZZQBMkcfa). The files are `.dc.html` specs: read the
inline styles as the spec, they are not code to run in the app.

| File | State |
|---|---|
| `usb-bit-perfect-mockup.html` | USB DAC, `DIRECT_BIT_PERFECT`, PCM 24/96, details expanded |
| `bluetooth-mockup.html` | Bluetooth, system managed, no routing evidence |
| `dsd-mockup.html` | USB DAC, native DSD128, DSD section, details collapsed |

Device name ("FiiO K7"), track and formats are sample data. The sentences under the format are
new copy (see "Strings").

### Reference width: 390 dp — the most important rule
- The mockups are **390 px** wide. 1 px = 1 dp, a 1 px font size = 1 sp. Use the values as
  written; never convert them to 411 dp or any other width.
- The sheet content must be measured inside the shared **`AppViewport`**
  (`screen/common/components/AppViewport.kt`), which multiplies the density by
  `window width / 390` (`appLayoutScale`, clamped). The current sheet already wraps its content in
  `TelemetryViewport { AppViewport(...) }` — keep that single wrapper, scale **once**, never nest a
  second scaled frame, never write a new viewport. Result: every element covers the same share of
  the screen on a Pixel (~411 dp), Samsung/Oppo with zoomed display (~360–384 dp) and any DPI.
- Keep the user's font scale (`useSystemFontScale = true`, as now). Touch targets keep ≥ 48
  **system** dp (the viewport already restores `LocalMinimumInteractiveComponentSize`).
- Insets (status bar, navigation bar) and drag gestures stay in system density, as `AppViewport`
  already handles.

### Full height
- The sheet opens **fully expanded** (no half state) and uses the **maximum display height**: its
  top edge sits right under the status bar, the surface runs to the bottom edge of the screen,
  behind the navigation bar; the scrolling content gets `navigationBarsPadding()` + 32 dp at the
  end. In the mockup the 28 px strip above the sheet stands for the status bar and the dimmed
  player behind it — it is not content.
- Keep `SmoothModalBottomSheet`, its spring, `DarkSheetProperties`, drag-to-dismiss and the close
  button that hides the sheet before calling `onDismiss` (current behaviour in
  `AudioTelemetryDialog`).

## Specification (dp / sp at 390 dp)
Typeface: `EditorialRoboto`; `EditorialRobotoMono` for every technical value. Put **every** number
below in a new `TelemetryEditorialTokens` object in the `telemetrydialog` package (pattern:
`LibraryEditorialTokens`). Map colours to the theme where they match:

| Mockup | Theme |
|---|---|
| `#090B10` | `AudiophileBlack` |
| `#1E2430` | `AudiophileSurfaceContainer` |
| `#F4F7FF` | `AudiophileOnSurface` |
| `#BCC6D8` | `AudiophileOnSurfaceVariant` |
| `#6AE7D4` | `AudiophilePrimary` (teal) |
| `#F0C96C` | `HiResGold` |
| `#B5C4FF` | `AudiophileSecondary` (lavender, Bluetooth) |
| `#E0B7FF` | `AudiophileTertiary` (violet, DSD) |

### Colour rule (decided by the user — do not deviate)
- **Gold = bit-perfect only**: the BIT-PERFECT badge, the verdict sentence next to it, and the
  "Bit-perfect · Attivo" row (value + dot) in the technical details.
- **Teal = the signal path**: rail and output circle when the verdict is `DIRECT_BIT_PERFECT`,
  pass-through values (DSP bypass, native resampler), "Riproduzione diretta · Attiva" (value + dot).
- **Lavender = Bluetooth**: badge, verdict, output circle/icon, info note.
- Any other verdict (`DIRECT_SUPPORTED`, `OEM_WARNING`, `RESAMPLED`, `UNKNOWN`): outlined badge and
  verdict text in `outputAccentColor(telemetry)`, neutral rail (`#F4F7FF` at 26 %), neutral output
  circle. Never gold.

### Sheet surface and background
| Element | Value |
|---|---|
| Sheet shape | top corners 28, fill `#090B10`, 1 dp outline white 6 % |
| Cover wash | top 460 of the sheet: cover art blurred 80, alpha 0.6, then vertical scrim `#090B10` 25 % → 60 % at 0.55 → 100 % |
| No cover / loading | same scrim over two blurred blobs: navy `#1C2C52` (left, ~340×300) and warm `#8A6A2A` circle (~200, top right) — the current radial-gradient fallback is fine if it reads the same |
| Below the wash | flat `#090B10` |

Reuse the technique of `AlbumEditorialBackground` (blurred `AsyncImage` + scrim, offscreen
compositing). If needed, extract a shared composable that takes the artwork model, rather than
copying it. Remove `rememberLayerBackdrop`/`drawBackdrop` from this sheet.

### Content column
Horizontal padding 20. Everything scrolls (`verticalScroll`), no sticky header.

| Element | Value |
|---|---|
| Drag handle area | height 28; pill 36 × 4, radius 2, `#F4F7FF` 22 % |
| Header row | 6 below the handle; vertically centred; gap 12 |
| Title "Dettagli audio" | 32 sp, line height 38, ExtraBold 800, tracking −0.9 |
| Close button | 44 visual circle, fill `#1E2430` 55 %, border 1 white 12 %, X 18 with stroke 2; ≥ 48 touch |
| No overline | the track name is **not** shown (removed by the user) |

### Verdict hero (flat — no card)
| Element | Value |
|---|---|
| Hero top | 24 below the header |
| Badge row | gap 8, badge + verdict sentence |
| BIT-PERFECT badge | padding 3 × 8, radius 4, linear gradient 135°: `#F8E1A0` 0 %, `#F0C96C` 45 %, `#C99A3A` 100 %; text `#2A1E05`, 10 sp ExtraBold, tracking 1, uppercase; soft glow: shadow blur 18, `#F0C96C` 28 % |
| Other badges | outlined: 1 dp border at 60 % of the accent, padding 2 × 7, radius 4, 10 sp Bold, tracking 0.9, uppercase, text in the accent |
| Verdict sentence | 13 sp SemiBold, accent colour (gold for bit-perfect) |
| Format row | 12 below; baseline-aligned |
| Format numbers | 36 sp, line height 42, SemiBold 600, tracking −0.8, tabular figures, `#F4F7FF` |
| Units | 16 sp Medium, tracking 0, `#BCC6D8`, preceded by a space ("96 kHz", "24 bit", "5,6 MHz") |
| Separator | 1 × 24, white 16 %, 14 each side, centred vertically |
| Spec line | 6 below; mono 12 sp, tracking 0.4, `#BCC6D8` |
| Sentence | 12 below; 14 sp / 20, `#BCC6D8` |

Format row content: PCM → sample rate | bit depth; DSD → DSD rate name ("DSD128") | carrier in
MHz; unknown stream → "—". No compact FILE → MOTORE → DAC strip (removed by the user).

### Section header (shared style)
26 above, height 30: title 22 sp ExtraBold, tracking −0.4, then a hairline (1 dp, white 8 %,
fills the row) with gap 12. Reuse `SectionHeader` if it can produce exactly this; otherwise add a
small local composable — do not change `SectionHeader`'s existing look.

### Signal path ("Percorso del segnale")
List 2 below the header. One row per stage, same five stages and same data as today's
`SourceSignalCard` (Sorgente, Motore, DSP, Resampler, Uscita USB / Uscita / Uscita Bluetooth).

| Element | Value |
|---|---|
| Row | min height 62, gap 14 between rail column and text column |
| Rail column | width 28; circle 28, fill `#090B10`, border 1: white 18 % (output stage: teal if bit-perfect, lavender if Bluetooth); icon 15, stroke 1.9, `#F4F7FF` (output: same accent as its border) |
| Rail line | 2 wide, centred on the circle (x = 13); first row starts at the centre, last row ends at the centre; teal if bit-perfect, else `#F4F7FF` 26 % |
| Text column | vertical padding 10, gap 10 to the value |
| Stage title | 15 sp SemiBold; optional `QualityBadge` after it, gap 6 (HI-RES gold / DSD violet) |
| Subtitle | 2 below, 12 sp `#BCC6D8` |
| Value | mono 12 sp, end-aligned, `#F4F7FF`; teal when the stage is a pass-through |
| Divider | 1 dp white 6 % under the text column of every row except the last |

Keep the large-font fallback of `SignalStage` (value moves under the title when the row is too
narrow) and the drawn rail that spans the measured row height. Keep `semantics(mergeDescendants)`.

### DSD section (only for `OutputStreamInfo.Dsd`)
Section header "DSD" (string `settings_dsd_section_title`), then rows exactly like the technical
detail rows below. Data and conditions = today's `DsdPlaybackInfoSection` (source format, DSD rate,
output mode, effective rate or DoP carrier, resampled note). Badge values: outlined violet
(border 60 %), mono 11 sp Medium, padding 2 × 7, radius 4. Plain values: mono 12 sp `#F4F7FF`.
Resampled DSD: output-mode badge neutral, note in 12 sp `#BCC6D8`.

### Technical details (disclosure)
| Element | Value |
|---|---|
| Disclosure row | 19 above, min height 44: 22 sp ExtraBold title, hairline, chevron 18 `#BCC6D8` rotated 180° when open; whole row is the button, `Role.Button`, state described for TalkBack |
| Default | collapsed, as today (the USB mockup shows it open for reference) |
| Body | 6 below; sentence 13 sp / 19 `#BCC6D8`, 6 below it the rows |
| Row | min height 44, bottom border 1 white 6 %; label 14 sp `#BCC6D8`; value 14 sp SemiBold |
| Status value | dot 6 + gap 6 + text in the status colour (see colour rule); inactive = `#BCC6D8`, no dot |

Rows and data = today's `OutputDetails` (routing tier, output device, direct path, bit-perfect).
Expand/collapse animated with the app's existing motion tokens; no animation when the animator
duration scale is 0.

### Bluetooth
No disclosure. After the signal path, 24 below: note box, padding 14 × 16, radius 16, fill
lavender 6 %, border lavender 16 %, info icon 20 lavender, gap 12, text 13 sp / 19 `#BCC6D8`.
Never show a guessed Bluetooth codec or format — the hero shows the engine output format.

## Content rules (mappers win over mockup copy)
- Verdict sentence: `standardOutputStateLabel(verdict)`, or `telemetry_system_managed` for
  Bluetooth.
- Stage labels and values: the existing functions (`playbackEngineLabel`, `outputPipelineLabel`,
  `activeProcessingLabel`, `resamplerPathLabel`, `engineOutputDestinationLabel`,
  `outputPipelineShape`, `formatPcmShape`, `formatDsdRate`, …). Values render in mono; do not
  force uppercase on localized strings.
- Spec line: stream family (PCM / DSD, or "1 bit" for native DSD) · channel layout · active
  device name when known. Device names keep their case.
- Details sentence: the existing `standardOutputExplanation(verdict)`.

## Strings (en + it, new keys)
The hero sentence is new. Add one per state, short and factual:

| State | it | en |
|---|---|---|
| USB bit-perfect PCM | Ogni campione arriva al DAC esattamente com'è nel file: nessun mixer di Android, nessuna conversione. | Every sample reaches the DAC exactly as it is in the file: no Android mixer, no conversion. |
| Native DSD | Il flusso DSD raggiunge il DAC così com'è nel file, senza passare per il PCM. | The DSD stream reaches the DAC as it is in the file, without going through PCM. |
| Bluetooth | Questo è il formato che il motore consegna ad Android. Codec e risoluzione Bluetooth li decidono il sistema e le cuffie: l'app non li indovina. | This is the format the engine hands to Android. The Bluetooth codec and resolution are chosen by the system and the headphones: the app does not guess them. |
| Bluetooth note | Per un percorso bit-perfect collega un DAC USB: il Bluetooth ricomprime sempre il segnale prima delle cuffie. | For a bit-perfect path connect a USB DAC: Bluetooth always re-encodes the signal before the headphones. |
| Other verdicts | reuse `standardOutputExplanation(verdict)` in the hero and hide the details sentence to avoid repeating it | — |

Verify each claim against `docs/BIT_PERFECT_LIMITATIONS.md` before committing; soften it if a
route can contradict it.

## Agent architecture (token-efficient)
You are the **orchestrator** (Opus, medium effort, per the user's global rules). Everything an
agent needs is in this prompt and the listed files, so **do not spawn exploration agents**: a cold
agent would re-read what you already have. Delegate only work whose output is large (build logs,
screenshots, test runs) or that needs a fresh, independent eye.

| Phase | Who | Model / effort | Why |
|---|---|---|---|
| 0. Read | orchestrator | — | `AGENTS.md`, `docs/ai/presentation.md`, `docs/ai/testing.md`, the three mockups, every file in `telemetrydialog/`, `PlayerTelemetrySheetHost.kt`, `AppViewport.kt`, `AlbumEditorialBackground.kt`, `QualityBadge.kt`, `SectionHeader.kt`. Read each once. |
| 1. Tokens + strings | orchestrator | — | `TelemetryEditorialTokens`, new strings (en/it). Commit. |
| 2. UI | orchestrator | — | Write the sheet: background, header, hero, signal path, DSD, details, Bluetooth note. Delete what becomes unused (`TelemetrySection`, `SignalRibbon`, glass helpers) after grepping for other users. Keep `@PreviewLightDark` previews for: USB bit-perfect, Bluetooth, DSD native, `RESAMPLED`, `UNKNOWN`, long DAC name. `.\gradlew.bat :app:compileDebugKotlin`. Commit. |
| 3. Tests | **1 subagent**, in parallel with phase 4's build | `sonnet`, medium | Give it the final composable signatures and test tags. It updates `TelemetryDialogMappersTest` and `AudioTelemetryDialogTest` (states shown, no guessed Bluetooth format, gold only on bit-perfect, disclosure toggles, DSD section only for DSD) and runs `:app:testDebugUnitTest --tests "*Telemetry*"`. Returns: pass/fail + only the failing assertions. |
| 4. Visual verification | **1 subagent** | `sonnet`, medium | See "Verification". Returns a short table of discrepancies (element, expected dp/colour, observed) and the PNG paths — not raw logs. |
| 5. Fix | orchestrator | — | Fix confirmed discrepancies; rerun phase 4 at most **twice**. |
| 6. Review | **1 subagent** | `opus`, **high** | Mandatory (user's global rule). Reads the full diff, `AGENTS.md`, `docs/ai/presentation.md`, this prompt and the mockups; reports correctness bugs, broken rules, regressions, mockup mismatches. Does not edit. |
| 7. Fix + docs | orchestrator | — | Fix confirmed findings, update `docs/ai/presentation.md` (new "Audio details Editorial layout" section replacing the Liquid Glass reference; mark `docs/design/audio-details-glass/` as superseded). Commit, push, report to the user in Italian, including what the review found and what was fixed. |

Rules for every subagent prompt: give it the exact files and commands, the expected output format
and a length cap; tell it not to read anything else; never let two agents edit the same file.

## Verification (must be done and reported)
Emulator: AVD `Medium_Phone_API_37.0` (Android SDK at `%LOCALAPPDATA%\Android\Sdk`). Run long
commands in the background.

1. **Screenshot test of every state at three widths.** Add an instrumented test (androidTest,
   next to `AudioTelemetryDialogTest`) that renders the stateless sheet content with fake
   `AudioTelemetry` for: USB bit-perfect PCM 24/96 (details open), Bluetooth, native DSD128, and
   `RESAMPLED`. Capture each with `captureToImage()` and save PNGs to the app's external files dir,
   then `adb pull` them to the scratchpad. Run it three times with the emulator display set to
   **360 dp, 390 dp and 411 dp** wide (`adb shell wm size 1080x2400` with `adb shell wm density`
   480 / 443 / 420), then `adb shell wm size reset` and `wm density reset`.
2. **Compare with the mockups**: at every width the layout must be the same proportionally (the
   390 dp viewport makes 360/411 a uniform scale of 390). Check: title size, badge, 36 sp format
   row, section rhythm (26 / 2 / 19), 62 dp rows, rail continuity, colours per the colour rule,
   nothing clipped or wrapping differently from the mockup.
3. **Font scale 1.3** (`adb shell settings put system font_scale 1.3`, then reset to 1.0): values
   move under titles, nothing overlaps, everything scrolls.
4. **Real app smoke test** on the emulator (`.\gradlew.bat :app:installDebug`): play a local file
   from a granted folder, open the sheet from the player's output pill. Check it opens fully
   expanded under the status bar, reaches the bottom edge, scrolls, closes with the button and with
   a drag, and shows the Android-managed state correctly (the emulator has no USB DAC).
5. Report in the final message: widths tested, screenshots location, anything that could not be
   verified (e.g. real USB DAC / DSD hardware).

## Done when
- The three mockup states and the other verdicts render as specified at 360 / 390 / 411 dp.
- Unit and instrumented tests pass; `:app:compileDebugKotlin` is clean; no new lint warnings in
  the touched files.
- No glass/backdrop code left in the sheet; no `!!`, no hardcoded `Dispatchers.IO`, Compose only.
- `docs/ai/presentation.md` documents the new layout.
- Review findings fixed or explained; everything committed and pushed to `feature/new-ui-v2`.
