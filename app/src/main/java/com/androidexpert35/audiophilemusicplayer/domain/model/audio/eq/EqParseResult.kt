package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/** What reading a ParametricEQ text gave, in terms the import screen can explain. */
sealed interface EqParseResult {

    /**
     * The text describes a curve the app can load.
     *
     * @property curve The curve, already within [EqLimits].
     */
    data class Success(val curve: EqCurve) : EqParseResult

    /**
     * The text holds more bands than the app can edit; nothing is cut silently.
     *
     * @property count Number of bands found.
     */
    data class TooManyBands(val count: Int) : EqParseResult

    /** No band was recognised, or the text is too large to be an equalizer file. */
    data object NoBands : EqParseResult
}
