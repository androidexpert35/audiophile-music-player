package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * Verifies that a directory listing is either complete or an error — never silently empty.
 */
class DocumentTreeQueriesTest {

    private val contentResolver = mockk<ContentResolver>()
    private val treeUri = mockk<Uri>()
    private val childrenUri = mockk<Uri>()

    @Before
    fun setUp() {
        mockkStatic(DocumentsContract::class)
        every { DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, "root") } returns childrenUri
    }

    @After
    fun tearDown() {
        unmockkStatic(DocumentsContract::class)
    }

    @Test
    fun `given a valid empty listing then the cursor is returned`() {
        val cursor = cursorWith(extras = null)
        every { contentResolver.query(childrenUri, any(), null, null, null) } returns cursor

        assertSame(cursor, query())
    }

    @Test
    fun `given no cursor then the listing is incomplete`() {
        every { contentResolver.query(childrenUri, any(), null, null, null) } returns null

        assertReason(IncompleteDocumentListingException.Reason.NO_CURSOR)
    }

    @Test
    fun `given a provider still loading then the listing is incomplete and the cursor closed`() {
        val extras = mockk<Bundle> {
            every { getBoolean(DocumentsContract.EXTRA_LOADING, false) } returns true
            every { containsKey(DocumentsContract.EXTRA_ERROR) } returns false
        }
        val cursor = cursorWith(extras)
        every { contentResolver.query(childrenUri, any(), null, null, null) } returns cursor

        assertReason(IncompleteDocumentListingException.Reason.STILL_LOADING)
        verify { cursor.close() }
    }

    @Test
    fun `given a provider error then the listing is incomplete without reading its text`() {
        val extras = mockk<Bundle> {
            every { getBoolean(DocumentsContract.EXTRA_LOADING, false) } returns false
            every { containsKey(DocumentsContract.EXTRA_ERROR) } returns true
        }
        val cursor = cursorWith(extras)
        every { contentResolver.query(childrenUri, any(), null, null, null) } returns cursor

        val failure = assertReason(IncompleteDocumentListingException.Reason.PROVIDER_ERROR)
        assertEquals("Document listing incomplete: PROVIDER_ERROR", failure.message)
        verify { cursor.close() }
    }

    @Test
    fun `given an absent or null optional column then the fallback is used`() {
        val cursor = mockk<Cursor> { every { isNull(3) } returns true }

        assertEquals(0L, DocumentTreeQueries.optionalLong(cursor, -1))
        assertEquals(7L, DocumentTreeQueries.optionalLong(cursor, 3, fallback = 7L))
    }

    private fun query(): Cursor =
        DocumentTreeQueries.queryChildren(contentResolver, treeUri, "root", DocumentTreeQueries.PROBE_PROJECTION)

    private fun assertReason(reason: IncompleteDocumentListingException.Reason): IncompleteDocumentListingException {
        try {
            query()
        } catch (failure: IncompleteDocumentListingException) {
            assertEquals(reason, failure.reason)
            return failure
        }
        fail("Expected an incomplete listing")
        throw AssertionError()
    }

    private fun cursorWith(extras: Bundle?): Cursor = mockk(relaxed = true) {
        every { this@mockk.extras } returns extras
    }
}
