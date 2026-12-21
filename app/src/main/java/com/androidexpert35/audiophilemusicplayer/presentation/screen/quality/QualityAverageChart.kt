package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle

/**
 * Average spectrum of the track: level in dBFS against frequency from 0 Hz to Nyquist, the
 * curve stroked with the area below it tinted. A reference line, when given, is vertical.
 *
 * @param spectrogram Source of the 512-point average, or `null` while there is nothing to draw.
 * @param nyquistHz Right end of the frequency axis.
 * @param referenceHz Frequency of the dashed vertical line, or `null` for none.
 * @param missing True when the cached data was evicted and is being rebuilt.
 * @param description Spoken description of the chart.
 */
@Composable
internal fun QualityAverageChart(
    spectrogram: Spectrogram?,
    nyquistHz: Int,
    referenceHz: Int?,
    missing: Boolean,
    description: String,
    modifier: Modifier = Modifier
) {
    val t = QualityCheckTokens
    val shape = RoundedCornerShape(t.ChartCorner)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(t.ChartHeight).clip(shape).background(t.ChartFill)
            .border(1.dp, t.Hairline, shape).semantics { contentDescription = description }
    ) {
        val chartWidth = maxWidth
        val average = spectrogram?.average
        val fraction = referenceHz?.let { (it.toFloat() / nyquistHz).coerceIn(0f, 1f) }
        Canvas(Modifier.fillMaxSize()) {
            listOf(.25f, .5f, .75f).forEach { f ->
                drawLine(t.GridLine, Offset(0f, f * size.height), Offset(size.width, f * size.height), 1.dp.toPx())
            }
            if (average != null && average.size > 1) {
                val last = average.size - 1
                val curve = Path()
                for (i in 0..last) {
                    val x = i.toFloat() / last * size.width
                    val y = (1f - (average[i].toInt() and 0xFF) / 255f) * size.height
                    if (i == 0) curve.moveTo(x, y) else curve.lineTo(x, y)
                }
                val area = Path().apply {
                    addPath(curve)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(area, t.Ok.copy(alpha = .16f))
                drawPath(curve, t.Ok, style = Stroke(t.CurveStroke.toPx()))
            }
            if (fraction != null && average != null) {
                val x = fraction * size.width
                drawLine(
                    t.Warn, Offset(x, 0f), Offset(x, size.height), t.ReferenceStroke.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(t.ReferenceDash.toPx(), t.ReferenceGap.toPx()))
                )
            }
        }
        if (average == null && missing) {
            Text(
                stringResource(R.string.quality_chart_missing),
                Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                color = t.Muted,
                style = editorialMenuTextStyle(t.SubtitleText, t.SubtitleLine)
            )
        }
        if (average != null) {
            QualityChartLabel("0 dB", t.Muted, Modifier.align(Alignment.TopStart).padding(start = t.PillInsetEnd, top = t.PillInsetTop))
            QualityChartLabel("−120", t.Muted, Modifier.align(Alignment.BottomStart).padding(start = t.PillInsetEnd, bottom = t.PillInsetTop))
            if (fraction != null && referenceHz != null) {
                QualityChartLabel(
                    QualityTextResolver.formatAxisKhz(referenceHz), t.Warn,
                    Modifier.align(Alignment.TopEnd).padding(end = (chartWidth * (1f - fraction)) + 4.dp, top = t.PillInsetTop)
                )
            }
        }
    }
}
