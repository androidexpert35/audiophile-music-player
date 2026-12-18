package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Everything one complete walk of the granted folders found, grouped by category.
 *
 * A result only exists when every directory below every root was listed completely; an
 * incomplete listing makes the walk throw instead (see [IncompleteDocumentListingException]).
 *
 * @property audio Conventional audio candidates, in walk order.
 * @property dsd DSD container candidates, in walk order.
 * @property playlists Playlist files, in walk order.
 * @property directoriesVisited Directories listed, roots included.
 * @property duplicateVisitsSkipped Directories or files reached a second time through an
 *   overlapping grant or a provider cycle and skipped.
 * @property excludedByPolicy Conventional audio files skipped because they are hidden or sit
 *   below a `.nomedia` marker, matching what MediaStore would have excluded.
 */
data class SafWalkResult(
    val audio: List<SafDocument>,
    val dsd: List<SafDocument>,
    val playlists: List<SafDocument>,
    val directoriesVisited: Int,
    val duplicateVisitsSkipped: Int,
    val excludedByPolicy: Int,
) {
    /** Factory for the result of walking no folder at all. */
    companion object {
        /** Result of walking an explicitly empty selection. */
        val EMPTY: SafWalkResult = SafWalkResult(emptyList(), emptyList(), emptyList(), 0, 0, 0)
    }
}
