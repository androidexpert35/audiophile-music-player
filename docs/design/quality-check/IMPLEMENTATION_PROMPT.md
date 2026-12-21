# Implementation prompt: quality check ("Verifica qualità")

Reply to the user in **Italian**. Work through every step without stopping to ask. Commit after each
step; push only at the end (branch `feature/quality-check`, created from `develop`).

## Goal
Add the static quality check of `SPEC.md`: from the song ⋮ menu, the player ⋯ menu and the album ⋯ menu
the user opens a sheet that analyses the file(s) and shows a verdict, a confidence level, a spectrogram /
average spectrum and three measurements. Results are cached (Room summary + spectrogram files capped at
50 MB). The screens must match the canvas states described in `SPEC.md` §3–§4.

Two requirements come before everything else:
1. **Playback is never affected.** The analysis uses its own decoder session on a dedicated
   background-priority thread (`SPEC.md` §6.4). No change to the playback engines, the bit-perfect / USB /
   DSD path, the scanner or the music-folder logic.
2. **No accusatory copy and no fake precision**: "probabile", never "falso"; a level word instead of a
   percent until calibration (`SPEC.md` §0.4, §5.4).

The working tree may hold the user's own changes (for example `docs/design/play-store/`): never stage,
revert or reformat files you did not change; `git add` explicit paths only.

## Files (this folder)
| File | Use |
|---|---|
| `SPEC.md` | Rules, geometry, algorithms, schema, strings, tests. The source of truth |
| `canvas/QualitySheet.dc.html` | Every track-sheet state in one component; `renderVals()` holds the sample data. `grep` a value only if `SPEC.md` lacks it |
| `canvas/Main.dc.html`, `TrackMenuCached.dc.html`, `AlbumMenu.dc.html`, `AlbumAnalyzing.dc.html`, `AlbumResult.dc.html` | The menus and the album sheet. Same rule: `grep`, do not read whole |

## Agents
**One orchestrator and five subagent runs, one after the other.** They share one working tree and one
Gradle daemon; every step builds on the previous one's types, so parallel runs would only collide.

