package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * One line of the album quality list.
 *
 * @property track Album track, in album order.
 * @property state What the quality check knows about it.
 */
data class QualityAlbumRow(val track: Track, val state: QualityAlbumRowState)
