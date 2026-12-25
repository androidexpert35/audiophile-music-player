package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.androidexpert35.audiophilemusicplayer.data.local.LibraryTransactionRunner
import com.androidexpert35.audiophilemusicplayer.data.local.dao.ImportedPlaylistDao
import com.androidexpert35.audiophilemusicplayer.data.local.dao.LibraryIndexDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.LibraryIndexStateEntity
import com.androidexpert35.audiophilemusicplayer.data.local.entity.LibraryIndexStateEntity.Companion.CURRENT_ARTIST_NORMALIZATION_VERSION
import com.androidexpert35.audiophilemusicplayer.data.local.entity.TrackEntity
import com.androidexpert35.audiophilemusicplayer.data.mapper.toAlbumEntities
import com.androidexpert35.audiophilemusicplayer.data.mapper.toArtistEntities
import com.androidexpert35.audiophilemusicplayer.data.mapper.toTrackEntity
import com.androidexpert35.audiophilemusicplayer.data.repository.MediaIndexRepositoryImpl.Companion.SCAN_PHASE_WEIGHT
import com.androidexpert35.audiophilemusicplayer.data.scanner.DocumentProviderCategory
import com.androidexpert35.audiophilemusicplayer.data.scanner.DsdFileScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.withAlbumCoverOnEveryTrack
import com.androidexpert35.audiophilemusicplayer.data.scanner.HybridAudioScanResult
import com.androidexpert35.audiophilemusicplayer.data.scanner.HybridAudioScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.LibraryStorageEnvironment
import com.androidexpert35.audiophilemusicplayer.data.scanner.M3uFileScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.SafTreeWalker
import com.androidexpert35.audiophilemusicplayer.data.scanner.SafWalkResult
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.indexing.MediaIndexingProgress
import com.androidexpert35.audiophilemusicplayer.domain.repository.MediaIndexRepository
import com.tony.coreui.domain.resource.Resource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.EnumMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository implementation that indexes the user's music folders through their document-tree
 * grants, optionally accelerated by MediaStore, and writes a cached Room index.
 *
 * The scan is scoped to the folders held by [MusicFolderRegistry] — never the whole device.
 * That scope is what keeps unrelated audio (messenger voice notes above all) out of the
 * catalogue, and its persisted read grants are the only way DSD containers can be read at all.
 *
 * **Catalogue safety contract.** A scan works from one [MusicFolderSelection] snapshot and only
 * replaces the cached catalogue when every folder whose grant is held was fully enumerated:
 * - the user explicitly removed the last folder → the catalogue and imported playlists are
 *   emptied (files on disk are never touched);
 * - some folders lost their grant or cannot be resolved → they are skipped and the catalogue is
 *   rebuilt from the others, so one lost grant never blocks the library;
 * - no folder is left with a grant → `SCAN_PERMISSION_DENIED`, catalogue kept;
 * - a folder's volume is unmounted → `STORAGE_UNAVAILABLE`, catalogue kept;
 * - a directory listing is missing, loading, failed or unidentifiable → `SCAN_READ_FAILED`,
 *   catalogue kept;
 * - every audio candidate failed to open and nothing else was found → `SCAN_READ_FAILED`;
 * - MediaStore fails but the folder walk is complete → success in SAF mode, recorded in the
 *   attempt's diagnostics;
 * - the selection changed while files were being enumerated → the result is discarded and the
 *   scan restarts from a fresh snapshot.
 * Tracks, albums, artists, index state and imported playlists are written in one transaction,
 * and 100% progress is emitted once, only after it commits.
 *
 * **One walk per scan.** [SafTreeWalker] lists every granted folder once and classifies
 * conventional audio, DSD (`.dsf`, `.dff`) and playlists (`.m3u`, `.m3u8`). [HybridAudioScanner]
 * turns the audio documents into tracks, borrowing tags from MediaStore only for documents it
 * describes (and only with the optional audio permission); [DsdFileScanner] parses the DSD
 * containers; [TrackIdentityReconciler] keeps every track's ID and "added" date stable across
 * scans and source changes; [M3uFileScanner] then resolves playlists against those final tracks.
 * Conventional audio therefore indexes and plays from opaque or unmapped folders without
 * `READ_MEDIA_AUDIO`.
 *
 * @property safTreeWalker Single per-scan traversal of the granted trees.
 * @property hybridAudioScanner Conventional-audio tracks from walked documents and optional MediaStore tags.
 * @property dsdFileScanner Reader for DSD containers invisible to MediaStore.
 * @property m3uFileScanner Reader for `.m3u`/`.m3u8` playlists invisible to MediaStore.
 * @property musicFolderRegistry Source of truth for the folders the scan may read.
 * @property libraryIndexDao DAO used to replace the cached indexed library.
 * @property importedPlaylistDao DAO used to replace the cached discovered-playlist table.
 * @property transactionRunner Commits catalogue and playlists together or not at all.
 * @property storageEnvironment Platform facts recorded in scan diagnostics.
 * @property contentResolver System content resolver used to observe MediaStore changes.
 * @property ioDispatcher Dispatcher reserved for blocking scan and indexing work.
 */