| Step | Who | Model, effort | Output |
|---|---|---|---|
| 0. Setup | orchestrator | Opus 5.5, medium | branch, docs committed |
| 1. Domain contract | orchestrator | | `SPEC.md` §1, §5 + unit tests |
| 2. Native analyzer | subagent A | `opus`, medium | §6 + host tests + JNI + stub |
| 3. Native review | subagent R1 | `opus`, **high** | findings on the native diff only, no edits |
| 4. Data | subagent B | `sonnet`, medium | §7, §8 + DI + tests |
| 5. Track UI | subagent C | `sonnet`, medium | §1–§3, §9, §10 for tracks |
| 6. Album UI | subagent C again (`SendMessage`) | | §4 + album row |
| 7. Verification | orchestrator | | tests, native build, emulator |
| 8. Final review | subagent R2 | `opus`, **high** (user's global rule) | findings, no edits |
| 9. Fixes, docs, push | orchestrator | | |

Why this split: the domain contract decides every other part, so the strongest model writes it once,
small and tested. The native analyzer is the riskiest code (C++, JNI, memory, threading), so it gets
Opus and its own early review, before anything is built on top of it. Data and UI are assembly from
exact numbers and schemas, which Sonnet does well. Continuing C for the album keeps its context instead
of paying for a second cold start. Each subagent starts small: it reads only its `SPEC.md` sections.

### Token rules (for you and for every subagent)
- Do not spawn exploration agents: this folder names the files. Find symbols with targeted search and read
  line ranges, not whole files. Never read a file twice.
- Read `AGENTS.md`; of `docs/ai/`, only the sections named in your step.
- Gradle: always `--console=plain -q`, output to a file, then print only `^e: ` lines or failed tests. One
  compile after a batch of edits, not after each edit. Run the slow `:app:assembleDebug` (native build)
  only in steps 2 and 7.
- No image reads, except at most **one** contact sheet in step 7.
- Subagents return at most 15 lines: files changed, deviations with the reason, open doubts. No code, no logs.
- If a subagent's result needs a small fix, do it yourself. For a larger one, continue the same agent with
  `SendMessage`; do not start a new one.

## Step 0: setup (orchestrator)
1. `git switch develop`, `git pull --ff-only` if a remote is set, `git switch -c feature/quality-check`.
2. Commit only `docs/design/quality-check/` ("docs(design): quality check spec and canvas").

## Step 1: domain contract (orchestrator)
Read `SPEC.md` §0, §1, §5 and `docs/ai/domain.md`.
1. Write `domain/model/quality/` (types of §5.1, `QualityEligibility`, `QualityThresholds`,
   `QualityClassifier`, `QualityConfidencePolicy`, `AlbumQualityAggregator`, `QualityAnalyzerVersion`),
   `domain/repository/QualityRepository.kt`, `domain/usecase/quality/` (§5.6). Complete KDoc, one public
   type per file. Do **not** wire `UseCaseModule` yet (no repository binding exists; step 4 does it).
2. Unit tests under `app/src/test/.../domain/quality/`: `QualityClassifierTest`, `AlbumQualityAggregatorTest`,
   `QualityEligibilityTest`, one test per use case.
3. Compile, run these tests, commit ("feat(quality): domain model and classifier").
4. Write down the final public signatures (about 25 lines): they go into the prompts of A, B and C.

## Steps 2, 4, 5: subagent prompts
Give each one exactly this, filled in:

> Repository: audiophile-music-player, branch feature/quality-check. Implement **{sections}** of
> `docs/design/quality-check/SPEC.md`. Read §0 and your sections only, plus `AGENTS.md` and, of
> `docs/ai/`, **{doc sections}**. Domain contract, already written, use it and do not change it (report if
> it must change): **{signatures}**.
> Rules: Clean Architecture layers; no `!!`, no `GlobalScope`, no hardcoded `Dispatchers.IO`; complete
> KDoc stating the business purpose; one public type per file; match the neighbouring code's style and
> comments. Do not touch playback engines, the USB/DSD path, the scanner or folder logic.
> Files you may create or edit: **{list}**. Read-only references: **{list}**. Anything else must change?
> Report it, do not edit.
> Tests: **{tests}**. Before returning: **{build commands}**, with `--console=plain -q`, printing only
> errors or failed tests. Do not start the emulator. Do not commit.
> Follow the token rules: {paste the five relevant lines}. Return at most 15 lines.

- **A, native** (`opus`, medium). Sections §6. Docs: `native-audio.md` "Build" and "Rules for native
  changes". Create: `cpp/quality_analyzer.h`, `cpp/quality_analyzer.cpp`, `cpp/quality_bridge.cpp`,
  `cpp/tests/quality_analyzer_test.cpp`, `data/quality/NativeQualityAnalyzer.kt`. Edit: `cpp/CMakeLists.txt`
  (full-build source list and header comment), `cpp/tests/CMakeLists.txt`, `cpp/ffmpeg_bridge_stub.cpp`.
  Read-only: `cpp/ffmpeg_audio_decoder.h` and the `open` / format-conversion parts of `.cpp`,
  `cpp/i_audio_decoder.h`, `cpp/cpu_affinity_policy.h`, `cpp/fd_trampoline_path.h`, `cpp/ffmpeg_bridge.cpp`
  (JNI conventions only), `data/playback/native_/FFmpegDecoder.kt` lines 260–335 (library loading).
  Tests: the host test of `SPEC.md` §11, run with the `cmake -S app/src/main/cpp/tests …` and `ctest` commands of `docs/ai/testing.md` (section "Direct USB regression checks")
  (sanitizers on). Build: host tests, then `:app:assembleDebug` once (both native modes compile: verify the
  stub by reading, not by deleting `jniLibs`).
- **B, data** (`sonnet`, medium). Sections §7, §8 (and §5.6 for the wiring). Docs: `data.md` "Room
  persistence" and "Migrations are mandatory", `di.md`. Create in `data/quality/`: `QualityAnalyzer.kt`
  (interface the coordinator uses, so tests can fake it) and its implementation over
  `NativeQualityAnalyzer`, `QualityAnalysisCoordinator.kt`, `SpectrogramFileCache.kt`,
  `QualityReportMapper.kt`, `QualityAnalysisThread.kt` (the single background-priority thread); plus
  `data/local/entity/QualityReportEntity.kt`, `data/local/dao/QualityReportDao.kt`,
  `data/repository/QualityRepositoryImpl.kt`. Edit: `data/local/AudiophileDatabase.kt` (entity, DAO,
  version 18, `MIGRATION_17_18`, schema history), `di/AppModule.kt` (migration, DAO, dispatcher),
  `di/DispatcherModule.kt` (`@QualityAnalysisDispatcher`), `di/RepositoryModule.kt`, `di/UseCaseModule.kt`.
  Read-only: `data/playback/engine/audiophile/BitPerfectUriResolver.kt`, an existing DAO and migration
  test for style. Tests: `SpectrogramFileCacheTest`, `QualityReportMapperTest`,
  `QualityAnalysisCoordinatorTest`, `Migration17To18Test` (unit, like `Migration16To17Test`); `QualityAnalyzerInstrumentedTest`
  (androidTest, compile only). Build: `:app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`,
  the new unit tests.
- **C, track UI** (`sonnet`, medium). Sections §1, §2, §3, §9, §10 (tracks and player only; the album
  sheet comes later). Docs: `presentation.md` "UDF & BaseViewModel", "Layout scale", "Editorial menus,
  panels and sheets". Create: `presentation/viewmodel/quality/` (`QualityCheckViewModel`, `UiModel`,
  `UiEvent`, `UiEffect`), `presentation/screen/quality/` (`QualityCheckTokens`, `QualityCheckSheetHost`,
  `QualityTrackSheetContent`, `QualityVerdictCard`, `QualitySpectrogramChart`, `QualityAverageChart`,
  `QualityMetricTiles`, `QualityWhySection`, `QualityTextResolver` for codes → strings), strings in
  `res/values`, `values-it`, `values-es`. Edit: `common/components/TrackOptionsMenu.kt` (row, host,
  `albumTracks` parameter), the file that defines `EditorialMenuIcons` (add `Spectrum`),
  `player/components/PlayerHeader.kt` (row + host; thread the current domain `Track` from the player
  model if `PlayerHeader` does not have it, editing only the minimum in the player ViewModel/model files),
  `library/components/AlbumEditorialTopBar.kt` (pass `albumTracks`). The host obtains the ViewModel with
  `hiltViewModel(key = "quality-check")`, binds the target when a row is tapped, and shows the sheet in
  its own window with `AppViewport` inside. Content composables are stateless and take the UI model, so
  previews and tests need no window. Tests: `QualityCheckViewModelTest` (unit, track part),
  `QualityCheckSheetTest` (androidTest, track states, compile only), previews for every state. Build:
  `:app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`, the new unit tests.

