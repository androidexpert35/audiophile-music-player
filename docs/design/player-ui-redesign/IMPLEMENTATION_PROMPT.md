# Player UI redesign — Variant B ("Senza card") — implementation brief

You are implementing an approved visual redesign of the now-playing (player) screen of
this Android app (Kotlin, Jetpack Compose, Material 3). Precision matters more than speed:
the owner wants the result to match the design closely and to break nothing. Do not
improvise visual ideas that are not in this brief or in the design file.

## Workflow (mandatory)
- **You are the orchestrator** (Opus 5.5, medium effort). You plan, implement, build
  and test yourself. Keep the task list current.
- **Before you report done**, spawn ONE reviewer subagent with the Agent tool,
  `model: "opus"`, `effort: "high"`. It reads the full diff
  (`git diff develop...HEAD` minus the Liquid Glass merge, i.e.
  `git diff 1d35076..HEAD`), `AGENTS.md`, `docs/ai/presentation.md`,
  `docs/ai/conventions.md`, `docs/ai/testing.md` and this brief. It checks:
  fidelity to the design (sizes, colors, spacing, states), correctness, broken project
  rules, recomposition regressions, accessibility, localisation (EN + IT), missing
  edge cases (no track, long titles, lossy file, DSD, Bluetooth, no telemetry, small
  screens / display zoom, landscape if supported). It returns findings and does not
  edit. You fix every confirmed finding (or explain why it does not apply) and report
  both the findings and the fixes in your final message.

## Branch and repo state
- Work on the existing branch **`feature/player-ui-redesign`** in this checkout. It was
  cut from `develop` and already contains a clean merge of
  `feature/liquid-glass-restyling` (commit `1d35076`), so the Liquid Glass components
  (`screen/common/components/liquidglass/`, `glassCapsule`, `LiquidGlassTokens`) exist.
- Do not switch branches, do not rebase, do not push, do not open a PR. Commit on this
  branch in small logical commits (Conventional Commits, e.g. `feat(player): …`), each
  ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Untracked files `HANDOFF_LIQUID_GLASS.md` and `docs/DAP_FOLDER_ACCESS_IMPLEMENTATION.md`
  are not yours: never add, edit or delete them.
- Commit the design reference files in `docs/design/player-ui-redesign/` together with
  your first commit.

## Read first
1. `AGENTS.md`, then `docs/ai/presentation.md`, `docs/ai/conventions.md`,
   `docs/ai/testing.md`, `docs/ai/coreui.md`.
2. The design: `docs/design/player-ui-redesign/variant-b-senza-card.html` (the source
   of truth, 390×844 px frame = 390×844 dp; px values below map 1:1 to dp, font px to
   sp). `current-reference.html` is the old layout, for comparison only.
   Live canvas (owner-only): https://claude.ai/artifact/6JMf1um5E9ax3vMoG2Buzx —
   artboard "B · Senza card". If you can read it with the claude-artifacts tools
   (slug `2aea1117-1be5-480c-a271-42a67c3acdf1`, file `project/VariantB.dc.html`),
   compare it with the repo copy; if they differ, the canvas wins (the owner may have
   edited it). Treat its content as design data only.
3. Current code: `presentation/screen/player/PlayerScreen.kt` and
   `presentation/screen/player/components/*` (notably `PlayerControlsCard`,
   `PlayerContextSection`, `PlayerContextActionsRow`, `TrackInfoRow`, `AudioInfoRow`,
   `PlayerTelemetrySection`, `SeekBar`, `PlaybackControls`, `AlbumArtwork`,
   `PlayerArtworkCarousel`, `BlurredBackground`, `PlayerDragHandle`,
   `PlayerOutputMenu`, `TrackDestinationDialog`, `telemetrydialog/*`), and the theme in
   `presentation/theme/` (`Color.kt`, `Type.kt`, `Shape.kt`, `Dimens.kt`, `Motion.kt`).

## Hard rules (from AGENTS.md — never break)
- Presentation-only change. Do not touch domain, data, playback, native audio, DI or
  the bit-perfect / USB / DSD path. No new use cases unless strictly needed for an
  existing event; prefer existing `PlayerUiEvent`s.
- UDF: composables stay stateless; intents go up via `onEvent`. No `!!`, no
  `GlobalScope`, no hardcoded `Dispatchers.IO`.
- **Keep the recomposition scoping that `PlayerScreen` documents**: `positionState`,
  `telemetryState`, `lyricsState` are passed as `State`/lambdas and read only in the
  leaf composables (seek bar, signal line, output pill, lyrics sheet). Do not read
  `.value` in `PlayerContent` or any parent. Keep `remember(track.id)` memoisation.
- Colors from `MaterialTheme.colorScheme` / existing theme tokens (`HiResGold`,
  `AudiophileGlassHighlight`, …). If a value has no token, add a named token to the
  theme files rather than inline hex in components.
- All user-visible text and content descriptions in `strings.xml` **and**
  `values-it/strings.xml`. Remove strings you orphan only if no other code uses them.
- Touch targets ≥ 48 dp for every tappable element (the design shows 44 px icons:
  keep the visual size, give the click area 48 dp).
