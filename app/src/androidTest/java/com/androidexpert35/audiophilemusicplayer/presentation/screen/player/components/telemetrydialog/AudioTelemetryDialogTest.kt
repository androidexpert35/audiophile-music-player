package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioPathStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.BitPerfectDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputRouteKind
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerSignalLine
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerTelemetrySheetHost
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import org.junit.Rule
import org.junit.Test

/**
 * Checks the route verdict and disclosure on the real audio-details sheet, and that the
 * redesigned player's signal line opens it through [PlayerTelemetrySheetHost].
 */
class AudioTelemetryDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val flac = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true)
    private val dsdFile = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, true)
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
                val format = if (telemetry.streamInfo is OutputStreamInfo.Dsd) dsdFile else flac
                AudioTelemetryDialog(format, telemetry) {}
            }
        }
        compose.waitForIdle()
    }

    /**
     * Hosts the redesigned player's signal line and the sheet host, wired as in
     * `PlayerContent`: the line opens the sheet through one shared visibility state.
     */
    private fun showPlayerSignalLine(format: AudioFormat, telemetry: AudioTelemetry) {
        compose.setContent {
            AudiophileMusicPlayerTheme {
                val telemetryState = remember { mutableStateOf(telemetry) }
                val sheetVisible = remember { mutableStateOf(false) }
                PlayerSignalLine(
                    audioFormat = format,
                    bitrateKbps = null,
                    onClick = { sheetVisible.value = true },
                )
                PlayerTelemetrySheetHost(
                    visible = sheetVisible,
                    audioFormat = format,
                    telemetryState = telemetryState,
                    albumId = 0L,
                    onDismiss = { sheetVisible.value = false },
                )
            }
        }
        compose.waitForIdle()
    }

    private fun label(id: Int) = compose.onNodeWithText(context.getString(id))

    /** The signal line's description starts with "Audio quality details" and adds the format. */
    private fun openSheetFromSignalLine() {
        compose.onNodeWithContentDescription(context.getString(R.string.cd_audio_info), substring = true)
            .performClick()
        compose.waitForIdle()
    }

    @Test
    fun confirmedUsbExposesTechnicalDetailsOnDemand() {
        show(usb)
        label(R.string.telemetry_output_bit_perfect_confirmed).assertIsDisplayed()
        label(R.string.telemetry_output_details).performScrollTo().performClick()
        label(R.string.telemetry_bit_perfect).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun attenuatedUsbRetainsBitPerfectVerdict() {
        show(
            usb.copy(
                bitPerfectDiagnostics = usb.bitPerfectDiagnostics?.copy(isSoftwareVolumeAtUnity = false),
            )
        )
        label(R.string.telemetry_output_bit_perfect_confirmed).assertIsDisplayed()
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
    fun signalLineKeepsFileFormatWhenSwitchingToBluetooth() {
        val telemetry = mutableStateOf(usb)
        compose.setContent {
            AudiophileMusicPlayerTheme {
                val sheetVisible = remember { mutableStateOf(false) }
                PlayerSignalLine(
                    audioFormat = flac,
                    bitrateKbps = null,
                    onClick = { sheetVisible.value = true },
                )
                PlayerTelemetrySheetHost(
                    visible = sheetVisible,
                    audioFormat = flac,
                    telemetryState = telemetry,
                    albumId = 0L,
                    onDismiss = { sheetVisible.value = false },
                )
            }
        }
        label(R.string.player_hires_tag).assertIsDisplayed()
        compose.onNodeWithText("FLAC · 24-bit / 96 kHz").assertIsDisplayed()
        compose.runOnIdle {
            telemetry.value = usb.copy(
                streamInfo = OutputStreamInfo.Pcm(AudioCodec.AAC, 48_000, 16, 320),
                bitPerfectDiagnostics = usb.bitPerfectDiagnostics?.copy(
                    outputRouteKind = OutputRouteKind.BLUETOOTH,
                    isDirectUsbBypass = false,
                ),
            )
        }
        label(R.string.player_hires_tag).assertIsDisplayed()
        compose.onNodeWithText("FLAC · 24-bit / 96 kHz").assertIsDisplayed()
        compose.onNodeWithText("AAC · 16-bit / 48 kHz").assertDoesNotExist()
        openSheetFromSignalLine()
        label(R.string.telemetry_system_managed).assertIsDisplayed()
    }

    @Test
    fun signalLineOpensNativeDsdDetails() {
        val native = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.NativeDsd(DsdRate.DSD64)
        )
        showPlayerSignalLine(dsdFile, usb.copy(streamInfo = native))
        compose.onNodeWithText("DSD64").assertIsDisplayed()
        label(R.string.dialog_audio_details_title).assertDoesNotExist()
        openSheetFromSignalLine()
        label(R.string.dialog_audio_details_title).assertIsDisplayed()
        label(R.string.telemetry_dsd_effective_rate).performScrollTo().assertIsDisplayed()
        label(R.string.telemetry_dop_pcm_rate).assertDoesNotExist()
    }

    @Test
    fun closeButtonDismissesSheetOpenedFromSignalLine() {
        showPlayerSignalLine(flac, usb)
        openSheetFromSignalLine()
        label(R.string.dialog_audio_details_title).assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.action_close)).performClick()
        compose.waitForIdle()
        label(R.string.dialog_audio_details_title).assertDoesNotExist()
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

    private val resampled = usb.copy(
        isBitPerfect = TelemetryStatus.INACTIVE,
        isDirectPlayback = TelemetryStatus.INACTIVE,
        bitPerfectDiagnostics = BitPerfectDiagnostics(
            pathStatus = AudioPathStatus.RESAMPLED,
            activeDeviceName = "USB DAC",
            outputRouteKind = OutputRouteKind.USB,
        ),
    )
    private val bluetooth = usb.copy(
        bitPerfectDiagnostics = BitPerfectDiagnostics(outputRouteKind = OutputRouteKind.BLUETOOTH),
    )

    @Test
    fun goldBadgeOnlyOnConfirmedBitPerfect() {
        show(usb)
        compose.onNodeWithTag(TelemetryGoldBadgeTag, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(TelemetryOutlinedBadgeTag, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun resampledShowsOutlinedBadge() {
        show(resampled)
        compose.onNodeWithTag(TelemetryGoldBadgeTag, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag(TelemetryOutlinedBadgeTag, useUnmergedTree = true).assertExists()
    }

    @Test
    fun bluetoothShowsOutlinedBadgeNoteAndNoDisclosure() {
        show(bluetooth)
        compose.onNodeWithTag(TelemetryGoldBadgeTag, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag(TelemetryOutlinedBadgeTag, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(TelemetryBluetoothNoteTag, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(TelemetryDisclosureTag, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun usbOutputStageShowsTheFormat() {
        // Built with the production formatter so the non-breaking spaces match.
        val format = formatPcmShape(24, 96_000)
        val formatOnOutputStage = hasText(format, substring = true) and
            hasAnyAncestor(hasTestTag(TelemetrySignalStageTag + 4))
        // Positive control: the same matcher finds the format on the USB output stage.
        show(usb)
        compose.onAllNodes(formatOnOutputStage, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun bluetoothOutputStageHasNoFormat() {
        show(bluetooth)
        compose.onNodeWithTag(TelemetrySignalStageTag + 4, useUnmergedTree = true).assertExists()
        compose.onAllNodes(
            hasText(formatPcmShape(24, 96_000), substring = true) and
                hasAnyAncestor(hasTestTag(TelemetrySignalStageTag + 4)),
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    @Test
    fun disclosureTogglesTechnicalDetails() {
        show(usb)
        label(R.string.telemetry_bit_perfect).assertDoesNotExist()
        compose.onNodeWithTag(TelemetryDisclosureTag, useUnmergedTree = true).performScrollTo().performClick()
        compose.waitForIdle()
        label(R.string.telemetry_bit_perfect).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun dsdSectionHeaderOnlyForDsdStreams() {
        val native = OutputStreamInfo.Dsd(
            AudioCodec.DSD_64, "DSF", DsdRate.DSD64, DsdOutputMode.NativeDsd(DsdRate.DSD64)
        )
        show(usb.copy(streamInfo = native))
        label(R.string.settings_dsd_section_title).assertExists()
    }

    @Test
    fun pcmStreamHasNoDsdSectionHeader() {
        show(usb)
        label(R.string.settings_dsd_section_title).assertDoesNotExist()
    }

    @Test
    fun resampledExplanationAppearsOnlyOnce() {
        show(resampled)
        val explanation = context.getString(R.string.telemetry_output_android_managed_explanation)
        compose.onAllNodesWithText(explanation, useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithTag(TelemetryDisclosureTag, useUnmergedTree = true).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText(explanation, useUnmergedTree = true).assertCountEquals(1)
    }
}
