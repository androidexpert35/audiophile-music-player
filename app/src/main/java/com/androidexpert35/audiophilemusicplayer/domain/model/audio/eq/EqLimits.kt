package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/** The ranges within which a curve may be edited, stored, imported and processed. */
object EqLimits {
    /** Most bands a curve can hold: all of them stay visible at once on a phone. */
    const val MAX_BANDS = 8

    /** Audible range covered by the graph and the sliders. */
    val FREQUENCY_HZ = 20f..20_000f

    /** Boost and cut range of one band. */
    val GAIN_DB = -12f..12f

    /** From very wide to very narrow filters. */
    val Q = 0.1f..10f

    /** Range of a manual preamp. */
    val PREAMP_DB = -18f..6f

    /**
     * Share of the sample rate from which a band is left out: the bilinear transform squeezes
     * everything at Nyquist, so a filter placed there no longer has its nominal shape.
     */
    const val MAX_RATE_FRACTION = 0.49
}
