package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Turns a document and the tags read from it into a library track, applying the same inclusion
 * rule MediaStore applies to its own rows.
 *
 * Pure Kotlin so the duration boundary and the fallbacks are unit-testable without a device.
 */
object DocumentAudioFileFactory {

    /**
     * Conventional audio must be **strictly longer** than this to be indexed, exactly like
     * `MediaStoreColumns.TRACK_SELECTION` (`DURATION > 30000`): ringtones, notification sounds
     * and voice snippets stay out whether a file is found through MediaStore or the folder walk.
     */
    const val MIN_DURATION_EXCLUSIVE_MS: Long = 30_000L

    private const val UNKNOWN_ARTIST = "Unknown Artist"
    /** Album title given to files with no album tag; such files never share a cover. */
    internal const val UNKNOWN_ALBUM = "Unknown Album"

    /**
     * Builds the track for [document], or explains why it is not indexed.
     *
     * @param document Conventional audio document found by the folder walk.
     * @param tags Tags read from the document, or `null` when it could not be opened.
     * @return [DocumentAudioOutcome.Included] with a track whose content URI is the document URI,
     *   or the reason it was left out.
     */
    fun create(document: SafDocument, tags: DocumentAudioTags?): DocumentAudioOutcome {
        if (tags == null) return DocumentAudioOutcome.Unreadable
        val durationMs = tags.durationMs?.takeIf { it > 0L } ?: return DocumentAudioOutcome.UnknownDuration
        if (durationMs <= MIN_DURATION_EXCLUSIVE_MS) return DocumentAudioOutcome.TooShort

        val title = tags.title?.trim()?.takeIf(String::isNotEmpty) ?: document.displayName.substringBeforeLast('.')
        val artist = tags.artist?.trim()?.takeIf(String::isNotEmpty) ?: UNKNOWN_ARTIST
        val album = tags.album?.trim()?.takeIf(String::isNotEmpty) ?: UNKNOWN_ALBUM
        val albumArtist = tags.albumArtist?.trim()?.takeIf(String::isNotEmpty) ?: artist
        val mimeType = document.mimeType.takeIf { it.startsWith("audio/") }
            ?: tags.mimeType?.takeIf(String::isNotBlank)
            ?: document.mimeType

        return DocumentAudioOutcome.Included(
            ScannedAudioFile(
                id = SyntheticTrackIds.forDocumentKey(document.documentKey),
                title = title,
                artistId = SyntheticTrackIds.forName(artist),
                artistName = artist,
                // Keyed by album artist as well as title so two different "Greatest Hits" never
                // share one album row.
                albumId = SyntheticTrackIds.forName("$album\u0000$albumArtist"),
                albumTitle = album,
                durationMs = durationMs,
                contentUri = document.documentUri,
                filePath = document.displayPath,
                trackNumber = tags.trackNumber.coerceAtLeast(0),
                discNumber = tags.discNumber.takeIf { it > 0 } ?: 1,
                mimeType = mimeType,
                fileSizeBytes = document.sizeBytes,
                // Raw mtime in seconds, or 0: the identity reconciler resolves the library-relative
                // "added" date, because only it can see the previous index.
                dateAdded = if (document.lastModifiedMs > 0L) document.lastModifiedMs / 1_000L else 0L,
                year = tags.year,
                artUri = null,
                sampleRateHz = tags.sampleRateHz,
                bitDepth = tags.bitDepth,
                genre = tags.genre,
                composer = tags.composer,
                documentKey = document.documentKey,
                mediaStoreKey = MediaStoreFileKey.of(document),
                sourceLastModifiedMs = document.lastModifiedMs,
                rootKey = document.folder.rootKey,
                bitrateKbps = tags.bitrateKbps,
            )
        )
    }
}
