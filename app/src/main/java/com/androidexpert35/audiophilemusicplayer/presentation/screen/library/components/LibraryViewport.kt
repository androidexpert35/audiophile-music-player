package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Width of the Editorial artboards: every Library token is measured on this frame. */
private const val REFERENCE_WIDTH_DP = 390f

/** Narrowest scale applied (≈ 312 dp wide windows); below it the layout reflows instead. */
private const val MIN_LAYOUT_SCALE = 0.8f

/**
 * Widest scale applied (≈ 450 dp wide phones). Tablets, foldables and landscape keep this
 * scale and get more room instead of an ever larger layout.
 */
private const val MAX_LAYOUT_SCALE = 1.15f

/**
 * Scale that maps the window width onto the 390 dp Editorial artboard.
 *
 * Samsung and Oppo phones ship with a larger default display size, so their windows are
 * only ~360–384 dp wide; a Pixel is ~411 dp. Scaling the density by `width / 390` makes the
 * Library occupy the same fraction of the screen on every phone, i.e. identical to the
 * mockup, instead of crowding or clipping on zoomed displays.
 *
 * @param widthDp Available width in system dp.
 * @return Density multiplier, clamped to `[0.8, 1.15]`.
 */
internal fun libraryLayoutScale(widthDp: Float): Float =
    (widthDp / REFERENCE_WIDTH_DP).coerceIn(MIN_LAYOUT_SCALE, MAX_LAYOUT_SCALE)

/**
 * Lays the Library out on the 390 dp Editorial frame whatever the phone's display size.
 *
 * Inside [content], 1 dp is one artboard px of the current screen width (see
 * [libraryLayoutScale]); Android's font scale is retained by default; album Editorial content uses the fixed
 * reference scale to prevent manufacturer text magnification from changing its layout. Touch targets keep at least 48 system dp, and the floating shell's
 * bottom padding, which is measured in system dp, is converted to the scaled unit before
 * it is handed to [content]. Popups opened from inside (menus) follow the same scale.
 *
 * @param shellBottomPadding Space reserved for the mini-player and tab bar, in system dp.
 * @param modifier Optional [Modifier] for the viewport.
 * @param useSystemFontScale Whether to retain the system text magnification.
 * @param content Library content, receiving the shell padding in the scaled unit.
 */
@Composable
internal fun LibraryViewport(
    shellBottomPadding: Dp,
    modifier: Modifier = Modifier,
    useSystemFontScale: Boolean = true,
    content: @Composable BoxWithConstraintsScope.(scaledShellBottomPadding: Dp) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val system = LocalDensity.current
        val scale = libraryLayoutScale(maxWidth.value)
        val density = remember(system, scale, useSystemFontScale) {
            Density(system.density * scale, if (useSystemFontScale) system.fontScale else 1f)
        }
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalMinimumInteractiveComponentSize provides (48.dp / scale),
        ) {
            content(shellBottomPadding / scale)
        }
    }
}
