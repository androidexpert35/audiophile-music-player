package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Cached ambient wash behind the welcome and waveform art. */
@Composable
internal fun OnboardingAmbient(bright: Boolean, modifier: Modifier = Modifier) {
    val radius = with(LocalDensity.current) {
        ((T.BlurSigma.toPx() - 0.5f) / 0.57735f).toDp()
    }
    val scrim = remember {
        Brush.verticalGradient(
            0f to AudiophileBlack.copy(alpha = 0.15f),
            0.55f to AudiophileBlack.copy(alpha = 0.5f),
            1f to AudiophileBlack,
        )
    }
    Box(modifier.fillMaxWidth().clipToBounds()) {
        Box(
            Modifier.offset(T.AmbientLeft, T.AmbientTop)
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .size(T.AmbientWidth, T.AmbientHeight)
                .graphicsLayer { alpha = if (bright) 0.6f else 0.5f }
                .blur(radius, BlurredEdgeTreatment.Unbounded)
        ) {
            Box(Modifier.offset(T.BlueCircleX, T.BlueCircleY).size(T.BlueCircleSize)
                .background(T.BlueTint, CircleShape))
            Box(Modifier.offset(T.TealCircleX, T.TealCircleY).size(T.TealCircleSize)
                .background(T.TealTint, CircleShape))
        }
        Box(Modifier.fillMaxWidth().height(T.ScrimHeight).background(scrim))
    }
}

@Preview(widthDp = 390, heightDp = 844, backgroundColor = 0xFF090B10, showBackground = true)
@Composable
private fun AmbientPreview() {
    OnboardingAmbient(bright = true)
}
