package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionDiagnosticsTest {
    @Test
    fun `session keeps codes and stack locations without private messages and bounds history`() {
        SessionDiagnostics.record(LibraryResourceError.SCAN_READ_FAILED)
        SessionDiagnostics.record(IllegalStateException("content://private/music/secret.flac"))
        val report = SessionDiagnostics.snapshot()
        assertTrue(report.contains("1005"))
        assertTrue(report.contains("IllegalStateException"))
        assertFalse(report.contains("secret.flac"))
        repeat(205) { SessionDiagnostics.record(LibraryResourceError.STORAGE_UNAVAILABLE) }
        val bounded = SessionDiagnostics.snapshot()
        assertTrue(bounded.contains("Older entries omitted:"))
        assertFalse(bounded.contains("IllegalStateException"))
    }

    @Test
    fun `scan attempt summary records phase codes and counts without user data`() {
        val attempt = LibraryScanAttempt(
            phase = LibraryScanPhase.ENUMERATION,
            failure = LibraryResourceError.SCAN_READ_FAILED,
            failureClass = "com.androidexpert35.audiophilemusicplayer.data.scanner.IncompleteDocumentListingException",
            audioPermissionGranted = false,
            foldersStored = 2,
            foldersReadable = 1,
            foldersGrantLost = 0,
            foldersStorageUnavailable = 1,
            foldersWithMediaStoreLocation = 0,
            providerCategories = mapOf(
                com.androidexpert35.audiophilemusicplayer.data.scanner.DocumentProviderCategory.OTHER to 2
            ),
            mountedVolumes = 1,
            mediaStoreTracks = 0,
            documentTracks = 3,
            playlists = 1,
            staleSelectionRetries = 0,
            durationMs = 42,
        )

        SessionDiagnostics.record(attempt)
        val report = SessionDiagnostics.snapshot()

        assertTrue(report.contains("phase=ENUMERATION"))
        assertTrue(report.contains("outcome=1005:SCAN_READ_FAILED"))
        assertTrue(report.contains("audioPermission=false"))
        assertTrue(report.contains("providers=OTHER:2"))
        assertFalse(report.contains("content://"))
    }
}
