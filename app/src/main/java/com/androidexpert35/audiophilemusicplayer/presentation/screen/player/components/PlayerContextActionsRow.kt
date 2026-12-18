package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R

/** Presents the player's audio, lyrics, and queue shortcuts as a quiet icon row.
 *
 * @param isQueueEnabled Whether the queue shortcut can be opened.
 * @param onQueueClick Opens the current playback queue.
 * @param onLyricsClick Opens lyrics for the current track.
 * @param onAudioClick Opens audio format and routing details.
 * @param modifier Modifier applied to the row.
 */
@Composable
internal fun PlayerContextActionsRow(
    isQueueEnabled: Boolean,
    onQueueClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onAudioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Outer shortcuts sit 28 % of the width from the centre, as in Apple Music.
        val sideInset = (maxWidth * (0.5f - SHORTCUT_CENTER_OFFSET) - 24.dp).coerceAtLeast(0.dp)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = sideInset),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onAudioClick, modifier = Modifier.size(48.dp)) {
                PlayerActionGlyph(kind = Shortcut.SIGNAL, description = stringResource(R.string.cd_audio_info))
            }
            IconButton(onClick = onLyricsClick, modifier = Modifier.size(48.dp)) {
                PlayerActionGlyph(kind = Shortcut.LYRICS, description = stringResource(R.string.cd_open_lyrics))
            }
            IconButton(onClick = onQueueClick, enabled = isQueueEnabled, modifier = Modifier.size(48.dp)) {
                PlayerActionGlyph(kind = Shortcut.QUEUE, description = stringResource(R.string.cd_open_playback_queue))
            }
        }
    }
}

private const val SHORTCUT_CENTER_OFFSET = 0.28f

private enum class Shortcut { SIGNAL, LYRICS, QUEUE }

@Composable
private fun PlayerActionGlyph(kind: Shortcut, description: String) {
    val ink = Color.White
    Canvas(Modifier.size(26.dp).semantics { contentDescription = description }) {
        val stroke = 1.65.dp.toPx()
        when (kind) {
            Shortcut.SIGNAL -> {
                val heights = listOf(.18f, .48f, .84f, .48f, .18f)
                heights.forEachIndexed { index, fraction ->
                    val x = size.width * (0.10f + index * 0.20f)
                    val height = size.height * fraction
                    drawLine(ink, Offset(x, (size.height - height) / 2f), Offset(x, (size.height + height) / 2f), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
            Shortcut.LYRICS -> {
                val left = size.width * .14f
                val top = size.height * .18f
                val width = size.width * .72f
                val height = size.height * .58f
                drawRoundRect(ink, Offset(left, top), Size(width, height), cornerRadius = CornerRadius(5.dp.toPx()), style = Stroke(width = stroke))
                drawLine(ink, Offset(left + width * .24f, top + height), Offset(left + width * .12f, size.height * .88f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(left + width * .12f, size.height * .88f), Offset(left + width * .39f, top + height), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(left + width * .25f, top + height * .38f), Offset(left + width * .75f, top + height * .38f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(left + width * .25f, top + height * .67f), Offset(left + width * .65f, top + height * .67f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            Shortcut.QUEUE -> {
                val startX = size.width * .33f
                listOf(.25f, .5f, .75f).forEach { y ->
                    drawCircle(ink, radius = stroke * .72f, center = Offset(size.width * .14f, size.height * y))
                    drawLine(ink, Offset(startX, size.height * y), Offset(size.width * .9f, size.height * y), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
        }
    }
}
