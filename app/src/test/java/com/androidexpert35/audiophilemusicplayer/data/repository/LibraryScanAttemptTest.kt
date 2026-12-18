package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.scanner.DocumentProviderCategory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The per-phase timing shows where a slow scan spends its time, in a stable phase order. */
class LibraryScanAttemptTest {

    @Test
    fun `phase timings are rendered in phase order`() {
        val line = attempt(
            phaseDurationsMs = mapOf(
                LibraryScanPhase.COMMIT to 30L,
                LibraryScanPhase.ENUMERATION to 120L,
                LibraryScanPhase.METADATA to 2_400L,
            ),
        ).toDiagnosticLine()

        assertTrue(line, line.endsWith(" phasesMs(ENUMERATION=120,METADATA=2400,COMMIT=30)"))
    }

    @Test
    fun `no timings leaves the line unchanged`() {
        assertFalse(attempt(phaseDurationsMs = emptyMap()).toDiagnosticLine().contains("phasesMs"))
    }

    private fun attempt(phaseDurationsMs: Map<LibraryScanPhase, Long>) = LibraryScanAttempt(
        phase = LibraryScanPhase.DONE,
        failure = null,
        failureClass = null,
        audioPermissionGranted = false,
        foldersStored = 1,
        foldersReadable = 1,
        foldersGrantLost = 0,
        foldersStorageUnavailable = 0,
        foldersWithMediaStoreLocation = 0,
        providerCategories = mapOf(DocumentProviderCategory.EXTERNAL_STORAGE to 1),
        mountedVolumes = 1,
        mediaStoreTracks = 0,
        documentTracks = 10,
        playlists = 0,
        staleSelectionRetries = 0,
        durationMs = 2_550L,
        phaseDurationsMs = phaseDurationsMs,
    )
}
