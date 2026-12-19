package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerSignalLineFormatterTest {

    private val hiResFlac = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true)

    @Test
    fun `given hi-res flac telemetry when building then tag codec and pcm shape are shown`() {
        val telemetry = AudioTelemetry(
            streamInfo = OutputStreamInfo.Pcm(AudioCodec.FLAC, 96_000, 24, 4_608),
            isDirectPlayback = TelemetryStatus.ACTIVE,
            isBitPerfect = TelemetryStatus.ACTIVE,
        )

        val spec = PlayerSignalLineFormatter.build(hiResFlac, telemetry, fallbackBitrateKbps = 4_608)

        assertEquals(PlayerQualityTag.HiRes, spec.tag)
        assertEquals("FLAC · 24-bit / 96 kHz", spec.formatText)
        assertEquals(PlayerPathStatus.BIT_PERFECT, spec.pathStatus)
    }

    @Test
    fun `given no telemetry yet when building then file format is used`() {
        val spec = PlayerSignalLineFormatter.build(hiResFlac, AudioTelemetry.IDLE, fallbackBitrateKbps = 0)

        assertEquals("FLAC · 24-bit / 96 kHz", spec.formatText)
        assertEquals(PlayerPathStatus.NONE, spec.pathStatus)
    }

    @Test
    fun `given fractional sample rate when building then rate keeps the chip comma format`() {
        val cdFlac = AudioFormat(44_100, 16, 2, AudioCodec.FLAC, true)

        val spec = PlayerSignalLineFormatter.build(cdFlac, AudioTelemetry.IDLE, fallbackBitrateKbps = 0)

        assertEquals("FLAC · 16-bit / 44,1 kHz", spec.formatText)
        // Previous chip rule: every lossless file counts as Hi-Res.
        assertEquals(PlayerQualityTag.HiRes, spec.tag)
    }

    @Test
    fun `given lossy mp3 when building then no tag and codec with bitrate are shown`() {
        val mp3 = AudioFormat(48_000, 16, 2, AudioCodec.MP3, false)
        val telemetry = AudioTelemetry(
            streamInfo = OutputStreamInfo.Pcm(AudioCodec.MP3, 48_000, 16, 320),
        )

        val spec = PlayerSignalLineFormatter.build(mp3, telemetry, fallbackBitrateKbps = 318)

        assertNull(spec.tag)
        assertEquals("MP3 · 320 kbps", spec.formatText)
    }

    @Test
    fun `given lossy file before telemetry when building then estimated bitrate is shown`() {
        val aac = AudioFormat(44_100, 16, 2, AudioCodec.AAC, false)

        val spec = PlayerSignalLineFormatter.build(aac, AudioTelemetry.IDLE, fallbackBitrateKbps = 256)

        assertEquals("AAC · 256 kbps", spec.formatText)
    }

    @Test
    fun `given lossy file without bitrate when building then only codec is shown`() {
        val mp3 = AudioFormat(44_100, 16, 2, AudioCodec.MP3, false)

        val spec = PlayerSignalLineFormatter.build(mp3, AudioTelemetry.IDLE, fallbackBitrateKbps = 0)

        assertEquals("MP3", spec.formatText)
    }

    @Test
    fun `given native dsd telemetry when building then dsd rate tag and bit clock are shown`() {
        val dsf = AudioFormat(DsdRate.DSD128.sampleRateHz, 1, 2, AudioCodec.DSD_128, true)
        val telemetry = AudioTelemetry(
            streamInfo = OutputStreamInfo.Dsd(
                codec = AudioCodec.DSD_128,
                sourceContainer = "DSF",
                sourceDsdRate = DsdRate.DSD128,
                outputMode = DsdOutputMode.NativeDsd(maxRate = DsdRate.DSD128),
            ),
            isDirectPlayback = TelemetryStatus.ACTIVE,
        )

        val spec = PlayerSignalLineFormatter.build(dsf, telemetry, fallbackBitrateKbps = 0)

        assertEquals(PlayerQualityTag.Dsd("DSD128"), spec.tag)
        assertEquals("1 bit · 5,6 MHz", spec.formatText)
        assertEquals(PlayerPathStatus.DIRECT, spec.pathStatus)
    }

    @Test
    fun `given dsd file before telemetry when building then it is still described as dsd`() {
        val dsf = AudioFormat(DsdRate.DSD64.sampleRateHz, 1, 2, AudioCodec.DSD_64, true)

        val spec = PlayerSignalLineFormatter.build(dsf, AudioTelemetry.IDLE, fallbackBitrateKbps = 0)

        assertEquals(PlayerQualityTag.Dsd("DSD64"), spec.tag)
        assertEquals("1 bit · 2,8 MHz", spec.formatText)
    }

    @Test
    fun `given unknown codec and format when building then format text is empty`() {
        val unknown = AudioFormat(0, 0, 0, AudioCodec.UNKNOWN, false)

        val spec = PlayerSignalLineFormatter.build(unknown, AudioTelemetry.IDLE, fallbackBitrateKbps = 0)

        assertNull(spec.tag)
        assertEquals("", spec.formatText)
    }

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

    @Test
    fun `given dsd128 file tagged dsd64 by the scanner before telemetry when building then the stored rate wins`() {
        // The library maps every DSD file to DSD_64 but keeps the real sample rate.
        val dsf = AudioFormat(DsdRate.DSD128.sampleRateHz, 1, 2, AudioCodec.DSD_64, true)

        val spec = PlayerSignalLineFormatter.build(dsf, AudioTelemetry.IDLE, fallbackBitrateKbps = 0)

        assertEquals(PlayerQualityTag.Dsd("DSD128"), spec.tag)
        assertEquals("1 bit · 5,6 MHz", spec.formatText)
    }
}
