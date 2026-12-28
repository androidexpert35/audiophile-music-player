package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import java.util.UUID

/**
 * Remembers which cover opened each album, so that exact cover travels to the album page and back.
 *
 * The same album can show several times on one page (recent row, grid, search result): only the
 * cover the user touched may move.
 *
 * @param sharedScope Transition scope wrapping every page.
 */
@Stable
class AlbumCoverFlight(internal val sharedScope: SharedTransitionScope) {
    private val origins = mutableStateMapOf<Long, AlbumCoverOrigin>()
    private val departedKeys = mutableStateMapOf<String, Unit>()

    /**
     * Records the touched cover just before its album opens.
     *
     * @param albumId Album being opened.
     * @param origin Cover the user touched.
     */
    fun depart(albumId: Long, origin: AlbumCoverOrigin) {
        origins[albumId] = origin
        departedKeys[origin.key] = Unit
    }

    /**
     * Finds the cover that last opened an album.
     *
     * @param albumId Album whose page is shown.
     * @return The touched cover, or `null` when the album was opened from somewhere else.
     */
    fun originOf(albumId: Long): AlbumCoverOrigin? = origins[albumId]

    /**
     * Tells whether a cover has opened its album, and so may have to receive it back.
     *
     * @param key Identity of the cover.
     * @return `true` once the cover was touched.
     */
    fun hasDeparted(key: String): Boolean = key in departedKeys
}

/**
 * One on-screen cover that can open an album.
 *
 * @property key Identity of this cover, stable while its page is in the back stack.
 * @property artwork Image source, shown on the album page until the album is loaded.
 */
data class AlbumCoverOrigin(val key: String, val artwork: Any?)

/** Cover travel between pages, or `null` outside the app's navigation host (previews, sheets). */
val LocalAlbumCoverFlight = staticCompositionLocalOf<AlbumCoverFlight?> { null }

/** Visibility scope of the page being composed, or `null` outside the navigation host. */
val LocalPageVisibility = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * A cover ready to travel to its album page.
 *
 * @property modifier Goes first on the cover's own modifier chain.
 * @property onClick Click handler to use in place of the original one.
 */
@Stable
class AlbumCoverDeparture(val modifier: Modifier, val onClick: (() -> Unit)?)

/**
 * Prepares a cover to travel to its album page when it is clicked.
 *
 * @param albumId Album opened by the cover.
 * @param artwork Image source of the cover.
 * @param corner Corner radius of the cover.
 * @param onClick Opens the album, or `null` when the cover is not clickable.
 * @return The modifier and click handler to install.
 */
@Composable
fun rememberAlbumCoverDeparture(
    albumId: Long,
    artwork: Any?,
    corner: Dp,
    onClick: (() -> Unit)?,
): AlbumCoverDeparture {
    val flight = LocalAlbumCoverFlight.current
    if (flight == null || onClick == null) return AlbumCoverDeparture(Modifier, onClick)
    val key = rememberSaveable(albumId) { UUID.randomUUID().toString() }
    // Only the touched cover pays for the shared-element bookkeeping; the others stay plain.
    val isOrigin = flight.hasDeparted(key)
    return AlbumCoverDeparture(
        modifier = if (isOrigin) Modifier.albumCoverInFlight(key, corner) else Modifier,
        onClick = {
            flight.depart(albumId, AlbumCoverOrigin(key, artwork))
            onClick()
        },
    )
}

/**
 * Remembers which cover opened the album page being composed.
 *
 * @param albumId Album shown by the page.
 * @return The cover that travels here, fixed for the life of the page.
 */
@Composable
fun rememberAlbumCoverArrival(albumId: Long): AlbumCoverOrigin? {
    val flight = LocalAlbumCoverFlight.current
    // Saved, because the page leaves composition while another one covers it and the same album
    // may be opened from a different cover meanwhile. Empty when no cover opened this page.
    val key = rememberSaveable(albumId) { flight?.originOf(albumId)?.key.orEmpty() }
    return remember(flight, albumId, key) {
        if (key.isEmpty()) null else AlbumCoverOrigin(key, flight?.originOf(albumId)?.artwork)
    }
}

/**
 * Makes a cover travel between its two places while its page enters or leaves.
 *
 * @param key Identity of the cover, or `null` when it does not travel.
 * @param corner Corner radius kept during the travel.
 * @return This modifier, unchanged when there is nothing to animate.
 */
@Composable
fun Modifier.albumCoverInFlight(key: String?, corner: Dp): Modifier {
    val flight = LocalAlbumCoverFlight.current
    val page = LocalPageVisibility.current
    if (key == null || flight == null || page == null) return this
    return with(flight.sharedScope) {
        this@albumCoverInFlight.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = page,
            boundsTransform = coverBounds,
            clipInOverlayDuringTransition = OverlayClip(remember(corner) { RoundedCornerShape(corner) }),
        )
    }
}

/** Same clock as the page slide, so the cover lands when the page does. */
private val coverBounds = BoundsTransform { _, _ ->
    tween(MotionTokens.PageSlideDuration, easing = MotionTokens.EasingStandard)
}
