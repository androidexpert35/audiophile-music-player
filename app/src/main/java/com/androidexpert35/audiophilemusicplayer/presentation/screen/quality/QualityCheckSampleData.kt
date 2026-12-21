package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.LossySourceGuess
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidence
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityTone
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * Illustrative tracks, reports and spectrograms that feed the previews and the Compose tests of
 * the quality sheet, so every state renders without a window, a database or an analysis.
 */
internal object QualityCheckSampleData {

    /** A 24-bit / 96 kHz FLAC. */
    fun track(): Track = Track(
        id = 7L, title = "Copper Rain", artistName = "Aria Lenz", albumTitle = "Night Sessions", albumId = 3L,
        durationMs = 215_000L, uri = "content://sample/7", trackNumber = 1, discNumber = 1,
        audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true),
        fileSizeBytes = 60_000_000L, dateAdded = 0L
    )

    /** Four album tracks: three FLAC and one DSD (not verifiable). */
    fun albumTracks(): List<Track> = listOf(
        track().copy(id = 1L, title = "Copper Rain", trackNumber = 1),
        track().copy(id = 2L, title = "Glass Harbour", trackNumber = 2),
        track().copy(id = 3L, title = "Slow Tide", trackNumber = 3),
        track().copy(
            id = 4L, title = "Night Ferry", trackNumber = 4,
            audioFormat = AudioFormat(2_822_400, 1, 2, AudioCodec.DSD_64, true)
        )
    )

    private fun features(rate: Int, bits: Int, effective: Int, bandwidth: Int, steep: Float = 6f, holes: Float = 0f) =
        SpectralFeatures(
            sampleRateHz = rate, channels = 2, declaredBits = bits, effectiveBits = effective, durationSec = 215f,
            bandwidthHz = bandwidth, cutoffSteepnessDb = steep, holeRatio = holes, ultrasonicEnergyDb = -90f,
            noiseFloorDb = -110f, dynamicRange = 11, clippedSamples = 0L, analysedFrames = 4_000L, meanLevelDb = -18f
        )

    /** A report of [verdict] with evidence of every tone. */
    fun report(verdict: QualityVerdict): QualityReport = when (verdict) {
        QualityVerdict.AUTHENTIC -> QualityReport(
            7L, verdict, .92f, null, features(96_000, 24, 24, 40_200),
            listOf(
                QualityEvidence(QualityEvidenceCode.CONTENT_ABOVE_22K, QualityTone.OK),
                QualityEvidence(QualityEvidenceCode.NO_SHARP_CUTOFF, QualityTone.OK),
                QualityEvidence(QualityEvidenceCode.FULL_BIT_DEPTH, QualityTone.OK, bits = 24),
                QualityEvidence(QualityEvidenceCode.LOW_ULTRASONIC_ENERGY, QualityTone.NEUTRAL, hz = 40_000)
            ),
            1_766_300_000_000L, 1
        )
        QualityVerdict.CD_SOURCE -> QualityReport(
            7L, verdict, .78f, null, features(96_000, 24, 16, 21_800, steep = 38f),
            listOf(
                QualityEvidence(QualityEvidenceCode.NO_CONTENT_ABOVE_22K, QualityTone.WARN),
                QualityEvidence(QualityEvidenceCode.STEEP_ANTI_ALIAS, QualityTone.WARN, hz = 21_800),
                QualityEvidence(QualityEvidenceCode.PADDED_LOW_BITS, QualityTone.WARN, bits = 16)
            ),
            1_766_300_000_000L, 1
        )
        QualityVerdict.LIKELY_LOSSY -> QualityReport(
            7L, verdict, .66f, LossySourceGuess.MP3_128, features(44_100, 16, 16, 16_000, steep = 45f, holes = .4f),
            listOf(
                QualityEvidence(QualityEvidenceCode.SHARP_CUTOFF, QualityTone.BAD, hz = 16_000),
                QualityEvidence(QualityEvidenceCode.SPECTRAL_HOLES, QualityTone.BAD, hz = 16_000),
                QualityEvidence(QualityEvidenceCode.BIT_DEPTH_UNINFORMATIVE, QualityTone.NEUTRAL, bits = 16)
            ),
            1_766_300_000_000L, 1
        )
        QualityVerdict.INCONCLUSIVE -> QualityReport(
            7L, verdict, .35f, null, features(44_100, 16, 16, 12_000, steep = 8f),
            listOf(
                QualityEvidence(QualityEvidenceCode.GENTLE_ROLLOFF, QualityTone.NEUTRAL, hz = 12_000),
                QualityEvidence(QualityEvidenceCode.NO_ENCODER_HOLES, QualityTone.OK),
                QualityEvidence(QualityEvidenceCode.QUIET_TRACK, QualityTone.NEUTRAL)
            ),
            1_766_300_000_000L, 1
        )
    }

    /**
     * A synthetic spectrogram: level falls from -20 dB at the bottom to a floor, and drops to
     * silence above [cutoffFraction] of the axis. Only the first [filledColumns] columns carry data.
     */
    fun spectrogram(cutoffFraction: Float = .83f, filledColumns: Int = Spectrogram.COLUMNS, nyquistHz: Int = 48_000): Spectrogram {
        val rows = Spectrogram.ROWS
        val columns = Spectrogram.COLUMNS
        val cells = ByteArray(columns * rows)
        for (x in 0 until filledColumns) {
            for (y in 0 until rows) {
                val f = y.toFloat() / rows
                val level = if (f > cutoffFraction) 5f else 225f - 150f * f
                cells[x * rows + y] = level.toInt().coerceIn(0, 255).toByte()
            }
        }
        val average = ByteArray(Spectrogram.AVERAGE_POINTS) {
            val f = it.toFloat() / Spectrogram.AVERAGE_POINTS
            (if (f > cutoffFraction) 8f else 215f - 140f * f).toInt().coerceIn(0, 255).toByte()
        }
        return Spectrogram(cells = cells, average = average, nyquistHz = nyquistHz, durationMs = 215_000L)
    }
}
