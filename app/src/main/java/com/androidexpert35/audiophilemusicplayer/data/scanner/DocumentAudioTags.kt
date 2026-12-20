package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Tags read directly from an audio document that has no MediaStore row to borrow them from.
 *
 * Every field is optional: a missing tag never makes a file unreadable, and audio
 * characteristics are left at `0` rather than invented when the platform cannot measure them.
 *
 * @property title Title tag, `null` when absent.
 * @property artist Track artist tag, `null` when absent.
 * @property albumArtist Album artist tag, `null` when absent.
 * @property album Album tag, `null` when absent.
 * @property trackNumber Track number, `0` when absent.
 * @property discNumber Disc number, `0` when absent.
 * @property durationMs Duration in milliseconds, `null` when the platform could not determine it.
 * @property year Release year, `0` when absent.
 * @property genre Genre tag, `null` when absent.
 * @property composer Composer tag, `null` when absent.
 * @property sampleRateHz Sample rate in Hertz, `0` when not measurable.
 * @property bitDepth Bits per sample, `0` when not measurable.
 * @property mimeType MIME type detected by the platform, `null` when unknown.
 * @property embeddedArtUri Cached cover extracted in the same read, `null` when not requested or absent.
 * @property bitrateKbps Encoded bitrate in kilobits per second; null before probing, 0 when unknown.
 */
data class DocumentAudioTags(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val trackNumber: Int = 0,
    val discNumber: Int = 0,
    val durationMs: Long? = null,
    val year: Int = 0,
    val genre: String? = null,
    val composer: String? = null,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val mimeType: String? = null,
    val embeddedArtUri: String? = null,
    val bitrateKbps: Int? = null,
)
