package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.annotation.SuppressLint
import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides a best-effort metadata fallback for audio files whose tags were not
 * fully parsed by Android's MediaStore indexer, and reads the tags of files the
 * library knows only through their document URI ([readDocumentTags]): folders scanned
 * without the audio permission, opaque providers, or files MediaStore has not indexed.
 * Every read opens the document through the folder grant and releases the retriever.
 *
 * **Why this is needed**
 *
 * Android's MediaStore uses the Stagefright media framework to index MP3 metadata.
 * Stagefright reliably handles ID3v2.3 and ID3v2.4 frames but has well-documented
 * incomplete support for **ID3v2.2**, which uses entirely different 3-character frame
 * identifiers:
 *
 * | Metadata   | ID3v2.2 frame | ID3v2.3/v2.4 frame |
 * |------------|---------------|--------------------|
 * | Artist     | `TP1`         | `TPE1`             |
 * | Album      | `TAL`         | `TALB`             |
 * | Year       | `TYE`         | `TYER` / `TDRC`   |
 * | Title      | `TT2`         | `TIT2`             |
 * | Album Art  | `PIC`         | `APIC`             |
 *
 * When MediaStore encounters those 3-char frames — or a file that mixes v2.2 and
 * v2.3 tags in the same ID3 header — it returns empty strings or zero values and
 * writes no album-art entry to the system album-art cache. The result is `<unknown>`
 * artist, missing year, and a broken album-art URI for otherwise well-tagged files.
 *
 * This reader calls [MediaMetadataRetriever] directly on the file's content URI at
 * scan time, bypassing the cached database. It covers incomplete tags and unprobed
 * lossy bitrates; unchanged documents reuse previously indexed bitrate metadata.
 *
 * For album art, `cacheEmbeddedArt` extracts the raw embedded picture bytes via
 * [MediaMetadataRetriever.getEmbeddedPicture] and writes them to a private JPEG file
 * in the app's cache directory. The returned `file://` URI can be stored in Room
 * and loaded by Coil as a first-class local source.
 *
 * @property context Application context used to open content URIs and resolve the cache directory.
 */
