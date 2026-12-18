package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerTelemetrySection
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.AudioInfoRow
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import org.junit.Rule
import org.junit.Test

/** Checks the route verdict and disclosure on the actual Material sheet. */
class AudioTelemetryDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val usb = AudioTelemetry(
        streamInfo = OutputStreamInfo.Pcm(AudioCodec.FLAC, 96_000, 24, 3200),
        isAudiophileEngineActive = true,
        isBitPerfect = TelemetryStatus.ACTIVE,
        isDirectPlayback = TelemetryStatus.ACTIVE,
        bitPerfectDiagnostics = BitPerfectDiagnostics(
            pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
            activeDeviceName = "USB DAC",
            outputRouteKind = OutputRouteKind.USB,
            isDirectUsbBypass = true,
        ),
    )

    private fun show(telemetry: AudioTelemetry) {
        compose.setContent {
            AudiophileMusicPlayerTheme {
                val format = if (telemetry.streamInfo is OutputStreamInfo.Dsd) {
                    AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, true)
                } else {
                    AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true)
                }
                AudioTelemetryDialog(format, telemetry, 3200) {}
            }
        }
        compose.waitForIdle()
    }

    private fun label(id: Int) = compose.onNodeWithText(context.getString(id))

    @Test
    fun confirmedUsbExposesTechnicalDetailsOnDemand() {
        show(usb)
        label(R.string.telemetry_output_bit_perfect_confirmed).assertIsDisplayed()
        label(R.string.telemetry_output_details).performScrollTo().performClick()
        label(R.string.telemetry_bit_perfect).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun attenuatedUsbCannotClaimBitPerfect() {
        show(
            usb.copy(
                isBitPerfect = TelemetryStatus.INACTIVE,
                bitPerfectDiagnostics = usb.bitPerfectDiagnostics?.copy(isSoftwareVolumeAtUnity = false),
            )
        )
        label(R.string.telemetry_output_bit_perfect_confirmed).assertDoesNotExist()
        label(R.string.telemetry_output_direct).assertIsDisplayed()
    }

    @Test
    fun dopKeepsSourceRateAndCarrierSeparate() {
        val dop = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.DoP(176_400),
            OutputStreamInfo.Dsd.PcmOutput(176_400, 24),
        )
        show(usb.copy(streamInfo = dop))
        label(R.string.telemetry_dop_pcm_rate).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("24-bit / 176.4 kHz").assertIsDisplayed()
    }

    @Test
    fun playerLabelFollowsEngineOutputWhenSwitchingToBluetooth() {
        val telemetry = mutableStateOf(usb)
        compose.setContent {
            AudiophileMusicPlayerTheme {
                AudioInfoRow(telemetry, onClick = {})
            }
        }
        compose.onNodeWithText("24 bit · 96 kHz").assertIsDisplayed()
        compose.runOnIdle {
            telemetry.value = usb.copy(
                streamInfo = OutputStreamInfo.Pcm(AudioCodec.AAC, 48_000, 16, 320),
                bitPerfectDiagnostics = usb.bitPerfectDiagnostics?.copy(
                    outputRouteKind = OutputRouteKind.BLUETOOTH,
                    isDirectUsbBypass = false
                )
            )
        }
        compose.onNodeWithText("16 bit · 48 kHz").assertIsDisplayed()
        compose.onNodeWithText("24 bit · 96 kHz").assertDoesNotExist()
    }

    @Test
    fun playerQualityOpensNativeDsdDetails() {
        val native = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.NativeDsd(DsdRate.DSD64)
        )
        compose.setContent {
            AudiophileMusicPlayerTheme {
                val format = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, true)
                val telemetry = remember { mutableStateOf(usb.copy(streamInfo = native)) }
                PlayerTelemetrySection(format, telemetry, 0) { openDetails ->
                    AudioInfoRow(telemetry, onClick = openDetails)
                }
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.cd_audio_info)).performClick()
        label(R.string.telemetry_dsd_effective_rate).performScrollTo().assertIsDisplayed()
        label(R.string.telemetry_dop_pcm_rate).assertDoesNotExist()
    }

    @Test
    fun convertedDsdShowsReportedPcmFormat() {
        val converted = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.Unsupported,
            OutputStreamInfo.Dsd.PcmOutput(96_000, 24),
        )
        show(usb.copy(streamInfo = converted, isBitPerfect = TelemetryStatus.INACTIVE))
        label(R.string.telemetry_resampled_dsd_note).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("24-bit / 96 kHz").assertIsDisplayed()
        label(R.string.telemetry_dop_pcm_rate).assertDoesNotExist()
    }

    @Test
    fun bluetoothKeepsRoutingDiagnosticsHidden() {
        show(usb.copy(bitPerfectDiagnostics = BitPerfectDiagnostics(outputRouteKind = OutputRouteKind.BLUETOOTH)))
        label(R.string.telemetry_system_managed).assertIsDisplayed()
        label(R.string.telemetry_output_bit_perfect_confirmed).assertDoesNotExist()
        label(R.string.telemetry_output_details).assertDoesNotExist()
    }
}
