# Implementation prompt — Welcome / onboarding "Editorial" (audiophile-music-player)

Reply to the user in **Italian**. Work through every step without stopping to ask (the only
exceptions are under "Before you start"), and commit after each one. Push only at the end.

## Goal
Rebuild the welcome and first-scan flow so that it is **identical to the mockups**: same
layout, sizes, spacing, colours, shapes and Italian copy. The mockups are the specification,
not inspiration. Do not add, remove or "improve" anything.

It must also look **the same on every phone** (Pixel, Samsung, Oppo…), whatever its default
display size. This is what the 390 dp frame described below is for, and it is as important as
the single values.

The work is finished only after it has been run on the **Android emulator** and compared with
the mockups.

Scope: the onboarding screen, its state and its ViewModel. No change to scanning, indexing,
folder grants, the database, playback or the bit-perfect / USB / DSD audio path.

## Design source
In `docs/design/onboarding-editorial/`. Each screen has an HTML file with the exact values
and a PNG of how it must look.

| # | File | Screen | Shown when |
|---|---|---|---|
| 1 | `1-welcome` | La tua musica parte da qui | no folder selected, no failure |
| 2 | `2-folders` | Le tue cartelle | at least one folder selected |
| 3 | `3-scanning` | Indicizzazione in corso | `Scanning` |
| 4 | `4-ready` | Libreria pronta | `Completed`, after a scan |
| 5 | `5-scan-failed` | Scansione interrotta | `IndexingFailed` |
| 6 | `6-folder-failed` | Cartella non aggiunta | folder failure, no folder selected |

The HTML is not code to port. Ignore `support.js`, `<x-dc>` and the `<script>` at the bottom.
Where this prompt and a mockup disagree about the look, **the mockup wins**. Sample names
(Music, FLAC/Hi-Res, Nocturne in Blue, error codes) are placeholders for live data.

### Reference: a phone 390 px wide
- Every mockup is **390 × 844 px**. Read 1 px as 1 dp, and a 1 px font size as 1 sp. Use the
  values as written: never convert them to 411 dp or to a specific phone.
- **390 dp is the only reference width of this app.** Phones have about 360 dp (Samsung, Oppo
  with their default display size) to 411 dp (Pixel), so the whole screen scales its density by
  `width / 390`, clamped to 0.8–1.15. Each element then covers the same share of the width on
  every phone.
- Use the frame that already does this, **once, at the root of the screen**:
  - if `AppViewport` exists (from `docs/design/bottom-bar-editorial/`), use it;
  - otherwise use `SettingsViewport`, which already sets `EditorialRoboto`, zero letter spacing
    and centred line heights.

  Do not write a new frame, do not use `referenceLayoutScale` (411.43), and never nest two
  frames: the scale would apply twice.
- Keep the user's font scale. Touch targets stay at least 48 system dp without changing the
  visual size. Insets are in pixels: convert them with the density of the place where you use
  them.
- Wide windows (tablet, landscape): the content column is at most 390 frame dp wide, centred.
  The background spans the full width.

### Fitting other heights
At 390 × 844 the positions are exactly those of the mockups. Elsewhere:
- **Bottom actions** are pinned. Their lower edge is at the larger of 28 dp from the screen
  edge and the navigation bar inset plus 12 dp.
- **Screens 1, 3, 4, 5, 6**: the headline starts 444 dp from the top. On taller windows the
  extra space goes between the text and the actions. On shorter ones the art area shrinks first
  (scale the art down, keep it centred), to no less than 200 dp. If it still does not fit, the
  text scrolls and the actions stay visible.
- **Screen 2**: the title starts at the larger of 52 dp and the status bar inset plus 8 dp.
  Everything above the pinned button is one `LazyColumn`, with a hairline over the button only
  while content runs underneath.

## Specification (dp / sp at 390 dp)
The HTML files hold every value. This section explains what is shared and what is easy to miss.

