package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind

/**
 * Output destination named by the player's bottom output pill.
 *
 * Mirrors [OutputRouteKind] but folds `OTHER`, `UNKNOWN` and missing diagnostics into
 * [GENERIC], which the pill labels "Audio output".
 */
internal enum class PlayerOutputRoute {
    /** A USB DAC, through the direct USB path or Android's USB audio route. */
    USB_DAC,

    /** A Bluetooth audio device. */
    BLUETOOTH,

    /** Wired headphones on the analog jack or an adapter. */
    WIRED,

    /** The phone's built-in speaker. */
    BUILT_IN,

    /** Any other or not-yet-reported route. */
    GENERIC;

    companion object {
        /**
         * Resolves the route from the telemetry's bit-perfect diagnostics.
         *
         * @param telemetry Current playback telemetry snapshot.
         * @return The pill route; [GENERIC] when the route is unknown.
         */
        fun from(telemetry: AudioTelemetry): PlayerOutputRoute =
            when (telemetry.bitPerfectDiagnostics?.outputRouteKind) {
                OutputRouteKind.USB -> USB_DAC
                OutputRouteKind.BLUETOOTH -> BLUETOOTH
                OutputRouteKind.WIRED -> WIRED
                OutputRouteKind.BUILT_IN -> BUILT_IN
                OutputRouteKind.OTHER, OutputRouteKind.UNKNOWN, null -> GENERIC
            }
    }
}
