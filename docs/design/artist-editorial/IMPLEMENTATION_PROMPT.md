# Implementation prompt — Artist overview "Editorial" (audiophile-music-player)

Reply to the user in **Italian**. Work through every step without stopping to ask, and commit
after each one. Push only at the end.

## Goal
Restyle the **artist overview** screen (`ArtistDescriptionScreen`) to the approved
"Editorial" design, so it matches the Library and the album overview. This is
presentation-layer work only: no change to the data layer, playback, or the audio path.

**Prerequisite:** the Album Editorial work (`docs/design/album-editorial/`) is merged into
`feature/new-ui-v2`. This screen reuses its pieces. If it is not merged yet, stop and say so.

## Design source
- `docs/design/artist-editorial/artist-mockup.html` shows the whole scrolled page at 390 px
  wide. It is a design spec, not code to run. `{{…}}`, `<sc-for>` and `<sc-if>` are template
  syntax; the values live in the `<script>` at the bottom. Read 1 px as 1 dp, and a 1 px font
  size as 1 sp.
- The mini-player and tab bar sit at the bottom of the mockup only because it shows the
  whole scrolled page. In the app they stay where `AppShell` puts them. Do not touch them.

## What the design says (top to bottom)
1. **Hero, 440 dp tall, full-bleed**:
   - With a photo: use the artist photo (`artistImageUrl`, already cached by the existing
     enrichment).
   - **Without a photo** (offline, or no match): a **2×2 mosaic of the artist's own album
     covers**. Use 1 or 2 tiles when there are fewer albums. This replaces the placeholder
     icon. The app is local-first, so this case is common and has to look intentional.
   - A scrim on top: dark at the top for the status bar, clear in the middle, and fading to
     `AudiophileBlack` at the bottom.
   - Back button: a 44 dp glass capsule at the top left.
   - At the bottom left:
     - overline "ARTISTA": 11 sp, SemiBold, tracking 1.6;
     - name: 40 sp ExtraBold, tracking −1.2;
     - stats line: `4 album · 38 brani · 4 h 12 min · 58% Hi-Res`, 13 sp, with the Hi-Res
       percentage in `HiResGold`. Build it from `albumCount`, `allTracks.size`,
       `totalDurationMs` and `hiResTrackCount`.
2. **Actions**: a teal `PillButton` **Riproduci**, an outlined **Casuale**, and a heart
   (follow) pushed to the right.
3. **"Più ascoltati"**:
   - `SectionHeader`, with a "Tutti i brani" link that opens the artist's full track list
     (use an existing route, or leave the link out).
   - Up to 5 rows from `popularTracks`, which already holds the user's personal play
     counts. That is local data, so keep it.
   - Each row: rank in Roboto Mono 13 sp grey, cover 46 dp, title, album name, and on the
     right a `QualityBadge` above the mono spec.
   - Reuse `EditorialTrackRow` and give it a leading rank slot if it has none.
   - When `popularTracks` is empty, hide the section.
4. **"Album"**: a horizontal row of 150 dp covers, each with the title and then the year
   followed by a `QualityBadge`. Tapping a cover opens the album overview. Reuse
   `LibraryRecentAlbumCard`, extended with an optional year and badge line, or the
   carousel the Album work added.
5. **"Appare in"**: the same row with 120 dp covers, title and album artist, from
   `appearsOnAlbums`. Hide it when the list is empty.

## Rules
- Read `AGENTS.md`, `docs/ai/presentation.md` and `docs/ai/conventions.md` first. Read any
  other `docs/ai/` file only if a step touches its area.
- `BaseViewModel` and UDF; use cases have no `@Inject`; no `!!`, no `GlobalScope`, no
  hardcoded `Dispatchers.IO`; Compose only.
- Strings go in both `values/` (en) and `values-it/`. Every new component gets a
  `@Preview`. Update `docs/ai/presentation.md` at the end.
- Reuse first: `QualityBadge`, `LibraryTrackSpecFormatter`, `LibraryTrackQuality`,
  `EditorialTrackRow`, `PillButton`, `SectionHeader`, `LibraryEditorialTokens`,
  `LibraryRecentAlbumCard`, `GlassCapsule`, `TrackOptionsMenu`, `MotionTokens`.
- Delete the old `ArtistDescription*Section` components that the new screen no longer uses.
- Hero performance: load the mosaic covers with the image loader the project already uses,
  at tile size. Never decode full-size artwork four times.

## Steps (one commit each; compile after each)
Branch: `feature/artist-editorial`, cut from `feature/new-ui-v2` after the Album work is
merged.
1. Hero: photo or mosaic fallback, scrim, glass back button, name and stats line.
2. Action row and "Più ascoltati".
3. "Album" and "Appare in" rows, cleanup of the unused components, and the docs update.

After each step run `.\gradlew.bat :app:compileDebugKotlin` (on macOS/Linux,
`./gradlew :app:compileDebugKotlin`). After steps 2 and 3, also run
`.\gradlew.bat :app:testDebugUnitTest --tests "*Artist*"`. Do not run `assembleDebug`; the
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

- **The orchestrator implements every step itself, in order.** All three steps touch
  `ArtistDescriptionScreen`, its components and its ViewModel. Parallel writer agents would
  collide.
- **No exploration agents.** This prompt already names the data (`ArtistDescriptionUiModel`
  has every field the design needs) and the components. Read only what you change, and
  prefer symbol search over reading whole files.
- **Mid-tier helper**: use it only for work with no design decisions (Italian strings,
  missing previews), and only if briefing it costs less than doing the work yourself.
- **Reviewer, twice only**: after step 2 and after step 3. Give it the diff range and the
  paths of `AGENTS.md` and `docs/ai/presentation.md`. It reports and **does not edit
  files**. Fix its confirmed findings in a `fix(ui): address review findings …` commit.
- Light verification only: compile plus focused tests. No emulator, no screenshot loops.

## Coordination with the other Editorial prompts
- Run this after the Album prompt is merged, never in parallel with it.
- The Settings prompt can run in parallel, in its own branch or worktree. Expect only small
  `strings.xml` merge conflicts.

## Done means
- The mockup is reproduced faithfully, including the mosaic fallback. The compile and
  focused tests pass, and the docs are updated.
- Both review passes have run and their confirmed findings are fixed.
- `feature/artist-editorial` is merged into `feature/new-ui-v2` with `--no-ff`, and both
  branches are pushed. No pull request.
- The final report, in Italian, lists the commits, the review findings and fixes, and what
  the user should check on the phone. Include at least one artist with a photo and one
  without.
