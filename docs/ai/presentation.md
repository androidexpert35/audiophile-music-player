# Presentation — Compose, MVVM/UDF, Navigation, Theming

> Part of the Audiophile AI guide. Start at [`/AGENTS.md`](../../AGENTS.md).

Material 3 + Jetpack Compose, MVVM with strict Unidirectional Data Flow. Target 60 fps;
transport controls and seeking must feel immediate.

---

## UDF & BaseViewModel

Every feature ViewModel extends
[`BaseViewModel<UI_TYPE, UI_EVENT, UI_EFFECT>`](../../app/src/main/java/com/androidexpert35/audiophilemusicplayer/presentation/screen/base/BaseViewModel.kt).

| Generic | Purpose |
|---------|---------|
| `UI_TYPE` | Immutable model rendered by the Composable |
| `UI_EVENT` | Sealed user intents flowing **up** |
| `UI_EFFECT` | One-shot effects flowing **down** (snackbars, nav prompts) |

```
Composable ──UI_EVENT──▶ ViewModel ──UseCase──▶ Repository/Data
Composable ◀─UIState──── (BaseVM)  ◀─Resource── 
           ◀─UI_EFFECT──
```

`BaseViewModel` already provides: one `StateFlow<UIState<UI_TYPE>>` (`uiState`), a
buffered `SharedFlow<UI_EFFECT>` (`uiEffect`), `onEvent` → `handleEvent`, error mapping
(`handleError`/`processErrorResource`), `launchUiStateUpdate` (loading→success→error),
`updateUiData`/`setSuccessState`/`setLoadingState`, `executeAsync`, `emitEffect`, and
all navigation helpers.

```kotlin
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val pausePlaybackUseCase: PausePlaybackUseCase,
    private val resumePlaybackUseCase: ResumePlaybackUseCase,
    private val observePlaybackStateUseCase: ObservePlaybackStateUseCase,
    private val observeAudioTelemetryUseCase: ObserveAudioTelemetryUseCase,
    private val observeQueueStateUseCase: ObserveQueueStateUseCase,
    navigationManager: NavigationManager,
) : BaseViewModel<PlayerUiModel, PlayerUiEvent, PlayerUiEffect>(navigationManager) {

    override fun handleEvent(event: PlayerUiEvent) = when (event) {
        is PlayerUiEvent.Pause -> executeAsync { pausePlaybackUseCase() }
        is PlayerUiEvent.Resume -> executeAsync { resumePlaybackUseCase() }
        /* … */
    }
}
```

Rules:
- ✅ `@HiltViewModel` + constructor-injected use cases; pass `navigationManager` to the
  base.
- ✅ Build the screen model by `combine`-ing domain flows into one immutable snapshot.
- ✅ `UiModel` is immutable (`val` only, `copy()`); default values so the first frame
  renders.
- ❌ Never expose `MutableStateFlow`; never subclass `ViewModel()` directly for a
  feature; never do playback/scan/search logic in a Composable.

State types live under `presentation/viewmodel/<feature>/` as separate files:
`*ViewModel.kt`, `*UiModel.kt`, `*UiEvent.kt`, `*UiEffect.kt` (+ feature helpers like
`LibrarySortOrder`, `LyricsState`). Shared base wrappers (`UIState`, `UIStatus`,
`UIError`) live in `presentation/screen/base/`.

---

## Screen structure

`AboutSettingsScreen` includes a Report bug card, coordinated by `AboutSettingsViewModel`
and `ReportBugUseCase`. It opens a prefilled email with session diagnostics even
without a selected library error. Preparation disables duplicate clicks; failures use
the standard error dialog. Opening the composer is not confirmation of delivery.

```kotlin
@Composable
fun PlayerScreen(viewModel: PlayerViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AppBaseScreen(uiState = uiState) { model ->
        PlayerContent(model = model, onEvent = viewModel::onEvent)
    }
}

@Composable
private fun PlayerContent(model: PlayerUiModel, onEvent: (PlayerUiEvent) -> Unit) {
    // Stateless UI composed from components/.
}
```

- ✅ `AppBaseScreen` orchestrates loading/content/error; `SystemAppearance` aligns
  system bars on immersive screens.
