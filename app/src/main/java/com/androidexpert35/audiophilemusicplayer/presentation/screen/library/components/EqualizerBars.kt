package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/** Per-bar half-cycle of the artboard's `eq` keyframes (0.7 s, 0.5 s, 0.9 s). */
private val BarHalfCycleMillis = intArrayOf(700, 500, 900)

/** Lowest bar scale of the `eq` keyframes. */
private const val BAR_MIN_SCALE = 0.35f

/** Static bar heights shown when the system asks for reduced motion. */
private val ReducedMotionScales = floatArrayOf(0.6f, 1f, 0.45f)

/**
 * Animated teal equaliser overlay drawn on the cover of the playing Songs row.
 *
 * Three bars bounce from the bottom like the artboard's CSS `eq` animation; each scale is
 * read inside `graphicsLayer`, so the bounce redraws without recomposing the row. When
 * the user turned animations off (animator duration scale 0, Android's "remove
 * animations"), the bars stand still at fixed heights.
 *
 * @param modifier Optional [Modifier]; the overlay fills it.
 * @param coverOverlay Whether to dim the artwork behind the bars.
 */
@Composable
internal fun EqualizerBars(modifier: Modifier = Modifier, coverOverlay: Boolean = true) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val reduceMotion = remember(context, isInspection) {
        !isInspection && Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    val description = stringResource(R.string.cd_now_playing)
    val barColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (coverOverlay) AudiophileBlack.copy(alpha = LibraryEditorialTokens.EqualizerScrimAlpha) else Color.Transparent)
            .semantics { contentDescription = description },
        contentAlignment = if (coverOverlay) Alignment.BottomCenter else Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(bottom = if (coverOverlay) LibraryEditorialTokens.EqualizerBottomPadding else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.EqualizerBarGap),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (reduceMotion) {
                ReducedMotionScales.forEach { scale -> Bar(color = barColor, scale = { scale }) }
            } else {
                val transition = rememberInfiniteTransition(label = "EqualizerBars")
                val scales: List<State<Float>> = BarHalfCycleMillis.mapIndexed { index, millis ->
                    transition.animateFloat(
                        initialValue = BAR_MIN_SCALE,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(millis, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "EqualizerBar$index",
                    )
                }
                scales.forEach { scale -> Bar(color = barColor, scale = { scale.value }) }
            }
        }
    }
}

@Composable
private fun Bar(color: Color, scale: () -> Float) {
    Box(
        modifier = Modifier
            .width(LibraryEditorialTokens.EqualizerBarWidth)
            .height(LibraryEditorialTokens.EqualizerBarHeight)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                scaleY = scale()
            }
            .background(color, RoundedCornerShape(2.dp)),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF17284A)
@Composable
private fun EqualizerBarsPreview() {
    AudiophileMusicPlayerTheme {
        EqualizerBars(modifier = Modifier.size(46.dp))
    }
}
