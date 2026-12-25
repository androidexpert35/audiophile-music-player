# Parametric equalizer: implementation plan

What to build is in [`SPEC.md`](SPEC.md). This file says in which order, with which model, and how to
check it. Reply to the user in **Italian**.

## 1. Shape of the work

Three tickets, **one new session each, one after the other**, all on branch `feature/equalizer` from
`develop`. Then a check by the user on real hardware.

| Ticket | Content | Session model | Effort | Review (one subagent) | Estimated diff |
|---|---|---|---|---|---|
| **1. Core** | SPEC §3, §4, §5: domain, DSP, parser, persistence, tests | T1 (`opus`) | medium | R2: T1, high | ~900 lines, half tests |
| **2. Engines** | SPEC §6: both engines, coordinator, telemetry | T1 (`opus`) | **high** | R2: T1, high | ~600 lines |
| **3. Interface** | SPEC §7: screen, ViewModel, navigation, strings | T2 (`sonnet`) | medium | R2: T1, high (> 400 lines) | ~1300 lines |
| **4. Device check** | §6 below | the user | | | none |

### Why this shape
- **No orchestrator and no worker subagents.** The tickets are strictly sequential, so there is nothing to
  run in parallel. A worker would start cold and pay again for context the session already holds.
- **Separate sessions, not one long one.** A conversation is re-read on every turn. Ticket 3 does not need
  the DSP discussion of ticket 1: this spec and the code are the handover.
- **T1 where a mistake is expensive** (audio path, persistence, engine wiring), **T2 for the interface**,
  the largest diff, which rests on fixed contracts.
- **One review per ticket, not fewer.** Tickets 1 and 2 are risky code and ticket 3 is over 400 lines, so
  the global rules ask for R2 each time. Finding an audio bug after ticket 3 would cost more.
- Each ticket ends compiled, tested, committed and usable as a stopping point. After ticket 2 the EQ works
  but has no screen; it is off by default, so `develop` stays shippable if work pauses.

## 2. Token rules (every ticket, and its reviewer)
1. Read `AGENTS.md`, your SPEC sections and only the `docs/ai/` parts your ticket lists. No tour of the repo.
2. Read the lines you change, with offset/limit or Serena symbols. `BitPerfectPlaybackEngine.kt` is 1473
   lines: never open it whole. Line numbers in SPEC §6.2 date from commit `8cbebfc`; look up the symbol if
   they moved.
3. Decisions in SPEC §2 are closed. If the code contradicts the spec, take the smallest deviation, write it
   in the commit body and tell the user. Stop only if a SPEC §2 decision turns out to be impossible.
4. Build with `rtk gradlew :app:compileDebugKotlin`, test with `rtk gradlew :app:testDebugUnitTest --tests
   "*Eq*"`. The full unit suite runs once per ticket, before the review. No `assembleDebug` except where stated.
5. No screenshots of the canvas unless a layout question cannot be answered from its source.
6. The reviewer gets: the ticket's diff, the touched file list, its SPEC sections. It returns findings with
   `file:line`, at most 20 lines, and edits nothing. The session fixes confirmed findings and reruns the
   affected tests. No second review unless the fixes rewrite audio code.
7. Commit per phase, Conventional Commits, no push until the ticket is done.

## 3. Ticket 1: core

Read: SPEC §1–§5, §8 · `docs/ai/domain.md`, the settings section of `docs/ai/data.md`, `docs/ai/di.md`.

1. **Domain and maths.** Models, `EqLimits`, `sanitized()`, `EqResponse`, `ParametricEqParser`.
   Tests first for the golden values, auto preamp, level match, and the parser (CRLF, BOM, OFF, missing Q,
   10 filters, junk). Commit.
2. **DSP.** `EqRuntimeSettings`, `EqProcessor`. Tests: acceptance 2, 3, 4, 7; band removal leaves the other
   slots' state alone; `reset`; a NaN input recovers; mono, stereo, 6 channels; a band at 20 kHz with a
   32 kHz stream. Commit.
3. **Data.** Repository, DTOs, keys, use cases, DI. Tests: round trip, corrupt JSON, defaults, debounce,
   preset overwrite rules, `isComparing` never written. Commit.
4. **Cost benchmark** as an `androidTest` (SPEC §4.6), compiled now, run in ticket 2 or 4. Commit.
5. Full unit suite, R2 review, fixes, docs (`domain.md`, `data.md`), push.

**Reviewer focus:** SVF correctness against the RBJ formulas, state handling on type change and slot
reuse, any allocation in `process`, limiter transparency at unity, persistence failure paths.

**Done when:** all tests green, nothing in the app uses the new code yet, no change in behaviour.

## 4. Ticket 2: engines

Read: SPEC §2, §4 (contract only), §6, §8 · `docs/ai/playback.md`, `docs/ai/native-audio.md` (the
transport section and "Rules for native changes").

1. **Characterise first.** Before any edit, extend `BitPerfectSinkRouterTest` and the pipeline tests so they
   pin today's sink and format choices with the EQ off. They must pass unchanged at the end. Commit.
2. **Shared.** `EqRuntimeHolder`, `EqualizerSettingsCoordinator`, start-up in
   `AudiophileMusicPlayerApp.kt` next to the Hi-Res one. Tests as in
   `HiResRemasterSettingsCoordinatorTest`: reload only for on/off, never for curve edits, not on DSD. Commit.
3. **Audiophile engine.** `EqStage`, `usesFloatCarrier`, then every row of the §6.2 table. Tests: each input
   encoding to float, the site decisions with EQ alone / SUE alone / both / neither, the EOF tail, gapless
   keeps state, seek resets, the DAC refusal fallback. Commit.
