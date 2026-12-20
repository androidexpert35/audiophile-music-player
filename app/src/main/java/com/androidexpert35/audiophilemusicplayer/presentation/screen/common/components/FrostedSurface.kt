package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.shadow.Shadow

/**
 * The frosted glass of the floating bottom panel, shared with every Editorial menu.
 *
 * @param backdrop Captured content to blur; `null` draws the same surface fully opaque.
 * @param shape Outline of the surface.
 * @param scrim Dimming drawn around the surface, repeated over the blurred content so the
 *   glass matches what is visible next to it.
 * @return The modifier drawing the surface behind the content.
 */
@Composable
internal fun Modifier.frostedSurface(
    backdrop: Backdrop?,
    shape: Shape,
    scrim: Color = Color.Transparent,
): Modifier {
    val tokens = ShellEditorialTokens
    val outline = Color.White.copy(alpha = tokens.BorderAlpha)
    if (backdrop == null) {
        return clip(shape).background(AudiophileSurfaceContainer).border(tokens.BorderWidth, outline, shape)
    }
    // CSS shadow blur is twice its Gaussian sigma. Android's mask filter
    // accepts a radius, using the same radius-to-sigma conversion as blur().
    val shadowRadius = with(LocalDensity.current) {
        ((tokens.ShadowBlur.toPx() / 2f - 0.5f) / 0.57735f).coerceAtLeast(0f).toDp()
    }
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { blur((tokens.BlurSigma.toPx() - 0.5f).coerceAtLeast(0f) / 0.57735f) },
        highlight = null,
        shadow = {
            Shadow(
                radius = shadowRadius,
                offset = DpOffset(0.dp, tokens.ShadowOffset),
                color = Color.Black.copy(alpha = tokens.ShadowAlpha),
            )
        },
        onDrawSurface = {
            drawRect(scrim)
            drawRect(AudiophileSurfaceContainer.copy(alpha = tokens.FillAlpha))
        },
    ).border(tokens.BorderWidth, outline, shape)
}

/**
 * [frostedSurface] for a menu window: samples [LocalEditorialBackdrop] and keeps it recording
 * for as long as the menu is composed.
 *
 * @param shape Outline of the menu.
 * @param scrim Dimming the menu window draws over the app.
 * @return The modifier drawing the surface behind the menu content.
 */
@Composable
internal fun Modifier.frostedMenuSurface(shape: Shape, scrim: Color): Modifier {
    val backdrop = LocalEditorialBackdrop.current
    DisposableEffect(backdrop) {
        backdrop?.let { it.readers++ }
        onDispose { backdrop?.let { it.readers-- } }
    }
    return frostedSurface(backdrop, shape, scrim)
}
