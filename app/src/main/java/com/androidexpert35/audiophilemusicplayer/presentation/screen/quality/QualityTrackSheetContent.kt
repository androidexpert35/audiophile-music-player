package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialCircleButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryTrackSpecFormatter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTab
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTrackPhase
import kotlin.math.roundToInt

/**
 * Content of the track quality sheet: verdict, chart, metrics and the evidence behind them.
 * It is stateless (the model and the callbacks come from outside) so previews and tests need
 * no window; it expects to sit inside the sheet frame, which applies the 390 dp viewport.
 *
 * @param track Track being checked; supplies the title, artist and format.
 * @param model Current state of the check.
 * @param onEvent Sends the listener's intents to the ViewModel.
 * @param onClose Closes the sheet, or returns to the album list when [showBack]. Closing never
 *   cancels a running analysis.
 * @param showBack Shows a back arrow instead of the close button (the track was opened from an album).
 * @param onCancelled Called after the analysis was cancelled; closes the whole sheet.
 */
@Composable
internal fun ColumnScope.QualityTrackSheetContent(
    track: Track,
    model: QualityCheckUiModel,
    onEvent: (QualityCheckUiEvent) -> Unit,
    onClose: () -> Unit,
    showBack: Boolean = false,
    onCancelled: () -> Unit = onClose
) {
    val t = QualityCheckTokens
    val sheet = EditorialMenuTokens
    val phase = model.phase
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.quality_check_action), color = t.Ok,
                style = editorialMenuTextStyle(t.EyebrowText, t.EyebrowLine, FontWeight.SemiBold)
            )
            Text(
                track.title, color = t.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = editorialMenuTextStyle(sheet.SheetTitleSize, sheet.SheetTitleLine, FontWeight.ExtraBold, sheet.SheetTitleTracking)
            )
        }
        Spacer(Modifier.width(8.dp))
        if (showBack) {
            EditorialCircleButton(EditorialMenuIcons.Back, stringResource(R.string.quality_back), onClose)
        } else {
            EditorialCircleButton(EditorialMenuIcons.Close, stringResource(R.string.action_close), onClose)
        }
    }
    // Let the sheet handle edge drags. Stretching the bitmap independently of the fixed
    // header distorts the frequency grid when a fling reaches the end of the report.
    Column(
        Modifier.fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState(), overscrollEffect = null)
            .padding(bottom = t.BottomPadding)
    ) {
        Spacer(Modifier.height(t.MetaGap))
        val spec = remember(track) { LibraryTrackSpecFormatter.build(track).specText }
        Text(
            buildAnnotatedString {
                append(track.artistName)
                append(" · ")
                withStyle(SpanStyle(fontFamily = editorialMenuTextStyle(t.MetaMonoText, t.MetaLine, mono = true).fontFamily, fontSize = t.MetaMonoText)) {
                    append(spec)
                }
            },
            color = t.Text2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = editorialMenuTextStyle(t.MetaText, t.MetaLine)
        )
        Spacer(Modifier.height(t.CardGap))
        QualityVerdictCard(phase)
        if (phase is QualityTrackPhase.Failed) {
            Spacer(Modifier.height(t.RetryGap))
            ActionButton(stringResource(R.string.quality_retry), filled = true) { onEvent(QualityCheckUiEvent.Retry) }
        } else {
            Spacer(Modifier.height(t.SectionGap))
            QualityTabs(model.tab) { onEvent(QualityCheckUiEvent.SelectTab(it)) }
            Spacer(Modifier.height(t.SectionGap))
            QualityChartSection(track, model)
            Spacer(Modifier.height(t.AxisToMetrics))
            QualityMetrics(phase)
            when (phase) {
                is QualityTrackPhase.Analysing -> {
                    Spacer(Modifier.height(t.ActionTop))
                    ActionButton(stringResource(R.string.quality_cancel), filled = false) {
                        onEvent(QualityCheckUiEvent.Cancel)
                        onCancelled()
                    }
                    Spacer(Modifier.height(t.KeepRunningTop))
                    Text(
                        stringResource(R.string.quality_keep_running), Modifier.fillMaxWidth(),
                        color = t.Muted, textAlign = TextAlign.Center,
                        style = editorialMenuTextStyle(t.KeepRunningText, t.KeepRunningLine)
                    )
                }
                is QualityTrackPhase.Result -> {
                    Spacer(Modifier.height(t.MetricsToWhy))
                    QualityWhySection(
                        phase.report.evidence, QualityTextResolver.whyValue(phase.report.score), model.whyExpanded,
                        { onEvent(QualityCheckUiEvent.ToggleWhy) }
                    )
                    Spacer(Modifier.height(if (model.whyExpanded) t.FooterTopOpen else t.FooterTopClosed))
                    QualityFooter(phase.report.analyzedAtMs, stringResource(R.string.quality_reanalyze)) { onEvent(QualityCheckUiEvent.Reanalyze) }
                }
                is QualityTrackPhase.Failed -> Unit
            }
        }
    }
}

