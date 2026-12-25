package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.isAudibleAt
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.preampDb

/**
 * Describes an equalizer that is processing the current track.
 *
 * @param curve Curve in use.
 * @param sampleRateHz Rate at which it is applied; bands too close to Nyquist are left out.
 */
internal fun activeEqStatus(curve: EqCurve, sampleRateHz: Int): EqStatus.Active = EqStatus.Active(
    bandCount = curve.bands.count { it.isAudibleAt(sampleRateHz) },
    // Adding zero turns a negative zero into a plain one, which would be shown as "-0.0".
    preampDb = curve.preampDb(sampleRateHz).toFloat() + 0f,
)

/**
 * Describes what the Audiophile engine did with the equalizer when it opened a track.
 *
 * @param runtime The listener's equalizer, or `null` when it was switched off.
 * @param isDsdTransport Whether the track reaches the DAC as native DSD or DoP.
 * @param stageRateHz Rate of the equalizer stage, or `null` when the track plays without one.
 * @param isRefusedByDac Whether the DAC refused the processed format.
 */
internal fun sessionEqStatus(
    runtime: EqRuntimeHolder?,
    isDsdTransport: Boolean,
    stageRateHz: Int?,
    isRefusedByDac: Boolean,
): EqStatus = when {
    runtime == null -> EqStatus.Off
    isDsdTransport -> EqStatus.BypassedDsd
    isRefusedByDac -> EqStatus.UnsupportedByDac
    stageRateHz != null -> activeEqStatus(runtime.settings.curve, stageRateHz)
    else -> EqStatus.Off
}
