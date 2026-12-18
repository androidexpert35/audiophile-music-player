package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.content.ContentResolver
import android.net.Uri
import com.androidexpert35.audiophilemusicplayer.data.local.entity.ImportedPlaylistEntity
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Supplementary scanner that discovers `.m3u` / `.m3u8` playlist files inside the folders
 * the user granted as music locations, so playlists a listener already has on disk (e.g. a
 * `Music/Playlist` folder synced from another player) surface in the app automatically.
 *
 * **Why a separate scanner is needed:**
 * Android's system media scanner never registers `.m3u`/`.m3u8` as an audio MIME type, so
 * these files never appear as `MediaStore` rows regardless of folder scope — the same reason
 * [DsdFileScanner] exists for `.dsf`/`.dff`. The playlist documents come from the single
 * per-scan [SafTreeWalker] pass; this scanner only reads and resolves them.
 *
 * **Track resolution:**
 * Each non-comment line in a playlist is a path — absolute, or relative to the playlist
 * file's own folder — rather than a `content://` URI. Entries are matched against the
 * [ScannedAudioFile] records of the same scan pass after identities were reconciled (MediaStore
 * `DATA` paths for MediaStore-matched files, folder-relative display paths otherwise) by
 * normalized path comparison, falling back to a suffix match and finally an unambiguous
 * filename match. Unresolved entries are skipped — a playlist referencing one moved or deleted
 * file still shows its other tracks.
 *
 * @property contentResolver Resolver used to open playlist documents.
 * @property ioDispatcher Background dispatcher for all blocking I/O operations.
 */
