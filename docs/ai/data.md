# Data Layer — Persistence, Scanning, Remote, Settings

> Part of the Audiophile AI guide. Start at [`/AGENTS.md`](../../AGENTS.md).
> Playback-engine and native concerns are in [`playback.md`](playback.md) and
> [`native-audio.md`](native-audio.md).

The Data layer implements every domain repository interface and owns all framework
I/O. Framework/entity/DTO types **never** escape this layer — map to domain models at
the boundary.

---

## Repositories (`data/repository/`)

`*RepositoryImpl` classes implement domain contracts and are bound in
[`RepositoryModule`](../../app/src/main/java/com/androidexpert35/audiophilemusicplayer/di/RepositoryModule.kt)
via `@Binds`. Constructor injection only.

Conventions:
- ✅ Wrap all failures in `Resource.Error(ResourceError.*)` — never throw into callers.
- ✅ Use `runCatching { … }.fold(...)` / `getOrElse` for clean failure handling.
- ✅ Inject `@IoDispatcher` for blocking work; don't hardcode `Dispatchers.IO`.
- ✅ Map Room entities ↔ domain models with explicit mappers (`data/mapper/`).
- ❌ Don't expose DAOs, entities, `Cursor`, or `Retrofit` services to other layers.

Current impls: `MusicRepositoryImpl`, `MediaIndexRepositoryImpl`,
`PlaybackRepositoryImpl`, `PlaybackPersistenceRepositoryImpl`,
`AudioTelemetryRepositoryImpl`,
`RecentlyPlayedRepositoryImpl`, `RecentSearchRepositoryImpl`, `LyricsRepositoryImpl`, `RemoteImageRepositoryImpl`,
`SettingsRepositoryImpl`, `PlaylistRepositoryImpl`.

`PlaybackRepositoryImpl.releaseUsbAudio()` crosses the Media3 boundary through the
shared `RELEASE_USB_AUDIO` session command. `PlaybackController` awaits its
`SessionResult`; a successful domain result therefore means native output teardown
has completed, not merely that a pause IPC was queued.

`PlaylistRepositoryImpl` stores playlists as UTF-8 extended M3U files in the app-private
`files/playlists/` directory and implements both `PlaylistRepository` and
`LikedSongsRepository`. It reserves `favorites.m3u` for the liked-songs collection, keeps that
file synchronized with ordered Room liked rows, and serializes cross-store updates so individual
heart toggles, whole-album liked updates, and playlist-detail edits all mutate the same collection.
Regular M3U files remain the source of truth for their own membership and order. Use
`CreatePlaylistUseCase`, `AddTrackToPlaylistUseCase`, `AddTracksToPlaylistUseCase`,
`ReorderPlaylistTracksUseCase`, and `ReplacePlaylistTracksUseCase` instead of accessing these
files from presentation code.

