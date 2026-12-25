package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.ContentResolver
import com.androidexpert35.audiophilemusicplayer.data.local.LibraryTransactionRunner
import com.androidexpert35.audiophilemusicplayer.data.local.dao.ImportedPlaylistDao
import com.androidexpert35.audiophilemusicplayer.data.local.dao.LibraryIndexDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.AlbumEntity
import com.androidexpert35.audiophilemusicplayer.data.local.entity.ArtistEntity
import com.androidexpert35.audiophilemusicplayer.data.local.entity.LibraryIndexStateEntity
import com.androidexpert35.audiophilemusicplayer.data.local.entity.LibraryIndexStateEntity.Companion.CURRENT_ARTIST_NORMALIZATION_VERSION
import com.androidexpert35.audiophilemusicplayer.data.local.entity.TrackEntity
import com.androidexpert35.audiophilemusicplayer.data.scanner.DocumentProviderCategory
import com.androidexpert35.audiophilemusicplayer.data.scanner.DsdFileScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.FolderStorageState
import com.androidexpert35.audiophilemusicplayer.data.scanner.IncompleteDocumentListingException
import com.androidexpert35.audiophilemusicplayer.data.scanner.LibraryStorageEnvironment
import com.androidexpert35.audiophilemusicplayer.data.scanner.M3uFileScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreLocation
import com.androidexpert35.audiophilemusicplayer.data.scanner.HybridAudioScanResult
import com.androidexpert35.audiophilemusicplayer.data.scanner.HybridAudioScanner
import com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreScanMode
import com.androidexpert35.audiophilemusicplayer.data.scanner.SafDocument
import com.androidexpert35.audiophilemusicplayer.data.scanner.SafDocumentKind
import com.androidexpert35.audiophilemusicplayer.data.scanner.SafTreeWalker
import com.androidexpert35.audiophilemusicplayer.data.scanner.SafWalkResult
import com.androidexpert35.audiophilemusicplayer.data.scanner.ScannedAudioFile
import com.androidexpert35.audiophilemusicplayer.data.scanner.MusicFolderScope
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.tony.coreui.domain.resource.Resource
import io.mockk.CapturingSlot
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [MediaIndexRepositoryImpl].
 *
 * The behaviour under test is what the library scope means for the cached catalogue:
 * removing the last music folder must empty the index, a folder that is merely unreachable
 * right now must not, and a catalogue built from a different folder set must be treated as
 * stale rather than served.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MediaIndexRepositoryImplTest {

    private val walker = mockk<SafTreeWalker>()
    private val hybrid = mockk<HybridAudioScanner>()
    private val dsdFileScanner = mockk<DsdFileScanner>()
    private val m3uFileScanner = mockk<M3uFileScanner>()
    private val musicFolderRegistry = mockk<MusicFolderRegistry>()
    private val libraryIndexDao = mockk<LibraryIndexDao>(relaxed = true)
    private val importedPlaylistDao = mockk<ImportedPlaylistDao>(relaxed = true)
    private val contentResolver = mockk<ContentResolver>(relaxed = true)
    private val storageEnvironment = mockk<LibraryStorageEnvironment>(relaxed = true)

    /** Records which writes ran inside the transaction, standing in for Room's runner. */
    private val transactionRunner = object : LibraryTransactionRunner {
        var transactions = 0
        override suspend fun <R> inTransaction(block: suspend () -> R): R {
            transactions++
            return block()
        }
    }

    init {
        // Default: the selection stays stable, so the guarded commit runs immediately.
        coEvery { musicFolderRegistry.runIfSelectionUnchanged<Any?>(any(), any()) } coAnswers {
            secondArg<suspend () -> Any?>().invoke()
        }
        coEvery { walker.walk(any()) } returns SafWalkResult.EMPTY
        coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult()
    }

    @Test
    fun `given the last folder was removed when scanning then the cached catalogue is emptied`() =
        runTest {
            // Nothing on record: the user deliberately dropped every folder, so leaving the
            // old tracks visible would keep serving revoked content.
            arrangeSelection(selection(entries = emptyList()))
            coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult()
            coEvery { dsdFileScanner.scanDsdDocuments(any()) } returns emptyList()
            coEvery { m3uFileScanner.scanPlaylists(any(), any()) } returns emptyList()

            val tracks = slot<List<TrackEntity>>()
            val albums = slot<List<AlbumEntity>>()
            val artists = slot<List<ArtistEntity>>()
            val state = slot<LibraryIndexStateEntity>()
            coEvery {
                libraryIndexDao.replaceIndexedLibrary(
                    capture(tracks),
                    capture(albums),
                    capture(artists),
                    capture(state),
                )
            } returns Unit

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 1) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            assertTrue(tracks.captured.isEmpty())
            assertTrue(albums.captured.isEmpty())
            assertTrue(artists.captured.isEmpty())
            assertEquals(0, state.captured.indexedTrackCount)
            assertTrue(emissions.none { it is Resource.Error })
        }

    @Test
    fun `given folders on record are unreachable when scanning then the index is left untouched`() =
        runTest {
            // Folder on record, opposite cause: the card holding the folder is unmounted.
            // Wiping here would destroy a good catalogue over a temporary condition.
            arrangeSelection(selection(entry(status = MusicFolderEntryStatus.STORAGE_UNAVAILABLE)))

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 0) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            assertEquals(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE), emissions.last())
        }

    @Test
    fun `given a granted folder when scanning then the index records the scope that produced it`() =
        runTest {
            arrangeSelection(selection(entry()))
            coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult()
            coEvery { dsdFileScanner.scanDsdDocuments(any()) } returns emptyList()
            coEvery { m3uFileScanner.scanPlaylists(any(), any()) } returns emptyList()

            val state = slot<LibraryIndexStateEntity>()
            coEvery {
                libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), capture(state))
            } returns Unit

            createRepository().scanAndIndexMedia().toList()

            assertEquals(SIGNATURE, state.captured.folderSignature)
            assertTrue(state.captured.isCompleted)
        }

    @Test
    fun `given the folder set changed since indexing then the cached library is not reusable`() =
        runTest {
            coEvery { libraryIndexDao.getLibraryIndexState() } returns indexState(SIGNATURE)
            coEvery { musicFolderRegistry.folderSignature() } returns "external_primary:Podcasts/"

            assertFalse(createRepository().isLibraryIndexed())
        }

    @Test
    fun `given the folder set is unchanged then the cached library is reusable`() = runTest {
        coEvery { libraryIndexDao.getLibraryIndexState() } returns indexState(SIGNATURE)
        coEvery { musicFolderRegistry.folderSignature() } returns SIGNATURE

        assertTrue(createRepository().isLibraryIndexed())
    }

    @Test
    fun `given index predates split artist normalization then it is rebuilt`() = runTest {
        coEvery { libraryIndexDao.getLibraryIndexState() } returns
            indexState(SIGNATURE).copy(artistNormalizationVersion = 0)
        coEvery { musicFolderRegistry.folderSignature() } returns SIGNATURE

        assertFalse(createRepository().isLibraryIndexed())
    }

    @Test
    fun `given an index predating folder scoping then it is rebuilt rather than served`() = runTest {
        // Empty signature marks a catalogue from the old whole-device scan — the one full of
        // messenger voice notes that folder scoping exists to keep out.
        coEvery { libraryIndexDao.getLibraryIndexState() } returns indexState(folderSignature = "")
        coEvery { musicFolderRegistry.folderSignature() } returns SIGNATURE

        assertFalse(createRepository().isLibraryIndexed())
    }

    @Test
    fun `given a user upgrading with no folder yet then the old catalogue is not served`() = runTest {
        // The exact upgrade path: migration leaves the stored signature empty, and the user
        // has granted no folder yet, so the current signature is empty too. Comparing the two
        // for equality would call the whole-device catalogue valid and skip the folder step
        // entirely — the app would open straight into the library it was meant to replace.
        coEvery { libraryIndexDao.getLibraryIndexState() } returns indexState(folderSignature = "")
        coEvery { musicFolderRegistry.folderSignature() } returns ""

        assertFalse(createRepository().isLibraryIndexed())
    }

    @Test
    fun `given the last folder was removed then the emptied library still needs a folder`() =
        runTest {
            // Same empty-vs-empty shape, reached from the other direction: the index is a
            // legitimately empty one, but the user still has to name a folder before there is
            // anything to show.
            coEvery { libraryIndexDao.getLibraryIndexState() } returns
                indexState(folderSignature = "").copy(indexedTrackCount = 0)
            coEvery { musicFolderRegistry.folderSignature() } returns ""

            assertFalse(createRepository().isLibraryIndexed())
        }

    @Test
    fun `given a dsd file with an old mtime when first indexed then it is dated as added now`() =
        runTest {
            // The reported symptom: a SACD rip copied over today still carries its 2015
            // mtime, so under the default RECENTLY_ADDED sort it lands below every
            // MediaStore song and reads as missing from the Songs tab.
            val ripStampedIn2015 = 1_420_070_400L
            val dsdFile = dsdScannedFile(id = -42L, dateAdded = ripStampedIn2015)
            val tracks = arrangeScan(dsdFiles = listOf(dsdFile), storedTracks = emptyList())

            createRepository().scanAndIndexMedia().toList()

            val indexed = tracks.captured.single()
            assertTrue(
                "expected a fresh first-seen stamp, got ${indexed.dateAdded}",
                indexed.dateAdded > ripStampedIn2015,
            )
        }

    @Test
    fun `given a dsd file already carrying a first-seen stamp when re-indexed then it is preserved`() =
        runTest {
            // A stored value above the file's mtime can only be a stamp this repository
            // wrote, so a re-scan must not keep pushing the track back to the top.
            val mtime = 1_420_070_400L
            val firstSeen = 1_700_000_000L
            val dsdFile = dsdScannedFile(id = -42L, dateAdded = mtime)
            val tracks = arrangeScan(
                dsdFiles = listOf(dsdFile),
                storedTracks = listOf(trackEntity(id = -42L, dateAdded = firstSeen)),
            )

            createRepository().scanAndIndexMedia().toList()

            assertEquals(firstSeen, tracks.captured.single().dateAdded)
        }

    @Test
    fun `given a dsd file stored by an older build when re-indexed then the mtime stamp is healed`() =
        runTest {
            // Earlier builds persisted the mtime verbatim, so stored == mtime. That is the
            // broken state in the field and must be re-stamped rather than preserved.
            val mtime = 1_420_070_400L
            val dsdFile = dsdScannedFile(id = -42L, dateAdded = mtime)
            val tracks = arrangeScan(
                dsdFiles = listOf(dsdFile),
                storedTracks = listOf(trackEntity(id = -42L, dateAdded = mtime)),
            )

            createRepository().scanAndIndexMedia().toList()

            assertTrue(tracks.captured.single().dateAdded > mtime)
        }

    /**
     * Wires a minimal successful scan returning [dsdFiles] and backed by [storedTracks],
     * and returns the slot capturing the tracks written to Room.
     */
    private fun arrangeScan(
        dsdFiles: List<com.androidexpert35.audiophilemusicplayer.data.scanner.ScannedAudioFile>,
        storedTracks: List<TrackEntity>,
    ): CapturingSlot<List<TrackEntity>> {
        arrangeSelection(selection(entry()))
        coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult()
        coEvery { dsdFileScanner.scanDsdDocuments(any()) } returns dsdFiles
        coEvery { m3uFileScanner.scanPlaylists(any(), any()) } returns emptyList()
        coEvery { libraryIndexDao.getTracks() } returns storedTracks

        val tracks = slot<List<TrackEntity>>()
        coEvery {
            libraryIndexDao.replaceIndexedLibrary(capture(tracks), any(), any(), any())
        } returns Unit
        return tracks
    }

    private fun dsdScannedFile(
        id: Long,
        dateAdded: Long,
    ) = com.androidexpert35.audiophilemusicplayer.data.scanner.ScannedAudioFile(
        id = id,
        title = "Wanna Be Startin' Somethin'",
        artistId = -7L,
        artistName = "Michael Jackson",
        albumId = -9L,
        albumTitle = "Thriller",
        durationMs = 363_922L,
        contentUri = "content://tree/primary%3AMusic/document/01.dsf",
        filePath = "Music/Thriller/01.dsf",
        trackNumber = 1,
        discNumber = 1,
        mimeType = "audio/x-dsd",
        fileSizeBytes = 256_000_000L,
        dateAdded = dateAdded,
        year = 1982,
        artUri = null,
    )

    private fun trackEntity(id: Long, dateAdded: Long) = TrackEntity(
        id = id,
        title = "Wanna Be Startin' Somethin'",
        artistId = -7L,
        artistName = "Michael Jackson",
        albumId = -9L,
        albumTitle = "Thriller",
        durationMs = 363_922L,
        contentUri = "content://tree/primary%3AMusic/document/01.dsf",
        filePath = "Music/Thriller/01.dsf",
        trackNumber = 1,
        discNumber = 1,
        mimeType = "audio/x-dsd",
        fileSizeBytes = 256_000_000L,
        dateAdded = dateAdded,
        sampleRateHz = 2_822_400,
        bitDepth = 1,
        channelCount = 2,
        isLossless = true,
        artUri = null,
        year = 1982,
    )

    private fun createRepository(): MediaIndexRepositoryImpl = MediaIndexRepositoryImpl(
        safTreeWalker = walker,
        hybridAudioScanner = hybrid,
        dsdFileScanner = dsdFileScanner,
        m3uFileScanner = m3uFileScanner,
        musicFolderRegistry = musicFolderRegistry,
        libraryIndexDao = libraryIndexDao,
        importedPlaylistDao = importedPlaylistDao,
        transactionRunner = transactionRunner,
        storageEnvironment = storageEnvironment,
        contentResolver = contentResolver,
        ioDispatcher = UnconfinedTestDispatcher(),
    )

    private fun indexState(folderSignature: String): LibraryIndexStateEntity =
        LibraryIndexStateEntity(
            isCompleted = true,
            indexedTrackCount = 12,
            lastIndexedAtEpochMs = 1_000L,
            folderSignature = folderSignature,
            artistNormalizationVersion = CURRENT_ARTIST_NORMALIZATION_VERSION,
        )

    private fun musicFolder(documentId: String = "primary:Music/DSD"): MusicFolderScope = MusicFolderScope(
        treeUri = mockk(relaxed = true),
        providerAuthority = "com.android.externalstorage.documents",
        treeDocumentId = documentId,
        providerCategory = DocumentProviderCategory.EXTERNAL_STORAGE,
        mediaStoreLocation = MediaStoreLocation("external_primary", "Music/DSD/"),
        storageState = FolderStorageState.AVAILABLE,
        displayPath = "Music/DSD",
        storageLabel = "Internal storage",
    )

    private fun entry(
        status: MusicFolderEntryStatus = MusicFolderEntryStatus.AVAILABLE,
        documentId: String = "primary:Music/DSD",
    ) = MusicFolderEntry(storedUri = "tree:$documentId", scope = musicFolder(documentId), status = status)

    private fun selection(vararg entries: MusicFolderEntry) = selection(entries.toList())

    private fun selection(entries: List<MusicFolderEntry>, generation: Long = 0L) = MusicFolderSelection(
        generation = generation,
        entries = entries,
        signature = if (entries.isEmpty()) "" else SIGNATURE,
    )

    /** Stubs the registry snapshot and the empty scanner results a pass needs by default. */
    private fun arrangeSelection(selection: MusicFolderSelection) {
        coEvery { musicFolderRegistry.readSelection() } returns Resource.Success(selection)
        coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult()
        coEvery { dsdFileScanner.scanDsdDocuments(any()) } returns emptyList()
        coEvery { m3uFileScanner.scanPlaylists(any(), any()) } returns emptyList()
    }

    @Test
    fun `given one folder lost its grant when scanning then the readable folders are still indexed`() =
        runTest {
            for (lost in listOf(MusicFolderEntryStatus.GRANT_LOST, MusicFolderEntryStatus.UNRESOLVABLE)) {
                clearMocks(walker, libraryIndexDao, answers = false)
                val readable = entry()
                val entries = listOf(readable, entry(status = lost, documentId = "1A2B-3C4D:Music"))
                arrangeSelection(selection(entries).copy(signature = MusicFolderRegistry.signatureOf(entries)))

                val state = slot<LibraryIndexStateEntity>()
                coEvery { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), capture(state)) } returns Unit

                val emissions = createRepository().scanAndIndexMedia().toList()

                coVerify(exactly = 1) { walker.walk(listOfNotNull(readable.scope)) }
                coVerify(exactly = 1) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
                assertTrue(emissions.none { it is Resource.Error })
                // Stamped with the readable folder only, so the next launch reuses this index.
                assertEquals(MusicFolderRegistry.signatureOf(listOf(readable)), state.captured.folderSignature)
            }
        }

    @Test
    fun `given a lost grant and an unmounted folder when scanning then storage is reported and the catalogue kept`() =
        runTest {
            arrangeSelection(
                selection(
                    entry(),
                    entry(status = MusicFolderEntryStatus.GRANT_LOST, documentId = "primary:Old"),
                    entry(status = MusicFolderEntryStatus.STORAGE_UNAVAILABLE, documentId = "1A2B-3C4D:Music"),
                )
            )

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 0) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            assertEquals(Resource.Error(LibraryResourceError.STORAGE_UNAVAILABLE), emissions.last())
        }

    @Test
    fun `given every folder lost its grant when scanning then the catalogue is kept and access is requested`() =
        runTest {
            arrangeSelection(
                selection(
                    entry(status = MusicFolderEntryStatus.GRANT_LOST),
                    entry(status = MusicFolderEntryStatus.UNRESOLVABLE, documentId = "1A2B-3C4D:Music"),
                )
            )

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 0) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            coVerify(exactly = 0) { importedPlaylistDao.replaceAll(any()) }
            assertEquals(Resource.Error(LibraryResourceError.SCAN_PERMISSION_DENIED), emissions.last())
        }

    @Test
    fun `given the selection cannot be read when scanning then it is not mistaken for an empty selection`() =
        runTest {
            coEvery { musicFolderRegistry.readSelection() } returns Resource.Error(LibraryResourceError.SCAN_FAILED)

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 0) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            assertEquals(Resource.Error(LibraryResourceError.SCAN_FAILED), emissions.last())
        }

    @Test
    fun `given a directory listing fails mid walk when scanning then nothing is replaced and no 100 percent is emitted`() =
        runTest {
            arrangeSelection(selection(entry()))
            coEvery { walker.walk(any()) } throws
                IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.PROVIDER_ERROR)

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 0) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            assertEquals(Resource.Error(LibraryResourceError.SCAN_READ_FAILED), emissions.last())
            assertTrue(emissions.none { (it as? Resource.Success)?.data?.progress == 1f })
        }

    @Test
    fun `given a granted folder when committing then catalogue and playlists are written in one transaction`() =
        runTest {
            arrangeSelection(selection(entry()))

            val emissions = createRepository().scanAndIndexMedia().toList()

            assertEquals(1, transactionRunner.transactions)
            coVerify(exactly = 1) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            coVerify(exactly = 1) { importedPlaylistDao.replaceAll(any()) }
            // Exactly one completion, and it is the last emission.
            assertEquals(1, emissions.count { (it as? Resource.Success)?.data?.progress == 1f })
            assertEquals(1f, (emissions.last() as Resource.Success).data.progress)
        }

    @Test
    fun `given the playlist write fails after the catalogue write then the scan reports an error`() =
        runTest {
            // Room rolls the whole transaction back; here we assert the failure is surfaced
            // and no completion is claimed. The rollback itself is Room's contract.
            arrangeSelection(selection(entry()))
            coEvery { importedPlaylistDao.replaceAll(any()) } throws IllegalStateException("disk full")

            val emissions = createRepository().scanAndIndexMedia().toList()

            assertEquals(Resource.Error(LibraryResourceError.SCAN_FAILED), emissions.last())
            assertTrue(emissions.none { (it as? Resource.Success)?.data?.progress == 1f })
        }

    @Test
    fun `given the selection changes during the scan when committing then the stale result is discarded and rescanned`() =
        runTest {
            val first = selection(listOf(entry()), generation = 0L)
            val second = selection(listOf(entry(), entry(documentId = "1A2B-3C4D:Music")), generation = 1L)
            coEvery { musicFolderRegistry.readSelection() } returnsMany listOf(
                Resource.Success(first),
                Resource.Success(second),
            )
            coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult()
            coEvery { dsdFileScanner.scanDsdDocuments(any()) } returns emptyList()
            coEvery { m3uFileScanner.scanPlaylists(any(), any()) } returns emptyList()
            coEvery { musicFolderRegistry.runIfSelectionUnchanged<Any?>(first, any()) } returns null
            coEvery { musicFolderRegistry.runIfSelectionUnchanged<Any?>(second, any()) } coAnswers {
                secondArg<suspend () -> Any?>().invoke()
            }

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 2) { dsdFileScanner.scanDsdDocuments(any()) }
            coVerify(exactly = 1) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            assertEquals(1f, (emissions.last() as Resource.Success).data.progress)
        }

    @Test
    fun `given progress from a restarted pass then the reported progress never moves backwards`() =
        runTest {
            arrangeSelection(selection(entry()))
            coEvery { walker.walk(any()) } returns SafWalkResult.EMPTY.copy(audio = listOf(document("a.flac"), document("b.flac")))
            coEvery { hybrid.scan(any(), any(), any(), any(), any()) } answers {
                val onProgress = arg<(Int, Int, String) -> Unit>(4)
                onProgress(2, 2, "a")
                onProgress(1, 2, "b")
                hybridResult()
            }

            val progress = createRepository().scanAndIndexMedia().toList()
                .mapNotNull { (it as? Resource.Success)?.data?.progress }

            assertEquals(progress.sorted(), progress)
        }

    @Test
    fun `given MediaStore fails but every folder was walked when scanning then the scan succeeds in SAF mode`() =
        runTest {
            arrangeSelection(selection(entry()))
            coEvery { walker.walk(any()) } returns SafWalkResult.EMPTY.copy(audio = listOf(document("01.flac")))
            coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult(
                files = listOf(dsdScannedFile(id = -5L, dateAdded = 0L).copy(documentKey = "auth/01")),
                mode = MediaStoreScanMode.FAILED_SAF_FALLBACK,
            )
            val tracks = slot<List<TrackEntity>>()
            coEvery { libraryIndexDao.replaceIndexedLibrary(capture(tracks), any(), any(), any()) } returns Unit

            val emissions = createRepository().scanAndIndexMedia().toList()

            assertEquals(1, tracks.captured.size)
            assertEquals(1f, (emissions.last() as Resource.Success).data.progress)
        }

    @Test
    fun `given every audio candidate failed to open when scanning then the catalogue is kept`() =
        runTest {
            arrangeSelection(selection(entry()))
            coEvery { walker.walk(any()) } returns SafWalkResult.EMPTY.copy(audio = listOf(document("01.flac")))
            coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult(readFailures = 1)

            val emissions = createRepository().scanAndIndexMedia().toList()

            coVerify(exactly = 0) { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), any()) }
            assertEquals(Resource.Error(LibraryResourceError.SCAN_READ_FAILED), emissions.last())
        }

    @Test
    fun `given the audio permission is denied when scanning then MediaStore is not allowed and the state records it`() =
        runTest {
            arrangeSelection(selection(entry()))
            io.mockk.every { storageEnvironment.hasAudioPermission() } returns false
            val state = slot<LibraryIndexStateEntity>()
            coEvery { libraryIndexDao.replaceIndexedLibrary(any(), any(), any(), capture(state)) } returns Unit

            createRepository().scanAndIndexMedia().toList()

            coVerify { hybrid.scan(any(), any(), false, any(), any()) }
            assertFalse(state.captured.audioPermissionGranted)
        }

    @Test
    fun `given a track switches from MediaStore to SAF when re-indexed then it keeps its id`() =
        runTest {
            // A liked song indexed through MediaStore must not lose its likes, queue slot or
            // playlist entries when the permission is revoked and the scan reads it via SAF.
            arrangeSelection(selection(entry()))
            val stored = trackEntity(id = 4_711L, dateAdded = 1_600_000_000L).copy(
                contentUri = "content://media/external/audio/media/4711",
                filePath = "/storage/emulated/0/Music/DSD/01.flac",
            )
            coEvery { libraryIndexDao.getTracks() } returns listOf(stored)
            coEvery { hybrid.scan(any(), any(), any(), any(), any()) } returns hybridResult(
                files = listOf(
                    dsdScannedFile(id = -99L, dateAdded = 0L).copy(
                        contentUri = "content://com.android.externalstorage.documents/tree/x/document/primary%3AMusic%2FDSD%2F01.flac",
                        documentKey = "com.android.externalstorage.documents/primary:Music/DSD/01.flac",
                        mediaStoreKey = com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreFileKey(
                            "external_primary", "Music/DSD/", "01.flac"
                        ),
                    )
                )
            )
            val tracks = slot<List<TrackEntity>>()
            coEvery { libraryIndexDao.replaceIndexedLibrary(capture(tracks), any(), any(), any()) } returns Unit

            createRepository().scanAndIndexMedia().toList()

            assertEquals(4_711L, tracks.captured.single().id)
            assertEquals(1_600_000_000L, tracks.captured.single().dateAdded)
        }

    private fun hybridResult(
        files: List<ScannedAudioFile> = emptyList(),
        mode: MediaStoreScanMode = MediaStoreScanMode.USED,
        readFailures: Int = 0,
    ) = HybridAudioScanResult(files = files, mediaStoreMode = mode, readFailures = readFailures)

    private fun document(name: String) = SafDocument(
        folder = musicFolder(),
        documentId = "primary:Music/DSD/$name",
        documentUri = "content://com.android.externalstorage.documents/document/$name",
        displayName = name,
        mimeType = "audio/flac",
        sizeBytes = 1_000L,
        lastModifiedMs = 1_000L,
        parentSegments = emptyList(),
        kind = SafDocumentKind.AUDIO,
    )

    private companion object {
        const val SIGNATURE = "v2;46:com.android.externalstorage.documents\u0000primary:Music/DSD"
    }
}
