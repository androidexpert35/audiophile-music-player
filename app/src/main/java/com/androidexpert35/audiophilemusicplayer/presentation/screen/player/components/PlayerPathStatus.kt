package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus

/**
 * Verified state of the playback path shown by the player's signal line and output pill.
 *
 * Only an `ACTIVE` collector verdict may promote the path, and the player never claims
 * more than the telemetry sheet does:
 * - Bluetooth shows no status (the sheet always reports it as system managed).
 * - Bit-perfect also needs the route diagnostics, when present, to report
 *   `DIRECT_BIT_PERFECT` — the same condition as the sheet's gold seal. Otherwise an
 *   active direct path falls back to [DIRECT].
 */
internal enum class PlayerPathStatus {
    /** The collector confirmed bit-perfect delivery on a direct route. */
    BIT_PERFECT,

    /** Direct playback is active but bit-perfect delivery is not confirmed. */
    DIRECT,

    /** No verdict is active (or the route is Bluetooth); the player shows no status. */
    NONE;

    companion object {
        /**
         * Resolves the path status from live telemetry, bit-perfect first, then direct.
         *
         * @param telemetry Current playback telemetry snapshot.
         * @return The strongest confirmed status, or [NONE].
         */
        fun from(telemetry: AudioTelemetry): PlayerPathStatus {
            val diagnostics = telemetry.bitPerfectDiagnostics
            if (diagnostics?.outputRouteKind == OutputRouteKind.BLUETOOTH) return NONE

            val routeAgrees = diagnostics == null ||
                diagnostics.pathStatus == AudioPathStatus.DIRECT_BIT_PERFECT
            return when {
                telemetry.isBitPerfect == TelemetryStatus.ACTIVE && routeAgrees -> BIT_PERFECT
                telemetry.isDirectPlayback == TelemetryStatus.ACTIVE -> DIRECT
                else -> NONE
            }
        }
    }
}