After each one: look at `git diff --stat`, read only the parts that raise a doubt, compile, commit
("feat(quality): native analyzer", "…: data and cache", "…: track sheet").

## Step 3: native review (subagent R1)
Give it: the diff of step 2, `docs/ai/native-audio.md` "Rules for native changes", `SPEC.md` §6. Look for:
memory safety (bounds, overflow on long files, allocation per chunk), handle validation and use after
close, exceptions or C++ throws crossing JNI, thread-affinity and priority handling, stub parity with the
full bridge, any change that could reach the playback path, CMake source lists, numeric errors in the
algorithm (normalisation, dB of zero, NaN on silence, int32 left-justification in the bit test), test
coverage. Findings only: file, line, problem, how it fails, at most 8. Fix the confirmed ones (yourself or
via `SendMessage` to A), rerun the host tests, commit.

## Step 6: album UI (subagent C again)
`SendMessage` to C: implement `SPEC.md` §4 and the album row of §1/§2.1 (subtitle states included):
`QualityAlbumSheetContent`, distribution bar, list rows, drill-down to the track content with a back arrow,
system Back handling, album part of `QualityCheckViewModelTest` and of `QualityCheckSheetTest`. Same
rules and build commands. Then review the diff stat, compile, commit ("feat(quality): album sheet").

