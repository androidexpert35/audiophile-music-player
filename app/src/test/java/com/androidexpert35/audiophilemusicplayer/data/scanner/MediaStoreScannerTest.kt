package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.content.ContentResolver
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The repair pass recovers the embedded cover of albums whose MediaStore album-art URI serves
 * nothing (ID3v2.2 `PIC` frames), even though every such row carries that URI.
 */
class MediaStoreScannerTest {

    private val fallbackReader = mockk<MetadataFallbackReader>()
    private val probe = mockk<MediaStoreAlbumArtProbe>()
    private val scanner = MediaStoreScanner(mockk<ContentResolver>(), fallbackReader, probe, UnconfinedTestDispatcher())

    @Test
    fun `given an album whose MediaStore cover is empty then the embedded cover is recovered for every track`() =
        runTest {
            every { probe.resolves(ALBUM_ART) } returns false
            every { fallbackReader.needsFallback(any()) } answers { firstArg<ScannedAudioFile>().id != 3L }
            every { fallbackReader.readTextMetadata(any(), any()) } answers {
                val file = firstArg<ScannedAudioFile>()
                if (secondArg()) file.copy(artUri = RECOVERED) else file
            }

            val result = scanner.applyMetadataFallback(listOf(row(1L), row(2L), row(3L))) { _, _, _ -> }

            assertEquals(List(3) { RECOVERED }, result.map { it.artUri })
            verify(exactly = 1) { probe.resolves(ALBUM_ART) }
            // Extracted once: the second track no longer tries after the first found the cover.
            verify(exactly = 1) { fallbackReader.readTextMetadata(any(), true) }
            verify(exactly = 1) { fallbackReader.readTextMetadata(match { it.id == 2L }, false) }
        }

    @Test
    fun `given an album MediaStore has a cover for then nothing is extracted`() = runTest {
        every { probe.resolves(ALBUM_ART) } returns true
        every { fallbackReader.needsFallback(any()) } returns true
        every { fallbackReader.readTextMetadata(any(), any()) } answers { firstArg() }

        val result = scanner.applyMetadataFallback(listOf(row(1L), row(2L))) { _, _, _ -> }

        assertEquals(List(2) { ALBUM_ART }, result.map { it.artUri })
        verify(exactly = 0) { fallbackReader.readTextMetadata(any(), true) }
        verify(exactly = 1) { probe.resolves(ALBUM_ART) }
    }

    @Test
    fun `given the first track has no embedded picture then the next track is tried`() = runTest {
        every { probe.resolves(ALBUM_ART) } returns false
        every { fallbackReader.needsFallback(any()) } returns true
        every { fallbackReader.readTextMetadata(any(), any()) } answers {
            val file = firstArg<ScannedAudioFile>()
            // Only track 2 embeds a picture.
            if (secondArg<Boolean>() && file.id == 2L) file.copy(artUri = RECOVERED) else file
        }

        val result = scanner.applyMetadataFallback(listOf(row(1L), row(2L), row(3L))) { _, _, _ -> }

        assertEquals(List(3) { RECOVERED }, result.map { it.artUri })
        verify(exactly = 1) { fallbackReader.readTextMetadata(match { it.id == 1L }, true) }
        verify(exactly = 1) { fallbackReader.readTextMetadata(match { it.id == 2L }, true) }
        verify(exactly = 1) { fallbackReader.readTextMetadata(match { it.id == 3L }, false) }
    }

    @Test
    fun `given two albums then each is probed and recovered on its own`() = runTest {
        val otherArt = "content://media/external/audio/albumart/9"
        every { probe.resolves(ALBUM_ART) } returns false
        every { probe.resolves(otherArt) } returns true
        every { fallbackReader.needsFallback(any()) } returns true
        every { fallbackReader.readTextMetadata(any(), any()) } answers {
            val file = firstArg<ScannedAudioFile>()
            if (secondArg()) file.copy(artUri = RECOVERED) else file
        }
        val other = row(5L).copy(albumId = 9L, artUri = otherArt)

        val result = scanner.applyMetadataFallback(listOf(row(1L), other, row(2L))) { _, _, _ -> }

        assertEquals(listOf(RECOVERED, otherArt, RECOVERED), result.map { it.artUri })
    }

    @Test
    fun `given rows whose artist MediaStore read then the cover is not probed`() = runTest {
        // A lossy track needing only a bitrate probe is not the ID3v2.2 signature.
        every { fallbackReader.needsFallback(any()) } returns true
        every { fallbackReader.readTextMetadata(any(), any()) } answers { firstArg() }

        val result = scanner.applyMetadataFallback(listOf(row(1L).copy(artistName = "Miles Davis"))) { _, _, _ -> }

        assertEquals(ALBUM_ART, result.single().artUri)
        verify(exactly = 0) { probe.resolves(any()) }
        verify(exactly = 0) { fallbackReader.readTextMetadata(any(), true) }
    }

    private fun row(id: Long) = ScannedAudioFile(
        id = id,
        title = "Track $id",
        artistId = 3L,
        artistName = "<unknown>",
        albumId = ALBUM_ID,
        albumTitle = "Kind of Blue",
        durationMs = 200_000L,
        contentUri = "doc:$id.mp3",
        filePath = "Music/$id.mp3",
        trackNumber = id.toInt(),
        discNumber = 1,
        mimeType = "audio/mpeg",
        fileSizeBytes = 1L,
        dateAdded = 0L,
        year = 0,
        artUri = ALBUM_ART,
    )

    private companion object {
        const val ALBUM_ID = 4L
        const val ALBUM_ART = "content://media/external/audio/albumart/4"
        const val RECOVERED = "file:///cache/album_art/album_4.jpg"
    }
}
