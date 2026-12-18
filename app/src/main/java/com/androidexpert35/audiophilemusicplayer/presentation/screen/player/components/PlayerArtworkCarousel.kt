package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shows now-playing artwork as a touch-driven, fixed-size carousel.
 *
 * The artwork follows the user's finger directly. The adjacent cover is rendered beside
 * the current cover inside a clipped viewport, so the handoff is a page-to-page slide
 * rather than an overlapping crossfade. Player metadata, transport controls, and the
 * enclosing layout remain stationary throughout.
 *
 * @param track Currently selected queue track whose artwork is shown.
 * @param queueTracks Ordered queue used to determine whether the transition is forward
 *   or backward.
 * @param onTrackClick Callback invoked with the visible artwork's track when it is tapped.
 * @param onSkipNext Callback invoked after the next artwork finishes sliding into view.
 * @param onSkipPrevious Callback invoked after the previous artwork finishes sliding into view.
 * @param frostHeight Depth of the artwork behind the title. Zero for side-by-side layouts.
 * @param modifier Modifier applied to the fixed carousel viewport.
 */
@Composable
internal fun PlayerArtworkCarousel(
    track: Track,
    queueTracks: List<Track>,
    onTrackClick: (Track) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    frostHeight: Dp,
    modifier: Modifier = Modifier
) {
    val cover = rememberLayerBackdrop()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeVelocityThresholdPx = with(density) {
        TRACK_CHANGE_VELOCITY_THRESHOLD.toPx()
    }
    val artworkGapPx = with(density) { ARTWORK_PAGE_GAP.toPx() }
    val currentIndex = queueTracks.indexOfFirst { it.id == track.id }
    val previousTrack = queueTracks.getOrNull(currentIndex - 1)
    val nextTrack = queueTracks.getOrNull(currentIndex + 1)

    var viewportWidthPx by remember { mutableFloatStateOf(0f) }
    var horizontalOffsetPx by remember { mutableFloatStateOf(0f) }
    val settleAnimationJob = remember { object { var current: Job? = null } }
    val pageDistancePx = viewportWidthPx + artworkGapPx

    // When playback changes (including through the transport controls), the new current
    // cover must start centred rather than inheriting a completed swipe offset.
    LaunchedEffect(track.id) {
        settleAnimationJob.current?.cancel()
        settleAnimationJob.current = null
        horizontalOffsetPx = 0f
    }

    fun settleAt(targetOffsetPx: Float, initialVelocity: Float, onFinished: () -> Unit = {}) {
        settleAnimationJob.current?.cancel()
        settleAnimationJob.current = coroutineScope.launch {
            animate(
                initialValue = horizontalOffsetPx,
                targetValue = targetOffsetPx,
                initialVelocity = initialVelocity,
                animationSpec = tween(
                    durationMillis = MotionTokens.DurationMedium,
                    easing = MotionTokens.EasingStandard
                )
            ) { value, _ ->
                horizontalOffsetPx = value
            }
            onFinished()
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .fadeIntoPlayer(frostHeight)
            .onSizeChanged { viewportWidthPx = it.width.toFloat() }
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    val minOffset = if (nextTrack == null) 0f else -pageDistancePx
                    val maxOffset = if (previousTrack == null) 0f else pageDistancePx
                    horizontalOffsetPx = (horizontalOffsetPx + delta).coerceIn(minOffset, maxOffset)
                },
                onDragStarted = {
                    settleAnimationJob.current?.cancel()
                    settleAnimationJob.current = null
                },
                onDragStopped = { velocity ->
                    val action = PlayerSwipeActionResolver.resolve(
                        horizontalOffsetPx = horizontalOffsetPx,
                        velocityPxPerSecond = velocity,
                        distanceThresholdPx = viewportWidthPx * TRACK_CHANGE_DISTANCE_FRACTION,
                        velocityThresholdPx = swipeVelocityThresholdPx
                    )
                    when (action) {
                        PlayerSwipeAction.NEXT -> if (nextTrack != null) {
                            settleAt(-pageDistancePx, velocity, onSkipNext)
                        } else {
                            settleAt(0f, velocity)
                        }

                        PlayerSwipeAction.PREVIOUS -> if (previousTrack != null) {
                            settleAt(pageDistancePx, velocity, onSkipPrevious)
                        } else {
                            settleAt(0f, velocity)
                        }

                        null -> settleAt(0f, velocity)
                    }
                }
            )
    ) {
        // A single capture follows the carousel. Only the bottom strip samples it,
        // so the controls and the glass itself never enter the captured layer.
        Box(Modifier.fillMaxSize().layerBackdrop(cover)) {
            // Keep both neighbouring pages composed just outside the viewport. Besides making the
            // carousel a true row of adjacent pages, this starts image loading before either
            // direction is dragged into view.
            previousTrack?.let { previous ->
                AlbumArtwork(
                    albumId = previous.albumId,
                    albumTitle = previous.albumTitle,
                    localArtUri = previous.artUri,
                    onClick = previous.albumId
                        .takeIf { it != 0L }
                        ?.let { { onTrackClick(previous) } },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = horizontalOffsetPx - pageDistancePx }
                )
            }

            nextTrack?.let { next ->
                AlbumArtwork(
                    albumId = next.albumId,
                    albumTitle = next.albumTitle,
                    localArtUri = next.artUri,
                    onClick = next.albumId
                        .takeIf { it != 0L }
                        ?.let { { onTrackClick(next) } },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationX = horizontalOffsetPx + pageDistancePx }
                )
            }

            AlbumArtwork(
                albumId = track.albumId,
                albumTitle = track.albumTitle,
                localArtUri = track.artUri,
                onClick = track.albumId
                    .takeIf { it != 0L }
                    ?.let { { onTrackClick(track) } },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = horizontalOffsetPx }
            )
        }
        if (frostHeight > 0.dp) {
            // The controls start with a 10 dp inset. Starting here keeps the cover
            // sharp until just above the title, regardless of the screen aspect ratio.
            val bottom = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            FrostPass(cover, radius = 3.dp, modifier = bottom.height(frostHeight))
            FrostPass(cover, radius = 10.dp, modifier = bottom.height(frostHeight * 0.84f))
            FrostPass(cover, radius = 28.dp, modifier = bottom.height(frostHeight * 0.62f))
        }
    }
}

