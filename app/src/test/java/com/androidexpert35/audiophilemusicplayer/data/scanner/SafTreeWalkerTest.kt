package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * Verifies the single SAF traversal: one listing per directory, complete or an error, with the
 * same exclusions the scan always had and no way to escape the granted tree.
 */
class SafTreeWalkerTest {

    private val contentResolver = mockk<ContentResolver>()
    private val treeUri = mockk<Uri>()

    /** Children per directory document ID; a missing key means "no cursor". */
    private val listings = mutableMapOf<String, List<Row>>()
    private val childUris = mutableMapOf<String, Uri>()
    private val cursors = mutableListOf<Cursor>()

    private val walker = SafTreeWalker(contentResolver, UnconfinedTestDispatcher())

    @Before
    fun setUp() {
        mockkStatic(DocumentsContract::class)
        every { DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, any()) } answers {
            val id = secondArg<String>()
            childUris.getOrPut(id) { mockk(name = "children:$id") }
        }
        every { DocumentsContract.buildDocumentUriUsingTree(treeUri, any()) } answers {
            val id = secondArg<String>()
            mockk<Uri> { every { this@mockk.toString() } returns "doc:$id" }
        }
        every { contentResolver.query(any(), any(), null, null, null, any()) } answers {
            val uri = firstArg<Uri>()
            val id = childUris.entries.firstOrNull { it.value === uri }?.key
            listings[id]?.let { rows -> cursorOf(FULL_COLUMNS, rows) }
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(DocumentsContract::class)
    }

