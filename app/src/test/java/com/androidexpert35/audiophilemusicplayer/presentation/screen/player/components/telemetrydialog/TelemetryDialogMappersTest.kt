package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSecondary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private val pcm96 = OutputStreamInfo.Pcm(AudioCodec.FLAC, 96_000, 24, 3200)
    private val nativeDsd = OutputStreamInfo.Dsd(
        AudioCodec.DSD_128, "DSF", DsdRate.DSD128, DsdOutputMode.NativeDsd(DsdRate.DSD128),
    )
    private val usbDiagnostics = BitPerfectDiagnostics(
        pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
        activeDeviceName = "FiiO K7",
        outputRouteKind = OutputRouteKind.USB,
        isDirectUsbBypass = true,
    )
    private val usbTelemetry = AudioTelemetry(
        streamInfo = pcm96,
        isBitPerfect = TelemetryStatus.ACTIVE,
        isDirectPlayback = TelemetryStatus.ACTIVE,
        bitPerfectDiagnostics = usbDiagnostics,
    )
    private val bluetoothTelemetry = usbTelemetry.copy(
        bitPerfectDiagnostics = BitPerfectDiagnostics(outputRouteKind = OutputRouteKind.BLUETOOTH),
    )

    @Test
    fun `hero format of PCM is rate and depth`() {
        assertEquals(
            listOf(HeroFormatPart("96", "kHz"), HeroFormatPart("24", "bit")),
            heroFormatParts(pcm96, Locale.US),
        )
    }

    @Test
    fun `hero format uses the locale decimal separator`() {
        val cd = OutputStreamInfo.Pcm(AudioCodec.FLAC, 44_100, 16, 1411)
        assertEquals("44,1", heroFormatParts(cd, Locale.ITALY).first().number)
        assertEquals("44.1", heroFormatParts(cd, Locale.US).first().number)
    }

    @Test
    fun `hero format of native DSD is rate family and bit clock`() {
        assertEquals(
            listOf(HeroFormatPart("DSD128", null), HeroFormatPart("5,6", "MHz")),
            heroFormatParts(nativeDsd, Locale.ITALY),
        )
    }

    @Test
    fun `hero format of resampled DSD is the PCM output`() {
        val resampled = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.Unsupported,
            OutputStreamInfo.Dsd.PcmOutput(96_000, 24),
        )
        assertEquals(
            listOf(HeroFormatPart("96", "kHz"), HeroFormatPart("24", "bit")),
            heroFormatParts(resampled, Locale.US),
        )
    }

    @Test
    fun `hero format of unknown stream is a dash`() {
        assertEquals(listOf(HeroFormatPart("—", null)), heroFormatParts(OutputStreamInfo.Unknown, Locale.US))
    }

    @Test
    fun `spec line of USB PCM`() {
        assertEquals("PCM · STEREO · FiiO K7", heroSpecLine(pcm96, 2, "FiiO K7", false, "Engine output", null))
    }

    @Test
    fun `spec line of native DSD names the mode`() {
        assertEquals(
            "1 BIT · STEREO · Nativo · FiiO K7",
            heroSpecLine(nativeDsd, 2, "FiiO K7", false, "Engine output", "Nativo"),
        )
    }

    @Test
    fun `spec line of Bluetooth has no device`() {
        assertEquals("Uscita motore · PCM", heroSpecLine(pcm96, 2, "WH-1000XM5", true, "Uscita motore", null))
    }

    @Test
    fun `spec line of unknown stream without details is a dash`() {
        assertEquals("—", heroSpecLine(OutputStreamInfo.Unknown, 0, null, false, "Engine output", null))
    }

    @Test
    fun `gold badge only on a confirmed bit-perfect path`() {
        for (path in AudioPathStatus.entries) {
            for (status in TelemetryStatus.entries) {
                val telemetry = AudioTelemetry(
                    streamInfo = pcm96,
                    isBitPerfect = status,
                    bitPerfectDiagnostics = BitPerfectDiagnostics(pathStatus = path),
                )
                val accents = pathAccents(telemetry)
                val gold = path == AudioPathStatus.DIRECT_BIT_PERFECT && status == TelemetryStatus.ACTIVE
                assertEquals("$path/$status", gold, accents.isGoldBadge)
                assertEquals("$path/$status", if (gold) AudiophilePrimary else TelemetryEditorialTokens.RailNeutral, accents.rail)
                if (!gold) assertNotEquals("$path/$status", HiResGold, accents.accent)
            }
        }
    }

    @Test
    fun `bit-perfect path is gold with a teal output`() {
        val accents = pathAccents(usbTelemetry)
        assertTrue(accents.isGoldBadge)
        assertEquals(HiResGold, accents.accent)
        assertEquals(AudiophilePrimary, accents.outputRing)
        assertEquals(AudiophilePrimary, accents.outputIcon)
    }

    @Test
    fun `bluetooth is lavender and never gold`() {
        val accents = pathAccents(bluetoothTelemetry)
        assertFalse(accents.isGoldBadge)
        assertEquals(AudiophileSecondary, accents.accent)
        assertEquals(AudiophileSecondary, accents.outputRing)
        assertEquals(AudiophileSecondary, accents.outputIcon)
    }

    @Test
    fun `unknown route stays neutral`() {
        val accents = pathAccents(AudioTelemetry.IDLE)
        assertEquals(TelemetryEditorialTokens.StageRingColor, accents.outputRing)
        assertEquals(AudiophileOnSurface, accents.outputIcon)
    }

    @Test
    fun `hero sentence of Bluetooth`() {
        assertEquals(R.string.telemetry_hero_bluetooth, heroSentenceRes(bluetoothTelemetry))
    }

    @Test
    fun `hero sentence of bit-perfect PCM`() {
        assertEquals(R.string.telemetry_hero_bit_perfect_pcm, heroSentenceRes(usbTelemetry))
    }

    @Test
    fun `hero sentence of bit-perfect native DSD`() {
        assertEquals(R.string.telemetry_hero_native_dsd, heroSentenceRes(usbTelemetry.copy(streamInfo = nativeDsd)))
    }

    @Test
    fun `bit-perfect DoP has no dedicated hero sentence`() {
        val dop = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.DoP(176_400),
            OutputStreamInfo.Dsd.PcmOutput(176_400, 24),
        )
        assertNull(heroSentenceRes(usbTelemetry.copy(streamInfo = dop)))
    }

    @Test
    fun `attenuated or mixer bit-perfect PCM has no dedicated hero sentence`() {
        val attenuated = usbDiagnostics.copy(isSoftwareVolumeAtUnity = false)
        assertNull(heroSentenceRes(usbTelemetry.copy(bitPerfectDiagnostics = attenuated)))
        val mixer = usbDiagnostics.copy(isDirectUsbBypass = false)
        assertNull(heroSentenceRes(usbTelemetry.copy(bitPerfectDiagnostics = mixer)))
        assertNull(heroSentenceRes(usbTelemetry.copy(streamInfo = nativeDsd, bitPerfectDiagnostics = mixer)))
    }

    @Test
    fun `equalized PCM never claims untouched samples`() {
        assertNull(heroSentenceRes(usbTelemetry.copy(eqStatus = EqStatus.Active(bandCount = 3, preampDb = -2.8f))))
    }

    @Test
    fun `spec line of DoP names the DSD family`() {
        val dop = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.DoP(176_400),
            OutputStreamInfo.Dsd.PcmOutput(176_400, 24),
        )
        assertEquals("DSD · STEREO · DoP · FiiO K7", heroSpecLine(dop, 2, "FiiO K7", false, "Engine output", "DoP"))
    }

    @Test
    fun `non bit-perfect verdicts have no dedicated hero sentence`() {
        for (path in AudioPathStatus.entries - AudioPathStatus.DIRECT_BIT_PERFECT) {
            val telemetry = usbTelemetry.copy(bitPerfectDiagnostics = BitPerfectDiagnostics(pathStatus = path))
            assertNull(path.name, heroSentenceRes(telemetry))
        }
        assertNull(heroSentenceRes(usbTelemetry.copy(isBitPerfect = TelemetryStatus.INACTIVE)))
    }

    @Test
    fun `status colours follow the bit-perfect route`() {
        val bp = TelemetryStatusKind.BIT_PERFECT
        assertEquals(HiResGold to true, statusAppearance(bp, TelemetryStatus.ACTIVE, true))
        assertEquals(AudiophileOnSurface to true, statusAppearance(bp, TelemetryStatus.ACTIVE, false))
        assertEquals(
            AudiophilePrimary to true,
            statusAppearance(TelemetryStatusKind.DIRECT_PLAYBACK, TelemetryStatus.ACTIVE, true),
        )
        for (kind in TelemetryStatusKind.entries) {
            for (status in listOf(TelemetryStatus.INACTIVE, TelemetryStatus.UNAVAILABLE)) {
                assertEquals(AudiophileOnSurfaceVariant to false, statusAppearance(kind, status, true))
            }
        }
    }

    @Test
    fun `resampler passes through only on the native USB bypass`() {
        assertTrue(isResamplerPassThrough(usbTelemetry))
        val converted = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.Unsupported,
            OutputStreamInfo.Dsd.PcmOutput(96_000, 24),
        )
        assertFalse(isResamplerPassThrough(usbTelemetry.copy(streamInfo = converted)))
        assertFalse(isResamplerPassThrough(AudioTelemetry.IDLE))
    }
}
