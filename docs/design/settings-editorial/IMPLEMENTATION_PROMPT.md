# Implementation prompt — Settings "Editorial" + bottom bar icons (audiophile-music-player)

Reply to the user in **Italian**. Work through every step without stopping to ask, and commit
after each one. Push only at the end.

## Goal
Restyle the **Settings** section to the approved "Editorial" design, so it matches the
Library. The work covers three things:
- the settings root screen;
- the "Motore audio e DSP" sub-page;
- the other sub-pages, following the same visual language.

It also replaces the **bottom tab bar icons** with the line icons from the mockups.

This is presentation-layer work only. No change to the data layer, and no change to
playback behaviour or the bit-perfect / USB / DSD audio path. Toggles must keep calling
exactly the logic they call today.

## Design source
The mockups are design specs, not code to run. `{{…}}`, `<sc-for>` and `<sc-if>` are
template syntax; the values and the icon paths live in the `<script>` at the bottom. Read
1 px as 1 dp, and a 1 px font size as 1 sp.
- `docs/design/settings-editorial/settings-mockup.html` is the root screen, shown as the
  whole scrolled page.
- `docs/design/settings-editorial/audio-engine-mockup.html` is the "Motore audio e DSP"
  sub-page.
- The Library screen is the reference for shared tokens and components.

## What the design says
### Root screen (`SettingsScreen`)
1. **Masthead**: "Impostazioni", 40 sp ExtraBold, tracking −1.2. No top app bar.
2. **"Percorso audio" card**:
   - Container: 22 dp corners, translucent surface rgba(30,36,48,0.55), 1 dp hairline
     border, 18 dp padding.
   - Overline "PERCORSO AUDIO".
   - Status line, 24 sp ExtraBold, with a glowing dot:
     - "Bit-perfect" in teal when the Audiophile engine is on;
     - "Motore standard" in white when it is off.
   - **Signal chain chips**: `[source] → [engine] → [output]`. Engine is "Audiophile" or
     "Android". Output is "USB DAC" when `isUsbDacConnected` is true, otherwise "Mixer".
   - The source chip (`QualityBadge` plus the mono spec of the current track) appears
     **only if** an existing flow already exposes the current track's format. If none
     does, leave that chip out. Do not add new data plumbing for it.
   - A hairline, then a row with **"Modalità audiofilo"**, a one-line subtitle and a
     **switch**. The switch must use the same event or use case that
     `AudiophileEngineToggleCard` uses today. It must keep the switching-in-progress state
     and the error fallback (`settings_audiophile_toggle_error_fallback`).
3. **Grouped rows**. Each group has an `h2` of 21 sp ExtraBold and a rounded container
   with 20 dp corners. The groups are:
   - **Audio**: Motore audio e DSP, USB e DAC.
   - **Libreria**: Cartelle libreria, Sezioni libreria.
   - **Riproduzione**: Comportamento riproduzione.
   - **App**: Informazioni, Vedi il codice sorgente, Offrimi un caffè.
4. **Each row** is 64 dp tall:
   - a 36 dp tinted icon tile with 10 dp corners. The tints are teal, gold, violet, blue
     and grey, as in the mockup;
   - the title, 15 sp SemiBold;
   - the live subtitle, from the existing `settings_category_*_subtitle_*` strings;
   - a chevron.
   Rows are separated by a hairline. The icon paths are in the mockup script.

### "Motore audio e DSP" sub-page (`AudioEngineSettingsScreen`)
- A 44 dp glass Back button.
- Title "Motore audio e DSP", 30 sp ExtraBold, with the caption "Come il segnale arriva
  alle tue cuffie".
- Two sections, each with an `h2` and a caption:
  - **Riproduzione**: Modalità audiofilo, Resampler SoX VHQ.
  - **Effetti audio**: Lossy Audio Restoration, Hi-Res Dynamic Remaster.
- **Each toggle card**:
  - 20 dp corners and 16 dp padding;
  - the title (16 sp Bold) and a switch on one row;
  - the description underneath (13 sp, line height 19);
  - when the option is on: a teal border at 28% alpha, plus a **status pill** (mono 11 sp,
    teal dot). The pill shows the **real live status strings** that exist today, for
    example `settings_sox_status_active`, `settings_sue_status_*` and the
    unavailable/not-provisioned states. Keep every state the current cards handle.
- Keep the access to `DspInfoDialog`: a small "Come funziona" text link in each effect
  card.

### Other sub-pages (no mockup)
USB e DAC, Cartelle libreria, Sezioni libreria, Comportamento riproduzione and Informazioni
use the same language: the glass Back button, an editorial title, `h2` sections, and the
same rounded card and row styles. Keep their content and behaviour. Only the look changes.

### Bottom tab bar icons
In `BottomNavDestination`, replace `Icons.Filled.LibraryMusic`, `Search` and `Settings` with
three new **vector drawables**, converted from the mockups' inline SVG:
- 24×24 viewport, stroke only, `strokeWidth` 1.9, round caps and joins, tinted through the
  existing selected/unselected colours.
- No AI generation and no icon library: convert these paths directly.

