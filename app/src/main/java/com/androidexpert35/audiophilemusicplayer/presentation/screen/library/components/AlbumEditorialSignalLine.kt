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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.buildQualityLabel
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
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
    val formatGroups = remember(model.tracks) { model.tracks.albumFormatGroups() }
    val counts = remember(formatGroups) {
        formatGroups.entries.groupBy { it.key.toLibraryTrackQuality() }
            .mapValues { (_, entries) -> entries.sumOf { it.value.size } }
    }
    val trackCount = model.tracks.size
    val isMixed = formatGroups.size > 1
    val representative = formatGroups.values.firstOrNull()?.firstOrNull()
    val spec = remember(representative) {
        representative?.let { LibraryTrackSpecFormatter.build(it, codecFirst = true) }
    }
    val count = pluralStringResource(R.plurals.library_track_count, trackCount, trackCount)
    val duration = stringResource(R.string.format_duration_minutes_short, model.totalDurationMs / 60_000L)
    val detail = if (isMixed) {
        val categoryLabels = if (counts.size > 1) {
            counts.entries.sortedByDescending { it.value }.map { (quality, amount) ->
                val label = when (quality) {
                    LibraryTrackQuality.HI_RES -> stringResource(R.string.library_quality_filter_hires)
                    LibraryTrackQuality.DSD -> stringResource(R.string.library_quality_filter_dsd)
                    LibraryTrackQuality.LOSSLESS -> {
                        val allCd = formatGroups.keys.filter { it.toLibraryTrackQuality() == quality }
                            .all { it.bitDepth == 16 && it.sampleRateHz == 44_100 }
                        stringResource(if (allCd) R.string.album_editorial_cd else R.string.library_quality_filter_lossless)
                    }
                    LibraryTrackQuality.LOSSY -> stringResource(R.string.library_quality_filter_lossy)
                }
                "$amount $label"
            }
        } else {
            // Different resolutions/codecs within the same broad quality class still form a mixed album.
            formatGroups.values.sortedByDescending { it.size }.map { tracks ->
                val label = LibraryTrackSpecFormatter.uniformAlbumSpec(tracks)?.takeIf(String::isNotBlank)
                    ?: buildQualityLabel(tracks.first().audioFormat)
                    ?: stringResource(R.string.common_unknown)
                "${tracks.size} $label"
            }
        }
        stringResource(R.string.album_editorial_mixed, categoryLabels.joinToString(", "))
    } else {
        // A lossy album can use variable bitrates even when codec and resolution match.
        val uniformSpec = remember(model.tracks) {
            LibraryTrackSpecFormatter.uniformAlbumSpec(model.tracks)
        }
        uniformSpec ?: model.codecSummary
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = LibraryEditorialTokens.PagePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isMixed) {
            spec?.tag?.let { QualityBadge(tag = it) }
        }
        if (detail.isNotEmpty()) {
            Text(
                text = detail,
                modifier = Modifier.weight(1f, fill = false),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = EditorialRobotoMono,
                fontSize = 11.sp,
            )
        }
        Text(
            text = if (detail.isNotEmpty()) "· $count · $duration" else "$count · $duration",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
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
