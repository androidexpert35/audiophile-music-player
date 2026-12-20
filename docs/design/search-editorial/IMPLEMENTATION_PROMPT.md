# Implementation prompt — Search "Editorial" (audiophile-music-player)

Reply to the user in **Italian**. Work through every step without stopping to ask, and commit
after each one. Push only at the end.

## Goal
Rebuild the **Search** screen (`SearchScreen`) so that it is **identical to the mockups**, not
merely inspired by them: same elements, same order, same sizes, colours, weights and spacing.
Nothing missing and nothing added. If the code and a mockup disagree, the mockup wins, except
where this prompt says otherwise.

The work has two parts:
- **Presentation**: the three states of the screen (idle, results, no results).
- **One small new feature**: recent searches, stored locally in Room. It is the only change
  allowed in the data layer. Do not touch playback, scanning or the bit-perfect / USB / DSD
  audio path.

The app plays **local files only**. Add no online content and no recommendations.

## Design source
In `docs/design/search-editorial/`. They open in any browser and are design specs, not code to
run in the app.

| File | State |
|---|---|
| `search-idle-mockup.html` | No query: recent searches and genres |
| `search-results-mockup.html` | Query "blue", whole scrolled page |
| `search-empty-mockup.html` | Query "chet baker", no results |

- The artists, albums and covers are sample data. Flat colours and shapes stand for real covers.
- The mini-player, the tab bar and the fade behind them belong to `AppShell`
  (`docs/design/bottom-bar-editorial/`). Do not touch them here. Only check that the Cerca tab is
  the active one.

### Reference width: 390 dp — the most important rule
- The mockups are **390 px** wide. Read 1 px as 1 dp and a 1 px font size as 1 sp, and use the
  values as written.
- **390 dp is the only reference width of this app.** The screen must sit in a scaled frame that
  multiplies the density by `window width / 390` (clamped to 0.8–1.15). Every element then covers
  the same share of the screen on a Pixel (about 411 dp), a Samsung or an Oppo (about 360–384 dp).
- Use the shared `AppViewport` if the bottom-bar work has already added it. If not, use
  `LibraryViewport`, which applies the same 390 dp scale. Do not write a third viewport.
- Scale **once**, at the root of the screen. Never nest two scaled frames, and convert
  `LocalShellBottomPadding` only once. If `SearchScreen` is already wrapped, keep that wrapper.
- Keep the user's font scale, as Library does. The snackbar stays outside the scaled frame.
- Never convert the values to 411 dp, and never use `referenceLayoutScale` here.

## Specification (dp / sp at 390 dp)
Typeface: `EditorialRoboto`; `EditorialRobotoMono` for the technical specs. Colours: background
`#090B10`, text `#F4F7FF`, secondary text `#BCC6D8`, field `#1E2430`, teal `#6AE7D4`. Use the
existing theme colours where the value matches.

### Page, title and field
| Element | Value |
|---|---|
| Side padding | 16 |
| Title top | status bar inset + 12 (the mockup draws it at 52, with a 40 status bar) |
| Title "Cerca" | 40 sp, line height 46, ExtraBold 800, tracking −1.2 |
| Title to field | 16 |
| Field | height 48, radius 24, fill `#1E2430`, border 1 white at 8 % |
| Field content | start padding 16, gap 12 |
| Magnifier | 20, stroke 2 in a 24-unit viewport; `#BCC6D8` when empty, teal with a query |
| Text and placeholder | 16 sp Regular; text `#F4F7FF`, placeholder `#BCC6D8` |
| Clear button (query only) | 44 × 44 target, 18 cross with stroke 2 in `#BCC6D8`, 2 from the field's edge |
| Field to first section | 28 |

- The title and the field scroll with the content. No top app bar.
- Build the field with `BasicTextField`: the Material text field has its own height, padding and
  outline. Cursor teal. The border does not change on focus.
- **The keyboard no longer opens by itself** when the user enters the tab, because it would cover
  recents and genres. It opens when they tap the field. Remove the automatic focus request.
