package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ParametricEqParserTest {

    private fun success(text: String): EqCurve = (ParametricEqParser.parse(text) as EqParseResult.Success).curve

    @Test
    fun `given an AutoEq file with BOM and CRLF when parsed then bands and preamp are read`() {
        val curve = success(
            "\uFEFFPreamp: -5.2 dB\r\n" +
                "Filter 1: ON LSC Fc 105 Hz Gain 5.0 dB Q 0.70\r\n" +
                "Filter 2: OFF PK Fc 180 Hz Gain -2.4 dB Q 0.80\r\n" +
                "Filter 3: ON HSC Fc 10000 Hz Gain 2 dB Q 0.70\r\n",
        )
        assertEquals(EqPreamp.Manual(-5.2f), curve.preamp)
        assertEquals(
            listOf(
                EqBand(1, EqFilterType.LOW_SHELF, 105f, 5f, 0.7f),
                EqBand(2, EqFilterType.PEAK, 180f, -2.4f, 0.8f, isEnabled = false),
                EqBand(3, EqFilterType.HIGH_SHELF, 10_000f, 2f, 0.7f),
            ),
            curve.bands,
        )
    }

    @Test
    fun `given every type alias in any case and spacing when parsed then types are recognised`() {
        val types = listOf("pk", "PEQ", "ls", "LSC", "hs", "HSC", "HP", "hpq").joinToString("\n") { "filter:\tON  $it   Fc 1000Hz" }
        assertEquals(
            listOf(
                EqFilterType.PEAK, EqFilterType.PEAK, EqFilterType.LOW_SHELF, EqFilterType.LOW_SHELF,
                EqFilterType.HIGH_SHELF, EqFilterType.HIGH_SHELF, EqFilterType.HIGH_PASS, EqFilterType.HIGH_PASS,
            ),
            success(types).bands.map { it.type },
        )
        assertEquals(EqFilterType.LOW_PASS, success("Filter 1: ON LPQ Fc 900 Hz Q 1").bands.single().type)
    }

    @Test
    fun `given no Q and no preamp when parsed then Butterworth and auto preamp are used`() {
        val curve = success("Filter 1: ON HP Fc 30.5 Hz")
        assertEquals(EqBand(1, EqFilterType.HIGH_PASS, 30.5f, 0f, 0.7071f), curve.bands.single())
        assertEquals(EqPreamp.Auto, curve.preamp)
    }

    @Test
    fun `given out of range values when parsed then they are clamped`() {
        val curve = success("Preamp: -40 dB\nFilter 1: ON PK Fc 5 Hz Gain +30 dB Q 99")
        assertEquals(EqBand(1, EqFilterType.PEAK, 20f, 12f, 10f), curve.bands.single())
        assertEquals(EqPreamp.Manual(-18f), curve.preamp)
    }

    @Test
    fun `given ten filters when parsed then the count is reported and nothing is cut`() {
        val text = (1..10).joinToString("\n") { "Filter $it: ON PK Fc ${it * 100} Hz Gain 1 dB Q 1" }
        assertEquals(EqParseResult.TooManyBands(10), ParametricEqParser.parse(text))
    }

    @Test
    fun `given junk when parsed then no bands are reported`() {
        listOf(
            "", "Preamp: -3 dB", "Filter 1: ON None", "Filter 2: ON XX Fc 100 Hz Gain 1 dB Q 1", "<html></html>",
            "Filter 1: ON PK Fc " + "9".repeat(ParametricEqParser.MAX_TEXT_LENGTH - 100),
            "Filter 1: ON PK Fc 100 Hz\n" + " ".repeat(ParametricEqParser.MAX_TEXT_LENGTH),
        ).forEach { assertEquals(EqParseResult.NoBands, ParametricEqParser.parse(it)) }
    }

    @Test
    fun `given a number that cannot be read whole when parsed then the file is refused`() {
        val good = "Filter 1: ON PK Fc 100 Hz Gain 1 dB Q 1\n"
        listOf(
            "Filter 2: ON PK Fc 100 Hz Gain 2,5 dB Q 0.7", "Filter 2: ON PK Fc 100 Hz Gain 2.5 dB Q 0,7",
            "Filter 2: ON PK Fc 1,000 Hz Gain 2.5 dB Q 0.7", "Filter 2: ON PK Gain 2.5 dB Q 0.7", "Preamp: -5,2 dB",
        ).forEach { assertEquals(it, EqParseResult.NoBands, ParametricEqParser.parse(good + it)) }
    }

    @Test(timeout = 2_000)
    fun `given hostile text just under the size limit when parsed then it stays fast`() {
        listOf(" ", "1", "Q ", "Fc ", "Gain ").forEach { filler ->
            listOf("Filter", "Filter 1: ON PK Fc 1", "Filter 1: ON PK Fc 100 Hz Gain ", "Preamp:").forEach { start ->
                ParametricEqParser.parse(start + filler.repeat((ParametricEqParser.MAX_TEXT_LENGTH - 40) / filler.length))
            }
        }
    }

    @Test
    fun `given a comma locale when parsed then the decimal point keeps its meaning`() {
        val previous = Locale.getDefault()
        try {
            listOf(Locale.ITALY, Locale.forLanguageTag("tr")).forEach {
                Locale.setDefault(it)
                assertEquals(0.75f, success("Filter 1: ON pk fc 100 hz gain 1.5 db q 0.75").bands.single().q, 0f)
            }
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `given a dirty curve when sanitized then it respects every limit`() {
        val bands = List(10) { EqBand(1, EqFilterType.PEAK, 100f, 1f, 1f) } + EqBand(2, EqFilterType.PEAK, 1f, 1f, 1f)
        val curve = EqCurve(listOf(bands[0].copy(gainDb = Float.NaN)) + bands, EqPreamp.Manual(Float.NaN)).sanitized()
        assertEquals((1..8).toList(), curve.bands.map { it.id })
        assertEquals(EqPreamp.Auto, curve.preamp)
        assertTrue(curve.hasSameSettingsAs(curve.copy(bands = curve.bands.map { it.copy(id = it.id + 10) })))
    }
}
