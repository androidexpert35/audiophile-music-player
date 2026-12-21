package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

/**
 * One-shot effects emitted by [QualityCheckViewModel].
 */
sealed interface QualityCheckUiEffect {

    /** The analysis could not be queued; the sheet already shows the failure card. */
    data object QueueFailed : QualityCheckUiEffect
}