- The Search key on the keyboard, scrolling the list and opening a result all hide the keyboard.
- The X clears the text and **keeps the focus**, so the user can type again at once.
- When the query changes, the list goes back to the top.

### Section headers
Use `SectionHeader`: 21 sp, line height 26, ExtraBold, tracking −0.4, 28 above.
- Result sections show the count after the title, on the same baseline: gap 8, 15 sp, Medium,
  `#BCC6D8`, digits only, without parentheses. Give `SectionHeader` an optional count slot.
  Screen readers hear "10 risultati", from a new plural.

### 1. Idle
**"Ricerche recenti"**, with a teal "Cancella" action on the right (13 sp, Medium):
- 4 below the header, up to **3 rows**, each 62 high, gap 12, artwork 46.
- Artist: round artwork, subtitle "Artista". Album: cover radius 10, "Album · artist". Track:
  cover radius 10, "Brano · artist". Title 15 sp SemiBold, subtitle 12 sp `#BCC6D8`, gap 3.
- No trailing icon and no per-row delete button.
- With no recent items, the whole section disappears and "Generi" moves up.

**"Generi"**:
- 12 below the header, two equal columns, gap 10 in both directions, tiles 84 high with radius 16
  and an outer hairline of white at 6 %.
- Name 14 from the left and 12 from the bottom, 16 sp, line height 20, Bold 700, tracking −0.2, one line
  with ellipsis.
- The artwork is a real album cover of that genre, cropped to fill the tile. Over it, a horizontal
  scrim of `#090B10`: 60 % on the left, 45 % at the middle, 0 % on the right.
- The mockup covers are dark. On a light cover, strengthen the left half of the scrim until the
  name reaches 4.5:1, as `artworkContrastForeground` already reasons. This is the only visual
  deviation allowed. With no cover, use a plain `#1E2430` tile.
- All genres, most tracks first, then alphabetical. A tap opens the existing
  `LibraryFacetTracks` destination.
- With no genre tags, hide the section. With no recents either, show only the title and the field.

### 2. Results
Order: Artisti, Album, Brani. A section with no match is not drawn.
- **Artisti**: 4 below the header, rows 62 high, round artwork 46, gap 12, name 15 sp SemiBold,
  subtitle `1 album · 3 brani`.
- **Album**: 12 below the header, a horizontal row of 150 covers with radius 14 and gap 14. It starts
  at the page padding and scrolls under the right edge. Title 14 sp SemiBold, 9 below the cover;
  right under it `artist · year`, 12 sp, with no extra gap. Leave the year out when it is 0.
- **Brani**: 4 below the header, `EditorialTrackRow`: height 62, cover 46, `artist · album`, quality label
  above the mono spec. HI-RES is gold, DSD is violet, and other formats have no label.
- The playing row has the teal title, the equalizer on the cover and the 8 % teal wash, which
  extends 8 past the page padding on each side, as in Library.
- **No ⋮ button** in these rows: the spec is aligned with the right page padding. Today
  `EditorialTrackRow` reserves space for the menu even without actions. Fix that without moving
  anything on the other screens that use it.

### 3. No results
Centred block, 132 below the field:
- the sleeve-and-record illustration, 132 × 92: convert its SVG to a vector drawable;
- 24 below, "Nessun risultato": 26 sp, line height 32, ExtraBold, tracking −0.6;
- 8 below, the existing message: 14 sp, line height 20, `#BCC6D8`, at most 220 wide, centred.

No button and no suggestion.

### Artist artwork without a photo
When an artist has no photo, the round artwork is a 2 × 2 mosaic of their album covers. With fewer
than four covers, one cover fills the circle. With no cover, keep the current placeholder. The
Artist hero already draws a mosaic: share that code instead of copying it.

## Behaviour and data

