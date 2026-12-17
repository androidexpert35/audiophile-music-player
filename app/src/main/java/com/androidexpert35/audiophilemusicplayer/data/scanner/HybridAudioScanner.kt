package com.androidexpert35.audiophilemusicplayer.data.scanner

import com.androidexpert35.audiophilemusicplayer.data.local.entity.TrackEntity
import com.androidexpert35.audiophilemusicplayer.data.mapper.toScannedAudioFile
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Builds the conventional-audio part of the catalogue from the documents the folder walk found,
 * using MediaStore only as an optional, per-folder accelerator.
 *
 * The walked documents are the source of truth for **which** files exist; MediaStore can only
 * contribute **tags** for documents it describes:
 * - MediaStore is queried only when the audio permission is held and only for folders with a
 *   verified [MediaStoreLocation]. Without either, every document is read through its grant.
 * - Rows are paired with documents one by one on volume + relative path + file name
 *   ([MediaStoreFileKey]), never by count. A paired document keeps the row's tags; a row that
 *   pairs with no document (stale, ambiguous, hidden, outside the tree) is discarded; a document
 *   no row describes is read directly. Partial or empty MediaStore answers are therefore safe.
 * - A MediaStore failure (no cursor, permission denied, rejected projection) is classified and
 *   the scan continues in SAF mode; with complete folder coverage that is still a success.
 * - Every track, paired or not, plays from its document URI, so revoking the audio permission
 *   never makes an indexed track unplayable.
 * - Unchanged documents (same size and modification time as the indexed row, both known) reuse
 *   their stored tags instead of being opened again on every rescan.
 *
 * @property mediaStoreScanner MediaStore query and tag-repair pass.
 * @property metadataReader Reads tags and artwork from documents.
 * @property ioDispatcher Dispatcher for the blocking reads.
 */
