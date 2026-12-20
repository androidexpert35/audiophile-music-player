package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.size
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Draws the five rounded bars of the app icon in the reference proportions. */
@Composable
internal fun OnboardingLogo(failed: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val factor = minOf(size.width / T.LogoWidth.value, size.height / T.LogoHeight.value)
        val left = (size.width - T.LogoWidth.value * factor) / 2f
        val top = (size.height - T.LogoHeight.value * factor) / 2f
        T.LogoBars.forEachIndexed { index, height ->
            val color = if (index < 3) AudiophilePrimary else T.WaveBlue
            drawRoundRect(
                color = color.copy(alpha = if (failed) T.FailedLogoAlpha else 1f),
                topLeft = Offset(left + index * T.LogoPitch * factor, top + (T.LogoHeight.value - height) * factor / 2),
                size = Size(T.LogoBarWidth * factor, height * factor),
                cornerRadius = CornerRadius(T.LogoBarWidth * factor / 2)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun LogoPreview() {
    OnboardingLogo(false, Modifier.size(T.LogoWidth, T.LogoHeight))
}
