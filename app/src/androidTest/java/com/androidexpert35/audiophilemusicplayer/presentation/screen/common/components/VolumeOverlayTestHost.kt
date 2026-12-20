package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.Density
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import java.util.Locale

/** One volume overlay state of the mockup, keyed as in `geometry.json`. */
internal data class VolumeTestState(val key: String, val pct: Int, val isUsb: Boolean, val isDsd: Boolean)

/** The five states of the Editorial volume mockup. */
internal val VolumeTestStates = listOf(
    VolumeTestState("usb-75", 75, isUsb = true, isDsd = false),
    VolumeTestState("system-60", 60, isUsb = false, isDsd = false),
    VolumeTestState("usb-mute", 0, isUsb = true, isDsd = false),
    VolumeTestState("usb-100", 100, isUsb = true, isDsd = false),
    VolumeTestState("dsd-locked", 75, isUsb = true, isDsd = true),
)

/** The device widths, in dp, at which every phone must show the same picture. */
internal val VolumeTestWidths = listOf(360, 384, 390, 411, 432)

/**
 * Hosts [content] as if the screen were [width] dp wide, without changing the emulator size:
 * the system density is physical width / [width], so `AppViewport` sees that width.
 *
 * @param width Simulated width in dp; change it between measurements.
 * @param fontScale System font scale to simulate.
 * @param locale Locale of the string resources.
 * @param background Colour behind the content.
 * @param content Content to host, normally the real `UsbVolumeOverlay`.
 */
internal fun ComposeContentTestRule.setVolumeHost(
    width: MutableIntState,
    fontScale: Float = 1f,
    locale: Locale = Locale.ITALIAN,
    background: Color = Color.Transparent,
    content: @Composable () -> Unit,
) {
    setContent {
        val context = LocalContext.current
        val localized = remember(context, locale) {
            val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
            context.createConfigurationContext(configuration)
        }
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalConfiguration provides localized.resources.configuration,
            LocalResources provides localized.resources,
        ) {
            AudiophileMusicPlayerTheme {
                BoxWithConstraints(Modifier.fillMaxSize().background(background)) {
                    val system = Density(constraints.maxWidth / width.intValue.toFloat(), fontScale)
                    // A density change recreates the activity on a device, so start afresh here too.
                    key(width.intValue) {
                        CompositionLocalProvider(LocalDensity provides system) { content() }
                    }
                }
            }
        }
    }
}
