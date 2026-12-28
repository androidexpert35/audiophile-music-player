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

## Layout scale

Every screen, sheet and custom dialog uses the shared `AppViewport` with the single
390 dp reference width. `appLayoutScale` applies width / 390, clamped to 0.8–1.15.
Keep system font scale by default; the shell and the fixed album/artist artboards opt
out. The viewport converts shell clearance from system dp once and preserves the
48 system dp minimum target. Insets and gesture measurements remain in pixels.
A child window inherits the scale from its surface rather than measuring its narrower
dialog bounds. `RestoreViewportDensity` restores the same scale inside Android's separate window owner without introducing another layout frame. The remaining `AppDropdownMenu` uses it for the generic output menu. Editorial windows apply `AppViewport` once inside their own window. System-sized gesture thresholds use `currentSystemDensity()`; the viewport also preserves the physical minimum pointer hit target.

## Shared shell & chrome (`presentation/screen/common/`)

- `AppShell` is the global floating container hosting the **mini-player** + **bottom
  navigation**; it wraps the nav host. Reuse `MiniPlayerBar`, `AppBottomNavBar`,
  `AppTopBar`, `ShellBottomPanel`, `AudioOutputControl`, `UsbVolumeOverlay`,
  `FeaturePlaceholderScreen` — don't recreate chrome per screen.
- Respect `LocalShellBottomPadding` so content clears the floating panel.
- Tapping the tab that is already open does not navigate: `AppShellViewModel` emits
  `AppShellUiEffect.DestinationReselected` and `AppShell` republishes it through
  `LocalShellReselections` (a `Flow<BottomNavDestination>`); a tab's root screen filters
  for its own destination (Search uses it to open the keyboard).
- The Editorial panel uses a translucent 30 dp frosted surface, a 60 dp mini-player row
  and a 56 dp icon-only tab row, all measured by `ShellEditorialTokens`. The mini-player
  shows indexed quality text and compact format details. The teal play/pause button and
  next button preserve the throttled transport actions. The selected tab has an animated
  94 × 50 dp droplet.
- `AppShell` captures content and the bottom gradient together. The panel samples that
  backdrop as a sibling, avoiding recursive sampling. The fade is full-width and omitted
  on album/artist overview; the panel itself is centered and capped at 448.5 system dp.
- `UsbVolumeOverlay` is a 370 × 64 dp pill (`VolumeOverlayTokens`) drawn at the 390 dp reference
  without system font scale, with `EditorialRoboto` and fixed colours in both themes. It shows dB
  only for USB; the system output has no guaranteed gain curve. Its shadow room sits inside the
  animation and must stay transparent to touches.
- `EditorialSliderParts` holds the slim thumb, track and layout box shared by the player `SeekBar`
  and the volume pill; each caller passes its own sizes.
- `ThrottledClick` guards rapid transport taps; use it instead of ad-hoc debouncing.
- `TrackOptionsMenu` owns the floating Editorial track/album options panel, with a source
  header, optional in-place like, play-next, queue and playlist actions, and destination rows.
  `TrackReorderState` owns the leading-handle
  drag gesture shared by playlist editing and the active queue editor.
- The favorites collection uses the normal playlist row, navigation, detail, playback, and editing
  pipeline, but is excluded from the add-to-playlist picker because likes are changed through heart
  actions. `PlaylistArtwork` is the shared preview boundary: standard playlists render a cover
  mosaic, while `PlaylistKind.FAVORITES` renders the reserved gradient heart.

The Library text tabs (`EditorialTabRow`) are driven by `LibraryContentType` and the persisted
Library Sections settings. `OVERVIEW` ("Panoramica") is pinned first, always visible and the default
selection; it is not a configurable section (`LibraryContentType.orderableEntries` excludes it, and
the settings screens use that list). Genres, Years, and Composers are metadata facets derived from the local indexed tracks;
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

### Editorial menus, panels and sheets

