# Implementation prompt — Libreria "Editorial" (audiophile-music-player)

Reply to the user in **Italian**. The user has given a full go-ahead: work through all
the steps without stopping to ask, and commit after each one. Push only at the end.

## Goal
Port the approved **Editorial** design of the Library screen to Jetpack Compose, so the
Library matches the redesigned player (same palette, gold quality tags, Liquid Glass shell).
Presentation layer only: no change to domain, data, playback or the audio path.

## Design source (read ONLY these two artboards)
Claude Design canvas: https://claude.ai/artifact/JxVL4VJ4Y8MDtJSqj8Tkte
- `project/Editorial.dc.html` → tab **Panoramica** (approved)
- `project/EditorialBrani.dc.html` → tab **Brani** (approved)

Read them with the artifacts `read_file` tool (slug `916ab903-21c8-4206-8ff4-c91811a5e1ff`).
Ignore `Main.dc.html` and `Pro.dc.html`: these are rejected directions. Measurements are
CSS px at 390×844: treat 1 px as 1 dp and 1 px font as 1 sp.

## What the design says
- **Header**: "Libreria" 40sp ExtraBold, letter-spacing −1.2. On the right are two 44dp
  outlined circle buttons, **Aggiorna** (refresh, keeps `isRefreshing`) and **+** (new
  playlist). There is no stats line under the title (the user removed it).
- **Text tabs** replace the Material filter chips: Panoramica · Album · Artisti · Brani ·
  Playlist, 15sp. The active tab is OnSurface Bold with a 2dp teal (#6AE7D4) underline,
  the others are OnSurfaceVariant. A hairline sits under the row. **Panoramica** is a NEW
  first tab and the default. The app is **local files only**: no "Per te",
  recommendations or anything online.
- **Panoramica**:
  1. Hero card "Riprendi l'ascolto", 212dp tall with 22dp corners: the artwork of the last
     played album, a bottom scrim, title 26sp ExtraBold, the HI-RES tag, the artist, and a
     52dp teal play button. Source: `recentlyPlayedTrackIds.first()`. Hide the card when
     the history is empty. Leave out "brano 7 di 9" unless the data exists cheaply.
  2. "Nuovi nella cartella": a horizontal row of 150dp covers with title and artist,
     sorted by `Track.dateAdded` desc and grouped by album.
  3. "Le tue playlist": rows with a 2×2 artwork mosaic, name and "N brani · durata".
- **Brani**:
  - A teal pill **Riproduci** (play all) and an outlined pill **Casuale**. A sort label
    ("Titolo A–Z ▾") sits on the right and reuses the existing sort order.
  - **Quality filters**: Tutti, Hi-Res, DSD, Lossless, Lossy. These are outlined pills;
    the active one is a solid white pill with dark text. This is new UI state: add it to
    the ViewModel and UiModel through UDF, and derive each class from `AudioFormat`.
  - **Group by initial**: a 22sp ExtraBold letter followed by a hairline, used only when
    the sort is by title.
  - **Row** (62dp): a 46dp cover with 10dp corners, a title 15sp SemiBold, "artista ·
    album" 12sp, and on the right a **tag** above a **mono spec**. Tags: HI-RES in gold
    `HiResGold` (1dp border at 60% alpha); DSD64/DSD128 in violet `AudiophileTertiary`.
    Specs: "24/96 FLAC", "2,8 MHz", "MP3 320k" in Roboto Mono 11sp. Lossless and lossy
    rows show no tag. A ⋮ button opens the existing `TrackOptionsMenu`.
  - **Playing row**: an 8% teal background with 14dp corners, a teal title, and animated
    equaliser bars on the cover. Honour reduced motion.
- **Album / Artisti / Playlist** tabs: keep the current content and only restyle it with
  the new tokens (radii, type, tag). Do not redesign them in this task.
- Bottom shell (mini-player + glass tab bar): already done, do not touch it.

## Rules (full text in AGENTS.md / docs/ai/)
- Read `AGENTS.md`, `docs/ai/presentation.md` and `docs/ai/conventions.md` first. Read the
  others only if a step touches them.
- `BaseViewModel` + UDF; no `!!`; Compose only; strings in `strings.xml` (it + en);
  previews for every new component; update `docs/ai/presentation.md` at the end.
- Reuse what exists: `PlayerQualityTag` / `AudioFormatTagExt` for the tag logic,
  `MotionTokens`, `LocalShellBottomPadding`, `TrackOptionsMenu`, and the existing
  per-row `derivedStateOf` playing-state trick in `LibraryContent` (keep it: it avoids
  recomposing every row).
- Keep scrolling smooth on large libraries: no glass/blur inside list items.

## Steps — one commit each, compile after each
Branch: `feature/library-editorial`, cut from `feature/new-ui-v2`. `feature/new-ui-v2` is
the UI v2 umbrella: `develop` plus the merged player redesign. When all the steps are done,
merge `feature/library-editorial` back into `feature/new-ui-v2` with `--no-ff` and push both.
1. **Tokens + small components**: `QualityBadge` (shared with the player if trivial),
   `EditorialTabRow`, `SectionHeader`, `LetterHeader`, `PillButton`.
2. **Header + tabs** wired into `LibraryScreen`, with the Panoramica tab added to
   `LibraryContentType` and the UiModel.
3. **Brani tab**: the rows, the quality filter (ViewModel event + derived list + unit
   test), the letter grouping, and the play-all / shuffle actions.
4. **Panoramica tab**: the hero, "Nuovi nella cartella" and the playlists.
5. **Restyle** the Album / Artisti / Playlist tabs with the new tokens. Update the docs.

After each step run:
`.\gradlew.bat :app:compileDebugKotlin` and the focused tests
(`.\gradlew.bat :app:testDebugUnitTest --tests "*Library*"`). Do not run `assembleDebug`
unless the user asks for an APK. The user checks each step on the phone (Oppo CPH2913).

## Agent architecture (token budget matters)
- **One orchestrator** (Opus, medium effort, this session) **implements every step itself,
  in order.** The steps touch the same files (`LibraryScreen`, `LibraryViewModel`,
  `LibraryUiModel`). Do not spawn parallel writer agents or extra sessions.
- **No exploration subagents.** This prompt already holds the findings: the data exists
  (`Track.dateAdded`, `recentlyPlayedTrackIds`, `AudioFormat`) and the files are named.
  Read only the files you change, and use Serena symbol search instead of whole-file reads
  where you can.
- **Reviewer** (global rule): spawn it with the Agent tool, `model: "opus"`, `effort: "high"`,
  **twice only**: after step 3 (the logic: quality filter + ViewModel) and after step 5. Give it
  the diff range (`git diff <base>..HEAD`) and the paths of `AGENTS.md` and
  `docs/ai/presentation.md`. It reads and reports findings; it does not edit. Fix the
  confirmed findings in a `fix(ui): address review findings …` commit.
- Build lightly: `compileDebugKotlin` plus the focused tests. No `assembleDebug`, no
  emulator, no screenshot loops; the user checks visually on the phone.
- If the context grows very large, finish the current step, commit, and keep going; the
  commits and this file are enough to resume from.

## Done means
Both artboards are reproduced faithfully, the tests are green, and the docs are updated.
The reviewer pass (global rule) has run and its confirmed findings are fixed.
`feature/library-editorial` is merged into `feature/new-ui-v2` and both are pushed. No pull
request.
