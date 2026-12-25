package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

/** Whether the equalizer can act on what is playing now. */
enum class EqAvailability {
    AVAILABLE,

    /** DSD goes straight to the DAC: the screen is locked, whatever the switch says. */
    DSD_TRANSPORT,

    /** The DAC refused the equalized format; the curve can still be edited. */
    UNSUPPORTED_BY_DAC,
}
