/*
 * Adapted from Kyant0/AndroidLiquidGlass (catalog/components/LiquidButton.kt).
 * Copyright Kyant. Licensed under the Apache License, Version 2.0:
 * http://www.apache.org/licenses/LICENSE-2.0
 */
package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/**
 * Tappable piece of Liquid Glass: refracts what lies behind it at the rim, swells when
 * pressed and blooms a soft light under the finger, like an iOS 26 glass button.
 *
 * The press swell and the glow are read in the layer/draw phases only, so pressing never
 * recomposes the caller. Semantics come from [clickable] (role, enabled state, click
 * action); the [content] keeps its own content descriptions.
 *
 * @param onClick Invoked on a completed tap.
 * @param backdrop What the glass samples. Never pass a backdrop that records this button
 *   (or an ancestor of it): sampling the content being captured recurses.
 * @param shape Outline of the glass. Must be a rounded shape (rounded rectangle, capsule or
 *   circle-sized capsule): the lens needs corner radii.
 * @param modifier Size and placement; the glass fills the resulting bounds.
 * @param enabled When false the button ignores touches and skips the press feedback.
 * @param surfaceColor Fill drawn over the refracted backdrop (tint for legibility or the
 *   accent fill of a primary button). [Color.Unspecified] leaves the glass clear.
 * @param blurRadius Frosting of the sampled backdrop; zero keeps it crisp, which suits a
 *   button laid on an already frosted card.
 * @param castShadow Whether the button drops a soft shadow (free-floating chips).
 * @param lensHeight Rim band of the lens; keep it under half the button's height.
 * @param lensAmount Lens displacement.
 * @param pressSwell Length added to the height when pressed.
 * @param content Centred button content (usually an icon, or an icon + label row).
 */
@Composable
internal fun LiquidGlassButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    surfaceColor: Color = Color.Unspecified,
    blurRadius: Dp = 0.dp,
    castShadow: Boolean = false,
    lensHeight: Dp = LiquidGlassTokens.ButtonLensHeight,
    lensAmount: Dp = LiquidGlassTokens.ButtonLensAmount,
    pressSwell: Dp = LiquidGlassTokens.ButtonPressSwell,
    content: @Composable BoxScope.() -> Unit
) {
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }
    // Disabling removes the gesture handler before it can settle: clear a stuck swell.
    LaunchedEffect(enabled) {
        if (!enabled) interactiveHighlight.reset()
    }

    Box(
        modifier = modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    if (blurRadius > 0.dp) blur(blurRadius.toPx())
                    lens(
                        refractionHeight = lensHeight.toPx(),
                        refractionAmount = lensAmount.toPx()
                    )
                },
                highlight = { Highlight.Default },
                shadow = if (castShadow) {
                    {
                        Shadow(
                            radius = LiquidGlassTokens.ButtonShadowRadius,
                            color = Color.Black.copy(alpha = LiquidGlassTokens.ButtonShadowAlpha)
                        )
                    }
                } else {
                    null
                },
                layerBlock = {
                    // Grow by a fixed length, not a fixed ratio, so a 44 dp chip and the
                    // 72 dp play button swell by the same visual amount.
                    val swell = pressSwell.toPx() / size.height
                    val scale = lerp(1f, 1f + swell, interactiveHighlight.pressProgress)
                    scaleX = scale
                    scaleY = scale
                },
                onDrawSurface = {
                    if (surfaceColor.isSpecified) drawRect(surfaceColor)
                }
            )
            .then(interactiveHighlight.modifier)
            .then(if (enabled) interactiveHighlight.gestureModifier else Modifier)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = null,
                // The swell + glow are the press feedback; a ripple would fight the glass.
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}
