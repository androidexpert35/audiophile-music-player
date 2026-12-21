package com.androidexpert35.audiophilemusicplayer.domain.model.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityThresholds
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityThresholds as T

/**
 * Turns the native measurements of one file into a verdict, an uncalibrated score and the
 * evidence list the sheet explains it with.
 *
 * Rules are evaluated in a fixed order and the first that matches wins:
 * 1. too little data (short or quiet track) → [QualityVerdict.INCONCLUSIVE];
 * 2. an encoder edge with holes, mirrored phases or a low cutoff → [QualityVerdict.LIKELY_LOSSY];
 * 3. a hi-res file with a CD-band anti-alias edge or padded low bits → [QualityVerdict.CD_SOURCE];
 * 4. full bandwidth or a clean CD roll-off (hi-res also requires full bit depth) → [QualityVerdict.AUTHENTIC];
 * 5. anything else → [QualityVerdict.INCONCLUSIVE].
 *
 * A score below [QualityThresholds.MIN_CONFIDENT_SCORE] always becomes
 * [QualityVerdict.INCONCLUSIVE]; the evidence is kept. Pure and deterministic.
 */
object QualityClassifier {

    private data class Outcome(
        val verdict: QualityVerdict,
        val score: Float,
        val evidence: List<QualityEvidence>,
        val sourceGuess: LossySourceGuess? = null
    )

    private data class Inputs(
        val sampleRate: Int,
        val declaredBits: Int,
        val effectiveBits: Int,
        val isFloat: Boolean,
        val nyquistHz: Float,
        val bw: Int,
        val steep: Float,
        val holes: Float
    ) {
        val isHiResRate: Boolean get() = sampleRate > T.CD_MAX_SAMPLE_RATE_HZ
        val isHiResBits: Boolean get() = declaredBits > T.CD_BITS
    }

    /**
     * Classifies one analysed file.
     *
     * @param features Measurements from the native analyzer.
     * @param declared The track's file-level format; used for the sample rate and bit depth when
     *   the analyzer could not report them.
     * @param trackId Library id stored in the report.
     * @param analyzedAtMs Analysis time stored in the report, epoch milliseconds.
     * @param averageSpectrum Final average spectrum encoded as in [Spectrogram.average]. Without
     *   it a borderline CD cannot qualify on the strength of a gradual roll-off.
     * @param mirrorCoherence Measured phase agreement at 29/32 of Nyquist, zero when unavailable.
     * @return The report, stamped with [QualityAnalyzerVersion.CURRENT].
     */
    fun classify(
        features: SpectralFeatures,
        declared: AudioFormat,
        trackId: Long,
        analyzedAtMs: Long,
        averageSpectrum: ByteArray? = null,
        mirrorCoherence: Float = 0f
    ): QualityReport {
        val declaredBits = features.declaredBits.takeIf { it > 0 } ?: declared.bitDepth
        val sampleRate = features.sampleRateHz.takeIf { it > 0 } ?: declared.sampleRateHz
        val inputs = Inputs(
            sampleRate = sampleRate,
            declaredBits = declaredBits,
            effectiveBits = if (features.isFloatSource) {
                declaredBits
            } else {
                features.effectiveBits.coerceAtMost(declaredBits)
            },
            isFloat = features.isFloatSource,
            nyquistHz = sampleRate / 2f,
            bw = features.bandwidthHz,
            steep = features.cutoffSteepnessDb,
            holes = features.holeRatio
        )
        val localDrop = cdLocalDrop(inputs, averageSpectrum)
        val outcome = tooLittleData(features) ?: withFloatNote(
            likelyLossy(inputs, localDrop, mirrorCoherence)
                ?: cdSource(inputs) ?: authentic(inputs, localDrop) ?: undecided(inputs),
            inputs
        )
        val score = outcome.score.coerceIn(0f, T.MAX_SCORE)
        val verdict = if (score < T.MIN_CONFIDENT_SCORE) QualityVerdict.INCONCLUSIVE else outcome.verdict
        return QualityReport(
            trackId = trackId,
            verdict = verdict,
            score = score,
            sourceGuess = outcome.sourceGuess.takeIf { verdict == QualityVerdict.LIKELY_LOSSY },
            features = features,
            evidence = outcome.evidence,
            analyzedAtMs = analyzedAtMs,
            analyzerVersion = QualityAnalyzerVersion.CURRENT
        )
    }