@Singleton
class MediaIndexRepositoryImpl @Inject constructor(
    private val safTreeWalker: SafTreeWalker,
    private val hybridAudioScanner: HybridAudioScanner,
    private val dsdFileScanner: DsdFileScanner,
    private val m3uFileScanner: M3uFileScanner,
    private val musicFolderRegistry: MusicFolderRegistry,
    private val libraryIndexDao: LibraryIndexDao,
    private val importedPlaylistDao: ImportedPlaylistDao,
    private val transactionRunner: LibraryTransactionRunner,
    private val storageEnvironment: LibraryStorageEnvironment,
    private val contentResolver: ContentResolver,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : MediaIndexRepository {

    /** Serialises scans so two passes never race to replace the catalogue. */
    private val scanMutex = Mutex()

    /**
     * Runs the scan on [ioDispatcher] and pushes progress via [kotlinx.coroutines.channels.ProducerScope.trySend]
     * so it can report intermediate steps from [HybridAudioScanner]'s per-file callback, which
     * `flow {}` cannot safely do across a dispatcher hop without violating context preservation.
     *
     * Progress is a weighted blend of two phases: reading tags (MediaStore rows, their ID3v2.2
     * repair, document reads and DSD parsing) is the dominant real I/O cost and is weighted
     * [SCAN_PHASE_WEIGHT] of the total bar; the remaining phase (identity reconciliation, entity
     * mapping, playlists and the Room write) shares what's left. Progress never moves backwards, and an error is never
     * preceded by a 100% emission.
     */
    override fun scanAndIndexMedia(): Flow<Resource<MediaIndexingProgress>> = callbackFlow {
        trySend(Resource.Success(MediaIndexingProgress(progress = 0f, currentFile = "", indexedFiles = 0, totalFiles = 0)))

        val job = launch(ioDispatcher) {
            scanMutex.withLock {
                val tracker = ScanTracker(
                    startedAtMs = System.currentTimeMillis(),
                    audioPermissionGranted = storageEnvironment.hasAudioPermission(),
                    mountedVolumes = storageEnvironment.mountedVolumeCount(),
                )
                var highestProgress = 0f
                val emitProgress: (MediaIndexingProgress) -> Unit = { progress ->
                    // Keep the bar monotonic across a restarted pass and below 100% until commit.
                    highestProgress = maxOf(highestProgress, progress.progress.coerceAtMost(MAX_PRE_COMMIT_PROGRESS))
                    trySend(Resource.Success(progress.copy(progress = highestProgress)))
                }

                try {
                    var outcome = runScanPass(tracker, emitProgress)
                    while (outcome is ScanPassOutcome.Stale && tracker.staleRetries < MAX_STALE_RETRIES) {
                        tracker.staleRetries++
                        outcome = runScanPass(tracker, emitProgress)
                    }
                    when (outcome) {
                        is ScanPassOutcome.Committed -> {
                            tracker.phase = LibraryScanPhase.DONE
                            LibraryDiagnostics.recordScanAttempt(tracker.toAttempt(failure = null, failureClass = null))
                            trySend(Resource.Success(outcome.finalProgress))
                        }
                        is ScanPassOutcome.Failed -> fail(tracker, outcome.error, null)
                        // The selection kept changing under the scan; the next folder-change
                        // emission schedules a fresh scan, and a manual retry is safe.
                        ScanPassOutcome.Stale -> fail(tracker, LibraryResourceError.SCAN_READ_FAILED, null)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (throwable: Exception) {
                    val error = when (throwable) {
                        is SecurityException -> LibraryResourceError.SCAN_PERMISSION_DENIED
                        is IOException -> LibraryResourceError.SCAN_READ_FAILED
                        else -> LibraryResourceError.SCAN_FAILED
                    }
                    fail(tracker, error, throwable)
                } finally {
                    close()
                }
            }
        }

        awaitClose { job.cancel() }
    }

    /** Records and emits a failed attempt. The cached catalogue is left untouched. */
    private fun kotlinx.coroutines.channels.ProducerScope<Resource<MediaIndexingProgress>>.fail(
        tracker: ScanTracker,
        error: LibraryResourceError,
        throwable: Throwable?,
    ) {
        LibraryDiagnostics.record(error, throwable)
        LibraryDiagnostics.recordScanAttempt(
            tracker.toAttempt(failure = error, failureClass = throwable?.javaClass?.name)
        )
        trySend(Resource.Error(error))
    }

    /**
     * Executes one scan pass from a fresh selection snapshot through the guarded commit.
     *
     * The granted folders are walked **once**; that single walk feeds conventional audio, DSD
     * and playlists. MediaStore, when allowed, only contributes tags for walked documents. File
     * enumeration and parsing happen outside any lock and outside the database transaction; only
     * the final validation and the Room writes run in the registry's short critical section.
     */
    private suspend fun runScanPass(
        tracker: ScanTracker,
        emitProgress: (MediaIndexingProgress) -> Unit,
    ): ScanPassOutcome {
        tracker.phase = LibraryScanPhase.SELECTION
        val selection = when (val read = musicFolderRegistry.readSelection()) {
            is Resource.Success -> read.data
            else -> return ScanPassOutcome.Failed(
                (read as? Resource.Error)?.data as? LibraryResourceError ?: LibraryResourceError.SCAN_FAILED
            )
        }
        tracker.recordSelection(selection)

        tracker.phase = LibraryScanPhase.VERIFICATION
        val statuses = selection.entries.map(MusicFolderEntry::status)
        if (statuses.any { it == MusicFolderEntryStatus.STORAGE_UNAVAILABLE }) {
            return ScanPassOutcome.Failed(LibraryResourceError.STORAGE_UNAVAILABLE)
        }
        if (statuses.isNotEmpty() && statuses.none { it == MusicFolderEntryStatus.AVAILABLE }) {
            // Every folder lost its access: there is nothing to rebuild from, so keep the old
            // copy and ask the user to restore access.
            return ScanPassOutcome.Failed(LibraryResourceError.SCAN_PERMISSION_DENIED)
        }
        // Folders without a grant are skipped, not fatal: a grant can vanish for good (settings
        // restored from a backup, grant dropped by the provider or the vendor's system). The rebuild
        // reads only granted folders and the signature covers only those, so revoked content is
        // never re-certified. The lost folder stays on record for the user to select again.
        // Explicitly emptied selection: falls through and commits an empty catalogue, which is
        // how removing the last folder stops serving its tracks.
        val folders = selection.availableScopes

        // One walk per pass. An incomplete directory listing throws and aborts here, before
        // anything could be committed.
        tracker.phase = LibraryScanPhase.ENUMERATION
        val walk = safTreeWalker.walk(folders)
        tracker.recordWalk(walk)

        val previousTracks = libraryIndexDao.getTracks()
        val candidateCount = walk.audio.size + walk.dsd.size

        tracker.phase = LibraryScanPhase.MEDIA_QUERY
        val audio = hybridAudioScanner.scan(
            documents = walk.audio,
            folders = folders,
            mediaStoreAllowed = tracker.audioPermissionGranted,
            previousTracks = previousTracks,
        ) { processed, _, filePath ->
            tracker.phase = LibraryScanPhase.METADATA
            emitProgress(
                MediaIndexingProgress(
                    progress = (processed / candidateCount.toFloat()) * SCAN_PHASE_WEIGHT,
                    currentFile = filePath,
                    indexedFiles = processed,
                    totalFiles = candidateCount
                )
            )
        }
        tracker.recordAudio(audio)

        // DSD files (.dsf / .dff) are not indexed by Android's system scanner and are not
        // covered by READ_MEDIA_AUDIO; they come from the same walk through the tree grants.
        tracker.phase = LibraryScanPhase.METADATA
        val dsdFiles = dsdFileScanner.scanDsdDocuments(walk.dsd)
        emitProgress(
            MediaIndexingProgress(
                progress = SCAN_PHASE_WEIGHT,
                currentFile = dsdFiles.lastOrNull()?.filePath.orEmpty(),
                indexedFiles = candidateCount,
                totalFiles = candidateCount
            )
        )

        tracker.phase = LibraryScanPhase.MERGE
        val reconciled = TrackIdentityReconciler.reconcile(
            // DSD files join the album cover sharing too (a DFF without a picture can
            // take its DSF sibling's cover); idempotent for the already-shared audio files.
            files = (audio.files + dsdFiles).withAlbumCoverOnEveryTrack(),
            previous = previousTracks,
            nowEpochSeconds = System.currentTimeMillis() / 1_000L,
        )
        tracker.recordIdentities(reconciled, dsdTracks = dsdFiles.size)
        val scannedFiles = reconciled.files
        if (scannedFiles.isEmpty() && audio.readFailures > 0) {
            // Every candidate that should have been read failed to open: an empty catalogue
            // here would be a read failure, not a verified empty library.
            return ScanPassOutcome.Failed(LibraryResourceError.SCAN_READ_FAILED)
        }
        val totalFiles = scannedFiles.size

        val trackEntities = ArrayList<TrackEntity>(scannedFiles.size)
        for ((index, file) in scannedFiles.withIndex()) {
            trackEntities += file.toTrackEntity()
            val mappingProgress = (index + 1) / totalFiles.toFloat()
            emitProgress(
                MediaIndexingProgress(
                    progress = SCAN_PHASE_WEIGHT + mappingProgress * (1f - SCAN_PHASE_WEIGHT),
                    currentFile = file.filePath,
                    indexedFiles = index + 1,
                    totalFiles = totalFiles
                )
            )
        }
        val albumEntities = scannedFiles.toAlbumEntities()
        val artistEntities = scannedFiles.toArtistEntities()

        // Playlists are resolved against the final, reconciled tracks so every entry points at
        // the content URI the committed catalogue holds.
        tracker.phase = LibraryScanPhase.PLAYLISTS
        val importedPlaylists = m3uFileScanner.scanPlaylists(walk.playlists, scannedFiles)
        tracker.playlists = importedPlaylists.size

        val state = LibraryIndexStateEntity(
            isCompleted = true,
            indexedTrackCount = trackEntities.size,
            lastIndexedAtEpochMs = System.currentTimeMillis(),
            // The signature comes from the snapshot that produced these tracks, never from a
            // later read that might describe a different selection.
            folderSignature = selection.signature,
            audioPermissionGranted = tracker.audioPermissionGranted,
        )

        tracker.phase = LibraryScanPhase.COMMIT
        musicFolderRegistry.runIfSelectionUnchanged(selection) {
            transactionRunner.inTransaction {
                libraryIndexDao.replaceIndexedLibrary(
                    tracks = trackEntities,
                    albums = albumEntities,
                    artists = artistEntities,
                    state = state
                )
                importedPlaylistDao.replaceAll(importedPlaylists)
            }
        } ?: return ScanPassOutcome.Stale

        return ScanPassOutcome.Committed(
            MediaIndexingProgress(
                progress = 1f,
                currentFile = scannedFiles.lastOrNull()?.filePath ?: "",
                indexedFiles = trackEntities.size,
                totalFiles = totalFiles
            )
        )
    }

    /**
     * A cached index counts as usable only when it was built from the folders granted *now*,
     * and only when there is a real folder behind it.
     *
     * Comparing the stored signature is what makes a folder removed in Settings actually
     * disappear: the catalogue is declared stale on the next launch even if nothing was
     * running to observe the change when it happened.
     *
     * An **empty** signature never counts as a match, even against an equally empty current
     * scope. Two different situations both produce an empty signature, and serving a
     * catalogue in either would be wrong:
     * - a library indexed before folder scoping existed, i.e. the whole-device scan full of
     *   messenger voice notes — an upgrading user must be sent through the folder step
     *   rather than dropped straight into that stale catalogue;
     * - a user who removed their last folder, whose library is legitimately empty and who
     *   needs to be asked for a folder before anything can be shown.
     *
     * In both cases the caller should route to onboarding, which is exactly what returning
     * `false` here does.
     */
    override suspend fun isLibraryIndexed(): Boolean = runCatching {
        val state = libraryIndexDao.getLibraryIndexState() ?: return@runCatching false
        val currentSignature = musicFolderRegistry.folderSignature()
        state.isCompleted &&
            currentSignature.isNotEmpty() &&
            state.folderSignature == currentSignature &&
            state.artistNormalizationVersion == CURRENT_ARTIST_NORMALIZATION_VERSION
    }.getOrDefault(false)

    /**
     * Signals every reason the cached library could now be stale: audio files changing on the
     * device, the user changing which folders the library is built from, a storage volume
     * becoming available again, and the audio permission changing since the index was built.
     *
     * - Folder edits are merged in because adding or removing a music folder changes the scan
     *   scope exactly as much as copying files onto the device does. The registry's initial
     *   emission is dropped so only actual edits trigger work; the immediate [Unit] still comes
     *   from the content observer below.
     * - A volume transition to mounted emits once per transition while the flow is observed,
     *   which lets a library on a re-inserted card recover without a manual refresh. Unmount
     *   events emit nothing: a scan would only fail with "storage unavailable" again.
     * - A permission change emits once, at subscription, when the stored index was built with a
     *   different audio-permission state; MediaStore-borrowed artwork depends on it.
     *
     * MediaStore notifications do not cover documents on opaque providers; the manual refresh
     * remains the way to pick up changes there.
     */
    override fun observeMediaStoreChanges(): Flow<Unit> = merge(
        observeAudioContentChanges(),
        musicFolderRegistry.observeScopes().drop(1).map { },
        storageEnvironment.observeMountedVolumes().newlyMountedTransitions(),
        audioPermissionChangedSinceIndex(),
    )

    /** Emits once for every snapshot that adds a mounted volume to the previous one. */
    private fun Flow<Set<String>>.newlyMountedTransitions(): Flow<Unit> = flow {
        var previous: Set<String>? = null
        collect { current ->
            val before = previous
            previous = current
            if (before != null && (current - before).isNotEmpty()) emit(Unit)
        }
    }

    /** Emits once when the stored index was built under a different audio-permission state. */
    private fun audioPermissionChangedSinceIndex(): Flow<Unit> = flow {
        val state = runCatching { libraryIndexDao.getLibraryIndexState() }.getOrNull()
        if (state != null && state.isCompleted && state.audioPermissionGranted != storageEnvironment.hasAudioPermission()) {
            emit(Unit)
        }
    }


    /**
     * Wraps [ContentResolver.registerContentObserver] in a [callbackFlow] so that any addition
     * or removal of audio files in the device MediaStore is pushed as a Flow emission.
     *
     * An initial [Unit] is sent immediately so the first collector receives a value before any
     * change event arrives. [awaitClose] unregisters the observer automatically when the
     * collecting scope is cancelled — no manual lifecycle wiring is required.
     *
     * Registration is best-effort: if the platform refuses the observer (no audio permission on
     * some builds), the flow still provides its initial value and the other change signals.
     */
    private fun observeAudioContentChanges(): Flow<Unit> = callbackFlow {
        // Emit immediately so the caller has an initial value without waiting for a change event.
        trySend(Unit)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }

        val registered = runCatching {
            contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                /* notifyForDescendants = */ true,
                observer
            )
        }.isSuccess

        // Unregisters the observer when the collecting coroutine scope is cancelled.
        awaitClose {
            if (registered) runCatching { contentResolver.unregisterContentObserver(observer) }
        }
    }

    private companion object {
        /**
         * Share of the onboarding progress bar attributed to the tag-reading phase (MediaStore
         * rows, ID3v2.2 repair, document and DSD reads). That phase does real per-file I/O and
         * dominates wall-clock time for real libraries; the remaining phase (reconciliation,
         * entity mapping, playlists, Room write) is comparatively quick.
         */
        const val SCAN_PHASE_WEIGHT = 0.7f

        /** Highest progress reported before the commit; 100% is reserved for the committed result. */
        const val MAX_PRE_COMMIT_PROGRESS = 0.99f

        /** Fresh passes attempted when the selection changes mid-scan before giving up. */
        const val MAX_STALE_RETRIES = 2
    }
}

/** Result of one scan pass. */
private sealed interface ScanPassOutcome {
    /** The catalogue was replaced; [finalProgress] is the 100% emission. */
    data class Committed(val finalProgress: MediaIndexingProgress) : ScanPassOutcome

    /** A classified failure that leaves the catalogue untouched. */
    data class Failed(val error: LibraryResourceError) : ScanPassOutcome

    /** The selection changed before the commit; the result was discarded. */
    data object Stale : ScanPassOutcome
}

/** Mutable per-attempt counters turned into a [LibraryScanAttempt] at the end. */
private class ScanTracker(
    private val startedAtMs: Long,
    val audioPermissionGranted: Boolean,
    private val mountedVolumes: Int,
) {
    private val phaseNanos = EnumMap<LibraryScanPhase, Long>(LibraryScanPhase::class.java)
    private var phaseStartedAtNanos = System.nanoTime()

    /** Current phase; each change charges the time since the previous change to the old phase. */
    var phase: LibraryScanPhase = LibraryScanPhase.SELECTION
        set(value) {
            if (value == field) return
            closePhase()
            field = value
        }
    var staleRetries: Int = 0
    var playlists: Int = 0
    private var selection: MusicFolderSelection? = null
    private var walk: SafWalkResult? = null
    private var audio: HybridAudioScanResult? = null
    private var identities: ReconciledTracks? = null
    private var dsdTracks: Int = 0

    /** Starts a fresh pass: counters of a discarded stale pass must not leak into the report. */
    fun recordSelection(snapshot: MusicFolderSelection) {
        selection = snapshot
        walk = null
        audio = null
        identities = null
        dsdTracks = 0
        playlists = 0
    }

    fun recordWalk(result: SafWalkResult) {
        walk = result
    }

    fun recordAudio(result: HybridAudioScanResult) {
        audio = result
    }

    fun recordIdentities(result: ReconciledTracks, dsdTracks: Int) {
        identities = result
        this.dsdTracks = dsdTracks
    }

    /** Adds the time since the last phase change to the current phase. */
    private fun closePhase() {
        val now = System.nanoTime()
        phaseNanos.merge(phase, now - phaseStartedAtNanos, Long::plus)
        phaseStartedAtNanos = now
    }

    fun toAttempt(failure: LibraryResourceError?, failureClass: String?): LibraryScanAttempt {
        closePhase()
        val entries = selection?.entries.orEmpty()
        val audio = audio
        return LibraryScanAttempt(
            phase = phase,
            failure = failure,
            failureClass = failureClass,
            audioPermissionGranted = audioPermissionGranted,
            foldersStored = entries.size,
            foldersReadable = entries.count { it.status == MusicFolderEntryStatus.AVAILABLE },
            foldersGrantLost = entries.count {
                it.status == MusicFolderEntryStatus.GRANT_LOST || it.status == MusicFolderEntryStatus.UNRESOLVABLE
            },
            foldersStorageUnavailable = entries.count { it.status == MusicFolderEntryStatus.STORAGE_UNAVAILABLE },
            foldersWithMediaStoreLocation = entries.count {
                it.status == MusicFolderEntryStatus.AVAILABLE && it.scope?.mediaStoreLocation != null
            },
            providerCategories = entries
                .groupingBy { it.scope?.providerCategory ?: DocumentProviderCategory.OTHER }
                .eachCount(),
            mountedVolumes = mountedVolumes,
            mediaStoreTracks = audio?.mediaStoreMatched ?: 0,
            documentTracks = (audio?.let { it.files.size - it.mediaStoreMatched } ?: 0) + dsdTracks,
            playlists = playlists,
            staleSelectionRetries = staleRetries,
            durationMs = System.currentTimeMillis() - startedAtMs,
            phaseDurationsMs = phaseNanos.mapValues { (_, nanos) -> nanos / 1_000_000L },
            mediaStoreMode = audio?.mediaStoreMode,
            mediaStoreFailureClass = audio?.mediaStoreFailureClass,
            mediaStoreUnmatched = audio?.mediaStoreUnmatched ?: 0,
            tagsReused = audio?.reusedFromIndex ?: 0,
            directoriesVisited = walk?.directoriesVisited ?: 0,
            excludedByPolicy = walk?.excludedByPolicy ?: 0,
            excludedShort = audio?.excludedShort ?: 0,
            unknownDuration = audio?.unknownDuration ?: 0,
            readFailures = audio?.readFailures ?: 0,
            idsKept = identities?.keptIds ?: 0,
            idsNew = identities?.newIds ?: 0,
            idCollisions = identities?.collisionsResolved ?: 0,
        )
    }
}