- ✅ The only private composable allowed in a `*Screen.kt` is the stateless `*Content`.
- ✅ Reusable sub-composables live in the feature's `components/` folder, one per file.
- ❌ Never declare a public `data class` / `sealed` / `enum` inside a screen file.

---

## Shared shell & chrome (`presentation/screen/common/`)

- `AppShell` is the global floating container hosting the **mini-player** + **bottom
  navigation**; it wraps the nav host. Reuse `MiniPlayerBar`, `AppBottomNavBar`,
  `AppTopBar`, `ShellBottomPanel`, `AudioOutputControl`, `UsbVolumeOverlay`,
  `FeaturePlaceholderScreen` — don't recreate chrome per screen.
- Respect `LocalShellBottomPadding` so content clears the floating panel.
- **Liquid Glass chrome** uses [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)
  (`io.github.kyant0:backdrop` + `shapes`). `AppShell` captures the screen content with
  `Modifier.layerBackdrop(shellBackdrop)`; `ShellBottomPanel` draws it as glass
  (`drawBackdrop` → `vibrancy` + `blur` + `lens`). `AppBottomNavBar` adds the draggable
  selection droplet (refraction + chromatic dispersion on press, spring snap to a slot on
  release, which navigates). Gesture/animation helpers live in
  `screen/common/components/liquidglass/` (adapted from the library's Apache-2.0 catalog).
  Never sample a backdrop from inside the content it captures (recursion), and keep real
  glass elements few per screen — every one re-samples and refracts each frame.
- **Player Liquid Glass.** The player overlay is outside the shell's captured content, so
  `PlayerContent` records its own backdrop of the background (fallback + `BlurredBackground`);
  the context action chips and `PlayerControlsCard` sample it. The artwork is not recorded:
  with blur ≤ lens band no glass samples past its own footprint, so it would be dead cost.
  The card draws its glass on a background sibling and re-exports it
  (`drawBackdrop(exportedBackdrop = …)`) so the like button, the audio-format pill
  (`AudioInfoRow`) and the transport buttons (`LiquidGlassButton`: lens rim, press swell,
  `InteractiveHighlight` glow) and the seek thumb (`LiquidGlassSlider`: solid at rest,
  refracting chromatic droplet while held) sample the card. Material parameters live in
  `LiquidGlassTokens`. The queue, lyrics and destination sheets keep their previous
  styling; the telemetry sheet has its own Liquid Glass layout (see below).
- **Sheet motion.** The player overlay and the queue, lyrics and telemetry sheets share one
  calm, no-bounce slide spring (`MotionTokens.PlayerSlideStiffness`). `PlayerBottomSheet`
  lets the overlay's `translationY` spring alone carry a dismissed sheet away (never a
  second spring on the drag offset) and dismisses only on a deliberate flick or a drag past
  a quarter of the screen. Modal sheets use `SmoothModalBottomSheet`, which gives
  `ModalBottomSheet` that spring through a sheet-only `MotionScheme` (content keeps the
  app's motion). Material3 1.5.0 ignores `SheetState.velocityThreshold`, so sheets still
  dismiss on Material's own 125 dp/s fling threshold.
- `ThrottledClick` guards rapid transport taps; use it instead of ad-hoc debouncing.
- `TrackOptionsMenu` owns the shared play-next, add-to-queue, and optional
  add-to-playlist menu used by track rows. `TrackReorderState` owns the leading-handle
  drag gesture shared by playlist editing and the active queue editor.
- The favorites collection uses the normal playlist row, navigation, detail, playback, and editing
  pipeline, but is excluded from the add-to-playlist picker because likes are changed through heart
  actions. `PlaylistArtwork` is the shared preview boundary: standard playlists render a cover
  mosaic, while `PlaylistKind.FAVORITES` renders the reserved gradient heart.

The Library filter row is driven by `LibraryContentType` and the persisted Library Sections
settings. Genres, Years, and Composers are metadata facets derived from the local indexed tracks;
their rows show a track count and an arrow entry point. Tapping one opens the exact standard Songs
surface, filtered to that metadata value: it retains the Songs sort selector, list/grid toggle, and
track actions, and uses only the filtered list as its playback queue. Settings can hide any section
(while retaining at least one visible) and drag-reorder the filter row; both changes apply to the
live Library immediately.

Both section preference flows read SharedPreferences synchronously on subscription, so in
`LibraryViewModel` they emit during `init` — before the IO-backed catalogue and Room streams have
produced any UI model. That observer must therefore seed an empty `LibraryUiModel` rather than skip
the emission: SharedPreferences never re-emits an unchanged value, so a dropped first emission
leaves the saved order lost until the next settings edit. It patches `UIState.data` through
`updateUiData` so the initial catalogue load keeps owning the loading status.

`TrackArtworkCard` is the shared artwork-first track card for the artist popular-songs row and
the three-column Songs grid. It resolves local or MediaStore album artwork, retains the music-note
fallback, and uses the existing HD badge for lossless tracks; do not create a parallel grid card.

---

## Navigation

- ViewModels navigate **only** via `NavigationManager` (from `BaseViewModel`):
  `navigateToRoute`, `navigateUp`, `popBackStack`, `navigateAndClearBackstackTo`.
- `CoreUiNavigator` bridges `NavigationCommand`s to the `NavController`; the outer
  `AppNavigator` retains ownership of the app shell and persistent player layer.
- Routes and arguments are defined with CoreUI typed primitives in `AppRoutes`.
- ⚠️ **The player is an overlay, not a nav destination.** Library, Search, and
  `MainActivity` request it through `PlayerOverlayManager`; never synthesize a player
  route or mutate the navigation back stack.
- ❌ Never touch `NavController` from a ViewModel or call `navController.navigate()`
  from arbitrary composables.

### Launch graph gate (startup cost)

`MainActivity.resolveStartDestination()` picks the launch graph **before** the NavHost
is composed and passes it to `AppNavigator` as an `AppStartDestination`
(`Deciding`/`Onboarding`/`Main`). When `IsMediaLibraryIndexedUseCase()` is true (the audio
permission plays no part: the folder grants are enough), the app enters through `AppRoutes.MainRoot`
(start = `MainFlow`) instead of `AppRoutes.Root` (start = `Onboarding`), so the
onboarding screen is never composed and its enter transition never overlaps the
library's first composition. While `Deciding` (the brief async index read)
`AppNavigator` paints only a themed background so nothing flashes.

`AppRoutes.Onboarding` is not exclusively a first-launch destination:
`LibraryFoldersSettingsViewModel` also navigates there (a plain forward `navigateToRoute(AppRoutes.Onboarding.route)`, same
primitive `PlayerViewModel` uses) after `AddMusicFolderUseCase`/`RemoveMusicFolderUseCase`
succeeds, so a folder add/remove is visibly re-indexed instead of happening silently.
`OnboardingViewModel.initialize()` re-evaluates state on every entry, so with a folder
already granted this lands straight in
`OnboardingState.Scanning` and returns to `MainFlow` via the same
`OnboardingUiEffect.NavigateToHome` path used on first launch — no separate screen or
ViewModel was added for this. `LibraryViewModel` still independently re-indexes in the
background on the change signals of `ObserveMediaStoreChangesUseCase` (MediaStore changes,
newly mounted volumes, a changed audio permission).

### Onboarding without the audio permission

The "Music and audio" permission is optional. The first step is the folder step
(`OnboardingState.RequiresMusicFolder`); the permission is offered there as "Allow faster
scanning" and denying it changes nothing else. The step shows the picker hint ("If «Use this
folder» is disabled, open a subfolder like Music"), lists `OnboardingUiModel.selectedFolders`
(from `ObserveMusicFoldersUseCase`), and lets the user add several folders before
`ContinueWithSelectedFolders` starts the scan. A successful pick no longer starts indexing by
itself; a cancelled second pick keeps the folders already chosen. Folder-list and permission
updates go through `updateUiData` so they never dismiss an error dialog.

Layout: the folder step is the full-screen `FolderSelectionStep`
(`screen/onboarding/components/`), not the centred card. Header, folders (keyed by
`MusicFolder.id`) and the optional permission offer share one `LazyColumn`, so any number of
folders scrolls; Continue / Add another stay pinned at the bottom above the navigation-bar
inset, with a divider only while content scrolls underneath. The other steps (Checking,
Scanning, IndexingFailed, Completed) keep the centred `OnboardingCard`.

### Library refresh errors

`LibraryViewModel` never shows a modal for a background scan. A manual refresh failure is
shown once as `LibraryUiEffect.ScanError` (snackbar); any failure keeps the last committed
catalogue and sets `LibraryUiModel.catalogueStaleMessage`, a non-modal banner cleared by the
next successful scan. `isRefreshing` is cleared in `finally`. Background scans that report
`STORAGE_UNAVAILABLE` are retried after 1, 2 and 4 s (`LibraryScanRetryPolicy`); revoked
grants and permission failures are not retried. A newer trigger cancels a pending retry.

### Settings folder status

`MusicFolderRow` shows each folder's `MusicFolderStatus`: unavailable storage offers
**Retry** (`RetryMusicFolder` → one rescan, outcome in a snackbar) and a lost grant offers
**Select again** (`SelectMusicFolderAgain` → the system chooser; re-picking the same folder
replaces the stale entry). **Remove** stays available for every folder.

Onboarding maps `LibraryResourceError` to a dialog titled `Error: <code>` with localized
recovery instructions, never a raw exception message. `LibraryErrorDialog` offers Retry
only when the mapped error has a recoverable retry action, and Report bug opens a prefilled
email through `ReportBugUseCase`. Preparation disables duplicate submissions; failures
remain in the same dialog, and opening a composer is never reported as successful delivery.
Folder-grant failures remain in `RequiresMusicFolder.errorMessage`; scan failures enter
`IndexingFailed` and do not reset to a generic folder-required prompt. Dismissing the dialog
or cancelling the chooser preserves that recovery screen.

`AppNavigator` also defers composing the player overlay (`PlayerViewModel` flow
collection + `BlurredBackground` GPU layer) until two frames after launch, then keeps it
pre-warmed off-screen for the jank-free slide-in — an early `ACTION_VIEW` open forces it
in immediately.

---

## Performance & motion

- Stable, immutable `UiModel`s; pass `viewModel::onEvent` (a stable method ref).
- `LazyColumn`/`LazyVerticalGrid` **only for dynamic/large lists**, always with a
  stable `key`. **Fixed layouts** (player, settings, placeholders) use
  `Column + verticalScroll(rememberScrollState())`.
- Use `derivedStateOf`/`remember` to avoid needless recomposition; collect effects in a
  `LaunchedEffect` over `viewModel.uiEffect`.
- Animate via the central `MotionTokens` in `presentation/theme/Motion.kt` — no ad-hoc
  duration constants. Theming tokens live in `theme/` (`Color`, `Dimens`, `Shape`,
  `Type`); use them instead of magic values.
- Add light+dark `@Preview`s for UI-heavy reusable components with realistic sample
  data; previews are optional for wiring-only changes.

---

## Lyrics & player components

The player has a rich component set (`screen/player/components/`): artwork, blurred
background, seek bar (+ `SeekBarStateResolver`), playback controls, queue dialog,
telemetry dialog (`telemetrydialog/`), and a full **lyrics sheet** (synced + plain,
driven by `LyricsState` and the `Lyrics`/`LyricLine` domain models). Keep new player UI
in this folder and stateless.

The player currently exposes no explicit release-DAC or exit-application UI effects.

The telemetry sheet sizes its content against a 411.43 dp reference width.
`TelemetryViewport` compensates for display zoom down to 80% scale, preserving
the system font scale, insets and 48 dp minimum touch targets. Keep the override
local to the sheet. Test at 360 and 384 dp as well as the reference width.

The telemetry sheet captures only the artwork and fallback gradient in a dedicated
backdrop. The format summary and DSD playback panel share the refracting `TelemetrySection`.
The DSD badges use `glassCapsule` without additional backdrop captures; the same sheen
fades into the navigation droplet lens on press. The player's audio-format chip
(`AudioInfoRow`) is instead a `LiquidGlassButton` sampling the player card (press swell +
glow), by design.
The summary’s cached ribbon is decorative
and never samples playback. The connected stages use local `ic_signal_*` vector
drawables. Keep the last app-owned PCM stage labelled **Engine Output**.
The gold seal and teal connector require both `DIRECT_BIT_PERFECT` and an
`ACTIVE` collector verdict. USB bypass alone cannot confirm unchanged samples
when software volume or DSP intervenes. Keep the individual flags under
**Technical details**. Bluetooth always shows **System managed**, the device and
the app-output disclaimer without expandable routing diagnostics. Never infer
the codec's final sample rate or bit depth. Keep the DSD source rate separate
from the DoP carrier and converted PCM output.
