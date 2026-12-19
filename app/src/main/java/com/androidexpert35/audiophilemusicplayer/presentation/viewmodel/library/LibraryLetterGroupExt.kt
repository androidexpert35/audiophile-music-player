package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import java.text.CollationKey
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/**
 * Sorts tracks for the alphabetical Songs list exactly as the letter headers group them:
 * "#" first, then A–Z by accent-folded initial, then by title with a locale collator at
 * primary strength (case and accents ignored, leading spaces trimmed).
 *
 * Using the same key for sorting and grouping keeps every group contiguous, so the rows
 * on screen and the playback queue (which is the flat list) are in the same order. Each
 * key (initial + `CollationKey`) is built once per track, not once per comparison, so a
 * large library re-sorts cheaply on every model update.
 *
 * @receiver Tracks in any order.
 * @return The tracks in Songs alphabetical order.
 */
fun List<Track>.sortedByLibraryTitle(): List<Track> {
    val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
    return map { track -> Triple(track.title.titleInitial(), collator.getCollationKey(track.title.trim()), track) }
        // "#" sorts before "A" in ASCII, so a plain string compare puts it first.
        .sortedWith(compareBy<Triple<String, CollationKey, Track>> { it.first }.thenBy { it.second })
        .map { it.third }
}

/**
 * Groups an already title-sorted track list by initial for the Songs letter headers.
 *
 * Accents are folded ("Élan" joins "E") and every title that does not start with a Latin
 * letter joins [LIBRARY_NON_LETTER_GROUP]. [sortedByLibraryTitle] uses the same key, so
 * every group is already contiguous; merging by key is only a safeguard so a letter can
 * never appear twice.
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