## Step 7: verification (orchestrator)
Emulator: AVD `Medium_Phone_API_37.0`, SDK in `%LOCALAPPDATA%\Android\Sdk`. Long commands in the background.
1. Native host tests with sanitizers; all unit tests; `:app:assembleDebug`.
2. Instrumented, filtered to the new classes (`-Pandroid.testInstrumentationRunnerArguments.class=…`):
   `QualityAnalyzerInstrumentedTest` and `QualityCheckSheetTest`. The analyzer test
   must also log the time to analyse a 5-minute 96 kHz/24-bit synthetic file; report it to the user.
   Fix until green; never loosen a threshold or an assertion to make a test pass. A signal that truly
   cannot be classified as `SPEC.md` expects is reported with the measured features.
3. Real app (`installDebug`) at **360, 390 and 411 dp** (`wm size 1080x2400`, `wm density` 480 / 443 / 420):
   if the emulator has lossless files in a granted folder, open the track sheet and an album sheet; else
   render the sheet states through the Compose test and capture them. One contact sheet next to the
   canvas states, looked at once. Restore `wm size reset`, `wm density reset` and font scale 1.0 at the
   end, even after a failure.
4. Check by reading the code once more: no edit under `data/playback/` or to the playback C++ files (only
   additions to the CMake lists and the stub), and no new call into playback classes besides
   `resolveUriToSource`.

## Step 8: final review (subagent R2)
Give it: the full diff range of the branch, `AGENTS.md`, `docs/ai/presentation.md`, `data.md`, `di.md`,
`SPEC.md`. Look for: correctness bugs, broken project rules, layer leaks (framework types out of Data),
UDF violations, cancellation and leaks (handles, file descriptors, coroutines), the 50 MB cap and
validity rules, the migration, missing strings in one of the three languages, wrong decimal formatting,
accessibility, double actions on fast taps, anything that can run on a playback thread or at foreground
priority. Findings only: file, line, problem, how it fails, at most 12. Fix the confirmed ones, rerun only
the affected tests. No second review unless the fixes touch the native or the coordinator code.

## Step 9: docs and delivery
- `docs/ai/native-audio.md`: the analyzer files, the JNI entry points, the thread rule. `data.md`: schema
  18, `quality_reports`, spectrogram cache and cap. `domain.md`: the quality models. `presentation.md`:
  short section "Quality check sheet". `di.md`: `@QualityAnalysisDispatcher`. `testing.md`: the new tests
  and how to run the instrumented analyzer test. Keep each addition short.
- Push, then tell the user in Italian: what changed, what each review found and what was fixed, test
  results, the measured analysis time, widths checked, and what was not verified (real music files, real
  phones, if none was available). Remind them that percentages stay hidden until calibration (§5.4).

## Done when
- Every test of `SPEC.md` §11 exists and passes (instrumented ones on the emulator); native host tests
  pass with sanitizers; `:app:assembleDebug` is clean.
- The entry is hidden for DSD and lossy tracks and for albums without verifiable tracks.
- Closing the sheet keeps the analysis running; the menu subtitle shows progress, then the cached result.
- The spectrogram folder never exceeds 50 MB; invalid or orphan reports are never shown.
- Strings exist in English, Italian and Spanish; no `!!`; docs updated; review findings closed; branch pushed.
