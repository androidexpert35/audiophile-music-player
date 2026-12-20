# Implementation prompt — Bottom bar "Editorial" + one 390 dp scale (audiophile-music-player)

Reply to the user in **Italian**. Work through every step without stopping to ask (one
exception, under "Steps"), and commit after each one. Push only at the end.

## Goal
Rebuild the floating bottom bar (mini-player + tab bar) so that it is **identical to the
mockup**, not merely inspired by it, and so that it keeps the **same proportions on every
phone**: Pixel, Samsung, Oppo and any other device, whatever its display size setting.

Also make **390 dp the single reference width of the whole app**, so every screen follows the
same rule as the bar.

Presentation layer only. No change to the data layer, to playback behaviour or to the
bit-perfect / USB / DSD audio path.

The Library, Album, Artist and Settings prompts say the glass bar is "already done, do not
touch". **That is wrong**: on `feature/new-ui-v2` the panel is opaque and the active tab has
no droplet. This prompt replaces those statements.

## Design source
`docs/design/bottom-bar-editorial/bottom-bar-mockup.html`. It is a design spec, not code to
run in the app. It shows the bar on Library, on Settings, and with no track loaded.

### Reference width: 390 dp, everywhere in the app
- The mockup frame is **390 px** wide, like every Editorial mockup in `docs/design/`. Read
  1 px as 1 dp, and a 1 px font size as 1 sp. Use the values as written.
- **390 dp is the only reference width allowed in this app.** Today the code has two:
  `libraryLayoutScale` uses 390, while `referenceLayoutScale` uses 411.43. Several screens do
  not scale at all. This prompt fixes that too (see "One scale for the whole app").
- Never convert the values to 411 dp, and never use a plain dp value outside a scaled frame.

### Why it has to scale
Samsung, Oppo and other skins default to a larger display size, so they have fewer dp across
the screen (about 360–384, against 411 on a Pixel) and unscaled controls look too big. Scaling
the density by `width / 390` makes every element cover the same share of the screen as in the
mockup. At window widths of 360, 384, 390, 411 and 448 dp, the panel margin is always 2.56 % of
the width and the play button always 11.28 %.

## One scale for the whole app
1. In `common/components/`, replace the content of `ReferenceLayoutScale.kt` with a single
   `appLayoutScale(widthDp) = (widthDp / 390f).coerceIn(0.8f, 1.15f)` and one
   `ReferenceLayoutWidthDp = 390f`. Delete `libraryLayoutScale`, `referenceLayoutScale` and
   `telemetryLayoutScale`, and move their callers and tests to the new function. The number
   411.43 must no longer appear as a reference width in the code, the tests or the docs.
2. Add one shared `AppViewport` next to it, and make `LibraryViewport`, `SettingsViewport` and
   `TelemetryViewport` use it instead of repeating the density code. It provides:
   - `LocalDensity` = `Density(system.density * scale, fontScale)`. The user's font scale is
     kept by default. A parameter fixes it at 1, as Album already does.
   - `LocalMinimumInteractiveComponentSize` = `48.dp / scale`.
   - `LocalShellBottomPadding` converted to the scaled dp, **once only**: check that no screen
     converts it a second time.
3. Put every surface that has no scaled frame yet inside `AppViewport`:
   - full screens: `PlayerScreen`, `SearchScreen`, `PlaylistOverviewScreen`,
     `OnboardingScreen`;
   - overlays: the volume overlay, the lyrics and queue sheets, and the custom dialogs;
   - the bottom bar, as described below.
   Dialogs, sheets and menus open in their own window, which may reset `LocalDensity`. Check
   each one, and apply the scale inside its content if it does.
4. Never nest two scaled frames: the scale would be applied twice. Each surface is scaled once,
   at its root. Gesture distances and insets stay in pixels.
