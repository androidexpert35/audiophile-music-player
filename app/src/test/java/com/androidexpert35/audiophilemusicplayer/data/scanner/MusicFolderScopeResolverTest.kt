package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.net.Uri
import android.provider.DocumentsContract
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Verifies that MediaStore coordinates are only derived when they can be proven, and that
 * opaque provider IDs are never split or mapped to a guessed volume.
 */
class MusicFolderScopeResolverTest {

    private val environment = mockk<LibraryStorageEnvironment>(relaxed = true)
    private val resolver = MusicFolderScopeResolver(environment)

    @Before
    fun setUp() {
        mockkStatic(DocumentsContract::class)
        every { environment.string(any()) } returns "Fallback"
    }

    @After
    fun tearDown() {
        unmockkStatic(DocumentsContract::class)
    }

    @Test
    fun `given the primary volume mounted then MediaStore coordinates are verified`() {
        every { environment.findVolume("primary") } returns
            StorageVolumeInfo(mediaStoreVolumeName = "external_primary", description = "Internal", isMounted = true)

        val scope = resolve(EXTERNAL, "primary:Music/DSD")

        assertEquals(MediaStoreLocation("external_primary", "Music/DSD/"), scope?.mediaStoreLocation)
        assertEquals(FolderStorageState.AVAILABLE, scope?.storageState)
        assertEquals("Music/DSD", scope?.displayPath)
    }

    @Test
    fun `given a removable volume then the MediaStore name comes from the platform not from the id`() {
        every { environment.findVolume("1A2B-3C4D") } returns
            StorageVolumeInfo(mediaStoreVolumeName = "1a2b-3c4d", description = "SD card", isMounted = true)

        val scope = resolve(EXTERNAL, "1A2B-3C4D:Music")

        assertEquals(MediaStoreLocation("1a2b-3c4d", "Music/"), scope?.mediaStoreLocation)
        assertEquals("SD card", scope?.storageLabel)
    }

    @Test
    fun `given an external storage id on an unknown volume then no coordinates are guessed`() {
        every { environment.findVolume(any()) } returns null

        val scope = resolve(EXTERNAL, "9999-0000:Music")

        assertNull(scope?.mediaStoreLocation)
        assertEquals(FolderStorageState.UNAVAILABLE, scope?.storageState)
        assertEquals("Fallback", scope?.storageLabel)
    }

    @Test
    fun `given a vendor provider with a colon in its id then the id is treated as opaque`() {
        every { environment.queryDisplayName(any(), any()) } returns "Music"

        val scope = resolve("com.vendor.dap.documents", "primary:Music")

        assertNull(scope?.mediaStoreLocation)
        assertEquals(FolderStorageState.UNKNOWN, scope?.storageState)
        assertEquals(DocumentProviderCategory.OTHER, scope?.providerCategory)
        assertEquals("primary:Music", scope?.treeDocumentId)
        assertEquals("Music", scope?.displayPath)
    }

    @Test
    fun `given an opaque id without provider name then the raw id is never shown`() {
        every { environment.queryDisplayName(any(), any()) } returns null

        val scope = resolve("com.vendor.dap.documents", "a81f-77")

        assertEquals("", scope?.displayPath)
        assertFalse(scope?.storageLabel.orEmpty().contains("a81f"))
    }

    @Test
    fun `given a uri that is not a document tree then it does not resolve`() {
        val uri = mockk<Uri> { every { authority } returns EXTERNAL }
        every { DocumentsContract.getTreeDocumentId(uri) } throws IllegalArgumentException()

        assertNull(resolver.resolve(uri))
    }

    private fun resolve(authority: String, documentId: String): MusicFolderScope? {
        val uri = mockk<Uri> { every { this@mockk.authority } returns authority }
        every { DocumentsContract.getTreeDocumentId(uri) } returns documentId
        return resolver.resolve(uri)
    }

    private companion object {
        const val EXTERNAL = "com.android.externalstorage.documents"
    }
}