### Shared
| Element | Value |
|---|---|
| Background | `#090B10` = `AudiophileBlack`. **Not** `colorScheme.background`, which is `#10141D` |
| Page inset | 16 |
| Headline | 40 / 44, ExtraBold, tracking −1.2, `#F4F7FF` |
| Line above the headline | 18 line height, 6 gap. Screen 1: 11 Bold, tracking 1.4, `#BCC6D8`. Screens 3, 5, 6: Roboto Mono 13 Medium, teal or `#FFB4AB`. Screen 4: none, but the headline stays at 444 |
| Body | 15 / 22, `#BCC6D8`, 12 under the headline |
| Primary button | 52 high, full width, `#6AE7D4`, text and icon `#06231F`, 15 Bold, icon 19, gap 9 |
| Secondary button | 52 high, 1 dp border white 14 %, 15 SemiBold, icon 18, gap 9 |
| Text button | 44 high, 14 SemiBold, `#BCC6D8` |
| Gap between actions | 10 |
| Cards, rows, tiles | same as Settings: `settingsCardSurface`, 64 rows, 36 tiles |

- **Ambient tint** behind the art on screens 1, 3, 4, 5, 6: two blurred circles under a vertical
  scrim. Draw it on a cached layer that does not redraw with the progress. CSS `blur(80px)` is a
  Gaussian *sigma*; Android takes a *radius*, with `sigma = 0.57735 × radius + 0.5` in pixels, so
  convert it. `AlbumEditorialBackground` is the model for the rest.
- **Icons**: convert the mockups' SVG paths. `SettingsLineIcons.Folder` already exists; add the
  missing ones (plus, bolt, note, retry) the same way. Do not use Material icons.

### The five bars (screens 1 and 6)
The bars of the app icon: 26 wide, pitch 44, radius 13, heights 64 / 124 / 192 / 124 / 64,
centred vertically in a 202 × 192 box at x 94, y 150. The first three are `#6AE7D4`, the last
two `#9DB2FF`. Whole group at 40 % alpha on screen 6.

### The waveform (screens 3, 4, 5)
- 45 bars, 4 wide, pitch 8, radius 2, centred vertically in a 358 × 200 box at x 16, y 150. The
  first bar starts at x 17.
- Heights, fixed in the code:
  `30,33,31,26,68,39,68,46,51,138,100,53,46,123,89,122,88,80,190,78,168,78,103,105,112,160,95,98,86,200,39,46,76,66,128,36,61,74,98,56,51,23,20,41,19`
- It is **decorative**: it never analyses audio. On screen 3 it *is* the progress bar.

| Screen | Look |
|---|---|
| 3 Scanning | teal up to the progress, `#BCC6D8` at 24 % after it. The bar at the edge blends by its own fraction, so the fill moves smoothly |
| 4 Ready | first 27 bars teal, the others `#9DB2FF` |
| 5 Failed | first 20 bars teal, then 4 dp dots in `#BCC6D8` at 24 %. Always this shape: the real progress is not kept after a failure |

- Draw it in one `Canvas`. Read the animated progress only in the draw phase, so progress does
  not recompose the screen.
- Screens 3, 4 and 5 use **one waveform instance** that changes state, so it does not blink
  between them. Only the text and the actions cross-fade.

### Screen notes
- **2 Folders**: the card holds one row per folder plus "Aggiungi un'altra cartella" as its last
  row. Folder row: path (or the volume name when the path is blank), then the storage name. Keys
  by `MusicFolder.id`. These rows, and the file card on screen 3, are **not tappable** and have no
  chevron, while `SettingsRow` requires both: give it an optional click, or extract its content. The
  rounded card must keep its shape with any number of rows. The whole
  "Scansione più veloce" section disappears when the audio permission is granted.
- **3 Scanning**: the card shows `currentFile` split at the last `/`: file name, then its folder.
  With no folder show one line. While `currentFile` is blank show `onboarding_scanning_preparing`.
  Both lines are ellipsized, and the card never changes height.
