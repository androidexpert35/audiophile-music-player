package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/** The starting points that ship with the app. Their names are UI strings, keyed by id. */
object EqFactoryPresets {
    /** No bands. */
    const val FLAT_ID = "factory_flat"

    /** Fuller low end. */
    const val EXTENDED_BASS_ID = "factory_extended_bass"

    /** Voices brought forward. */
    const val VOCAL_ID = "factory_vocal"

    /** Compensates for the ear's weaker bass and treble at low level. */
    const val LOW_VOLUME_ID = "factory_low_volume"

    /** Every factory preset in display order. */
    val ALL: List<EqPreset> = listOf(
        factory(FLAT_ID),
        factory(
            EXTENDED_BASS_ID,
            EqBand(1, EqFilterType.LOW_SHELF, 90f, 4.5f, 0.7f),
            EqBand(2, EqFilterType.PEAK, 220f, -1.5f, 1f),
            EqBand(3, EqFilterType.HIGH_SHELF, 9_000f, 1f, 0.7f),
        ),
        factory(
            VOCAL_ID,
            EqBand(1, EqFilterType.HIGH_PASS, 35f, 0f, 0.7f),
            EqBand(2, EqFilterType.PEAK, 250f, -2f, 1f),
            EqBand(3, EqFilterType.PEAK, 2_800f, 2.5f, 0.9f),
            EqBand(4, EqFilterType.HIGH_SHELF, 10_000f, 1f, 0.7f),
        ),
        factory(
            LOW_VOLUME_ID,
            EqBand(1, EqFilterType.LOW_SHELF, 100f, 5f, 0.7f),
            EqBand(2, EqFilterType.PEAK, 700f, -1f, 0.7f),
            EqBand(3, EqFilterType.HIGH_SHELF, 8_000f, 3f, 0.7f),
        ),
    )

    private fun factory(id: String, vararg bands: EqBand) =
        EqPreset(id = id, name = "", curve = EqCurve(bands.toList()), isFactory = true)
}
