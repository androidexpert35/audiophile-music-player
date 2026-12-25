package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

import java.util.Locale

/** Reads the ParametricEQ text format written by AutoEq, REW and Equalizer APO. */
object ParametricEqParser {
    /** Real files are about 1 KB; anything larger was picked by mistake. */
    const val MAX_TEXT_LENGTH = 64 * 1024

    /** Butterworth sharpness, the format's own default when a filter has no Q. */
    private const val DEFAULT_Q = 0.7071f

    // The lookahead refuses "2,5" as a whole: reading it as 2 would load a different curve.
    private const val NUMBER = """([+-]?(?:\d+(?:\.\d+)?|\.\d+))(?![\d.,])"""
    private val filterLine =
        Regex("""^\s*Filter\s*(?:\d+\s*)?:\s*(ON|OFF)\s+(\w+)(.*)$""", RegexOption.IGNORE_CASE)
    private val preampLine = Regex("""^\s*Preamp\s*:(.*)$""", RegexOption.IGNORE_CASE)
    private val frequencyField = Field("Fc", "Hz")
    private val gainField = Field("Gain", "dB")
    private val qField = Field("Q", "")
    private val preampValue = Regex("""^\s*$NUMBER\s*dB""", RegexOption.IGNORE_CASE)

    /**
     * Turns the text of an equalizer file into a curve.
     *
     * Lines that are not filters are ignored, but a filter or preamp whose numbers cannot be read
     * makes the whole text unusable: leaving it out would silently change the sound.
     *
     * @param text Whole content of the file.
     * @return The curve, or why it cannot be loaded.
     */
    fun parse(text: String): EqParseResult {
        if (text.length > MAX_TEXT_LENGTH) return EqParseResult.NoBands
        val bands = mutableListOf<EqBand>()
        var preamp: EqPreamp = EqPreamp.Auto
        for (line in text.removePrefix("\uFEFF").lineSequence()) {
            val filter = filterLine.find(line)
            val type = filter?.let { typeOf(it.groupValues[2]) }
            if (filter != null && type != null) {
                val isEnabled = filter.groupValues[1].equals("ON", ignoreCase = true)
                bands += parseBand(bands.size + 1, type, isEnabled, filter.groupValues[3])
                    ?: return EqParseResult.NoBands
            } else if (preamp == EqPreamp.Auto) {
                val value = preampLine.find(line)?.groupValues?.get(1) ?: continue
                preamp = preampValue.find(value).number()?.let(EqPreamp::Manual) ?: return EqParseResult.NoBands
            }
        }
        return when {
            bands.isEmpty() -> EqParseResult.NoBands
            bands.size > EqLimits.MAX_BANDS -> EqParseResult.TooManyBands(bands.size)
            else -> EqParseResult.Success(EqCurve(bands, preamp).sanitized())
        }
    }

    private fun typeOf(code: String): EqFilterType? = when (code.uppercase(Locale.ROOT)) {
        "PK", "PEQ" -> EqFilterType.PEAK
        "LSC", "LS" -> EqFilterType.LOW_SHELF
        "HSC", "HS" -> EqFilterType.HIGH_SHELF
        "HP", "HPQ" -> EqFilterType.HIGH_PASS
        "LP", "LPQ" -> EqFilterType.LOW_PASS
        else -> null
    }

    /** Reads the values of one filter, or null when a value that is there cannot be read. */
    private fun parseBand(id: Int, type: EqFilterType, isEnabled: Boolean, values: String): EqBand? {
        return EqBand(
            id = id,
            type = type,
            frequencyHz = frequencyField.read(values, default = null) ?: return null,
            gainDb = gainField.read(values, default = 0f) ?: return null,
            q = qField.read(values, default = DEFAULT_Q) ?: return null,
            isEnabled = isEnabled,
        )
    }

    private fun MatchResult?.number(): Float? =
        this?.groupValues?.get(1)?.toFloatOrNull()?.takeIf(Float::isFinite)

    /** A named value of a filter line, such as "Gain 2.5 dB". */
    private class Field(name: String, unit: String) {
        private val label = Regex("""\b$name\s""", RegexOption.IGNORE_CASE)
        private val value = Regex("""\b$name\s+$NUMBER\s*$unit""", RegexOption.IGNORE_CASE)

        /** Returns [default] only when the field is absent, and null when it is there but unreadable. */
        fun read(text: String, default: Float?): Float? =
            if (label.containsMatchIn(text)) value.find(text).number() else default
    }
}
