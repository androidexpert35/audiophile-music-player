package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryLetterGroupTest {

    private fun track(id: Long, title: String) = Track(
        id = id,
        title = title,
        artistName = "Artist",
        albumTitle = "Album",
        albumId = 1L,
        durationMs = 1_000L,
        uri = "content://tracks/$id",
        trackNumber = 1,
        discNumber = 1,
        audioFormat = AudioFormat.UNKNOWN,
        fileSizeBytes = 1L,
        dateAdded = 0L,
    )

    @Test
    fun `titles are grouped by upper-case initial in list order`() {
        val groups = listOf(track(1, "aurora"), track(2, "Amber"), track(3, "Blue")).groupByTitleInitial()
        assertEquals(listOf("A", "B"), groups.map { it.letter })
        assertEquals(listOf(1L, 2L), groups.first().tracks.map { it.id })
    }

    @Test
    fun `accents fold into the base letter and never duplicate a group`() {
        // A case-insensitive sort puts "Élan" after "Zebra"; it must still join "E".
        val groups = listOf(track(1, "Echo"), track(2, "Zebra"), track(3, "Élan")).groupByTitleInitial()
        assertEquals(listOf("E", "Z"), groups.map { it.letter })
        assertEquals(listOf(1L, 3L), groups.first().tracks.map { it.id })
    }

    @Test
    fun `digits symbols blanks and other scripts join the hash group`() {
        val groups = listOf(track(1, "99 Luftballons"), track(2, "(Intro)"), track(3, "  "), track(4, "東京"))
            .groupByTitleInitial()
        assertEquals(listOf(LIBRARY_NON_LETTER_GROUP), groups.map { it.letter })
        assertEquals(4, groups.first().tracks.size)
    }

    @Test
    fun `the title comparator keeps groups contiguous so rows and queue share one order`() {
        val sorted = listOf(
            track(1, "Zed"), track(2, "Élan"), track(3, "1999"), track(4, "echo"), track(5, " Apple"), track(6, "Яблоко"),
        ).sortedWith(libraryTitleComparator())

        val groups = sorted.groupByTitleInitial()
        assertEquals(listOf(LIBRARY_NON_LETTER_GROUP, "A", "E", "Z"), groups.map { it.letter })
        // Flattening the groups gives back the flat list exactly: no row order differs from the queue.
        assertEquals(sorted, groups.flatMap { it.tracks })
        assertEquals(listOf(4L, 2L), groups[2].tracks.map { it.id })
    }
}
