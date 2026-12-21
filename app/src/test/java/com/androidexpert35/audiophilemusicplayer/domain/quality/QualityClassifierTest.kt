package com.androidexpert35.audiophilemusicplayer.domain.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.LossySourceGuess
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityAnalyzerVersion
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityClassifier
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidence
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.BIT_DEPTH_UNINFORMATIVE
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.CONTENT_ABOVE_22K
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.FULL_BIT_DEPTH
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.GENTLE_ROLLOFF
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.LOW_ULTRASONIC_ENERGY
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.NO_CONTENT_ABOVE_22K
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.NO_ENCODER_HOLES
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.NO_SHARP_CUTOFF
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.PADDED_LOW_BITS
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.QUIET_TRACK
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.SHARP_CUTOFF
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.SHORT_TRACK
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.SPECTRAL_HOLES
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode.STEEP_ANTI_ALIAS
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityTone
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityClassifierTest {

    private fun classify(
        features: SpectralFeatures,
        average: ByteArray? = null,
        coherence: Float = 0f
    ): QualityReport = QualityClassifier.classify(
        features = features,
        declared = qualityFormat(features.sampleRateHz, features.declaredBits),
        trackId = 7L,
        analyzedAtMs = 99L,
        averageSpectrum = average,
        mirrorCoherence = coherence
    )

    private fun QualityReport.codes(): List<QualityEvidenceCode> = evidence.map { it.code }

    // Rule 1

    @Test
    fun `short track is inconclusive`() {
        val report = classify(qualityFeatures(durationSec = 9.9f))
        assertEquals(QualityVerdict.INCONCLUSIVE, report.verdict)
        assertEquals(listOf(SHORT_TRACK), report.codes())
        assertEquals(0.40f, report.score, 1e-6f)
    }

    @Test
    fun `ten seconds is long enough`() {
        assertEquals(QualityVerdict.AUTHENTIC, classify(qualityFeatures(durationSec = 10f)).verdict)
    }

    @Test
    fun `quiet track is inconclusive and minus fifty is loud enough`() {
        assertEquals(listOf(QUIET_TRACK), classify(qualityFeatures(meanLevelDb = -50.1f)).codes())
        assertEquals(QualityVerdict.AUTHENTIC, classify(qualityFeatures(meanLevelDb = -50f)).verdict)
    }

    @Test
    fun `too little data wins over a lossy spectrum`() {
        val report = classify(qualityFeatures(durationSec = 5f, bandwidthHz = 16_000, steep = 40f, holes = 0.3f))
        assertEquals(QualityVerdict.INCONCLUSIVE, report.verdict)
        assertEquals(listOf(SHORT_TRACK), report.codes())
    }

    // Rule 2

    @Test
    fun `sharp cutoff with holes is likely lossy`() {
        val report = classify(qualityFeatures(bandwidthHz = 16_000, steep = 35f, holes = 0.3f))
        assertEquals(QualityVerdict.LIKELY_LOSSY, report.verdict)
        assertEquals(LossySourceGuess.MP3_128, report.sourceGuess)
        assertEquals(
            listOf(
                QualityEvidence(SHARP_CUTOFF, QualityTone.BAD, hz = 16_000),
                QualityEvidence(SPECTRAL_HOLES, QualityTone.BAD, hz = 16_000),
                QualityEvidence(BIT_DEPTH_UNINFORMATIVE, QualityTone.NEUTRAL)
            ),
            report.evidence
        )
        assertEquals(0.60f + 0.20f * 0.5f + 0.19f * 0.6f, report.score, 1e-4f)
    }

    @Test
    fun `sharp cutoff at the lossy edges without holes is likely lossy at the floor score`() {
        val report = classify(qualityFeatures(bandwidthHz = 19_500, steep = 25f, holes = 0f))
        assertEquals(QualityVerdict.LIKELY_LOSSY, report.verdict)
        assertEquals(LossySourceGuess.MP3_320_OR_AAC, report.sourceGuess)
        assertEquals(0.60f, report.score, 1e-6f)
        assertEquals(listOf(SHARP_CUTOFF, BIT_DEPTH_UNINFORMATIVE), report.codes())
    }

    @Test
    fun `just under the steepness threshold is not lossy`() {
        val report = classify(qualityFeatures(bandwidthHz = 16_000, steep = 24.9f, holes = 0.3f))
        assertEquals(QualityVerdict.INCONCLUSIVE, report.verdict)
        assertEquals(listOf(QualityEvidence(GENTLE_ROLLOFF, QualityTone.NEUTRAL, hz = 16_000)), report.evidence)
    }

    @Test
    fun `above nineteen and a half kilohertz a sharp cutoff needs holes`() {
        val noHoles = classify(qualityFeatures(bandwidthHz = 19_501, steep = 30f, holes = 0.14f))
        assertEquals(QualityVerdict.INCONCLUSIVE, noHoles.verdict)
        val holes = classify(qualityFeatures(bandwidthHz = 20_500, steep = 30f, holes = 0.15f))
        assertEquals(QualityVerdict.LIKELY_LOSSY, holes.verdict)
    }

    @Test
    fun `above twenty and a half kilohertz is never lossy`() {
        val report = classify(qualityFeatures(bandwidthHz = 20_501, steep = 40f, holes = 0.4f))
        assertEquals(QualityVerdict.AUTHENTIC, report.verdict)
    }

    @Test
    fun `source guess follows the cutoff`() {
        fun guess(bw: Int) = classify(qualityFeatures(bandwidthHz = bw, steep = 30f, holes = 0.3f)).sourceGuess
        assertEquals(LossySourceGuess.MP3_128, guess(16_500))
        assertEquals(LossySourceGuess.MP3_160, guess(16_501))
        assertEquals(LossySourceGuess.MP3_160, guess(17_500))
        assertEquals(LossySourceGuess.MP3_192_256, guess(19_200))
        assertEquals(LossySourceGuess.MP3_320_OR_AAC, guess(19_201))
    }

    @Test
    fun `lossy wins over cd source on a hi-res file`() {
        val report = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, bandwidthHz = 19_000, steep = 30f))
        assertEquals(QualityVerdict.LIKELY_LOSSY, report.verdict)
        assertTrue(BIT_DEPTH_UNINFORMATIVE !in report.codes())
    }

    // Rule 3

    @Test
    fun `hi-res rate with a cd band anti-alias edge is cd source`() {
        val report = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, bandwidthHz = 21_000, steep = 30f))
        assertEquals(QualityVerdict.CD_SOURCE, report.verdict)
        assertEquals(
            listOf(
                QualityEvidence(NO_CONTENT_ABOVE_22K, QualityTone.WARN),
                QualityEvidence(STEEP_ANTI_ALIAS, QualityTone.WARN, hz = 21_000)
            ),
            report.evidence
        )
        assertEquals(0.62f + 0.25f * 0.5f + 0.12f * 1f, report.score, 1e-4f)
        assertNull(report.sourceGuess)
    }

    @Test
    fun `cd band edges are inclusive`() {
        val edge = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, bandwidthHz = 22_500, steep = 20f))
        assertEquals(QualityVerdict.CD_SOURCE, edge.verdict)
        val above = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, bandwidthHz = 22_501, steep = 20f))
        assertEquals(QualityVerdict.AUTHENTIC, above.verdict)
        val soft = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, bandwidthHz = 22_000, steep = 19.9f))
        assertEquals(QualityVerdict.INCONCLUSIVE, soft.verdict)
    }

    @Test
    fun `padded low bits are cd source with a fixed high score`() {
        val report = classify(qualityFeatures(declaredBits = 24, effectiveBits = 16))
        assertEquals(QualityVerdict.CD_SOURCE, report.verdict)
        assertEquals(listOf(QualityEvidence(PADDED_LOW_BITS, QualityTone.WARN, bits = 8)), report.evidence)
        assertEquals(0.97f, report.score, 1e-6f)
    }

    @Test
    fun `both cd signs together keep the padded score`() {
        val report = classify(
            qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, effectiveBits = 16, bandwidthHz = 21_000, steep = 30f)
        )
        assertEquals(QualityVerdict.CD_SOURCE, report.verdict)
        assertEquals(listOf(NO_CONTENT_ABOVE_22K, STEEP_ANTI_ALIAS, PADDED_LOW_BITS), report.codes())
        assertEquals(0.97f, report.score, 1e-6f)
    }

    @Test
    fun `cd band edge on a cd rate file is not cd source`() {
        val report = classify(qualityFeatures(sampleRateHz = 48_000, declaredBits = 16, bandwidthHz = 21_000, steep = 22f))
        assertEquals(QualityVerdict.AUTHENTIC, report.verdict)
    }

    // Rule 4

    private fun cdSpectrum(bandwidth: Int, drop: Int = 6): ByteArray {
        val edge = bandwidth * Spectrogram.AVERAGE_POINTS / 22_050
        return ByteArray(Spectrogram.AVERAGE_POINTS) { if (it < edge) 130.toByte() else (130 - drop).toByte() }
    }

    @Test
    fun `clean CD roll-off earns medium confidence without the full bandwidth bonus`() {
        for ((bw, steep) in listOf(20_000 to 14f, 20_177 to 14.8f, 20_403 to 22.75f, 20_489 to 14.535f, 20_499 to 24.9f)) {
            val report = classify(qualityFeatures(bandwidthHz = bw, steep = steep), cdSpectrum(bw))
            assertEquals(QualityVerdict.AUTHENTIC, report.verdict)
            assertEquals(0.77f, report.score, 1e-6f)
            assertEquals(listOf(NO_SHARP_CUTOFF, NO_ENCODER_HOLES), report.codes())
        }
    }

    @Test
    fun `high bitrate encoder edge without holes is likely lossy`() {
        val features = qualityFeatures(bandwidthHz = 20_123, steep = 23.8f)
        val report = classify(features, cdSpectrum(20_123, 22), coherence = 0.97f)
        assertEquals(QualityVerdict.LIKELY_LOSSY, report.verdict)
        assertEquals(LossySourceGuess.MP3_320_OR_AAC, report.sourceGuess)
        assertEquals(listOf(SHARP_CUTOFF, QualityEvidenceCode.MIRRORED_BANDS, BIT_DEPTH_UNINFORMATIVE), report.codes())
        assertEquals(0.60f, report.score, 1e-6f)
        assertEquals(QualityVerdict.INCONCLUSIVE, classify(features, cdSpectrum(20_123, 16), 0.97f).verdict)
        assertEquals(QualityVerdict.INCONCLUSIVE, classify(features, null, 0.97f).verdict)
        assertEquals(QualityVerdict.INCONCLUSIVE, classify(features, ByteArray(10), 0.97f).verdict)
    }

    @Test
    fun `a filtered CD with the same cutoff needs independent phase evidence`() {
        val features = qualityFeatures(bandwidthHz = 20_155, steep = 34.6f)
        val spectrum = cdSpectrum(20_155, 45)
        assertEquals(QualityVerdict.INCONCLUSIVE, classify(features, spectrum).verdict)
        assertEquals(QualityVerdict.INCONCLUSIVE, classify(features, spectrum, 0.349f).verdict)
        assertEquals(QualityVerdict.LIKELY_LOSSY, classify(features, spectrum, 0.35f).verdict)
        for (excluded in listOf(
            features.copy(sampleRateHz = 48_000), features.copy(isFloatSource = true),
            features.copy(declaredBits = 24, effectiveBits = 24), features.copy(cutoffSteepnessDb = 19.9f)
        )) {
            assertEquals(QualityVerdict.INCONCLUSIVE, classify(excluded, spectrum, 0.9f).verdict)
        }
    }

    @Test
    fun `only clean integer CD audio qualifies for the borderline rule`() {
        val cd = qualityFeatures(bandwidthHz = 20_200)
        for (features in listOf(
            cd.copy(bandwidthHz = 19_999), cd.copy(sampleRateHz = 48_000),
            cd.copy(declaredBits = 24, effectiveBits = 24), cd.copy(isFloatSource = true),
            cd.copy(holeRatio = 0.05f), cd.copy(cutoffSteepnessDb = 25f)
        )) {
            assertEquals(QualityVerdict.INCONCLUSIVE, classify(features, cdSpectrum(features.bandwidthHz)).verdict)
        }
    }

    @Test
    fun `hi-res with full band and bits is authentic and the score is clamped`() {
        val report = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, bandwidthHz = 44_000))
        assertEquals(QualityVerdict.AUTHENTIC, report.verdict)
        assertEquals(listOf(CONTENT_ABOVE_22K, NO_SHARP_CUTOFF, FULL_BIT_DEPTH, NO_ENCODER_HOLES), report.codes())
        assertTrue(report.evidence.all { it.tone == QualityTone.OK })
        assertEquals(0.99f, report.score, 1e-6f)
        assertEquals(QualityAnalyzerVersion.CURRENT, report.analyzerVersion)
        assertEquals(7L, report.trackId)
        assertEquals(99L, report.analyzedAtMs)
    }

    @Test
    fun `hi-res with modest ultrasonic content gets the neutral note`() {
        val report = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, bandwidthHz = 30_000))
        assertEquals(QualityVerdict.AUTHENTIC, report.verdict)
        assertEquals(QualityTone.NEUTRAL, report.evidence.last { it.code == LOW_ULTRASONIC_ENERGY }.tone)
    }

    @Test
    fun `hi-res with some unused bits above sixteen is inconclusive`() {
        val report = classify(qualityFeatures(sampleRateHz = 96_000, declaredBits = 24, effectiveBits = 20, bandwidthHz = 30_000))
        assertEquals(QualityVerdict.INCONCLUSIVE, report.verdict)
    }

    @Test
    fun `cd rate at twenty and a half kilohertz is authentic with the full bandwidth bonus`() {
        val report = classify(qualityFeatures(bandwidthHz = 20_500, steep = 30f))
        assertEquals(QualityVerdict.AUTHENTIC, report.verdict)
        assertEquals(listOf(NO_SHARP_CUTOFF, NO_ENCODER_HOLES), report.codes())
        assertEquals(0.99f, report.score, 1e-6f)
    }

    @Test
    fun `holes lower the authentic score`() {
        val report = classify(qualityFeatures(bandwidthHz = 21_000, holes = 0.15f))
        assertEquals(0.62f + 0.22f, report.score, 1e-4f)
    }

    @Test
    fun `float source skips the bit test and says so`() {
        val report = classify(
            qualityFeatures(sampleRateHz = 96_000, declaredBits = 32, effectiveBits = 12, bandwidthHz = 44_000, isFloat = true)
        )
        assertEquals(QualityVerdict.AUTHENTIC, report.verdict)
        assertTrue(FULL_BIT_DEPTH !in report.codes())
        assertEquals(BIT_DEPTH_UNINFORMATIVE, report.codes().last())
    }

    // Rule 5 and fallbacks

    @Test
    fun `gentle roll-off is inconclusive and mentions clean bands`() {
        val report = classify(qualityFeatures(bandwidthHz = 19_000, steep = 12f, holes = 0.04f))
        assertEquals(QualityVerdict.INCONCLUSIVE, report.verdict)
        assertEquals(listOf(GENTLE_ROLLOFF, NO_ENCODER_HOLES), report.codes())
        assertEquals(0.40f, report.score, 1e-6f)
        assertNull(report.sourceGuess)
    }

    @Test
    fun `missing analyzer rate and bits fall back to the declared format`() {
        val features = qualityFeatures(sampleRateHz = 0, declaredBits = 0, effectiveBits = 16, bandwidthHz = 44_000)
        val report = QualityClassifier.classify(features, qualityFormat(96_000, 24), trackId = 1L, analyzedAtMs = 0L)
        assertEquals(QualityVerdict.CD_SOURCE, report.verdict)
        assertEquals(listOf(QualityEvidence(PADDED_LOW_BITS, QualityTone.WARN, bits = 8)), report.evidence)
    }
}
