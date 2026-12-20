package com.androidexpert35.audiophilemusicplayer.presentation.screen.player

import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * Supplies the indexed encoded bitrate until live playback telemetry is available.
 *
 * @param track Indexed track.
 * @return Encoded bitrate in kbps, or zero when it is unknown.
 */
internal fun indexedBitrateKbps(track: Track): Int = track.bitrateKbps ?: 0
