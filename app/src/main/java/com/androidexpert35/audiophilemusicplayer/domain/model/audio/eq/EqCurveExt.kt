package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/**
 * Makes a curve that came from outside the editor (storage, file) safe to edit and process.
 *
 * Drops bands with non-finite values, clamps the rest to [EqLimits], keeps the first
 * [EqLimits.MAX_BANDS] and renumbers the bands if their ids are not unique.
 *
 * @return An equivalent curve that respects every limit.
 */
fun EqCurve.sanitized(): EqCurve {
    val valid = bands
        .filter { it.frequencyHz.isFinite() && it.gainDb.isFinite() && it.q.isFinite() }
        .take(EqLimits.MAX_BANDS)
        .map {
            it.copy(
                frequencyHz = it.frequencyHz.coerceIn(EqLimits.FREQUENCY_HZ),
                gainDb = it.gainDb.coerceIn(EqLimits.GAIN_DB),
                q = it.q.coerceIn(EqLimits.Q),
            )
        }
    val hasUniqueIds = valid.distinctBy { it.id }.size == valid.size
    return EqCurve(
        bands = if (hasUniqueIds) valid else valid.mapIndexed { index, band -> band.copy(id = index + 1) },
        preamp = when (val current = preamp) {
            EqPreamp.Auto -> EqPreamp.Auto
            is EqPreamp.Manual ->
                if (current.db.isFinite()) EqPreamp.Manual(current.db.coerceIn(EqLimits.PREAMP_DB)) else EqPreamp.Auto
        },
    )
}

/**
 * Tells whether two curves hold the same settings, whatever ids their bands were given.
 *
 * @param other The curve to compare with.
 * @return True when switching between the two would change nothing.
 */
fun EqCurve.hasSameSettingsAs(other: EqCurve): Boolean =
    preamp == other.preamp && bands.map { it.copy(id = 0) } == other.bands.map { it.copy(id = 0) }

/**
 * Tells whether a band contributes to the sound at a given sample rate.
 *
 * @param sampleRateHz Rate at which the audio is processed.
 * @return False when the band is switched off or sits too close to Nyquist to keep its shape.
 */
fun EqBand.isAudibleAt(sampleRateHz: Int): Boolean =
    isEnabled && frequencyHz < EqLimits.MAX_RATE_FRACTION * sampleRateHz

/**
 * Resolves the level change that keeps the curve from clipping, or the one the listener has fixed.
 *
 * @param sampleRateHz Rate at which the audio is processed.
 * @return Gain in decibels.
 */
fun EqCurve.preampDb(sampleRateHz: Int): Double = when (val preamp = preamp) {
    EqPreamp.Auto -> EqResponse.autoPreampDb(bands, sampleRateHz)
    is EqPreamp.Manual -> preamp.db.toDouble()
}