    @Test
    fun `given no folders then nothing is queried`() = runTest {
        assertEquals(SafWalkResult.EMPTY, walker.walk(emptyList()))
        verify(exactly = 0) { contentResolver.query(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `given a nested tree then every kind is classified once with its path`() = runTest {
        listings[ROOT] = listOf(
            dir("root/Album", "Album"),
            file("root/song.flac", "song.flac", "audio/flac"),
            file("root/cover.jpg", "cover.jpg", "image/jpeg"),
            file("root/list.m3u", "list.m3u", "audio/x-mpegurl"),
        )
        listings["root/Album"] = listOf(
            file("root/Album/01.dsf", "01.dsf", "application/octet-stream"),
            file("root/Album/02.flac", "02.flac", "application/octet-stream"),
        )

        val result = walker.walk(listOf(folder()))

        assertEquals(listOf("song.flac", "02.flac"), result.audio.map { it.displayName })
        assertEquals(listOf("01.dsf"), result.dsd.map { it.displayName })
        assertEquals(listOf("list.m3u"), result.playlists.map { it.displayName })
        assertEquals(2, result.directoriesVisited)
        assertEquals(listOf("Album"), result.audio.last().parentSegments)
        assertEquals("doc:root/Album/02.flac", result.audio.last().documentUri)
        assertEquals("$AUTHORITY/root/Album/02.flac", result.audio.last().documentKey)
        cursors.forEach { verify { it.close() } }
    }

    @Test
    fun `given hidden, Android and nomedia directories then the existing exclusions apply`() = runTest {
        listings[ROOT] = listOf(
            dir("root/.cache", ".cache"),
            dir("root/Android", "Android"),
            dir("root/Voice", "Voice"),
            file("root/.hidden.flac", ".hidden.flac", "audio/flac"),
        )
        listings["root/Voice"] = listOf(
            file("root/Voice/.nomedia", ".nomedia", "application/octet-stream"),
            file("root/Voice/note.mp3", "note.mp3", "audio/mpeg"),
            file("root/Voice/rip.dff", "rip.dff", "audio/x-dff"),
        )

        val result = walker.walk(listOf(folder()))

        assertTrue(result.audio.isEmpty())
        // DSD keeps its previous behaviour: .nomedia only ever hid MediaStore audio.
        assertEquals(listOf("rip.dff"), result.dsd.map { it.displayName })
        assertEquals(2, result.excludedByPolicy)
        assertEquals(2, result.directoriesVisited)
    }

    @Test
    fun `given a provider cycle then the directory is visited once`() = runTest {
        listings[ROOT] = listOf(dir("root/A", "A"))
        listings["root/A"] = listOf(dir(ROOT, "loop"), file("root/A/x.flac", "x.flac", "audio/flac"))

        val result = walker.walk(listOf(folder()))

        assertEquals(1, result.audio.size)
        assertEquals(1, result.duplicateVisitsSkipped)
    }

    @Test
    fun `given two overlapping grants then a file is listed once`() = runTest {
        listings[ROOT] = listOf(dir("root/A", "A"))
        listings["root/A"] = listOf(file("root/A/x.flac", "x.flac", "audio/flac"))

        val result = walker.walk(listOf(folder(), folder(treeDocumentId = "root/A")))

        assertEquals(1, result.audio.size)
    }

    @Test
    fun `given a tree deeper than the limit then the walk fails instead of looping`() = runTest {
        // Every level reports a fresh child: an endless provider tree.
        every { contentResolver.query(any(), any(), null, null, null, any()) } answers {
            val id = childUris.entries.first { it.value === firstArg<Uri>() }.key
            cursorOf(FULL_COLUMNS, listOf(dir("$id/d", "d")))
        }

        assertReason(IncompleteDocumentListingException.Reason.TOO_DEEP) { walker.walk(listOf(folder())) }
    }

    @Test
    fun `given no cursor for a subdirectory then the walk fails rather than reading it as empty`() = runTest {
        listings[ROOT] = listOf(dir("root/Gone", "Gone"), file("root/a.flac", "a.flac", "audio/flac"))

        assertReason(IncompleteDocumentListingException.Reason.NO_CURSOR) { walker.walk(listOf(folder())) }
    }

    @Test
    fun `given a provider exception mid walk then it propagates`() = runTest {
        listings[ROOT] = listOf(dir("root/A", "A"))
        every { contentResolver.query(childUriOf("root/A"), any(), null, null, null, any()) } throws
            IllegalStateException("provider died")

        try {
            walker.walk(listOf(folder()))
            fail("expected the provider failure to propagate")
        } catch (expected: IllegalStateException) {
            assertEquals("provider died", expected.message)
        }
    }

    @Test
    fun `given a provider rejecting optional columns then the minimal projection is used`() = runTest {
        val rootUri = childUriOf(ROOT)
        every { contentResolver.query(rootUri, match { it.size == 5 }, null, null, null, any()) } throws
            IllegalArgumentException("unknown column")
        every { contentResolver.query(rootUri, match { it.size == 3 }, null, null, null, any()) } returns
            cursorOf(MINIMAL_COLUMNS, listOf(Row("root/a.flac", "a.flac", "audio/flac", null, null)))

        val result = walker.walk(listOf(folder()))

        assertEquals(0L, result.audio.single().sizeBytes)
        assertEquals(0L, result.audio.single().lastModifiedMs)
    }

    @Test
    fun `given null size and date then the file is still listed`() = runTest {
        listings[ROOT] = listOf(Row("root/a.flac", "a.flac", "audio/flac", null, null))

        assertEquals(1, walker.walk(listOf(folder())).audio.size)
    }

    @Test
    fun `given a row without document id then coverage is uncertain and the walk fails`() = runTest {
        listings[ROOT] = listOf(Row(null, "a.flac", "audio/flac", 1L, 1L))

        assertReason(IncompleteDocumentListingException.Reason.UNIDENTIFIED_ENTRY) { walker.walk(listOf(folder())) }
    }

    @Test
    fun `given a row with neither MIME type nor extension then the walk fails`() = runTest {
        // It might be a directory the provider failed to describe.
        listings[ROOT] = listOf(Row("root/x", "Albums", null, 1L, 1L))

        assertReason(IncompleteDocumentListingException.Reason.UNIDENTIFIED_ENTRY) { walker.walk(listOf(folder())) }
    }

    @Test
    fun `given a listing without the MIME column then the walk fails`() = runTest {
        every { contentResolver.query(childUriOf(ROOT), any(), null, null, null, any()) } returns
            cursorOf(listOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), emptyList())

        assertReason(IncompleteDocumentListingException.Reason.MISSING_COLUMNS) { walker.walk(listOf(folder())) }
    }

    @Test
    fun `given the scan is cancelled during a listing then no further directory is opened`() = runTest {
        listings[ROOT] = listOf(dir("root/A", "A"), dir("root/B", "B"))
        val job = Job()
        every { contentResolver.query(childUriOf(ROOT), any(), null, null, null, any()) } answers {
            job.cancel()
            cursorOf(FULL_COLUMNS, listings.getValue(ROOT))
        }

        val walk = async(job) { withContext(UnconfinedTestDispatcher(testScheduler)) { walker.walk(listOf(folder())) } }
        try {
            walk.await()
            fail("expected cancellation")
        } catch (_: CancellationException) {
        }

        verify(exactly = 0) { contentResolver.query(childUriOf("root/A"), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { contentResolver.query(childUriOf("root/B"), any(), any(), any(), any(), any()) }
        cursors.forEach { verify { it.close() } }
    }

    private suspend fun assertReason(
        reason: IncompleteDocumentListingException.Reason,
        block: suspend () -> Unit,
    ) {
        try {
            block()
            fail("expected $reason")
        } catch (expected: IncompleteDocumentListingException) {
            assertEquals(reason, expected.reason)
        }
    }

    private fun childUriOf(id: String): Uri = childUris.getOrPut(id) { mockk(name = "children:$id") }

    private fun folder(treeDocumentId: String = ROOT) = MusicFolderScope(
        treeUri = treeUri,
        providerAuthority = AUTHORITY,
        treeDocumentId = treeDocumentId,
        providerCategory = DocumentProviderCategory.EXTERNAL_STORAGE,
        mediaStoreLocation = null,
        storageState = FolderStorageState.AVAILABLE,
        displayPath = "Music",
        storageLabel = "Internal storage",
    )

    private data class Row(
        val id: String?,
        val name: String?,
        val mime: String?,
        val size: Long?,
        val modified: Long?,
    )

    private fun dir(id: String, name: String) =
        Row(id, name, DocumentsContract.Document.MIME_TYPE_DIR, null, null)

    private fun file(id: String, name: String, mime: String) = Row(id, name, mime, 100L, 1_000L)

    /** A forward-only cursor over [rows], recording itself so tests can check it was closed. */
    private fun cursorOf(columns: List<String>, rows: List<Row>): Cursor {
        var position = -1
        fun value(index: Int): Any? {
            val row = rows[position]
            return when (columns[index]) {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID -> row.id
                DocumentsContract.Document.COLUMN_DISPLAY_NAME -> row.name
                DocumentsContract.Document.COLUMN_MIME_TYPE -> row.mime
                DocumentsContract.Document.COLUMN_SIZE -> row.size
                DocumentsContract.Document.COLUMN_LAST_MODIFIED -> row.modified
                else -> null
            }
        }
        val cursor = mockk<Cursor>(relaxed = true) {
            every { this@mockk.extras } returns null
            every { getColumnIndex(any()) } answers { columns.indexOf(firstArg<String>()) }
            every { moveToNext() } answers { position++; position < rows.size }
            every { this@mockk.isNull(any()) } answers { value(firstArg<Int>()) == null }
            every { getString(any()) } answers { value(firstArg<Int>()) as String? }
            every { getLong(any()) } answers { (value(firstArg<Int>()) as Number).toLong() }
        }
        cursors += cursor
        return cursor
    }

    private companion object {
        const val AUTHORITY = "com.android.externalstorage.documents"
        const val ROOT = "root"

        val FULL_COLUMNS = listOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val MINIMAL_COLUMNS = FULL_COLUMNS.take(3)
    }
}
