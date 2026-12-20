package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.TrackAlbumArtwork
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.EqualizerBars
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.rememberTrackArtworkData
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.SmoothModalBottomSheet
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.rememberSmoothSheetState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.rememberTrackReorderState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.toStableTrackEntryKeys
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.formatTrackDuration
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import java.util.Locale

/**
 * Expressive Material Design 3 modal bottom sheet displaying the active playback queue.
 *
 * The sheet auto-scrolls to the currently active track on opening, groups tracks
 * under "Now Playing" and "Up Next" section headers, and presents each row with
 * a position badge, track metadata, and duration. Tracks that have already played
 * are rendered at reduced opacity to guide the listener's eye forward.
 *
 * @param tracks Ordered list of queue tracks.
 * @param currentIndex Zero-based index of the currently active track.
 * @param onDismiss Callback invoked when the sheet is dismissed.
 * @param onMove Callback receiving a queue item move while edit mode is active.
 * @param onClear Callback invoked after the listener confirms that the queue should be cleared.
 * @param onTrackSelected Callback invoked when the user taps a queue row to jump to that track.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackQueueSheet(
    tracks: List<Track>,
    currentIndex: Int,
    onDismiss: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onClear: () -> Unit,
    onTrackSelected: (Track) -> Unit
) {
    var isEditing by remember { mutableStateOf(false) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    val artwork = tracks.getOrNull(currentIndex)?.let { rememberTrackArtworkData(it) }
    EditorialContentSheet(onDismiss, if (isEditing) "queue-edit" else "queue", artwork) {
        QueueContent(tracks,currentIndex,isEditing,{isEditing=!isEditing},{showClearConfirmation=true},onMove,onTrackSelected)
    }
    if (showClearConfirmation) {
        EditorialPanelSheet({showClearConfirmation=false},"queue-clear") { close ->
            QueueClearContent({close {}},{close(onClear)})
        }
    }
}

/** Draws playback queue rows with fixed header and existing reorder interactions. */
@Composable
internal fun QueueContent(tracks: List<Track>, currentIndex: Int, isEditing: Boolean, onEdit: () -> Unit,
    onClear: () -> Unit,onMove: (Int,Int) -> Unit,onTrackSelected: (Track) -> Unit) {
    val listState = rememberLazyListState()
    val reorderState = rememberTrackReorderState(listState)
    val entryKeys = remember(tracks) { tracks.toStableTrackEntryKeys() }
    LaunchedEffect(currentIndex, isEditing) {
        if (!isEditing && currentIndex in tracks.indices) listState.scrollToItem(currentIndex)
    }
    val t=EditorialMenuTokens
    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.editorial_queue_title),style=editorialMenuTextStyle(t.SheetTitleSize,t.SheetTitleLine,FontWeight.ExtraBold,t.SheetTitleTracking),color=AudiophileOnSurface)
            Text(queueCountLabel(tracks.size),style=editorialMenuTextStyle(13.sp,15.sp),color=AudiophileOnSurfaceVariant)
        }
        EditorialCircleButton(EditorialMenuIcons.Clear,stringResource(R.string.player_queue_clear_content_description),onClear,enabled=!isEditing && tracks.isNotEmpty())
        EditorialCircleButton(if(isEditing) EditorialMenuIcons.Check else EditorialMenuIcons.Edit,
            stringResource(if(isEditing) R.string.player_queue_finish_edit_content_description else R.string.player_queue_edit_content_description),onEdit,selected=isEditing)
    }
    Spacer(Modifier.height(16.dp))
        // ── Queue list or empty state ─────────────────────────────────────────
        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = stringResource(R.string.player_queue_empty_title),
                        style = editorialMenuTextStyle(15.sp,18.sp,FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.player_queue_empty_supporting),
                        style = editorialMenuTextStyle(14.sp,20.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            val remainingRows = (tracks.size - currentIndex).coerceAtLeast(1)
            val remainingHeight = t.QueueRow * remainingRows + t.SectionHeight +
                if (remainingRows > 1) t.SectionHeight + 32.dp else 8.dp
            val bottomPadding = if (isEditing) 24.dp else maxOf(24.dp, maxHeight - remainingHeight)
            LazyColumn(
                state = listState,
                modifier = Modifier.bleedHorizontally(t.QueueRowInset).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                itemsIndexed(
                    items = tracks,
                    key = { index, _ -> entryKeys[index] }
                ) { index, track ->
                    val isCurrent = index == currentIndex
                    val isPlayed = index < currentIndex
                    val entryKey = entryKeys[index]
                    val isDragged = reorderState.isDragged(entryKey)

                    // Section labels appear directly above key positions.
                    if (!isEditing && isCurrent) {
                        EditorialSectionHeader(stringResource(R.string.player_queue_section_now_playing), Modifier.padding(horizontal = t.QueueRowInset))
                        Spacer(Modifier.height(8.dp))
                    } else if (!isEditing && index == currentIndex + 1) {
                        Spacer(Modifier.height(16.dp))
                        EditorialSectionHeader(stringResource(R.string.player_queue_section_coming_up), Modifier.padding(horizontal = t.QueueRowInset))
                        Spacer(Modifier.height(8.dp))
                    }

                    QueueTrackRow(
                        track = track,
                        isCurrent = isCurrent,
                        isPlayed = isPlayed,
                        isEditing = isEditing,
                        isDragged = isDragged,
                        dragTranslationY = reorderState.translationFor(entryKey),
                        dragHandleModifier = if (isEditing) {
                            reorderState.dragHandleModifier(
                                entryKey = entryKey,
                                firstTrackListIndex = 0,
                                lastTrackListIndex = tracks.lastIndex,
                                onMove = onMove
                            )
                        } else {
                            Modifier
                        },
                        onClick = { onTrackSelected(track) },
                        modifier = if (isDragged) Modifier else Modifier.animateItem(
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    )
                }
            }
            }
        }
}

