package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

/**
 * Chart shown in the quality sheet. The listener picks one view of the same analysis, and the
 * choice survives closing and reopening the sheet for the lifetime of the screen.
 */
enum class QualityTab {
    /** Time on the horizontal axis, frequency on the vertical one. */
    SPECTROGRAM,

    /** Level against frequency, averaged over the whole track. */
    AVERAGE
}
