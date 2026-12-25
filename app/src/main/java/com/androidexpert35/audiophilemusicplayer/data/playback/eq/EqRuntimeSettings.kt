package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve

/**
 * What the audio thread needs to know about the equalizer, in one immutable snapshot.
 *
 * @property curve Curve to apply.
 * @property isComparing Whether the listener is hearing the original at matched loudness.
 */
internal data class EqRuntimeSettings(
    val curve: EqCurve,
    val isComparing: Boolean = false,
)
