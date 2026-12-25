package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType

/** Line icons of the equalizer mockup. */
internal object EqualizerIcons {
    val ChevronDown by lazy { line("ChevronDown", "M6 9l6 6 6-6") }
    val Undo by lazy { line("Undo", "M8 5L4 9l4 4M4 9h10a6 6 0 0 1 0 12h-3") }
    val Plus by lazy { line("Plus", "M12 5v14M5 12h14", stroke = 2.2f) }
    val Power by lazy { line("Power", "M12 4v8M7 6.8a7.5 7.5 0 1 0 10 0") }
    val Trash by lazy { line("Trash", "M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13") }
    val More by lazy { line("More", "M12 5h.01M12 12h.01M12 19h.01", stroke = 3f) }

    private val peak by lazy { filter("Peak", "M2 12h4c4 0 4-10 7-10s3 10 7 10h4") }
    private val lowShelf by lazy { filter("LowShelf", "M2 3h6c5 0 5 8 10 8h6") }
    private val highShelf by lazy { filter("HighShelf", "M2 11h6c5 0 5-8 10-8h6") }
    private val highPass by lazy { filter("HighPass", "M3 13C6 5 8 3 12 3h12") }
    private val lowPass by lazy { filter("LowPass", "M2 3h12c4 0 6 2 9 10") }

    /** The curve shape that stands for a filter type. */
    fun of(type: EqFilterType): ImageVector = when (type) {
        EqFilterType.PEAK -> peak
        EqFilterType.LOW_SHELF -> lowShelf
        EqFilterType.HIGH_SHELF -> highShelf
        EqFilterType.HIGH_PASS -> highPass
        EqFilterType.LOW_PASS -> lowPass
    }

    private fun line(name: String, pathData: String, stroke: Float = 2f): ImageVector =
        build(name, pathData, stroke, 24f, 24f)

    private fun filter(name: String, pathData: String): ImageVector = build(name, pathData, 1.8f, 26f, 14f)

    private fun build(name: String, pathData: String, stroke: Float, width: Float, height: Float): ImageVector =
        ImageVector.Builder(
            name = "Equalizer.$name",
            defaultWidth = width.dp,
            defaultHeight = height.dp,
            viewportWidth = width,
            viewportHeight = height,
        ).addPath(
            pathData = addPathNodes(pathData),
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = stroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
