package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumRow
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumRowState

/**
 * One track of the album list: its number, title and status. A row with a result or a failure
 * opens the track sheet; the others are informational. The whole row is one accessibility node
 * ("Copper Rain, Probabile origine lossy, Media. Apri il dettaglio").
 *
 * @param number 1-based position in the album.
 * @param row Track and state.
 * @param onOpen Opens the track sheet.
 */
@Composable
internal fun QualityAlbumTrackRow(number: Int, row: QualityAlbumRow, onOpen: () -> Unit) {
    val t = QualityCheckTokens
    val status = QualityTextResolver.albumRowStatus(row.state)
    val tappable = row.state is QualityAlbumRowState.Result || row.state is QualityAlbumRowState.Failed
    val dimmed = row.state is QualityAlbumRowState.NotVerifiable
    val spoken = if (tappable) {
        stringResource(R.string.quality_album_row_cd, row.track.title, status.subtitle, stringResource(R.string.quality_album_row_open))
    } else {
        stringResource(R.string.quality_album_row_cd_static, row.track.title, status.subtitle)
    }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.GridLine))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .then(if (tappable) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier)
                .clearAndSetSemantics { contentDescription = spoken }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                number.toString(), Modifier.width(22.dp), color = t.Muted,
                style = editorialMenuTextStyle(t.MetaMonoText, t.MetaLine, mono = true)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    row.track.title, color = if (dimmed) t.Text2 else t.Text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = editorialMenuTextStyle(t.WhyTitleText, t.WhyTitleLine, FontWeight.SemiBold)
                )
                Text(
                    status.subtitle, color = status.color, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = editorialMenuTextStyle(t.ValueLabelText, t.ValueLabelLine, status.weight)
                )
            }
            if (row.state is QualityAlbumRowState.Running) {
                val fraction = row.state.progress.coerceIn(0f, 1f)
                Box(Modifier.width(70.dp).height(t.ProgressHeight).clip(RoundedCornerShape(2.dp)).background(t.ProgressTrack)) {
                    Box(Modifier.fillMaxWidth(fraction).height(t.ProgressHeight).background(t.Ok))
                }
            }
            if (tappable) {
                Icon(EditorialMenuIcons.Chev, null, Modifier.size(t.WhyChevron).padding(0.dp), tint = t.Muted)
            }
        }
    }
}
