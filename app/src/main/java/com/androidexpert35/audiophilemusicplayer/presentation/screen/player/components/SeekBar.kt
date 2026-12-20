package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialSliderThumb
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialSliderTrack
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialSliderBounds
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import kotlinx.coroutines.delay

/**
 * Seek bar with the elapsed and remaining time labels below a slim custom-drawn track.
 *
 * While the user is dragging, the slider shows the local drag value; once released, it
 * emits a [PlayerUiEvent.SeekTo] with the target position and keeps the thumb on that
 * target until playback catches up ([SeekBarStateResolver]). This prevents the slider
 * from "jumping" on every state update.
 *
 * Both [positionMs] and [durationMs] are lambdas so that the caller can pass
 * references to a Compose `State` object read without subscribing the parent
 * composable. Position ticks therefore recompose only this leaf, not the
 * surrounding player layout.
 *
 * Visuals: a 4 dp track (`onSurfaceVariant` 22 % / `primary`) and a 12 dp `primary`
 * thumb with a 4 dp halo that grows while the thumb is held. The M3 [Slider] keeps its
 * accessibility semantics and its 48 dp touch height, but only reports a 16 dp layout
 * height so the visual spacing matches the design. Times use tabular digits; the right
 * label is the remaining time (`−7:48`).
 *
 * @param positionMs Lambda returning the current playback position in milliseconds.
 * @param durationMs Lambda returning the total track duration in milliseconds.
 * @param onEvent Callback to emit [PlayerUiEvent]s (specifically [PlayerUiEvent.SeekTo]).
 * @param modifier Optional [Modifier] for the root container.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeekBar(
    positionMs: () -> Long,
    durationMs: () -> Long,
    onEvent: (PlayerUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    // Local drag state: NaN when not dragging, a fraction while the thumb is held
    var isDragging by remember { mutableFloatStateOf(Float.NaN) }
    var pendingSeekPositionMs by remember {
        mutableLongStateOf(SeekBarStateResolver.NoPendingSeekPositionMs)
    }
    var pendingSeekDurationMs by remember { mutableLongStateOf(0L) }

    val externalPositionMs = positionMs().coerceAtLeast(0L)
    val externalDurationMs = durationMs().coerceAtLeast(0L)

    LaunchedEffect(
        externalPositionMs,
        externalDurationMs,
        pendingSeekPositionMs,
        pendingSeekDurationMs,
    ) {
        if (
            SeekBarStateResolver.shouldClearPendingSeek(
                externalPositionMs = externalPositionMs,
                externalDurationMs = externalDurationMs,
                pendingSeekPositionMs = pendingSeekPositionMs,
                pendingSeekDurationMs = pendingSeekDurationMs,
            )
        ) {
            pendingSeekPositionMs = SeekBarStateResolver.NoPendingSeekPositionMs
            pendingSeekDurationMs = 0L
        }
    }

    LaunchedEffect(pendingSeekPositionMs) {
        if (pendingSeekPositionMs == SeekBarStateResolver.NoPendingSeekPositionMs) return@LaunchedEffect

        // Avoid pinning the thumb forever if the backend never acknowledges the seek.
        delay(PENDING_SEEK_TIMEOUT_MS)
        if (pendingSeekPositionMs != SeekBarStateResolver.NoPendingSeekPositionMs) {
            pendingSeekPositionMs = SeekBarStateResolver.NoPendingSeekPositionMs
            pendingSeekDurationMs = 0L
        }
    }

    val displayedPositionMs = SeekBarStateResolver.resolveDisplayedPositionMs(
        externalPositionMs = externalPositionMs,
        externalDurationMs = externalDurationMs,
        dragFraction = isDragging,
        pendingSeekPositionMs = pendingSeekPositionMs,
        pendingSeekDurationMs = pendingSeekDurationMs,
    )

    val sliderValue = if (!isDragging.isNaN() && externalDurationMs > 0L) {
        isDragging.coerceIn(0f, 1f)
    } else if (externalDurationMs > 0L) {
        displayedPositionMs.toFloat() / externalDurationMs.toFloat()
    } else {
        0f
    }

    val elapsedText = PlayerTimeFormatter.formatElapsed(displayedPositionMs)
    val remainingText = PlayerTimeFormatter.formatRemaining(displayedPositionMs, externalDurationMs)
    val totalText = PlayerTimeFormatter.formatElapsed(externalDurationMs)
    val seekDescription = stringResource(R.string.cd_player_seek)
    val seekState = stringResource(R.string.player_seek_state, elapsedText, totalText)

    val activeColor = MaterialTheme.colorScheme.primary
    val variantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val inactiveTrackColor = remember(variantColor) {
        variantColor.copy(alpha = PlayerLayoutTokens.SeekInactiveAlpha)
    }
    val haloColor = remember(activeColor) { activeColor.copy(alpha = PlayerLayoutTokens.SeekHaloAlpha) }

    val interactionSource = remember { MutableInteractionSource() }
    val isThumbDragged by interactionSource.collectIsDraggedAsState()
    val isThumbPressed by interactionSource.collectIsPressedAsState()
    val haloWidth by animateDpAsState(
        targetValue = if (isThumbDragged || isThumbPressed) {
            PlayerLayoutTokens.SeekHaloDragging
        } else {
            PlayerLayoutTokens.SeekHalo
        },
        animationSpec = tween(MotionTokens.DurationShort, easing = MotionTokens.EasingStandard),
        label = "seek_halo"
    )

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        // State-based overload: the only one with custom thumb / track slots. The
        // state mirrors the resolved position each composition, as Slider(value) does.
        val sliderState = remember { SliderState(value = sliderValue) }
        sliderState.value = sliderValue
        Slider(
            state = sliderState,
            onValueChange = { isDragging = it },
            onValueChangeFinished = {
                if (!isDragging.isNaN()) {
                    val seekTarget = (isDragging * externalDurationMs).toLong()
                    pendingSeekPositionMs = seekTarget
                    pendingSeekDurationMs = externalDurationMs
                    onEvent(PlayerUiEvent.SeekTo(seekTarget))
                    isDragging = Float.NaN
                }
            },
            interactionSource = interactionSource,
            thumb = {
                EditorialSliderThumb(
                    color = activeColor,
                    haloColor = haloColor,
                    haloWidth = haloWidth,
                    thumbSize = PlayerLayoutTokens.SeekThumb,
                    maxHaloWidth = PlayerLayoutTokens.SeekHaloDragging,
                )
            },
            track = { sliderState ->
                EditorialSliderTrack(
                    sliderState = sliderState,
                    activeColor = activeColor,
                    inactiveColor = inactiveTrackColor,
                    trackHeight = PlayerLayoutTokens.SeekTrackHeight,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .editorialSliderBounds(PlayerLayoutTokens.SeekBarHeight, PlayerLayoutTokens.SeekThumbInset)
                .semantics {
                    contentDescription = seekDescription
                    stateDescription = seekState
                }
        )

        val timeStyle = MaterialTheme.typography.bodySmall.copy(
            fontSize = PlayerLayoutTokens.TimesSize,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
            fontFeatureSettings = "tnum"
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = PlayerLayoutTokens.TimesTop),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = elapsedText,
                style = timeStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = remainingText,
                style = timeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private const val PENDING_SEEK_TIMEOUT_MS = 2_000L