- **4 Ready**: no button. The app enters by itself.

## States without a mockup
Build these from the same pieces. Do not invent new elements.

| State | What to show |
|---|---|
| `Checking` | Background, tint and the waveform with every bar unlit. **No text**: it lasts an instant, and a headline would flash before Welcome or Home |
| Chooser closed with no folder selected | Screen 1 plus `onboarding_folder_required` in `#FFB4AB`, 13 / 19, centred, 12 above the button |
| Folder failure while folders are already selected | Screen 2, with a card between the subtitle and the folder list: the code (mono 13), the message (13 / 19), and 44 dp outlined buttons "Riprova" (only if recoverable) and "Segnala bug" |
| Scan failure that cannot be retried | Screen 5 without "Riprova"; "Scegli un'altra cartella" becomes the primary button |
| Folder failure that can be retried | Screen 6 with "Riprova" as primary and "Scegli cartella musicale" as secondary |
| Bug report being prepared | "Segnala bug" is disabled and its label becomes `bug_report_preparing` |
| Bug report failed | Its message under the button, 13 / 19, `#FFB4AB`; the button works again |

## Behaviour
Three things change. Everything else must keep working as it does today.

1. **Failures are part of the screen, not a dialog.** Today `LibraryErrorDialog` covers the
   screen, and closing it loses "Segnala bug".
   - Carry the failure in the state: its code, the localized message and whether it can be
     retried. Use it in `RequiresMusicFolder` and `IndexingFailed` in place of the bare message.
   - `showFailure` updates the state instead of calling `handleError`. Then delete
     `LibraryErrorDialog`. Unexpected exceptions still use CoreUI's standard error dialog.
   - "Riprova" on a recoverable **folder** failure must add the same folder again, as the dialog
     does today. Keep the pending folder id in the ViewModel and add one event for it.
   - `FOLDER_PICKER_UNAVAILABLE` (1009) follows the same path. If it happens on screen 5, keep
     that screen and its "Riprova", and show the new code and message.
   - A new failure clears the previous `reportFailure`. `ReportBug` always reports the failure
     on screen, and duplicate taps are ignored while a report is being prepared.
2. **A short pause on "Libreria pronta".** After a successful scan, set `Completed`, wait
   **1,200 ms** (a named constant), then emit `NavigateToHome`, once. With an already cached
   library navigate **at once**, staying on `Checking`: no Ready screen.
3. **One pure function** maps `OnboardingUiModel` to the screen to show, following the two tables
   above. The UI switches on its result and the unit tests cover every case.

Must not change:
- The flow from **Settings › Cartelle libreria**: adding or removing a folder opens this same
  screen straight on Scanning, then returns to the app. It has to look right there too.
- Only the folders the user chooses are indexed. The audio permission stays optional, and
  refusing it blocks nothing.
- A picked folder never starts the scan by itself. Closing the chooser never removes folders, and
  on screen 5 it keeps the recovery screen.
- The folder chooser opens with no initial location, and its two exceptions stay handled.
- No bottom bar and no mini-player here.

## Text
The Italian copy is exactly that of the mockups. Use apostrophes `’` and quotes `«»`. Strings go
in both `values/` and `values-it/`: edit the existing key when the role is the same, add a key
only when there is none, and delete the keys nothing uses any more. Line breaks in the headlines
are part of the string.

