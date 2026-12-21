package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.local.dao.ArtistImageCacheDao
import com.androidexpert35.audiophilemusicplayer.data.local.dao.LibraryIndexDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.ArtistImageCacheEntity
import com.androidexpert35.audiophilemusicplayer.data.local.entity.ArtistEntity
import com.androidexpert35.audiophilemusicplayer.data.remote.api.DeezerApiService
import com.androidexpert35.audiophilemusicplayer.data.remote.dto.DeezerArtistDto
import com.androidexpert35.audiophilemusicplayer.data.remote.dto.DeezerArtistSearchResponse
import com.androidexpert35.audiophilemusicplayer.data.remote.dto.DeezerErrorDto
import com.tony.coreui.domain.resource.Resource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteImageRepositoryImplTest {

    private val deezerApiService = mockk<DeezerApiService>()
    private val libraryIndexDao = mockk<LibraryIndexDao>()
    private val artistImageCacheDao = mockk<ArtistImageCacheDao> {
        coEvery { getByKey(any()) } returns null
        coEvery { upsert(any()) } returns Unit
    }

    @Test
    fun `given cached artist URL when requested then Deezer is not queried`() = runTest {
        val cachedUrl = "https://cdn.example/cached.jpg"
        coEvery { libraryIndexDao.getArtistByName("Michael Jackson") } returns
            artistEntity(remoteImageUrl = cachedUrl)
        val repository = repository()

        val result = repository.getArtistImageUrl("Michael Jackson")

        assertEquals(cachedUrl, (result as Resource.Success).data)
        coVerify(exactly = 0) { deezerApiService.searchArtist(any()) }
    }

    @Test
    fun `given unknown artist sentinel when requested then remote lookup is skipped`() = runTest {
        val repository = repository()

        val result = repository.getArtistImageUrl("Unknown Artist")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 0) { libraryIndexDao.getArtistByName(any()) }
        coVerify(exactly = 0) { deezerApiService.searchArtist(any()) }
    }

    @Test
    fun `given wrong first Deezer result when requested then exact match is cached`() = runTest {
        val correctUrl = "https://cdn.example/michael.jpg"
        coEvery { libraryIndexDao.getArtistByName("Michael Jackson") } returns
            artistEntity(remoteImageUrl = null)
        coEvery { deezerApiService.searchArtist("Michael Jackson") } returns
            DeezerArtistSearchResponse(
                data = listOf(
                    DeezerArtistDto(
                        id = 1L,
                        name = "Michael Jackson Tribute",
                        pictureXl = "https://cdn.example/wrong.jpg",
                        fanCount = 2_000L
                    ),
                    DeezerArtistDto(
                        id = 2L,
                        name = "Michael Jackson",
                        pictureXl = correctUrl,
                        fanCount = 1_000L
                    )
                )
            )
        coEvery {
            libraryIndexDao.updateArtistRemoteImageUrl("Michael Jackson", correctUrl)
        } returns Unit
        val repository = repository()

        val result = repository.getArtistImageUrl("Michael Jackson")

        assertEquals(correctUrl, (result as Resource.Success).data)
        coVerify(exactly = 1) {
            libraryIndexDao.updateArtistRemoteImageUrl("Michael Jackson", correctUrl)
        }
    }

    @Test
    fun `given no exact Deezer result when requested then wrong URL is not cached`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Jackson") } returns
            artistEntity(name = "Jackson", remoteImageUrl = null)
        coEvery { deezerApiService.searchArtist("Jackson") } returns
            DeezerArtistSearchResponse(
                data = listOf(
                    DeezerArtistDto(
                        id = 1L,
                        name = "Michael Jackson",
                        pictureXl = "https://cdn.example/wrong.jpg"
                    )
                )
            )
        val repository = repository()

        val result = repository.getArtistImageUrl("Jackson")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 0) {
            libraryIndexDao.updateArtistRemoteImageUrl(any(), any())
        }
    }

    @Test
    fun `given a featured artist without library row when found on Deezer then it is cached for everyone`() = runTest {
        val url = "https://cdn.example/tomas.jpg"
        coEvery { libraryIndexDao.getArtistByName("Tomas Rehn") } returns null
        coEvery { deezerApiService.searchArtist("Tomas Rehn") } returns
            DeezerArtistSearchResponse(data = listOf(DeezerArtistDto(id = 3L, name = "Tomas Rehn", pictureXl = url)))
        coEvery { libraryIndexDao.updateArtistRemoteImageUrl(any(), any()) } returns Unit

        val result = repository().getArtistImageUrl("Tomas Rehn")

        assertEquals(url, (result as Resource.Success).data)
        coVerify(exactly = 1) { artistImageCacheDao.upsert(ArtistImageCacheEntity("tomas rehn", url, NOW)) }
    }

    @Test
    fun `given a shared cached photo when requested then Deezer is not queried`() = runTest {
        val url = "https://cdn.example/tomas.jpg"
        coEvery { libraryIndexDao.getArtistByName("Tomas Rehn") } returns null
        coEvery { artistImageCacheDao.getByKey("tomas rehn") } returns ArtistImageCacheEntity("tomas rehn", url, 1L)

        val result = repository().getArtistImageUrl("Tomas Rehn")

        assertEquals(url, (result as Resource.Success).data)
        coVerify(exactly = 0) { deezerApiService.searchArtist(any()) }
        coVerify(exactly = 0) { libraryIndexDao.updateArtistRemoteImageUrl(any(), any()) }
    }

    @Test
    fun `given a shared photo and a library row without it when requested then the row is backfilled`() = runTest {
        val url = "https://cdn.example/michael.jpg"
        coEvery { libraryIndexDao.getArtistByName("Michael Jackson") } returns artistEntity(remoteImageUrl = null)
        coEvery { artistImageCacheDao.getByKey("michael jackson") } returns ArtistImageCacheEntity("michael jackson", url, 1L)
        coEvery { libraryIndexDao.updateArtistRemoteImageUrl("Michael Jackson", url) } returns Unit

        val result = repository().getArtistImageUrl("Michael Jackson")

        assertEquals(url, (result as Resource.Success).data)
        coVerify(exactly = 1) { libraryIndexDao.updateArtistRemoteImageUrl("Michael Jackson", url) }
        coVerify(exactly = 0) { deezerApiService.searchArtist(any()) }
    }

    @Test
    fun `given a recent no-match answer when requested then Deezer is not asked again`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Jackson") } returns null
        coEvery { artistImageCacheDao.getByKey("jackson") } returns ArtistImageCacheEntity("jackson", null, NOW - 60_000L)

        val result = repository().getArtistImageUrl("Jackson")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 0) { deezerApiService.searchArtist(any()) }
    }

    @Test
    fun `given an expired no-match answer when requested then Deezer is asked again and the miss refreshed`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Jackson") } returns null
        coEvery { artistImageCacheDao.getByKey("jackson") } returns ArtistImageCacheEntity("jackson", null, NOW - EIGHT_DAYS_MS)
        coEvery { deezerApiService.searchArtist("Jackson") } returns DeezerArtistSearchResponse(data = emptyList())

        val result = repository().getArtistImageUrl("Jackson")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 1) { deezerApiService.searchArtist("Jackson") }
        coVerify(exactly = 1) { artistImageCacheDao.upsert(ArtistImageCacheEntity("jackson", null, NOW)) }
    }

    @Test
    fun `given a network failure when requested then nothing is cached`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Tomas Rehn") } returns null
        coEvery { deezerApiService.searchArtist("Tomas Rehn") } throws IOException("offline")

        val result = repository().getArtistImageUrl("Tomas Rehn")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 0) { artistImageCacheDao.upsert(any()) }
    }

    @Test
    fun `given Deezer refuses the request when requested then nothing is cached`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Tomas Rehn") } returns null
        coEvery { deezerApiService.searchArtist("Tomas Rehn") } returns
            DeezerArtistSearchResponse(error = DeezerErrorDto(type = "Exception", message = "Quota limit exceeded", code = 4))

        val result = repository().getArtistImageUrl("Tomas Rehn")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 0) { artistImageCacheDao.upsert(any()) }
    }

    @Test
    fun `given only the Deezer placeholder picture when requested then it is stored as no photo`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Tomas Rehn") } returns null
        coEvery { deezerApiService.searchArtist("Tomas Rehn") } returns DeezerArtistSearchResponse(
            data = listOf(DeezerArtistDto(id = 3L, name = "Tomas Rehn",
                pictureXl = "https://e-cdns-images.dzcdn.net/images/artist//1000x1000-000000-80-0-0.jpg"))
        )

        val result = repository().getArtistImageUrl("Tomas Rehn")

        assertTrue(result is Resource.Error)
        coVerify(exactly = 1) { artistImageCacheDao.upsert(ArtistImageCacheEntity("tomas rehn", null, NOW)) }
        coVerify(exactly = 0) { libraryIndexDao.updateArtistRemoteImageUrl(any(), any()) }
    }

    @Test
    fun `given a library row photo missing from the shared cache when requested then it is mirrored`() = runTest {
        val url = "https://cdn.example/michael.jpg"
        coEvery { libraryIndexDao.getArtistByName("Michael Jackson") } returns artistEntity(remoteImageUrl = url)

        repository().getArtistImageUrl("Michael Jackson")

        coVerify(exactly = 1) { artistImageCacheDao.upsert(ArtistImageCacheEntity("michael jackson", url, NOW)) }
    }

    @Test
    fun `given a no-match dated in the future when requested then Deezer is asked again`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Jackson") } returns null
        coEvery { artistImageCacheDao.getByKey("jackson") } returns ArtistImageCacheEntity("jackson", null, NOW + 60_000L)
        coEvery { deezerApiService.searchArtist("Jackson") } returns DeezerArtistSearchResponse(data = emptyList())

        repository().getArtistImageUrl("Jackson")

        coVerify(exactly = 1) { deezerApiService.searchArtist("Jackson") }
    }

    @Test
    fun `given a name with mixed case when cached then the shared key is trimmed and lowercased`() = runTest {
        coEvery { libraryIndexDao.getArtistByName("Tomas REHN") } returns null
        coEvery { deezerApiService.searchArtist("Tomas REHN") } returns
            DeezerArtistSearchResponse(data = listOf(DeezerArtistDto(id = 3L, name = "Tomas Rehn", pictureXl = "https://cdn.example/t.jpg")))
        coEvery { libraryIndexDao.updateArtistRemoteImageUrl(any(), any()) } returns Unit

        repository().getArtistImageUrl("Tomas REHN")

        coVerify { artistImageCacheDao.getByKey("tomas rehn") }
        coVerify(exactly = 1) { artistImageCacheDao.upsert(ArtistImageCacheEntity("tomas rehn", "https://cdn.example/t.jpg", NOW)) }
    }

    private fun repository(): RemoteImageRepositoryImpl = RemoteImageRepositoryImpl(
        deezerApiService = deezerApiService,
        libraryIndexDao = libraryIndexDao,
        artistImageCacheDao = artistImageCacheDao,
        ioDispatcher = UnconfinedTestDispatcher()
    ).also { it.nowMs = { NOW } }

    private companion object {
        const val NOW = 1_000_000_000_000L
        const val EIGHT_DAYS_MS = 8L * 24 * 60 * 60 * 1000
    }

    private fun artistEntity(
        name: String = "Michael Jackson",
        remoteImageUrl: String?
    ): ArtistEntity = ArtistEntity(
        id = 10L,
        name = name,
        albumCount = 1,
        trackCount = 1,
        totalDurationMs = 1L,
        remoteImageUrl = remoteImageUrl
    )
}
