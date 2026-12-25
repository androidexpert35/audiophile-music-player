package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/** Reads the ParametricEQ text format written by AutoEq, REW and Equalizer APO. */
object ParametricEqParser {
    /** Real files are about 1 KB; anything larger was picked by mistake. */
    const val MAX_TEXT_LENGTH = 64 * 1024

    /** Butterworth sharpness, the format's own default when a filter has no Q. */
    private const val DEFAULT_Q = 0.7071f

    private const val NUMBER = """([+-]?(?:\d+(?:\.\d+)?|\.\d+))"""
    private val filterLine =
        Regex("""^\s*Filter\s*\d*\s*:\s*(ON|OFF)\s+(\w+)\s+Fc\s+$NUMBER\s*Hz\b(.*)$""", RegexOption.IGNORE_CASE)
    private val gainField = Regex("""\bGain\s+$NUMBER\s*dB""", RegexOption.IGNORE_CASE)
    private val qField = Regex("""\bQ\s+$NUMBER""", RegexOption.IGNORE_CASE)
    private val preampLine = Regex("""^\s*Preamp\s*:\s*$NUMBER\s*dB""", RegexOption.IGNORE_CASE)

    /**
     * Turns the text of an equalizer file into a curve.
     *
     * @param text Whole content of the file; unknown lines are ignored.
     * @return The curve, or why it cannot be loaded.
     */
    fun parse(text: String): EqParseResult {
        if (text.length > MAX_TEXT_LENGTH) return EqParseResult.NoBands
        val lines = text.removePrefix("\uFEFF").lines()
        val bands = lines.mapNotNull(::parseFilter).mapIndexed { index, band -> band.copy(id = index + 1) }
        val preampDb = lines.firstNotNullOfOrNull { preampLine.find(it) }?.groupValues?.get(1)?.toFloatOrNull()
        return when {
            bands.isEmpty() -> EqParseResult.NoBands
            bands.size > EqLimits.MAX_BANDS -> EqParseResult.TooManyBands(bands.size)
            else -> EqParseResult.Success(
                EqCurve(bands, preampDb?.let(EqPreamp::Manual) ?: EqPreamp.Auto).sanitized(),
            )
        }
    }

    private fun parseFilter(line: String): EqBand? {
        val (state, typeCode, frequency, rest) = filterLine.find(line)?.destructured ?: return null
        val type = when (typeCode.uppercase()) {
            "PK", "PEQ" -> EqFilterType.PEAK
            "LSC", "LS" -> EqFilterType.LOW_SHELF
            "HSC", "HS" -> EqFilterType.HIGH_SHELF
            "HP", "HPQ" -> EqFilterType.HIGH_PASS
            "LP", "LPQ" -> EqFilterType.LOW_PASS
            else -> return null
        }
        return EqBand(
            id = 0,
            type = type,
            frequencyHz = frequency.toFloatOrNull()?.takeIf(Float::isFinite) ?: return null,
            gainDb = gainField.find(rest)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f,
            q = qField.find(rest)?.groupValues?.get(1)?.toFloatOrNull() ?: DEFAULT_Q,
            isEnabled = state.equals("ON", ignoreCase = true),
        )
    }
}