/** Two-tab switch between the spectrogram and the average spectrum. */
@Composable
private fun QualityTabs(selected: QualityTab, onSelect: (QualityTab) -> Unit) {
    val t = QualityCheckTokens
    Row(
        Modifier.fillMaxWidth().heightIn(min = t.TabsHeight).clip(RoundedCornerShape(t.TabsCorner)).background(t.Tile)
            .padding(t.TabInset).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(t.TabInset)
    ) {
        listOf(
            QualityTab.SPECTROGRAM to R.string.quality_tab_spectrogram,
            QualityTab.AVERAGE to R.string.quality_tab_average
        ).forEach { (tab, label) ->
            val isSelected = tab == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp - t.TabInset * 2).clip(RoundedCornerShape(t.TabCorner))
                    .background(if (isSelected) t.Text else Color.Transparent)
                    .selectable(isSelected, role = Role.Tab, onClick = { onSelect(tab) }),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(label), color = if (isSelected) t.Ground else t.Text2, textAlign = TextAlign.Center,
                    style = editorialMenuTextStyle(t.TabText, t.TabLine, FontWeight.SemiBold)
                )
            }
        }
    }
}

/** The chart of the selected tab with its axis row underneath. */
@Composable
private fun QualityChartSection(track: Track, model: QualityCheckUiModel) {
    val t = QualityCheckTokens
    val phase = model.phase
    val report = (phase as? QualityTrackPhase.Result)?.report
    val analysing = phase as? QualityTrackPhase.Analysing
    val spectrogram: Spectrogram? = if (report != null) model.spectrogram else analysing?.partial
    val nyquist = spectrogram?.nyquistHz
        ?: report?.features?.sampleRateHz?.div(2)
        ?: (track.audioFormat.sampleRateHz / 2).coerceAtLeast(1)
    val percent = analysing?.let { (it.progress * 100f).roundToInt().coerceIn(0, 100) }
    val description = QualityTextResolver.chartDescription(model.tab, report, percent, report != null && model.spectrogramMissing)
    val referenceHz = report?.let { chartReferenceHz(it) }
    when (model.tab) {
        QualityTab.SPECTROGRAM -> QualitySpectrogramChart(
            spectrogram, nyquist, analysing?.progress, referenceHz, model.spectrogramMissing, description
        )
        QualityTab.AVERAGE -> QualityAverageChart(
            spectrogram?.takeIf { report != null }, nyquist, referenceHz, model.spectrogramMissing, description
        )
    }
    Spacer(Modifier.height(t.ChartAxisGap))
    val locale = Locale.current
    Box(Modifier.fillMaxWidth()) {
        val axisStyle = editorialMenuTextStyle(t.AxisText, t.AxisLine, mono = true)
        when (model.tab) {
            QualityTab.SPECTROGRAM -> {
                val durationMs = spectrogram?.durationMs?.takeIf { it > 0L } ?: track.durationMs
                Text("0:00", Modifier.align(Alignment.CenterStart), color = t.Muted, style = axisStyle)
                QualityLegend(Modifier.align(Alignment.Center))
                Text(
                    QualityTextResolver.formatDuration(durationMs), Modifier.align(Alignment.CenterEnd),
                    color = t.Muted, style = axisStyle
                )
            }
            QualityTab.AVERAGE -> {
                Text("0 Hz", Modifier.align(Alignment.CenterStart), color = t.Muted, style = axisStyle)
                Text(
                    stringResource(R.string.quality_value_khz, QualityTextResolver.formatKhz(nyquist, locale, trimWhole = true)),
                    Modifier.align(Alignment.CenterEnd), color = t.Muted, style = axisStyle
                )
            }
        }
    }
}

