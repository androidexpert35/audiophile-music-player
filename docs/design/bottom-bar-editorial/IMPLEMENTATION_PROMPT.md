# Implementation prompt — Bottom bar "Editorial" (audiophile-music-player)

Reply to the user in **Italian**. Work through every step without stopping to ask, and commit
after each one. Push only at the end.

## Goal
Rebuild the floating bottom bar (mini-player + tab bar) so that it is **identical to the
mockup**, not merely inspired by it, and so that it keeps the **same proportions on every
phone**: Pixel, Samsung, Oppo and any other device, whatever its display size setting.

Presentation layer only. No change to the data layer, to playback behaviour or to the
bit-perfect / USB / DSD audio path.

The Library, Album, Artist and Settings prompts say the glass bar is "already done, do not
touch". **That is wrong**: on `feature/new-ui-v2` the panel is opaque and the active tab has
no droplet. This prompt replaces those statements.

## Design source
`docs/design/bottom-bar-editorial/bottom-bar-mockup.html`. It is a design spec, not code to
run in the app. It shows the bar on Library, on Settings, and with no track loaded.

### Reference width: 411.43 dp, not 390
- The mockup frame is **411.43 px** wide. That is `ReferenceLayoutWidthDp`, the reference
  phone `TelemetryViewport` already uses.
- The original canvas was drawn at 390 px. Every number in this file and in the mockup has
  **already been converted** (× 411.43 / 390 = 1.055). Use them as written: 1 px = 1 dp, and a
  1 px font size = 1 sp. Do not convert them again, do not round them to whole dp, and do not
  take numbers from the 390 px mockups in the sibling folders.
- Library, Album, Artist and Settings may still scale with `libraryLayoutScale` (width / 390).
  Leave them alone. Their unconverted 390 values and the converted values here give the same
  physical size, so the bar lines up with those screens.

### Scaling on every phone
Samsung, Oppo and other skins default to a larger display size, so they have fewer dp across
the screen (about 360–384 instead of 411) and plain dp values look too big.

1. In `ReferenceLayoutScale.kt` add `shellLayoutScale(widthDp)`, which returns
   `widthDp / ReferenceLayoutWidthDp` clamped to **0.758–1.09**. Those limits match the
   window widths at which the screens stop scaling (312 and 448.5 dp). Do **not** use
   `referenceLayoutScale` for the bar: it stops at 1, so the bar would be too small on phones
   wider than 411 dp. Leave that function unchanged, because the telemetry sheet uses it.
2. Add a `ShellViewport` in `common/components/`. It measures the full window width and
   provides:
   - `LocalDensity` = `Density(system.density * scale, fontScale = 1f)`. The font scale is
     fixed on purpose, as on the Album screen: the rows have fixed heights, and manufacturer
     text magnification must not change the layout.
   - `LocalMinimumInteractiveComponentSize` = `0.dp`, so Material does not inflate the
     46.42 dp controls.
3. Draw everything that belongs to the bar inside it: panel, mini-player, tabs, droplet,
   shadow, blur radius and bottom fade. One unscaled value is enough to break the match.
4. Windows wider than 448.5 system dp (tablets, landscape): centre the bar at a maximum
   width of 448.5 system dp. The fade still spans the full width.
5. Insets and `onHeightChanged` are in **pixels**. Convert insets with the density of the
   place where you use them, and keep `LocalShellBottomPadding` in system dp as it is now,
   because the screens already convert it themselves.

The check that matters: at window widths of 360, 384, 411.43 and 448 dp, every element covers
the same share of the width. For example, the panel margin is always 2.56 % of the width and
the play button always 11.28 %.

## Specification (dp / sp at 411.43 dp)

### Panel
| Element | Value |
|---|---|
| Side margins | 10.55 left and right |
| Corner radius | 31.65 |
| Content inset | 7.38 on all sides (border 1.05 + padding 6.33) |
| Gap between the two rows | 4.22 |
| Total height | 132.92 with a track, 69.63 without |
| Fill | `#1E2430` at 62 % alpha (`AudiophileSurfaceContainer`) |
| Border | 1.05 wide, white at 10 % alpha, inside the bounds |
| Backdrop blur | CSS sigma 25.32 |
| Shadow | black at 50 % alpha, y offset 16.88, CSS blur 42.2 |

- **Bottom position**: the panel's bottom edge is at the larger of 14.77 from the screen edge
  and the navigation bar inset plus 4.22. This is the only value the mockup cannot show,
  because it has no system navigation bar.
- The material is a plain frosted panel: tint over blur. The mockup has **no lens, no edge
  refraction, no vibrancy and no specular highlight**, so do not add any. Turn off the
  default highlight and shadow of `drawBackdrop`.
