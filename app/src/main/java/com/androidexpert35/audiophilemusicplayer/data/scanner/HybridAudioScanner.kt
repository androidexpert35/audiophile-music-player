package com.androidexpert35.audiophilemusicplayer.data.scanner

import com.androidexpert35.audiophilemusicplayer.data.local.entity.TrackEntity
import com.androidexpert35.audiophilemusicplayer.data.mapper.toScannedAudioFile
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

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
        val progressLock = Any()
        var processed = 0
        // Reads finish on several threads; progress is still reported one file at a time.
        fun step(path: String) = synchronized(progressLock) { onProgress(++processed, total, path) }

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
                val previous = previousByDocumentKey[document.documentKey]
                val cachedBitrate = previous?.takeIf { isUnchanged(it, document) }?.bitrateKbps
                paired += row.copy(
                    contentUri = document.documentUri,
                    documentKey = document.documentKey,
                    sourceLastModifiedMs = document.lastModifiedMs,
                    rootKey = document.folder.rootKey,
                    bitrateKbps = cachedBitrate,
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
        // Reads run DOCUMENT_READ_PARALLELISM at a time; results come back in walk order and the
        // counters are tallied afterwards, so the catalogue is identical to a sequential pass.
        // Each track tries to extract its album's cover until one of them finds a picture; a
        // first track without one must not stop its siblings from being tried. Concurrent tries
        // for one album take turns in the reader, which reuses the file once it is written.
        val artFoundAlbums: MutableSet<Long> = ConcurrentHashMap.newKeySet()
        // Siblings share one cover file: stat each stored URI once per scan.
        val liveArt = ConcurrentHashMap<String, Boolean>()
        val outcomes = unpaired.mapBounded { document ->
            val previous = previousByDocumentKey[document.documentKey]
            val outcome = if (previous != null && canReuse(previous, document, liveArt)) {
                // A reused live cover means the album needs no further extraction.
                if (previous.artUri != null && previous.albumId != 0L &&
                    previous.albumTitle != DocumentAudioFileFactory.UNKNOWN_ALBUM
                ) {
                    artFoundAlbums += previous.albumId
                }
                DocumentResult.Reused(
                    previous.toScannedAudioFile().copy(
                        contentUri = document.documentUri,
                        filePath = document.displayPath,
                        // Raw mtime, like a fresh read; the reconciler keeps the stored first-seen date.
                        dateAdded = document.lastModifiedMs / 1_000L,
                        documentKey = document.documentKey,
                        mediaStoreKey = MediaStoreFileKey.of(document),
                        sourceLastModifiedMs = document.lastModifiedMs,
                        rootKey = document.folder.rootKey,
                    )
                )
            } else {
                // The cover is extracted in the same open of the file as the tags.
                val tags = metadataReader.readDocumentTags(document.documentUri, document.displayName, document.mimeType) { read ->
                    // Untagged files share one synthetic album id across unrelated folders and
                    // would reuse each other's cached `album_<id>.jpg`: never extract for them.
                    (DocumentAudioFileFactory.create(document, read) as? DocumentAudioOutcome.Included)
                        ?.file
                        ?.takeUnless { it.albumTitle == DocumentAudioFileFactory.UNKNOWN_ALBUM }
                        ?.albumId
                        ?.takeUnless(artFoundAlbums::contains)
                }
                val read = DocumentAudioFileFactory.create(document, tags)
                if (tags?.embeddedArtUri != null && read is DocumentAudioOutcome.Included) {
                    artFoundAlbums += read.file.albumId
                }
                DocumentResult.Read(read, tags?.embeddedArtUri)
            }
            step(document.displayPath)
            outcome
        }

        val documentFiles = ArrayList<ScannedAudioFile>(outcomes.size)
        var reads = 0
        var reused = 0
        var readFailures = 0
        var excludedShort = 0
        var unknownDuration = 0
        for (result in outcomes) {
            when (result) {
                is DocumentResult.Reused -> {
                    reused++
                    documentFiles += result.file
                }
                is DocumentResult.Read -> {
                    reads++
                    when (val outcome = result.outcome) {
                        is DocumentAudioOutcome.Included -> documentFiles +=
                            result.artUri?.let { outcome.file.copy(artUri = it) } ?: outcome.file
                        DocumentAudioOutcome.TooShort -> excludedShort++
                        DocumentAudioOutcome.UnknownDuration -> unknownDuration++
                        DocumentAudioOutcome.Unreadable -> readFailures++
                    }
                }
            }
        }

        HybridAudioScanResult(
            // Only the tracks that found the album's cover carry it; spread it to the others
            // (a reused track's dead cached cover is never spread).
            files = (repaired + documentFiles.withSharedAlbums(repaired)).withAlbumCoverOnEveryTrack(),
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
     * audio permission this read path may not have) nor points at an extracted cover the OS has
     * since evicted from the cache directory (reading the file again extracts it anew).
     * Otherwise correctness wins over the cache.
     */
    private fun canReuse(previous: TrackEntity, document: SafDocument, liveArt: MutableMap<String, Boolean>): Boolean {
        val art = previous.artUri
        return isUnchanged(previous, document) &&
            (AudioCodec.fromMimeType(previous.mimeType).isLossless || previous.bitrateKbps != null) &&
            art?.startsWith(MEDIA_STORE_URI_PREFIX) != true &&
            (art == null || liveArt.getOrPut(art) { art.isLiveArtUri() })
    }

    private fun isUnchanged(previous: TrackEntity, document: SafDocument): Boolean =
        document.sizeBytes > 0L &&
            document.lastModifiedMs > 0L &&
            previous.fileSizeBytes == document.sizeBytes &&
            previous.sourceLastModifiedMs == document.lastModifiedMs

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

    /** What happened to one unpaired document, tallied in walk order after the parallel pass. */
    private sealed interface DocumentResult {
        /** Unchanged since the last scan: stored tags reused, file not opened. */
        data class Reused(val file: ScannedAudioFile) : DocumentResult

        /** Opened and read; [artUri] is the cover extracted in the same read, if any. */
        data class Read(val outcome: DocumentAudioOutcome, val artUri: String?) : DocumentResult
    }

    private companion object {
        /** MediaStore-served URIs need the audio permission to open. */
        const val MEDIA_STORE_URI_PREFIX = "content://media/"
    }
}
