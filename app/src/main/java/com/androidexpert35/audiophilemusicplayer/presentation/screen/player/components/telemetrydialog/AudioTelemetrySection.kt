package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileNight
import com.androidexpert35.audiophilemusicplayer.presentation.theme.paddingMedium
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.RoundedRectangle

/**
 * Refract the sheet artwork behind the output summary and optional DSD panel.
 *
 * @param backdrop Artwork captured outside both sections to avoid recursive sampling.
 * @param content Foreground information kept sharp above the glass.
 */
@Composable
internal fun TelemetrySection(backdrop: Backdrop, content: @Composable () -> Unit) {
    Box(
        Modifier.padding(horizontal = paddingMedium).fillMaxWidth()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RoundedRectangle(24.dp) },
                effects = {
                    vibrancy()
                    blur(LiquidGlassTokens.PanelBlur.toPx())
                    lens(
                        refractionHeight = LiquidGlassTokens.PanelLensHeight.toPx(),
                        refractionAmount = LiquidGlassTokens.PanelLensAmount.toPx(),
                        depthEffect = true,
                    )
                },
                highlight = { Highlight.Default },
                onDrawSurface = { drawRect(AudiophileNight.copy(alpha = 0.49f)) },
            ),
    ) {
        content()
    }
}
