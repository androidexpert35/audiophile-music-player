package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle

/** Sample rate above which a CD-style ceiling at 22.05 kHz is worth drawing. */
private const val CD_CEILING_HZ = 22_050
private const val CD_SAMPLE_RATE_LIMIT_HZ = 48_000

/**
 * Frequency of the dashed reference line for [report]: the detected cutoff of a likely-lossy
 * file, the CD ceiling for authentic or CD-source files above 48 kHz, none otherwise.
 */
internal fun chartReferenceHz(report: QualityReport): Int? = when (report.verdict) {
    QualityVerdict.LIKELY_LOSSY -> report.features.bandwidthHz.takeIf { it > 0 }
    QualityVerdict.AUTHENTIC, QualityVerdict.CD_SOURCE ->
        CD_CEILING_HZ.takeIf { report.features.sampleRateHz > CD_SAMPLE_RATE_LIMIT_HZ }
    QualityVerdict.INCONCLUSIVE -> null
}

/**
 * Spectrogram of the track: time left to right, frequency from 0 Hz at the bottom to Nyquist at
 * the top. While the analysis runs only the columns already computed are painted and a vertical
 * line marks the front. Nothing but the description says what it shows to a screen reader.
 *
 * @param spectrogram Stored or partial matrix, or `null` while there is nothing to draw.
 * @param nyquistHz Top of the vertical axis.
 * @param progress Fraction analysed while running, or `null` for a finished result.
 * @param referenceHz Frequency of the dashed line, or `null` for none.
 * @param missing True when the cached image was evicted and is being rebuilt.
 * @param description Spoken description of the chart.
 */
@Composable
internal fun QualitySpectrogramChart(
    spectrogram: Spectrogram?,
    nyquistHz: Int,
    progress: Float?,
    referenceHz: Int?,
    missing: Boolean,
    description: String,
    modifier: Modifier = Modifier
) {
    val t = QualityCheckTokens
    val image = remember(spectrogram) { spectrogram?.let { QualityColourScale.toImage(it) } }
    val shape = RoundedCornerShape(t.ChartCorner)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(t.ChartHeight).clip(shape).background(t.ChartFill)
            .border(1.dp, t.Hairline, shape).semantics { contentDescription = description }
    ) {
        val chartHeight = maxHeight
        val fraction = referenceHz?.let { (1f - it.toFloat() / nyquistHz).coerceIn(0f, 1f) }
        val dashStroke = t.ReferenceStroke
        val dashLength = t.ReferenceDash
        val dashGap = t.ReferenceGap
        Canvas(Modifier.fillMaxSize()) {
            if (image != null) {
                drawImage(
                    image,
                    srcSize = IntSize(image.width, image.height),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = FilterQuality.Medium
                )
            }
            if (fraction != null && image != null) {
                val y = fraction * size.height
                drawLine(
                    t.Warn, Offset(0f, y), Offset(size.width, y), dashStroke.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength.toPx(), dashGap.toPx()))
                )
            }
            if (progress != null && image != null) {
                val x = progress.coerceIn(0f, 1f) * size.width
                drawLine(t.Text, Offset(x, 0f), Offset(x, size.height), t.FrontStroke.toPx())
            }
        }
        if (image == null && missing) {
            Text(
                stringResource(R.string.quality_chart_missing),
                Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                color = t.Muted,
                style = editorialMenuTextStyle(t.SubtitleText, t.SubtitleLine)
            )
        }
        if (image != null) {
            QualityChartLabel(
                QualityTextResolver.formatAxisKhz(nyquistHz), t.Text2,
                Modifier.align(Alignment.TopEnd).padding(end = t.PillInsetEnd, top = t.PillInsetTop)
            )
            QualityChartLabel("0", t.Text2, Modifier.align(Alignment.BottomEnd).padding(end = t.PillInsetEnd, bottom = t.PillInsetTop))
            if (fraction != null && referenceHz != null) {
                QualityChartLabel(
                    QualityTextResolver.formatAxisKhz(referenceHz), t.Warn,
                    Modifier.align(Alignment.TopEnd).offset(y = chartHeight * fraction + 5.dp)
                        .padding(end = 5.dp)
                )
            }
        }
    }
}
