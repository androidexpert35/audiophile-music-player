/*
 * Adapted from Kyant0/AndroidLiquidGlass (catalog/utils/InteractiveHighlight.kt).
 * Copyright Kyant. Licensed under the Apache License, Version 2.0:
 * http://www.apache.org/licenses/LICENSE-2.0
 */
package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.fastCoerceIn
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The soft light that blooms inside liquid glass under the finger.
 *
 * Attach [modifier] to the glass surface (draws the glow) and [gestureModifier] to the
 * element that receives touches. [position] maps the raw touch offset to where the glow
 * should be centred; by default it follows the finger.
 */
@Stable
internal class InteractiveHighlight(
    private val animationScope: CoroutineScope,
    private val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset }
) {

    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero

    /** 0 → 1 while a finger is down; read in draw/layer phases to drive a press swell. */
    val pressProgress: Float get() = pressProgressAnimation.value

    private val shader: RuntimeShader? =
        if (isRuntimeShaderSupported()) {
            RuntimeShader(
                """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}"""
            )
        } else {
            null
        }

    val modifier: Modifier = Modifier.drawWithContent {
        val progress = pressProgressAnimation.value
        if (progress > 0f) {
            val glowShader = shader
            if (glowShader != null) {
                drawRect(Color.White.copy(alpha = 0.08f * progress), blendMode = BlendMode.Plus)
                val center = position(size, positionAnimation.value)
                glowShader.setFloatUniform("size", size.width, size.height)
                glowShader.setColorUniform("color", Color.White.copy(alpha = 0.15f * progress))
                glowShader.setFloatUniform("radius", size.minDimension * 1.5f)
                glowShader.setFloatUniform(
                    "position",
                    center.x.fastCoerceIn(0f, size.width),
                    center.y.fastCoerceIn(0f, size.height)
                )
                drawRect(ShaderBrush(glowShader.asComposeShader()), blendMode = BlendMode.Plus)
            } else {
                drawRect(Color.White.copy(alpha = 0.25f * progress), blendMode = BlendMode.Plus)
            }
        }
        drawContent()
    }

    val gestureModifier: Modifier = Modifier.pointerInput(this) {
        inspectDragGestures(
            onDragStart = { down ->
                startPosition = down.position
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                    launch { positionAnimation.snapTo(startPosition) }
                }
            },
            onDragEnd = { settle() },
            onDragCancel = { settle() }
        ) { change, _ ->
            animationScope.launch { positionAnimation.snapTo(change.position) }
        }
    }

    /** Drops any press feedback at once (e.g. the button was disabled mid-press). */
    fun reset() {
        animationScope.launch {
            launch { pressProgressAnimation.snapTo(0f) }
            launch { positionAnimation.snapTo(startPosition) }
        }
    }

    private fun settle() {
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
        }
    }
}
