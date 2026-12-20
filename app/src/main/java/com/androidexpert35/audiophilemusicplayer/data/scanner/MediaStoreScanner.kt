package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.ContentUris
import android.provider.MediaStore
import androidx.core.net.toUri
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional MediaStore accelerator for the granted music folders: reads indexed tags for folders
 * with verified MediaStore coordinates, using optimised column projections.
 *
 * It is only used when the audio permission is held, and only through [HybridAudioScanner],
 * which pairs every row with a document found by the folder walk. Unpaired rows are never
 * added to the library, and every paired track plays from its document URI.
 *
 * The query is always restricted to the folders the user authorised. Scanning the
 * whole external volume is deliberately not supported: it pulled in every audio file
 * on the device — messenger voice notes above all — and drowned the real library in
 * clips the user never asked to see.
 *
 * After rows are paired with documents, any track whose artist or year
 * fields contain MediaStore sentinel / blank values is re-read via
 * [MetadataFallbackReader]. This two-pass strategy ensures that files tagged
 * with **ID3v2.2** — whose 3-character frame identifiers (`TP1`, `TYE`, `TAL`,
 * `PIC`) are not fully recognised by Android's Stagefright ID3 parser — still
 * surface correct metadata in the library rather than showing `<unknown>`.
 *
 * All queries run on the injected [IoDispatcher] to keep the main thread free.
 *
 * @property contentResolver System content resolver for MediaStore queries.
 * @property fallbackReader Secondary metadata reader used for ID3v2.2 / mixed-tag files.
 * @property albumArtProbe Tells whether MediaStore's album-art URI really serves a cover.
 * @property ioDispatcher Background dispatcher for blocking cursor operations.
 */
