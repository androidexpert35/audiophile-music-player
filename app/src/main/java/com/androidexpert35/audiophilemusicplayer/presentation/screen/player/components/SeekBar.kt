package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent
import kotlinx.coroutines.delay

/**
 * Thin seek bar with elapsed, output quality, and remaining time shown beneath it.
 *
 * While the user is dragging, the slider shows the local drag value;
 * once released, it emits a [PlayerUiEvent.SeekTo] with the target
 * position. This prevents the slider from "jumping" on every state update.
 *
 * Both [positionMs] and [durationMs] are lambdas so that the caller can pass
 * references to a Compose `State` object read without subscribing the parent
 * composable. Position ticks therefore recompose only this leaf, not the
 * surrounding player layout.
 *
 * @param positionMs Lambda returning the current playback position in milliseconds.
 * @param durationMs Lambda returning the total track duration in milliseconds.
 * @param quality Centered output format content shown between the time labels.
 * @param onEvent Callback to emit [PlayerUiEvent]s (specifically [PlayerUiEvent.SeekTo]).
 * @param modifier Optional [Modifier] for the root container.
 */
@Composable
internal fun SeekBar(
    positionMs: () -> Long,
    durationMs: () -> Long,
    onEvent: (PlayerUiEvent) -> Unit,
    quality: @Composable () -> Unit,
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

    val elapsedText = formatDuration(displayedPositionMs)
    val remainingText = "-${formatDuration((externalDurationMs - displayedPositionMs).coerceAtLeast(0L))}"

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        val description = stringResource(R.string.cd_player_seek)
        PlayerSlider(
            modifier = Modifier.semantics { contentDescription = description },
            value = sliderValue,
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
            enabled = externalDurationMs > 0L
        )
        // Bring the labels close to the track without shrinking the slider's touch target.
        Box(Modifier.fillMaxWidth().offset(y = (-16).dp), contentAlignment = Alignment.Center) {
            val labelStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
            val labelColor = Color.White.copy(alpha = 0.72f)
            Text(elapsedText, Modifier.align(Alignment.CenterStart), color = labelColor, style = labelStyle)
            Box(Modifier.fillMaxWidth(0.60f), contentAlignment = Alignment.Center) { quality() }
            Text(remainingText, Modifier.align(Alignment.CenterEnd), color = labelColor, style = labelStyle)
        }
    }
}

/**
 * Converts milliseconds to a `mm:ss` formatted string.
 *
 * @param ms Duration in milliseconds.
 * @return Formatted time string (e.g., "03:25").
 */
private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

private const val PENDING_SEEK_TIMEOUT_MS = 2_000L