### State
Extend `SearchUiModel` with the recent items, the genre tiles, `currentPlayingTrackId` and the
covers for artists without a photo. Compute all of it in the ViewModel from the catalogue it
already loads, **off the main thread and not on every keystroke**.
- Playing track: copy the pattern of `LibraryViewModel.observePlaybackState` (map to the ID,
  `distinctUntilChanged`). Playback position must never recompose this screen.
- Genres: reuse `toGenreFacets()`. For the cover, take the album with the most tracks in the genre
  that has artwork, and avoid repeating a cover while another one is available.
- **Every update must keep the other fields.** `applyFilter`, `clearSearch` and the image
  enrichment run at different times: patch the latest model with `copy`, never rebuild it.
- While the library is still loading, show the title and the field only. Never flash
  "Nessun risultato" before the filter has run.

### Recent searches (new)
- A recent search is **something the user opened from Search**: an artist, an album or a track.
  Typed text alone is never saved.
- Record it when the user opens a result or a recent item. The same item is stored once and moves
  to the top. Keep the latest 10, show 3.
- Follow `RecentlyPlayed` end to end: entity, DAO, repository interface in Domain,
  implementation with the injected dispatcher, use cases without `@Inject`, providers in `di/`.
  Use cases: observe, record, clear.
- Table `recent_searches`: kind (artist / album / track), item key, opened-at timestamp; the primary
  key is kind + item key. The key is the ID for albums and tracks and the **name** for artists, like
  `artistDescriptionRoute`. Insert and trim in one transaction.
- Add the Room migration. The schema is at version 15 today: **take the next free number** at the
  time you write it, because other branches may have added one. Test it like `Migration14To15Test`.
- Resolve the saved keys against the current catalogue. Items no longer in the library are skipped
  silently, and the next valid ones take their place.
- A recent artist or album opens its page. A recent track plays through the existing `PlayTrack`
  path.
- "Cancella" empties the list at once, with no confirmation.
- A database failure must never block search, navigation or playback.

### What must not change
- Matching rules, 120 ms debounce, result order, and the results as the playback queue.
- Artist photo enrichment for visible rows, the playback error snackbar, and opening the player
  when a track starts.
- The Library tabs, Album, Artist and the genre track list keep their look and behaviour, even
  where they share a component with Search.

## Rules
- Read `AGENTS.md`, `docs/ai/presentation.md` and `docs/ai/conventions.md` first. Read
  `docs/ai/data.md`, `domain.md` and `di.md` before step 1, and `testing.md` before the first test.
- `BaseViewModel` and UDF; Domain is pure Kotlin; use cases have no `@Inject`; no `!!`, no
  `GlobalScope`, no hardcoded `Dispatchers.IO`; Compose only.
- Put the new measurements in one `SearchEditorialTokens` object. Reuse `LibraryEditorialTokens`
  for the values that already exist there.
- Reuse first: `SectionHeader`, `EditorialTrackRow`, `EditorialAlbumCoverCard`,
  `ArtistAlbumArtwork`, `ArtistArtwork`, `TrackAlbumArtwork`, `QualityBadge`,
  `LibraryTrackSpecFormatter`, `EqualizerBars`, `MotionTokens`. Add a parameter to a shared
  component rather than copying it, and keep its default unchanged.
- One `LazyColumn` with stable keys and content types. Genre tiles are lazy rows of two. Load
  covers with the existing image loader, at the size they are drawn.
- New strings go in both `values/` (en) and `values-it/`. Genres reuse
  `library_genres_section_label`. Delete the strings, accessors and components that are no longer
  used (`search_idle_*`, `search_section_count_badge`, `SearchResultSectionHeader`), after
  checking that nothing else uses them.
- Touch targets are at least 48 system dp without changing the visual size. Section titles are
  headings. Icon-only buttons have a content description.

## Steps (one commit each; compile after each)
Branch: `feature/search-editorial`, cut from the latest `feature/new-ui-v2`, in a separate
worktree.

