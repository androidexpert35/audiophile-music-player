package com.androidexpert35.audiophilemusicplayer.data.repository

import androidx.annotation.VisibleForTesting
import com.androidexpert35.audiophilemusicplayer.data.local.dao.ArtistImageCacheDao
import com.androidexpert35.audiophilemusicplayer.data.local.dao.LibraryIndexDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.ArtistImageCacheEntity
import com.androidexpert35.audiophilemusicplayer.data.remote.api.DeezerApiService
import com.androidexpert35.audiophilemusicplayer.data.remote.resolveDeezerArtistMatch
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.track.isUnknownArtistName
import com.androidexpert35.audiophilemusicplayer.domain.repository.RemoteImageRepository
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.domain.resource.ResourceError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [RemoteImageRepository] implementation that combines a Room-backed cache with
 * live Deezer API lookups to serve artist images and album cover URLs.
 *
 * ### Caching strategy
 * 1. The local Room index is checked first; if a non-blank remote URL is already
 *    stored, it is returned immediately without touching the network.
 * 2. For artists the shared `artist_image_cache` is checked next. It covers every name,
 *    including featured artists without a library row: a stored photo is returned (and
 *    copied onto the artist's library row when one exists); a stored "no exact match"
 *    younger than [NO_MATCH_RETRY_MS] is answered without the network.
 * 3. On an artist cache miss the Deezer API is queried and only an exact
 *    normalised-name candidate is accepted. When Deezer has multiple exact-name
 *    candidates, the profile with the highest follower count is selected.
 * 4. The highest-resolution URL (`picture_xl` / `cover_xl`, falling back to
 *    `picture_big` / `cover_big`) is extracted from the validated result.
 * 5. A successful URL is immediately written to the matching library row and to the
 *    shared cache, so every screen is served locally from then on.
 * 6. When Deezer answers with no exact match (or only its generic placeholder picture), a [ResourceError.NetworkError] is returned
 *    and the miss is stored in the shared cache (artists) so it is retried only after
 *    [NO_MATCH_RETRY_MS]; a wrong URL is never stored. A failed network call or a body
 *    carrying a Deezer error (quota) stores **nothing**, so the next request retries it.
 *    A photo already on a library row is mirrored into the shared cache.
 *
 * Per-artist mutexes collapse concurrent requests from the library list, search,
 * and detail screen into one cache/network operation.
 *
 * @property deezerApiService Retrofit client pointing to `https://api.deezer.com/`.
 * @property libraryIndexDao DAO for reading cached remote URLs and writing new ones.
 * @property artistImageCacheDao Shared artist-photo lookup cache, keyed by any artist name.
 * @property ioDispatcher Injected IO dispatcher for all blocking work.
 * @constructor Created by Hilt via the [com.androidexpert35.audiophilemusicplayer.di.RepositoryModule].
 */
@Singleton
class RemoteImageRepositoryImpl @Inject constructor(
    private val deezerApiService: DeezerApiService,
    private val libraryIndexDao: LibraryIndexDao,
    private val artistImageCacheDao: ArtistImageCacheDao,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : RemoteImageRepository {

    private val artistLookupMutexes = ConcurrentHashMap<String, Mutex>()

    /** Wall clock used to date shared-cache entries; replaced by tests. */
    @VisibleForTesting
    internal var nowMs: () -> Long = System::currentTimeMillis

    override suspend fun getArtistImageUrl(artistName: String): Resource<String> =
        withContext(ioDispatcher) {
            if (artistName.isUnknownArtistName()) {
                return@withContext Resource.Error(
                    ResourceError.NetworkError(
                        "Remote artwork is unavailable for an unknown artist"
                    )
                )
            }

            val lookupKey = artistName.trim().lowercase(Locale.ROOT)
            val lookupMutex = artistLookupMutexes.getOrPut(lookupKey) { Mutex() }

            lookupMutex.withLock {
                runCatching {
                    // Re-check Room after acquiring the per-artist lock because another
                    // screen may have populated the cache while this caller was waiting.
                    val cached = libraryIndexDao.getArtistByName(artistName)
                    val cachedUrl = cached?.remoteImageUrl
                    val shared = artistImageCacheDao.getByKey(lookupKey)
                    if (!cachedUrl.isNullOrBlank()) {
                        // Mirror photos stored on library rows (including ones found before the
                        // shared cache existed) so the name keeps it if it leaves the library.
                        if (shared?.imageUrl.isNullOrBlank()) {
                            artistImageCacheDao.upsert(ArtistImageCacheEntity(lookupKey, cachedUrl, nowMs()))
                        }
                        return@runCatching Resource.Success(cachedUrl)
                    }

                    val sharedUrl = shared?.imageUrl
                    if (!sharedUrl.isNullOrBlank()) {
                        // The artist may have gained a library row since the lookup.
                        if (cached != null) libraryIndexDao.updateArtistRemoteImageUrl(artistName, sharedUrl)
                        return@runCatching Resource.Success(sharedUrl)
                    }
                    if (shared != null && nowMs() - shared.resolvedAt in 0 until NO_MATCH_RETRY_MS) {
                        return@runCatching noArtistMatch(artistName)
                    }

                    val response = deezerApiService.searchArtist(artistName.trim())
                    // A refused request (quota, server error) is not an answer: store nothing.
                    response.error?.let { error ->
                        return@runCatching Resource.Error(
                            ResourceError.NetworkError(error.message ?: "Deezer refused the artist search")
                        )
                    }
                    val matchedArtist = resolveDeezerArtistMatch(artistName, response.data)
                    val imageUrl = matchedArtist?.pictureXl?.takeIf { it.isRealDeezerPhoto() }
                        ?: matchedArtist?.pictureBig?.takeIf { it.isRealDeezerPhoto() }

                    artistImageCacheDao.upsert(ArtistImageCacheEntity(lookupKey, imageUrl, nowMs()))
                    if (imageUrl != null) {
                        libraryIndexDao.updateArtistRemoteImageUrl(artistName, imageUrl)
                        Resource.Success(imageUrl)
                    } else {
                        noArtistMatch(artistName)
                    }
                }.getOrElse { throwable ->
                    Resource.Error(
                        ResourceError.NetworkError(
                            throwable.message ?: "Deezer artist search failed"
                        )
                    )
                }
            }
        }

    override suspend fun getAlbumArtUrl(albumTitle: String, artistName: String): Resource<String> =
        withContext(ioDispatcher) {
            runCatching {
                // 1. Check local cache — avoid network if already enriched
                val cached = libraryIndexDao.getAlbumByTitleAndArtist(albumTitle, artistName)
                val cachedUrl = cached?.remoteArtUrl
                if (!cachedUrl.isNullOrBlank()) {
                    return@runCatching Resource.Success(cachedUrl)
                }

                // 2. Compose a Deezer album query that narrows by both artist and title.
                //    Using the advanced Deezer query syntax (artist:"x" album:"y") yields
                //    significantly tighter results than a plain text query alone.
                val query = buildString {
                    if (artistName.isNotBlank()) append("artist:\"$artistName\" ")
                    append("album:\"$albumTitle\"")
                }

                val response = deezerApiService.searchAlbum(query)
                val coverUrl = response.data.firstOrNull()?.let { album ->
                    album.coverXl?.takeIf { it.isNotBlank() }
                        ?: album.coverBig?.takeIf { it.isNotBlank() }
                }

                if (coverUrl != null) {
                    // 3. Write back to Room so the next call is a cache hit
                    libraryIndexDao.updateAlbumRemoteArtUrl(albumTitle, artistName, coverUrl)
                    Resource.Success(coverUrl)
                } else {
                    Resource.Error(
                        ResourceError.NetworkError(
                            "No album cover found on Deezer for \"$albumTitle\" by \"$artistName\""
                        )
                    )
                }
            }.getOrElse { throwable ->
                Resource.Error(
                    ResourceError.NetworkError(
                        throwable.message ?: "Deezer album search failed"
                    )
                )
            }
        }

    /** Deezer gives photo-less artists a generic picture whose path has an empty hash. */
    private fun String.isRealDeezerPhoto(): Boolean = isNotBlank() && !contains(DEEZER_PLACEHOLDER_PATH)

    private fun noArtistMatch(artistName: String): Resource<String> = Resource.Error(
        ResourceError.NetworkError("No exact artist image match found on Deezer for \"$artistName\"")
    )

    private companion object {
        /**
         * How long a definite "no exact match" answer is trusted before Deezer is asked again,
         * in case the artist has been added there since.
         */
        const val NO_MATCH_RETRY_MS = 7L * 24 * 60 * 60 * 1000

        /** Path fragment of Deezer's generic "no photo" artist picture. */
        const val DEEZER_PLACEHOLDER_PATH = "/images/artist//"
    }
}
