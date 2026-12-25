package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/**
 * The filter shapes a listener can choose for one equalizer band.
 *
 * @property usesGain Whether the band's gain has any effect; pass filters only cut beyond their corner.
 */
enum class EqFilterType(val usesGain: Boolean) {
    /** Bell centred on the band frequency. */
    PEAK(usesGain = true),

    /** Raises or lowers everything below the band frequency. */
    LOW_SHELF(usesGain = true),

    /** Raises or lowers everything above the band frequency. */
    HIGH_SHELF(usesGain = true),

    /** Removes content below the band frequency, 12 dB per octave. */
    HIGH_PASS(usesGain = false),

    /** Removes content above the band frequency, 12 dB per octave. */
    LOW_PASS(usesGain = false),
}
