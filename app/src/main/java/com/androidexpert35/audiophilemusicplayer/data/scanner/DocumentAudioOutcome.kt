package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Result of turning one conventional audio document into a library track.
 *
 * Keeping "deliberately excluded" apart from "could not be read" lets a scan refuse to certify
 * an empty catalogue when every candidate failed to open, while short clips stay out quietly.
 */
sealed interface DocumentAudioOutcome {
    /**
     * The document is indexed.
     *
     * @property file Track built from the document.
     */
    data class Included(val file: ScannedAudioFile) : DocumentAudioOutcome

    /** The document is at most 30 seconds long and excluded by the MediaStore-compatible rule. */
    data object TooShort : DocumentAudioOutcome

    /** The document opened but its duration could not be determined, so it cannot be certified. */
    data object UnknownDuration : DocumentAudioOutcome

    /** The document could not be opened or parsed at all. */
    data object Unreadable : DocumentAudioOutcome
}
