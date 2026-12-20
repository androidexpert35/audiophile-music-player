package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryTrackQuality
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.toLibraryTrackQuality

/**
 * Group tracks by encoded quality, including codec and resolution, to avoid showing an
 * album-wide spec which is true of only some of its tracks.
 *
 * The channel count is irrelevant to the displayed format. Lossless metadata is normalized
 * to the same classification used by Library quality tags.
 *
 * @receiver Indexed album tracks, in canonical disc and track order.
 * @return Groups in first-occurrence order; ties in size favor the first track in album order.
 */
internal fun List<Track>.albumFormatGroups(): Map<AudioFormat, List<Track>> =
    groupBy { it.audioFormat.albumFormatKey() }

/**
 * Identify the quality shown by the signal line and the exceptional specs on each track.
 *
 * @receiver File format indexed from local media.
 * @return Normalized encoded format.
 */
internal fun AudioFormat.albumFormatKey(): AudioFormat =
    copy(channelCount = 0, isLossless = toLibraryTrackQuality() != LibraryTrackQuality.LOSSY)
