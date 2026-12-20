package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album

/**
 * One genre the listener can browse from the idle Search page.
 *
 * @property name Genre as written in the tags; also the argument of the genre track list.
 * @property cover Album whose artwork fills the tile, or `null` when no album of the genre has any.
 */
@Immutable
data class SearchGenreTile(
    val name: String,
    val cover: Album?,
)
