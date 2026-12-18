package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileNight

/** Light catching the curved top edge of the player badges and selected tab. */
internal fun capsuleSheen(accent: Color): Brush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.21f),
    0.45f to accent.copy(alpha = 0.09f),
    0.83f to accent.copy(alpha = 0.05f),
    1f to Color.White.copy(alpha = 0.13f),
)

/**
 * Give compact metadata a glass rim without capturing the underlying artwork again.
 *
 * @param accent Format tint shared with the foreground icon or label.
 * @return Rounded surface that clips its content and touch feedback.
 */
@Composable
internal fun Modifier.glassCapsule(accent: Color): Modifier {
    val sheen = remember(accent) { capsuleSheen(accent) }
    val rim = remember(accent) {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.6f),
            0.3f to accent.copy(alpha = 0.24f),
            0.74f to Color.White.copy(alpha = 0.10f),
            1f to accent.copy(alpha = 0.48f),
        )
    }
    return clip(CircleShape)
        .background(AudiophileNight.copy(alpha = 0.58f))
        .background(sheen)
        .border(1.dp, rim, CircleShape)
}
