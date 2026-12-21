package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTrackPhase
import kotlin.math.roundToInt

/**
 * The card under the track title: the verdict in words and colour with its confidence, the
 * live percent and a progress bar while analysing, or the reason an analysis failed. The
 * verdict word is always present, so colour is never the only signal.
 *
 * @param phase What to show.
 */
@Composable
internal fun QualityVerdictCard(phase: QualityTrackPhase, modifier: Modifier = Modifier) {
    val t = QualityCheckTokens
    val title: String
    val subtitle: String
    val value: String?
    val valueLabel: String?
    val accent: Color
    val fill: Color
    val border: Color
    var progress: Float? = null
    when (phase) {
        is QualityTrackPhase.Analysing -> {
            progress = phase.progress.coerceIn(0f, 1f)
            title = stringResource(R.string.quality_analyzing)
            subtitle = stringResource(R.string.quality_analyzing_detail)
            value = "${(progress * 100f).roundToInt()}%"
            valueLabel = stringResource(R.string.quality_progress_label)
            accent = t.Text
            fill = t.AnalysingFill
            border = t.AnalysingBorder
        }
        is QualityTrackPhase.Result -> {
            val report = phase.report
            accent = QualityTextResolver.verdictColor(report.verdict)
            title = QualityTextResolver.verdictTitle(report.verdict)
            subtitle = QualityTextResolver.verdictSubtitle(report)
            value = QualityTextResolver.confidenceValue(report.score)
            valueLabel = stringResource(R.string.quality_confidence_label)
            fill = accent.copy(alpha = .12f)
            border = accent.copy(alpha = .30f)
        }
        is QualityTrackPhase.Failed -> {
            accent = t.Neutral
            title = stringResource(R.string.quality_error)
            subtitle = QualityTextResolver.failureText(phase.reason)
            value = null
            valueLabel = null
            fill = accent.copy(alpha = .12f)
            border = accent.copy(alpha = .30f)
        }
    }
    QualityCardFrame(title, subtitle, accent, fill, border, value, valueLabel, progress, modifier)
}

/**
 * Shared frame of the verdict cards: title and subtitle on the left, an optional value with its
 * label or a custom [trailing] element on the right, and an optional progress bar below.
 *
 * @param progress Fraction for the bar, or `null` for none.
 * @param trailing Replaces the value column, e.g. the album's cancel pill.
 */
@Composable
internal fun QualityCardFrame(
    title: String,
    subtitle: String,
    accent: Color,
    fill: Color,
    border: Color,
    value: String?,
    valueLabel: String?,
    progress: Float?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val t = QualityCheckTokens
    val shape = RoundedCornerShape(t.CardCorner)
    val progressDescription = stringResource(R.string.quality_progress_description)
    Column(
        modifier.fillMaxWidth().heightIn(min = t.CardHeight).clip(shape).background(fill)
            .border(1.dp, border, shape)
            .padding(start = t.CardPadding, end = t.CardPadding, top = t.CardPaddingTop, bottom = t.CardPaddingTop)
            .semantics(mergeDescendants = true) {}
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = accent,
                    style = editorialMenuTextStyle(t.VerdictText, t.VerdictLine, FontWeight.ExtraBold, t.VerdictTracking)
                )
                Text(
                    subtitle, color = t.Text2, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    style = editorialMenuTextStyle(t.SubtitleText, t.SubtitleLine)
                )
            }
            if (trailing != null) {
                trailing()
            } else if (value != null && valueLabel != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        value, color = t.Text, textAlign = TextAlign.End, maxLines = 1,
                        style = editorialMenuTextStyle(t.ValueText, t.ValueLine, FontWeight.ExtraBold, t.ValueTracking)
                    )
                    Text(
                        valueLabel, color = t.Text2, textAlign = TextAlign.End,
                        style = editorialMenuTextStyle(t.ValueLabelText, t.ValueLabelLine)
                    )
                }
            }
        }
        if (progress != null) {
            Spacer(Modifier.height(t.ProgressGap))
            val fraction = progress
            Box(
                Modifier.fillMaxWidth().height(t.ProgressHeight).clip(RoundedCornerShape(t.ProgressHeight / 2))
                    .background(t.ProgressTrack)
                    .semantics {
                        contentDescription = progressDescription
                        progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    }
            ) {
                Box(
                    Modifier.fillMaxWidth(fraction).height(t.ProgressHeight)
                        .background(t.Ok, RoundedCornerShape(t.ProgressHeight / 2))
                )
            }
        }
    }
}
