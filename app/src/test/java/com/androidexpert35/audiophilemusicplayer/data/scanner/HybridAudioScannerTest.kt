package com.androidexpert35.audiophilemusicplayer.data.scanner

import com.androidexpert35.audiophilemusicplayer.data.local.entity.TrackEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

/**
 * MediaStore is only an accelerator: every document the walk found is in the result, rows are
 * matched per document, and nothing MediaStore reports outside the walk is ever added.
 */
class HybridAudioScannerTest {

    private val mediaStoreScanner = mockk<MediaStoreScanner>()
    private val metadataReader = mockk<MetadataFallbackReader>()
    private val scanner = HybridAudioScanner(mediaStoreScanner, metadataReader, UnconfinedTestDispatcher())

    @get:Rule
    val temp = TemporaryFolder()

    /** `file://` URI of an extracted cover that exists on disk, as the reader would write it. */
    private fun cachedCover(albumId: Long): String {
        val file = temp.root.resolve("album_art/album_$albumId.jpg")
        file.parentFile?.mkdirs()
        if (!file.exists()) file.createNewFile()
        return file.toURI().toString()
    }

    @Before
    fun setUp() {
        coEvery { mediaStoreScanner.applyMetadataFallback(any(), any()) } answers { firstArg() }
        every { metadataReader.readDocumentTags(any(), any(), any(), any()) } returns tags()
    }

    @Test
    fun `given no audio permission then MediaStore is not queried and every document is read`() = runTest {
        val result = scanner.scan(listOf(document("a.flac")), listOf(MAPPED), false, emptyList())

        assertEquals(MediaStoreScanMode.SKIPPED_NO_PERMISSION, result.mediaStoreMode)
        coVerify(exactly = 0) { mediaStoreScanner.queryAudioRows(any()) }
        assertEquals(listOf("doc:a.flac"), result.files.map { it.contentUri })
        assertEquals(1, result.documentReads)
    }

    @Test
    fun `given only folders without a MediaStore location then the query is skipped`() = runTest {
        val folder = MAPPED.copy(mediaStoreLocation = null)
        val result = scanner.scan(listOf(document("a.flac", folder)), listOf(folder), true, emptyList())

        assertEquals(MediaStoreScanMode.SKIPPED_UNMAPPED, result.mediaStoreMode)
        coVerify(exactly = 0) { mediaStoreScanner.queryAudioRows(any()) }
        assertEquals(1, result.files.size)
    }

    @Test
    fun `given partial MediaStore coverage then rows are matched per document and missing ones read via SAF`() =
        runTest {
            coEvery { mediaStoreScanner.queryAudioRows(any()) } returns listOf(
                row(id = 10L, name = "a.flac"),
                // Stale row: the file is gone from the walk, so it must not come back.
                row(id = 11L, name = "deleted.flac"),
            )

            val result = scanner.scan(
                listOf(document("a.flac"), document("b.flac")),
                listOf(MAPPED),
                true,
                emptyList(),
            )

            assertEquals(MediaStoreScanMode.USED, result.mediaStoreMode)
            assertEquals(1, result.mediaStoreMatched)
            assertEquals(1, result.mediaStoreUnmatched)
            assertEquals(1, result.documentReads)
            assertEquals(setOf("doc:a.flac", "doc:b.flac"), result.files.map { it.contentUri }.toSet())
            val paired = result.files.single { it.contentUri == "doc:a.flac" }
            // Plays from the document even when MediaStore described it.
            assertEquals(10L, paired.mediaStoreId)
            assertEquals("$AUTHORITY/primary:Music/a.flac", paired.documentKey)
            verify(exactly = 1) { metadataReader.readDocumentTags("doc:b.flac", "b.flac", any(), any()) }
        }

    @Test
    fun `given two rows claiming the same file then neither is trusted`() = runTest {
        coEvery { mediaStoreScanner.queryAudioRows(any()) } returns listOf(
            row(id = 10L, name = "a.flac"),
            row(id = 12L, name = "a.flac"),
        )

        val result = scanner.scan(listOf(document("a.flac")), listOf(MAPPED), true, emptyList())

        assertEquals(0, result.mediaStoreMatched)
        assertEquals(1, result.documentReads)
        assertNull(result.files.single().mediaStoreId)
    }

    @Test
    fun `given MediaStore fails then the scan falls back to SAF and records why`() = runTest {
        coEvery { mediaStoreScanner.queryAudioRows(any()) } throws IOException("MediaStore cursor was null")

        val result = scanner.scan(listOf(document("a.flac")), listOf(MAPPED), true, emptyList())

        assertEquals(MediaStoreScanMode.FAILED_SAF_FALLBACK, result.mediaStoreMode)
        assertEquals(IOException::class.java.name, result.mediaStoreFailureClass)
        assertEquals(1, result.files.size)
    }

