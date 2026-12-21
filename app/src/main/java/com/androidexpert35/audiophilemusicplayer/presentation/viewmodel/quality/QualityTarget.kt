package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * What a quality sheet checks: one track, or the tracks of one album.
 */
sealed interface QualityTarget {

    /**
     * A single track, from the song menu or the player.
     *
     * @property track Track to check.
     */
    data class OfTrack(val track: Track) : QualityTarget

    /**
     * An album, from the album menu.
     *
     * @property title Album title shown in the sheet header.
     * @property artistName Album artist shown in the meta line.
     * @property tracks Every track of the album in display order, verifiable or not.
     */
    data class OfAlbum(val title: String, val artistName: String, val tracks: List<Track>) : QualityTarget
}
