package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.scanner.MusicFolderScope

/**
 * Consistent snapshot of every stored music folder, taken in one read of the registry.
 *
 * A scan works from one snapshot from start to commit, so its result is always labelled with
 * the selection that actually produced it — never with a signature read later, after the user
 * may have added or removed a folder.
 *
 * @property generation In-process counter of durable selection changes when the snapshot was
 *   taken. A different value at commit time means the result is stale.
 * @property entries Every stored folder, including the ones that cannot be scanned now.
 * @property signature Deterministic fingerprint of the folders whose grant is held; empty when
 *   there is none.
 */
data class MusicFolderSelection(
    val generation: Long,
    val entries: List<MusicFolderEntry>,
    val signature: String,
) {
    /** `true` when the user has no folder on record: an explicitly emptied selection. */
    val isExplicitlyEmpty: Boolean
        get() = entries.isEmpty()

    /** Scopes that are ready to be walked now. */
    val availableScopes: List<MusicFolderScope>
        get() = entries.filter { it.status == MusicFolderEntryStatus.AVAILABLE }.mapNotNull { it.scope }
}
