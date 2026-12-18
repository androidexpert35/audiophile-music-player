package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.scanner.ScannedAudioFile

/**
 * Tracks of one scan after their identities were matched against the previous index.
 *
 * @property files Tracks with final IDs and library-relative "added" dates.
 * @property keptIds Tracks that kept the ID already on record for the same file.
 * @property legacyPathMatches Of [keptIds], rows from before schema 14 recognised by their
 *   MediaStore path because no MediaStore ID or document identity was available.
 * @property newIds Tracks that received a new ID.
 * @property collisionsResolved New IDs that had to move because the proposed one was taken.
 */
data class ReconciledTracks(
    val files: List<ScannedAudioFile>,
    val keptIds: Int,
    val legacyPathMatches: Int,
    val newIds: Int,
    val collisionsResolved: Int,
)
