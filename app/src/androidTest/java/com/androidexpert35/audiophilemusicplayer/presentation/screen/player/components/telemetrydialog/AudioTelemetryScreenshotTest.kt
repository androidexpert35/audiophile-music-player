package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.platform.app.InstrumentationRegistry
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
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Renders the audio details sheet in several states and saves top/bottom PNGs for visual review.
 *
 * It asserts nothing and writes files, so it only runs when asked for with the instrumentation
 * argument `telemetryScreenshots=true` (see `docs/ai/testing.md`).
 */
class AudioTelemetryScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun onlyWhenRequested() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("telemetryScreenshots") == "true")
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val flac = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true)
    private val flacSd = AudioFormat(48_000, 16, 2, AudioCodec.FLAC, true)
    private val dsdFile = AudioFormat(5_644_800, 1, 2, AudioCodec.DSD_128, true)

    private val usbDiagnostics = BitPerfectDiagnostics(
        pathStatus = AudioPathStatus.DIRECT_BIT_PERFECT,
        activeDeviceName = "FiiO K7",
        outputRouteKind = OutputRouteKind.USB,
        isDirectUsbBypass = true,
    )

    private val usb = AudioTelemetry(
        streamInfo = OutputStreamInfo.Pcm(AudioCodec.FLAC, 96_000, 24, 3200),
        isAudiophileEngineActive = true,
        isBitPerfect = TelemetryStatus.ACTIVE,
        isDirectPlayback = TelemetryStatus.ACTIVE,
        bitPerfectDiagnostics = usbDiagnostics,
    )

    private val bluetooth = usb.copy(
        isBitPerfect = TelemetryStatus.INACTIVE,
        isDirectPlayback = TelemetryStatus.INACTIVE,
        bitPerfectDiagnostics = BitPerfectDiagnostics(
            pathStatus = AudioPathStatus.RESAMPLED,
            activeDeviceName = "WH-1000XM5",
            outputRouteKind = OutputRouteKind.BLUETOOTH,
        ),
    )

    private val dsd = usb.copy(
        streamInfo = OutputStreamInfo.Dsd(
            AudioCodec.DSD_128, "DSF", DsdRate.DSD128, DsdOutputMode.NativeDsd(DsdRate.DSD128),
        ),
    )

    private val resampled = AudioTelemetry(
        streamInfo = OutputStreamInfo.Pcm(AudioCodec.FLAC, 48_000, 16, 0),
        isAudiophileEngineActive = false,
        isBitPerfect = TelemetryStatus.INACTIVE,
        isDirectPlayback = TelemetryStatus.INACTIVE,
        bitPerfectDiagnostics = BitPerfectDiagnostics(
            pathStatus = AudioPathStatus.RESAMPLED,
            activeDeviceName = "Speaker",
            outputRouteKind = OutputRouteKind.BUILT_IN,
        ),
    )

    @Test fun usbBitPerfect() = capture("usb_bit_perfect", flac, usb, true)

    @Test fun bluetooth() = capture("bluetooth", flac, bluetooth, true)

    @Test fun dsdNative() = capture("dsd_native", dsdFile, dsd, false)

    @Test fun resampled() = capture("resampled", flacSd, resampled, true)

    private fun capture(name: String, format: AudioFormat, telemetry: AudioTelemetry, expanded: Boolean) {
        compose.setContent {
            AudiophileMusicPlayerTheme {
                TelemetrySheetContent(
                    audioFormat = format,
                    telemetry = telemetry,
                    albumId = 0L,
                    onDismiss = {},
                    detailsInitiallyExpanded = expanded,
                )
            }
        }
        compose.waitForIdle()
        save("${name}_top.png")
        repeat(4) {
            compose.onRoot().performTouchInput { swipeUp() }
            compose.waitForIdle()
        }
        save("${name}_bottom.png")
    }

    private fun save(fileName: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(context.getExternalFilesDir(null), "telemetry-shots").apply { mkdirs() }
        FileOutputStream(File(dir, fileName)).use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
