package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/** Prevent route capabilities from overriding the collector's signal verdict. */
class TelemetryDialogMappersTest {
    @Test
    fun `only active playback on a confirmed local path earns the seal`() {
        val usb = BitPerfectDiagnostics(
            pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
            outputRouteKind = OutputRouteKind.USB,
            isDirectUsbBypass = true,
        )
        for (status in TelemetryStatus.entries) {
            val telemetry = AudioTelemetry(isBitPerfect = status, bitPerfectDiagnostics = usb)
            val expected = if (status == TelemetryStatus.ACTIVE) AudioPathStatus.DIRECT_BIT_PERFECT
                else AudioPathStatus.DIRECT_SUPPORTED
            assertEquals(expected, outputVerdict(telemetry))
        }
    }

    @Test
    fun `missing routing information stays unknown`() {
        assertEquals(AudioPathStatus.UNKNOWN, outputVerdict(AudioTelemetry.IDLE))
    }

    @Test
    fun `unconfirmed paths keep their distinct verdicts`() {
        for (path in AudioPathStatus.entries - AudioPathStatus.DIRECT_BIT_PERFECT) {
            val telemetry = AudioTelemetry(
                isBitPerfect = TelemetryStatus.ACTIVE,
                bitPerfectDiagnostics = BitPerfectDiagnostics(pathStatus = path),
            )
            assertEquals(path, outputVerdict(telemetry))
        }
    }

    @Test
    fun `display zoom keeps the same relative content width on phones`() {
        for (width in listOf(336f, 360f, 384f, 411.43f)) {
            assertEquals(411.43f, width / telemetryLayoutScale(width), 0.01f)
        }
    }

    @Test
    fun `narrow windows stop shrinking and wide screens keep the original scale`() {
        assertEquals(0.8f, telemetryLayoutScale(280f), 0.001f)
        assertEquals(1f, telemetryLayoutScale(600f), 0.001f)
    }
}
