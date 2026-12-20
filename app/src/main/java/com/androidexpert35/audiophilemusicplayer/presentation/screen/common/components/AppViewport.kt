package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding

private data class ViewportScale(
    val systemDensity: Density,
    val systemViewConfiguration: ViewConfiguration,
    val scale: Float,
    val fontScale: Float,
)
private val LocalViewportScale = staticCompositionLocalOf<ViewportScale?> { null }

/**
 * Measures a surface on the shared 390 dp artboard while preserving physical insets.
 *
 * @param modifier Modifier measured in the parent density.
 * @param useSystemFontScale Whether to retain the user's font magnification.
 * @param content Surface measured in reference dp and sp.
 */
@Composable
internal fun AppViewport(
    modifier: Modifier = Modifier,
    useSystemFontScale: Boolean = true,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        // Popups and modal windows can inherit this composition local even when their
        // Compose owner supplies a new LocalDensity. Always derive from the system
        // density captured at the surface root, never from an already scaled value.
        val inherited = LocalViewportScale.current
        val system = inherited?.systemDensity ?: LocalDensity.current
        val scale = inherited?.scale ?: appLayoutScale(maxWidth.value)
        val systemConfiguration = inherited?.systemViewConfiguration ?: LocalViewConfiguration.current
        val fontScale = if (useSystemFontScale) system.fontScale else 1f
        val viewport = remember(system, systemConfiguration, scale, fontScale) {
            ViewportScale(system, systemConfiguration, scale, fontScale)
        }
        val shellPadding = LocalShellBottomPadding.current
        CompositionLocalProvider(
            LocalViewportScale provides viewport,
            LocalShellBottomPadding provides (if (inherited == null) shellPadding / scale else shellPadding),
        ) { RestoreViewportDensity { content() } }
    }
}

/** Returns physical system density for gestures, independent of the Editorial scale. */
@Composable
internal fun currentSystemDensity(): Density =
    LocalViewportScale.current?.systemDensity ?: LocalDensity.current

/**
 * Restores the viewport density inside a separate Compose window, which has its own owner.
 * This provider adds no layout node, so menus keep their intrinsic measurement and scopes.
 *
 * @param content Popup or dialog body in the inherited viewport units.
 */
@Composable
internal fun RestoreViewportDensity(content: @Composable () -> Unit) {
    val viewport = LocalViewportScale.current
    if (viewport == null) {
        content()
    } else {
        val density = remember(viewport) {
            Density(viewport.systemDensity.density * viewport.scale, viewport.fontScale)
        }
        // Layout uses reference dp, but pointer hit testing must retain the system
        // target size (especially when the shell disables Material layout expansion).
        val configuration = remember(viewport) {
            object : ViewConfiguration by viewport.systemViewConfiguration {
                override val minimumTouchTargetSize: DpSize =
                    viewport.systemViewConfiguration.minimumTouchTargetSize.let {
                        DpSize(it.width / viewport.scale, it.height / viewport.scale)
                    }
            }
        }
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalViewConfiguration provides configuration,
            LocalMinimumInteractiveComponentSize provides 48.dp / viewport.scale,
            content = content,
        )
    }
}