@Singleton
class HybridAudioScanner @Inject constructor(
    private val mediaStoreScanner: MediaStoreScanner,
    private val metadataReader: MetadataFallbackReader,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * Produces the conventional audio tracks for [documents].
     *
     * @param documents Conventional audio found by the walk ([SafWalkResult.audio]).
     * @param folders Readable folders of the same scan.
     * @param mediaStoreAllowed Whether the optional audio permission is held right now.
     * @param previousTracks Current index, used only to reuse tags of unchanged documents.
     * @param onProgress Called after each document with processed count, total and display path.
     * @return Tracks and counters. Never throws for a MediaStore failure; a document listing
     *   failure cannot happen here because the walk already completed.
     */
    suspend fun scan(
        documents: List<SafDocument>,
        folders: List<MusicFolderScope>,
        mediaStoreAllowed: Boolean,
        previousTracks: List<TrackEntity>,
        onProgress: (processed: Int, total: Int, filePath: String) -> Unit = { _, _, _ -> },
    ): HybridAudioScanResult = withContext(ioDispatcher) {
        val total = documents.size
        var processed = 0
        fun step(path: String) = onProgress(++processed, total, path)

        // ── 1. Optional MediaStore rows ───────────────────────────────────────
        var mode = MediaStoreScanMode.NOT_NEEDED
        var failureClass: String? = null
        val rows: List<ScannedAudioFile> = when {
            documents.isEmpty() -> emptyList()
            !mediaStoreAllowed -> {
                mode = MediaStoreScanMode.SKIPPED_NO_PERMISSION
                emptyList()
            }
            folders.none { it.mediaStoreLocation != null } -> {
                mode = MediaStoreScanMode.SKIPPED_UNMAPPED
                emptyList()
            }
            else -> try {
                mediaStoreScanner.queryAudioRows(folders.filter { it.mediaStoreLocation != null })
                    .also { mode = MediaStoreScanMode.USED }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mode = MediaStoreScanMode.FAILED_SAF_FALLBACK
                failureClass = failure.javaClass.name
                emptyList()
            }
        }

        // Only keys that identify exactly one row can be trusted; ambiguous rows are dropped.
        val rowsByKey = rows.filter { it.mediaStoreKey != null }
            .groupBy { it.mediaStoreKey }
            .filterValues { it.size == 1 }
            .mapValues { (_, single) -> single.first() }
            .toMutableMap()
        val previousByDocumentKey = previousTracks
            .filter { it.documentKey != null }
            .groupBy { it.documentKey }
            .filterValues { it.size == 1 }
            .mapValues { (_, single) -> single.first() }

        // ── 2. Pair documents with rows ───────────────────────────────────────
        val paired = ArrayList<ScannedAudioFile>()
        val unpaired = ArrayList<SafDocument>()
        for (document in documents) {
            val key = MediaStoreFileKey.of(document)
            val row = key?.let { rowsByKey.remove(it) }
            if (row == null) {
                unpaired += document
            } else {
                paired += row.copy(
                    contentUri = document.documentUri,
                    documentKey = document.documentKey,
                    sourceLastModifiedMs = document.lastModifiedMs,
                    rootKey = document.folder.rootKey,
                    fileSizeBytes = row.fileSizeBytes.takeIf { it > 0L } ?: document.sizeBytes,
                )
            }
        }
        val unmatchedRows = rows.size - paired.size

        // Repair ID3v2.2 / missing-year rows through the document URI (no permission needed).
        val repaired = if (paired.isEmpty()) {
            emptyList()
        } else {
            mediaStoreScanner.applyMetadataFallback(paired) { _, _, path -> step(path) }
        }

        // ── 3. Read or reuse the documents MediaStore did not describe ────────
        val documentFiles = ArrayList<ScannedAudioFile>()
        val artAttemptedAlbums = HashSet<Long>()
        var reads = 0
        var reused = 0
        var readFailures = 0
        var excludedShort = 0
        var unknownDuration = 0
        for (document in unpaired) {
            coroutineContext.ensureActive()
            val previous = previousByDocumentKey[document.documentKey]
            if (previous != null && canReuse(previous, document)) {
                reused++
                documentFiles += previous.toScannedAudioFile().copy(
                    contentUri = document.documentUri,
                    filePath = document.displayPath,
                    // Raw mtime, like a fresh read; the reconciler keeps the stored first-seen date.
                    dateAdded = document.lastModifiedMs / 1_000L,
                    documentKey = document.documentKey,
                    mediaStoreKey = MediaStoreFileKey.of(document),
                    sourceLastModifiedMs = document.lastModifiedMs,
                    rootKey = document.folder.rootKey,
                )
                step(document.displayPath)
                continue
            }

            reads++
            val tags = metadataReader.readDocumentTags(document.documentUri, document.displayName, document.mimeType)
            when (val outcome = DocumentAudioFileFactory.create(document, tags)) {
                is DocumentAudioOutcome.Included -> {
                    val file = outcome.file
                    val artUri = if (artAttemptedAlbums.add(file.albumId)) metadataReader.readEmbeddedArtUri(file) else null
                    documentFiles += if (artUri != null) file.copy(artUri = artUri) else file
                }
                DocumentAudioOutcome.TooShort -> excludedShort++
                DocumentAudioOutcome.UnknownDuration -> unknownDuration++
                DocumentAudioOutcome.Unreadable -> readFailures++
            }
            step(document.displayPath)
        }

        HybridAudioScanResult(
            files = repaired + documentFiles.withSharedAlbums(repaired),
            mediaStoreMode = mode,
            mediaStoreFailureClass = failureClass,
            mediaStoreMatched = paired.size,
            mediaStoreUnmatched = unmatchedRows,
            documentReads = reads,
            reusedFromIndex = reused,
            readFailures = readFailures,
            excludedShort = excludedShort,
            unknownDuration = unknownDuration,
        )
    }

    /**
     * Stored tags can stand in for a fresh read only when size and modification time are both
     * known and unchanged, and the stored artwork does not depend on MediaStore (which needs the
     * audio permission this read path may not have). Otherwise correctness wins over the cache.
     */
    private fun canReuse(previous: TrackEntity, document: SafDocument): Boolean =
        document.sizeBytes > 0L &&
            document.lastModifiedMs > 0L &&
            previous.fileSizeBytes == document.sizeBytes &&
            previous.sourceLastModifiedMs == document.lastModifiedMs &&
            previous.artUri?.startsWith(MEDIA_STORE_URI_PREFIX) != true

    /**
     * Gives document-read tracks the album ID (and artwork, when they have none) of a
     * MediaStore-paired album with the same title and artist, so one album is not split in two
     * when MediaStore indexed only some of its files.
     */
    private fun List<ScannedAudioFile>.withSharedAlbums(pairedFiles: List<ScannedAudioFile>): List<ScannedAudioFile> {
        if (isEmpty() || pairedFiles.isEmpty()) return this
        val albums = pairedFiles
            .groupBy { albumKey(it.albumTitle, it.artistName) }
            .mapValues { (_, files) -> files.map { it.albumId to it.artUri }.distinct() }
            .filterValues { it.map { (albumId, _) -> albumId }.distinct().size == 1 }
        return map { file ->
            val (albumId, artUri) = albums[albumKey(file.albumTitle, file.artistName)]?.first() ?: return@map file
            file.copy(albumId = albumId, artUri = file.artUri ?: artUri)
        }
    }

    private fun albumKey(album: String, artist: String): String =
        "${album.lowercase(Locale.ROOT)}\u0000${artist.lowercase(Locale.ROOT)}"

    private companion object {
        /** MediaStore-served URIs need the audio permission to open. */
        const val MEDIA_STORE_URI_PREFIX = "content://media/"
    }
}
