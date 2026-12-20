package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album

/**
 * One genre the listener can browse from the idle Search page.
 *
 * @property name Genre as written in the tags; also the argument of the genre track list.
 * @property covers Albums whose artwork can fill the tile, best first. The next one is used when an
 *   address turns out to have no artwork; empty when no album of the genre has an address.
 */
@Immutable
data class SearchGenreTile(
    val name: String,
    val covers: List<Album>,
)