**Check first:** the main checkout may hold uncommitted work from other agents. Never stash, commit
or revert it. If it touches a file you need, such as `docs/ai/presentation.md`, work in your own
worktree and resolve the conflict when you merge.

1. **Recent searches**: entity, DAO, migration, repository, use cases, DI and their tests.
2. **State**: `SearchUiModel`, `SearchUiEvent` and `SearchViewModel`, with ViewModel tests.
   → **Review A**
3. **Frame, field and idle state**: scaled frame, title, field, keyboard behaviour, recents, genres.
4. **Results and no-results state**, shared artist mosaic, removal of the old components.
5. **Previews and docs**: every state at `widthDp` 360, 390 and 411, plus font scale 1.3 and long
   names; then `docs/ai/presentation.md`, `data.md` and any other doc that lists what changed.
   → **Review B**
6. **Emulator check** and its fixes (see "Check on the emulator").
   → **Review C**, only if the fixes changed behaviour, data or shared components.

After each step run `.\gradlew.bat :app:compileDebugKotlin` (macOS/Linux:
`./gradlew :app:compileDebugKotlin`). After steps 1, 2, 4 and 6 also run
`.\gradlew.bat :app:testDebugUnitTest` with `--tests` filters for Search, the migration, and the
shared components you changed. Build the APK only in step 6.

Tests to write:
- migration, deduplication, move to top, trim to 10, clear, database failure;
- recents resolved against the catalogue, including missing items;
- genre order and cover choice, with no genre and with no artwork;
- the playing track and an artist photo arriving during a search without losing the query, the
  results, the recents or the genres;
- a result opened from each group is recorded.

## Execution architecture (keep token use low)
The roles below are **capability tiers, not products**: this prompt does not assume which model or
vendor runs it. Map each tier to what your platform offers.

| Role | Tier | Reasoning effort | When |
|---|---|---|---|
| Orchestrator + implementer | **Top tier**: the strongest coding model available | Medium | Steps 1–5 and all fixes |
| Reviewer | **Top tier**, with a fresh context | High | Reviews A, B and, if needed, C |
| Emulator checker | **Mid tier**, able to read images and run a shell | Low / medium | Step 6 |
| Mechanical helper (optional) | **Small or mid tier** | Low | Strings, missing previews |

- **One writer.** The orchestrator implements steps 1–5 itself, in order. They share the same
  ViewModel, screen and components, so parallel writers would collide.
- **No exploration agents.** This prompt names the files and patterns. Prefer symbol search to
  reading whole files, and read only what you change.
- **Review A, after step 2**: diff of steps 1–2. It checks the migration, the layer rules, the DI
  wiring, races between state updates, lost fields, and work on the main thread. It comes early
  because a mistake here would otherwise be built into the whole UI.
- **Review B, after step 5**: diff of steps 3–5. It compares **every value in the specification**
  with the code and the mockups, then checks that the screen is scaled exactly once on 390 dp, the
  "must not change" list, the other callers of shared components, accessibility and dead code.
- **Review C**: only the diff of step 6.
- **Give a reviewer** only the diff range, the path of this prompt, the mockups and `AGENTS.md`,
  never your conversation. It returns a short list (file and line, what is wrong, how to see it)
  and **does not edit files**. Fix the confirmed findings in a
  `fix(search): address review findings …` commit. One pass per checkpoint, no review loops.
- **Why a separate emulator checker**: screenshots are the most expensive part of this task. They
  stay in its context, and only a list of differences with measurements comes back. It does not
  edit code.
- **Helpers** only when briefing them costs less than doing the work yourself.
- **No subagents on your platform?** Do the same steps yourself. Run each review as a separate
  pass over the diff, with this specification open, before moving on.
- Keep tool output short: filter logs, crop or downscale screenshots, and never paste whole files
  into a report.

## Check on the emulator (required)
The work is not finished until the app has run on an emulator and matches the mockups.