@Singleton
class MediaStoreScanner @Inject constructor(
    private val contentResolver: ContentResolver,
    private val fallbackReader: MetadataFallbackReader,
    private val albumArtProbe: MediaStoreAlbumArtProbe,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    /**
     * Reads the MediaStore rows inside the granted folders that have verified coordinates.
     *
     * MediaStore is only an accelerator: the caller pairs each row with a document found by the
     * folder walk, keeps the row's tags for that document and discards rows nothing matches. The
     * returned rows therefore still carry their MediaStore content URI; it is replaced by the
     * document URI once paired.
     *
     * @param folders Granted folders of the current scan. Folders without a
     *   [MusicFolderScope.mediaStoreLocation] are ignored; when none has one, no query is issued
     *   and an empty list is returned — the scan never falls back to the whole device.
     * @return Raw rows with [ScannedAudioFile.mediaStoreId] and
     *   [ScannedAudioFile.mediaStoreKey] set, ordered by title.
     * @throws IOException When MediaStore returns no cursor: that means it could not answer,
     *   not that the folders hold no music.
     * @throws SecurityException When the audio permission is missing or was revoked.
     * @throws IllegalArgumentException When the platform rejects the projection.
     */
    // SAMPLERATE and BITS_PER_SAMPLE are T Extensions SDK symbols; the underlying columns
    // exist on all Android 12+ (API 31+) devices and minSdk = 33 guarantees availability.
    @SuppressLint("NewApi")
    suspend fun queryAudioRows(folders: List<MusicFolderScope>): List<ScannedAudioFile> = withContext(ioDispatcher) {
        // Only folders with verified MediaStore coordinates can be filtered here. Opaque or
        // unmapped trees are read through their document grant instead; an empty list must
        // never reach the query builder, which would otherwise have nothing to scope by.
        val locations = folders.mapNotNull(MusicFolderScope::mediaStoreLocation).distinct()
        if (locations.isEmpty()) return@withContext emptyList()

        val files = mutableListOf<ScannedAudioFile>()

        val cursor = contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            MediaStoreColumns.TRACK_PROJECTION,
            MediaStoreColumns.trackSelectionForFolders(locations),
            MediaStoreColumns.trackSelectionArgsForFolders(locations),
            MediaStoreColumns.TRACK_SORT_ORDER
        ) ?: throw IOException("MediaStore audio query returned no cursor")
        cursor.use {
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID))
                // Preserve MediaStore's raw value (including the "<unknown>" sentinel) so
                // needsFallback() can detect ID3v2.2-affected files precisely.
                val title = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)) ?: "Unknown"
                val artistName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)) ?: ""
                val rawArtistId = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID))
                val artistId = rawArtistId.takeIf { it > 0L } ?: artistName.hashCode().toLong()
                val albumTitle = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)) ?: ""
                val albumId = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID))
                val durationMs = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION))
                val dataPath = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)).orEmpty()
                val displayName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)).orEmpty()
                val relativePath = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)).orEmpty()
                val volumeName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.VOLUME_NAME)).orEmpty()
                val size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE))
                val dateAdded = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED))
                val encodedTrackNumber = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK))
                val discNumber = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISC_NUMBER))
                val mimeType = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)).orEmpty()
                val year = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR))
                val genre = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.GENRE))
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val composer = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.COMPOSER))
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                // SAMPLERATE and BITS_PER_SAMPLE are available from API 31 (minSdk = 33).
                val sampleRateHz = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SAMPLERATE))
                val bitDepth = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.BITS_PER_SAMPLE))

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                ).toString()

                val filePath = dataPath.ifBlank {
                    buildString {
                        append(relativePath)
                        append(displayName)
                    }.ifBlank { displayName }
                }

                val albumArtUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(
                        "content://media/external/audio/albumart".toUri(),
                        albumId
                    ).toString()
                } else {
                    null
                }

                files += ScannedAudioFile(
                    id = id,
                    title = title,
                    artistId = artistId,
                    artistName = artistName,
                    albumId = albumId,
                    albumTitle = albumTitle,
                    durationMs = durationMs,
                    contentUri = contentUri,
                    filePath = filePath,
                    trackNumber = encodedTrackNumber % 1000,
                    discNumber = if (discNumber > 0) discNumber else (encodedTrackNumber / 1000).coerceAtLeast(1),
                    mimeType = mimeType,
                    fileSizeBytes = size,
                    dateAdded = dateAdded,
                    year = year,
                    artUri = albumArtUri,
                    sampleRateHz = sampleRateHz,
                    bitDepth = bitDepth,
                    genre = genre,
                    composer = composer,
                    mediaStoreId = id,
                    mediaStoreKey = MediaStoreFileKey(volumeName, relativePath, displayName)
                        .takeIf { volumeName.isNotEmpty() && displayName.isNotEmpty() },
                )
            }
        }

        files
    }

    /**
     * Iterates the scan results and enriches any entry flagged by [MetadataFallbackReader]
     * with metadata read directly via [MediaMetadataRetriever], then resolves embedded
     * album art into a cache-backed `file://` URI when the MediaStore art cache is absent.
     *
     * Every row with an album carries a MediaStore album-art URI, even when MediaStore holds
     * no picture for it (ID3v2.2 `PIC` frames), so the URI is probed once per album
     * ([MediaStoreAlbumArtProbe]) before a track that is opened anyway extracts the embedded
     * cover. Tracks keep trying until one of them has a picture; the recovered `file://` cover
     * then replaces the empty MediaStore URI on every track of that album.
     *
     * Runs after the rows were paired with documents, so every fallback read goes through the
     * document URI and works without the audio permission.
     *
     * Reads run [DOCUMENT_READ_PARALLELISM] at a time and the result keeps the input order.
     *
     * @param files Paired MediaStore rows.
     * @param onProgress Invoked after each file is visited (whether or not it needed the
     *   fallback read) so callers can render step-by-step scan progress; calls never overlap.
     * @return The rows in the same order, ID3v2.2-affected entries replaced by enriched copies.
     */
    suspend fun applyMetadataFallback(
        files: List<ScannedAudioFile>,
        onProgress: (processed: Int, total: Int, filePath: String) -> Unit
    ): List<ScannedAudioFile> = withContext(ioDispatcher) {
        // Per album: whether MediaStore serves its cover (probed at most once), and the cover
        // recovered from an embedded picture. One cache file is written per album; concurrent
        // tries for one album take turns in the reader.
        val mediaStoreArtResolves = ConcurrentHashMap<Long, Boolean>()
        val recoveredArt = ConcurrentHashMap<Long, String>()
        // The probe is a Binder call: never run it under a map lock. A rare duplicate probe
        // from two workers on the same album is harmless.
        fun mediaStoreArtResolves(albumId: Long, artUri: String): Boolean =
            mediaStoreArtResolves[albumId]
                ?: albumArtProbe.resolves(artUri).also { mediaStoreArtResolves.putIfAbsent(albumId, it) }
        val total = files.size
        val progressLock = Any()
        var processed = 0

        val enrichedFiles = files.mapBounded { file ->
            // Recover missing text metadata (artist, album, year, title) from the raw file and,
            // when the MediaStore art cache likely has no entry for this album (same root cause:
            // ID3v2.2 PIC frame), its embedded cover — both in one open of the document.
            val result = if (fallbackReader.needsFallback(file)) {
                val mediaStoreArt = file.artUri
                // Only rows with the ID3v2.2 signature (artist MediaStore could not read) are
                // probed: a probe may make MediaStore build a thumbnail, and every lossy track
                // without a cached bitrate also needs the fallback read on a first scan.
                val extractArtwork = file.albumId > 0L && file.hasUnreadArtist() &&
                    !recoveredArt.containsKey(file.albumId) &&
                    (mediaStoreArt == null || !mediaStoreArtResolves(file.albumId, mediaStoreArt))
                fallbackReader.readTextMetadata(file, extractArtwork).also { enriched ->
                    val art = enriched.artUri
                    if (extractArtwork && art != null && art != mediaStoreArt) recoveredArt.putIfAbsent(file.albumId, art)
                }
            } else {
                file
            }
            synchronized(progressLock) { onProgress(++processed, total, file.filePath) }
            result
        }

        // Final sentinel clean-up: replace any remaining MediaStore "<unknown>" or blank
        // values with human-friendly fallback strings for tracks where even the retriever
        // could not recover the field (e.g. truly untagged files).
        enrichedFiles.map { enriched ->
            // An album whose MediaStore cover is empty takes the recovered one on every track.
            val recovered = recoveredArt[enriched.albumId]
            val f = if (recovered != null && enriched.artUri != recovered &&
                (enriched.artUri == null || mediaStoreArtResolves[enriched.albumId] == false)
            ) {
                enriched.copy(artUri = recovered)
            } else {
                enriched
            }
            val needsSentinelClean = f.artistName == "<unknown>" || f.artistName.isBlank() ||
                f.albumTitle == "<unknown>" || f.albumTitle.isBlank()
            if (needsSentinelClean) {
                f.copy(
                    artistName = f.artistName.takeUnless { it == "<unknown>" || it.isBlank() } ?: "Unknown Artist",
                    albumTitle = f.albumTitle.takeUnless { it == "<unknown>" || it.isBlank() } ?: DocumentAudioFileFactory.UNKNOWN_ALBUM,
                )
            } else {
                f
            }
        }
    }

    /** `true` when MediaStore could not read the artist: the ID3v2.2 signature. */
    private fun ScannedAudioFile.hasUnreadArtist(): Boolean =
        artistName == MEDIA_STORE_UNKNOWN || artistName.isBlank()

    private companion object {
        /** MediaStore's sentinel for a tag it could not read. */
        const val MEDIA_STORE_UNKNOWN = "<unknown>"
    }
}
