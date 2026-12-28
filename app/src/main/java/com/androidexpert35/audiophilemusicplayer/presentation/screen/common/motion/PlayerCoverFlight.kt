package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.ShellEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.TrackAlbumArtwork
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerLayoutTokens

/**
 * Knows where the cover sits in the mini player and in the full player, and which of the three
 * copies (mini, full, travelling) is the visible one.
 *
 * @param player Position of the player layer.
 */
@Stable
class PlayerCoverFlight(private val player: OverlayMotionState) {
    /** Whether the mini player is on screen to receive the cover. */
    var hasMiniPlayer by mutableStateOf(false)

    /** Layer holding both covers; positions are measured against it. */
    private var root: LayoutCoordinates? = null

    /** The player layer, which moves; the full cover is measured inside it. */
    private var sheet: LayoutCoordinates? = null

    internal var miniBounds by mutableStateOf<Rect?>(null)
        private set
    internal var fullBounds by mutableStateOf<Rect?>(null)
        private set

    /** Whether the travelling copy replaces the two resting covers. */
    val isFlying by derivedStateOf {
        hasMiniPlayer && miniBounds != null && fullBounds != null &&
            player.hidden > 0f && player.hidden < 1f
    }

    /** Travelled share: `0` in the mini player, `1` in the full player. */
    internal val progress: Float get() = 1f - player.hidden

    /** Marks the layer that contains the shell and the player. */
    val rootModifier = Modifier.onGloballyPositioned { root = it }

    /** Marks the content of the moving player layer. */
    val sheetModifier = Modifier.onGloballyPositioned { sheet = it }

    /** Marks the cover inside the mini player. */
    val miniCoverModifier = Modifier
        .onGloballyPositioned { cover -> miniBounds = root?.boundsOf(cover) }
        .graphicsLayer { alpha = if (isFlying) 0f else 1f }

    /** Marks the cover inside the full player. */
    val fullCoverModifier = Modifier
        .onGloballyPositioned { cover -> fullBounds = sheet?.boundsOf(cover)?.centredSquare() }
        .graphicsLayer { alpha = if (isFlying) 0f else 1f }

    private fun LayoutCoordinates.boundsOf(child: LayoutCoordinates): Rect? =
        if (isAttached && child.isAttached) localBoundingBoxOf(child, clipBounds = false) else null

    private fun Rect.centredSquare(): Rect {
        val side = minOf(width, height)
        return Rect(Offset(center.x - side / 2, center.y - side / 2), Size(side, side))
    }
}

/**
 * Remembers the cover travel tied to the player layer.
 *
 * @param player Position of the player layer.
 * @return The cover travel state.
 */
@Composable
fun rememberPlayerCoverFlight(player: OverlayMotionState): PlayerCoverFlight =
    remember(player) { PlayerCoverFlight(player) }

/**
 * The copy of the cover that travels between the mini player and the full player.
 *
 * It is laid out once at its full size and only transformed while it moves, so the travel
 * costs no recomposition or layout.
 *
 * @param flight Cover positions and progress.
 * @param track Track whose cover travels.
 */
@Composable
fun PlayerCoverFlightLayer(flight: PlayerCoverFlight, track: Track) {
    val full = flight.fullBounds ?: return
    val side = with(LocalDensity.current) { full.width.toDp() }
    Box(
        Modifier
            .size(side)
            .graphicsLayer {
                val mini = flight.miniBounds
                if (!flight.isFlying || mini == null || full.width <= 0f) {
                    alpha = 0f
                    return@graphicsLayer
                }
                val bounds = lerp(mini, full, flight.progress)
                val scale = bounds.width / full.width
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = bounds.left
                translationY = bounds.top
                scaleX = scale
                scaleY = scale
                // Corners are drawn before scaling, so they are enlarged by the same amount.
                val corner = lerp(ShellEditorialTokens.CoverCorner, PlayerLayoutTokens.ArtworkCorner, flight.progress)
                shape = RoundedCornerShape(corner / scale)
                clip = true
                shadowElevation = (PlayerLayoutTokens.ArtworkShadow * flight.progress).toPx()
            }
            .clearAndSetSemantics { },
    ) {
        TrackAlbumArtwork(track = track, shape = null, fallbackIconSize = 96.dp, modifier = Modifier.size(side))
    }
}