**Safety.** The user's own phone may be connected over Wi-Fi debugging. Target the emulator in
**every** `adb` command with `-s emulator-<port>`. Do not use `installDebug`, which installs on every
connected device. Never install on the phone, change its settings or clear its data. Stop only
the emulator you started.

1. Start an existing AVD (`emulator -list-avds`), with a 1080 × 2400 screen if possible. Build with
   `.\gradlew.bat :app:assembleDebug` in the background: it also runs the native build and is slow.
   Install with `adb -s emulator-<port> install -r <apk>`.
2. Set the width to **390 dp**: on a 1080 px wide screen, `wm density 443`.
3. Load a small test library **with the names used in the mockups**: the artists Aria Lenz, Blue Pier
   Quartet and The Meridians, their albums and the ten tracks of the results mockup, with genre tags
   and embedded covers, one of them almost white. Generate the files with a script outside the
   repository. Each track must last **more than 30 seconds**, because shorter files are skipped by
   the scanner. Include 24/96 and 16/44,1 FLAC, and DSD if you can produce a valid file. Push them
   to the emulator and grant that folder in onboarding. Do not commit them.
4. Capture each state in Italian and compare it side by side with the mockup, rendered in a
   browser at 390 px wide and scaled to the screenshot's width. Align them on the title, because the
   status bar height differs. Positions and sizes must be within 1 dp, with the same wrapping,
   weights and colours. Covers may differ.

| Check | Expected |
|---|---|
| Enter the tab | Keyboard closed, recents and genres visible |
| First run, no recents | "Generi" directly under the field |
| Search "blue" with one of its tracks playing | Same groups, counts, labels and playing row as the mockup |
| Scroll to the end | The last row clears the bottom bar |
| Open an artist, an album and a track, then go back | All three in recents, latest first |
| "Cancella", then restart the app | Recents stay empty |
| Open a result, then restart the app | The recent item is still there |
| A genre tile | Opens that genre's tracks; back returns to Search |
| Query with no match | No-results state, including with the keyboard open |
| X button | Field empty, focus kept, idle state back |
| Light cover in a genre tile | Name still readable |
| Library, Album, Artist | Unchanged where components are shared |
| Update from the previous version (`install -r`) | Database migrates, nothing lost |

5. Repeat the idle and results captures at about 360 dp (`wm density 480`), 384 dp (450) and 411 dp
   (420). Proportions must stay the same. Then check font scale 1.3 at 360 dp: nothing clipped or
   overlapping.
6. Look at `logcat` for crashes and errors from the app while you do this.
7. Fix the differences and check again only the states you changed, up to three rounds. Report
   anything still open with its measurement, instead of calling it done.
8. Put the emulator back: `wm density reset`, font scale 1.0.

If no emulator can run on your machine, say so clearly in the final report and list the checks that
were not done. Previews do not replace this step.

## Coordination with the other Editorial prompts
- **Best after `docs/design/bottom-bar-editorial/`**, which adds `AppViewport` and the final bottom
  bar. It is not a blocker: without it, use `LibraryViewport` and judge only the area above the
  bar. Never run the two in parallel, because both change `SearchScreen`.
- Other prompts can run in parallel in their own worktree. Expect small conflicts in `strings.xml`
  and `docs/ai/presentation.md`.

## Done means
- The three states are identical to the mockups on the emulator at 390 dp, and keep the same
  proportions at 360, 384 and 411 dp.
- Recent searches work, survive a restart and can be cleared. The migration is tested.
- The compile and focused tests pass, the docs are updated, reviews A and B have run and their
  confirmed findings are fixed.
- `feature/search-editorial` is merged into `feature/new-ui-v2` with `--no-ff` after pulling its
  latest tip, the merged result compiles, and both branches are pushed. No pull request. If
  uncommitted work in the main checkout blocks the merge, merge in your own worktree.
- The final report, in Italian, lists the commits, the review findings and fixes, the emulator
  results with one screenshot per state, any deviation from the mockups with its reason, and what
  to check on the phone: at least one Pixel and one Samsung or Oppo.