- **Blur**: CSS `blur(24px)` is a Gaussian *sigma*. Android's blur effect takes a *radius* and
  uses `sigma = 0.57735 × radius + 0.5` (in px). If the library passes its value straight to
  Android, the radius is `(sigmaPx - 0.5) / 0.57735`, with `sigmaPx = 25.32.dp.toPx()`.
  Confirm how `blur()` in the backdrop library forwards the value before applying this.
- **Shadow**: CSS does not paint a shadow under the box itself. Clip it to the outside of the
  panel, otherwise it darkens the translucent surface.

### Mini-player row
| Element | Value |
|---|---|
| Row | height 59.08, horizontal padding 6.33, gap 12.66 between children, centred vertically |
| Cover | 46.42 × 46.42, radius 10.55 |
| Title | 14.77 sp, SemiBold 600, `#F4F7FF`, line height 17.3 sp, one line, ellipsis |
| Title–subtitle gap | 2.11 |
| Subtitle | 11.6 sp, Regular, `#BCC6D8`, line height 13.61 sp, gap 6.33 after the tag |
| Tag | 9.49 sp, Bold 700, letter spacing 0.63 sp, gold `#F0C96C` |
| Play / pause | circle 46.42, fill `#6AE7D4`, icon 21.1 in `#06231F` |
| Next | 46.42 × 46.42, no background, icon 23.21 in `#F4F7FF` |

- Order: cover, text, play/pause, next. The mockup has **no previous button**, so remove it
  from the mini-player, together with `onSkipPreviousClick`, `AppShellUiEvent.SkipPrevious` and
  whatever only that path used. The previous control on the full player stays.
- The buttons use the same 12.66 gap as every other child. Do not add extra spacing.
- Play, pause and next shapes come from the SVG paths in the mockup. Convert them to vector
  drawables; the Material icons have a different shape.
  The mockup shows the playing state. The play shape, also filled on a 24-unit viewport, is
  `M8 5.6v12.8a.9.9 0 0 0 1.4.8l10-6.4a.9.9 0 0 0 0-1.6l-10-6.4A.9.9 0 0 0 8 5.6z`.
- Subtitle: `[tag] artist · spec`.
  - The tag is **plain coloured text, with no box**, so do not use `QualityBadge`. Gold
    `HI-RES` for hi-res PCM, violet `DSD64` / `DSD128`… for DSD, with the colours that
    `QualityBadge` uses. No tag for other formats.
  - The spec is in Roboto, not mono: `24/96` for lossless PCM (without the codec), `2,8 MHz`
    for DSD, `MP3 320k` for lossy. Reuse `LibraryTrackSpecFormatter`; extend it if needed
    rather than writing a second formatter. With no known spec, omit the `·` as well.
  - When space is short, only the artist is ellipsized. The tag and the spec stay visible.
- Remove the old quality pill.

### Tab row
| Element | Value |
|---|---|
| Row | height 54.86, three equal columns, content centred |
| Icon | 25.32, stroke 1.9 in its 24-unit viewport |
| Droplet (active tab) | 92.84 × 48.53, radius 24.26, `#F4F7FF` at 12 % alpha |
| Droplet top highlight | 1.05, white at 18 % alpha |
| Icon colour | active `#6AE7D4`, inactive `#BCC6D8` |

- Icons only, no visible labels. Keep the labels as content descriptions. The existing
  `ic_nav_*` drawables are already correct.
- The inset highlight is a thin line along the **top inner edge** of the droplet that follows
  its curve (CSS `inset 0 1px 0`). It is not a full border.
- When the selected tab changes, the droplet slides to the new tab (reuse `MotionTokens`) and
  the icon colours cross-fade. With the animator duration scale at 0 it jumps. At first
  composition it appears in place, without sliding.
- The droplet is not draggable and does not refract. A draggable version exists on
  `origin/feature/liquid-glass-restyling-bottom-bar-navigation-ui`. Do not port it and do not
  merge that branch: it also upgrades the whole toolchain. You may read its `AppShell.kt` for
  the backdrop capture.

### Bottom fade
A vertical gradient under the panel, full width, anchored to the bottom of the screen:
`#090B10` at 0 % alpha → 85 % alpha at 55 % of the height → opaque at the bottom.
- Height 210.99 by default, 189.89 on the Settings routes.
- Not drawn on Album and Artist overview, nor when the shell chrome is hidden.
- It does not intercept touches.

## Structure
- `AppShell`: capture the content **and the fade** with `rememberLayerBackdrop()` +
  `Modifier.layerBackdrop(...)` in one full-size box. Draw `ShellBottomPanel` as a *sibling*
  above it. Never sample a backdrop from inside the content it captures. The `backdrop` and
  `shapes` libraries are already dependencies; add nothing and do not change versions.
