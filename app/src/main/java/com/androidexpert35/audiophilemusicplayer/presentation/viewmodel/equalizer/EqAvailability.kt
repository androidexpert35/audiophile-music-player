package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus

/** Whether the equalizer can act on what is playing now. */
enum class EqAvailability {
    AVAILABLE,

    /** DSD goes straight to the DAC: the screen is locked, whatever the switch says. */
    DSD_TRANSPORT,

    /** The DAC refused the equalized format; the curve can still be edited. */
    UNSUPPORTED_BY_DAC;

    companion object {
        /**
         * Tells the listener's screens the same story about the current track.
         *
         * @param telemetry Live description of what reaches the output.
         */
        fun of(telemetry: AudioTelemetry): EqAvailability {
            val stream = telemetry.streamInfo
            return when {
                stream is OutputStreamInfo.Dsd && !stream.isResampled -> DSD_TRANSPORT
                telemetry.eqStatus == EqStatus.UnsupportedByDac -> UNSUPPORTED_BY_DAC
                else -> AVAILABLE
            }
        }
    }
}