    /** Rule 1: too short or too quiet for the spectral tests. */
    private fun tooLittleData(features: SpectralFeatures): Outcome? {
        val code = when {
            features.durationSec < T.MIN_DURATION_SEC -> QualityEvidenceCode.SHORT_TRACK
            features.meanLevelDb < T.MIN_MEAN_LEVEL_DB -> QualityEvidenceCode.QUIET_TRACK
            else -> return null
        }
        return Outcome(
            verdict = QualityVerdict.INCONCLUSIVE,
            score = T.INCONCLUSIVE_SCORE,
            evidence = listOf(QualityEvidence(code, QualityTone.NEUTRAL))
        )
    }

    /** Rule 2: require corroboration near the top of the CD band, where masters also roll off. */
    private fun likelyLossy(i: Inputs, localDrop: Float?, mirrorCoherence: Float): Outcome? {
        val sharp = i.steep >= T.SHARP_STEEPNESS_DB
        val hasHoles = i.holes >= T.HOLE_RATIO_LOSSY
        if (i.bw > T.LOSSY_MAX_BANDWIDTH_HZ) return null
        val mirrored = localDrop != null && localDrop >= T.ENCODER_LOCAL_DROP_DB &&
            i.steep >= T.ENCODER_BROAD_DROP_DB && mirrorCoherence in T.MIN_MIRROR_COHERENCE..1f
        if (!mirrored && !(sharp && (hasHoles || i.bw <= T.LOSSY_LOW_BANDWIDTH_HZ))) return null
        val evidence = buildList {
            add(QualityEvidence(QualityEvidenceCode.SHARP_CUTOFF, QualityTone.BAD, hz = i.bw))
            if (mirrored) add(QualityEvidence(QualityEvidenceCode.MIRRORED_BANDS, QualityTone.BAD))
            if (hasHoles) add(QualityEvidence(QualityEvidenceCode.SPECTRAL_HOLES, QualityTone.BAD, hz = i.bw))
            if (i.declaredBits == T.CD_BITS) {
                add(QualityEvidence(QualityEvidenceCode.BIT_DEPTH_UNINFORMATIVE, QualityTone.NEUTRAL))
            }
        }
        val score = 0.60f +
            0.20f * ramp(i.steep, T.SHARP_STEEPNESS_DB, T.LOSSY_STEEPNESS_FULL_DB) +
            0.19f * ramp(i.holes, T.HOLE_RATIO_LOSSY, T.HOLE_RATIO_LOSSY_FULL)
        val guess = when {
            i.bw <= T.GUESS_MP3_128_MAX_HZ -> LossySourceGuess.MP3_128
            i.bw <= T.GUESS_MP3_160_MAX_HZ -> LossySourceGuess.MP3_160
            i.bw <= T.GUESS_MP3_192_256_MAX_HZ -> LossySourceGuess.MP3_192_256
            else -> LossySourceGuess.MP3_320_OR_AAC
        }
        return Outcome(QualityVerdict.LIKELY_LOSSY, score, evidence, guess)
    }

    /** Rule 3: a hi-res container holding a CD-band or 16-bit master. */
    private fun cdSource(i: Inputs): Outcome? {
        if (!i.isHiResRate && !i.isHiResBits) return null
        val bandLimited = i.isHiResRate &&
            i.bw <= T.CD_BANDWIDTH_HZ &&
            i.steep >= T.ANTI_ALIAS_STEEPNESS_DB
        val padded = i.isHiResBits && !i.isFloat && i.effectiveBits <= T.CD_BITS
        if (!bandLimited && !padded) return null
        val evidence = buildList {
            if (bandLimited) {
                add(QualityEvidence(QualityEvidenceCode.NO_CONTENT_ABOVE_22K, QualityTone.WARN))
                add(QualityEvidence(QualityEvidenceCode.STEEP_ANTI_ALIAS, QualityTone.WARN, hz = i.bw))
            }
            if (padded) {
                add(
                    QualityEvidence(
                        QualityEvidenceCode.PADDED_LOW_BITS,
                        QualityTone.WARN,
                        bits = i.declaredBits - i.effectiveBits
                    )
                )
            }
        }
        val score = if (padded) {
            T.PADDED_BITS_SCORE
        } else {
            0.62f +
                0.25f * ramp(i.steep, T.ANTI_ALIAS_STEEPNESS_DB, T.ANTI_ALIAS_STEEPNESS_FULL_DB) +
                0.12f * ramp((T.CD_BANDWIDTH_HZ - i.bw).toFloat(), 0f, T.CD_BANDWIDTH_MARGIN_HZ.toFloat())
        }
        return Outcome(QualityVerdict.CD_SOURCE, score, evidence)
    }

