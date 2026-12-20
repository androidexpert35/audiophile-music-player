package com.androidexpert35.audiophilemusicplayer.data.scanner

import java.io.File
import java.net.URI

/**
 * Gives every track of an album the cover found on any one of its tracks.
 *
 * Both scan paths extract an album's embedded cover only once, on whichever track claims
 * the album first, so only that track gets an `artUri`. The others used to fall back to
 * the MediaStore album-art URI, which is often empty for these files, so any surface that
 * shows a single track (the Panoramica "Riprendi l'ascolto" hero, the mini-player, the
 * media notification) drew the placeholder; the album row, built from the album's first
 * track, lost its cover too whenever that track was not the one that claimed it.
 *
 * Only tracks with no usable `artUri` are filled, and only from tracks with the same album id.
 * A `file://` cover whose file is gone (extracted covers live in the evictable cache
 * directory) counts as no cover: it is never spread, and the track holding it takes a live
 * sibling cover or drops the dead URI.
 * Album ids may be negative (synthetic ids of document-scanned albums); `0` means no album.
 * Files without an album tag ([DocumentAudioFileFactory.UNKNOWN_ALBUM]) share one synthetic
 * id across unrelated folders, so they never share a cover. Order is preserved.
 *
 * @return The same files, in the same order, with missing covers filled per album.
 */
internal fun List<ScannedAudioFile>.withAlbumCoverOnEveryTrack(): List<ScannedAudioFile> {
    // Each distinct URI is checked against the filesystem once per call.
    val liveByUri = HashMap<String, Boolean>()
    fun ScannedAudioFile.liveArt(): String? =
        artUri?.takeIf { it.isNotBlank() && liveByUri.getOrPut(it) { it.isLiveArtUri() } }

    val coverByAlbum = HashMap<Long, String>()
    for (file in this) {
        val art = file.liveArt()
        if (art != null && file.canShareCover()) coverByAlbum.putIfAbsent(file.albumId, art)
    }
    return map { file ->
        val shared = if (file.canShareCover()) coverByAlbum[file.albumId] else null
        when {
            file.artUri.isNullOrBlank() -> shared?.let { file.copy(artUri = it) } ?: file
            file.liveArt() != null -> file
            // Dead cached cover: replace it with a live sibling cover, or drop it.
            else -> file.copy(artUri = shared)
        }
    }
}

/**
 * `true` unless this is a `file://` URI whose file no longer exists.
 *
 * Extracted covers are cached as files the OS may evict; a stored URI to one of them must not
 * be reused or spread once the file is gone. Other schemes (`content://`, `https://`) cannot
 * be checked here and are kept.
 */
internal fun String.isLiveArtUri(): Boolean {
    if (!startsWith("file:", ignoreCase = true)) return true
    // Some writers build `file://` + raw path without percent-encoding (spaces, `#`).
    val file = runCatching { File(URI(this)) }.getOrElse { File(substringAfter("file://", substringAfter("file:"))) }
    return file.exists()
}

/** `true` when the file belongs to a real, tagged album whose cover its siblings may reuse. */
private fun ScannedAudioFile.canShareCover(): Boolean =
    albumId != 0L && albumTitle != DocumentAudioFileFactory.UNKNOWN_ALBUM
