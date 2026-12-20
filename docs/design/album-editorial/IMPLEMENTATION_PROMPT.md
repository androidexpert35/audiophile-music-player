# Implementation prompt — Album overview "Editorial" (audiophile-music-player)

Reply to the user in **Italian**. Work through every step without stopping to ask, and commit
after each one. Push only at the end.

## Goal
Restyle the **album overview** screen to the approved "Editorial" design. The Library screen
(`feature/new-ui-v2`) already uses this style. This is presentation-layer work only: no change
to the data layer, playback, or the bit-perfect / USB / DSD audio path.

## Design source
- `docs/design/album-editorial/album-mockup.html` shows the whole scrolled page at 390 px
  wide. It is a design spec, not code to run. `{{…}}`, `<sc-for>` and `<sc-if>` are template
  syntax; the values live in the `<script>` at the bottom. Read 1 px as 1 dp, and a 1 px font
  size as 1 sp.
- The mini-player and tab bar sit at the bottom of the mockup only because it shows the
  whole scrolled page. In the app they stay where `AppShell` puts them. Do not touch them.
- The Library screen is the reference for every shared detail. Look at its components
  before you write a new one.

## What the design says (top to bottom)
1. **Background tint**: a soft blur of the cover's colours behind the top of the page,
   fading to `AudiophileBlack` (#090B10). Reuse the player's `BlurredBackground` approach.
2. **Top bar**: two 44 dp glass capsule buttons, Back on the left and ⋮ on the right. The
   ⋮ button opens the existing album overflow menu (add to playlist, play next, add to
   queue). Use `GlassCapsule` / `LiquidGlassTokens` where it fits. On scroll, the title
   collapses into a glass top bar.
3. **Cover**: 240 dp square, centred, 18 dp corners, with a deep shadow.
4. **Title block, centred**:
   - Overline "ALBUM · {year}": 11 sp, SemiBold, tracking 1.6, OnSurfaceVariant.
   - Title: 32 sp ExtraBold, tracking −0.9.
   - Artist name: 16 sp SemiBold in teal (#6AE7D4). Tapping it opens the artist screen.
5. **Album signal line**, the same idea as the player's signal line:
   - The layout is `[QualityBadge] FLAC 24/96 · 9 brani · 58 min`, with the spec in
     Roboto Mono 11 sp.
   - When the tracks have different qualities, show `Misto · 7 Hi-Res, 2 CD` instead.
   - Source it from the existing `AlbumOverviewUiModel` fields: `hiResTrackCount`,
     `losslessTrackCount`, `maxSampleRateHz`, `maxBitDepth`, `codecSummary`,
     `totalDurationMs`.
6. **Actions**: a teal `PillButton` **Riproduci**, an outlined **Casuale**, and a heart
   pushed to the right. These are the same components as the Library Songs tab.
7. **Tracklist grouped by disc**:
   - Each disc header uses `LetterHeader` ("Disco 1"). Show the headers only when
     `discCount > 1`.
   - Each row is 52 dp: the track number in Roboto Mono 13 sp grey (#9EA7B8), the title
     15 sp SemiBold, the duration, and a ⋮ that opens `TrackOptionsMenu`.
   - A row shows its own spec line (mono 11 sp) **only when its quality differs from the
     album's main quality**. Never repeat the tag on every row.
   - The playing row has an 8% teal background with 14 dp corners and a teal title.
     Animated equaliser bars replace the track number. Reuse the bars from the Library
     and respect reduced motion.
8. **"Altro di {artista}"**: a `SectionHeader` and a horizontal row of 150 dp covers with
   the title and year. Reuse `LibraryRecentAlbumCard`. The data must come from an
   **existing** use case or repository query. If none exists, leave the section out and
   say so in the final report. Do not add data-layer code.
9. There is no "Dettagli file" block. The user removed it.

## Rules
- Read `AGENTS.md`, `docs/ai/presentation.md` and `docs/ai/conventions.md` first. Read any
  other `docs/ai/` file only if a step touches its area.
- `BaseViewModel` and UDF; use cases have no `@Inject`; no `!!`, no `GlobalScope`, no
  hardcoded `Dispatchers.IO`; Compose only.
- Strings go in `strings.xml` in **both** `values/` (en) and `values-it/`.
- Every new component gets a `@Preview`. Update `docs/ai/presentation.md` at the end.
- Reuse first: `QualityBadge`, `LibraryTrackSpecFormatter`, `LibraryTrackQuality`,
  `PillButton`, `SectionHeader`, `LetterHeader`, `LibraryEditorialTokens`,
  `LibraryRecentAlbumCard`, `TrackOptionsMenu`, `MotionTokens`,
  `LocalShellBottomPadding`. Delete the old `AlbumDetail*` and `AlbumOverviewSummaryCard`
  components that the new screen no longer uses.
- Keep the per-row playing-state `derivedStateOf` pattern that the Library uses, so that
  only the two rows whose playing state changes recompose.

## Steps (one commit each; compile after each)
Branch: `feature/album-editorial`, cut from `feature/new-ui-v2`.
1. Hero: background tint, glass top bar with the collapse-on-scroll behaviour, cover and
   title block.
2. Album signal line and action row.
3. Tracklist: disc headers, rows, the rule for when a row shows its spec, and the playing
   row.
4. "Altro di {artista}" (or the documented skip), cleanup of the unused components, and
   the docs update.

After each step run `.\gradlew.bat :app:compileDebugKotlin` (on macOS/Linux,
`./gradlew :app:compileDebugKotlin`). After steps 3 and 4, also run
`.\gradlew.bat :app:testDebugUnitTest --tests "*Album*"`. Do not run `assembleDebug`; the
user checks the screen on their phone.

## Execution architecture (keep token use low)
The tiers below are model classes, not specific products. Use whatever your platform
offers at that level.

| Role | Tier | Examples | Reasoning effort |
|---|---|---|---|
| Orchestrator + implementer | **Top tier** | Claude Opus, or another provider's flagship model | Medium |
| Reviewer | **Top tier** | Same class as the orchestrator | High |
| Mechanical helper (optional) | **Mid tier** | Claude Sonnet, or another provider's mid-size model | Low / medium |
| Small tier | Not needed | Claude Haiku-class models | — |

- **The orchestrator implements every step itself, in order.** All the steps touch the same
  files (`AlbumOverviewScreen`, its components and `AlbumOverviewViewModel`). Parallel
  writer agents would collide, and each would have to re-read the whole context.
- **No exploration agents.** This prompt already names the data, the components and the
  files. Read only what you change, and prefer symbol search over reading whole files.
- **Mid-tier helper**: use it only for work with no design decisions, such as filling
  `values-it/` strings from the English ones or writing missing previews. Skip it if it
  would cost more context to brief than to do the work yourself.
- **Reviewer, twice only**: after step 3 and after step 4. Give it the diff range
  (`git diff <base>..HEAD`) and the paths of `AGENTS.md` and `docs/ai/presentation.md`.
  It looks for correctness bugs, broken project rules, regressions and missing edge
  cases, and it **does not edit files**. Fix its confirmed findings in a
  `fix(ui): address review findings …` commit.
- Light verification only: compile plus focused tests. No emulator, no screenshot loops.

## Coordination with the other Editorial prompts
- **Album → Artist**: the Artist prompt reuses what this one creates. Run Album first, or
  run them one after the other, never in parallel.
- **Settings** touches different files and can run in parallel, in its own branch or
  worktree. Expect only small `strings.xml` merge conflicts.

## Done means
- The mockup is reproduced faithfully, and the compile and focused tests pass.
- The docs are updated.
- Both review passes have run and their confirmed findings are fixed.
- `feature/album-editorial` is merged into `feature/new-ui-v2` with `--no-ff`, and both
  branches are pushed. No pull request.
- The final report, in Italian, lists the commits, what each review found and what was
  fixed, and what the user should check on the phone.
