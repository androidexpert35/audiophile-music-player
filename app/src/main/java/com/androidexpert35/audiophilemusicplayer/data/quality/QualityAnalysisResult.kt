package com.androidexpert35.audiophilemusicplayer.data.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram

/**
 * What a finished analysis measured: the features the classifier decides on and the picture of the
 * spectrum.
 *
 * @property features Measured spectral, bit-depth and dynamic-range features.
 * @property mirrorCoherence Phase agreement across the high-frequency subband edge, 0..1.
 * @property spectrogram Final spectrogram, owned by this result (never native memory).
 */
class QualityAnalysisResult(
    val features: SpectralFeatures,
    val spectrogram: Spectrogram,
    val mirrorCoherence: Float = 0f
)