/** Colour legend of the spectrogram: -120 dB to 0 dB. */
@Composable
private fun QualityLegend(modifier: Modifier = Modifier) {
    val t = QualityCheckTokens
    val legendStyle = editorialMenuTextStyle(t.LegendText, t.LegendLine, mono = true)
    Row(modifier.width(t.LegendWidth).height(t.LegendHeight), verticalAlignment = Alignment.CenterVertically) {
        Text("−120", color = t.Muted, style = legendStyle, maxLines = 1)
        Box(
            Modifier.weight(1f).padding(horizontal = 4.dp).height(t.LegendBar).clip(RoundedCornerShape(t.LegendBar / 2))
                .background(Brush.horizontalGradient(colorStops = QualityColourScale.legendStops))
        )
        Text("0 dB", color = t.Muted, style = legendStyle, maxLines = 1)
    }
}

/** Bandwidth, effective bits and dynamic range of the current state. */
@Composable
private fun QualityMetrics(phase: QualityTrackPhase) {
    val dash = "—"
    val report = (phase as? QualityTrackPhase.Result)?.report
    val locale = Locale.current
    val bandwidth = report?.let {
        stringResource(R.string.quality_value_khz, QualityTextResolver.formatKhz(it.features.bandwidthHz, locale))
    } ?: dash
    val bits = report?.features?.effectiveBits?.takeIf { it > 0 }?.toString() ?: dash
    val dynamicRange = report?.features?.dynamicRange?.let { stringResource(R.string.quality_metric_dr_value, it) } ?: dash
    QualityMetricTiles(bandwidth, bits, dynamicRange)
}

/** Disclaimer, analysis date and the re-analysis link, labelled [linkText]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QualityFooter(analyzedAtMs: Long, linkText: String, onReanalyze: () -> Unit) {
    val t = QualityCheckTokens
    val style = editorialMenuTextStyle(t.FooterText, t.FooterLine)
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.quality_disclaimer), color = t.Muted, style = style)
        FlowRow {
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    stringResource(R.string.quality_analyzed_on, QualityTextResolver.formatShortDate(analyzedAtMs, Locale.current)) + " · ",
                    color = t.Muted, style = style
                )
            }
            Box(
                Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onReanalyze),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    linkText, color = t.Ok,
                    style = style.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

/** A 48 dp-high pill button: outlined for "cancel", filled for "retry". */
@Composable
private fun ActionButton(label: String, filled: Boolean, onClick: () -> Unit) {
    val t = QualityCheckTokens
    val shape = RoundedCornerShape(t.ActionCorner)
    Box(
        Modifier.fillMaxWidth().heightIn(min = t.ActionHeight).clip(shape)
            .then(if (filled) Modifier.background(t.Ok) else Modifier.border(1.dp, t.OutlinedButton, shape))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, color = if (filled) t.FilledButtonInk else t.Text, textAlign = TextAlign.Center,
            style = editorialMenuTextStyle(t.ActionText, t.ActionLine, if (filled) FontWeight.Bold else FontWeight.SemiBold)
        )
    }
}
