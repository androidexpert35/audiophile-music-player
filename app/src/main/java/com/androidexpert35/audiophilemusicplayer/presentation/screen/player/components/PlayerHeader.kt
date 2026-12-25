package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.material3.HorizontalDivider
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEligibility
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.model.track.extractNavigableArtistNames
import com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.QualityCheckSheetHost
import com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.QualityMenuRowStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.quality.rememberQualityMenuRowStyle
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTarget
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppDropdownMenu
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.equalizerPresetName
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerEqualizerState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player.PlayerUiEvent

/**
 * Top bar of the now-playing screen: dismiss chevron, "From the album" context and the
 * "more" menu with the album / artist destinations.
 *
 * Replaces the former Queue / Lyrics / Go-to chips: queue and lyrics moved to
 * [PlayerUtilityRow], the destinations live in this menu. The menu lists "Go to album"
 * (when the track has an album) and "Go to artist"; a track credited to several artists
 * gets one entry per artist, named after the artist. The menu's expanded state is local,
 * so opening it never recomposes the rest of the player.
 *
 * @param albumTitle Album of the current track; the centre block is hidden when blank.
 * @param albumId MediaStore album id; `0` means the track has no navigable album.
 * @param artistName Raw artist credit, split with [extractNavigableArtistNames].
 * @param onDismiss Callback closing the player sheet.
 * @param onEvent Callback emitting the navigation intents.
 * @param modifier Optional [Modifier] for the 48 dp-tall row.
 * @param artwork Cover of the current album, drawn in the "Go to album" row.
 * @param artistImages Photos of the credited artists keyed by navigable name, drawn in
 *   their "Go to artist" rows; an artist without one keeps the person placeholder. Called
 *   only while the menu is open, so a caller collecting a flow there subscribes only then.
 * @param track Current track; when its file can be quality-checked (lossless, not DSD) the menu
 *   gains a "Verifica qualità" row that opens the quality sheet.
 * @param equalizerState State shown in the "Equalizer" row, which is always there. Called only
 *   while the menu is open, like [artistImages].
 * @param onOpenEqualizer Shows the equalizer in place of the player.
 */