5. Apart from scaling, do not restyle those screens and do not change their dp values. Two
   effects are expected: the telemetry sheet, until now on 411.43, becomes about 5 % larger,
   and unscaled screens change size slightly. Check that nothing clips at 360 dp with font
   scale 1.3.
6. Protect the rule: a unit test for `appLayoutScale` at 300, 360, 384, 390, 411, 448.5 and
   600 dp, and a short "Layout scale" section in `docs/ai/presentation.md` that says every new
   screen, sheet or dialog must use `AppViewport`, with 390 dp as the only reference.

### The bar inside that frame
- Wrap the bar in `AppViewport` with the font scale **fixed at 1**: its rows have fixed heights
  and manufacturer text magnification must not change the layout. Inside the bar, set
  `LocalMinimumInteractiveComponentSize` to `0.dp`, so Material does not inflate the 44 dp
  controls.
- Everything that belongs to the bar is drawn inside it: panel, mini-player, tabs, droplet,
  shadow, blur radius and bottom fade.
- Windows wider than 448.5 system dp (tablets, landscape): centre the bar at a maximum width of
  448.5 system dp. The fade still spans the full width.
- Insets and `onHeightChanged` are in **pixels**. Convert insets with the density of the place
  where you use them. `AppShell` keeps publishing `LocalShellBottomPadding` in system dp.

## Specification (dp / sp at 390 dp)

### Panel
| Element | Value |
|---|---|
| Side margins | 10 left and right |
| Corner radius | 30 |
| Content inset | 7 on all sides (border 1 + padding 6) |
| Gap between the two rows | 4 |
| Total height | 126 with a track, 66 without |
| Fill | `#1E2430` at 62 % alpha (`AudiophileSurfaceContainer`) |
| Border | 1 wide, white at 10 % alpha, inside the bounds |
| Backdrop blur | CSS sigma 24 |
| Shadow | black at 50 % alpha, y offset 16, CSS blur 40 |

- **Bottom position**: the panel's bottom edge is at the larger of 14 from the screen edge
  and the navigation bar inset plus 4. This is the only value the mockup cannot show,
  because it has no system navigation bar.
- The material is a plain frosted panel: tint over blur. The mockup has **no lens, no edge
  refraction, no vibrancy and no specular highlight**, so do not add any. Turn off the
  default highlight and shadow of `drawBackdrop`.
- **Blur**: CSS `blur(24px)` is a Gaussian *sigma*. Android's blur effect takes a *radius* and
  uses `sigma = 0.57735 × radius + 0.5` (in px). If the library passes its value straight to
  Android, the radius is `(sigmaPx - 0.5) / 0.57735`, with `sigmaPx = 24.dp.toPx()`.
  Confirm how `blur()` in the backdrop library forwards the value before applying this.
- **Shadow**: CSS does not paint a shadow under the box itself. Clip it to the outside of the
  panel, otherwise it darkens the translucent surface.

### Mini-player row
| Element | Value |
|---|---|
| Row | height 56, horizontal padding 6, gap 12 between children, centred vertically |
| Cover | 44 × 44, radius 10 |
| Title | 14 sp, SemiBold 600, `#F4F7FF`, line height 16.4 sp, one line, ellipsis |
| Title–subtitle gap | 2 |
| Subtitle | 11 sp, Regular, `#BCC6D8`, line height 12.9 sp, gap 6 after the tag |
| Tag | 9 sp, Bold 700, letter spacing 0.6 sp, gold `#F0C96C` |
| Play / pause | circle 44, fill `#6AE7D4`, icon 20 in `#06231F` |
| Next | 44 × 44, no background, icon 22 in `#F4F7FF` |

- Order: cover, text, play/pause, next. The mockup has **no previous button**, so remove it
  from the mini-player, together with `onSkipPreviousClick`, `AppShellUiEvent.SkipPrevious` and
  whatever only that path used. The previous control on the full player stays.