`.m3u`/`.m3u8` files discovered inside the granted music folders (`PlaylistKind.IMPORTED`) are a
second, disk-backed source `PlaylistRepositoryImpl.observePlaylists()` merges in from
`ImportedPlaylistDao` — see [`M3uFileScanner`](#mediastore-scanning--indexing-datascanner) below.
Unlike the app-private collection, mutating an imported playlist writes straight back to its
original document via the SAF permission already granted on its parent tree (`ContentResolver
.openOutputStream(uri, "wt")` / `DocumentsContract.deleteDocument`), not to an app-private copy.

---

## Room persistence (`data/local/`)

`AudiophileDatabase` (file `audiophile_music.db`) is the local cache and the source of
truth for indexed library, session state, liked songs, playback history/counts, the items
opened from Search, and lyrics.

- **Entities** (`entity/`): `TrackEntity` (including source year, genre, and composer
  metadata), `AlbumEntity`, `ArtistEntity`,
  `LibraryIndexStateEntity`, `PlaybackStateEntity`, `LikedSongEntity`,
  `RecentlyPlayedEntity`, `RecentSearchEntity`, `LyricsCacheEntity`, `ImportedPlaylistEntity`,
  `ArtistImageCacheEntity`, `QualityReportEntity`.
- **DAOs** (`dao/`): `LibraryIndexDao`, `PlaybackStateDao`, `LikedSongDao`,
  `RecentlyPlayedDao`, `RecentSearchDao`, `LyricsCacheDao`, `ImportedPlaylistDao`,
  `ArtistImageCacheDao`, `QualityReportDao`. Provided in `AppModule`.
- **Converters** (`converter/`): `LongListTypeConverter` (queue ID lists),
  `StringListTypeConverter` (imported-playlist track URIs).

`recent_searches` holds what the listener **opened** from Search (never typed text): kind + item
key, where the key is the ID of an album or track and the **name** of an artist. `record` stores
and trims to 10 in one transaction with strictly increasing timestamps. Failures become values:
an empty history must never block search, navigation or playback.

`artist_image_cache` makes every Deezer artist-photo lookup a one-off for **any** name, including
featured artists with no library row (`artists.remoteImageUrl` only covers indexed artists). The
key is the trimmed, lowercased name. A found URL is kept for good (and copied onto the library row
when there is one); a definite "no exact match" is stored with `imageUrl = null` and retried after
7 days; a network failure or a body carrying a Deezer `error` (quota) stores nothing, and
Deezer's generic placeholder picture counts as "no photo". A photo already on a library row is
mirrored into the cache, and `replaceIndexedLibrary` seeds new artist rows from it, so a featured
artist who later gets a row keeps the photo. Every screen goes through `RemoteImageRepository`, so
all of them share this cache. Any future invalidation of artist URLs (as `MIGRATION_6_7` did) must
clear `artist_image_cache` too, or the old URLs come back from it.

### Migrations are mandatory
Current schema **version is 18** with explicit migrations `MIGRATION_1_2` …
`MIGRATION_17_18`, registered in both `AudiophileDatabase` and `AppModule`'s
`databaseBuilder`. When you change any entity:

1. Bump `@Database(version = N)`.
2. Add a `MIGRATION_(N-1)_N` with the exact `ALTER`/`CREATE` SQL.
3. Register it in `Room.databaseBuilder(...).addMigrations(...)`.
4. Document the change in the `AudiophileDatabase` KDoc "Schema history" block.

❌ Never rely on destructive/`fallbackToDestructiveMigration` — the user's cached
catalogue and playback session must survive upgrades. Migration 14 → 15 adds the
nullable encoded bitrate to tracks and clears only the index completion marker. The next
scan probes lossy metadata through the granted document URI and caches the result, including
when MediaStore supplies the other tags. Migration 17 → 18 creates `quality_reports`.

### Quality check (`data/quality/`, `quality_reports`)

- `quality_reports` holds one summary row per analysed track (verdict, score, features, evidence
  as `CODE:TONE:hz:bits` strings). No foreign key to `tracks`: a re-index must never
  cascade-delete reports. A row is **valid** only with the track's current `uri`,
  `fileSizeBytes`, `durationMs` and `QualityAnalyzerVersion.CURRENT`; invalid rows are ignored
  on read. Once per process, orphan rows and orphan picture files are deleted.
- `SpectrogramFileCache` stores one `<trackId>.aqs` (magic `AQS1`, Deflater payload) under
  `cacheDir/quality-spectrograms/`, written through a temp file and rename. **Cap 50 MB**: after
  each write the oldest files (by `lastModified`, touched on read) are deleted until it fits. A
  missing picture re-queues the track at most once per report per process; the row stays shown.
- `QualityAnalysisCoordinator` (`@Singleton`, `@ApplicationScope`) runs a deduplicated FIFO,
  one track at a time, on `@QualityAnalysisDispatcher` (`QualityAnalysisThread`, one thread at
  `THREAD_PRIORITY_BACKGROUND`). Sources come from `resolveUriToSource` (the only call into
  playback code). Cancel writes nothing for the interrupted track; failures continue the queue;
  closing the sheet does not cancel.

---

## User-granted music folders (`MusicFolderRegistry`)

Folder additions return `Resource<Unit>` with stable `LibraryResourceError` codes:
1001 unsupported location, 1002 durable permission denied, 1003 settings write failed,
1004 storage unavailable, 1005 scan I/O failure, 1006 scan permission denied,
1007 unclassified scan failure, 1008 unclassified folder failure, 1009 system folder picker
unavailable (launch threw `ActivityNotFoundException`/`SecurityException`; no retry, no relaunch
loop). Only 1003–1005 recommend
repeating the same operation. Do not replace these with exception-message strings.

`BugReportRepositoryImpl` prepares user-initiated email drafts to
`developer@antoniocirielli.it`, using private `bug_reports/` cache attachments exposed by
`BugReportFileProvider` with temporary read permission. It never sends email itself.
Attachments include app/device versions and bounded logcat output for the current process
and the `LibraryDiagnostics` tag only. That tag writes codes, exception classes and stack
locations, never exception messages, document URIs or track metadata. Logcat capture has a
two-second timeout and may be unavailable on OEM builds; the report remains usable without it.
No `READ_LOGS` or storage permission is added. Attachments expire on a later report preparation
after seven days so recent email drafts retain their attachment. Missing email apps and
preparation failures are returned as errors rather than silently dropped.

Reports also include `SessionDiagnostics`, a synchronized in-memory ring of the latest 200
handled errors from the current app process. Library diagnostics and the shared UI error
mapper feed it, so playback and other surfaced failures are included as well. It records
timestamps, types, stable codes and stack locations, never exception messages. It resets
on process restart, explicitly labels an empty session and counts omitted older entries.
It is not a complete capture of native or silently swallowed exceptions.

**The library scan is scoped to folders the user picks — never to the whole device.**
This is load-bearing for two separate reasons and must not be relaxed:

- A whole-volume scan pulls in every audio file on the device. In practice that means
  messenger voice notes and app sound effects listed as songs.
- `.dsf` / `.dff` are not audio media types to Android, so `READ_MEDIA_AUDIO` grants **no**
  access to them at all — a direct `File` walk of shared storage cannot even list them on
  `minSdk 33`. The persisted document-tree grant taken when the user adds a folder is the
  only way DSD files can be read, which is why DSD tracks appear exactly once a folder
  containing them has been added.

- `MusicFolderRegistry` (`data/repository/`) owns both halves of a grant: the tree URI in
  `SharedPreferences` (`SettingsPreferences.KEY_MUSIC_FOLDER_URIS`) and the matching
  `takePersistableUriPermission`. `add()` resolves the tree, takes the read grant only if it
  is not already held, checks that it really appears in `persistedUriPermissions` (a temporary
  picker grant is refused with 1002), probes the root listing off the main thread through
  `LibraryStorageEnvironment.probeTreeRoot()`, and only then saves. A grant taken by a failed
  attempt is released; a grant that existed before is never released by a failed retry.
  `commit() == false` restores the previous in-memory set and returns 1003, so a retry
  converges. `remove()` makes the new selection durable before releasing the grant. Grants the
  registry did not take are never cleaned up by it.
- Overlapping grants are collapsed only when containment is provable
  (`MusicFolderScope.covers`): same provider and tree document ID, or verified MediaStore
  coordinates on the same volume with a slash-terminated path prefix. Prefixes of opaque
  document IDs are never compared; unrelated-looking opaque grants are both kept.
- `MusicFolderScopeResolver` turns a tree URI into a `MusicFolderScope`. The tree URI and its
  `(providerAuthority, treeDocumentId)` identity are always present. The optional
  `MediaStoreLocation(volumeName, relativePath)` is set **only** for the AOSP external-storage
  provider (`com.android.externalstorage.documents`) when the `volume:path` document ID names an
  attached, mounted volume whose MediaStore name comes from `StorageVolume`. Any other provider
  (vendor DAP storage, file managers, cloud shortcuts) is opaque: no ID splitting, no
  `external_primary` fallback, label from the provider's display name or a localised "Other
  location". 1001 now means only "not a document tree" — an opaque ID alone is not unsupported.
- `MusicFolderRegistry.readSelection()` returns a `MusicFolderSelection` snapshot: every stored
  folder with a `MusicFolderEntryStatus` (`AVAILABLE`, `STORAGE_UNAVAILABLE`, `GRANT_LOST`,
  `UNRESOLVABLE`), an in-process generation, and the signature. An unreadable selection is a
  `Resource.Error` (1007), never an empty selection.
- `MusicFolderRepositoryImpl` adapts the registry to the Domain contract
  (`MusicFolderRepository` → `MusicFolder`), used by `ObserveMusicFoldersUseCase`,
  `HasMusicFoldersUseCase`, `AddMusicFolderUseCase`, `RemoveMusicFolderUseCase`.
  `observeMusicFolders()` maps `MusicFolderRegistry.observeEntries()` (preference changes merged
  with volume mount events) so every folder carries a `MusicFolderStatus`: `GRANT_LOST` and
  `UNRESOLVABLE` surface as `NEEDS_REAUTHORIZATION`, unmounted storage as `STORAGE_UNAVAILABLE`.
- Re-selecting a folder whose grant was lost replaces the stale entry: `add()` supersedes any
  stored URI with the same provider authority + tree document ID, so it never appears twice.
- Both the onboarding folder step and the Settings **Music folders** card add and remove
  folders through those use cases; neither is the sole entry point.
- Schema-11 upgrades deliberately retire every previously stored folder URI and release its
  persisted read grant once. This forces the user through the folder picker again under the
  folder-scoped indexing contract; fresh installs record the same selection version with no
  legacy grants to remove.

### When a scan may replace the catalogue
`MediaIndexRepositoryImpl` works from one `MusicFolderSelection` snapshot per pass and decides:

| Situation | Outcome |
|---|---|
| Nothing on record (user removed the last folder) | Commit an empty catalogue and empty imported playlists; files are untouched |
| Any folder `STORAGE_UNAVAILABLE` | 1004, catalogue kept |
| Some folders `GRANT_LOST` / `UNRESOLVABLE`, at least one `AVAILABLE` | Lost folders are skipped and the catalogue is rebuilt from the others; the lost ones stay on record as `NEEDS_REAUTHORIZATION`. One lost grant must never block the library: onboarding offers no way to remove it |
| Every folder `GRANT_LOST` / `UNRESOLVABLE` | 1006, catalogue kept |
| Selection unreadable | 1007, catalogue kept |
| A directory listing is `null`, `EXTRA_LOADING` or `EXTRA_ERROR`, lacks the ID/MIME columns, has an unidentifiable row, or nests deeper than 64 levels | 1005, catalogue kept |
| Every audio candidate failed to open and nothing else was found | 1005, catalogue kept |
| MediaStore query fails (no cursor, exception) while every folder was walked | **Success in SAF mode**; `mediaStore=FAILED_SAF_FALLBACK` and the exception class are recorded in `LibraryScanAttempt` |
| Selection changed before the commit | Result discarded, up to two fresh passes, then 1005 |

Directory listings go through `DocumentTreeQueries.queryChildren()`, which throws
`IncompleteDocumentListingException` instead of reading a failed listing as empty. Optional
provider columns (`COLUMN_SIZE`, `COLUMN_LAST_MODIFIED`) fall back to 0 instead of failing.
Single-file failures stay isolated. Scans are serialised by a mutex; the final validation runs
in `MusicFolderRegistry.runIfSelectionUnchanged()` — the same short critical section `add()` and
`remove()` use — and the writes run inside `LibraryTransactionRunner` (Room `withTransaction`),
so tracks, albums, artists, index state and imported playlists commit or roll back together.
100% progress is emitted once, after the commit; progress never moves backwards.

The folder grants alone are enough to build and play the library: the "Music and audio"
permission is optional and only lets the scan reuse MediaStore tags for folders with a verified
`MediaStoreLocation`. `MediaStoreScanner.queryAudioRows()` queries only those folders; with none
it returns an empty list without querying, and `MediaStoreColumns.trackSelectionForFolders()`
rejects an empty list. Opaque folders (vendor DAP providers, file managers) are indexed through
the SAF walk like any other.

### The index records the scope that built it
`LibraryIndexStateEntity.folderSignature` is built by `MusicFolderRegistry.signatureOf()` from
the sorted, length-prefixed `(providerAuthority, treeDocumentId)` identities of the folders
whose grant is held, prefixed with `v2`. It does not depend on locale, mount state, MediaStore
or insertion order, and the scan stamps the signature of its own snapshot. `isLibraryIndexed()`
returns `true` only when that signature still matches the current one, so a folder added,
removed or revoked while nothing was observing forces a rebuild on the next launch. Legacy
`volumeName:relativePath` signatures never match, which triggers one rebuild without asking the
user to pick folders again. An empty signature never matches, which retires whole-device
catalogues.

### Scan diagnostics
Every scan attempt records one `LibraryScanAttempt` line (`LibraryDiagnostics.recordScanAttempt`)
in `SessionDiagnostics` and logcat: phase reached, outcome code, exception class, audio
permission state, folder counts by status and provider category, mounted volumes, counts by
source, stale retries and duration. It never holds URIs, paths, document IDs, volume UUIDs,
folder names, tags, SQL arguments or exception messages.

❌ Never add a "scan everything" fallback when the folder list is empty, and never mark an
index complete without stamping its signature.

---

## Library scanning & indexing (`data/scanner/`)

One scan pass is: selection snapshot → **one** SAF walk → optional MediaStore rows → document
reads for what MediaStore did not describe → DSD parsing → identity reconciliation → playlist
resolution → guarded transactional commit.

- `SafTreeWalker` is the **single** traversal of the granted trees, shared by conventional
  audio, DSD and playlists (there is no second walk). It is iterative (explicit stack, depth
  limit 64), lists every directory through `DocumentTreeQueries.queryChildren()`, closes each
  cursor before opening the next, keys visited directories and files by provider authority +
  document ID (overlapping grants and provider cycles are visited once), never builds a URI
  above the granted root, checks cancellation per directory and per row and forwards it through
  a `CancellationSignal`. Size and mtime are optional; a provider that rejects the projection is
  retried once with the minimal columns. A row without a document ID, or with neither MIME type
  nor extension, fails the walk as uncertain coverage. Exclusions are unchanged: hidden
  directories and `Android/` are skipped; conventional audio also skips hidden files and
  directories below `.nomedia` (what MediaStore always excluded); DSD and playlists keep their
  previous behaviour.
- `SafDocumentClassifier` classifies by extension + MIME type, aligned with the decoders:
  `.dsf`/`.dff` → DSD, `.m3u`/`.m3u8` → playlist, the supported audio extensions with an
  `audio/*` or generic (`application/octet-stream`, empty, `*/*`) MIME type → audio.
- `HybridAudioScanner` turns the walk's audio documents into tracks. MediaStore is only an
  accelerator: it is queried only when `LibraryStorageEnvironment.hasAudioPermission()` and only
  for folders with a verified `MediaStoreLocation`. Rows are matched **per document** by
  `MediaStoreFileKey(VOLUME_NAME, RELATIVE_PATH, DISPLAY_NAME)`; a key claimed by two rows is
  dropped; rows without a walked document are never added (stale rows cannot resurrect deleted
  files). Every track — paired or not — plays from its **document URI**, so playback never
  depends on `READ_MEDIA_AUDIO`. Unpaired documents reuse the stored tags when size and mtime
  are both known and unchanged (and the stored art is neither a MediaStore URI nor a `file://`
  cover the OS has evicted from `cacheDir` — `isLiveArtUri()`, `AlbumCoverSharing.kt`); otherwise
  `MetadataFallbackReader.readDocumentTags()` reads them through `MediaMetadataRetriever` on the
  document URI, releasing it in `finally`. A MediaStore failure becomes
  `MediaStoreScanMode.FAILED_SAF_FALLBACK`, not a scan failure.
- **Scan speed.** Each document is opened **once**: the album cover is extracted in the same
  `MediaMetadataRetriever` session as the tags (`readDocumentTags(…, artworkAlbumId)`,
  `readTextMetadata(file, extractArtwork)`) and written to `cacheDir/album_art/album_<id>.jpg` via a
  temp file + rename (never for "Unknown Album" files, whose shared synthetic id would hand one
  file's picture to unrelated folders). Tracks of an album keep trying until one has a picture (a first track
  without one must not block siblings that have one); concurrent tries take turns on a striped
  per-album lock in `MetadataFallbackReader`, and once the file exists the rest reuse it without
  reading their picture. `HybridAudioScanner` then copies that `artUri` to the album's other
  tracks (`withAlbumCoverOnEveryTrack`, `data/scanner/AlbumCoverSharing.kt`; album ids may be
  negative, `0` and "Unknown Album" never share; a dead `file://` cover is never spread and is
  replaced by a live sibling cover or dropped), so single-track surfaces (resume hero,
  mini-player, notification) and the album row show the cover too. `cacheDir` is evictable by
  design: a reused track whose cover file is gone is simply read (and extracted) again.
- **MediaStore covers.** Every paired row with an album carries
  `content://media/external/audio/albumart/<id>`, even when MediaStore found no picture (ID3v2.2
  `PIC`). The repair pass (`applyMetadataFallback`) therefore probes that URI once per album
  (`MediaStoreAlbumArtProbe`, outside any map lock — it is a Binder call that may build a
  thumbnail) for tracks it opens anyway **and** whose artist MediaStore could not read (the
  ID3v2.2 signature; bitrate-only or year-only repairs never probe); when it serves nothing, the embedded
  cover is extracted and replaces the empty URI on every track of the album. Document reads and the MediaStore repair
  pass (`applyMetadataFallback`, `suspend`) run `DOCUMENT_READ_PARALLELISM` (4) at a time
  through `mapBounded` (`data/scanner/BoundedParallelMap.kt`): a fixed pool of workers on the
  injected dispatcher, results in **walk order**, counters tallied afterwards, progress callbacks
  serialised. Do not raise the bound without measuring on USB/SD providers.
  `ScanTracker` charges wall time to each `LibraryScanPhase`; the diagnostic line ends with
  `phasesMs(ENUMERATION=…,METADATA=…,COMMIT=…)` — measure there before optimising further.
- `DocumentAudioFileFactory` keeps MediaStore's `DURATION > 30000` rule for SAF-read files
  (30 000 ms exactly is excluded; unknown duration is excluded and counted). DSD keeps its own
  existing filter; no new one was added.
- `TrackIdentityReconciler` (`data/repository/`) keeps track IDs — and therefore liked songs,
  recently played, the queue and playlists — stable when a file switches between MediaStore
  and SAF as its source. Matching order: unique `TrackEntity.documentKey`, unique content URI,
  a pre-14 MediaStore row whose ID equals the row's MediaStore ID, then a pre-14 row whose
  absolute `DATA` path is exactly the verified volume root + relative path + name (unique on
  both sides). New tracks take the MediaStore ID when free, otherwise a stable negative
  `SyntheticTrackIds.forDocumentKey()` hash, stepping down on collision; an ID already on
  record is never reused. A matched track keeps its stored "added" date (legacy DSD rows keep
  the old first-seen healing rule); a new one uses MediaStore `DATE_ADDED` when paired, else
  now. Rows that cannot be proven (opaque providers indexed by MediaStore before, files outside
  verified folders) get new IDs.
- `DsdFileScanner.scanDsdDocuments()` parses DSF/DFF headers and ID3v2 tags for the walk's DSD
  documents through `SeekableDocumentSource` (positioned reads over the document's
  `FileChannel`, because `RandomAccessFile` cannot open these files), and caches embedded
  APIC artwork into `cacheDir` (referenced by `TrackEntity.artUri`). It reports `dateAdded`
  as the **raw document mtime, or 0** — the reconciler is the single place that resolves the
  library-relative "added" date, because only it sees the previous index. An mtime is not
  `MediaStore.DATE_ADDED` (a SACD rip copied today still carries its original stamp), and the
  Songs tab sorts on this field by default, so getting it wrong buries DSD tracks there.
- `M3uFileScanner.scanPlaylists()` reads the walk's playlist documents and resolves each entry
  against the reconciled tracks of the same pass (exact path, then suffix, then
  unambiguous-filename fallback; unresolved entries are skipped). When the same path exists in
  two granted folders, the track in the playlist's own folder wins. Results are cached in
  `ImportedPlaylistDao` and merged into `PlaylistRepositoryImpl.observePlaylists()` as
  `PlaylistKind.IMPORTED`.
- `MetadataFallbackReader` repairs MediaStore rows (ID3v2.2 tags, missing year) and reads
  SAF-only documents. The track cache retains best-effort year, genre, and composer tags so
  the local Library can build those sections without a network request or another scan.
- Artist catalogue aggregation expands semicolon (`;`), slash (`/`), and vertical-bar
  (`|`) credits into separate artist rows while preserving ampersands inside names.
  Schema 11 clears the reconstructible track/album/artist/imported-playlist index and its
  completion row. User data outside that cache remains intact, and onboarding rebuilds the
  catalogue only after the user selects folders again.
- Schema 14 (`MIGRATION_13_14`) adds `tracks.documentKey`, `tracks.sourceLastModifiedMs` and
  `library_index_state.audioPermissionGranted`, and clears only the completion row: the next
  launch rescans the same folders once and the reconciler carries every existing ID over.
- `ScanAndIndexMediaUseCase` drives a full scan → Room index pass; progress is exposed via
  `MediaIndexingProgress`. `ObserveMediaStoreChangesUseCase` merges the MediaStore
  `ContentObserver` (best-effort registration) with folder-set changes, newly mounted volumes
  (`LibraryStorageEnvironment.observeMountedVolumes()`, a `callbackFlow` over
  `StorageManager.StorageVolumeCallback`) and a one-shot signal when the audio permission
  differs from the one the index was built with. SAF providers send no change notification to
  the app, so changes inside an opaque folder are picked up by the manual refresh.
  `LibraryViewModel` retries a background scan only for `STORAGE_UNAVAILABLE` (after 1, 2 and
  4 s); revoked grants and permission failures are never retried automatically.
- `MediaIndexRepositoryImpl.scanAndIndexMedia()` is a `callbackFlow` (not `flow {}`) so it can
  forward the per-file progress of the hybrid scan (document reads and the MediaStore fallback
  pass are the real per-file I/O cost). Reported progress is a weighted blend
  (`SCAN_PHASE_WEIGHT`) of that phase and the in-memory mapping + Room-write phase.

Known limits (need hardware): playback of a folder whose grant was revoked fails at playback
time rather than being blocked in the UI; opaque providers' MIME/extension reporting and the
FiiO / AOSP Android 13 picker are verified only through the unit fakes.

Rules:
- ✅ Query MediaStore only from Data; close cursors with `use {}`.
- ✅ Always scope a scan to one `MusicFolderRegistry.readSelection()` snapshot; an explicitly
  empty selection commits an empty catalogue, an unreadable one is an error.
- ✅ Wrap scan/search failures in `ResourceError.StorageError`.
- ✅ Keep search local and case-insensitive (title/artist/album); blank query clears
  state rather than issuing a scan.
- ❌ No remote search / network calls for library queries.

---

## Remote APIs (`data/remote/`)

Networking is **best-effort enrichment only** — never on the critical playback path.

- `DeezerApiService` — artist images and album covers (no API key; public endpoints).
- `LrcLibApiService` — synced/plain lyrics from LRCLIB: `/api/get` for an exact match,
  `/api/search` as the fuzzy fallback.
- DTOs in `data/remote/dto/`; deserialized with Gson; parsed via `LrcParser` for `.lrc`.
- Wired in [`NetworkModule`](../../app/src/main/java/com/androidexpert35/audiophilemusicplayer/di/NetworkModule.kt):
  one shared `OkHttpClient` (conservative timeouts) backs both Retrofit clients **and**
  Coil. The LRCLIB Retrofit uses the `@LrcLibRetrofit` qualifier to share the client
  with a different base URL.

Rules:
- ✅ Cache results in Room (`LyricsCacheEntity`, `artist_image_cache`, `remoteImageUrl`/`remoteArtUrl`
  columns) to avoid repeat calls — including a `notFound` sentinel so missing lyrics
  aren't re-fetched every time.
- ✅ **Send an identifying `User-Agent` on every LRCLIB call.** LRCLIB is behind
  Cloudflare, which rejects OkHttp's default `okhttp/<version>` agent with a `520`
  before the request reaches the API.
- ✅ Cache a `notFound` sentinel **only** for a genuine "no match" outcome (`/api/get`
  404 *and* an empty `/api/search`). Never cache a transport failure or any other HTTP
  status — that turns a temporary outage into permanent "lyrics unavailable". Sentinels
  also carry a 14-day TTL as a second safety net.
- ✅ Fall back to `/api/search` when the exact lookup misses: local tags routinely drift
  from LRCLIB (`(Remastered 2011)` suffixes, `feat.`/`ft.` credits, `Pt.` markers in
  numbered series titles, a different album, a duration a few seconds off — LRCLIB
  indexes e.g. `Veleno 7`, and its search returns *zero* results for `Veleno pt.7`).
  Rank candidates by title/artist identity, and only trust
  a candidate's synced timings when its duration is within a few seconds of the local
  file — otherwise keep just its plain lyrics.
- ✅ Accept Deezer artist images only from normalised exact-name matches; never trust
  the first search result without identity validation. Coil keeps fetched image bytes
  in the app's bounded `remote_image_cache` disk cache.
- ✅ Map network failures to `ResourceError.NetworkError`.
- ❌ Don't block the UI on enrichment; degrade gracefully when offline.
- ❌ Don't upload local library metadata anywhere (see [`conventions.md`](conventions.md)).

---

## Settings (`SettingsPreferences` + `SettingsRepositoryImpl`)

App settings use a dedicated **`SharedPreferences`** file (`audiophile_settings`), not
DataStore. `SettingsPreferences` is the single key/default registry — add new keys and
defaults there, never inline string keys at call sites.

Settings currently include: audiophile engine toggle, SUE (Sonic Upscaling
Enhancer) toggle, Hi-Res remaster toggle, and a task-removal queue-retention toggle.
When the latter is enabled, removing the app from Recents removes every queued item except
the current track and persists that one-track session for the next launch. Each is exposed reactively through
`Observe*UseCase` / `Set*UseCase` pairs and consumed by the engine coordinators
in [`playback.md`](playback.md). Direct USB PCM format negotiation is always
automatic and source-native; no manual format override is exposed.

The library's per-section sort order, list/grid choice, and visibility are stored together under
`SettingsPreferences.KEY_LIBRARY_DISPLAY_PREFERENCES`. They are exposed through
`GetLibraryDisplayPreferencesUseCase` / `SetLibraryDisplayPreferencesUseCase` so the
library restores every tab's choices after an app restart. The separate ordered string
setting preserves the user-selected filter-chip order, including Genres, Years, and
Composers.

### Equalizer (`EqualizerRepositoryImpl`)

The equalizer has its own repository on the same `audiophile_settings` file (`KEY_EQ_*`), stored as
versioned JSON by `EqualizerJson`; no Room table. The in-memory flows are the truth because a drag
changes the curve on every frame: writes wait for 300 ms of stillness, except for the switch and
preset changes, which save at once. Unreadable JSON falls back to the defaults (off, flat), a damaged
preset is dropped alone. The comparison mode (`isComparing`) is never written. Factory presets live in
`EqFactoryPresets`, are read-only and take their names from string resources by id.