/** Draws the confirmation copy and destructive action in the floating panel. */
@Composable
internal fun QueueClearContent(onCancel: () -> Unit,onConfirm: () -> Unit) {
    val t=EditorialMenuTokens
    Column(Modifier.fillMaxWidth().padding(top=12.dp,bottom=8.dp)) {
        Column(Modifier.padding(horizontal=12.dp)) {
            Text(stringResource(R.string.player_queue_clear_title),style=editorialMenuTextStyle(26.sp,32.sp,FontWeight.ExtraBold,(-.6).sp),color=AudiophileOnSurface)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.player_queue_clear_message),style=editorialMenuTextStyle(14.sp,20.sp),color=AudiophileOnSurfaceVariant)
        }
        Spacer(Modifier.height(25.dp))
        EditorialDialogButtons(stringResource(R.string.action_cancel),stringResource(R.string.player_queue_clear_action),
            onCancel,onConfirm,modifier=Modifier.padding(horizontal=8.dp),danger=true)
    }
}

@Composable
private fun QueueTrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlayed: Boolean,
    isEditing: Boolean,
    isDragged: Boolean,
    dragTranslationY: Float,
    dragHandleModifier: Modifier,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        isDragged -> Color(0xFF1B202B)
        isCurrent -> AudiophilePrimary.copy(alpha=.08f)
        else -> Color.Transparent
    }
    val contentColor = if(isCurrent) AudiophilePrimary else AudiophileOnSurface
    val subtitleColor = AudiophileOnSurfaceVariant
    // Already-played tracks are de-emphasised so the eye tracks forward
    val rowAlpha = if (!isEditing && isPlayed) 0.45f else 1f
    val liftScale by animateFloatAsState(
        targetValue = if (isDragged) 1.025f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "QueueDragLiftScale"
    )
    val liftElevation by animateFloatAsState(
        targetValue = if (isDragged) 18f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "QueueDragLiftElevation"
    )
    val floatingShape = RoundedCornerShape(EditorialMenuTokens.QueueCorner)

    Surface(
        modifier = modifier
            .zIndex(if (isDragged) 1f else 0f)
            .graphicsLayer {
                translationY = dragTranslationY
                scaleX = liftScale
                scaleY = liftScale
                shadowElevation = liftElevation
                shape = floatingShape
                clip = isDragged
            }
            .then(if (isEditing) Modifier else Modifier.clickable(onClick = onClick))
            .fillMaxWidth()
            .alpha(rowAlpha),
        shape = floatingShape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = EditorialMenuTokens.QueueRow)
                .padding(horizontal = EditorialMenuTokens.QueueRowInset),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isEditing) {
                Box(dragHandleModifier.size(28.dp,44.dp).testTag("editorial-reorder-handle"),contentAlignment=Alignment.Center) {
                    Icon(EditorialMenuIcons.Grip,stringResource(R.string.player_queue_reorder_handle_content_description),
                        Modifier.size(20.dp),tint=AudiophileOnSurfaceVariant)
                }
            }
            // Clips the playing overlay too, whose square scrim would show past the rounded cover.
            Box(Modifier.size(EditorialMenuTokens.QueueCover).clip(RoundedCornerShape(10.dp)).testTag("editorial-cover:${track.albumTitle}")) {
                TrackAlbumArtwork(track,RoundedCornerShape(10.dp),Modifier.fillMaxSize(),fallbackIconSize=24.dp)
                if (isCurrent) EqualizerBars(Modifier.align(Alignment.Center))
            }

            // ── Title and subtitle ────────────────────────────────────────────
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = track.title,
                    style = editorialMenuTextStyle(15.sp,18.sp,FontWeight.SemiBold),
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(track.artistName, track.albumTitle)
                        .map(String::trim)
                        .filter(String::isNotEmpty)
                        .distinct()
                        .joinToString(separator = " · "),
                    style = editorialMenuTextStyle(12.sp,14.sp),
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // ── Duration ──────────────────────────────────────────────────────
            Text(
                text = formatTrackDuration(track.durationMs),
                style = editorialMenuTextStyle(13.sp,15.sp).copy(fontFeatureSettings = "tnum"),
                color = subtitleColor
            )
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

