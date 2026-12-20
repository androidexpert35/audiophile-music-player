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

import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppViewport

/** Scales the library and forwards its converted shell clearance to the content. */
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
