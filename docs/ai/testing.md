# Testing & Verification

> Part of the Audiophile AI guide. Start at [`/AGENTS.md`](../../AGENTS.md).

Stack: JUnit 4, MockK, Turbine (Flow), Compose UI Test, `kotlinx-coroutines-test`.
`MainDispatcherRule` (in `src/test/`) swaps the main dispatcher for `runTest`.

---

## What to test

Real, committed tests already cover representative logic — follow their style:
- **ViewModels**: `LibraryViewModelTest`, `OnboardingViewModelTest`,
  `SettingsViewModelTest`.
- **Use cases / repositories**: `PlaybackRepositoryImplTest`.
- **Quality check**: `QualityClassifierTest`, `AlbumQualityAggregatorTest`,
  `QualityEligibilityTest`, `QualityUseCasesTest` (Domain); `SpectrogramFileCacheTest`,
  `QualityReportMapperTest`, `QualityAnalysisCoordinatorTest`, `QualityRepositoryImplTest`,
  `Migration17To18Test` (Data); `QualityCheckViewModelTest`; androidTest
  `QualityAnalyzerInstrumentedTest` and `QualityCheckSheetTest`.
- **Pure logic**: `TrackArtistParserTest`, `SeekBarStateResolverTest`,
  `PlayerSignalLineFormatterTest`, `PlayerOutputRouteTest`, `PlayerTimeFormatterTest`,
  `TelemetryDialogMappersTest` (audio-details output verdict, hero format row and spec line,
  hero sentence choice and the gold/teal/lavender colour rule),
  `MediaStoreColumnsTest` (folder-scoped scan query), `MusicFolderRegistryTest` (grant
  take/verify/release, commit failures, selection snapshot, signature),
  `MusicFolderScopeResolverTest` (opaque vs verified MediaStore coordinates),
  `DocumentTreeQueriesTest` (incomplete listings), `MediaIndexRepositoryImplTest` (when a scan
  may replace the catalogue, transaction, stale selection, monotonic progress, SAF-mode
  success when MediaStore fails, all reads failed),
  `SafTreeWalkerTest` (single walk: null/loading cursors, provider exceptions, missing optional
  columns, generic MIME types, cycles, depth limit, cancellation, cursors closed),
  `SafDocumentClassifierTest`, `DocumentAudioFileFactoryTest` (29 999 / 30 000 / 30 001 ms),
  `HybridAudioScannerTest` (no permission, unmapped folders, partial/stale/ambiguous rows,
  MediaStore failure, tag reuse), `TrackIdentityReconcilerTest` (MediaStore ↔ SAF identity,
  collisions, same path on two cards, DSD IDs, stable dates), `Migration13To14Test` … `Migration16To17Test`
  (instrumented: `RecentSearchDaoTest`, `ArtistImageCacheMigrationTest` let Room validate the schema),
  `DspInfoBodyParserTest`, `SueProfileResolverTest`.
- **SAF fakes**: there is no Robolectric. Mock `DocumentsContract` with `mockkStatic` and back
  `Cursor` with a MockK answer over a row list (see `SafTreeWalkerTest.cursorOf`); inside an
  `every {}` block call `this@mockk.isNull(...)`, because MockK's own `isNull()` matcher
  shadows `Cursor.isNull`. `CancellationSignal` constructs on the unit-test classpath, so stub
  the six-argument `ContentResolver.query` for the walker.
