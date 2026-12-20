package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Test tag of the pill surface. */
internal const val VolumePillTag = "volume_pill"

/** Test tag of the speaker (or lock) icon. */
internal const val VolumeIconTag = "volume_icon"

/** Test tag of the full slider track (the drawn bar). */
internal const val VolumeTrackTag = "volume_track"

/** Test tag of the thumb box, whose centre is the thumb centre. */
internal const val VolumeThumbTag = "volume_thumb"

/** Test tag of the circle behind the lock in the native DSD state. */
internal const val VolumeDsdCircleTag = "volume_dsd_circle"

/**
 * Measures of the volume pill, in the 390 dp reference artboard (see `AppViewport`).
 * Positions in the specification include the 1 dp border, so the content is laid out in the
 * full 64 dp box and the border is only drawn.
 */
internal object VolumeOverlayTokens {
    // Pill
    val PillMaxWidth = 370.dp
    val PillHeight = 64.dp
    val PillCorner = 30.dp
    val SideMargin = 10.dp
    val TopGap = 2.dp
    /** Empty area under the pill that keeps the shadow inside the fading layer. */
    val ShadowRoom = 64.dp
    val PillFill = Color(0xFF1B202B)
    const val PillFillAlpha = 0.985f
    val BorderWidth = 1.dp
    const val BorderAlpha = 0.10f
    /** CSS blur radius of the drop shadow. */
    val ShadowBlur = 40.dp
    val ShadowOffsetY = 18.dp
    const val ShadowAlpha = 0.5f

    // Normal content
    val ContentStart = 19.dp
    val ContentEnd = 21.dp
    val ContentGap = 14.dp
    val IconSize = 22.dp
    val ColumnTop = 2.dp
    val ColumnGap = 9.dp
    val TextSize = 12.sp
    val TextLine = 14.sp
    val SliderHeight = 12.dp
    val TrackHeight = 4.dp
    val ThumbSize = 12.dp
    val Halo = 4.dp
    val HaloHeld = 7.dp
    const val HaloAlpha = 0.18f
    const val InactiveAlpha = 0.22f
    /** Half of the minimum M3 thumb width, cancelled by the slider bounds. */
    val ThumbInset = 2.dp
    val PercentWidth = 50.dp
    val PercentTop = 17.5.dp
    val PercentSize = 21.sp
    val PercentLine = 25.sp
    val PercentTracking = (-0.4).sp
    val PercentSignGap = 1.dp

    // Native DSD content
    val DsdStart = 10.dp
    val DsdCircle = 44.dp
    const val DsdCircleAlpha = 0.08f
    val DsdLock = 20.dp
    val DsdGap = 12.dp
    val DsdTitleSize = 15.sp
    val DsdTitleLine = 18.sp
    val DsdTextGap = 3.dp
}
