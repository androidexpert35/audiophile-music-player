package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumPhase
import kotlin.math.roundToInt

/**
 * The card under the album title: while analysing, "Analizzo N di M", the overall percent, a
 * progress bar and a cancel pill; afterwards the album verdict with its summary and confidence.
 *
 * @param phase Progress or summary of the album.
 * @param onCancel Cancels the running analysis.
 */
@Composable
internal fun QualityAlbumCard(phase: QualityAlbumPhase, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val t = QualityCheckTokens
    when (phase) {
        is QualityAlbumPhase.Analysing -> {
            val percent = (phase.progress.coerceIn(0f, 1f) * 100f).roundToInt()
            QualityCardFrame(
                title = stringResource(R.string.quality_album_progress, phase.current, phase.total),
                subtitle = stringResource(R.string.quality_album_detail, percent, stringResource(R.string.quality_album_keep_running)),
                accent = t.Text, fill = t.AnalysingFill, border = t.AnalysingBorder,
                value = null, valueLabel = null, progress = phase.progress, modifier = modifier,
                trailing = {
                    val shape = RoundedCornerShape(18.dp)
                    Box(
                        Modifier.defaultMinSize(minWidth = 94.dp).heightIn(min = 48.dp).clip(shape)
                            .border(1.dp, t.OutlinedButton, shape).clickable(role = Role.Button, onClick = onCancel),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(R.string.quality_cancel), color = t.Text,
                            style = editorialMenuTextStyle(t.TabText, t.TabLine, FontWeight.SemiBold)
                        )
                    }
                }
            )
        }
        is QualityAlbumPhase.Result -> {
            val summary = phase.summary
            if (summary == null) {
                QualityCardFrame(
                    stringResource(R.string.quality_error), stringResource(R.string.quality_error_failed),
                    t.Neutral, t.Neutral.copy(alpha = .12f), t.Neutral.copy(alpha = .30f), null, null, null, modifier
                )
            } else {
                val accent = QualityTextResolver.verdictColor(summary.verdict)
                QualityCardFrame(
                    QualityTextResolver.verdictTitle(summary.verdict), QualityTextResolver.albumSummaryText(summary),
                    accent, accent.copy(alpha = .12f), accent.copy(alpha = .30f),
                    QualityTextResolver.confidenceValue(summary.score), stringResource(R.string.quality_confidence_label),
                    null, modifier
                )
            }
        }
    }
}