/**
 * Cross-fades increasingly soft samples of the same cover. Each pass is transparent
 * at its upper edge and reaches full strength before the next pass takes over.
 */
@Composable
private fun FrostPass(cover: Backdrop, radius: Dp, modifier: Modifier) {
    Box(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val mask = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.08f to Color.White.copy(alpha = 0.10f),
                    0.22f to Color.White.copy(alpha = 0.58f),
                    0.36f to Color.White.copy(alpha = 0.95f),
                    0.44f to Color.White
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }
            }
            .drawBackdrop(
                backdrop = cover,
                shape = { RectangleShape },
                effects = { blur(radius.toPx()) },
                highlight = null,
                shadow = null
            )
    )
}

/** Shade the metadata, then dissolve the already blurred cover into the album background. */
private fun Modifier.fadeIntoPlayer(height: Dp): Modifier {
    if (height <= 0.dp) return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val start = (size.height - height.toPx()).coerceAtLeast(0f)
            val shade = Brush.verticalGradient(
                0f to Color.Transparent,
                0.48f to Color.Black.copy(alpha = 0.22f),
                0.72f to Color.Black.copy(alpha = 0.43f),
                1f to Color.Black.copy(alpha = 0.48f),
                startY = (start - 36.dp.toPx()).coerceAtLeast(0f),
                endY = start + 40.dp.toPx()
            )
            // Finish inside the layer. The last raster row can otherwise escape
            // the destination-in mask at fractional screen densities.
            val clearEdge = (size.height - 2.dp.toPx()).coerceAtLeast(start + 1f)
            val fade = Brush.verticalGradient(
                0f to Color.White,
                0.32f to Color.White.copy(alpha = 0.96f),
                0.55f to Color.White.copy(alpha = 0.74f),
                0.75f to Color.White.copy(alpha = 0.32f),
                0.92f to Color.White.copy(alpha = 0.04f),
                1f to Color.Transparent,
                startY = start,
                endY = clearEdge
            )
            onDrawWithContent {
                drawContent()
                drawRect(shade)
                drawRect(fade, blendMode = BlendMode.DstIn)
                drawRect(
                    color = Color.Transparent,
                    topLeft = Offset(0f, clearEdge),
                    size = size,
                    blendMode = BlendMode.Clear
                )
            }
        }
}

private const val TRACK_CHANGE_DISTANCE_FRACTION = 0.18f
private val TRACK_CHANGE_VELOCITY_THRESHOLD = 800.dp
private val ARTWORK_PAGE_GAP = 12.dp
