package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.search

import androidx.compose.runtime.Immutable
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Artist
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/** One row of "Recent searches", resolved against the current catalogue. */
@Immutable
sealed interface SearchRecentItem {

    /** Stable identity of the row across catalogue refreshes. */
    val key: String

    /**
     * An artist opened from Search.
     *
     * @property artist Catalogue entry, including the photo once it is known.
     */
    data class ArtistItem(val artist: Artist) : SearchRecentItem {
        override val key: String = "artist_${artist.id}"
    }

    /**
     * An album opened from Search.
     *
     * @property album Catalogue entry of the album.
     */
    data class AlbumItem(val album: Album) : SearchRecentItem {
        override val key: String = "album_${album.id}"
    }

    /**
     * A track played from Search.
     *
     * @property track Catalogue entry of the track.
     */
    data class TrackItem(val track: Track) : SearchRecentItem {
        override val key: String = "track_${track.id}"
    }
}
