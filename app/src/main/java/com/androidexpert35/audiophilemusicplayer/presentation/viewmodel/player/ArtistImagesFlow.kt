package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player

import com.androidexpert35.audiophilemusicplayer.domain.model.track.extractNavigableArtistNames
import com.tony.coreui.domain.resource.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Builds the photos shown next to each artist of a track credit in the player's "Go to" menu.
 *
 * Emits an empty map first, so a previous credit's portraits never linger, then a growing
 * map after each artist whose [lookup] returns a non-blank URL. Artists whose lookup fails
 * or returns nothing are skipped and keep the person placeholder. Keys are the names from
 * [extractNavigableArtistNames], the same ones the menu rows are built from.
 *
 * @param credit Raw artist credit of the current track; blank yields only the empty map.
 * @param lookup Resolves one artist's photo URL (Room cache first, then Deezer).
 * @return A cold flow of name → photo URL snapshots.
 */
internal fun artistImagesFor(
    credit: String,
    lookup: suspend (String) -> Resource<String>,
): Flow<Map<String, String>> = flow {
    emit(emptyMap())
    var images = emptyMap<String, String>()
    extractNavigableArtistNames(credit).forEach { artist ->
        val result = lookup(artist)
        if (result is Resource.Success && result.data.isNotBlank()) {
            images = images + (artist to result.data)
            emit(images)
        }
    }
}
