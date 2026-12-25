package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Where a frequency and a gain sit on the equalizer graph, and which point a finger means.
 *
 * Every value is in the design units of the 390 dp mockup (a 358 x 290 graph); the composable
 * scales them to the space it really gets.
 */
object EqGraphGeometry {
    const val WIDTH = 358f
    const val HEIGHT = 290f

    /** Left edge and width of the three decades from 20 Hz to 20 kHz. */
    const val X_START = 14f
    const val X_SPAN = 330f

    /** Height of the 0 dB line. */
    const val ZERO_Y = 133f
    const val UNITS_PER_DB = 8.6f

    /** A finger this close to a point, in dp, grabs it. */
    const val HIT_RADIUS = 30f

    /** Travel, in dp, before a touch becomes a drag. */
    const val DRAG_SLOP = 4f

    private const val MIN_Y = 3f
    private const val MAX_Y = 263f
    private const val SELECTED_ADVANTAGE = 4f
    private const val DECADES = 3f

    fun x(frequencyHz: Float): Float =
        X_START + X_SPAN * log10(frequencyHz / EqLimits.FREQUENCY_HZ.start) / DECADES

    fun frequencyAt(x: Float): Float =
        (EqLimits.FREQUENCY_HZ.start * 10f.pow(DECADES * (x - X_START) / X_SPAN))
            .coerceIn(EqLimits.FREQUENCY_HZ)

    /** Height of a gain, kept inside the plot so a tall boost never hides its point. */
    fun y(gainDb: Float): Float = (ZERO_Y - gainDb * UNITS_PER_DB).coerceIn(MIN_Y, MAX_Y)

    fun gainAt(y: Float): Float = ((ZERO_Y - y) / UNITS_PER_DB).coerceIn(EqLimits.GAIN_DB)

    /** Whether a band has a gain at all; pass filters stay on the 0 dB line. */
    fun hasGain(type: EqFilterType): Boolean =
        type != EqFilterType.HIGH_PASS && type != EqFilterType.LOW_PASS

    fun pointX(band: EqBand): Float = x(band.frequencyHz)

    fun pointY(band: EqBand): Float = y(if (hasGain(band.type)) band.gainDb else 0f)

    /**
     * Finds the point a touch grabs: the nearest one within [HIT_RADIUS].
     *
     * @param bands Bands of the curve.
     * @param selectedId The selected band, which wins against an equally near neighbour.
     * @param x Touch position in design units.
     * @param y Touch position in design units.
     * @return The band id, or null when the touch is on empty graph.
     */
    fun hitTest(bands: List<EqBand>, selectedId: Int?, x: Float, y: Float): Int? =
        bands.mapNotNull { band ->
            val distance = hypot(pointX(band) - x, pointY(band) - y)
            if (distance > HIT_RADIUS) {
                null
            } else {
                band.id to distance - if (band.id == selectedId) SELECTED_ADVANTAGE else 0f
            }
        }.minByOrNull { it.second }?.first

    /** Frequency and gain a dragged or newly added point gets, rounded to what the screen shows. */
    fun valuesAt(x: Float, y: Float): Pair<Float, Float> =
        frequencyAt(x).roundToInt().toFloat() to (gainAt(y) * 10f).roundToInt() / 10f
}