/** Widens the list by [inset] on both sides, so row highlights extend past the aligned content. */
private fun Modifier.bleedHorizontally(inset: Dp): Modifier = layout { measurable, constraints ->
    val bleed = inset.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = bleed * 2))
    layout((placeable.width - bleed * 2).coerceAtLeast(0), placeable.height) { placeable.place(-bleed, 0) }
}

@Composable
private fun queueCountLabel(count: Int): String = if (count == 0) {
    stringResource(R.string.player_queue_empty_title)
} else {
    pluralStringResource(R.plurals.player_queue_song_count, count, count)
}

// ── Preview ───────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true, backgroundColor = 0xFF101114)
@Composable
private fun PlaybackQueueSheetPreview() {
    val durations = listOf(
        565_000L, 342_000L, 278_000L, 412_000L,
        396_000L, 487_000L, 521_000L, 303_000L
    )
    val sampleTracks = List(8) { i ->
        Track(
            id = i.toLong(),
            title = listOf(
                "So What", "Freddie Freeloader", "Blue in Green",
                "All Blues", "Flamenco Sketches", "Miles Runs the Voodoo Down",
                "Bitches Brew", "Spanish Key"
            )[i],
            artistName = "Miles Davis",
            albumTitle = "Kind of Blue",
            albumId = 7L,
            durationMs = durations[i],
            uri = "content://tracks/$i",
            trackNumber = i + 1,
            discNumber = 1,
            audioFormat = AudioFormat.UNKNOWN,
            fileSizeBytes = 40_000_000L,
            dateAdded = 0L
        )
    }
    AudiophileMusicPlayerTheme {
        PlaybackQueueSheet(
            tracks = sampleTracks,
            currentIndex = 2,
            onDismiss = {},
            onMove = { _, _ -> },
            onClear = {},
            onTrackSelected = {}
        )
    }
}
