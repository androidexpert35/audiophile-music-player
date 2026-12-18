package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Library-relevant category of a document found while walking a granted folder.
 *
 * One walk classifies every file once, so conventional audio, DSD containers and playlists are
 * all collected from the same directory listings instead of three separate tree traversals.
 */
enum class SafDocumentKind {
    /** Conventional audio decodable by the playback engines (FLAC, MP3, WAV, AAC/ALAC, …). */
    AUDIO,

    /** A `.dsf` / `.dff` DSD container, which Android never indexes in MediaStore. */
    DSD,

    /** A `.m3u` / `.m3u8` playlist file. */
    PLAYLIST,
}
