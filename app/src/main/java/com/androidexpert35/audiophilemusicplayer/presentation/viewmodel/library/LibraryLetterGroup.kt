package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/** Group label for titles that do not start with a Latin letter (digits, symbols, other scripts). */
const val LIBRARY_NON_LETTER_GROUP = "#"

/**
 * One initial-letter section of the title-sorted Songs list.
 *
 * @property letter Upper-case initial ("A" … "Z") or [LIBRARY_NON_LETTER_GROUP].
 * @property tracks Tracks of this group, in the list's sort order.
 */
@Immutable
data class LibraryLetterGroup(
    val letter: String,
    val tracks: List<Track>,
)