| Role | Italian | English |
|---|---|---|
| 1 headline | La tua musica↵parte da qui | Your music↵starts here |
| 1 body | Scegli la cartella con i tuoi album. Audiophile indicizza solo ciò che selezioni: note vocali e suoni delle app restano fuori, e i file DSD diventano leggibili. | Choose the folder with your albums. Audiophile indexes only what you select: voice notes and app sounds stay out, and DSD files become readable. |
| 1, 6 action | Scegli cartella musicale | Choose music folder |
| 1, 2 hint | Se «Usa questa cartella» è disattivato, apri una sottocartella come Music. | If “Use this folder” is disabled, open a subfolder like Music. |
| 2 title | Le tue cartelle | Your folders |
| 2 subtitle | Nella libreria entra solo la musica che si trova qui. | Only the music in here goes into your library. |
| 2 add | Aggiungi un’altra cartella | Add another folder |
| 2 section | Scansione più veloce | Faster scanning |
| 2 offer | **Facoltativa.** Se consenti l’accesso a musica e audio, la scansione riutilizza i tag già letti da Android. Libreria e riproduzione funzionano anche senza. | **Optional.** If you allow access to music and audio, scans reuse the tags Android has already read. Library and playback work without it too. |
| 2 offer action | Consenti accesso | Allow access |
| 2 continue | Continua | Continue |
| 3 progress | %1$d%% completato | %1$d%% complete |
| 3 headline | Indicizzazione↵in corso | Indexing↵your music |
| 3 body | Leggiamo album, artisti e brani dalle cartelle che hai scelto. | We’re reading albums, artists and songs from the folders you chose. |
| 4 headline | Libreria↵pronta | Library↵ready |
| 4 body | La tua raccolta è indicizzata. Si apre tra un istante. | Your collection is indexed. It opens in a moment. |
| 5, 6 code | Errore %1$d | Error %1$d |
| 5 headline | Scansione↵interrotta | Scan↵interrupted |
| 5 actions | Riprova / Scegli un’altra cartella / Segnala bug | Retry / Choose another folder / Report bug |
| 6 headline | Cartella↵non aggiunta | Folder↵not added |

Error messages keep the existing `library_error_*` strings. The code line reuses
`library_error_title`: only its colon goes away. "Audiophile Music Player" comes from
`app_name`, in capitals.

## Accessibility and motion
- The headline is a heading. The bars, the tint and the decorative icons are not announced.
- The scanning block exposes its progress to screen readers. Do not announce every file.
- A failure is announced once (polite live region) when it appears.
- Motion comes from `MotionTokens` only: a cross-fade between screens and the moving progress.
  With the animator duration scale at 0, everything jumps to its final state.
- At font scale 1.3 on a 360 dp phone nothing is cut off and every action is reachable.

## Rules
- Read `AGENTS.md`, `docs/ai/presentation.md` and `docs/ai/conventions.md` first, plus
  `docs/ai/testing.md` before the tests.
- `BaseViewModel` and UDF; use cases have no `@Inject`; no `!!`, no `GlobalScope`, no hardcoded
  `Dispatchers.IO`; Compose only. One component per file in `screen/onboarding/components/`.
  Every new component has KDoc and a `@Preview`.
- All new measurements go in one `OnboardingEditorialTokens`. Reuse `LibraryEditorialTokens` and
  `SettingsEditorialTokens` where the value is the same.
- Reuse first: the viewport, `settingsCardSurface`, `SettingsRow`, `SectionHeader`,
  `SettingsLineIcons`, `PillButton`. `PillButton` is 44 dp: add a 52 dp size to it instead of
  writing a second button. Changes to shared components must not alter the other screens.
- Remove what the redesign replaces: `OnboardingCard`, `OnboardingIconBadge`, the old steps,
  `LibraryErrorDialog`, and unused strings and imports.

## Before you start
- Branch: `feature/onboarding-editorial`, cut from the latest `feature/new-ui-v2`, in a
  **separate worktree**. The main checkout may hold another agent's uncommitted work: never
  stash, commit, revert or switch it. Copy the git-ignored `local.properties` into the worktree.
- Stop and ask only if that uncommitted work touches the onboarding files, or if no emulator can
  be started.

## Steps (one commit each; compile after each)
1. **Building blocks**: tokens, icons, ambient background, five bars, waveform, the 52 dp button
   and the shared frame of screens 1, 3, 4, 5, 6. All with previews at 390 × 844.
