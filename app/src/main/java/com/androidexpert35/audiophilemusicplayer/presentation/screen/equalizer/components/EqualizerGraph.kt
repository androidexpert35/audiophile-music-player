package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileNight
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqBandNumbering
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqCurveSampler
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqGraphGeometry
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqValueText
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiEvent
import kotlin.math.roundToInt

/** Test tag of the graph surface, which receives the drag and double tap gestures. */
internal const val EQUALIZER_GRAPH_TAG = "equalizer_graph"

/**
 * The frequency response of the curve, which the listener shapes by dragging its points.
 *
 * The plot is drawn in layers so that each one is rebuilt only when what it shows changes: the
 * grid with the size, the curve with the bands or the sample rate. Touches are read from the
 * latest values without restarting the gesture.
 *
 * @param bands Bands of the curve.
 * @param selectedBandId The highlighted band.
 * @param sampleRateHz Rate the response is computed at.
 * @param isLive The curve is what is heard; otherwise it is drawn dashed and grey.
 * @param isLocked DSD is playing: nothing can be touched.
 * @param compareLevelDb Level of the original while comparing, else null.
 * @param onEvent Receives selection, drag and add intents.
 */
@Composable
internal fun EqualizerGraph(
    bands: List<EqBand>,
    selectedBandId: Int?,
    sampleRateHz: Int,
    isLive: Boolean,
    isLocked: Boolean,
    compareLevelDb: Double?,
    onEvent: (EqualizerUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draggedId by remember { mutableStateOf<Int?>(null) }
    var graphSize by remember { mutableStateOf(IntSize.Zero) }
    val currentBands by rememberUpdatedState(bands)
    val currentSelected by rememberUpdatedState(selectedBandId)
    val currentLocked by rememberUpdatedState(isLocked)
    val currentOnEvent by rememberUpdatedState(onEvent)
    val description = pluralStringResource(R.plurals.equalizer_graph_description, bands.size, bands.size)

    val samples = remember(bands, sampleRateHz) { EqCurveSampler.sample(bands, sampleRateHz) }
    val fillBand = bands.firstOrNull { it.id == selectedBandId && it.isEnabled }.takeIf { isLive }
    val fill = remember(fillBand, sampleRateHz) {
        fillBand?.let { EqCurveSampler.sample(listOf(it), sampleRateHz) }
    }
    val labelMeasurer = rememberTextMeasurer()
    val numbers = remember(bands) { EqBandNumbering.numbers(bands) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(EqualizerTokens.GraphRatio)
            .clip(RoundedCornerShape(EqualizerTokens.GraphCorner))
            .background(AudiophileNight)
            .onSizeChanged { graphSize = it },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .testTag(EQUALIZER_GRAPH_TAG)
                .semantics { contentDescription = description }
                // Points at both ends of the axis are close to where the system listens for Back.
                .systemGestureExclusion()
                .pointerInput(Unit) {
                    detectEqualizerGestures(
                        bands = { currentBands },
                        selectedId = { currentSelected },
                        isLocked = { currentLocked },
                        onDragChanged = { draggedId = it },
                        onEvent = { currentOnEvent(it) },
                    )
                }
                .drawWithCache {
                    val unit = size.width / EqGraphGeometry.WIDTH
                    val style = TextStyle(
                        color = LossyGrey,
                        fontSize = EqualizerTokens.GraphLabelSize,
                        fontFamily = EditorialRobotoMono,
                    )
                    val levels = listOf("+12" to 26f, "+6" to 78f, "−6" to 181f, "−12 dB" to 233f)
                        .map { (text, baseline) -> labelMeasurer.measure(text, style) to baseline }
                    val decades = listOf("50" to 50f, "100" to 100f, "500" to 500f, "1k" to 1_000f, "5k" to 5_000f, "10k" to 10_000f)
                        .map { (text, hz) -> labelMeasurer.measure(text, style) to EqGraphGeometry.x(hz) }
                    onDrawBehind {
                        listOf(29.8f, 81.4f, 184.6f, 236.2f).forEach { y ->
                            drawLine(EqualizerTokens.GridLine, Offset(0f, y * unit), Offset(size.width, y * unit))
                        }
                        listOf(50f, 100f, 200f, 500f, 1_000f, 2_000f, 5_000f, 10_000f).forEach { hz ->
                            val x = EqGraphGeometry.x(hz) * unit
                            drawLine(EqualizerTokens.GridLine, Offset(x, 0f), Offset(x, 266f * unit))
                        }
                        val zero = EqGraphGeometry.ZERO_Y * unit
                        drawLine(EqualizerTokens.ZeroLine, Offset(0f, zero), Offset(size.width, zero))
                        levels.forEach { (layout, baseline) ->
                            drawText(layout, topLeft = Offset(8f * unit, baseline * unit - layout.firstBaseline))
                        }
                        decades.forEach { (layout, x) ->
                            drawText(
                                layout,
                                topLeft = Offset(x * unit - layout.size.width / 2f, 282f * unit - layout.firstBaseline),
                            )
                        }
                    }
                }
                .drawWithCache {
                    val area = fill?.let { values ->
                        curvePath(values, size.width / EqGraphGeometry.WIDTH).apply {
                            val zero = EqGraphGeometry.ZERO_Y * size.width / EqGraphGeometry.WIDTH
                            lineTo(size.width, zero)
                            lineTo(0f, zero)
                            close()
                        }
                    }
                    onDrawBehind { area?.let { drawPath(it, AudiophilePrimary.copy(alpha = 0.16f)) } }
                }
                .drawWithCache {
                    val unit = size.width / EqGraphGeometry.WIDTH
                    val path = curvePath(samples, unit)
                    val stroke = Stroke(
                        width = 2.5.dp.toPx(),
                        join = StrokeJoin.Round,
                        pathEffect = if (isLive) {
                            null
                        } else {
                            PathEffect.dashPathEffect(floatArrayOf(5f * unit, 5f * unit))
                        },
                    )
                    val color = if (isLive) AudiophilePrimary else LossyGrey
                    onDrawBehind { drawPath(path, color, style = stroke) }
                }
                .drawBehind {
                    val unit = size.width / EqGraphGeometry.WIDTH
                    // The selected point is drawn last, so it stays on top of its neighbours.
                    bands.sortedBy { it.id == selectedBandId }.forEach { band ->
                        val isSelected = band.id == selectedBandId && !isLocked
                        val diameter = if (isSelected) {
                            EqualizerTokens.SelectedNodeSize
                        } else {
                            EqualizerTokens.NodeSize
                        }.toPx()
                        val center = Offset(
                            EqGraphGeometry.pointX(band) * unit,
                            EqGraphGeometry.pointY(band) * unit,
                        )
                        val alpha = if (band.isEnabled && !isLocked) 1f else 0.5f
                        val accent = if (isLive) AudiophilePrimary else LossyGrey
                        val body = when {
                            !isSelected -> AudiophileSurfaceContainer
                            isLive -> AudiophilePrimary
                            else -> AudiophileOnSurfaceVariant
                        }
                        drawCircle(body, diameter / 2, center, alpha = alpha)
                        drawCircle(
                            color = if (isSelected) AudiophileNight else accent,
                            radius = diameter / 2 - 1.dp.toPx(),
                            center = center,
                            alpha = alpha,
                            style = Stroke(2.dp.toPx()),
                        )
                        val label = labelMeasurer.measure(
                            numbers[band.id].toString(),
                            TextStyle(
                                color = if (isSelected) AudiophileBlack else AudiophileOnSurface,
                                fontSize = EqualizerTokens.PillText,
                                fontWeight = FontWeight.Bold,
                                fontFamily = EditorialRoboto,
                            ),
                        )
                        drawText(
                            label,
                            topLeft = center - Offset(label.size.width / 2f, label.size.height / 2f),
                            alpha = alpha,
                        )
                    }
                },
        )

        bands.firstOrNull { it.id == draggedId }?.let { DragBubble(band = it, graphSize = graphSize) }

        if (compareLevelDb != null) {
            val locale = LocalConfiguration.current.locales[0]
            GraphPill(
                text = stringResource(R.string.equalizer_compare_banner, EqValueText.signedDb(compareLevelDb, locale)),
                color = HiResGold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** Frequency and gain of the point under the finger, placed where the finger does not hide it. */
@Composable
private fun DragBubble(band: EqBand, graphSize: IntSize) {
    val locale = LocalConfiguration.current.locales[0]
    val frequency = EqValueText.shortFrequency(band.frequencyHz, locale) + " Hz"
    val text = if (EqGraphGeometry.hasGain(band.type)) {
        frequency + " " + EqValueText.signedDb(band.gainDb.toDouble(), locale) + " dB"
    } else {
        frequency
    }
    val x = EqGraphGeometry.pointX(band)
    val y = EqGraphGeometry.pointY(band)
    GraphPill(
        text = text,
        color = AudiophileOnSurface,
        modifier = Modifier
            .offset {
                val unit = graphSize.width / EqGraphGeometry.WIDTH
                IntOffset(
                    ((x - 66f).coerceIn(6f, 220f) * unit).roundToInt(),
                    ((if (y > 84f) y - 66f else y + 34f) * unit).roundToInt(),
                )
            }
            .size(EqualizerTokens.BubbleWidth, EqualizerTokens.BubbleHeight),
    )
}

@Composable
private fun GraphPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = AudiophileBlack,
            fontSize = EqualizerTokens.PillText,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private fun curvePath(samples: DoubleArray, unit: Float): Path = Path().apply {
    samples.forEachIndexed { index, gain ->
        val x = index * EqGraphGeometry.WIDTH / (samples.size - 1) * unit
        val y = EqGraphGeometry.y(gain.toFloat()) * unit
        if (index == 0) moveTo(x, y) else lineTo(x, y)
    }
}

/**
 * Reads the graph gestures: a touch on a point selects it and, past a small slop, drags it; a
 * double tap on empty graph adds a band. Only a grabbed point consumes the touch, so the page can
 * still be scrolled from the rest of the graph.
 */
private suspend fun PointerInputScope.detectEqualizerGestures(
    bands: () -> List<EqBand>,
    selectedId: () -> Int?,
    isLocked: () -> Boolean,
    onDragChanged: (Int?) -> Unit,
    onEvent: (EqualizerUiEvent) -> Unit,
) {
    awaitEachGesture {
        var down = awaitFirstDown()
        if (isLocked()) return@awaitEachGesture
        val unit = size.width / EqGraphGeometry.WIDTH

        fun hit(position: Offset): Int? =
            EqGraphGeometry.hitTest(bands(), selectedId(), position.x / unit, position.y / unit)

        while (true) {
            val grabbed = hit(down.position)
            val band = bands().firstOrNull { it.id == grabbed }
            if (band != null) {
                down.consume()
                onEvent(EqualizerUiEvent.SelectBand(band.id))
                val grabOffset = Offset(
                    EqGraphGeometry.pointX(band) - down.position.x / unit,
                    EqGraphGeometry.pointY(band) - down.position.y / unit,
                )
                var isDragging = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        val travel = (change.position - down.position).getDistance()
                        if (!isDragging && travel < EqGraphGeometry.DRAG_SLOP.dp.toPx()) continue
                        isDragging = true
                        onDragChanged(band.id)
                        val (frequency, gain) = EqGraphGeometry.valuesAt(
                            change.position.x / unit + grabOffset.x,
                            change.position.y / unit + grabOffset.y,
                        )
                        onEvent(EqualizerUiEvent.DragBand(band.id, frequency, gain))
                    }
                } finally {
                    onDragChanged(null)
                    if (isDragging) onEvent(EqualizerUiEvent.GestureEnded)
                }
            } else {
                val firstUp = waitForUpOrCancellation() ?: return@awaitEachGesture
                val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() }
                    ?: return@awaitEachGesture
                val isSamePlace = (second.position - firstUp.position).getDistance() <=
                    EqGraphGeometry.HIT_RADIUS.dp.toPx()
                if (!isSamePlace || hit(second.position) != null) {
                    // Not a double tap but a new touch, which may be about to grab a point.
                    down = second
                    continue
                }
                waitForUpOrCancellation() ?: return@awaitEachGesture
                val (frequency, gain) = EqGraphGeometry.valuesAt(second.position.x / unit, second.position.y / unit)
                onEvent(EqualizerUiEvent.AddBandAt(frequency, gain))
            }
            return@awaitEachGesture
        }
    }
}
