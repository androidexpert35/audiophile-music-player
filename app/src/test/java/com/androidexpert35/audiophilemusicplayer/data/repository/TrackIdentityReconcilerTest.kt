package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.local.entity.TrackEntity
import com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreFileKey
import com.androidexpert35.audiophilemusicplayer.data.scanner.ScannedAudioFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Track IDs are what liked songs, recently played, the queue and playlists point at, so a
 * track must keep its ID when the scan switches between MediaStore and SAF as its source.
 */
class TrackIdentityReconcilerTest {

    @Test
    fun `given a MediaStore track now read via SAF then it keeps its MediaStore id and date`() {
        val stored = legacyMediaStoreRow(id = 10L, path = "/storage/emulated/0/Music/a.flac", dateAdded = 1_500L)
        val file = safFile("a.flac")

        val result = reconcile(listOf(file), listOf(stored))

        assertEquals(10L, result.files.single().id)
        assertEquals(1_500L, result.files.single().dateAdded)
        assertEquals(1, result.legacyPathMatches)
    }

    @Test
    fun `given a SAF track that MediaStore now describes then it keeps its synthetic id`() {
        val stored = documentRow(id = -77L, documentKey = keyOf("a.flac"), dateAdded = 1_500L)
        val file = safFile("a.flac").copy(mediaStoreId = 10L)

        val result = reconcile(listOf(file), listOf(stored))

        assertEquals(-77L, result.files.single().id)
        assertEquals(1_500L, result.files.single().dateAdded)
    }

    @Test
    fun `given a MediaStore track matched by its id then it keeps the id`() {
        val stored = legacyMediaStoreRow(id = 10L, path = "Music/a.flac", dateAdded = 1_500L)
        val file = safFile("a.flac").copy(mediaStoreId = 10L)

        assertEquals(10L, reconcile(listOf(file), listOf(stored)).files.single().id)
    }

    @Test
    fun `given a new track whose MediaStore id belongs to another track then a free id is chosen`() {
        val other = documentRow(id = 5L, documentKey = keyOf("b.flac"), dateAdded = 1L)
        val files = listOf(safFile("b.flac"), safFile("a.flac").copy(mediaStoreId = 5L))

        val result = reconcile(files, listOf(other))

        assertEquals(5L, result.files[0].id)
        assertNotEquals(5L, result.files[1].id)
        assertEquals(1, result.collisionsResolved)
        assertEquals(result.files.size, result.files.map { it.id }.toSet().size)
    }

    @Test
    fun `given the same relative path on two volumes then each legacy row goes to its own card`() {
        val internal = legacyMediaStoreRow(id = 10L, path = "/storage/emulated/0/Music/a.flac", dateAdded = 1L)
        val card = legacyMediaStoreRow(id = 20L, path = "/storage/1A2B-3C4D/Music/a.flac", dateAdded = 2L)
        val files = listOf(
            safFile("a.flac", volume = "1a2b-3c4d", root = "sd"),
            safFile("a.flac"),
        )

        val result = reconcile(files, listOf(internal, card))

        assertEquals(listOf(20L, 10L), result.files.map { it.id })
    }

    @Test
    fun `given a legacy path that two files could claim then neither is matched`() {
        val stored = legacyMediaStoreRow(id = 10L, path = "/storage/emulated/0/Music/a.flac", dateAdded = 1L)
        val files = listOf(safFile("a.flac", root = "one"), safFile("a.flac", root = "two"))

        val result = reconcile(files, listOf(stored))

        assertTrue(result.files.none { it.id == 10L })
        assertEquals(0, result.keptIds)
    }

    @Test
    fun `given an existing DSD track then its id survives the new document key`() {
        val stored = documentRow(id = -42L, documentKey = null, dateAdded = 1_700_000_000L)
            .copy(contentUri = "doc:x.dsf")
        val file = safFile("x.dsf").copy(id = -42L, contentUri = "doc:x.dsf", dateAdded = 1_420_070_400L)

        val result = reconcile(listOf(file), listOf(stored))

        assertEquals(-42L, result.files.single().id)
        // Legacy DSD first-seen stamp above the mtime is preserved.
        assertEquals(1_700_000_000L, result.files.single().dateAdded)
    }

    @Test
    fun `given a retagged file then its added date stays stable`() {
        val stored = documentRow(id = -77L, documentKey = keyOf("a.flac"), dateAdded = 1_500L)
        val file = safFile("a.flac").copy(dateAdded = 9_999L, sourceLastModifiedMs = 9_999_000L)

        assertEquals(1_500L, reconcile(listOf(file), listOf(stored)).files.single().dateAdded)
    }

    @Test
    fun `given a track seen for the first time then it is dated now`() {
        val result = reconcile(listOf(safFile("a.flac").copy(dateAdded = 1L)), emptyList())

        assertEquals(NOW, result.files.single().dateAdded)
        assertEquals(1, result.newIds)
    }

    private fun reconcile(files: List<ScannedAudioFile>, previous: List<TrackEntity>) =
        TrackIdentityReconciler.reconcile(files, previous, NOW)

    private fun keyOf(name: String, root: String = "primary") = "auth/$root:Music/$name"

    private fun safFile(name: String, volume: String = "external_primary", root: String = "primary") =
        ScannedAudioFile(
            id = -(name + root).hashCode().toLong().and(0xFFFF) - 1000L,
            title = name,
            artistId = -1L,
            artistName = "Artist",
            albumId = -2L,
            albumTitle = "Album",
            durationMs = 200_000L,
            contentUri = "doc:$root:$name",
            filePath = "Music/$name",
            trackNumber = 1,
            discNumber = 1,
            mimeType = "audio/flac",
            fileSizeBytes = 1_000L,
            dateAdded = 1_000L,
            year = 0,
            artUri = null,
            documentKey = keyOf(name, root),
            mediaStoreKey = MediaStoreFileKey(volume, "Music/", name),
        )

    private fun legacyMediaStoreRow(id: Long, path: String, dateAdded: Long) =
        entity(id = id, contentUri = "content://media/external/audio/media/$id", path = path, dateAdded = dateAdded)

    private fun documentRow(id: Long, documentKey: String?, dateAdded: Long) =
        entity(id = id, contentUri = "doc:stored:$id", path = "Music/x", dateAdded = dateAdded)
            .copy(documentKey = documentKey)

    private fun entity(id: Long, contentUri: String, path: String, dateAdded: Long) = TrackEntity(
        id = id,
        title = "t",
        artistId = -1L,
        artistName = "Artist",
        albumId = -2L,
        albumTitle = "Album",
        durationMs = 200_000L,
        contentUri = contentUri,
        filePath = path,
        trackNumber = 1,
        discNumber = 1,
        mimeType = "audio/flac",
        fileSizeBytes = 1_000L,
        dateAdded = dateAdded,
        sampleRateHz = 0,
        bitDepth = 0,
        channelCount = 2,
        isLossless = true,
        artUri = null,
        year = 0,
    )

    private companion object {
        const val NOW = 2_000_000_000L
    }
}