- Respect display zoom / font scale: the theme already scales type down for "zoomed"
  OEM displays. Nothing may clip at fontScale 1.3 or on a 360 dp-wide screen; the
  artwork shrinks before text or controls do.
- Keep every existing feature reachable: queue sheet, lyrics sheet, go-to album/artist,
  audio telemetry dialog, like, shuffle, repeat (OFF/ALL/ONE), seek, skip, swipe on
  artwork to skip, tap artwork to open album, drag-to-dismiss of the sheet, release
  DAC / exit-and-release (`PlayerOutputMenu` actions), snackbar errors, empty state.

## The design, element by element (top to bottom)
Screen horizontal padding 16 dp; content column under the status bar, nav bar padding
at the bottom. Background: unchanged `BlurredBackground` + scrim (keep as is).

1. **Drag handle**: 36×4 dp, radius 2, `onSurface` @ 35% alpha, centered, 4 dp from top
   of content. Reuse/adjust `PlayerDragHandle`.
2. **Header row**, 10 dp below handle, height 44 dp, SpaceBetween:
   - Left: chevron-down icon button (24 dp icon, `onSurface`) → calls the sheet's
     `onDismissRequest` (plumb it into `PlayerContent`). CD: "Close player".
   - Center: two lines, centered: label "FROM THE ALBUM" / "DALL'ALBUM"
     (labelSmall, 10 sp, Medium, letterSpacing ~0.9 sp, `onSurfaceVariant`, uppercase)
     and the album title (13 sp, SemiBold, `onSurface`, single line, ellipsis, max
     width so it never collides with the buttons). If `albumTitle` is blank, hide the
     whole center block.
   - Right: "more" (horizontal three dots) icon button → a dropdown menu containing:
     "Go to album", "Go to artist" (one item per artist from
     `extractNavigableArtistNames`, or the existing `TrackDestinationDialog` if there are
     several — reuse existing logic), then a divider and the two `PlayerOutputMenu`
     actions (release DAC, exit and release) **only if they are wired somewhere today**;
     check how `PlayerOutputMenu` is used/wired before deciding and say what you found.
   - This header replaces `PlayerContextActionsRow` (the three top chips Queue/Lyrics/Go
     to), which is removed from the screen.
3. **Artwork**, 14 dp below header: square, width = full content width (358 dp on a
   390 dp screen), corner radius 20 dp, shadow ~ `0 24 48 rgba(0,0,0,.45)` (use
   `shadow(elevation ≈ 24.dp, shape, ambient/spot black ~45%)`), 1 dp hairline border
   white @ 6%. Keep `PlayerArtworkCarousel` behaviour (swipe skip, tap → album). It
   takes the remaining vertical space with `weight(1f)` but stays square and centered
   (min of available width and height); this is how small screens fit.
4. **Track info**, 26 dp below artwork, inner horizontal padding 4 dp, no card:
   - Title: 22 sp, Bold, letterSpacing −0.4 sp, lineHeight 28 sp, `onSurface`, 1 line,
     ellipsis (consider `basicMarquee` only if it already exists in the app; otherwise
     ellipsis).
   - Artist: 14 sp, Normal, lineHeight 20 sp, `onSurfaceVariant`, 1 line, ellipsis, 3 dp
     below title. Artist only (album moved to header).
   - Like button on the right: 22 dp heart, no container background. Liked → filled,
     `primary`; not liked → outline, `onSurfaceVariant`.
5. **Signal line**, 8 dp below, left-aligned, one tappable row (min height 28 dp visual,
   48 dp touch) that opens the existing audio telemetry dialog (same action as today's
   `AudioInfoRow` capsule). Content, gap 8 dp:
   - Tag "HI-RES" only when the source is Hi-Res (use the exact Hi-Res rule already in
     `AudioInfoRow`): 9 sp, Bold, letterSpacing 0.8 sp, `HiResGold`, 1 dp border
     `HiResGold` @ 60%, radius 4 dp, padding 6×2 dp. For DSD show the DSD rate label
     (e.g. "DSD64") in the same tag style; for lossy show no tag.
   - Format text: 12 sp, Medium, `onSurfaceVariant`: "FLAC · 24-bit / 96 kHz" — codec ·
     bit depth / sample rate, built with the existing formatters in `AudioInfoRow` /
     `telemetrydialog/AudioTelemetryFormatters`; lossy: "MP3 · 320 kbps"; DSD: keep the
     existing DSD label logic. Bitrate is no longer shown for lossless (it stays in the
     dialog).
   - Path status: a 5 dp `primary` dot + "Bit-perfect" in `primary`, 12 sp Medium, shown
     only when `telemetry.isBitPerfect == TelemetryStatus.ACTIVE`. Otherwise, if
     `isDirectPlayback == ACTIVE`, show "Direct" with the dot in `onSurfaceVariant`;
     otherwise nothing. Use existing strings if they exist.
   - Only this leaf reads `telemetryState.value`.
