package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/**
 * Everything that defines how the equalizer sounds.
 *
 * @property bands Filters in creation order, at most [EqLimits.MAX_BANDS].
 * @property preamp Level applied together with the filters.
 */
data class EqCurve(
    val bands: List<EqBand>,
    val preamp: EqPreamp = EqPreamp.Auto,
) {
    companion object {
        /** The curve that leaves the sound as it is. */
        val FLAT = EqCurve(bands = emptyList())
    }
}
