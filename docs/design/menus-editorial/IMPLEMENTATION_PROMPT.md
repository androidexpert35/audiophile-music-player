# Implementation prompt: menus, panels and sheets "Editorial"

Reply to the user in **Italian**. Work through every phase without stopping to ask. Commit after each
phase; push only at the end (branch `feature/new-ui-v2`).

## Goal
Replace every Material dropdown menu and dialog listed in `SPEC.md` so that the app is **identical to the
mockups**: same elements, order, sizes, colours, weights, spacing. Nothing added, nothing missing. The mockup
wins on look, the existing code wins on behaviour, except where `SPEC.md` says otherwise.

Two requirements come before everything else:
1. **390 dp is the only reference width, and every phone must show the same proportions**: Oppo, Samsung,
   Xiaomi, Pixel, any DPI, any display-size setting (`SPEC.md` §0.1, including the bundled fonts).
2. **The sort control always reads "Ordina" with a chevron**, in every list that has it (`SPEC.md` §5).

Presentation layer only, plus the two ViewModels of §4. Do not touch playback, scanning or the
bit-perfect / USB / DSD path. The working tree may hold the user's own changes: never stage, revert or reformat files
you did not change; `git add` explicit paths only.

## Files (this folder)
| File | Use |
|---|---|
| `SPEC.md` | Rules, components, behaviour, strings. The source of truth |
| `geometry.json` | Exact measurements, one line per element; read one key at a time |
| `*.png` | 780 × 1688 renders (2×) for the final visual check |
| `*-mockup.html` | Original source, 8–43 KB each. **Do not read them**; `grep` one value if really needed |

## Agents
**One orchestrator and three subagents, one after the other.** They share one working tree and one
Gradle daemon, so running them in parallel would save nothing and break each other's builds.