| Icon | File | SVG |
|---|---|---|
| Libreria | `ic_nav_library.xml` | `M4 4v16M9 4v16M14 5l5 14.5` |
| Cerca | `ic_nav_search.xml` | circle `cx=11 cy=11 r=6.5`, plus `M16 16l4 4` |
| Impostazioni | `ic_nav_settings.xml` | `M4 7h10M18 7h2M4 17h4M12 17h8`, plus circles `(16,7) r=2` and `(10,17) r=2` |

Write circles as arc paths, for example `M4.5,11a6.5,6.5 0 1,0 13,0a6.5,6.5 0 1,0 -13,0`.
Do not change the droplet, the glass, the drag behaviour or any of the bar's sizes.

## Rules
- Read `AGENTS.md`, `docs/ai/presentation.md` and `docs/ai/conventions.md` first. Read
  `docs/ai/native-audio.md` only if you are unsure that a toggle is untouched.
- `BaseViewModel` and UDF; use cases have no `@Inject`; no `!!`, no `GlobalScope`, no
  hardcoded `Dispatchers.IO`; Compose only.
- Strings go in both `values/` (en) and `values-it/`. Reuse the existing settings strings
  wherever they fit. Every new component gets a `@Preview`. Update `docs/ai/presentation.md`
  at the end.
- Reuse first: `SectionHeader`, `PillButton`, `QualityBadge`, `LibraryEditorialTokens`,
  `GlassCapsule`, `LiquidGlassTokens`, `MotionTokens`. Turn `SettingsCategoryCard`,
  `SettingsSectionHeader` and the toggle cards into the new shared `SettingsRow`,
  `SettingsGroup` and `SettingsToggleCard`, rather than adding parallel copies. Delete the
  components that are no longer used.

## Steps (one commit each; compile after each)
Branch: `feature/settings-editorial`, cut from `feature/new-ui-v2`.
1. Shared building blocks: `SettingsGroup`, `SettingsRow`, `SettingsToggleCard`, the status
   pill and the glass Back button header, all with previews.
2. Root screen: masthead, "Percorso audio" card with its working switch, and the grouped
   rows.
3. "Motore audio e DSP" sub-page with all its live states.
4. The other sub-pages restyled.
5. Bottom bar vector icons, cleanup of the unused components, and the docs update.

After each step run `.\gradlew.bat :app:compileDebugKotlin` (on macOS/Linux,
`./gradlew :app:compileDebugKotlin`). After steps 2, 3 and 5, also run
`.\gradlew.bat :app:testDebugUnitTest --tests "*Settings*"`. Do not run `assembleDebug`;
the user checks the screens on their phone.

## Execution architecture (keep token use low)
The tiers below are model classes, not specific products. Use whatever your platform
offers at that level.

| Role | Tier | Examples | Reasoning effort |
|---|---|---|---|
| Orchestrator + implementer | **Top tier** | Claude Opus, or another provider's flagship model | Medium |
| Reviewer | **Top tier** | Same class as the orchestrator | High |
| Mechanical helper (optional) | **Mid tier** | Claude Sonnet, or another provider's mid-size model | Low / medium |
| Small tier | Not needed | Claude Haiku-class models | — |

- **The orchestrator implements steps 1–4 itself, in order.** They share the new building
  blocks and the settings files, so parallel writers would collide.
- **Step 5's icon conversion is the one good delegation.** It is purely mechanical: SVG
  paths in, three vector drawable XML files out, no design decisions. A mid-tier helper
  can do it while you work on step 4, because it touches only `res/drawable/`. Then you
  wire the drawables into `BottomNavDestination` yourself.
- **No exploration agents.** This prompt already names the files, the ViewModels
  (`SettingsUiModel`, `AudioEngineSettingsUiModel`) and the components. Read only what you
  change, and prefer symbol search over reading whole files.
- **Reviewer, twice only**: after step 3 (the toggles and live states carry the risk) and
  after step 5. Give it the diff range and the paths of `AGENTS.md` and
  `docs/ai/presentation.md`. Ask it to check that every toggle still calls the same logic
  as before. It reports and **does not edit files**. Fix its confirmed findings in a
  `fix(ui): address review findings …` commit.
- Light verification only: compile plus focused tests. No emulator, no screenshot loops.

## Coordination with the other Editorial prompts
This prompt touches different files from the Album and Artist prompts, so it can run in
parallel with either of them, in its own branch or worktree. Expect only small
`strings.xml` merge conflicts. Merge into `feature/new-ui-v2` after pulling its latest tip.

## Done means
- Both mockups are reproduced faithfully, and the other sub-pages are restyled.
- The toggles behave exactly as before, and the bottom bar shows the new icons.
- The compile and focused tests pass, and the docs are updated.
- Both review passes have run and their confirmed findings are fixed.
- `feature/settings-editorial` is merged into `feature/new-ui-v2` with `--no-ff`, and both
  branches are pushed. No pull request.
- The final report, in Italian, lists the commits, the review findings and fixes, and what
  the user should check on the phone. Include the audiophile switch on the root screen with
  a USB DAC both connected and disconnected.
