package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding

/** Measures a surface on the shared 390 dp artboard while preserving physical insets. */
@Composable
internal fun AppViewport(
    modifier: Modifier = Modifier,
    useSystemFontScale: Boolean = true,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        val system = LocalDensity.current
        val scale = appLayoutScale(maxWidth.value)
        val density = remember(system, scale, useSystemFontScale) {
            Density(system.density * scale, if (useSystemFontScale) system.fontScale else 1f)
        }
        val shellPadding = LocalShellBottomPadding.current
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalMinimumInteractiveComponentSize provides 48.dp / scale,
            LocalShellBottomPadding provides shellPadding / scale,
        ) { content() }
    }
}