- `ShellBottomPanel`: draw the glass on a background layer behind the controls. Touches on
  empty parts of the panel must not reach the list underneath.
- Put all measurements in one `ShellEditorialTokens` object. Do not change the values in
  `LiquidGlassTokens`, which belong to the telemetry sheet.
- Use `EditorialRoboto`, zero letter spacing unless given, and centred line heights, as in
  `SettingsViewport`. Use the existing theme colours where the hex value matches.

## Behaviour that must not change
- Tab selection rules in `AppBottomNavBar`: Library is selected on its own route, on the
  Album / Artist / Playlist overview routes and while the player is open; Settings on every
  `AppRoutes.settingsRoutes`.
- Mini-player expand / shrink when a track appears or disappears, and the panel fade.
- The outer measuring `Box` outside `AnimatedVisibility`, so the bottom padding never jumps.
- `ThrottledClick` on transport, tap on the mini-player opening the player, the snackbar
  position, and the memoized cover `ImageRequest`.
- Accessibility: content descriptions, `Role.Tab` with the selected state, and touch areas of
  at least 48 system dp **without changing the visual size** (Compose extends the touch bounds
  of `clickable` on its own).
- Playback position must not recompose the shell.

## Rules
- Read `AGENTS.md`, `docs/ai/presentation.md` and `docs/ai/conventions.md` first.
- UDF; no `!!`, no `GlobalScope`, no hardcoded `Dispatchers.IO`; Compose only. New strings go
  in both `values/` and `values-it/`.
- Previews for the whole bar at `widthDp` 360, 384, 411 and 448, plus one with no track.
- Update `docs/ai/presentation.md`, including the sentence that says the bottom bar and
  mini-player stay on "non-glass styling", and the stale KDoc in the files you change.

## Steps (one commit each; compile after each)
Branch: `feature/bottom-bar-editorial`, cut from the latest `feature/new-ui-v2`. The user's main
checkout may contain uncommitted work from someone else: use a separate worktree, and never
stash, commit or revert those changes.
1. `shellLayoutScale`, `ShellViewport`, `ShellEditorialTokens`, and unit tests that check the
   scale at 300, 360, 384, 411.43, 448 and 600 dp.
2. Backdrop capture and bottom fade in `AppShell`; frosted panel in `ShellBottomPanel`.
3. Mini-player row, its vector icons, the subtitle, and removal of the previous button.
4. Tab row with the sliding droplet.
5. Previews, cleanup and docs.

After each step run `.\gradlew.bat :app:compileDebugKotlin` (macOS/Linux:
`./gradlew :app:compileDebugKotlin`). After steps 1, 3 and 5 also run
`.\gradlew.bat :app:testDebugUnitTest` with `--tests` filters for the scale, shell and
`LibraryTrackSpecFormatter` tests. Do not run `assembleDebug`: the user checks on the phone.

## Execution architecture (keep token use low)
The tiers are model classes, not specific products. Use what your platform offers.

| Role | Tier | Examples | Reasoning effort |
|---|---|---|---|
| Orchestrator + implementer | **Top tier** | Claude Opus, or another provider's flagship model | Medium |
| Reviewer | **Top tier** | Same class as the orchestrator | High |
| Mid / small tier | Not needed | Claude Sonnet- or Haiku-class models | — |

- **One implementer does all the steps, in order.** They share the same four files, so
  parallel writers would collide, and no part is big enough to delegate.
- **No exploration agents.** This prompt names the files. Read only what you change.
- **One reviewer pass, after step 5.** Give it the diff range, this prompt, the mockup and the
  path of `AGENTS.md`. It compares every value in the specification with the code, then checks
  the scaling, the "must not change" list and the recursive-backdrop rule. It reports and
  **does not edit files**. Fix its confirmed findings in a
  `fix(ui): address review findings …` commit.

## Done means
- Every value in the specification matches the code, with no extra effects and nothing missing.
- The proportions are the same at 360, 384, 411.43 and 448 dp.
- The compile and focused tests pass, the docs are updated and the review findings are fixed.
- `feature/bottom-bar-editorial` is merged into `feature/new-ui-v2` with `--no-ff` after pulling
  its latest tip, the merged result compiles, and both branches are pushed. No pull request. If
  the main checkout's uncommitted work blocks the merge, do the merge in your own worktree.
- The final report, in Italian, lists the commits, the review findings and fixes, and what to
  check on the phone: the bar next to the mockup on a Pixel and on a Samsung or Oppo, gesture
  and three-button navigation, and scrolling smoothness under the blur.