2. **State and ViewModel**: failures in the state, folder retry, Ready pause, the screen-mapping
   function and their unit tests. Adapt the old UI just enough to compile.
   **→ Review 1**
3. **Screens 1, 2 and 6**, with their states without a mockup.
4. **Screens 3, 4 and 5 and `Checking`**, the shared waveform and the transitions. Remove the old
   UI and the old strings.
5. **Tests and docs**: an instrumented `OnboardingEditorialTest` in the style of
   `EditorialSpacingTest` that checks the key positions and sizes at 390 × 844; previews for
   every state; the onboarding and dialog sections of `docs/ai/presentation.md`.
   **→ Review 2**
6. **Emulator check** (next section) and its fixes.
   **→ Review 3**

After each step run `.\gradlew.bat :app:compileDebugKotlin` (macOS/Linux:
`./gradlew :app:compileDebugKotlin`). After steps 2, 4 and 5 also run
`.\gradlew.bat :app:testDebugUnitTest --tests "*Onboarding*" --tests "*LibraryFoldersSettings*"`.
The tests that assert on the dialog or on immediate navigation change with the behaviour: update
them, do not delete them.

Unit tests to have at the end: every row of the mapping; retry of a folder failure with the same
id; 1009 from each screen; a report with duplicate taps and with a failure; Home only after the
pause following a scan; Home at once with a cached library; a cancelled second pick keeping the
folders.

## Emulator check
This step is mandatory. Compiling and passing tests is not enough.

**Protect the user's phone.** It may be connected over wireless adb, with their real library on
it. Find the emulator with `adb devices`, set `ANDROID_SERIAL` to its `emulator-…` id for the
whole session, and pass `-s <emulator id>` to every `adb` command. Never install, clear, resize or
test on any other device: `installDebug` and `connectedAndroidTest` act on **every** connected
device when `ANDROID_SERIAL` is not set, and the connected tests uninstall the app.

1. Start an existing AVD (`emulator -list-avds`), build once with `:app:assembleDebug`, and
   install with `adb -s <emulator id> install -r`. The native build makes this slow: run it in
   the background, and do not rebuild between screenshots.
2. Make the screen the same as the mockups:
   `adb -s <id> shell wm size 780x1688` and `adb -s <id> shell wm density 320` give exactly
   390 × 844 dp, the same pixels as the reference PNGs. Set the system language to Italian.
3. Generate test music in a temporary folder outside the repo: a few hundred very short WAV files
   with album folders, so the scan lasts long enough to see. Push it to `/sdcard/Music`.
4. Walk the real flow from a clean install and take one screenshot per state: Welcome → close the
   chooser → choose a folder → add a second one → allow the permission → Continue → Scanning →
   Ready → Library. Then add a folder from Settings.
5. Cause the failures for real where possible:
   - delete the granted folder before Continue, for a scan failure;
   - disable the system Files app (`pm disable-user`) for 1009, and **enable it again** afterwards.

   For states you cannot trigger (a recoverable and a non-recoverable failure, a report being
   prepared or failed), take the screenshots from the instrumented test, with a fixed model.
6. Run `OnboardingEditorialTest` on the emulator.
7. Compare each screenshot with its PNG: position, size, colour, weight and line breaks of every
   element. The tolerance is 1 dp. The status and navigation bars and the sample data are the
   only accepted differences.
8. Repeat Welcome, Folders and Scan failed on the other phones:

   | Phone | `wm size` | `wm density` | dp |
   |---|---|---|---|
   | Samsung / Oppo-like | 1080x2340 | 480 | 360 × 780 |
   | Pixel-like | 1080x2400 | 420 | 411 × 914 |
   | Short screen | 1080x1920 | 480 | 360 × 640 |

   The proportions across the width must match the mockup. Also check 360 × 780 at font scale 1.3,
   three-button navigation, English, and animations off.
