package com.androidexpert35.audiophilemusicplayer.data.scanner

import java.util.Locale

/**
 * Decides which library category, if any, a file found in a granted folder belongs to.
 *
 * Classification uses the provider's MIME type and the file extension together, compared
 * case-insensitively with a stable locale:
 * - DSD and playlists are recognised by extension, exactly as the dedicated scanners always did,
 *   because providers rarely know a MIME type for them.
 * - Conventional audio needs a supported extension **and** a MIME type that does not contradict
 *   it (an `audio/` type, or a generic one such as `application/octet-stream`), or a MIME type
 *   the engines are known to decode. The extension alone never declares support for a format
 *   the playback stack cannot open, and no codec is added here.
 */
object SafDocumentClassifier {

    /** Extensions of conventional audio files that the playback engines decode. */
    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "oga", "opus", "aif", "aiff", "wma",
    )

    /** Specific MIME types accepted even when the file name carries no known extension. */
    private val AUDIO_MIME_TYPES = setOf(
        "audio/mpeg", "audio/mp3", "audio/flac", "audio/x-flac", "audio/wav", "audio/x-wav",
        "audio/vnd.wave", "audio/mp4", "audio/x-m4a", "audio/aac", "audio/ogg", "audio/opus",
        "audio/x-aiff", "audio/aiff", "audio/x-ms-wma",
    )

    /** MIME types that say nothing about the content and defer to the extension. */
    private val GENERIC_MIME_TYPES = setOf("", "application/octet-stream", "*/*", "application/unknown")

    /** Playlist MIME types, never mistaken for audio even though some start with `audio/`. */
    private val PLAYLIST_MIME_TYPES = setOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl")

    private val DSD_EXTENSIONS = setOf("dsf", "dff")
    private val PLAYLIST_EXTENSIONS = setOf("m3u", "m3u8")

    /**
     * Classifies one non-directory document.
     *
     * @param displayName File name reported by the provider.
     * @param mimeType MIME type reported by the provider, empty when absent.
     * @return The category, or `null` when the file is not something the library indexes.
     */
    fun classify(displayName: String, mimeType: String): SafDocumentKind? {
        val extension = extensionOf(displayName)
        val mime = mimeType.lowercase(Locale.ROOT).substringBefore(';').trim()
        return when {
            extension in DSD_EXTENSIONS -> SafDocumentKind.DSD
            extension in PLAYLIST_EXTENSIONS -> SafDocumentKind.PLAYLIST
            mime in PLAYLIST_MIME_TYPES -> null
            extension in AUDIO_EXTENSIONS && (mime.startsWith("audio/") || mime in GENERIC_MIME_TYPES) ->
                SafDocumentKind.AUDIO
            mime in AUDIO_MIME_TYPES -> SafDocumentKind.AUDIO
            else -> null
        }
    }

    /**
     * Reports whether a row can be classified at all when the provider gave no MIME type.
     *
     * A row with neither a MIME type nor an extension could be a directory the provider failed
     * to describe; skipping it silently could hide a whole subtree, so the walk treats it as
     * uncertain coverage instead.
     *
     * @param displayName File name reported by the provider.
     * @return `true` when the name carries an extension.
     */
    fun hasExtension(displayName: String): Boolean = extensionOf(displayName).isNotEmpty()

    private fun extensionOf(displayName: String): String =
        displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
}
