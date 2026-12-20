package com.androidexpert35.audiophilemusicplayer.data.scanner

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
 * Only tracks with no `artUri` are filled, and only from tracks with the same album id.
 * Album ids may be negative (synthetic ids of document-scanned albums); `0` means no album.
 * Files without an album tag ([DocumentAudioFileFactory.UNKNOWN_ALBUM]) share one synthetic
 * id across unrelated folders, so they never share a cover. Order is preserved.
 *
 * @return The same files, in the same order, with missing covers filled per album.
 */
internal fun List<ScannedAudioFile>.withAlbumCoverOnEveryTrack(): List<ScannedAudioFile> {
    val coverByAlbum = HashMap<Long, String>()
    for (file in this) {
        val art = file.artUri
        if (file.canShareCover() && !art.isNullOrBlank()) coverByAlbum.putIfAbsent(file.albumId, art)
    }
    if (coverByAlbum.isEmpty()) return this
    return map { file ->
        if (!file.artUri.isNullOrBlank() || !file.canShareCover()) return@map file
        coverByAlbum[file.albumId]?.let { file.copy(artUri = it) } ?: file
    }
}

/** `true` when the file belongs to a real, tagged album whose cover its siblings may reuse. */
private fun ScannedAudioFile.canShareCover(): Boolean =
    albumId != 0L && albumTitle != DocumentAudioFileFactory.UNKNOWN_ALBUM
