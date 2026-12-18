package com.androidexpert35.audiophilemusicplayer.data.scanner

import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The SAF-read track keeps MediaStore's `DURATION > 30000` rule so switching source never
 * changes which tracks are in the library.
 */
class DocumentAudioFileFactoryTest {

    @Test
    fun `given 29 999 ms then the file is excluded as too short`() {
        assertEquals(DocumentAudioOutcome.TooShort, create(durationMs = 29_999L))
    }

    @Test
    fun `given exactly 30 000 ms then the file is excluded like MediaStore does`() {
        assertEquals(DocumentAudioOutcome.TooShort, create(durationMs = 30_000L))
    }

    @Test
    fun `given 30 001 ms then the file is included`() {
        assertTrue(create(durationMs = 30_001L) is DocumentAudioOutcome.Included)
    }

    @Test
    fun `given an unknown duration then the file is not guessed into the library`() {
        assertEquals(DocumentAudioOutcome.UnknownDuration, create(durationMs = null))
        assertEquals(DocumentAudioOutcome.UnknownDuration, create(durationMs = 0L))
    }

    @Test
    fun `given the document could not be opened then it is unreadable`() {
        assertEquals(DocumentAudioOutcome.Unreadable, DocumentAudioFileFactory.create(document(), null))
    }

    @Test
    fun `given an included file then it plays from the document URI with a stable synthetic id`() {
        val document = document()
        val file = (create(durationMs = 200_000L, title = null) as DocumentAudioOutcome.Included).file

        assertEquals("doc:01", file.contentUri)
        assertEquals("01 - So What", file.title)
        assertEquals("Music/Jazz/01 - So What.flac", file.filePath)
        assertEquals(SyntheticTrackIds.forDocumentKey(document.documentKey), file.id)
        assertTrue(file.id < 0)
        assertEquals(1_700_000_000L, file.dateAdded)
        assertEquals(1, file.discNumber)
        assertEquals(document.documentKey, file.documentKey)
        assertEquals(MediaStoreFileKey("external_primary", "Music/Jazz/", "01 - So What.flac"), file.mediaStoreKey)
    }

    @Test
    fun `given two albums with the same title by different artists then they get different ids`() {
        val a = (create(album = "Greatest Hits", artist = "A") as DocumentAudioOutcome.Included).file
        val b = (create(album = "Greatest Hits", artist = "B") as DocumentAudioOutcome.Included).file

        assertTrue(a.albumId != b.albumId)
    }

    private fun create(
        durationMs: Long?,
        title: String? = "So What",
        album: String = "Kind of Blue",
        artist: String = "Miles Davis",
    ) = DocumentAudioFileFactory.create(
        document(),
        DocumentAudioTags(title = title, artist = artist, album = album, durationMs = durationMs),
    )

    private fun create(album: String, artist: String) = create(durationMs = 200_000L, album = album, artist = artist)

    private fun document() = SafDocument(
        folder = MusicFolderScope(
            treeUri = mockk(relaxed = true),
            providerAuthority = "com.android.externalstorage.documents",
            treeDocumentId = "primary:Music",
            providerCategory = DocumentProviderCategory.EXTERNAL_STORAGE,
            mediaStoreLocation = MediaStoreLocation("external_primary", "Music/"),
            storageState = FolderStorageState.AVAILABLE,
            displayPath = "Music",
            storageLabel = "Internal storage",
        ),
        documentId = "primary:Music/Jazz/01 - So What.flac",
        documentUri = "doc:01",
        displayName = "01 - So What.flac",
        mimeType = "audio/flac",
        sizeBytes = 30_000_000L,
        lastModifiedMs = 1_700_000_000_000L,
        parentSegments = listOf("Jazz"),
        kind = SafDocumentKind.AUDIO,
    )
}