- The buttons use the same 12 gap as every other child. Do not add extra spacing.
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
| Row | height 52, three equal columns, content centred |
| Icon | 24, stroke 1.9 in its 24-unit viewport |
| Droplet (active tab) | 88 × 46, radius 23, `#F4F7FF` at 12 % alpha |
| Droplet top highlight | 1, white at 18 % alpha |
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
- Height 200 by default, 180 on the Settings routes.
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
- Previews for the whole bar at `widthDp` 360, 390, 411 and 448, plus one with no track.
- Update `docs/ai/presentation.md`, including the sentence that says the bottom bar and
  mini-player stay on "non-glass styling", and the stale KDoc in the files you change.

## Steps (one commit each; compile after each)
Branch: `feature/bottom-bar-editorial`, cut from the latest `feature/new-ui-v2`, in a separate
worktree.

**Check first:** the user's main checkout may hold uncommitted work from another agent in files
this prompt also changes (`SettingsViewport.kt`, `PlayerScreen.kt`, Library components,
`presentation.md`). If it is still there, this is the one case where you stop: ask the user to
have it committed, then start. Never stash, commit or revert it yourself.
1. `appLayoutScale` and `AppViewport` with their tests; move Library, Album, Artist, Settings
   and the telemetry sheet to them. Remove the old functions.
2. Backdrop capture and bottom fade in `AppShell`; frosted panel in `ShellBottomPanel`.
3. Mini-player row, its vector icons, the subtitle, and removal of the previous button.
4. Tab row with the sliding droplet.
5. `AppViewport` on the screens, sheets, dialogs and overlays that do not scale yet.
6. Previews, cleanup and docs.

After each step run `.\gradlew.bat :app:compileDebugKotlin` (macOS/Linux:
`./gradlew :app:compileDebugKotlin`). After steps 1, 3, 5 and 6 also run
`.\gradlew.bat :app:testDebugUnitTest` with `--tests` filters for the scale, shell, telemetry,
player and `LibraryTrackSpecFormatter` tests. Do not run `assembleDebug`: the user checks on the phone.

## Execution architecture (keep token use low)
The tiers are model classes, not specific products. Use what your platform offers.

| Role | Tier | Examples | Reasoning effort |
|---|---|---|---|
| Orchestrator + implementer | **Top tier** | Claude Opus, or another provider's flagship model | Medium |
| Reviewer | **Top tier** | Same class as the orchestrator | High |
| Mid / small tier | Not needed | Claude Sonnet- or Haiku-class models | — |

- **One implementer does all the steps, in order.** Every step builds on the
  shared frame from step 1, so parallel writers would collide.
- **No exploration agents.** This prompt names the files. Read only what you change.
- **One reviewer pass, after step 6.** Give it the diff range, this prompt, the mockup and the
  path of `AGENTS.md`. It compares every value in the specification with the code, then checks
  that every surface is scaled exactly once on 390 dp, the "must not change" list and the recursive-backdrop rule. It reports and
  **does not edit files**. Fix its confirmed findings in a
  `fix(ui): address review findings …` commit.

## Done means
- Every value in the specification matches the code, with no extra effects and nothing missing.
- The proportions are the same at 360, 384, 390, 411 and 448 dp, on every screen of the app.
- 390 is the only reference width left in the code, and no surface is scaled twice or not at all.
- The compile and focused tests pass, the docs are updated and the review findings are fixed.
- `feature/bottom-bar-editorial` is merged into `feature/new-ui-v2` with `--no-ff` after pulling
  its latest tip, the merged result compiles, and both branches are pushed. No pull request. If
  the main checkout's uncommitted work blocks the merge, do the merge in your own worktree.
- The final report, in Italian, lists the commits, the review findings and fixes, and what to
  check on the phone: the bar next to the mockup on a Pixel and on a Samsung or Oppo, gesture
  and three-button navigation, the player, search, playlist and audio details at the new scale, and scrolling smoothness under the blur.