4. **Standard engine.** `EqAudioProcessor`, renderers factory. Tests: off = byte-identical copy, format
   passthrough, flush, live switch. Commit.
5. **Telemetry.** `EqStatus` through path report, `AudioTelemetry`, dialog row, strings in 3 languages. Commit.
6. Full unit suite, one `assembleDebug`, R2 review, fixes, docs (`playback.md`, the DSP list in
   `native-audio.md`), push. If a device is connected, run the benchmark; if not, say so.

**Reviewer focus:** any path where EQ off differs from before; a float buffer reaching an integer sink or the
reverse; a sink rebuilt or a stage closed while in use; reload order (holder first); DSD branches untouched;
position and gapless arithmetic.

**Done when:** tests green, APK builds, EQ off proven unchanged by the step 1 tests.

## 5. Ticket 3: interface

Read: SPEC §3 (models), §5 (use case names), §7 · `docs/ai/presentation.md`, `docs/ai/coreui.md` ·
`canvas/Main.dc.html` (markup for sizes and colours; the `Component` class for behaviour).

1. **ViewModel** and pure helpers: graph ↔ value mapping, hit test, numbering, "+" placement, exact field
   parsing, undo. All as testable functions outside Compose. Tests for each, including 567 / 127 / 2425 Hz
   and numbering while a point crosses another. Commit.
2. **Graph** composable: path built only when curve or size changes, pointer input, bubble. The drawing must
   not recompose the rest of the screen on each frame. Commit.
3. **Screen:** band buttons, band card, preamp, states (off, no bands, 8 bands, comparing, DSD, unsupported
   DAC), previews for each. Commit.
4. **Presets and import** sheets, document picker. Commit.
5. **Entry:** route, card in "Motore audio e DSP", shell hidden on this route, strings in 3 languages. Commit.
6. Compose tests for the main flow (compiled; run only if a device is connected), full unit suite, `assembleDebug`, R2 review,
   fixes, docs (`presentation.md`, a section in `docs/FEATURES.md`, one row in the README table), push.

**Reviewer focus:** recomposition cost while dragging, selection by id, undo grouping, clamping and locale,
gesture conflicts (double tap, drag, system back), project rules (`BaseViewModel`, UDF, no `!!`), missing
strings or semantics.

**Done when:** every state in the canvas exists in the app at 390 dp and at font scale 1.3.

## 6. Device check (the user, about one evening of normal listening)

JVM tests cannot prove these. Note what fails; fixes go to a short T1 session with that list only.

- [ ] Phone speaker or wired, Standard engine: switch on/off and drag a point while music plays. No clicks.
- [ ] Same with the Audiophile engine. On/off gives a short pause, nothing worse.
- [ ] USB DAC, EQ **off**: telemetry as before, bit-perfect, native bit depth.
- [ ] USB DAC, EQ on: sound correct, volume keys work, the EQ row is visible in telemetry.
- [ ] USB DAC: unplug and replug while playing with the EQ on.
- [ ] A gapless album with the EQ on: no gap between tracks.
- [ ] 44.1/16, 96/24, 192/24, MP3 with Restoration on, FLAC with Remaster on.
- [ ] A DSD track: the EQ screen explains the pause; the next PCM track has the EQ again.
- [ ] Import a real AutoEq file: with 10 filters it is refused clearly, with 8 or fewer it loads.
- [ ] Cost benchmark under the SPEC §4.6 limit on the slowest phone available.
- [ ] Tune the three non-flat factory presets by ear.

Merge into `develop` only after the USB rows pass.

## 7. Risks

| Risk | Guard |
|---|---|
| EQ off no longer bit-perfect | Ticket 2 step 1 tests written before the change; reviewer's first focus |
| Kotlin DSP too slow at 192 kHz | Benchmark gate; `EqProcessor` is isolated, so moving it to C++ touches one class |
| A DAC without a 4-byte PCM format refuses the EQ | Existing passthrough retry, plus an explicit status in the interface |
| Slider feels late | 100–300 ms is accepted; buffers are not to be shrunk |
| A session runs out of usage midway | Commit per phase; resume with "Riprendi il ticket N dal primo passo non ancora in git log" |

## 8. Start prompts

Paste one per new session, after choosing the model.

**Ticket 1 (Opus, medium)**
> Implementa il ticket 1 di docs/design/equalizer/IMPLEMENTATION_PLAN.md. Leggi prima quel piano (§1–§3) e
> le sezioni di SPEC.md che indica. Crea il branch feature/equalizer da develop. Segui le regole sui token,
> fai un commit per fase e push alla fine. Sei autorizzato ad avviare solo il subagent di review R2.

**Ticket 2 (Opus, high)**
> Implementa il ticket 2 di docs/design/equalizer/IMPLEMENTATION_PLAN.md sul branch feature/equalizer.
> Leggi prima quel piano (§1, §2, §4) e le sezioni di SPEC.md che indica. Vincolo non negoziabile: con l'EQ
> spento il percorso audio resta identico a oggi. Un commit per fase, push alla fine. Sei autorizzato ad
> avviare solo il subagent di review R2.

**Ticket 3 (Sonnet, medium)**
> Implementa il ticket 3 di docs/design/equalizer/IMPLEMENTATION_PLAN.md sul branch feature/equalizer.
> Leggi prima quel piano (§1, §2, §5) e le sezioni di SPEC.md che indica. Non modificare il codice audio dei
> ticket 1 e 2: se manca qualcosa, dimmelo. Un commit per fase, push alla fine. Sei autorizzato ad avviare
> solo il subagent di review R2 su Opus.
