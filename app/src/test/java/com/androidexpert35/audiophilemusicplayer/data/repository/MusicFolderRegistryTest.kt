package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.ContentResolver
import android.content.Intent
import android.content.SharedPreferences
import android.content.UriPermission
import android.net.Uri
import com.androidexpert35.audiophilemusicplayer.data.scanner.DocumentProviderCategory
import com.androidexpert35.audiophilemusicplayer.data.scanner.FolderStorageState
import com.androidexpert35.audiophilemusicplayer.data.scanner.IncompleteDocumentListingException
import com.androidexpert35.audiophilemusicplayer.data.scanner.LibraryStorageEnvironment
import com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreLocation
import com.androidexpert35.audiophilemusicplayer.data.scanner.MusicFolderScope
import com.androidexpert35.audiophilemusicplayer.data.scanner.MusicFolderScopeResolver
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.tony.coreui.domain.resource.Resource
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Verifies how the scan-scope registry takes, verifies, persists and releases folder grants,
 * and how it reports a consistent selection snapshot to the index.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MusicFolderRegistryTest {

    private val prefs = mockk<SharedPreferences>()
    private val editor = mockk<SharedPreferences.Editor>()
    private val contentResolver = mockk<ContentResolver>(relaxed = true)
    private val scopeResolver = mockk<MusicFolderScopeResolver>()
    private val environment = mockk<LibraryStorageEnvironment>(relaxed = true)

    /** Simulated `persistedUriPermissions`. */
    private val persisted = mutableSetOf<Uri>()

    /** Simulated stored selection. */
    private var stored: Set<String> = emptySet()

    /** Results returned by successive `commit()` calls for the folder key. */
    private var commitResults = ArrayDeque<Boolean>()
    private val appliedSets = mutableListOf<Set<String>>()

    private val uris = mutableMapOf<String, Uri>()

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { uriFor(firstArg()) }

        every { prefs.getInt(SettingsPreferences.KEY_MUSIC_FOLDER_SELECTION_VERSION, 0) } returns
            SettingsPreferences.CURRENT_MUSIC_FOLDER_SELECTION_VERSION
        every { prefs.getStringSet(SettingsPreferences.KEY_MUSIC_FOLDER_URIS, emptySet()) } answers { stored }
        every { prefs.edit() } returns editor
        var pending: Set<String>? = null
        every { editor.putStringSet(SettingsPreferences.KEY_MUSIC_FOLDER_URIS, any()) } answers {
            pending = secondArg<Set<String>>().toSet()
            editor
        }
        every { editor.commit() } answers {
            val ok = commitResults.removeFirstOrNull() ?: true
            // A failed commit still changes the in-memory view, exactly like SharedPreferences.
            pending?.let { stored = it }
            ok
        }
        every { editor.apply() } answers {
            pending?.let { stored = it; appliedSets += it }
        }

        every { contentResolver.persistedUriPermissions } answers {
            persisted.map { uri ->
                mockk<UriPermission> {
                    every { isReadPermission } returns true
                    every { this@mockk.uri } returns uri
                }
            }
        }
        every { contentResolver.takePersistableUriPermission(any(), Intent.FLAG_GRANT_READ_URI_PERMISSION) } answers {
            persisted += firstArg<Uri>()
        }
        every { contentResolver.releasePersistableUriPermission(any(), Intent.FLAG_GRANT_READ_URI_PERMISSION) } answers {
            persisted -= firstArg<Uri>()
        }
        every { scopeResolver.resolve(any()) } answers { scopeFor(firstArg()) }
        every { environment.probeTreeRoot(any()) } just Runs
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
    }

    @Test
    fun `denied persistent grant returns a support code instead of leaking the provider message`() = runTest {
        every { contentResolver.takePersistableUriPermission(any(), any()) } throws
            SecurityException("content://private/music/secret.flac")

        assertEquals(Resource.Error(LibraryResourceError.FOLDER_PERMISSION_DENIED), registry().add(uriFor(MUSIC)))
        assertTrue(stored.isEmpty())
    }

    @Test
    fun `given a grant that is not really persisted when adding then it is refused and released`() = runTest {
        // Only a temporary grant: take succeeds but the system never lists it as persisted.
        every { contentResolver.takePersistableUriPermission(any(), any()) } just Runs

        val result = registry().add(uriFor(MUSIC))

        assertEquals(Resource.Error(LibraryResourceError.FOLDER_PERMISSION_DENIED), result)
        verify { contentResolver.releasePersistableUriPermission(uriFor(MUSIC), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        assertTrue(stored.isEmpty())
    }

    @Test
    fun `not a document tree returns its own support code without taking a grant`() = runTest {
        every { scopeResolver.resolve(any()) } returns null

        assertEquals(Resource.Error(LibraryResourceError.UNSUPPORTED_FOLDER), registry().add(uriFor(MUSIC)))
        verify(exactly = 0) { contentResolver.takePersistableUriPermission(any(), any()) }
    }

    @Test
    fun `given an opaque vendor document id that can be listed when adding then it is accepted`() = runTest {
        val result = registry().add(uriFor(VENDOR))

        assertEquals(Resource.Success(Unit), result)
        assertEquals(setOf(VENDOR), stored)
        assertTrue(uriFor(VENDOR) in persisted)
    }

    @Test
    fun `given the provider cannot list the folder when adding then storage is reported and the new grant released`() =
        runTest {
            every { environment.probeTreeRoot(any()) } throws
                IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.STILL_LOADING)

            val result = registry().add(uriFor(VENDOR))

            assertEquals(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE), result)
            assertFalse(uriFor(VENDOR) in persisted)
            assertTrue(stored.isEmpty())
        }

    @Test
    fun `given a grant held before when a retry fails then the existing grant is not released`() = runTest {
        persisted += uriFor(MUSIC)
        every { environment.probeTreeRoot(any()) } throws SecurityException("content://x")

        val result = registry().add(uriFor(MUSIC))

        assertEquals(Resource.Error(LibraryResourceError.FOLDER_PERMISSION_DENIED), result)
        verify(exactly = 0) { contentResolver.takePersistableUriPermission(any(), any()) }
        assertTrue(uriFor(MUSIC) in persisted)
    }

    @Test
    fun `given the settings commit fails when adding then previous folders survive and a retry succeeds`() = runTest {
        stored = setOf(SD_MUSIC)
        persisted += uriFor(SD_MUSIC)
        commitResults = ArrayDeque(listOf(false))
        val registry = registry()

        val failed = registry.add(uriFor(MUSIC))

        assertEquals(Resource.Error(LibraryResourceError.FOLDER_SAVE_FAILED), failed)
        // In-memory view restored to the durable selection; the old grant untouched.
        assertEquals(setOf(SD_MUSIC), stored)
        assertTrue(uriFor(SD_MUSIC) in persisted)
        assertFalse(uriFor(MUSIC) in persisted)

        assertEquals(Resource.Success(Unit), registry.add(uriFor(MUSIC)))
        assertEquals(setOf(SD_MUSIC, MUSIC), stored)
    }

    @Test
    fun `given a parent folder is added then the stored sub folder is replaced and its grant released`() = runTest {
        stored = setOf(MUSIC_DSD)
        persisted += uriFor(MUSIC_DSD)

        assertEquals(Resource.Success(Unit), registry().add(uriFor(MUSIC)))

        assertEquals(setOf(MUSIC), stored)
        assertFalse(uriFor(MUSIC_DSD) in persisted)
    }

    @Test
    fun `given a folder whose grant was lost when it is selected again then it replaces the stale entry`() =
        runTest {
            // Same provider and document, different URI string: the user re-picked the folder
            // from Settings after its access was lost. It must not show up twice.
            stored = setOf(MUSIC_OTHER_ENCODING)

            assertEquals(Resource.Success(Unit), registry().add(uriFor(MUSIC)))

            assertEquals(setOf(MUSIC), stored)
        }

    @Test
    fun `given opaque ids sharing a prefix then neither is treated as covering the other`() = runTest {
        stored = setOf(VENDOR)
        persisted += uriFor(VENDOR)

        assertEquals(Resource.Success(Unit), registry().add(uriFor(VENDOR_CHILD_LOOKALIKE)))

        assertEquals(setOf(VENDOR, VENDOR_CHILD_LOOKALIKE), stored)
        assertTrue(uriFor(VENDOR) in persisted)
    }

    @Test
    fun `given the settings commit fails when removing then the folder and its grant are kept`() = runTest {
        stored = setOf(MUSIC)
        persisted += uriFor(MUSIC)
        commitResults = ArrayDeque(listOf(false))
        val registry = registry()

        assertFalse(registry.remove(MUSIC))
        assertEquals(setOf(MUSIC), stored)
        assertTrue(uriFor(MUSIC) in persisted)

        assertTrue(registry.remove(MUSIC))
        assertTrue(stored.isEmpty())
        assertFalse(uriFor(MUSIC) in persisted)
    }

    @Test
    fun `selection snapshot distinguishes revoked grants and unmounted storage`() = runTest {
        stored = setOf(MUSIC, SD_MUSIC, VENDOR)
        persisted += uriFor(MUSIC)
        persisted += uriFor(SD_MUSIC)
        unmounted += SD_MUSIC

        val selection = (registry().readSelection() as Resource.Success).data

        val statuses = selection.entries.associate { it.storedUri to it.status }
        assertEquals(MusicFolderEntryStatus.AVAILABLE, statuses[MUSIC])
        assertEquals(MusicFolderEntryStatus.STORAGE_UNAVAILABLE, statuses[SD_MUSIC])
        assertEquals(MusicFolderEntryStatus.GRANT_LOST, statuses[VENDOR])
        assertEquals(listOf(MUSIC), selection.availableScopes.map { it.treeUri.toString() })
    }

    @Test
    fun `signature is stable across order and mount state and changes when a grant is lost`() = runTest {
        stored = setOf(MUSIC, VENDOR)
        persisted += uriFor(MUSIC)
        persisted += uriFor(VENDOR)
        val registry = registry()
        val first = registry.folderSignature()

        stored = linkedSetOf(VENDOR, MUSIC)
        unmounted += MUSIC
        assertEquals(first, registry.folderSignature())
        assertTrue(first.startsWith(MusicFolderRegistry.SIGNATURE_PREFIX))

        persisted -= uriFor(VENDOR)
        assertTrue(first != registry.folderSignature())
    }

    @Test
    fun `given unreadable settings then the selection is an error and never an empty selection`() = runTest {
        every { prefs.getStringSet(SettingsPreferences.KEY_MUSIC_FOLDER_URIS, emptySet()) } throws ClassCastException()
        val registry = registry()

        assertEquals(Resource.Error(LibraryResourceError.SCAN_FAILED), registry.readSelection())
        assertTrue(registry.hasStoredFolders())
        assertEquals("", registry.folderSignature())
    }

    @Test
    fun `given the selection changed after a snapshot then the guarded commit does not run`() = runTest {
        stored = setOf(MUSIC)
        persisted += uriFor(MUSIC)
        val registry = registry()
        val snapshot = (registry.readSelection() as Resource.Success).data

        registry.add(uriFor(SD_MUSIC))

        assertNull(registry.runIfSelectionUnchanged(snapshot) { "committed" })
        val fresh = (registry.readSelection() as Resource.Success).data
        assertEquals("committed", registry.runIfSelectionUnchanged(fresh) { "committed" })
    }

    @Test
    fun `given legacy folder selection when folders checked then grant is retired and onboarding is required`() =
        runTest {
            every { prefs.getInt(SettingsPreferences.KEY_MUSIC_FOLDER_SELECTION_VERSION, 0) } returns 0
            stored = setOf("content://legacy/music")
            every { editor.remove(SettingsPreferences.KEY_MUSIC_FOLDER_URIS) } answers { stored = emptySet(); editor }
            every {
                editor.putInt(
                    SettingsPreferences.KEY_MUSIC_FOLDER_SELECTION_VERSION,
                    SettingsPreferences.CURRENT_MUSIC_FOLDER_SELECTION_VERSION,
                )
            } returns editor

            assertFalse(registry().hasStoredFolders())

            verify(exactly = 1) {
                contentResolver.releasePersistableUriPermission(
                    uriFor("content://legacy/music"),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }

    @Test
    fun `given current folder selection when folders checked then stored selection is preserved`() = runTest {
        stored = setOf("content://current/music")

        assertTrue(registry().hasStoredFolders())

        verify(exactly = 0) { prefs.edit() }
    }

    /** Stored URIs whose volume is reported as unmounted. */
    private val unmounted = mutableSetOf<String>()

    private fun TestScope.registry() = MusicFolderRegistry(
        prefs = prefs,
        contentResolver = contentResolver,
        scopeResolver = scopeResolver,
        environment = environment,
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
    )

    private fun uriFor(value: String): Uri = uris.getOrPut(value) {
        mockk(relaxed = true) { every { this@mockk.toString() } returns value }
    }

    /** Builds a scope for the fixture URIs, mirroring what the real resolver produces. */
    private fun scopeFor(uri: Uri): MusicFolderScope? {
        val value = uri.toString()
        val (authority, documentId, location) = when (value) {
            MUSIC -> Triple(EXTERNAL, "primary:Music", MediaStoreLocation("external_primary", "Music/"))
            MUSIC_OTHER_ENCODING -> Triple(EXTERNAL, "primary:Music", MediaStoreLocation("external_primary", "Music/"))
            MUSIC_DSD -> Triple(EXTERNAL, "primary:Music/DSD", MediaStoreLocation("external_primary", "Music/DSD/"))
            SD_MUSIC -> Triple(EXTERNAL, "1A2B-3C4D:Music", MediaStoreLocation("1a2b-3c4d", "Music/"))
            VENDOR -> Triple(VENDOR_AUTHORITY, "vol7", null)
            VENDOR_CHILD_LOOKALIKE -> Triple(VENDOR_AUTHORITY, "vol7x", null)
            else -> return null
        }
        return MusicFolderScope(
            treeUri = uri,
            providerAuthority = authority,
            treeDocumentId = documentId,
            providerCategory = DocumentProviderCategory.fromAuthority(authority),
            mediaStoreLocation = location,
            storageState = when {
                value in unmounted -> FolderStorageState.UNAVAILABLE
                location == null -> FolderStorageState.UNKNOWN
                else -> FolderStorageState.AVAILABLE
            },
            displayPath = documentId.substringAfter(':'),
            storageLabel = "Storage",
        )
    }

    private companion object {
        const val EXTERNAL = "com.android.externalstorage.documents"
        const val VENDOR_AUTHORITY = "com.vendor.dap.documents"
        const val MUSIC = "content://$EXTERNAL/tree/primary%3AMusic"
        const val MUSIC_DSD = "content://$EXTERNAL/tree/primary%3AMusic%2FDSD"
        const val SD_MUSIC = "content://$EXTERNAL/tree/1A2B-3C4D%3AMusic"
        const val VENDOR = "content://$VENDOR_AUTHORITY/tree/vol7"
        const val VENDOR_CHILD_LOOKALIKE = "content://$VENDOR_AUTHORITY/tree/vol7x"
        const val MUSIC_OTHER_ENCODING = "content://$EXTERNAL/tree/primary:Music"
    }
}
