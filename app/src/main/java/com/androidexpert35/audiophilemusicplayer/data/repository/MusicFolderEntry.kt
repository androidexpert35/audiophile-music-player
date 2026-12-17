package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.scanner.MusicFolderScope

/**
 * One stored music folder together with its current scan readiness.
 *
 * @property storedUri Persisted document-tree URI string, the folder's key in settings.
 * @property scope Resolved scope, or `null` when the stored value cannot be resolved.
 * @property status Whether the folder can be scanned now, and if not, why.
 */
data class MusicFolderEntry(
    val storedUri: String,
    val scope: MusicFolderScope?,
    val status: MusicFolderEntryStatus,
)
