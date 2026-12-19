package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import java.text.Normalizer
import java.util.Locale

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

/**
 * Groups an already title-sorted track list by initial for the Songs letter headers.
 *
 * Accents are folded ("Élan" joins "E") and every title that does not start with a Latin
 * letter joins [LIBRARY_NON_LETTER_GROUP]. Groups keep their first-appearance order and
 * tracks keep their order inside a group, so a letter never appears twice even when the
 * case-insensitive sort places an accented title after "Z".
 *
 * @receiver Tracks sorted by title.
 * @return One group per initial, in list order.
 */
fun List<Track>.groupByTitleInitial(): List<LibraryLetterGroup> {
    val groups = LinkedHashMap<String, MutableList<Track>>()
    forEach { track -> groups.getOrPut(track.title.titleInitial()) { mutableListOf() }.add(track) }
    return groups.map { (letter, tracks) -> LibraryLetterGroup(letter, tracks) }
}

/** Upper-case, accent-folded first letter of a title, or [LIBRARY_NON_LETTER_GROUP]. */
internal fun String.titleInitial(): String {
    val first = trimStart().firstOrNull() ?: return LIBRARY_NON_LETTER_GROUP
    val folded = Normalizer.normalize(first.toString(), Normalizer.Form.NFD)
        .firstOrNull()
        ?.uppercase(Locale.ROOT)
        ?: return LIBRARY_NON_LETTER_GROUP
    return if (folded.length == 1 && folded[0] in 'A'..'Z') folded else LIBRARY_NON_LETTER_GROUP
}