- **Compose UI (instrumented, `src/androidTest/`)**: `AudioTelemetryDialogTest` drives the
  real audio-details sheet (bit-perfect verdict, Technical details disclosure, DoP vs
  converted DSD, Bluetooth) and opens it from `PlayerSignalLine` through
  `PlayerTelemetrySheetHost`. Find the signal line by content description with
  `substring = true`: its description is "Audio quality details" plus the visible format.
  Compile it with `:app:compileDebugAndroidTestKotlin`; running it needs a device.
  `AudioTelemetryScreenshotTest` renders the sheet's USB, Bluetooth, native DSD and resampled
  states and saves PNGs to the app's external `telemetry-shots/` dir for comparison with
  `docs/design/audio-details-editorial/`. It has no assertions and is skipped unless run with
  `-Pandroid.testInstrumentationRunnerArguments.telemetryScreenshots=true` (or
  `am instrument -e telemetryScreenshots true`); repeat at 360/390/411 dp with `wm size`/`wm density`.
  `VolumePillGeometryTest` compares the volume pill with `assets/volume-editorial/geometry.json` at
  five simulated widths and at font scale 1.3 (no `wm size` needed). `VolumePillScreenshotTest`
  captures its states into `volume-shots` and is skipped unless run with
  `-Pandroid.testInstrumentationRunnerArguments.volumeScreenshots=true`.
- **Playback/engine units**: `AudioTelemetryCollectorTest`, `AudioEngineManagerTest`,
  `HiResRemasterSettingsCoordinatorTest`, `StandardEngineTelemetryMapperTest`,
  `EqualizerSettingsCoordinatorTest`, `EqStageTest`, `BitPerfectPcmChainTest`, `EqAudioProcessorTest`,
  `UsbAudioSinkFactoryTest`.

Priorities for new code:
1. Unit-test new use cases and ViewModel `handleEvent` logic first.
2. Unit-test pure resolvers/parsers/mappers/codecs (cheap, high value — this is where
   audio-format and telemetry logic should be made testable).
3. Add Compose UI tests for interaction-heavy components when warranted.
4. ✅ Ship new non-trivial logic **with** tests — don't extend the placeholder-only
   baseline (`ExampleUnitTest`).

The native CTest suite below covers USB primitives and adaptive restoration.
The restoration test uses synthetic PCM to check buffer partitioning, spectral
response, gain limits, quiet passages and reset. Verify the complete filter graph
on Android and direct transport on real USB-DAC hardware.

---

## Conventions

Backtick test names, Arrange/Act/Assert, MockK for collaborators, Turbine for flows.

```kotlin
@Test
fun `given queue has next item when skip next invoked then repository advances`() = runTest {
    coEvery { playbackRepository.skipNext() } returns Resource.Success(Unit)

    val result = skipNextUseCase()

    assertTrue(result is Resource.Success)
}

@Test
fun `given playback updates when observed then ui model emits new snapshot`() = runTest {
    viewModel.uiState.test {
        assertEquals(UIStatus.IDLE, awaitItem().status)
        assertNotNull(awaitItem().data?.playbackState)
    }
}
```

---

## Build & verify commands (Windows / PowerShell)

```powershell
# Fast correctness loop
.\gradlew.bat :app:compileDebugKotlin

# Unit tests (all / focused)
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:testDebugUnitTest --tests "*SettingsViewModelTest"

# Full debug build (runs the native CMake build too — slower)
.\gradlew.bat :app:assembleDebug
```

Prefer `compileDebugKotlin` + a targeted `--tests` run while iterating. The native
build is slow; only run a full assemble when the change touches native code or you
need an APK.

Debug builds install as `com.androidexpert35.audiophilemusicplayer.debug` ("Audiophile Debug"),
next to the release app and with separate data. Class names keep the original package, so launch with
`adb shell am start -n com.androidexpert35.audiophilemusicplayer.debug/com.androidexpert35.audiophilemusicplayer.presentation.activity.MainActivity`.

## Editorial menu geometry

With the `Medium_Phone_API_37.0` emulator running, execute the reference-frame suite:

```powershell
$env:ANDROID_SERIAL = "emulator-5554"
.\gradlew.bat :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuGeometryTest' --console=plain -q
```

The test reads the bundled `menus-editorial/geometry.json` asset and simulates widths of
360, 384, 390, 411 and 432 dp. The reference is always 390 dp. It also checks enlarged fonts
in Italian and English. The verified-element suite runs by default. To run the exhaustive visual
comparison, add `'-Pandroid.testInstrumentationRunnerArguments.editorialFullGeometry=true'` to the
command. The exhaustive audit also reports the remaining reference differences. Test the actual modal windows separately, including anchor placement,
Back, scrim tap, sheet drag, keyboard and list reorder. Restore emulator display overrides
after collecting captures.