    /** Rule 4: full bandwidth for the rate and, for hi-res, every declared bit in use. */
    private fun authentic(i: Inputs, localDrop: Float?): Outcome? {
        val matches = if (i.isHiResRate) {
            i.bw > T.CD_BANDWIDTH_HZ && i.effectiveBits == i.declaredBits
        } else {
            i.bw >= T.AUTHENTIC_MIN_BANDWIDTH_HZ ||
                (localDrop != null && localDrop > 0f && localDrop < T.CD_LOCAL_DROP_LIMIT_DB &&
                    i.steep < T.SHARP_STEEPNESS_DB && i.holes < T.HOLE_RATIO_CLEAN)
        }
        if (!matches) return null
        val nearNyquist = T.NEAR_NYQUIST_FRACTION * i.nyquistHz
        val evidence = buildList {
            if (i.isHiResRate) add(QualityEvidence(QualityEvidenceCode.CONTENT_ABOVE_22K, QualityTone.OK))
            if (i.steep < T.SHARP_STEEPNESS_DB || i.bw >= nearNyquist) {
                add(QualityEvidence(QualityEvidenceCode.NO_SHARP_CUTOFF, QualityTone.OK))
            }
            if (i.isHiResBits && !i.isFloat) add(QualityEvidence(QualityEvidenceCode.FULL_BIT_DEPTH, QualityTone.OK))
            add(QualityEvidence(QualityEvidenceCode.NO_ENCODER_HOLES, QualityTone.OK))
            if (i.isHiResRate && i.bw < T.LOW_ULTRASONIC_FRACTION * i.nyquistHz) {
                add(QualityEvidence(QualityEvidenceCode.LOW_ULTRASONIC_ENERGY, QualityTone.NEUTRAL))
            }
        }
        val score = 0.62f +
            0.22f * ramp(i.bw.toFloat(), T.AUTHENTIC_MIN_BANDWIDTH_HZ.toFloat(), nearNyquist) +
            0.15f * (1f - ramp(i.holes, T.HOLE_RATIO_AUTHENTIC_BEST, T.HOLE_RATIO_LOSSY))
        return Outcome(QualityVerdict.AUTHENTIC, score, evidence)
    }

    /**
     * A CD master can fade just below 20.5 kHz. A high-bitrate encoder can end there too,
     * even without holes. Check the immediate edge that the wider steepness bands skip.
     * At 44.1 kHz each point spans 43 Hz. Average two points on each side, skipping the
     * point containing the crossing. The bandwidth bonus stays zero in this range.
     */
    private fun cdLocalDrop(i: Inputs, average: ByteArray?): Float? {
        if (i.sampleRate != T.CD_SAMPLE_RATE_HZ || i.declaredBits != T.CD_BITS || i.isFloat) return null
        if (i.bw !in T.CD_ROLLOFF_MIN_HZ until T.AUTHENTIC_MIN_BANDWIDTH_HZ) return null
        if (average == null || average.size != Spectrogram.AVERAGE_POINTS) return null
        val edge = (i.bw * average.size / i.nyquistHz).toInt()
        fun level(index: Int) = average[index].toInt() and 0xff
        val below = level(edge - 2) + level(edge - 1)
        val above = level(edge + 1) + level(edge + 2)
        return (below - above) * (120f / (2 * 255))
    }

    /** Rule 5: a gentle roll-off that is neither an encoder cutoff nor full bandwidth. */
    private fun undecided(i: Inputs): Outcome = Outcome(
        verdict = QualityVerdict.INCONCLUSIVE,
        score = T.INCONCLUSIVE_SCORE,
        evidence = buildList {
            add(QualityEvidence(QualityEvidenceCode.GENTLE_ROLLOFF, QualityTone.NEUTRAL, hz = i.bw))
            if (i.holes < T.HOLE_RATIO_CLEAN) add(QualityEvidence(QualityEvidenceCode.NO_ENCODER_HOLES, QualityTone.OK))
        }
    )

    /** Floating-point sources make the bit test meaningless: say so once, whatever the verdict. */
    private fun withFloatNote(outcome: Outcome, i: Inputs): Outcome {
        if (!i.isFloat || outcome.evidence.any { it.code == QualityEvidenceCode.BIT_DEPTH_UNINFORMATIVE }) {
            return outcome
        }
        val note = QualityEvidence(QualityEvidenceCode.BIT_DEPTH_UNINFORMATIVE, QualityTone.NEUTRAL)
        return outcome.copy(evidence = outcome.evidence + note)
    }

    /**
     * `clamp((x − a) / (b − a), 0, 1)`. When the range is empty or inverted (`b ≤ a`, e.g. the
     * authentic bandwidth bonus at 44.1 kHz where 0.9 × Nyquist < 20.5 kHz) it is a step at [a].
     */
    private fun ramp(x: Float, a: Float, b: Float): Float {
        if (b <= a) return if (x >= a) 1f else 0f
        return ((x - a) / (b - a)).coerceIn(0f, 1f)
    }
}
