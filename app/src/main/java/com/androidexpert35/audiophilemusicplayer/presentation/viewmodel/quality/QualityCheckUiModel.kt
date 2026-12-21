package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * Immutable snapshot rendered by the quality sheet.
 *
 * @property track Track shown in the track sheet: the bound track, or the album row opened from the
 *   album list; `null` while nothing is open or the album list is shown.
 * @property album Album the sheet is bound to, or `null` for a single-track sheet.
 * @property albumRows The album's tracks in order with their state.
 * @property albumPhase Progress or summary of the album.
 * @property tab Chart currently shown; kept when the sheet is closed and reopened.
 * @property whyExpanded Whether the "Perché" evidence list is open.
 * @property phase Live analysis, stored verdict or failure of [track].
 * @property spectrogram Stored spectrogram of a valid result, or `null` while it loads.
 * @property spectrogramMissing True when the cached image was evicted: the report is shown and the
 *   chart waits for the rebuild the analysis queue has already started.
 */
data class QualityCheckUiModel(
    val track: Track? = null,
    val album: QualityTarget.OfAlbum? = null,
    val albumRows: List<QualityAlbumRow> = emptyList(),
    val albumPhase: QualityAlbumPhase = QualityAlbumPhase.Analysing(),
    val tab: QualityTab = QualityTab.SPECTROGRAM,
    val whyExpanded: Boolean = false,
    val phase: QualityTrackPhase = QualityTrackPhase.Analysing(),
    val spectrogram: Spectrogram? = null,
    val spectrogramMissing: Boolean = false
)