    @Test
    fun `given an unchanged file indexed before then its stored tags are reused without opening it`() =
        runTest {
            val document = document("a.flac")
            val previous = entity(document)

            val result = scanner.scan(listOf(document), listOf(MAPPED), false, listOf(previous))

            assertEquals(1, result.reusedFromIndex)
            verify(exactly = 0) { metadataReader.readDocumentTags(any(), any(), any(), any()) }
            assertEquals("Stored title", result.files.single().title)
        }

    @Test
    fun `given a legacy MP3 without bitrate then tags are refreshed even when unchanged`() = runTest {
        val document = document("a.mp3").copy(mimeType = "audio/mpeg")
        val previous = entity(document).copy(mimeType = "audio/mpeg", isLossless = false)
        every { metadataReader.readDocumentTags(any(), any(), any(), any()) } returns tags().copy(bitrateKbps = 192)

        val result = scanner.scan(listOf(document), listOf(MAPPED), false, listOf(previous))

        assertEquals(1, result.documentReads)
        assertEquals(192, result.files.single().bitrateKbps)
    }

    @Test
    fun `given unchanged MP3 with indexed bitrate then the rate is reused`() = runTest {
        val document = document("a.mp3").copy(mimeType = "audio/mpeg")
        val previous = entity(document).copy(mimeType = "audio/mpeg", isLossless = false, bitrateKbps = 192)

        val result = scanner.scan(listOf(document), listOf(MAPPED), false, listOf(previous))

        assertEquals(1, result.reusedFromIndex)
        assertEquals(192, result.files.single().bitrateKbps)
        verify(exactly = 0) { metadataReader.readDocumentTags(any(), any(), any(), any()) }
    }

    @Test
    fun `given the file changed since indexing then it is read again`() = runTest {
        val document = document("a.flac")
        val previous = entity(document).copy(sourceLastModifiedMs = document.lastModifiedMs - 1)

        val result = scanner.scan(listOf(document), listOf(MAPPED), false, listOf(previous))

        assertEquals(0, result.reusedFromIndex)
        assertEquals(1, result.documentReads)
    }

    @Test
    fun `given unreadable, short and unknown-length documents then each is counted and left out`() = runTest {
        every { metadataReader.readDocumentTags("doc:bad.flac", any(), any(), any()) } returns null
        every { metadataReader.readDocumentTags("doc:jingle.mp3", any(), any(), any()) } returns tags(durationMs = 5_000L)
        every { metadataReader.readDocumentTags("doc:odd.ogg", any(), any(), any()) } returns tags(durationMs = null)

        val result = scanner.scan(
            listOf(document("bad.flac"), document("jingle.mp3"), document("odd.ogg"), document("ok.flac")),
            listOf(MAPPED),
            false,
            emptyList(),
        )

        assertEquals(1, result.readFailures)
        assertEquals(1, result.excludedShort)
        assertEquals(1, result.unknownDuration)
        assertEquals(listOf("doc:ok.flac"), result.files.map { it.contentUri })
    }

    @Test
    fun `given a document read alongside paired tracks of the same album then they share one album`() =
        runTest {
            coEvery { mediaStoreScanner.queryAudioRows(any()) } returns listOf(row(id = 10L, name = "a.flac"))

            val result = scanner.scan(
                listOf(document("a.flac"), document("b.flac")),
                listOf(MAPPED),
                true,
                emptyList(),
            )

            assertTrue(result.files.map { it.albumId }.distinct().size == 1)
        }

    @Test
    fun `given several tracks of one album then the cover is extracted once, in the same read as the tags`() =
        runTest {
            every { metadataReader.readDocumentTags(any(), any(), any(), any()) } answers {
                val claimAlbum = arg<(DocumentAudioTags) -> Long?>(3)
                val read = tags()
                read.copy(embeddedArtUri = claimAlbum(read)?.let(::cachedCover))
            }

            val result = scanner.scan(
                listOf(document("1.flac"), document("2.flac"), document("3.flac")),
                listOf(MAPPED),
                false,
                emptyList(),
            )

            assertEquals(3, result.documentReads)
            // Extracted once (a single cache file), then shared by every track of the album.
            assertEquals(1, result.files.mapNotNull { it.artUri }.distinct().size)
            assertTrue(result.files.all { it.artUri != null })
            // Walk order is kept even though reads may finish out of order.
            assertEquals(listOf("doc:1.flac", "doc:2.flac", "doc:3.flac"), result.files.map { it.contentUri })
        }

    @Test
    fun `given the first track of an album has no picture then a sibling with one is still tried`() = runTest {
        val claims = mutableMapOf<String, Long?>()
        every { metadataReader.readDocumentTags(any(), any(), any(), any()) } answers {
            val uri = firstArg<String>()
            val claimAlbum = arg<(DocumentAudioTags) -> Long?>(3)
            val read = tags()
            val claimed = claimAlbum(read).also { claims[uri] = it }
            // Only 2.flac embeds a picture.
            read.copy(embeddedArtUri = claimed?.takeIf { uri == "doc:2.flac" }?.let(::cachedCover))
        }

        val result = scanner.scan(
            listOf(document("1.flac"), document("2.flac"), document("3.flac")),
            listOf(MAPPED),
            false,
            emptyList(),
        )

        assertNotNull(claims["doc:1.flac"])
        assertNotNull(claims["doc:2.flac"])
        // Once a cover is found, later tracks no longer try.
        assertNull(claims["doc:3.flac"])
        assertTrue(result.files.all { it.artUri != null })
        assertEquals(1, result.files.mapNotNull { it.artUri }.distinct().size)
    }

