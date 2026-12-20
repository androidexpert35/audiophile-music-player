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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding

private data class ViewportScale(val systemDensity: Density, val scale: Float)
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
        val density = remember(system, scale, useSystemFontScale) {
            Density(system.density * scale, if (useSystemFontScale) system.fontScale else 1f)
        }
        val shellPadding = LocalShellBottomPadding.current
        CompositionLocalProvider(
            LocalViewportScale provides ViewportScale(system, scale),
            LocalDensity provides density,
            LocalMinimumInteractiveComponentSize provides 48.dp / scale,
            LocalShellBottomPadding provides (if (inherited == null) shellPadding / scale else shellPadding),
        ) { content() }
    }
}