9. Check `adb logcat` for crashes. Then put the emulator back: `wm size reset`,
   `wm density reset`, font scale, language, animations and the Files app.

Keep the screenshots in a temporary folder, not in the repo.

## Execution architecture (keep token use low)
We do not know which agent will run this prompt. The tiers below are classes of model, not
products: use whatever your platform offers at that level. If it has no subagents, do all the
roles yourself, in the same order, and treat each review as a separate pass starting from the
diff.

| Role | Tier | Reasoning effort | Job |
|---|---|---|---|
| Orchestrator + implementer | **Top**: the provider's flagship model | Medium | Steps 1–5, every fix, the final report |
| Reviewer | **Top**, in a fresh context; must read images for review 3 | High | The three reviews. Read-only |
| Emulator operator | **Mid**: a mid-size model that can run commands | Low / medium | Step 6: build, install, walk the flow, take screenshots |
| Small tier | Not needed | — | The mechanical work here is too little to delegate |

- **One writer.** Steps 1–5 build on each other and share the same files, so parallel
  implementers would collide. Reviewers and the operator **never edit files**.
- **No exploration agents.** This prompt names the files. Search symbols, then read only what you
  change. Open the PNG of a screen when you build it, not all six at the start.
- **The operator keeps the noise out of the main context.** Give it the "Emulator check" section
  and the branch. It returns only the screenshot paths, a table of state / result / difference,
  and any crash with its stack trace: no build logs and no long descriptions.
- **Reviews happen where a mistake is expensive**, not after every step:

  | Review | When | Input | Checks |
  |---|---|---|---|
  | 1 · Behaviour | after step 2, before the UI depends on it | diff of step 2, "Behaviour" and "States without a mockup" | no lost action, retry and report paths, the pause, the cached library, the Settings flow, tests that really cover them |
  | 2 · Code and values | after step 5 | full diff, this prompt, the six HTML files, `AGENTS.md` | every value against the HTML, one single 390 dp frame, recomposition during the scan, strings in both languages, accessibility, dead code, unchanged shared components |
  | 3 · Visual | after step 6 | the screenshots and the six PNGs. **No code** | each screen next to its mockup, then the other phone sizes |

- Give a reviewer only its input and file paths, never the conversation. Ask for a short list:
  severity, file and line (or screen), what is wrong, why. No praise, no restating of the diff.
- Fix the confirmed findings in a `fix(ui): address review findings …` commit, and explain in the
  report why you rejected any other. Send a review back to the **same** reviewer, with only the
  fix diff or the new screenshots, when a serious finding was fixed. Two rounds at most.
- After a fix found in step 6 or review 3, retake only the affected screenshots.

## Coordination with the other Editorial prompts
- `bottom-bar-editorial` also puts `OnboardingScreen` in a scaled frame (`AppViewport`). Whoever
  arrives second checks that only **one** frame is left around this screen.
- Expect small conflicts in `strings.xml` and `docs/ai/presentation.md`. Merge after pulling the
  latest `feature/new-ui-v2`.

## Done means
- The six screens match the mockups on the emulator at 390 × 844, and keep the same proportions at
  360 and 411 dp.
- Every state without a mockup exists, and no action available today has been lost.
- The compile, unit and instrumented tests pass, the docs are updated and the old UI is gone.
- The three reviews have run and their confirmed findings are fixed.
- `feature/onboarding-editorial` is merged into `feature/new-ui-v2` with `--no-ff`, the merged
  result compiles, and both branches are pushed. No pull request. If the main checkout's
  uncommitted work blocks the merge, do it in your own worktree.
- The final report, in Italian, lists the commits, the review findings and fixes, what was checked
  on the emulator (with any state that could not be reproduced) and what to look at on the phone:
  the first launch, the chooser of that brand, adding a folder from Settings, and an SD card or
  USB drive removed during the scan.