| Step | Who | Model, effort | Output |
|---|---|---|---|
| 1. Foundation | orchestrator | Opus 5.5, medium | §0, §1, §9 + geometry test |
| 2. Panels and picker | subagent A | `sonnet`, medium | §2, §3, §4 |
| 3. Sort, player, queue, DSP | subagent B | `sonnet`, medium | §5, §6, §7, §8 |
| 4. Verification | orchestrator | | scripts first, then one look |
| 5. Review | subagent C | `opus`, **high** (user's global rule) | findings, no edits |
| 6. Fixes, docs, push | orchestrator | | |

Why this is the cheapest split that keeps the quality: the shared surfaces decide the look of everything, so they are
written once by the strongest model; the screens are then mostly assembly from exact numbers, which a
cheaper model does well; and each subagent starts with a small context instead of dragging along the
whole session. Appearance is checked mainly by a **test that compares numbers**, not by models looking at images.

### Token rules (for you and for every subagent)
- Do not spawn exploration agents: this folder already names the files. Find symbols with targeted search
  and read line ranges, not whole files. Never read a file twice.
- Read `AGENTS.md` and, of `docs/ai/`, only `presentation.md`: sections "Layout scale" and "Shared shell & chrome".
- Gradle: always `--console=plain -q`, output to a file, then print only `^e: ` lines or failed tests.
  One compile after a batch of edits, not after each edit.
- Images: at most **three** image reads in the whole job, each a single contact sheet. Subagents read none.
- Subagents return at most 15 lines: files changed, deviations with the reason, open doubts. No code, no logs.
- If a subagent's result needs a small fix, do it yourself. For a larger one, continue the same agent with
  `SendMessage`; do not start a new one.

## Step 1: foundation (orchestrator)
1. Read `SPEC.md` §0, §1 and §9. Create `EditorialMenuTokens`, `EditorialMenuIcons`, `EditorialPanelSheet`,
   `EditorialPopover`, `EditorialContentSheet` and the shared pieces of §1.4, with KDoc and previews. Each surface
   separates the **window** from its **stateless content frame**, so the frame can be tested without a window.
2. Add all strings of §9 in both languages.
3. Add the geometry test `EditorialMenuGeometryTest` (androidTest):
   - copy `geometry.json` to `app/src/androidTest/assets/menus-editorial/`;
   - a helper renders stateless content at a simulated width `W`: full-width box, `LocalDensity` overridden to
     `Density(screenWidthPx / W, fontScale = 1f)`. No `wm size` needed, one run covers all widths;
   - for **W = 360, 384, 390, 411 and 432** read each node's bounds from the semantics tree, divide
     by `W / 390` (1 px = 1 dp of the artboard) and compare with the JSON, relative to the surface. Match texts by their
     string, controls by text or description, surfaces by test tag; when a name repeats, match in order. Check
     the drawn box, not the enlarged touch target;
   - tolerance: 1 dp for surfaces, controls and images; 1.5 dp for text centres. Centred or end-aligned text: compare
     the centre. Skip icons without a name and the inside of mosaics;
   - sample data = the names in the mockups; Italian locale. On failure print one line per element:
     `state W name expected actual`.
   - Check the helper first on one panel frame, and prove that a wrong padding makes it fail.
4. Compile, commit. Write down the final signatures (about 20 lines): they go into the prompts of A and B.

## Steps 2 and 3: subagent prompts
Give each one exactly this, filled in:

> Repository: audiophile-music-player, branch feature/new-ui-v2. Implement sections **{§2, §3, §4 | §5, §6, §7, §8}** of
> `docs/design/menus-editorial/SPEC.md`. Read §0, §1 and your sections, plus your keys of
> `geometry.json` (**{keys}**) with the `sed` command given there. Do not open the HTML or PNG files.
> Shared components, already written, use them and do not change them: **{signatures}**.
> Rules: Compose only; no `!!`; no new viewport; no `MaterialTheme.typography` in these surfaces; numbers
> go in `EditorialMenuTokens` in a block of your own; stateless content separate from its window; KDoc and
> previews as in the neighbouring files; existing events and accessibility labels stay. ViewModels: keep UDF.
> Files you may edit: **{list}**. Other agents own the rest; if something else must change, report it.
> Add your states to `EditorialMenuGeometryTest` for all five widths, and **{unit tests}**.
> Before returning, compile the app and its androidTest sources and run the unit tests you touched, with
> `--console=plain -q`, printing only errors. Do not start the emulator. Do not commit.
> Follow the token rules: {paste the five relevant lines}. Return at most 15 lines.

- **A**: keys `track-options`, `album-options`, `create-playlist`, `delete-playlist`, `playlist-picker`. Files: `TrackOptionsMenu`,
  its five call sites, `CreatePlaylistDialog`, `DeletePlaylistDialog`, `PlaylistPickerDialog`, the screens hosting
  them, `LibraryViewModel` and `AlbumOverviewViewModel` with their model and event files. Unit tests, in the existing
  `LibraryViewModelTest` and `AlbumOverviewViewModelTest`: create-then-add success, creation error, add error without
  a duplicate playlist on retry, cancel returns to the picker, creation from the Library "+" unchanged.
- **B**: keys `sort-closed`, `sort-open`, `player-go-to`, `queue`, `queue-edit`, `queue-clear`, `dsp-info`. Files:
  `LibrarySortMenuLabel`, `LibrarySortToggleRow`, `LibrarySongsToolbar`, `PlayerHeader`, `PlaybackQueueDialog`, `DspInfoDialog`,
  `AudioEngineSettingsScreen`, the two DSP body strings. Unit tests: `DspInfoBodyParserTest` on the new bodies in both languages.

After each one: look at `git diff --stat`, read only the parts that raise a doubt, run its geometry states on the
emulator, commit.

## Step 4: verification (orchestrator)
Emulator: AVD `Medium_Phone_API_37.0`, SDK in `%LOCALAPPDATA%\Android\Sdk`. Long commands in the background.
1. All states of the geometry test at the five widths. Fix until it passes; never raise the tolerance or drop an element to
   make it pass. An element that truly cannot match is reported to the user with the reason.
2. Font scale 1.3 for `track-options`, `sort-closed`, `playlist-picker`, `delete-playlist`: nothing cut off or overlapping, and the
   three toolbar pills stay on one line (assert it in the test). Same assertion for the English texts.
3. Real app (`installDebug`), the only way to test windows. At **360, 390 and 411 dp** (`wm size 1080x2400`, `wm density` 480 / 443 / 420), capture: song
   options, sort menu open, playlist picker, queue. Restore `wm size reset`, `wm density reset` and font scale 1.0 at the end, even after a failure.
   Join captures and mockup PNGs in **one** contact sheet, with equal column widths, and look at it once: the proportions must be the same in every column.
4. By hand in the real app: Back, outside tap and drag close each surface; "Nuova playlist" from the picker, with the
   keyboard open; the popover sits under its trigger; heart toggles in place; "Vai all'artista" navigates after closing;
   queue reorder still works; list scrolling is as smooth as before.

## Step 5: review (subagent C)
Give it: the diff range, `AGENTS.md`, `docs/ai/presentation.md`, `SPEC.md`, `geometry.json`. Look for: correctness bugs, broken project
rules, regressions at the call sites, window and state leaks, double actions on fast taps, system fonts or unscaled
sizes, accessibility, mismatches with the spec. Findings only: file, line, problem, how it fails, max 12.
Fix the confirmed ones, then rerun only the affected tests. No second review unless the fixes change the shared surfaces.

## Step 6: docs and delivery
- Remove what nothing uses any more: `AppDropdownMenu` or `AppAlertDialog` **only if** no caller is left (`PlayerOutputMenu` and
  error dialogs may still need them), and unused strings.
- `docs/ai/presentation.md`: short section "Editorial menus, panels and sheets" (which of the three surfaces to use when, 390 rule,
  bundled fonts, geometry test), and correct the lines on the sort label, `TrackOptionsMenu`, `AppAlertDialog`. `docs/ai/testing.md`: how to run the geometry test.
- Push, then tell the user in Italian: what changed, what the review found and what was fixed, widths checked, and what was
  not verified (for example real Samsung, Xiaomi or Oppo phones, if none was connected).

## Done when
- The geometry test passes for every state at 360 / 384 / 390 / 411 / 432.
- "Ordina" is on one line in every section, list and grid, in Italian and English.
- No Material `DropdownMenu`, `OutlinedTextField` or `TextButton` is left in the surfaces of §2–§8.
- Unit and instrumented tests pass, compile is clean, no `!!`, docs updated, review findings closed, branch pushed.
