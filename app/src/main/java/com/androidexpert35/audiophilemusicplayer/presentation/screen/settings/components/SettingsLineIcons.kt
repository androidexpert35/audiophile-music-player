package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Line icons of the Settings Editorial mockups, converted verbatim from their SVG paths
 * (24 × 24 viewport, stroke only, round caps and joins). Tinted at draw time by `Icon`.
 */
internal object SettingsLineIcons {
    val Engine: ImageVector by lazy { lineIcon("Engine", "M3 12h3l2-6 4 12 3-9 2 3h4", 1.9f) }
    val Usb: ImageVector by lazy {
        lineIcon(
            "Usb",
            "M12 3v13M12 3l-3 3M12 3l3 3M7 10v3l5 3M17 9v2l-5 3M10 19a2 2 0 1 0 4 0 2 2 0 0 0-4 0",
            1.9f,
        )
    }
    val Folder: ImageVector by lazy {
        lineIcon("Folder", "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", 1.9f)
    }
    val Sections: ImageVector by lazy { lineIcon("Sections", "M4 6h16M4 12h10M4 18h13", 1.9f) }
    val Queue: ImageVector by lazy { lineIcon("Queue", "M4 6h13M4 11h13M4 16h7M15 14.5v6l5-3z", 1.9f) }
    val Info: ImageVector by lazy {
        lineIcon("Info", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 11v5M12 7.5v.5", 1.9f)
    }
    val Code: ImageVector by lazy { lineIcon("Code", "M8 7l-5 5 5 5M16 7l5 5-5 5M13.5 5l-3 14", 1.9f) }
    val Coffee: ImageVector by lazy {
        lineIcon(
            "Coffee",
            "M4 9h12v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM16 10h1.5a2.5 2.5 0 0 1 0 5H16M8 3v3M12 3v3",
            1.9f,
        )
    }

    /** Row chevron. */
    val Chevron: ImageVector by lazy { lineIcon("Chevron", "M9 6l6 6-6 6", 2f) }

    /** Arrow between the signal chain chips. */
    val ChainArrow: ImageVector by lazy { lineIcon("ChainArrow", "M5 12h14M13 6l6 6-6 6", 2f) }

    /** Glass Back button glyph. */
    val Back: ImageVector by lazy { lineIcon("Back", "M15 6l-6 6 6 6", 2f, autoMirror = true) }

    private fun lineIcon(
        name: String,
        pathData: String,
        strokeWidth: Float,
        autoMirror: Boolean = false,
    ): ImageVector = ImageVector.Builder(
        name = "SettingsLine.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).addPath(
        pathData = addPathNodes(pathData),
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