@Composable
internal fun PlayerHeader(
    albumTitle: String,
    albumId: Long,
    artistName: String,
    onDismiss: () -> Unit,
    onEvent: (PlayerUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    artwork: Any? = null,
    artistImages: @Composable () -> Map<String, String> = { emptyMap() },
    track: Track? = null,
    equalizerState: @Composable () -> PlayerEqualizerState = { PlayerEqualizerState.Off },
    onOpenEqualizer: () -> Unit = {},
) {
    // Splitting the artist credit is O(n): once per credit, not per recomposition.
    val artistChoices = remember(artistName) { extractNavigableArtistNames(artistName) }
    val canOpenAlbum = albumId != 0L
    var menuExpanded by remember { mutableStateOf(false) }
    val menuProgress = remember { Animatable(0f) }
    var anchor by remember { mutableStateOf(Rect.Zero) }
    var qualityTarget by remember { mutableStateOf<QualityTarget?>(null) }
    val verifiableTrack = track?.takeIf { QualityEligibility.isVerifiable(it) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerIconButton(
            onClick = onDismiss,
            contentDescription = stringResource(R.string.cd_close_player),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(PlayerLayoutTokens.HeaderChevronIcon),
            )
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (albumTitle.isNotBlank()) {
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(PlayerLayoutTokens.HeaderLineGap),
                ) {
                    // Stored in sentence case and announced that way, so TalkBack reads
                    // words rather than spelling out the all-caps label.
                    val contextLabel = stringResource(R.string.player_from_the_album)
                    Text(
                        text = contextLabel.uppercase(),
                        modifier = Modifier.clearAndSetSemantics { contentDescription = contextLabel },
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = PlayerLayoutTokens.HeaderLabelLetterSpacing,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = albumTitle,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box(Modifier.onGloballyPositioned {
            val origin = it.localToScreen(Offset.Zero)
            anchor = Rect(origin.x, origin.y, origin.x + it.size.width, origin.y + it.size.height)
        }) {
            PlayerIconButton(onClick = { menuExpanded = true },
                contentDescription = stringResource(R.string.cd_player_more_actions)) {
                Icon(Icons.Rounded.MoreHoriz, null, Modifier.size(PlayerLayoutTokens.HeaderMoreIcon),
                    tint = AudiophileOnSurface)
            }
        }
        if (menuExpanded) {
            EditorialPopover(anchor, menuProgress, EditorialMenuTokens.GoToWidth, { menuExpanded = false }, "player-go-to",
                trigger = {
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(AudiophileOnSurface.copy(alpha = .12f * menuProgress.value)),contentAlignment=Alignment.Center) {
                        Icon(Icons.Rounded.MoreHoriz,null,Modifier.size(PlayerLayoutTokens.HeaderMoreIcon),tint=lerp(AudiophileOnSurface, AudiophilePrimary, menuProgress.value))
                    }
                }) { close ->
                PlayerGoToContent(albumTitle, canOpenAlbum, artistChoices, artwork, artistImages(),
                    { close { onEvent(PlayerUiEvent.NavigateToAlbum(albumId)) } },
                    { artist -> close { onEvent(PlayerUiEvent.NavigateToArtist(artist)) } },
                    qualityRow = verifiableTrack?.let { rememberQualityMenuRowStyle(it) },
                    onQuality = verifiableTrack?.let { source -> { close { qualityTarget = QualityTarget.OfTrack(source) } } },
                    equalizer = equalizerState(),
                    onEqualizer = { close(onOpenEqualizer) })
            }
        }
        // The popover has finished its own close animation before the sheet opens.
        qualityTarget?.let { source -> QualityCheckSheetHost(source) { qualityTarget = null } }
    }
}

/** Displays the currently available navigation destinations. */
@Composable
internal fun PlayerGoToContent(albumTitle: String, canOpenAlbum: Boolean, artistChoices: List<String>, artwork: Any?,
    artistImages: Map<String, String>, onAlbum: () -> Unit, onArtist: (String) -> Unit,
    qualityRow: QualityMenuRowStyle? = null, onQuality: (() -> Unit)? = null,
    equalizer: PlayerEqualizerState? = null, onEqualizer: () -> Unit = {}) {
    if (canOpenAlbum) {
        DestinationRow(albumTitle, stringResource(R.string.track_go_to_album_action), true, artwork, onAlbum)
        if (artistChoices.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical=EditorialMenuTokens.GoToDividerGap,horizontal=8.dp), color=EditorialMenuTokens.Hairline)
    }
    artistChoices.forEachIndexed { index, artist ->
        if (index > 0) Spacer(Modifier.height(EditorialMenuTokens.GoToRowGap))
        DestinationRow(artist, stringResource(R.string.track_go_to_artist_action), false, artistImages[artist], { onArtist(artist) })
    }
    val hasQualityRow = qualityRow != null && onQuality != null
    if ((hasQualityRow || equalizer != null) && (canOpenAlbum || artistChoices.isNotEmpty())) {
        HorizontalDivider(Modifier.padding(vertical=EditorialMenuTokens.GoToDividerGap,horizontal=8.dp), color=EditorialMenuTokens.Hairline)
    }
    if (qualityRow != null && onQuality != null) {
        OptionNavigationRow(EditorialMenuIcons.Spectrum, stringResource(R.string.quality_check_action), qualityRow.subtitle, onQuality,
            valueColor = qualityRow.color, valueWeight = qualityRow.weight, valueMaxLines = 2)
    }
    if (equalizer != null) EqualizerRow(equalizer, onEqualizer)
}

/** Opens the equalizer and says whether it is shaping the current track; only then is it teal. */
@Composable
private fun EqualizerRow(state: PlayerEqualizerState, onClick: () -> Unit) {
    val isActive = state is PlayerEqualizerState.On
    OptionNavigationRow(
        icon = EditorialMenuIcons.EqualizerCurve,
        label = stringResource(R.string.equalizer_title),
        value = when (state) {
            PlayerEqualizerState.Off -> stringResource(R.string.equalizer_menu_off)
            is PlayerEqualizerState.On -> stringResource(R.string.equalizer_menu_on, equalizerPresetName(state.preset))
            PlayerEqualizerState.PausedByDsd -> stringResource(R.string.equalizer_menu_dsd)
            PlayerEqualizerState.UnsupportedByDac -> stringResource(R.string.equalizer_status_unsupported)
        },
        action = onClick,
        valueColor = if (isActive) AudiophilePrimary else AudiophileOnSurfaceVariant,
        valueWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
        valueMaxLines = 2,
    )
}

@Composable
private fun DestinationRow(name: String, caption: String, album: Boolean, artwork: Any?, onClick: () -> Unit) {
    val t=EditorialMenuTokens
    Row(Modifier.fillMaxWidth().heightIn(min=t.GoToRow).clip(RoundedCornerShape(t.SortRadius)).clickable(onClick=onClick)
        .padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(t.GoToCover).then(if (album) Modifier.testTag("editorial-cover:$name") else Modifier).clip(if(album) RoundedCornerShape(10.dp) else CircleShape)
            .background(AudiophileSurfaceContainer),contentAlignment=Alignment.Center) {
            Icon(if(album) EditorialMenuIcons.Album else EditorialMenuIcons.Person,null,Modifier.size(20.dp),tint=AudiophileOnSurfaceVariant)
            // Album cover or artist photo; until it loads (or when there is none) the icon shows.
            if(artwork!=null) AsyncImage(artwork,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(name,style=editorialMenuTextStyle(15.sp,18.sp,FontWeight.SemiBold),color=AudiophileOnSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(caption,style=editorialMenuTextStyle(12.sp,14.sp),color=AudiophileOnSurfaceVariant)
        }
        Icon(EditorialMenuIcons.Chev,null,Modifier.size(16.dp),tint=EditorialMenuTokens.MutedIcon)
    }
}

@Preview(name = "Player header", showBackground = true, backgroundColor = 0xFF090B10, widthDp = 390)
@Composable
private fun PlayerHeaderPreview() {
    AudiophileMusicPlayerTheme {
        PlayerHeader(
            albumTitle = "Night Sessions",
            albumId = 7L,
            artistName = "Aria Lenz",
            onDismiss = {},
            onEvent = {},
        )
    }
}
