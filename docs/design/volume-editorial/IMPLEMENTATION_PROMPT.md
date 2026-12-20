# Implementation prompt: volume overlay "Pillola" (Editorial)

Reply to the user in **Italian**. Work through every step without stopping to ask. Commit after steps 1 and 4;
push only at the end (branch `feature/new-ui-v2`).

## Goal
Replace the look of the volume overlay (`UsbVolumeOverlay`, shown when a physical volume key is pressed) so that
it is **identical to the mockup**: same elements, order, sizes, colours, weights, spacing. Nothing added, nothing missing.
The mockup wins on look; the existing code wins on behaviour, except where this file says otherwise.

**Most important requirement: every phone shows the same picture.** 390 dp is the only reference width. On Oppo,
Samsung, Xiaomi, Pixel, with any DPI, "display size" or font-size setting, every element covers the same share of the
screen width as in the screenshot.

Presentation only. Do not touch `UsbVolumeController`, playback, or the bit-perfect / USB / DSD path.

**Before starting**, run `git status --short`. Another job ("menus-editorial") edits `strings.xml` and creates
`EditorialMenu*.kt`, and it commits in several steps. It is finished only when those files are clean **and**
`docs/ai/presentation.md` has the section "Editorial menus, panels and sheets". If not, stop and tell the user to let that job
finish first: both write to the same files. Never stage, revert or reformat changes that are not yours; `git add` explicit paths only.

## Files (this folder)
Canvas: https://claude.ai/artifact/YHG2V1cDpEWA2MquzYuFFw, only the artboards "A · Pillola" and "A · Stati".

| File | Use |
|---|---|
| This file | Rules, sizes, behaviour. The source of truth |
| `geometry.json` | Measured boxes, one element per line (about 50 lines, read it whole once) |
| `volume-usb.png` | 780 × 1688 (2×): the pill on the player, USB at 75% |
| `volume-states.png` | 780 × 1000 (2×): system 60%, mute, 100%, native DSD |
| `*-mockup.html` | Original source. **Do not read it**; `grep` one value only if it is in neither this file nor the JSON |

In `geometry.json`, `screen` = the pill on its artboard, `b` = [x, y, w, h] **relative to the pill**, `f` = [size, weight,
tracking], `r` = radius. 1 px = 1 dp = 1 sp. The captions above the pills in `volume-states.png`, and the player
behind the pill, are not part of the work.

## Agents
One orchestrator and two subagents, one after the other (same working tree, same Gradle daemon).

