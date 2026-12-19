package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.AlbumOverviewUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryTrackQuality
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.toLibraryTrackQuality

/**
 * Summarize the indexed file quality, track count and duration of the entire album.
 *
 * @param model Current album data.
 * @param modifier Optional modifier for the signal line.
 */
@Composable
internal fun AlbumEditorialSignalLine(model: AlbumOverviewUiModel, modifier: Modifier = Modifier) {
    val counts = remember(model.tracks) {
        model.tracks.groupingBy { it.audioFormat.toLibraryTrackQuality() }.eachCount()
    }
    val trackCount = model.tracks.size
    val isMixed = counts.size > 1
    val representative = remember(model.tracks) { model.tracks.firstOrNull() }
    val spec = remember(representative) { representative?.let { LibraryTrackSpecFormatter.build(it, codecFirst = true) } }
    val count = pluralStringResource(R.plurals.library_track_count, trackCount, trackCount)
    val duration = stringResource(R.string.format_duration_minutes_short, model.totalDurationMs / 60_000L)
    val detail = if (isMixed) {
        val categoryLabels = counts.entries.sortedByDescending { it.value }.map { (quality, amount) ->
            val label = when (quality) {
                LibraryTrackQuality.HI_RES -> stringResource(R.string.library_quality_filter_hires)
                LibraryTrackQuality.DSD -> stringResource(R.string.library_quality_filter_dsd)
                LibraryTrackQuality.LOSSLESS -> stringResource(R.string.album_editorial_cd)
                LibraryTrackQuality.LOSSY -> stringResource(R.string.library_quality_filter_lossy)
            }
            "$amount $label"
        }.joinToString(", ")
        stringResource(R.string.album_editorial_mixed, categoryLabels)
    } else {
        spec?.specText.orEmpty()
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = LibraryEditorialTokens.PagePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isMixed) {
            spec?.tag?.let { QualityBadge(tag = it) }
        }
        Text(
            text = listOf(detail, count, duration).filter(String::isNotBlank).joinToString(" · "),
            modifier = Modifier.weight(1f, fill = false),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AlbumEditorialSignalLinePreview() {
    AudiophileMusicPlayerTheme {
        AlbumEditorialSignalLine(AlbumOverviewUiModel(totalDurationMs = 58 * 60_000L))
    }
}
