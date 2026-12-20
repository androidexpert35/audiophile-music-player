package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileOutputStream
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Saves the five volume pill states on `#090B10` at widths 360, 390 and 411 as PNGs for visual review.
 *
 * It asserts nothing and writes files, so it only runs when asked for with the instrumentation
 * argument `volumeScreenshots=true` (see `docs/ai/testing.md`). Files go to the app's external
 * files directory, folder `volume-shots`.
 */
class VolumePillScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun onlyWhenRequested() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("volumeScreenshots") == "true")
    }

    @Test
    fun captureAllStates() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.getExternalFilesDir(null), "volume-shots").apply { mkdirs() }
        val width = mutableIntStateOf(360)
        val current = mutableStateOf(VolumeTestStates.first())
        compose.setVolumeHost(width, background = Color(0xFF090B10)) {
            val state = current.value
            UsbVolumeOverlay(
                isVisible = true,
                volumePct = state.pct,
                onVolumeChange = {},
                isDsdLocked = state.isDsd,
                isUsbMode = state.isUsb,
            )
        }
        for (state in VolumeTestStates) {
            compose.runOnIdle { current.value = state }
            for (w in listOf(360, 390, 411)) {
                compose.runOnIdle { width.intValue = w }
                compose.waitForIdle()
                val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
                FileOutputStream(File(dir, "${state.key}_w$w.png")).use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
    }
}