| Step | Who | Model, effort | Output |
|---|---|---|---|
| 1. Code and tests | subagent A | `sonnet`, medium | all of "Specification", compiled |
| 2. Verification | orchestrator | Opus 5.5, medium | geometry test on the emulator, one look |
| 3. Review | subagent B | `opus`, **high** (user's global rule) | findings, no edits |
| 4. Fixes, docs, push | orchestrator | | |

The component is small and every number is written below, so a cheaper model can write it. Appearance is checked by a
**test that compares numbers**, which costs no image tokens.

### Token rules (everyone)
- No exploration agents: the files are named here. Read line ranges, not whole files; never read a file twice.
- Docs: `AGENTS.md`, and of `docs/ai/presentation.md` only "Layout scale" and "Shared shell & chrome".
- Gradle: `--console=plain -q`, output to a file, print only `^e: ` lines or failed tests. One compile after a batch of
  edits, not one per edit.
- Images: the orchestrator reads **one** contact sheet in the whole job. Subagents read none.
- Subagents return at most 15 lines: files changed, deviations with the reason, doubts. No code, no logs.
- Small corrections: the orchestrator makes them. Larger ones: `SendMessage` to the same agent, never a new one.

---

## Specification

Base package: `app/src/main/java/com/androidexpert35/audiophilemusicplayer/presentation/`.

### 1. Same size on every phone (binding)
- Keep the single `AppViewport(Modifier.fillMaxWidth())` already in `UsbVolumeOverlay`, now with
  **`useSystemFontScale = false`**, as `ShellBottomPanel` does. It multiplies density by `window width / 390`
  (clamped 0.8–1.15). Write the mockup values unchanged: never convert to 411 or another width, never read
  `LocalConfiguration.screenWidthDp`, never nest or write another viewport.
- **Bundled font only**: `EditorialRoboto` (`theme/EditorialTypography.kt`) through `ProvideTextStyle` at the root of the pill.
  No `MaterialTheme.typography`: Samsung, Xiaomi and Oppo replace the default font and widths would change.
- Set size, **line height**, weight and tracking on every text; `includeFontPadding = false`, line-height alignment
  `Center`, trim `None`; `fontFeatureSettings = "tnum"` on dB and percentage. One line each, no wrapping.
- **Fixed colours, the same in light and dark theme**: use the constants of `theme/Color.kt`, not `MaterialTheme.colorScheme`.
- Width: 10 dp side padding, then `widthIn(max = 370.dp)` filling the rest, centred. At 390 that is exactly 370.
  Where the scale is clamped (large phones in landscape, tablets) the pill stays centred at 370.
- The status bar inset stays a physical inset: keep `statusBarsPadding()` from `MainActivity`. Top of the pill =
  status bar inset **+ 2 dp** (44 + 2 = 46 on the artboard). This is the only value that differs between phones.

### 2. The pill
| | Value |
|---|---|
| Size, corner | 370 × 64, radius 30 |
| Fill | `#1B202B` 98.5 % |
| Border | 1 dp inside, white 10 % |
| Shadow | black 50 %, offset y 18, CSS blur 40, spread 0. `Modifier.dropShadow`, as in `TelemetryVerdictHero`: there check how its radius matches a CSS blur (blur = 2 × sigma) |
| Touch | consumes taps on its empty pixels, like `ShellBottomPanel` (`awaitEachGesture`) |

No real blur behind it, no Material elevation, no `Surface` tint.

### 3. Normal content (USB and system)
Positions from the left and top edges of the pill; they include the 1 dp border.

| Element | Box / position | Style |
|---|---|---|
| Speaker icon | x 19, y 21, 22 × 22 | stroke 1.9, `AudiophileOnSurface` |
| Label | x 55, y 15.5, line 14 | 12 sp, 500, `AudiophileOnSurfaceVariant` |
| dB | right edge x 285, same line | 12 sp, 500, `AudiophileOnSurfaceVariant`, tnum |
| Track | x 55 → 285 (230 wide), 4 high, centre y 44.5, radius 2 | `AudiophileOnSurfaceVariant` 22 % |
| Active track | from x 55, width = 230 × pct / 100 | `AudiophilePrimary` |
| Thumb | 12 circle, centre at the end of the active track | `AudiophilePrimary` |
| Thumb halo | 4 around the thumb; 7 while held (`DurationShort`, as in `SeekBar`) | `AudiophilePrimary` 18 % |
| Percentage | 50 wide, right edge x 349, line 25, centred on the pill | 21 sp, 700, tracking −0.4, `AudiophileOnSurface`, tnum |
| "%" | 1 dp after the digits, same baseline | 12 sp, 500, tracking 0, `AudiophileOnSurfaceVariant` |

Structure that gives these numbers: row, padding start 19 / end 21 (border included), gap 14, centred: icon · column
(weight 1, top padding 2, gap 9: text line, then a 12-high slider) · percentage box. At 0 % and 100 % the
thumb overhangs the track by half: do not clip it and do not inset the track.

### 4. Icons
Add to `EditorialMenuIcons` (same 24 × 24 builder, stroke 1.9, round caps and joins, no fill):

| Icon | Path | When |
|---|---|---|
| `VolumeMuted` | `M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM16 9.5l5 5M21 9.5l-5 5` | 0 % |
| `VolumeLow` | `M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM15.5 9a4.2 4.2 0 0 1 0 6` | 1–50 % |
| `VolumeHigh` | `VolumeLow` + `M18.2 6.3a8 8 0 0 1 0 11.4` | 51–100 % |
| `Lock` | `M7.5 11h9a1.5 1.5 0 0 1 1.5 1.5v6a1.5 1.5 0 0 1-1.5 1.5h-9A1.5 1.5 0 0 1 6 18.5v-6A1.5 1.5 0 0 1 7.5 11zM8.5 11V8a3.5 3.5 0 0 1 7 0v3` | native DSD |

### 5. Native DSD (`isDsdLocked`)
Same pill, no slider, no percentage, not interactive.

| Element | Box | Style |
|---|---|---|
| Circle | x 10, y 10, 44 × 44 | `AudiophileOnSurface` 8 % |
| Lock | x 22, y 22, 20 × 20 | `HiResGold` |
| Title | x 66, y 14.5, line 18 | 15 sp, 600, `AudiophileOnSurface` |
| Text | x 66, y 35.5, line 14 (3 under the title) | 12 sp, 400, `AudiophileOnSurfaceVariant` |

### 6. Texts
All hardcoded texts of the overlay go to `values/strings.xml` and `values-it/strings.xml`.

| Use | Italian | English |
|---|---|---|
| USB label (`isUsbMode`) | Volume USB | USB volume |
| System label | Volume | Volume |
| dB at 0 % on USB | Muto | Mute |
| DSD title | existing `settings_dsd_output_mode_native` | |
| DSD text | Regola il volume dal DAC | Adjust the volume on your DAC |

- **USB dB**: the existing quartic formula, `80 × log10(pct / 100)`, one decimal, **always a point** (`Locale.ROOT`; today an
  Italian phone prints a comma) and the real minus `−`: 100 → `0.0 dB`, 75 → `−10.0 dB`, 50 → `−24.1 dB`, 1 → `−160.0 dB`.
- **System output: no dB at all**, not even "Muto"; only the label and the percentage. Delete
  `systemVolumePctToDbString`: it assumed a curve that Android does not guarantee.
- Put the dB formatting and the icon choice in a small pure `VolumeOverlayFormatter`, so they can be unit tested.

### 7. Behaviour
- Public signature of `UsbVolumeOverlay`, its call in `MainActivity`, key steps and the 4 s dismissal do not change.
- Slider: the Material 3 `Slider` with custom thumb and track, exactly the technique of `player/components/SeekBar.kt`. Move its three
  private helpers (`SeekThumb`, `SeekTrack`, `designBounds`) to `common/components/EditorialSliderParts.kt` as `internal`, with sizes
  as parameters, and let `SeekBar` use them with its current values: **the player bar must not change by one pixel**.
- Touch height at least 48 system dp, reported layout height 12. Slider range 0–100; use `roundToInt()` (today `toInt()` truncates) and call
  `onVolumeChange` only when the integer changes. Dragging and volume keys move the same value, without animation.
- Accessibility: slider `contentDescription` = the label, `stateDescription` = `75%, −10.0 dB` (system: `60%`). Icons decorative.
- Enter and exit animations stay as they are. The fade draws in its own layer, which would cut the shadow at the content's
  bounds: put the side, top (2) and a 64 dp bottom padding **inside** `AnimatedVisibility`, around the pill. That empty area must
  let touches through to the screen below.
- Split `UsbVolumeOverlay` (viewport and animation) from a stateless `VolumePill(volumePct, onVolumeChange, isDsdLocked, isUsbMode, modifier)`.
  Sizes in an `internal object VolumeOverlayTokens`. KDoc updated: no mention of glass, `surfaceContainer` or the linear dB formula. Previews: USB 75 %, system 60 %,
  mute, 100 %, DSD, at width 390.

### 8. Tests
- Unit `VolumeOverlayFormatterTest`: dB at 0, 1, 50, 75, 99, 100, with the default locale set to Italian (and restored);
  icon at 0, 1, 50, 51, 100.
- androidTest `VolumePillGeometryTest`: copy `geometry.json` to `app/src/androidTest/assets/volume-editorial/`.
  - For **W = 360, 384, 390, 411, 432** and the five states, render the real `UsbVolumeOverlay` in a full-width box with
    `LocalDensity` = `Density(screenWidthPx / W, fontScale)`. No `wm size` needed. If `EditorialMenuGeometryTest` already has this
    helper, share it instead of copying it.
  - Read bounds, divide by `W / 390` × density, compare with the JSON relative to the pill. Find the pill, icon, track,
    active track, thumb and circle by test tag, texts by string; Italian locale. Tag the **drawn** shapes, not the touch box. If active
    track and thumb are drawn in a canvas, expose their geometry from a pure function used by the drawing code, and check that.
  - Tolerance 1 dp for shapes and icons, 1.5 dp for text (centre for "Volume USB" and the percentage, right edge for dB).
  - Pill: x = 10 and width = 370 at every W.
  - Repeat W = 390 with `fontScale = 1.3`: same numbers. Repeat with English strings: nothing overlaps or is cut.
  - Dragging to the middle calls `onVolumeChange(50 ± 1)`; in DSD no slider exists.
  - Prove once that a wrong padding makes the test fail, then restore it.
- A test-only capture, skipped by default like `AudioTelemetryScreenshotTest` (argument `volumeScreenshots=true`), that saves the five states
  on `#090B10` at W = 360, 390 and 411.

---

## Step 1: prompt for subagent A
> Repository audiophile-music-player, branch feature/new-ui-v2. Implement everything in the "Specification" section of
> `docs/design/volume-editorial/IMPLEMENTATION_PROMPT.md`; also follow its "Token rules". Read `geometry.json` there; do not open the HTML or
> PNG files. Read in code: `VolumeOverlay.kt`, `SeekBar.kt` from line 50, `EditorialMenuIcons.kt`, and the `dropShadow` call in
> `TelemetryVerdictHero.kt`. Compose only, no `!!`, no hardcoded texts. Files you may edit or create: `VolumeOverlay.kt`, `VolumeOverlayTokens.kt`,
> `VolumeOverlayFormatter.kt`, `EditorialSliderParts.kt`, `EditorialMenuIcons.kt`, `SeekBar.kt` (helpers only), the two `strings.xml`, the tests of §8.
> If anything else must change, report it. Before returning, compile the app and androidTest sources, and run `VolumeOverlayFormatterTest` and the existing
> player seek tests. Do not start the emulator. Do not commit. Return at most 15 lines.

Then the orchestrator looks at `git diff --stat`, reads `VolumeOverlay.kt` once, and commits.

## Step 2: verification (orchestrator)
Emulator: AVD `Medium_Phone_API_37.0`, SDK in `%LOCALAPPDATA%\Android\Sdk`. Long commands in the background.
1. `VolumePillGeometryTest`. Fix until it passes; never raise a tolerance or drop an element.
2. Real app (`installDebug`), library or player open, at **360, 390 and 411 dp** (`wm size 1080x2400`, `wm density` 480 / 443 / 420):
   `adb shell input keyevent KEYCODE_VOLUME_UP`, then `screencap` within the 4 seconds. The emulator has no USB DAC, so this covers the system state.
   Check by hand: drag, tap through just below the pill, the pill disappearing, the player seek bar unchanged.
   Always restore `wm size reset` and `wm density reset`, even after a failure.
3. Join the three captures, the five-state captures and the two PNGs of this folder in **one** contact sheet with equal column widths, and look at
   it once: same proportions in every column, shadow not cut, icon strokes and text weights as in the mockup.

## Step 3: review (subagent B)
Give it the diff range, `AGENTS.md`, this file and `geometry.json`. It looks for: correctness bugs, broken project rules, changes to the player seek bar,
wrong volume sent while dragging, touches blocked around the pill, system fonts or theme colours, a second viewport, accessibility, locale errors, mismatches with
the specification. Findings only: file, line, problem, how it fails; max 10. Fix the confirmed ones and rerun only the affected tests. No second review.

## Step 4: docs and delivery
- `docs/ai/presentation.md`, "Shared shell & chrome": two or three lines on the pill (390 reference, no font scale, bundled font, no dB on system output) and on
  `EditorialSliderParts`. `docs/ai/testing.md`: how to run the geometry test and the captures.
- Commit, push, then tell the user in Italian: what changed, what the review found and what was fixed, widths checked, and what was not verified
  (USB and native DSD with a real DAC, real Samsung, Xiaomi or Oppo phones).

## Done when
- The geometry test passes for five states at 360 / 384 / 390 / 411 / 432, and at font scale 1.3.
- No text is hardcoded in `VolumeOverlay.kt`; the system state shows no dB; the decimal separator is always a point.
- The player seek bar is unchanged; unit and instrumented tests pass; no `!!`; docs updated; review findings closed; branch pushed.
