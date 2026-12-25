package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class EqScreenHelpersTest {

    private fun peak(id: Int, hz: Float, gain: Float = 0f, type: EqFilterType = EqFilterType.PEAK) =
        EqBand(id, type, hz, gain, 1f)

    private val canvas = listOf(peak(1, 70f, 4f), peak(2, 230f, -2.5f), peak(3, 1_400f, 1.5f), peak(4, 4_200f, -3.5f), peak(5, 9_500f, 2.5f))

    @Test
    fun `given the canvas curve when plus is tapped three times then it lands on 567, 127 and 2425 Hz`() {
        var bands = canvas
        val added = List(3) {
            val hz = EqBandPlacement.widestGapHz(bands)
            bands = bands + EqBandPlacement.newPeak(bands, hz, 0f)
            hz
        }
        assertEquals(listOf(567f, 127f, 2_425f), added)
        assertEquals(bands.size, bands.map { it.id }.distinct().size)
    }

    @Test
    fun `given a point dragged past its neighbour then numbers swap and ids stay`() {
        val before = listOf(peak(7, 100f), peak(3, 200f))
        assertEquals(mapOf(7 to 1, 3 to 2), EqBandNumbering.numbers(before))
        val after = listOf(peak(7, 300f), peak(3, 200f))
        assertEquals(mapOf(3 to 1, 7 to 2), EqBandNumbering.numbers(after))
    }

    @Test
    fun `given the graph mapping then values survive a round trip and stay in range`() {
        assertEquals(57.8f, EqGraphGeometry.x(50f), 0.1f)
        assertEquals(1_000f, EqGraphGeometry.frequencyAt(EqGraphGeometry.x(1_000f)), 0.5f)
        assertEquals(133f, EqGraphGeometry.y(0f), 0f)
        assertEquals(6f, EqGraphGeometry.gainAt(EqGraphGeometry.y(6f)), 0.001f)
        assertEquals(20f, EqGraphGeometry.frequencyAt(-100f), 0f)
        assertEquals(20_000f, EqGraphGeometry.frequencyAt(1_000f), 0f)
        assertEquals(-12f, EqGraphGeometry.gainAt(1_000f), 0f)
    }

    @Test
    fun `given a touch then only a point within 30 dp is grabbed and the selected one wins ties`() {
        val bands = listOf(peak(1, 1_000f), peak(2, 1_000f))
        val x = EqGraphGeometry.x(1_000f)
        assertEquals(2, EqGraphGeometry.hitTest(bands, 2, x, 133f))
        assertEquals(1, EqGraphGeometry.hitTest(bands, 1, x, 133f))
        assertEquals(1, EqGraphGeometry.hitTest(bands.take(1), null, x + 29f, 133f))
        assertNull(EqGraphGeometry.hitTest(bands, 1, x + 31f, 133f))
    }

    @Test
    fun `given a pass filter then its point sits on 0 dB`() {
        assertEquals(133f, EqGraphGeometry.pointY(peak(1, 80f, 9f, EqFilterType.HIGH_PASS)), 0f)
    }

    @Test
    fun `given typed text then comma, dot and k are read and junk is refused`() {
        assertEquals(null, EqValueText.parse("9".repeat(40)))
        assertEquals(1_500f, EqValueText.parse("1,5k"))
        assertEquals(1_500f, EqValueText.parse("1.5 K"))
        assertEquals(-2.5f, EqValueText.parse("−2,5"))
        assertEquals(3f, EqValueText.parse("+3"))
        assertEquals(0.7f, EqValueText.parse(",7"))
        listOf("", "k", "abc", "1,2,3", "NaN", "Infinity", "1e3", "2f", "—").forEach {
            assertNull(it, EqValueText.parse(it))
        }
    }

    @Test
    fun `given a locale then values use its separator and can be typed back`() {
        assertEquals("−2,8", EqValueText.signedDb(-2.8, Locale.ITALY))
        assertEquals("+1.5", EqValueText.signedDb(1.5, Locale.US))
        assertEquals("0,0", EqValueText.signedDb(-0.01, Locale.ITALY))
        assertEquals("230", EqValueText.shortFrequency(230f, Locale.ITALY))
        assertEquals("1,4k", EqValueText.shortFrequency(1_400f, Locale.ITALY))
        assertEquals("1k", EqValueText.shortFrequency(1_000f, Locale.ITALY))
        assertEquals("10k", EqValueText.shortFrequency(10_000f, Locale.US))
        assertEquals("9.5k", EqValueText.shortFrequency(9_500f, Locale.US))
        assertEquals(-2.8f, EqValueText.parse(EqValueText.signedDb(-2.8, Locale.ITALY)))
    }

    @Test
    fun `given the sliders then frequency and Q are logarithmic`() {
        assertEquals(20f, EqSliderMapping.frequencyAt(0f), 0f)
        assertEquals(20_000f, EqSliderMapping.frequencyAt(1f), 0f)
        assertEquals(632f, EqSliderMapping.frequencyAt(0.5f), 0f)
        assertEquals(1f, EqSliderMapping.qAt(0.5f), 0.001f)
        assertEquals(0.25f, EqSliderMapping.frequencyPosition(EqSliderMapping.frequencyAt(0.25f)), 0.01f)
    }

    @Test
    fun `given a gesture then it is one undo step and the history keeps forty`() {
        val history = EqUndoHistory()
        fun step(id: Int) = EqUndoStep(EqCurve.FLAT, null, id)
        history.recordGesture(step(1))
        history.recordGesture(step(2))
        assertEquals(1, history.undo()?.selectedBandId)
        assertFalse(history.canUndo)
        repeat(45) { history.record(step(it)) }
        var count = 0
        var oldest: Int? = null
        while (history.canUndo) {
            oldest = history.undo()?.selectedBandId
            count++
        }
        assertEquals(40, count)
        assertEquals(5, oldest)
        history.recordGesture(step(9))
        history.endGesture()
        history.recordGesture(step(10))
        assertEquals(10, history.undo()?.selectedBandId)
        assertTrue(history.canUndo)
    }

    @Test
    fun `given taken names then an import gets the next free number`() {
        assertEquals("Curve", EqPresetNaming.unused("Curve", listOf("Mine")))
        assertEquals("Curve 3", EqPresetNaming.unused("Curve", listOf("curve", "Curve 2")))
    }
}