    @Test
    fun `given an unchanged file whose cached cover was evicted then it is read again`() = runTest {
        val document = document("a.flac")
        val evicted = temp.root.resolve("album_art/album_-3.jpg").toURI().toString()
        val previous = entity(document).copy(artUri = evicted)
        every { metadataReader.readDocumentTags(any(), any(), any(), any()) } answers {
            val read = tags()
            read.copy(embeddedArtUri = arg<(DocumentAudioTags) -> Long?>(3)(read)?.let(::cachedCover))
        }

        val result = scanner.scan(listOf(document), listOf(MAPPED), false, listOf(previous))

        assertEquals(0, result.reusedFromIndex)
        assertEquals(1, result.documentReads)
        val art = result.files.single().artUri
        assertNotNull(art)
        assertTrue(art != evicted && art.orEmpty().isLiveArtUri())
    }

    @Test
    fun `given an unchanged file whose cached cover still exists then it is reused`() = runTest {
        val document = document("a.flac")
        val cover = cachedCover(-3L)
        val previous = entity(document).copy(artUri = cover)

        val result = scanner.scan(listOf(document), listOf(MAPPED), false, listOf(previous))

        assertEquals(1, result.reusedFromIndex)
        assertEquals(cover, result.files.single().artUri)
        verify(exactly = 0) { metadataReader.readDocumentTags(any(), any(), any(), any()) }
    }

    @Test
    fun `given untagged files then no cover is extracted for the shared unknown album`() = runTest {
        val claims = mutableListOf<Long?>()
        every { metadataReader.readDocumentTags(any(), any(), any(), any()) } answers {
            val read = tags().copy(album = null)
            claims += arg<(DocumentAudioTags) -> Long?>(3)(read)
            read
        }

        scanner.scan(listOf(document("1.flac"), document("2.flac")), listOf(MAPPED), false, emptyList())

        assertEquals(listOf<Long?>(null, null), claims)
    }

    private fun tags(durationMs: Long? = 200_000L) = DocumentAudioTags(
        title = "Read title",
        artist = "Miles Davis",
        album = "Kind of Blue",
        durationMs = durationMs,
    )

    private fun document(name: String, folder: MusicFolderScope = MAPPED) = SafDocument(
        folder = folder,
        documentId = "primary:Music/$name",
        documentUri = "doc:$name",
        displayName = name,
        mimeType = "audio/flac",
        sizeBytes = 1_000L,
        lastModifiedMs = 1_700_000_000_000L,
        parentSegments = emptyList(),
        kind = SafDocumentKind.AUDIO,
    )

    private fun row(id: Long, name: String) = ScannedAudioFile(
        id = id,
        title = "Row title",
        artistId = 3L,
        artistName = "Miles Davis",
        albumId = 4L,
        albumTitle = "Kind of Blue",
        durationMs = 200_000L,
        contentUri = "content://media/external/audio/media/$id",
        filePath = "/storage/emulated/0/Music/$name",
        trackNumber = 1,
        discNumber = 1,
        mimeType = "audio/flac",
        fileSizeBytes = 0L,
        dateAdded = 1_600_000_000L,
        year = 1959,
        artUri = "content://media/external/audio/albumart/4",
        mediaStoreId = id,
        mediaStoreKey = MediaStoreFileKey("external_primary", "Music/", name),
    )

    private fun entity(document: SafDocument) = TrackEntity(
        id = -1L,
        title = "Stored title",
        artistId = -2L,
        artistName = "Miles Davis",
        albumId = -3L,
        albumTitle = "Kind of Blue",
        durationMs = 200_000L,
        contentUri = document.documentUri,
        filePath = document.displayPath,
        trackNumber = 1,
        discNumber = 1,
        mimeType = "audio/flac",
        fileSizeBytes = document.sizeBytes,
        dateAdded = 1_600_000_000L,
        sampleRateHz = 44_100,
        bitDepth = 16,
        channelCount = 2,
        isLossless = true,
        artUri = null,
        year = 1959,
        documentKey = document.documentKey,
        sourceLastModifiedMs = document.lastModifiedMs,
    )

    private companion object {
        const val AUTHORITY = "com.android.externalstorage.documents"

        val MAPPED = MusicFolderScope(
            treeUri = mockk(relaxed = true),
            providerAuthority = AUTHORITY,
            treeDocumentId = "primary:Music",
            providerCategory = DocumentProviderCategory.EXTERNAL_STORAGE,
            mediaStoreLocation = MediaStoreLocation("external_primary", "Music/"),
            storageState = FolderStorageState.AVAILABLE,
            displayPath = "Music",
            storageLabel = "Internal storage",
        )
    }
}