@Singleton
class MetadataFallbackReader @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    /**
     * Sentinel string that Android's MediaStore stores for an unknown artist.
     * Matching against this constant, rather than our own "Unknown Artist" default,
     * avoids triggering the fallback on files that were legitimately untagged by the user.
     */
    private val mediaStoreSentinelArtist = "<unknown>"

    /**
     * Striped locks serialising cover extraction per album (see [cacheEmbeddedArt]). A fixed
     * array keeps memory bounded however many albums the library has.
     */
    private val artLocks = Array(ART_LOCK_STRIPES) { Any() }

    /**
     * Returns `true` when the given [ScannedAudioFile] needs a metadata probe:
     * - The artist is the raw MediaStore sentinel `<unknown>` (blank/null is already
     *   guarded in the caller), **or**
     * - The lossy encoded bitrate has not been probed, **or**
     * - The year is missing (`0`). This is common for Vorbis-commented FLAC files:
     *   MediaStore can retain their artist and album while failing to surface the
     *   `DATE` tag in its `YEAR` column.
     *
     * @param file The scan result to evaluate.
     * @return `true` if the fallback reader should be consulted for this track.
     */
    fun needsFallback(file: ScannedAudioFile): Boolean =
        needsTextFallback(file) ||
            (file.bitrateKbps == null && !AudioCodec.fromMimeType(file.mimeType).isLossless)

    private fun needsTextFallback(file: ScannedAudioFile): Boolean =
        file.artistName == mediaStoreSentinelArtist || file.artistName.isBlank() || file.year == 0

    /**
     * Fills in missing text and encoded bitrate metadata for a [ScannedAudioFile] using
     * [MediaMetadataRetriever] as a secondary read path.
     *
     * The retriever is opened, queried for title/artist/album/year/genre/composer, then
     * immediately released — no long-lived handles are kept. Fields already
     * populated by MediaStore are left untouched.
     *
     * @param file The [ScannedAudioFile] whose text fields should be enriched.
     * @return A copy of [file] with blank/sentinel fields replaced by
     *   retriever-sourced values, or the original [file] if the retriever fails.
     */
    fun readTextMetadata(file: ScannedAudioFile, extractArtwork: Boolean = false): ScannedAudioFile {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = file.contentUri.toUri()
            retriever.setDataSource(context, uri)
            val bitrate = file.bitrateKbps ?: retriever.encodedBitrateKbps(file.mimeType)
            // Same retriever session as the tags: the document is opened and parsed once.
            val artUri = if (extractArtwork) retriever.cacheEmbeddedArt(file.albumId) else null

            // A bitrate-only probe must not replace already valid MediaStore text tags.
            if (!needsTextFallback(file)) {
                return file.copy(bitrateKbps = bitrate, artUri = artUri ?: file.artUri)
            }

            val artist = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() && it != mediaStoreSentinelArtist }

            val album = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() && it != mediaStoreSentinelArtist }

            val title = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }

            val retrieverYear = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                .let(FlacVorbisCommentParser::parseYear)
            val year = retrieverYear ?: readFlacVorbisYear(file)
            val genre = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val composer = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            // Only copy() when at least one field was recovered to avoid unnecessary allocation.
            if (artist == null && album == null && title == null && year == null && genre == null &&
                composer == null && artUri == null && bitrate == file.bitrateKbps
            ) {
                file
            } else {
                file.copy(
                    title = title ?: file.title,
                    artistName = artist ?: file.artistName,
                    albumTitle = album ?: file.albumTitle,
                    year = year ?: file.year,
                    genre = genre ?: file.genre,
                    composer = composer ?: file.composer,
                    artUri = artUri ?: file.artUri,
                    bitrateKbps = bitrate,
                )
            }
        } catch (_: Exception) {
            // If the retriever fails (corrupted file, permission revoked mid-scan, etc.),
            // silently return the original scan result so the library scan is not aborted.
            file
        } finally {
            // Always release the retriever to free the native file handle immediately.
            runCatching { retriever.release() }
        }
    }

    /**
     * Reads every tag the library needs from an audio document that has no MediaStore row.
     *
     * Used for files in folders MediaStore cannot describe (opaque providers, missing audio
     * permission, files MediaStore never indexed). The retriever opens the document URI through
     * the folder grant, is queried once and is always released; nothing is copied to the cache.
     *
     * @param contentUri Document URI of the file.
     * @param displayName File name, used to recognise FLAC for the Vorbis year fallback.
     * @param mimeType Provider MIME type, used for the same check.
     * @param artworkAlbumId Given the tags just read, returns the album whose cover should be
     *   extracted from this document, or `null` to skip it. The cover is read in the same
     *   retriever session as the tags, so the document is opened only once.
     * @return The tags, or `null` when the document cannot be opened or parsed at all. A file
     *   that opens but lacks tags returns an instance with empty fields.
     */
    // SAMPLERATE and BITS_PER_SAMPLE keys exist from API 31; minSdk = 33.
    @SuppressLint("NewApi")
    fun readDocumentTags(
        contentUri: String,
        displayName: String,
        mimeType: String,
        artworkAlbumId: (DocumentAudioTags) -> Long? = { null },
    ): DocumentAudioTags? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, contentUri.toUri())
            fun text(key: Int): String? = retriever.extractMetadata(key)?.trim()?.takeIf { it.isNotEmpty() }
            fun number(key: Int): Int = text(key)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0

            val year = FlacVorbisCommentParser.parseYear(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR))
                ?: runCatching { readFlacVorbisYear(contentUri, displayName, mimeType) }.getOrNull()
                ?: 0
            val tags = DocumentAudioTags(
                title = text(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = text(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it != mediaStoreSentinelArtist },
                albumArtist = text(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = text(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it != mediaStoreSentinelArtist },
                trackNumber = number(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER),
                discNumber = number(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER),
                durationMs = text(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                year = year,
                genre = text(MediaMetadataRetriever.METADATA_KEY_GENRE),
                composer = text(MediaMetadataRetriever.METADATA_KEY_COMPOSER),
                sampleRateHz = number(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE),
                bitDepth = number(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE),
                mimeType = text(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                bitrateKbps = retriever.encodedBitrateKbps(text(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: mimeType),
            )
            val artUri = artworkAlbumId(tags)?.let { albumId -> retriever.cacheEmbeddedArt(albumId) }
            if (artUri != null) tags.copy(embeddedArtUri = artUri) else tags
        } catch (_: Exception) {
            // Unreadable or revoked document: reported as such so the scan can count it
            // separately from a file that was deliberately excluded.
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Writes the embedded picture of the document this retriever already has open to
     * `album_art/album_<albumId>.jpg` and returns its `file://` URI.
     *
     * Runs inside the caller's retriever session, so the cover never costs a second open of
     * the document. An existing cache file is reused without reading the picture. The bytes
     * go to a temporary file renamed into place, so a reader never sees a half-written cover.
     * Never throws: a missing or unreadable picture returns `null` and leaves the tags intact.
     *
     * Several tracks of one album may call this at once: when the first track tried has no
     * picture, its siblings must still be tried. A per-album lock makes them take turns, so
     * the first one with a picture writes the file and the others reuse it without reading
     * their own picture. The cache directory can be evicted by the OS; a later scan simply
     * extracts the cover again.
     */
    private fun MediaMetadataRetriever.cacheEmbeddedArt(albumId: Long): String? {
        val cacheFile = embeddedArtCacheFile(albumId)
        val partial = File(cacheFile.parentFile, "${cacheFile.name}.part")
        return synchronized(artLocks[Math.floorMod(albumId, artLocks.size.toLong()).toInt()]) {
            if (cacheFile.exists()) return@synchronized cacheFile.toURI().toString()
            try {
                val bytes = embeddedPicture ?: return@synchronized null
                cacheFile.parentFile?.mkdirs()
                partial.writeBytes(bytes)
                if (partial.renameTo(cacheFile) || cacheFile.exists()) cacheFile.toURI().toString() else null
            } catch (_: Exception) {
                null
            } finally {
                runCatching { partial.delete() }
            }
        }
    }

    /**
     * Returns the private cache [File] path used to store extracted album art for
     * the given [albumId].
     *
     * @param albumId MediaStore album identifier used as the filename discriminator.
     */
    private fun embeddedArtCacheFile(albumId: Long): File =
        File(context.cacheDir, "album_art/album_$albumId.jpg")

    /** Reads a FLAC's Vorbis DATE/YEAR tag when Android's metadata APIs omit it. */
    private fun readFlacVorbisYear(file: ScannedAudioFile): Int? =
        readFlacVorbisYear(file.contentUri, file.filePath, file.mimeType)

    /** Reads a FLAC's Vorbis DATE/YEAR tag from [contentUri] when the name or MIME says FLAC. */
    private fun readFlacVorbisYear(contentUri: String, name: String, mimeType: String): Int? {
        val isFlac = mimeType.equals("audio/flac", ignoreCase = true) ||
            name.endsWith(".flac", ignoreCase = true)
        if (!isFlac) return null

        return context.contentResolver
            .openInputStream(contentUri.toUri())
            ?.use(FlacVorbisCommentParser::readYear)
    }

    /** Reads the platform's encoded bitrate, rejecting out-of-range MP3 metadata. */
    private fun MediaMetadataRetriever.encodedBitrateKbps(mimeType: String): Int {
        val codec = AudioCodec.fromMimeType(mimeType)
        if (codec.isLossless) return 0
        val bps = runCatching {
            extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
        }.getOrNull() ?: return 0
        if (bps <= 0 || (codec == AudioCodec.MP3 && bps > 320_000)) return 0
        return bps / 1_000
    }

    private companion object {
        /** Number of [artLocks]; more than the parallel reads, so unrelated albums rarely wait. */
        const val ART_LOCK_STRIPES = 32
    }
}
