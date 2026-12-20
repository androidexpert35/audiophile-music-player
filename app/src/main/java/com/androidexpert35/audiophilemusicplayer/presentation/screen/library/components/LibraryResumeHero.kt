package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.QualityBadge
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurface

/** Fraction of the hero height where the bottom scrim starts (the artboard's 30 %). */
private const val SCRIM_START = 0.3f

/** Scrim stop just above the kicker: the scrim eases in instead of ramping linearly. */
private const val SCRIM_MID = 0.55f

/** Scrim stop at the title baseline, where the text needs most of the contrast. */
private const val SCRIM_TEXT = 0.8f

/** Where the frosted (blurred) artwork starts to fade in, as a fraction of the height. */
private const val FROST_START = 0.32f

/** Where the frosted artwork is fully opaque: from here down the text sits on glass. */
private const val FROST_FULL = 0.6f

/**
 * Panoramica hero "Riprendi l'ascolto": the last played track's album artwork under a
 * bottom scrim, the album title, the quality tag, the artist (and "brano N di M" when the
 * album is indexed), and a 52 dp teal play button.
 *
 * The card must stay readable whatever the cover, including bright, detailed artwork:
 * - the lower half turns into frosted glass — a blurred copy of the artwork that fades in
 *   progressively, so the text never sits on sharp detail (the app's glass language);
 * - an eased scrim over it fades into the lifted [AudiophileSurface] tone instead of the
 *   page black, and the text carries a soft shadow for extreme covers;
 * - a glass rim lit from above keeps the card's outline on the dark page.
 *
 * Tapping the card opens the album; the play button resumes the track inside its album.
 *
 * @param track Most recently played track still in the library.
 * @param positionInAlbum 1-based position of [track] in its album queue, or `null` to hide it.
 * @param albumSize Number of tracks in the album queue.
 * @param onPlay Plays [track] within its album.
 * @param onOpen Opens the album overview.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
internal fun LibraryResumeHero(
    track: Track,
    positionInAlbum: Int?,
    albumSize: Int,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(LibraryEditorialTokens.HeroCorner)
    val spec = remember(track.id, track.audioFormat) { LibraryTrackSpecFormatter.build(track) }
    val scrim = remember {
        Brush.verticalGradient(
            SCRIM_START to AudiophileSurface.copy(alpha = 0f),
            SCRIM_MID to AudiophileSurface.copy(alpha = LibraryEditorialTokens.HeroScrimMidAlpha),
            SCRIM_TEXT to AudiophileSurface.copy(alpha = LibraryEditorialTokens.HeroScrimTextAlpha),
            1f to AudiophileSurface.copy(alpha = LibraryEditorialTokens.HeroScrimEndAlpha),
        )
    }
    val frostMask = remember {
        Brush.verticalGradient(
            0f to Color.Transparent,
            FROST_START to Color.Transparent,
            FROST_FULL to Color.Black,
            1f to Color.Black,
        )
    }
    val textShadow = remember {
        Shadow(color = Color.Black.copy(alpha = LibraryEditorialTokens.HeroTextShadowAlpha), blurRadius = 12f)
    }
    val rim = remember {
        Brush.verticalGradient(
            listOf(LibraryEditorialTokens.HeroRimTop, LibraryEditorialTokens.HeroRimBottom),
        )
    }
    val title = track.albumTitle.ifBlank { track.title }
    val position = positionInAlbum?.let { stringResource(R.string.library_track_position, it, albumSize) }
    val subtitle = listOfNotNull(track.artistName.ifBlank { null }, position).joinToString(" · ")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(LibraryEditorialTokens.HeroHeight)
            .background(AudiophileSurface, shape)
            .border(LibraryEditorialTokens.StrokeWidth, rim, shape)
            .clip(shape)
            .clickable(onClickLabel = stringResource(R.string.cd_open_album), onClick = onOpen),
    ) {
        TrackAlbumArtwork(
            track = track,
            shape = null,
            modifier = Modifier.fillMaxSize(),
            fallbackIconSize = 64.dp,
        )
        // Frosted glass: a downsized copy of the artwork, blurred and masked in from
        // FROST_START. Drawn only once the cover has loaded, so the placeholder note is
        // never half-blurred and nothing opaque can cover the sharp layer mid-crossfade.
        val frostData = rememberTrackArtworkData(track)
        val context = LocalContext.current
        val frostPainter = rememberAsyncImagePainter(
            model = remember(frostData) {
                ImageRequest.Builder(context)
                    .data(frostData)
                    .size(LibraryEditorialTokens.HeroFrostSourcePx)
                    .build()
            },
        )
        val frostState by frostPainter.state.collectAsState()
        if (frostData != null && frostState is AsyncImagePainter.State.Success) {
            Image(
                painter = frostPainter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = frostMask, blendMode = BlendMode.DstIn)
                    }
                    .blur(LibraryEditorialTokens.HeroFrostBlur, BlurredEdgeTreatment.Rectangle),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrim),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(
                    start = LibraryEditorialTokens.HeroContentPadding,
                    end = LibraryEditorialTokens.HeroContentPadding,
                    bottom = LibraryEditorialTokens.HeroBottomPadding,
                ),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.library_resume_listening),
                    fontSize = LibraryEditorialTokens.HeroKickerSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = LibraryEditorialTokens.HeroKickerLetterSpacing,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = LocalTextStyle.current.copy(shadow = textShadow),
                )
                Text(
                    text = title,
                    fontSize = LibraryEditorialTokens.HeroTitleSize,
                    lineHeight = LibraryEditorialTokens.HeroTitleLineHeight,
                    letterSpacing = LibraryEditorialTokens.HeroTitleLetterSpacing,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = LocalTextStyle.current.copy(shadow = textShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    spec.tag?.let { tag -> QualityBadge(tag = tag) }
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = LocalTextStyle.current.copy(shadow = textShadow),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(LibraryEditorialTokens.HeroPlayButtonSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(role = Role.Button, onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_resume_album, title),
                    tint = LibraryEditorialTokens.OnTeal,
                    modifier = Modifier.size(LibraryEditorialTokens.HeroPlayIconSize),
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun LibraryResumeHeroPreview() {
    AudiophileMusicPlayerTheme {
        LibraryResumeHero(
            track = Track(
                id = 1L,
                title = "Nocturne in Blue",
                artistName = "Aria Lenz",
                albumTitle = "Night Sessions",
                albumId = 7L,
                durationMs = 312_000L,
                uri = "content://tracks/1",
                trackNumber = 7,
                discNumber = 1,
                audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, isLossless = true),
                fileSizeBytes = 110_000_000L,
                dateAdded = 0L,
            ),
            positionInAlbum = 7,
            albumSize = 9,
            onPlay = {},
            onOpen = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