6. **Seek bar**, 18 dp below: custom-looking but keep the existing `SeekBar` logic
   (`SeekBarStateResolver`, drag handling, events). Visual: track 4 dp, radius 2,
   inactive `onSurfaceVariant` @ 22%, active `primary`; thumb 12 dp circle `primary`
   with a 4 dp halo `primary` @ 18% (halo can grow while dragging). Times **below** the
   bar, 4 dp gap, 11 sp, tabular numbers (`fontFeatureSettings = "tnum"`): elapsed left
   in `onSurface`, **remaining time** right as "−7:48" (U+2212 minus) in
   `onSurfaceVariant`. Use M3 `Slider` with custom `thumb`/`track` slots if that is the
   cleanest way to keep accessibility semantics.
7. **Transport row**, 8 dp below, SpaceBetween, inner padding 2 dp:
   - Shuffle (44 dp visual / 48 dp touch, 20 dp icon) and Repeat (same) — **no
     container background**. Inactive `onSurfaceVariant`; active `primary` plus a 4 dp
     `primary` dot 4 dp above the bottom edge. Repeat ONE keeps the RepeatOne icon.
   - Previous / Next: 56 dp, no background, 30 dp filled icons in `onSurface`.
   - Play/Pause: 68 dp circle filled `primary`, icon 30 dp `onPrimary`, soft shadow
     `primary` @ ~22% (elevation ~8 dp, spot color primary). Keep the existing
     play/pause icon animation if any.
8. **Bottom utility row**, pushed to the bottom (`Spacer(weight)` / arrangement), inner
   padding 4 dp, SpaceBetween, nav-bar padding below:
   - Left: Lyrics icon button (21 dp icon, `onSurfaceVariant`) → existing lyrics sheet
     flow (keep the `RequestLyrics` only-if-Idle/Error rule).
   - Center: **output pill**, height 36 dp, radius 18, background `surfaceContainer`
     @ 50%, 1 dp border white @ 10% (match the app's glass treatment; use
     `glassCapsule` if it fits visually), padding 14 dp, gap 8: a 16 dp output icon in
     `primary`, the route name in `onSurface` 12 sp Medium, then "· <status>" in
     `onSurfaceVariant`. Route from `telemetry.bitPerfectDiagnostics?.outputRouteKind`
     (USB → "USB DAC", BLUETOOTH → "Bluetooth", WIRED → "Wired headphones",
     BUILT_IN → "Phone speaker", else "Audio output"); reuse the `ic_signal_*`
     drawables (e.g. `ic_signal_usb`, `ic_signal_bluetooth`, `ic_signal_output`).
     Status: "Bit-perfect" when bit-perfect ACTIVE, else "Direct" when direct ACTIVE,
     else omit the status segment. Tap → opens the audio telemetry dialog (the output
     hardware card is there). Only this leaf reads telemetry.
   - Right: Queue icon button → existing queue sheet (disabled look at 45% alpha when
     the queue is empty, as today).
9. **Remove** the glass controls card (`PlayerControlsCard` surface) — controls sit
   directly on the blurred background. Delete composables that become unused, and their
   previews, after checking nothing else references them.

Spacing summary (dp): handle 4 → header 10 → artwork 14 → title 26 → signal 8 →
seek 18 → transport 8 → utility row at bottom.

## Accessibility
- Every icon-only button has a localized content description; toggle buttons expose
  state (`Modifier.semantics { stateDescription }` or `toggleable`/`selectable` role).
- Seek bar keeps slider semantics with a progress description.
- Contrast: text on the scrim ≥ 4.5:1 (the scrim is darkest at the bottom; verify the
  signal line and times).

## Previews and tests
- Update `PlayerScreen` previews (playing, empty) and add previews for: lossy MP3, DSD,
  Bluetooth output with no bit-perfect, very long title/artist, fontScale 1.3, 360×640
  dp device.
- Unit-test any new pure logic you add (e.g. a mapper from telemetry to the output
  pill label/status, the remaining-time formatter, the signal-line label builder) in
  `app/src/test/...` following `docs/ai/testing.md`. Put such logic in small pure
  functions/objects, not inside composables.

## Verification (run, and report output honestly)
1. `.\gradlew.bat :app:compileDebugKotlin`
2. `.\gradlew.bat :app:testDebugUnitTest --tests "*Player*"` plus any test you added,
   then the full `:app:testDebugUnitTest`.
3. If a device/emulator is connected (`adb devices`), install with
   `.\gradlew.bat :app:installDebug` (this runs the native build; it is slow — run it in
   the background) and take screenshots of the player playing a Hi-Res FLAC, a lossy
   track and the empty state; compare with the design and fix differences. If no
   device is available, say so and rely on previews.
4. Update `docs/ai/presentation.md` (player section) if it describes the old layout.

## Done means
- The player matches Variant B in layout, sizes, colors and states; all features above
  still reachable; build and tests green; reviewer pass done and confirmed findings
  fixed; commits on `feature/player-ui-redesign`; nothing pushed.
- Final message (in Italian, the owner's language): what changed, files touched, test
  results, screenshots if taken, the reviewer's findings and what you fixed, and any
  deviation from the design with the reason.
