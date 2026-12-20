package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerPathStatusTest {
    @Test
    fun `given only direct playback active when resolving path then status is direct`() {
        val telemetry = AudioTelemetry(
            isDirectPlayback = TelemetryStatus.ACTIVE,
            isBitPerfect = TelemetryStatus.INACTIVE,
        )

        assertEquals(PlayerPathStatus.DIRECT, PlayerPathStatus.from(telemetry))
    }

    @Test
    fun `given unconfirmed verdicts when resolving path then no status is shown`() {
        val telemetry = AudioTelemetry(
            isDirectPlayback = TelemetryStatus.UNAVAILABLE,
            isBitPerfect = TelemetryStatus.UNAVAILABLE,
        )

        assertEquals(PlayerPathStatus.NONE, PlayerPathStatus.from(telemetry))
    }

    @Test
    fun `given bluetooth route when resolving path then no status is claimed`() {
        val telemetry = AudioTelemetry(
            isDirectPlayback = TelemetryStatus.ACTIVE,
            isBitPerfect = TelemetryStatus.ACTIVE,
            bitPerfectDiagnostics = BitPerfectDiagnostics(outputRouteKind = OutputRouteKind.BLUETOOTH),
        )

        assertEquals(PlayerPathStatus.NONE, PlayerPathStatus.from(telemetry))
    }

    @Test
    fun `given bit-perfect verdict on a usb route confirmed by diagnostics when resolving path then status is bit-perfect`() {
        val telemetry = AudioTelemetry(
            isDirectPlayback = TelemetryStatus.ACTIVE,
            isBitPerfect = TelemetryStatus.ACTIVE,
            bitPerfectDiagnostics = BitPerfectDiagnostics(
                pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
                outputRouteKind = OutputRouteKind.USB,
            ),
        )

        assertEquals(PlayerPathStatus.BIT_PERFECT, PlayerPathStatus.from(telemetry))
    }

    @Test
    fun `given bit-perfect verdict but diagnostics not bit-perfect when resolving path then status falls back to direct`() {
        val telemetry = AudioTelemetry(
            isDirectPlayback = TelemetryStatus.ACTIVE,
            isBitPerfect = TelemetryStatus.ACTIVE,
            bitPerfectDiagnostics = BitPerfectDiagnostics(
                pathStatus = AudioPathStatus.DIRECT_SUPPORTED,
                outputRouteKind = OutputRouteKind.USB,
            ),
        )

        assertEquals(PlayerPathStatus.DIRECT, PlayerPathStatus.from(telemetry))
    }
}