## Direct USB regression checks

Run the host suite with CMake and a C++17 toolchain. On Windows without a
sanitizer runtime add `-DAUDIPHILE_ENABLE_SANITIZERS=OFF` when configuring.

```powershell
cmake -S app/src/main/cpp/tests -B app/build/usb-host-tests
cmake --build app/build/usb-host-tests --config Debug
ctest --test-dir app/build/usb-host-tests -C Debug --output-on-failure
```

The suite includes `quality_analyzer_test` (quality check DSP: bandwidth, steepness, holes,
padded bits, DR, silence, unknown duration, multichannel chunking). Without a host compiler,
cross-compile the same `tests/` project with the NDK toolchain for `x86_64` and run it on the
emulator with `LD_PRELOAD=libclang_rt.asan-x86_64-android.so` (UBSan vptr reports inside
libc++ `<locale>`/`<ios>` are an NDK artifact).

Quality check, instrumented (needs the full FFmpeg build and a device or emulator); it writes
synthetic WAVs into `cacheDir`, asserts the four verdicts and logs the time for a 5-minute
96 kHz/24-bit file under tag `QualityAnalyzerPerf`:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.androidexpert35.audiophilemusicplayer.data.quality.QualityAnalyzerInstrumentedTest,com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.QualityCheckSheetTest"
```

For a physical comparison, keep the same phone, DAC, cable, file, gain and
power settings across builds. Confirm that the selected route is direct USB.
Repeat the following on the baseline and the candidate.

1. Play 44.1 kHz PCM for ten minutes, alternating foreground, rapid app
   switches and screen-off playback. Repeat at 48 kHz and the highest supported
   rate. Include explicit-feedback and synchronous DACs where available.
2. Exercise a track shorter than 64 ms, seeking near EOF, volume changes,
   pause/resume, unplug during playback and immediate reconnect. Repeat with
   enhanced PCM, DoP and Native DSD where supported. Check transitions for
   missing tails, replayed audio, clicks and a stuck USB claim.
3. In debug builds, mark a glitch from the media notification. Wait at least
   six seconds before preparing the bug report. The marker is in memory and
   a new marker replaces it. If the device hides the action, prepare a report
   immediately from the latest session.
4. Inspect the 100 ms rows immediately before the mark. Compare deltas of
   cumulative counters. A rise in `silence_bytes` during steady playback points
   to an empty producer ring. A large `max_gap_us` with a healthy ring suggests
   delayed completions. Compare against the nominal 64,000 µs queue and trace
   `usb_ev` scheduling in Perfetto to distinguish CPU delays from bus delays.
   Check `packet_errors`, `submit_errors`, and `min_active_slots` separately.
   A missing or rejected clock update alone does not establish an audible gap.

For end-to-end verification, correlate the marker with an independent DAC
output recording. Host timing alone cannot establish sample continuity at the DAC.

## GitHub Actions

- Android CI runs JVM tests on pushes to `develop` and same-repository pull
  requests into `develop` or `main`. Forks lack the private CoreUI credentials.
- Run **Release** manually on a trusted branch to test signing. Download
  `signed-release` from Actions within seven days. Manual runs never publish.
- A push to `main`, including a merged PR, publishes the APK and AAB only
  after tests and signature checks pass. RC builds are GitHub prereleases.
  The run number distinguishes tags. Bump the Gradle version before distribution
  when a higher Android versionCode is required.

CoreUI uses repository secrets `GPR_USER` and `GPR_TOKEN`. Signing uses
`RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` and the
base64-encoded keystore in `RELEASE_KEYSTORE_BASE64` or the existing
`RELEASE_STORE_FILE` secret. The workflow checks the certificate against the
1.1.2 APK before building. Locally, `RELEASE_STORE_FILE` in `local.properties`
is a filesystem path. Debug builds need no release credentials.
