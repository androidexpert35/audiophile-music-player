package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Album
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.ArtistDescriptionUiModel
import kotlin.math.roundToInt

/**
 * Presents the artist portrait or a local discography mosaic and listening statistics.
 *
 * @param model Indexed artist information and optional enriched portrait.
 */
@Composable
internal fun ArtistDescriptionHeroSection(model: ArtistDescriptionUiModel) {
    val titleScrim = AudiophileBlack.copy(alpha = 0.68f)
    val titleColor = remember(titleScrim) { artworkContrastForeground(titleScrim) }
    val secondary = AudiophileOnSurfaceVariant
    val minutes = model.totalDurationMs / 60_000
    val duration = if (minutes >= 60) {
        stringResource(R.string.library_duration_hours_minutes, minutes / 60, minutes % 60)
    } else {
        stringResource(R.string.library_duration_minutes, minutes)
    }
    val albumCount = pluralStringResource(R.plurals.library_album_count, model.albumCount, model.albumCount)
    val trackCount = pluralStringResource(R.plurals.library_track_count, model.allTracks.size, model.allTracks.size)
    val percentage = if (model.allTracks.isEmpty()) 0 else
        (100.0 * model.hiResTrackCount / model.allTracks.size).roundToInt()
    val quality = stringResource(R.string.artist_editorial_hi_res, percentage)
    var portraitLoaded by remember(model.artistImageUrl) { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth().height(440.dp).background(AudiophileBlack)) {
        if (!portraitLoaded) {
            ArtistAlbumMosaic(model.albums, Modifier.matchParentSize())
        }
        model.artistImageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                onSuccess = { portraitLoaded = true },
                onError = { portraitLoaded = false },
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to AudiophileBlack.copy(alpha = 0.45f),
                    0.25f to AudiophileBlack.copy(alpha = 0.1f),
                    0.50f to titleScrim,
                    0.70f to AudiophileBlack.copy(alpha = 0.85f),
                    1f to AudiophileBlack,
                )
            )
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(horizontal = LibraryEditorialTokens.PagePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.artist_editorial_overline),
                color = secondary, fontSize = 11.sp, lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp,
            )
            Text(
                model.artistName, color = titleColor, fontSize = LibraryEditorialTokens.TitleSize,
                fontWeight = FontWeight.ExtraBold, lineHeight = 44.sp,
                letterSpacing = LibraryEditorialTokens.TitleLetterSpacing,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildAnnotatedString {
                    append("$albumCount · $trackCount · $duration · ")
                    withStyle(SpanStyle(color = HiResGold)) { append(quality) }
                },
                color = secondary, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** Uses bounded image constraints so Coil decodes each cover at its displayed tile size. */
@Composable
private fun ArtistAlbumMosaic(albums: List<Album>, modifier: Modifier) {
    val covers = albums.take(4)
    if (covers.isEmpty()) return
    val rows = if (covers.size <= 2) listOf(covers) else covers.chunked(2)
    Column(modifier) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                row.forEach { album ->
                    ArtistAlbumArtwork(album, Modifier.weight(1f).fillMaxHeight())
                }
                if (covers.size == 3 && row.size == 1) {
                    Spacer(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Preview(widthDp = 390, showBackground = true)
@Composable
private fun ArtistDescriptionHeroPreview() {
    AudiophileMusicPlayerTheme {
        ArtistDescriptionHeroSection(
            ArtistDescriptionUiModel(
                artistName = "Aria Lenz",
                albums = listOf(
                    Album(1, "Night Sessions", "Aria Lenz", null, trackCount = 10, year = 2024),
                    Album(2, "Live at Halle 9", "Aria Lenz", null, trackCount = 12, year = 2023),
                    Album(3, "Blue Hour EP", "Aria Lenz", null, trackCount = 5, year = 2022),
                    Album(4, "Paper Lanterns", "Aria Lenz", null, trackCount = 11, year = 2019),
                ),
                albumCount = 4,
                totalDurationMs = 15_120_000L,
            )
        )
    }
}
