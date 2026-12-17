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
import com.androidexpert35.audiophilemusicplayer.data.scanner.LibraryStorageEnvironment
import com.androidexpert35.audiophilemusicplayer.data.scanner.M3uFileScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.ScannedAudioFile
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository implementation that scans the user's music folders, supplements the result with
 * a document-tree scan, and writes a cached Room index.
 *
 * The scan is scoped to the folders held by [MusicFolderRegistry] — never the whole device.
 * That scope is what keeps unrelated audio (messenger voice notes above all) out of the
 * catalogue, and its persisted read grants are the only way DSD containers can be read at all.
 *
 * **Catalogue safety contract.** A scan works from one [MusicFolderSelection] snapshot and only
 * replaces the cached catalogue when every stored folder was readable and fully enumerated:
 * - the user explicitly removed the last folder → the catalogue and imported playlists are
 *   emptied (files on disk are never touched);
 * - a folder lost its grant or cannot be resolved → `SCAN_PERMISSION_DENIED`, catalogue kept;
 * - a folder's volume is unmounted → `STORAGE_UNAVAILABLE`, catalogue kept;
 * - a directory listing is missing, loading or failed, or MediaStore returns no cursor →
 *   `SCAN_READ_FAILED`, catalogue kept;
 * - the selection changed while files were being enumerated → the result is discarded and the
 *   scan restarts from a fresh snapshot.
 * Tracks, albums, artists, index state and imported playlists are written in one transaction,
 * and 100% progress is emitted once, only after it commits.
 *
 * DSD files (`.dsf`, `.dff`) are discovered by [DsdFileScanner] and merged into the same
 * pipeline because Android's system media scanner does not index these formats. `.m3u`/`.m3u8`
 * playlist files are discovered the same way by [M3uFileScanner], which resolves each entry
 * against the combined result.
 *
 * @property scanner MediaStore query executor for raw audio metadata.
 * @property dsdFileScanner Document-tree scanner for DSD files invisible to MediaStore.
 * @property m3uFileScanner Document-tree scanner for `.m3u`/`.m3u8` playlists invisible to MediaStore.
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
    private val scanner: MediaStoreScanner,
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
     * so it can report intermediate steps from [MediaStoreScanner]'s per-file callback, which
     * `flow {}` cannot safely do across a dispatcher hop without violating context preservation.
     *
     * Progress is a weighted blend of two phases: the MediaStore scan (including the ID3v2.2
     * metadata fallback pass) is the dominant real I/O cost and is weighted [SCAN_PHASE_WEIGHT]
     * of the total bar; the remaining phase (document scan, in-memory entity mapping, and the
     * Room write) shares what's left. Progress never moves backwards, and an error is never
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
     * File enumeration and parsing happen outside any lock and outside the database
     * transaction; only the final validation and the Room writes run in the registry's short
     * critical section.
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
        if (statuses.any { it == MusicFolderEntryStatus.GRANT_LOST || it == MusicFolderEntryStatus.UNRESOLVABLE }) {
            // Content from a folder whose access was revoked must not be re-certified, and it
            // cannot be separated from the other folders' tracks with certainty. Keep the old
            // copy, refuse to stamp a new one, and ask the user to restore access.
            return ScanPassOutcome.Failed(LibraryResourceError.SCAN_PERMISSION_DENIED)
        }
        if (statuses.any { it == MusicFolderEntryStatus.STORAGE_UNAVAILABLE }) {
            return ScanPassOutcome.Failed(LibraryResourceError.STORAGE_UNAVAILABLE)
        }
        // Explicitly emptied selection: falls through and commits an empty catalogue, which is
        // how removing the last folder stops serving its tracks.
        val folders = selection.availableScopes

        tracker.phase = LibraryScanPhase.MEDIA_QUERY
        val mediaStoreFiles = scanner.scanAudioFilesForIndexing(folders) { processed, total, filePath ->
            if (total > 0) {
                emitProgress(
                    MediaIndexingProgress(
                        progress = (processed / total.toFloat()) * SCAN_PHASE_WEIGHT,
                        currentFile = filePath,
                        indexedFiles = processed,
                        totalFiles = total
                    )
                )
            }
        }
        tracker.mediaStoreTracks = mediaStoreFiles.size

        // DSD files (.dsf / .dff) are not indexed by Android's system scanner and are not
        // covered by READ_MEDIA_AUDIO, so DsdFileScanner walks the same granted folders through
        // their document-tree grants. An incomplete directory listing throws and aborts here.
        tracker.phase = LibraryScanPhase.ENUMERATION
        val dsdFiles = dsdFileScanner.scanDsdFiles(folders).withLibraryFirstSeenDates()
        tracker.documentTracks = dsdFiles.size
        val scannedFiles = mediaStoreFiles + dsdFiles
        val totalFiles = scannedFiles.size

        tracker.phase = LibraryScanPhase.PLAYLISTS
        val importedPlaylists = m3uFileScanner.scanPlaylists(folders, scannedFiles)
        tracker.playlists = importedPlaylists.size

        tracker.phase = LibraryScanPhase.MERGE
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
        val state = LibraryIndexStateEntity(
            isCompleted = true,
            indexedTrackCount = trackEntities.size,
            lastIndexedAtEpochMs = System.currentTimeMillis(),
            // The signature comes from the snapshot that produced these tracks, never from a
            // later read that might describe a different selection.
            folderSignature = selection.signature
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
     * device, and the user changing which folders the library is built from.
     *
     * Folder edits are merged in because adding or removing a music folder changes the scan
     * scope exactly as much as copying files onto the device does — without this, a folder
     * added in Settings would not show up until the next manual refresh. The registry's
     * initial emission is dropped so only actual edits trigger work; the immediate [Unit]
     * still comes from the content observer below.
     */
    override fun observeMediaStoreChanges(): Flow<Unit> = merge(
        observeAudioContentChanges(),
        musicFolderRegistry.observeScopes().drop(1).map { },
    )

    /**
     * Wraps [ContentResolver.registerContentObserver] in a [callbackFlow] so that any addition
     * or removal of audio files in the device MediaStore is pushed as a Flow emission.
     *
     * An initial [Unit] is sent immediately so the first collector receives a value before any
     * change event arrives. [awaitClose] unregisters the observer automatically when the
     * collecting scope is cancelled — no manual lifecycle wiring is required.
     */
    /**
     * Replaces each DSD file's raw modification time with a library-relative
     * "added" timestamp, so the Songs tab can sort DSD and MediaStore tracks on
     * one consistent meaning of "recently added".
     *
     * MediaStore reports `DATE_ADDED` — when the file entered the device's index.
     * A DocumentsProvider can only report an mtime, and often reports nothing at
     * all (`COLUMN_LAST_MODIFIED` is optional, and a NULL reads back as 0). Both
     * substitutes break the same way under the default `RECENTLY_ADDED` sort: a
     * SACD rip copied over today but stamped 2015 — or stamped 0 — sorts below
     * every other song in the library, which reads to the user as "my DSD files
     * are missing from Songs" while every other section still lists them (albums
     * sort by year, artists alphabetically, and the facet lists are short enough
     * that position does not hide anything).
     *
     * The resolution rule needs no schema change and heals the existing index in
     * place:
     *
     * - A stored value **greater than** the file's mtime can only have been
     *   written by this method (a file is always modified before it is scanned),
     *   so it is a genuine first-seen stamp and is preserved.
     * - Anything else — no stored row, or a stored value equal to the mtime, which
     *   is exactly what earlier builds persisted — is (re)stamped with now.
     *
     * So the first index after this change lifts an existing DSD collection to
     * "added today" once, and every later re-index leaves it alone. A file that is
     * genuinely rewritten later (retagged) crosses back above its stamp and counts
     * as newly added, which is the intended reading.
     */
    private suspend fun List<ScannedAudioFile>.withLibraryFirstSeenDates(): List<ScannedAudioFile> {
        if (isEmpty()) return this

        val storedDateAddedById = libraryIndexDao
            .getTracksByIds(map(ScannedAudioFile::id))
            .associate { entity -> entity.id to entity.dateAdded }
        val nowEpochSeconds = System.currentTimeMillis() / 1_000L

        return map { file ->
            val storedFirstSeen = storedDateAddedById[file.id]
                ?.takeIf { stored -> stored > file.dateAdded }
            file.copy(dateAdded = storedFirstSeen ?: nowEpochSeconds)
        }
    }

    private fun observeAudioContentChanges(): Flow<Unit> = callbackFlow {
        // Emit immediately so the caller has an initial value without waiting for a change event.
        trySend(Unit)

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }

        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            /* notifyForDescendants = */ true,
            observer
        )

        // Unregisters the observer when the collecting coroutine scope is cancelled.
        awaitClose {
            contentResolver.unregisterContentObserver(observer)
        }
    }

    private companion object {
        /**
         * Share of the onboarding progress bar attributed to the MediaStore scan phase
         * (cursor read + ID3v2.2 metadata fallback). That phase does real per-file disk I/O
         * and dominates wall-clock time for real libraries; the remaining phase (DSD scan,
         * in-memory entity mapping, Room write) is comparatively instant.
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
    private val audioPermissionGranted: Boolean,
    private val mountedVolumes: Int,
) {
    var phase: LibraryScanPhase = LibraryScanPhase.SELECTION
    var staleRetries: Int = 0
    var mediaStoreTracks: Int = 0
    var documentTracks: Int = 0
    var playlists: Int = 0
    private var selection: MusicFolderSelection? = null

    fun recordSelection(snapshot: MusicFolderSelection) {
        selection = snapshot
        mediaStoreTracks = 0
        documentTracks = 0
        playlists = 0
    }

    fun toAttempt(failure: LibraryResourceError?, failureClass: String?): LibraryScanAttempt {
        val entries = selection?.entries.orEmpty()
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
            mediaStoreTracks = mediaStoreTracks,
            documentTracks = documentTracks,
            playlists = playlists,
            staleSelectionRetries = staleRetries,
            durationMs = System.currentTimeMillis() - startedAtMs,
        )
    }
}

