package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Stroke icons matching the Editorial menu artwork. */
internal object EditorialMenuIcons {
    val Next = icon("Next", "M4 6h16M4 18h9M4 12h6M15 9.5v7l5.5-3.5z")
    val Queue = icon("Queue", "M4 6h16M4 12h10M4 18h7M18 13v7M14.5 16.5h7")
    val Playlist = icon("Playlist", "M4 6h11M4 11h11M4 16h6M19 5v11.5M19 5l2.5 1.5M16.5 19a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z")
    val Album = icon("Album", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 14.6a2.6 2.6 0 1 0 0-5.2 2.6 2.6 0 0 0 0 5.2z", 1.8f)
    val Person = icon("Person", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20.5c.8-3.6 3.8-5.5 7.5-5.5s6.7 1.9 7.5 5.5", 1.8f)
    val Chev = icon("Chevron", "M9 6l6 6-6 6", 2f)
    val Down = icon("Down", "M6 9l6 6 6-6", 2.2f)
    val Close = icon("Close", "M6 6l12 12M18 6L6 18", 2f)
    val Check = icon("Check", "M5 12.5l4.5 4.5L19 7.5", 2.2f)
    val Plus = icon("Plus", "M12 5v14M5 12h14", 2f)
    val List = icon("List", "M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01", 2f)
    val Grid = icon("Grid", "M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z", 2f)
    val Edit = icon("Edit", "M4 20h4L19 9a2.1 2.1 0 0 0-3-3L5 17z")
    val Clear = icon("Clear", "M4 6h16M4 12h8M4 18h6M15 14l6 6M21 14l-6 6", 2f)
    val Grip = icon("Grip", "M5 9h14M5 15h14", 2f)
    val VolumeMuted = icon("VolumeMuted", "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM16 9.5l5 5M21 9.5l-5 5")
    val VolumeLow = icon("VolumeLow", "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM15.5 9a4.2 4.2 0 0 1 0 6")
    val VolumeHigh = icon("VolumeHigh", "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM15.5 9a4.2 4.2 0 0 1 0 6M18.2 6.3a8 8 0 0 1 0 11.4")
    val Spectrum = icon("Spectrum", "M4 10v4M8 6v12M12 3v18M16 7v10M20 10v4", 2f)
    val EqualizerCurve = icon("EqualizerCurve", "M2 19c4 0 4.6-4.5 6-8.7M9.3 9.5a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM11 9.3c1.7 4 2.6 8.7 5.5 8.7 2.5 0 3-5 5.5-5", 2f)
    val Back = icon("Back", "M15 6l-6 6 6 6", 2.2f)
    val Lock = icon("Lock", "M7.5 11h9a1.5 1.5 0 0 1 1.5 1.5v6a1.5 1.5 0 0 1-1.5 1.5h-9A1.5 1.5 0 0 1 6 18.5v-6A1.5 1.5 0 0 1 7.5 11zM8.5 11V8a3.5 3.5 0 0 1 7 0v3")

    private fun icon(name: String, data: String, width: Float = 1.9f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes(data),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()
}
