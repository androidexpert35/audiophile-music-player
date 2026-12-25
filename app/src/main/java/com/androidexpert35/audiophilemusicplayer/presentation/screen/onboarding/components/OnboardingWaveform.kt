package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingScreenKind
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Decorative waveform that retains its identity through scanning, success and failure. */
@Composable
internal fun OnboardingWaveform(kind: OnboardingScreenKind, progress: Float, modifier: Modifier = Modifier) {
    val animatedProgress = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(MotionTokens.DurationMedium, easing = MotionTokens.EasingStandard),
        label = "Onboarding progress"
    )
    Canvas(modifier) {
        val factor = size.width / T.WaveWidth.value
        // Bars follow the height on their own, so a shorter canvas keeps the full-width wave.
        val heightFactor = size.height / T.ArtHeight.value
        val left = (size.width - T.WaveWidth.value * factor) / 2f
        val width = T.WaveBarWidth * factor
        val unlit = AudiophileOnSurfaceVariant.copy(alpha = T.UnlitAlpha)
        val filled = animatedProgress.value * T.WaveBars.size
        T.WaveBars.forEachIndexed { index, barHeight ->
            val failedTail = kind == OnboardingScreenKind.ScanFailed && index >= T.FailedBarCount
            val height = if (failedTail) width else barHeight * heightFactor
            val color = when (kind) {
                OnboardingScreenKind.Ready -> if (index < T.ReadyBarCount) AudiophilePrimary else T.WaveBlue
                OnboardingScreenKind.ScanFailed -> if (failedTail) unlit else AudiophilePrimary
                OnboardingScreenKind.Scanning -> lerp(unlit, AudiophilePrimary, (filled - index).coerceIn(0f, 1f))
                else -> unlit
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(left + (T.WaveStart + index * T.WavePitch) * factor, (size.height - height) / 2f),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2f)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun WaveformPreview() {
    OnboardingWaveform(OnboardingScreenKind.Scanning, 0.62f, Modifier.size(T.WaveWidth, T.ArtHeight))
}
