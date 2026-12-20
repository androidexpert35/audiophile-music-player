package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppViewport

/**
 * Scales the library and forwards its converted shell clearance to the content.
 *
 * @param shellBottomPadding Measured clearance for the floating shell, in system dp.
 * @param modifier Viewport bounds measured in system density.
 * @param useSystemFontScale Whether to keep the system font magnification.
 * @param content Catalogue UI receiving clearance in reference dp.
 */
@Composable
internal fun LibraryViewport(
    shellBottomPadding: Dp,
    modifier: Modifier = Modifier,
    useSystemFontScale: Boolean = true,
    content: @Composable BoxWithConstraintsScope.(scaledShellBottomPadding: Dp) -> Unit,
) {
    CompositionLocalProvider(LocalShellBottomPadding provides shellBottomPadding) {
        AppViewport(modifier, useSystemFontScale) {
            content(LocalShellBottomPadding.current)
        }
    }
}
