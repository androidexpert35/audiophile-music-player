package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.libraryLayoutScale
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto

/**
 * Full-size frame that keeps a Settings page at the Editorial mockup's proportions on every phone.
 *
 * Samsung, Oppo and other skins default to a larger display size, so a dp is physically bigger and
 * fewer fit across the screen. Inside this frame the density is scaled by [libraryLayoutScale],
 * so dp and sp measurements cover the same share of the screen as on the 390 px Editorial mockup. The
 * user's own font-size setting is kept, as `TelemetryViewport` does. The shell bottom padding
 * (measured in system dp) is converted so it still clears the bottom bar, and the minimum touch
 * target stays 48 system dp. Insets are pixel based and need no conversion.
 *
 * @param modifier Optional [Modifier] for the frame.
 * @param content Page content, measured with the scaled density.
 */
@Composable
internal fun SettingsViewport(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val system = LocalDensity.current
        val scale = libraryLayoutScale(maxWidth.value)
        val density = remember(system, scale) { Density(system.density * scale, system.fontScale) }
        val shellBottomPadding = LocalShellBottomPadding.current
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalMinimumInteractiveComponentSize provides 48.dp / scale,
            LocalShellBottomPadding provides shellBottomPadding / scale,
        ) {
            ProvideTextStyle(
                TextStyle(
                    fontFamily = EditorialRoboto,
                    letterSpacing = 0.sp,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                )
            ) { content() }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, widthDp = 360, heightDp = 200)
@Composable
private fun SettingsViewportPreview() {
    AudiophileMusicPlayerTheme {
        SettingsViewport { Text("Impostazioni") }
    }
}
