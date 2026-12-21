package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEligibility
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialCircleButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumPhase
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiModel

/**
 * Content of the album quality sheet: the album verdict (or the overall progress), the
 * distribution of verdicts and one row per track. Stateless like the track content, so
 * previews and tests need no window.
 *
 * @param model Current state; its album must not be `null`.
 * @param onEvent Sends the listener's intents to the ViewModel.
 * @param onClose Closes the sheet. Closing never cancels a running analysis.
 */
@Composable
internal fun QualityAlbumSheetContent(
    model: QualityCheckUiModel,
    onEvent: (QualityCheckUiEvent) -> Unit,
    onClose: () -> Unit
) {
    val album = model.album ?: return
    val t = QualityCheckTokens
    val sheet = EditorialMenuTokens
    val phase = model.albumPhase
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.quality_check_action), color = t.Ok,
                style = editorialMenuTextStyle(t.EyebrowText, t.EyebrowLine, FontWeight.SemiBold)
            )
            Text(
                album.title, color = t.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = editorialMenuTextStyle(sheet.SheetTitleSize, sheet.SheetTitleLine, FontWeight.ExtraBold, sheet.SheetTitleTracking)
            )
        }
        Spacer(Modifier.width(8.dp))
        EditorialCircleButton(EditorialMenuIcons.Close, stringResource(R.string.action_close), onClose)
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = t.BottomPadding)) {
        Spacer(Modifier.height(t.MetaGap))
        val verifiable = album.tracks.count { QualityEligibility.isVerifiable(it) }
        Text(
            stringResource(R.string.quality_album_meta, album.artistName, album.tracks.size, verifiable),
            color = t.Text2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = editorialMenuTextStyle(t.MetaText, t.MetaLine)
        )
        Spacer(Modifier.height(t.CardGap))
        QualityAlbumCard(phase, onCancel = {
            onEvent(QualityCheckUiEvent.Cancel)
            onClose()
        })
        Spacer(Modifier.height(t.SectionGap))
        if (phase is QualityAlbumPhase.Result && phase.summary != null) {
            QualityDistributionBar(phase.summary)
            Spacer(Modifier.height(t.SectionGap))
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Top) {
            model.albumRows.forEachIndexed { index, row ->
                QualityAlbumTrackRow(index + 1, row) { onEvent(QualityCheckUiEvent.OpenTrack(row.track)) }
            }
        }
        if (phase is QualityAlbumPhase.Result && phase.analyzedAtMs > 0L) {
            Spacer(Modifier.height(18.dp))
            QualityFooter(phase.analyzedAtMs, stringResource(R.string.quality_reanalyze_album)) {
                onEvent(QualityCheckUiEvent.ReanalyzeAlbum)
            }
        }
    }
}
