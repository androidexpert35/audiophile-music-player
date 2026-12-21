package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram

/**
 * The colour ramp of the spectrogram and its legend: level in dBFS to colour, linear between
 * stops, ground below -120 dB. It also paints the stored 8-bit matrix into an image once per
 * result, so the chart only scales a bitmap when it draws.
 */
internal object QualityColourScale {
    private const val FLOOR_DB = -120f
    private val stopsDb = floatArrayOf(-120f, -95f, -70f, -48f, -30f, -16f, 0f)
    private val stopColours = listOf(
        Color(0xFF090B10), Color(0xFF121E30), Color(0xFF164E60), Color(0xFF40BEB2),
        Color(0xFF6AE7D4), Color(0xFFF0C96C), Color(0xFFFAF6E8)
    )

    /** Legend stops as fractions 0..1 of the bar, matching the ramp. */
    val legendStops: Array<Pair<Float, Color>> =
        Array(stopsDb.size) { (stopsDb[it] - FLOOR_DB) / -FLOOR_DB to stopColours[it] }

    private val lut: IntArray = IntArray(256) { value -> colourAt(FLOOR_DB + value * -FLOOR_DB / 255f).toArgb() }

    private fun colourAt(db: Float): Color {
        if (db <= stopsDb.first()) return stopColours.first()
        for (i in 1 until stopsDb.size) {
            if (db <= stopsDb[i]) {
                val t = (db - stopsDb[i - 1]) / (stopsDb[i] - stopsDb[i - 1])
                return lerp(stopColours[i - 1], stopColours[i], t)
            }
        }
        return stopColours.last()
    }

    /**
     * Paints [spectrogram] (column-major, rows from 0 Hz up) into an image with 0 Hz at the
     * bottom. Cells that are not filled yet are 0, so they paint as ground.
     */
    fun toImage(spectrogram: Spectrogram): ImageBitmap {
        val columns = spectrogram.columns
        val rows = spectrogram.rows
        val pixels = IntArray(columns * rows) { lut[0] }
        if (spectrogram.cells.size >= columns * rows) {
            for (x in 0 until columns) {
                val base = x * rows
                for (y in 0 until rows) {
                    pixels[y * columns + x] = lut[spectrogram.cells[base + rows - 1 - y].toInt() and 0xFF]
                }
            }
        }
        return Bitmap.createBitmap(pixels, columns, rows, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}
