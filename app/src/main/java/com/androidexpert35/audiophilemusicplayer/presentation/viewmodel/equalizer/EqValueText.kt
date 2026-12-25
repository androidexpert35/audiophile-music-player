package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * How equalizer values are written on screen and read back from the exact fields.
 *
 * Numbers use the listener's decimal separator and a real minus sign, and whatever is shown can
 * be typed back.
 */
object EqValueText {
    private val NUMBER = Regex("""^[+-]?(\d+([.]\d*)?|[.]\d+)\s*[k]?$""")
    private const val MINUS = '−'

    /**
     * Reads a typed value: comma or dot, and a `k` suffix for thousands ("1,5k").
     *
     * @param text What was typed.
     * @return The value, or null when the text is not a number.
     */
    fun parse(text: String): Float? {
        val normalized = text.trim().replace(MINUS, '-').replace(',', '.').lowercase(Locale.ROOT)
        if (!NUMBER.matches(normalized)) return null
        val factor = if (normalized.endsWith('k')) 1_000f else 1f
        return normalized.removeSuffix("k").trim().toFloatOrNull()?.times(factor)?.takeIf(Float::isFinite)
    }

    /** A number with a fixed count of decimals. */
    fun decimal(value: Double, digits: Int, locale: Locale): String =
        String.format(locale, "%.${digits}f", value).replace('-', MINUS)

    /** A level change in decibels, signed, with one decimal and never "-0,0". */
    fun signedDb(value: Double, locale: Locale): String {
        val rounded = if (abs(value) < 0.05) 0.0 else value
        val sign = if (rounded > 0) "+" else ""
        return sign + decimal(rounded, 1, locale)
    }

    /** Short frequency for buttons and the drag bubble: "230", "1,4k", "12k". */
    fun shortFrequency(frequencyHz: Float, locale: Locale): String {
        val hertz = frequencyHz.roundToInt()
        if (hertz < 1_000) return hertz.toString()
        val thousands = decimal(hertz / 1_000.0, if (hertz >= 10_000) 1 else 2, locale)
        return thousands.trimEnd('0').trimEnd { !it.isDigit() } + "k"
    }
}