- `EditorialPanelSheet` hosts compact floating options and playlist/queue confirmations.
- `EditorialPopover` anchors sort and player destination menus to screen-space trigger bounds.
- `EditorialContentSheet` hosts the playlist picker, playback queue, DSP explanation and quality-check sheets with
  the shared `EditorialArtworkWash`. It applies no top-inset padding (Material consumes that inset
  by the sheet's offset, so a tall sheet would change height and jump while dragged) and caps its
  height below the raw top inset instead.
- Panels and popovers share the bottom panel's glass through `frostedSurface`. Because each menu is
  its own window, `AppNavigator` provides `LocalEditorialBackdrop`: `editorialBackdropSource` captures
  the app (and any open `EditorialContentSheet`) only while a menu is sampling it, in screen space.
  Without that local (previews, isolated frames) the surface is opaque.
- Menu frames set `LocalContentColor`; never rely on the content colour of the page underneath.
- `EditorialPopover` disables the platform dialog animation. The caller owns its `progress`; the
  trigger copy in the popover window renders from it and equals the page's trigger at 0, so it
  never jumps.

Measure each one on the 390 dp reference artboard with `AppViewport` once inside the modal
window. Keep physical insets and pointer targets in system units, preserve system font scale, and
use bundled `EditorialRoboto` / `EditorialRobotoMono` with `EditorialMenuTokens`.
Keep the content frame independent of the window so `EditorialMenuGeometryTest` can verify
measured dimensions at 360, 384, 390, 411 and 432 dp. Animate dismissal before dispatching
the accepted action. The ViewModels retain pending playlist sources and serialize playlist writes.
Generic error dialogs remain in the base screen; the out-of-scope output menu still uses `AppDropdownMenu`.

### Quality check sheet (`screen/quality/`, `viewmodel/quality/`)

- "Verifica qualità" is the last row of the song ⋮ and album ⋯ menus (`TrackOptionsMenu`, album
  callers pass `albumTracks`) and of the player ⋯ popover. The row is **hidden**, never disabled,
  for DSD, lossy and unknown tracks and for albums without a verifiable track.
- `QualityCheckSheetHost` gets `QualityCheckViewModel` with `hiltViewModel(key = "quality-check")`
  and shows `QualityTrackSheetContent` / `QualityAlbumSheetContent` in an `EditorialContentSheet`
  (its `AppViewport` is the only one). Opening the sheet starts the analysis; closing it does not
  cancel. Content composables are stateless and take the UI model.
- Menu rows read a per-row, read-only projection (`observeRowState(track)`,
  `observeAlbumRowState(tracks)`) keyed on the row's own `Track`, so a row never shows another
  target's state. This is the one deliberate exception to "state only through `uiState`".
- Copy: "probabile", never "falso"; while `QualityConfidencePolicy.SHOW_PERCENT` is false the
  confidence is a level word (Alta / Media / Bassa), never a percent. Colour never speaks alone.

### Library "Editorial" layout

Reference: Claude Design artboards `project/Editorial.dc.html` (Panoramica) and
`project/EditorialBrani.dc.html` (Brani), described in
`docs/design/library-editorial/IMPLEMENTATION_PROMPT.md`. Every measurement lives in
`LibraryEditorialTokens` (`screen/library/components/`), 1 CSS px = 1 dp / 1 sp.
`LibraryViewport` (used by `LibraryScreen` and `LibraryFacetTracksScreen`) scales the density by
`width / 390` (`appLayoutScale`, clamped to 0.8–1.15) so the Library fills the screen exactly as
on the artboard whatever the display size: Samsung/Oppo phones with a zoomed display (~360–384 dp)
look identical to the mockup, and a Pixel (~411 dp) gets the same proportions, slightly larger.
Font scale is kept, touch targets keep 48 system dp, the shell bottom padding is converted to the
scaled unit. The snackbar uses the original density, while dialogs inherit the shared viewport.

- **Masthead** `LibraryMasthead`: "Libreria" 40 sp ExtraBold with outlined 44 dp circle buttons
  Refresh (spins and disables while `isRefreshing`) and + (new playlist). No stats line.
- **Panoramica** `LibraryOverviewContent`, local data only (no recommendations, nothing online):
  `LibraryResumeHero` from `LibraryUiModel.resumeTrack` (first `recentlyPlayedTrackIds` entry still
  indexed; hidden with an empty history; play = `ResumeListening` inside `resumeQueue`, the album in
  disc/track order; legibility on any cover: a progressively masked, blurred copy of the artwork
  turns the lower half into frosted glass, an eased `AudiophileSurface` scrim and a text shadow sit
  over it, and a lit glass rim keeps the card's outline on the page — all values in
  `LibraryEditorialTokens.Hero*`), "Nuovi nella cartella" (`recentlyAddedAlbums`: albums by newest
  `Track.dateAdded`, `LibraryRecentAlbumCard`) and "Le tue playlist" (`EditorialPlaylistRow`, track
  count + `PlaylistUiModel.totalDurationMs`). The "see all" links hide when their tab is hidden.
- **Brani** `LibrarySongsListContent` + `LibrarySongsToolbar`: Riproduci / Casuale
  (`PlayAllTracks` / `ShuffleTracks`, queue = `visibleTracks`), the fixed Ordina (Sort) label
  (`LibrarySortMenuLabel`; its popover holds the current sort and list/grid switch) and the quality pills.
  `LibraryQualityFilter` is UDF state (`SetQualityFilter` → `LibraryUiModel.qualityFilter`), applied
  in `visibleTracks` on top of the facet filter, so rows, letter groups and the queue agree.
  `AudioFormat.toLibraryTrackQuality()` classifies DSD, Hi-Res (lossless above 16 bit or 48 kHz),
  Lossless and Lossy.
  Letter headers (`trackLetterGroups`) show only under the alphabetical sort, which uses
  `sortedByLibraryTitle()` — the same key as the groups, so groups are contiguous and the row
  order equals the queue order.
- **Row** `EditorialTrackRow` (62 dp): cover, title, "artista · album", `QualityBadge` (shared
  `PlayerQualityTag`: gold HI-RES, violet DSD64/128, 16 dp border-inclusive badge height) over a monospace spec from
  `LibraryTrackSpecFormatter` ("24/96 FLAC", "2,8 MHz", "MP3 320k" — lossy encoded bitrate cached during indexing;
  only the codec appears when the bitrate is unknown), and the ⋮ `TrackOptionsMenu` (which now also
  offers Like / Unlike). The playing row has an 8 % teal wash, a teal title and `EqualizerBars`
  (static when the animator duration scale is 0). Keep the per-row `derivedStateOf` over the
  playing-id provider and keep list items free of glass/blur.
- **Album / Artisti / Playlist / metadata** keep their content with the Editorial type scale and
  radii: flat rows (no card or elevation), `LibrarySortToggleRow` shares the same fixed Ordina (Sort) pill and popover.

`TrackArtworkCard` is the shared artwork-first track card for the three-column Songs grid. It resolves local or MediaStore album artwork, retains the music-note
fallback, and uses the existing HD badge for lossless tracks; do not create a parallel grid card.

### Search "Editorial" layout

Reference: `docs/design/search-editorial/` (idle, results and no-results mockups at 390 dp).
`SearchScreen` applies the 390 dp viewport once; `SearchPage` draws one `LazyColumn` inside it.

- The title and `SearchInputBar` (a `BasicTextField` pill) scroll with the content. The keyboard
  opens only on a tap, or when the Search tab is tapped again while open (the list returns
  to the top and the field takes the focus); the Search key, a finger drag and opening a result close it, the clear
  cross keeps the focus. A new query returns the list to the top.
- **Idle:** up to three recent items and the genre tiles. **Results:** artists, album covers,
  `EditorialTrackRow` without menu actions (no ⋮ is drawn). While the library loads only the
  title and the field are shown.
- `SearchCatalogue` indexes the library once, off the main thread: genre tiles, artist covers and
  ID lookups. Never compute them per keystroke. `SearchViewModel.patchModel` is the only way to
  update the state, so playback, photos, recents and the filter never drop each other's fields.
- MediaStore gives every album an artwork address even without artwork, so tiles and the artist
  mosaic receive **candidates** and move on when one fails (`ArtistAlbumArtwork.onUnavailable`).
- `GenreScrim` keeps the 60/45/0 % scrim of the design and strengthens it only under the name on
  light covers, up to 4.5:1.
- `ArtistAlbumMosaic` is shared with the Artist hero; `SectionHeader` takes an optional count.

### Album overview "Editorial" layout

Reference: `docs/design/album-editorial/album-mockup.html` and its implementation prompt.
The album uses the 390 dp `LibraryViewport` with a fixed reference font scale to keep the
same composition across manufacturer display zoom settings. Roboto and Roboto Mono are
bundled with their OFL licenses for consistent album typography. The shell bottom inset is
converted to the scaled unit. The cover wash extends behind the transparent system status bar;
only the foreground list and navigation controls are inset.

- `AlbumEditorialHero` centers the 240 dp artwork, album title and tappable artist.
  `AlbumEditorialBackground` draws a cover-colour wash, while `AlbumEditorialTopBar` keeps
  Back and album overflow actions accessible and reveals the title on scroll.
- `AlbumEditorialSignalLine` reuses `LibraryTrackSpecFormatter` and `QualityBadge`, including
  mixed-quality counts and separate resolutions within a quality class; `AlbumEditorialActions` uses the shared playback pills.
- `AlbumEditorialTrackRow` uses disc headers only on multi-disc albums, 58 dp rows,
  selective file specs, a per-row derived playing state, and shared reduced-motion-aware
  equaliser bars and track overflow menus.
- `AlbumEditorialRelatedSection` reuses the 150 dp `LibraryRecentAlbumCard` with the release
  year. Other albums are matched by album artist from the existing indexed album and track
  queries and exposed in the immutable model; the selected album is excluded and the
  section is hidden if there are no other playable albums.

### Artist overview "Editorial" layout

Reference: `docs/design/artist-editorial/artist-mockup.html`. The artist uses the
390 dp `LibraryViewport` (the same width scaling as the album, with fixed reference font
scale and bundled Roboto). The hero is full bleed inside the reference frame; wide windows
center the frame at a maximum of 448.5 system dp. Status-bar pixels are converted using the
scaled density and the snackbar remains in the original density, outside the viewport.

- `ArtistDescriptionHeroSection` shows the 440 dp portrait with scrim and local album mosaic
  while the portrait is absent, unavailable or loading. Coil resolves covers at tile size. The
  title and back control choose their foreground using the minimum black/white contrast over
  the artwork scrims, independently of the app theme.
- `ArtistEditorialActions` emits existing play, shuffle and follow events. The action row uses
  44 dp visual pills and a 10 dp gap. Input hit areas expand independently of their visual geometry.
  Most-played songs reuse the ranked `EditorialTrackRow` and preserve personal listening history.
- `ArtistEditorialAlbumCarousel` reuses `EditorialAlbumCoverCard`: 150 dp releases with year
  and a consistent whole-album quality badge when available, 120 dp appearances with album artist.
  Both hide when empty and navigate to the corresponding album overview.

---

## Navigation

- ViewModels navigate **only** via `NavigationManager` (from `BaseViewModel`):
  `navigateToRoute`, `navigateUp`, `popBackStack`, `navigateAndClearBackstackTo`.
- CoreUI's `NavigationCommandBridge` turns `NavigationCommand`s into `NavController` calls. The
  app hosts its own `NavHost` in `AppNavigator` because `CoreUiNavigator` cannot customise page
  transitions; `AppNavigator` retains ownership of the app shell and persistent player layer.
- Routes and arguments are defined with CoreUI typed primitives in `AppRoutes`.
- ⚠️ **The player is an overlay, not a nav destination.** Library, Search, and
  `MainActivity` request it through `PlayerOverlayManager`; never synthesize a player
  route or mutate the navigation back stack.
- ❌ Never touch `NavController` from a ViewModel or call `navController.navigate()`
  from arbitrary composables.

### Motion system (`screen/common/motion/`)

One gesture moves one surface, and the direction says where the listener is going.

- **Pages** (`PageMotion`): going deeper slides in from the right over a dimmed, slightly
  shifted page and Back mirrors it, following the finger; tabs and onboarding fade; nothing
  moves while the player covers the pages. Register pages with `page(...)` in
  `AppNavigationGraph`, not CoreUI's `destination(...)`, or covers cannot travel to them.
- `PageNavHost` sets every transition of `NavHost`, including `predictivePop*`. Navigation 2.10
  gives the Back gesture its own transitions and shrinks the page when they are left out.
  `PageBackGestureTest` covers this; run it when Navigation or CoreUI is upgraded.
- **Layers above the pages** (player, and the equalizer opened from it): each has exactly one
  `OverlayMotionState.hidden`, written by the finger, predictive Back and the settle spring.
  ❌ Never add a second offset or animation to a layer. Read `hidden` only in draw/layout.
- **Album covers** (`AlbumCoverFlight`): a cover that opens an album uses
  `rememberAlbumCoverDeparture`; only the touched one becomes a shared element. The album hero
  is drawn before the album loads so the cover has a place to land.
- **Player cover** (`PlayerCoverFlight`): a transformed copy follows the player's position
  between the mini player and the full player; the two resting covers hide meanwhile.
- An overlay registers its Back handler only while open, so it wins over the page below.
  A page with its own `BackHandler` also disables it while `LocalPagesCovered` is true.
- An overlay with ViewModels of its own keeps them in `OverlayViewModels`, cleared on close.
- `app/src/main/baseline-prof.txt` precompiles the UI code, so the first opening of a page does not
  stutter. Measure smoothness on a release build: debug builds are slower by design.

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

The "Music and audio" permission is optional. The welcome screen asks for a music folder.
After the first successful pick, `OnboardingState.RequiresMusicFolder` renders the selected
folders and offers the optional permission under "Faster scanning". Denial changes nothing
else. Folders come from `ObserveMusicFoldersUseCase`; a successful pick never starts indexing
by itself, and a cancelled second pick keeps the folders already chosen.
`ContinueWithSelectedFolders` starts the scan. Folder selection and scan admission are
serialized by the ViewModel to avoid stale grant results overwriting indexing state.

The Editorial onboarding artboards live in `docs/design/onboarding-editorial/`.
`SettingsViewport` uses the shared `AppViewport` once at the root, retaining the system font
scale and reference width of 390 dp. `OnboardingUiModel.screenKind()` selects Checking,
Welcome, Folders, Scanning, Ready, ScanFailed or FolderFailed. The five-bar logo and waveform
are decorative Canvas art; the waveform's animated fill is read in the draw phase and remains
mounted across scanning, ready and scan failure. The selected folder card and permission offer
share a LazyColumn, while Continue is pinned above the navigation inset. Other screens
shrink their art area before scrolling copy, keeping recovery actions visible.
A failed scan with saved folders uses a compact layout (`OnboardingScanFolders`): the folders
are listed under the message, unreadable ones are marked from `MusicFolderStatus`, and each has
**Remove** (`RemoveFolderTapped`). Removal is immediate; the remaining folders are rescanned, or
the welcome step returns when none is left. Folders that lost their access still count as
listed: scanning them ends on this screen again, which marks them, instead of on a Continue
button that cannot proceed. Settings cannot be reached until a scan succeeds, so
this is the only way out when a folder is gone for good.
The Ready state remains visible for 1,200 ms after a successful scan; cached-library
navigation stays on Checking and occurs immediately.

### Library refresh errors

`LibraryViewModel` never shows a modal for a background scan. A manual refresh failure is
shown once as `LibraryUiEffect.ScanError` (snackbar); any failure keeps the last committed
catalogue and sets `LibraryUiModel.catalogueStaleMessage`, a non-modal banner cleared by the
next successful scan. `isRefreshing` is cleared in `finally`. Background scans that report
`STORAGE_UNAVAILABLE` are retried after 1, 2 and 4 s (`LibraryScanRetryPolicy`); revoked
grants and permission failures are not retried. A newer trigger cancels a pending retry.

### Settings "Editorial" layout

Reference: `docs/design/settings-editorial/` (`settings-mockup.html`, `audio-engine-mockup.html`,
`IMPLEMENTATION_PROMPT.md`). Settings-only measurements live in `SettingsEditorialTokens`
(`screen/settings/components/`); page inset, masthead, section titles and hairline reuse
`LibraryEditorialTokens` and `SectionHeader`.

- **Shared blocks** (`screen/settings/components/`): `SettingsGroup` (21 sp `h2`, optional caption,
  body in one 20 dp `settingsCardSurface` or bare with `contained = false`), `SettingsRow` (min 64 dp,
  36 dp `SettingsTileTint` tile, live subtitle, chevron), `SettingsToggleCard` (title + `SettingsSwitch`,
  description, teal 28 % border and `SettingsStatusPill`s while on, optional "Come funziona" link),
  `SettingsPageHeader` (44 dp glass Back button + 30 sp title) inside `SettingsSubPage`, the frame of
  every sub-page. Line icons come from `SettingsLineIcons` (mockup SVG paths via `addPathNodes`).
- **Root** `SettingsScreen`: "Impostazioni" masthead, then the groups Audio, Libreria,
  Riproduzione, App (the App group adds the source-code and donation rows, opening `SettingsLinks`).
  No audio-path summary card: the engine toggle lives only in "Motore audio e DSP", and
  `SettingsViewModel` only observes state for the row subtitles.
- **Viewport**: the root and every `SettingsSubPage` sit in `SettingsViewport`, which scales the
  density by `appLayoutScale` (width / 390 dp, clamped to 0.8–1.15), the same scale used by
  the album and artist overview. Samsung / Oppo default display sizes therefore get the same proportions as the
  Editorial mockups; the user's font scale and pixel insets are kept and
  `LocalShellBottomPadding` is converted to the scaled dp.
- **Motore audio e DSP**: Riproduzione (Modalità audiofilo) and Effetti audio (SUE, Hi-Res
  Remaster) as `SettingsToggleCard`s with the same events as before. Switch tracks occupy
  52 × 32 Editorial dp and descriptions start 6 dp below that row, with the input hit area
  expanded independently of the visible track. SUE keeps every description
  state and shows codec / profile / failure pills; Hi-Res Remaster shows a pill while
  `SueStatus.isHiResRemasterActive`. `DspInfoDialog` opens from each effect card's link. The
  mockup's SoX VHQ toggle is not shown: no SoX preference or use case exists.
- **Other sub-pages** (USB e DAC, Cartelle, Sezioni, Comportamento riproduzione, Informazioni) keep
  their content and behaviour in `SettingsSubPage` (Informazioni: intro + bug report only, the links
  are not duplicated); every settings sub-page ViewModel handles `NavigateBack`
  with `navigateUp()`.
- **Bottom bar**: `BottomNavDestination.iconRes` points at the line-icon drawables
  `ic_nav_library`, `ic_nav_search`, `ic_nav_settings` (24 dp, stroke 1.9, round caps), tinted by
  `AppBottomNavBar`.

### Equalizer screen (`screen/equalizer/`, `viewmodel/equalizer/`)

`settings_equalizer_screen` belongs to the Settings flow and is opened by `EqualizerEntryCard` in
Audio Engine & DSP. It is full screen: `AppNavigator` turns the shell chrome (mini player, tab bar)
off for this route, so the page applies the navigation bar inset itself.

- **The repository is the truth.** `EqualizerViewModel` renders it together with telemetry and holds
  only the selected band, the sheet and the undo history (one step per gesture, 40 steps, in memory).
  Selection follows `EqBand.id`; the numbers follow frequency and are recomputed on each change.
- **Screen logic lives outside Compose** in `Eq*` helpers (graph mapping, hit test, numbering,
  placement, value parsing, slider mapping, undo), all JVM tested. Response maths comes only from
  `EqResponse`.
- **Drag cost.** `EqualizerGraph` draws in separate `drawWithCache` layers, so the curve path is
  rebuilt only when bands, sample rate or size change; header and toolbar take primitive parameters
  and are skipped during a drag.
- **Exact fields** commit on Done or focus loss; `EqualizerContent` clears focus before dispatching
  any other event so that typed text is not lost.
- **Comparison** ends on any edit, on `ScreenClosed` / `onCleared`, and where the equalizer cannot
  act (DSD transport, unsupported DAC).
- **Import** passes the picked Uri as a string; `ReadTextDocumentUseCase` reads at most 64 KB plus
  one character off the main thread.
- **Manual preamp** covers −18…+6 dB. Leaving Auto is refused with a message when the automatic value
  is below that range, so switching mode never makes the music louder.
- **Sliders** use `EqualizerSlider`; fixed text columns go through `EqualizerTokens.textColumn`, which
  follows the user's font size.

### Settings folder status

`MusicFolderRow` shows each folder's `MusicFolderStatus`: unavailable storage offers
**Retry** (`RetryMusicFolder` → one rescan, outcome in a snackbar) and a lost grant offers
**Select again** (`SelectMusicFolderAgain` → the system chooser; re-picking the same folder
replaces the stale entry). **Remove** stays available for every folder.

Onboarding maps `LibraryResourceError` into `OnboardingFailure`, which retains the stable
support code, localized message and recoverability. Known failures render inline in the
folder or scan screen; unexpected exceptions keep CoreUI's standard dialog. A recoverable
folder failure retries the same pending folder ID, and a scan failure retries the saved
selection. If the chooser cannot open during scan recovery, code 1009 replaces the visible
failure while preserving the original scan retry option. Cancelling the chooser preserves
the recovery screen. Report bug opens a prefilled email through `ReportBugUseCase`; the
action stays visible, disables duplicate submissions and presents report preparation failures
inline. A new failure clears the previous report feedback.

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
- **Sheet motion.** The player overlay and every modal sheet (queue, lyrics, audio details)
  share one calm, no-bounce slide spring (`MotionTokens.PlayerSlideStiffness`).
  `PlayerBottomSheet` drives the player's single `OverlayMotionState` (see Motion system),
  keeps the finger's speed on release and dismisses only on a
  deliberate flick (`MotionTokens.SwipeDismissVelocityThreshold`) or a drag past
  `MotionTokens.SwipeDismissDistanceFraction` of the screen; a short drag settles back with
  `PlayerSnapBackStiffness`. Modal sheets use `SmoothModalBottomSheet`
  (`screen/common/components/`) instead of a bare `ModalBottomSheet`: it gives the sheet that
  spring through a sheet-only `MotionScheme` (its content keeps the app's motion) and stops
  the spring at 1 px, so a dismissed sheet stops blocking touches at once. It also clears the
  platform window dim that Material's sheet window inherits from the dialog theme (folding its
  amount into the scrim), because that dim outlived a swipe dismiss as a grey veil. Material
  consumes the top inset inside a sheet by its offset, so inset padding there shrinks while the
  sheet is dragged and the sheet jumps: sheets leave the top out of `contentWindowInsets` and use
  `belowTopInset` (cap the height) or `fixedTopInsetPadding` (content under the status bar), which
  read the raw inset in measure. Material3 1.5.0
  ignores `SheetState.velocityThreshold`, so modal sheets still dismiss on Material's own
  125 dp/s fling threshold. A sheet that wraps short content (the queue) passes
  `rememberSmoothSheetState(dismissDistance = MotionTokens.SwipeDismissShortSheetDistance)`,
  because Material measures the quarter-window threshold whatever the sheet's height. A
  close button inside a sheet calls `sheetState.hide()` before removing it, so it slides
  out like a swipe.
- Add light+dark `@Preview`s for UI-heavy reusable components with realistic sample
  data; previews are optional for wiring-only changes.

---

## Lyrics & player components

The player has a rich component set (`screen/player/components/`): artwork, blurred
background, seek bar (+ `SeekBarStateResolver`), playback controls, queue dialog,
telemetry dialog (`telemetrydialog/`), and a full **lyrics sheet** (synced + plain,
driven by `LyricsState` and the `Lyrics`/`LyricLine` domain models). Keep new player UI
in this folder and stateless.

### Now-playing layout (design "Variant B — senza card")

Reference: `docs/design/player-ui-redesign/variant-b-senza-card.html` (390 × 844 dp frame);
every measurement lives in `PlayerLayoutTokens`. Everything sits directly on
`BlurredBackground`, with no glass card. Top to bottom:

- `PlayerDragHandle`, then `PlayerHeader`: chevron (closes the sheet through
  `onDismissRequest`), "From the album" + album title (hidden when blank), and a "more"
  menu with Go to album (album cover) and Go to artist (one entry per artist when the
  credit names several, each with the artist photo from `PlayerViewModel.artistImagesFlow`,
  resolved through `GetArtistImageUseCase` and kept out of `PlayerUiModel`), Quality check
  (lossless PCM files only) and Equalizer (always there; its state comes from
  `PlayerViewModel.equalizerFlow`). Equalizer goes through `AppShellUiEvent.OpenEqualizerFromPlayer`:
  the shell shows `EqualizerScreen` as a layer above the player, which stays open underneath
  (`AppShellUiModel.isEqualizerOverPlayer`). From Settings the equalizer is an ordinary page.
- `PlayerArtworkCarousel` (swipe to skip, tap for the album). It is the only flexible
  element: a square that takes the leftover height, so short screens and large font
  scales shrink the artwork before any text or control. Spare height opens above the
  bottom row.
- `TrackInfoRow` (title marquee, artist, container-less like), `PlayerSignalLine`
  (shared gold Hi-Res and violet DSD badges, indexed file codec and bitrate for lossy
  sources, or bit depth and sample rate for lossless sources; uses
  `PlayerSignalLineFormatter` and opens the
  telemetry sheet), `SeekBar` (custom track/thumb on the M3 state-based `Slider`,
  elapsed and remaining time below), `PlaybackControls`.
- `PlayerUtilityRow`, pinned to the bottom: Lyrics, `PlayerOutputPill` (route from
  `PlayerOutputRoute`, status from `PlayerPathStatus`; opens the telemetry sheet) and
  Queue. It owns the queue and lyrics sheet state.

Small icon buttons (`PlayerIconButton`) are laid out as 48 dp touch boxes for the
design's 44 dp circles; insets are reduced by 2 dp so the glyphs sit where the design
puts them. Only `PlayerOutputPill` and `PlayerTelemetrySheetHost`
read `telemetryState.value`; only `SeekBar` and `LyricsSheet` read the position.

The player currently exposes no explicit release-DAC or exit-application UI effects
(`PlayerOutputMenu` exists but is not wired, so the header menu does not offer them).

### Audio details sheet (`telemetrydialog/`)

Reference: `docs/design/audio-details-editorial/` (USB bit-perfect, Bluetooth and DSD
mockups plus `IMPLEMENTATION_PROMPT.md`); `docs/design/audio-details-glass/` is superseded.
`PlayerTelemetrySheetHost` shows `AudioTelemetryDialog`, a full-height
`SmoothModalBottomSheet` opened from `PlayerSignalLine` and `PlayerOutputPill`.

#### Audio details Editorial layout

- **Flat Editorial, no glass.** The sheet uses the language of Library, Search, Album and
  Artist: `AudiophileBlack` surface with a 1 dp white-6 % outline and 28 dp top corners, a
  460 dp cover wash (`TelemetrySheetBackground` on the shared `EditorialArtworkWash`, also
  used by `AlbumEditorialBackground`) with a navy/warm blurred fallback while the cover is
  missing or loading, `EditorialRoboto` text and `EditorialRobotoMono` for technical values.
  Every measurement lives in `TelemetryEditorialTokens`; styles come from `telemetryTextStyle`.
- **One viewport, full height.** `TelemetrySheetContent` is measured once inside the shared
  390 dp `AppViewport` (system font scale kept); never nest a second scaled frame. The
  surface runs behind the navigation bar; only the scrolling column gets
  `navigationBarsPadding()` + 32 dp. The 44 dp close button keeps a 48 system dp hit area
  through the viewport's `ViewConfiguration`. Verify at 360, 390 and 411 dp — they must be
  uniform scalings of each other (`AudioTelemetryScreenshotTest`).
- **Order:** drag handle → "Audio details" header (no track name) → flat verdict hero
  (`TelemetryVerdictHero`: badge + verdict, 36 sp engine-output format row split by a
  hairline, mono spec line, one sentence) → "Signal path" (`SignalPathSection`, five stages
  on a 2 dp rail) → DSD rows (`DsdPlaybackInfoSection`, DSD streams only) → either the
  collapsed "Technical details" disclosure (`OutputDetailsSection` /
  `TelemetryDisclosure`) or, on Bluetooth, the lavender `BluetoothNote`.
- **Colour rule (decided with the user).** Gold (`HiResGold`) only for bit-perfect evidence:
  the gradient BIT-PERFECT badge, its verdict sentence and the "Bit-perfect · Active" row,
  and only when `outputVerdict` is `DIRECT_BIT_PERFECT`. Teal is the signal path: rail and
  output circle on a confirmed path, pass-through values (no DSP, native resampler) and
  "Direct path · Active". Lavender is Bluetooth. Every other verdict gets an outlined
  route badge and verdict in `outputAccentColor`, a neutral rail and output circle.
  `pathAccents`, `statusAppearance`, `isDspPassThrough` and `isResamplerPassThrough` hold
  these decisions as pure, unit-tested functions.
- **Hero sentence.** `heroSentenceRes` picks the dedicated copy for Bluetooth, bit-perfect
  PCM and bit-perfect native DSD; DoP, converted DSD and every other verdict reuse
  `standardOutputExplanation`, and the technical details then hide their own copy of it.
- The connected stages use local `ic_signal_*` vector drawables (also used by
  `PlayerOutputPill`). The rail spans each measured row, so wrapped device names never break
  it; with large fonts the value moves under the stage title.
- The gold seal and teal rail need both `DIRECT_BIT_PERFECT` and an `ACTIVE`
  collector verdict: USB bypass alone cannot confirm unchanged samples when software
  volume or DSP intervenes. Keep the DSD source rate separate from the DoP carrier and
  converted PCM output.
- The disclosure animates with `MotionTokens.DurationShort` and appears at once when the
  animator duration scale is 0.

The telemetry dialog calls the last app-owned PCM stage **Engine Output**. When the
active route is Bluetooth, the hero uses the lavender **System managed** state, shows the
engine output format only, and never guesses the codec's final sample rate or bit depth;
the Bluetooth output stage has no format value. Keep Bluetooth compact: no expandable
routing diagnostics, only the note recommending a USB DAC. For every non-Bluetooth route
the hero leads with one plain-language verdict (confirmed bit-perfect, direct,
Android-managed, or checking); individual direct-path and bit-perfect flags belong under
**Technical details** rather than in the hero.
