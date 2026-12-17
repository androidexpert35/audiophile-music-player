package com.androidexpert35.audiophilemusicplayer.data.scanner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the folder-scoped track query, which is what stops the library from indexing the
 * whole device (messenger voice notes included) instead of the folders the user granted.
 */
class MediaStoreColumnsTest {

    @Test
    fun `given one folder when selection is built then it constrains both volume and path`() {
        val selection = MediaStoreColumns.trackSelectionForFolders(listOf(musicFolder()))

        assertTrue(selection.startsWith(MediaStoreColumns.TRACK_SELECTION))
        // Each folder keeps its own parentheses so the outer group stays a valid OR list
        // once a second folder is granted.
        assertEquals(
            "duration > 30000 AND ((volume_name = ? AND relative_path LIKE ? ESCAPE '\\'))",
            selection
        )
    }

    @Test
    fun `given several folders when selection is built then each contributes its own clause`() {
        val selection = MediaStoreColumns.trackSelectionForFolders(
            listOf(musicFolder(), musicFolder(volumeName = "1a2b-3c4d", relativePath = "DSD/"))
        )

        assertEquals(2, Regex("volume_name = \\?").findAll(selection).count())
        assertTrue(selection.contains(") OR ("))
    }

    @Test
    fun `given a folder when arguments are built then the path becomes a prefix pattern`() {
        val args = MediaStoreColumns.trackSelectionArgsForFolders(listOf(musicFolder()))

        assertEquals(listOf("external_primary", "Music/DSD/%"), args.toList())
    }

    @Test
    fun `given a whole-volume grant when arguments are built then every path on it matches`() {
        val args = MediaStoreColumns.trackSelectionArgsForFolders(
            listOf(musicFolder(relativePath = ""))
        )

        assertEquals(listOf("external_primary", "%"), args.toList())
    }

    @Test
    fun `given wildcards in a folder name when arguments are built then they are escaped`() {
        // Without escaping, a folder literally named "Hi_Res 100%" would also match
        // "HiXRes ..." and every sibling path, silently widening the scan.
        val args = MediaStoreColumns.trackSelectionArgsForFolders(
            listOf(musicFolder(relativePath = "Hi_Res 100%/"))
        )

        assertEquals("Hi\\_Res 100\\%/%", args[1])
    }

    @Test
    fun `given a backslash in a folder name when arguments are built then it is escaped first`() {
        val args = MediaStoreColumns.trackSelectionArgsForFolders(
            listOf(musicFolder(relativePath = "Back\\slash/"))
        )

        assertEquals("Back\\\\slash/%", args[1])
    }

    @Test
    fun `given several folders when arguments are built then they follow the clause order`() {
        val args = MediaStoreColumns.trackSelectionArgsForFolders(
            listOf(
                musicFolder(),
                musicFolder(volumeName = "1a2b-3c4d", relativePath = "DSD/"),
            )
        )

        assertEquals(
            listOf("external_primary", "Music/DSD/%", "1a2b-3c4d", "DSD/%"),
            args.toList()
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given no verified location when selection is built then no unscoped query can be produced`() {
        // An empty location list would otherwise produce "duration > 30000 AND ()" or, worse,
        // a caller-side fallback to a whole-device query.
        MediaStoreColumns.trackSelectionForFolders(emptyList())
    }

    @Test
    fun `given sibling folder names when coverage is checked then directory boundaries are respected`() {
        val music = musicFolder(relativePath = "Music/")

        assertTrue(music.covers(musicFolder(relativePath = "Music/DSD/")))
        assertFalse(music.covers(musicFolder(relativePath = "Music2/")))
        assertFalse(music.covers(musicFolder(volumeName = "1a2b-3c4d", relativePath = "Music/DSD/")))
    }

    private fun musicFolder(
        volumeName: String = "external_primary",
        relativePath: String = "Music/DSD/",
    ): MediaStoreLocation = MediaStoreLocation(volumeName = volumeName, relativePath = relativePath)

    @Test
    fun `given the track projection then it carries the volume so rows can be matched to documents`() {
        // VOLUME_NAME + RELATIVE_PATH + DISPLAY_NAME is the per-document match key; without the
        // volume the same path on two cards would be ambiguous.
        assertTrue(android.provider.MediaStore.Audio.Media.VOLUME_NAME in MediaStoreColumns.TRACK_PROJECTION)
        assertTrue(android.provider.MediaStore.Audio.Media.RELATIVE_PATH in MediaStoreColumns.TRACK_PROJECTION)
        assertTrue(android.provider.MediaStore.Audio.Media.DISPLAY_NAME in MediaStoreColumns.TRACK_PROJECTION)
    }
}