@Singleton
class M3uFileScanner @Inject constructor(
    private val contentResolver: ContentResolver,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    /**
     * Reads every playlist found by the shared [SafTreeWalker] pass and resolves its entries
     * against the final track list of the same scan.
     *
     * The tree is not walked again here. Playlists are resolved only after the audio sources
     * have been merged and track identities reconciled, so each entry points at the content URI
     * the committed catalogue will actually hold. User playlist files are only read, never
     * rewritten.
     *
     * @param documents Playlist references from [SafWalkResult.playlists]. An empty list
     *   yields an empty result — there is no whole-device fallback.
     * @param scannedFiles Final audio files of the same scan pass (conventional and DSD), used
     *   to resolve each playlist entry's path to a content URI.
     * @return List of [ImportedPlaylistEntity] records, one per readable playlist file
     *   (playlists without resolvable entries are still recorded).
     */
    suspend fun scanPlaylists(
        documents: List<SafDocument>,
        scannedFiles: List<ScannedAudioFile>,
    ): List<ImportedPlaylistEntity> = withContext(ioDispatcher) {
        val index = TrackPathIndex(scannedFiles)
        val results = ArrayList<ImportedPlaylistEntity>(documents.size)
        for (document in documents) {
            coroutineContext.ensureActive()
            scanSinglePlaylist(
                documentUriString = document.documentUri,
                displayName = document.displayName,
                parentDisplayPath = document.parentDisplayPath,
                rootKey = document.folder.rootKey,
                lastModifiedMs = document.lastModifiedMs,
                index = index,
            )?.let { results += it }
        }
        results
    }

    /**
     * Reads and parses one playlist document, resolving its entries via [index].
     *
     * @param documentUriString Document URI of the playlist, reused as its stable ID.
     * @param displayName File name including extension.
     * @param parentDisplayPath Path of the playlist's containing folder, used to resolve
     *   relative entries.
     * @param rootKey Identity of the granted folder holding the playlist, preferred when an
     *   entry matches tracks on several folders.
     * @param lastModifiedMs Document modification time reported by the provider.
     * @return Populated [ImportedPlaylistEntity], or `null` if the document can't be read.
     */
    private fun scanSinglePlaylist(
        documentUriString: String,
        displayName: String,
        parentDisplayPath: String,
        rootKey: String,
        lastModifiedMs: Long,
        index: TrackPathIndex,
    ): ImportedPlaylistEntity? = runCatching {
        val lines = contentResolver.openInputStream(Uri.parse(documentUriString))
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readLines() }
            ?: return@runCatching null

        val name = lines.firstOrNull { it.startsWith(PLAYLIST_NAME_PREFIX) }
            ?.removePrefix(PLAYLIST_NAME_PREFIX)
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: displayName.substringBeforeLast('.')

        val trackUris = lines
            .filter { line -> line.isNotBlank() && !line.startsWith("#") }
            .mapNotNull { entry -> index.resolve(entry.trim(), parentDisplayPath, rootKey) }

        ImportedPlaylistEntity(
            documentUri = documentUriString,
            name = name,
            trackUris = trackUris,
            lastModifiedMs = lastModifiedMs,
        )
    }.getOrNull()

    /**
     * Resolves playlist entry paths against the audio files discovered in the same scan
     * pass, using progressively looser matching.
     *
     * Internal (rather than private) so its matching rules are directly unit-testable without
     * driving the `DocumentsContract` tree walk.
     */
    internal class TrackPathIndex(scannedFiles: List<ScannedAudioFile>) {

        private data class Candidate(val segments: List<String>, val contentUri: String, val rootKey: String?)

        private val candidates: List<Candidate> = scannedFiles.map { file ->
            Candidate(segments(file.filePath), file.contentUri, file.rootKey)
        }

        private val contentUris: Set<String> = scannedFiles.mapTo(mutableSetOf()) { it.contentUri }

        /**
         * Resolves one playlist entry line to a content URI.
         *
         * @param entry Raw playlist line (a path, or occasionally already a URI).
         * @param parentDisplayPath Directory the playlist file lives in, used to resolve a
         *   relative [entry].
         * @param rootKey Identity of the granted folder holding the playlist. When an entry
         *   matches tracks in several folders (the same path on two cards), the track in the
         *   playlist's own folder wins; without one, the first match is kept as before.
         * @return The matching track's content URI, or `null` if no confident match exists.
         */
        fun resolve(entry: String, parentDisplayPath: String, rootKey: String? = null): String? {
            if (entry in contentUris) return entry

            val normalizedEntry = entry.replace('\\', '/')
            val entrySegments = if (normalizedEntry.startsWith("/")) {
                segments(normalizedEntry)
            } else {
                segments(if (parentDisplayPath.isEmpty()) normalizedEntry else "$parentDisplayPath/$normalizedEntry")
            }
            if (entrySegments.isEmpty()) return null

            // Exact path match (e.g. both sides are absolute MediaStore DATA paths).
            candidates.filter { it.segments.equalsIgnoreCase(entrySegments) }
                .preferRoot(rootKey)
                ?.let { return it.contentUri }

            // Suffix match: one side (typically the relative entry) trails the other
            // (typically an absolute MediaStore path), in either direction.
            candidates.filter { candidate ->
                endsWith(candidate.segments, entrySegments) || endsWith(entrySegments, candidate.segments)
            }.preferRoot(rootKey)?.let { return it.contentUri }

            // Filename-only fallback, only when it uniquely identifies one candidate —
            // an ambiguous filename is left unresolved rather than risking the wrong track.
            val entryFileName = entrySegments.last()
            val filenameMatches = candidates.filter { candidate ->
                candidate.segments.lastOrNull()?.equals(entryFileName, ignoreCase = true) == true
            }
            return filenameMatches.singleOrNull()?.contentUri
        }

        /** Picks the candidate in the playlist's own folder when several match, else the first. */
        private fun List<Candidate>.preferRoot(rootKey: String?): Candidate? {
            if (size <= 1 || rootKey == null) return firstOrNull()
            return firstOrNull { it.rootKey == rootKey } ?: first()
        }

        /**
         * Splits a path into normalized segments, collapsing `.` and `..` — extended-M3U
         * entries commonly climb out of the playlist's own folder (`../Artist/Song.flac`),
         * and leaving those segments unresolved would defeat the suffix match below.
         */
        private fun segments(path: String): List<String> {
            val stack = ArrayDeque<String>()
            for (segment in path.replace('\\', '/').split('/')) {
                when (segment) {
                    "", "." -> Unit
                    ".." -> if (stack.isNotEmpty()) stack.removeLast() else Unit
                    else -> stack.addLast(segment)
                }
            }
            return stack
        }

        private fun List<String>.equalsIgnoreCase(other: List<String>): Boolean =
            size == other.size && indices.all { i -> this[i].equals(other[i], ignoreCase = true) }

        private fun endsWith(longer: List<String>, shorter: List<String>): Boolean =
            longer.size >= shorter.size &&
                longer.takeLast(shorter.size).let { tail ->
                    tail.indices.all { i -> tail[i].equals(shorter[i], ignoreCase = true) }
                }
    }

    private companion object {
        private const val PLAYLIST_NAME_PREFIX = "#PLAYLIST:"
    }
}
