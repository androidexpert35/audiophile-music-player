package com.androidexpert35.audiophilemusicplayer.data.quality

import com.androidexpert35.audiophilemusicplayer.data.local.entity.QualityReportEntity
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.LossySourceGuess
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityAnalyzerVersion
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidence
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityTone
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track

/**
 * Converts between the stored quality-report row and the Domain [QualityReport], and decides
 * whether a stored row still describes the track as it is indexed now.
 *
 * The table keeps only the figures the result sheet needs. Measurements that are not stored are
 * filled with neutral values when a report is read back: `channels` comes from the track's
 * declared format, `ultrasonicEnergyDb` and `noiseFloorDb` are [NOT_MEASURED_DB],
 * `analysedFrames` is derived from the duration and sample rate and `isFloatSource` is `false`.
 * None of them feeds the verdict, which is stored.
 */
internal object QualityReportMapper {

    /** Level used for the measurements the table does not keep. */
    const val NOT_MEASURED_DB = -200f

    private const val FIELD_SEPARATOR = ':'
    private const val EVIDENCE_FIELDS = 4

    /**
     * Whether [entity] still describes [track]: same `uri`, file size and duration, produced by the
     * current analyzer version.
     */
    fun isValid(entity: QualityReportEntity, track: Track): Boolean =
        entity.trackId == track.id &&
            entity.uri == track.uri &&
            entity.fileSizeBytes == track.fileSizeBytes &&
            entity.durationMs == track.durationMs &&
            entity.analyzerVersion == QualityAnalyzerVersion.CURRENT

    /**
     * Maps a finished report to its row, stamping it with the identity of [track].
     *
     * @param report The classified report.
     * @param track The track as indexed when the analysis ran.
     */
    fun toEntity(report: QualityReport, track: Track): QualityReportEntity =
        QualityReportEntity(
            trackId = report.trackId,
            uri = track.uri,
            fileSizeBytes = track.fileSizeBytes,
            durationMs = track.durationMs,
            analyzerVersion = report.analyzerVersion,
            verdict = report.verdict.name,
            score = report.score,
            sourceGuess = report.sourceGuess?.name,
            sampleRateHz = report.features.sampleRateHz,
            declaredBits = report.features.declaredBits,
            effectiveBits = report.features.effectiveBits,
            bandwidthHz = report.features.bandwidthHz,
            cutoffSteepnessDb = report.features.cutoffSteepnessDb,
            holeRatio = report.features.holeRatio,
            dynamicRange = report.features.dynamicRange,
            clippedSamples = report.features.clippedSamples,
            meanLevelDb = report.features.meanLevelDb,
            evidence = encodeEvidence(report.evidence),
            analyzedAt = report.analyzedAtMs
        )

    /**
     * Maps a row to the Domain report if it is [valid][isValid] for [track].
     *
     * @return The report, or `null` when the row is stale or holds a verdict this build does not know.
     */
    fun toDomain(entity: QualityReportEntity, track: Track): QualityReport? {
        if (!isValid(entity, track)) return null
        val verdict = QualityVerdict.entries.firstOrNull { it.name == entity.verdict } ?: return null
        val guess = entity.sourceGuess?.let { name ->
            LossySourceGuess.entries.firstOrNull { it.name == name }
        }
        val durationSec = entity.durationMs / 1000f
        return QualityReport(
            trackId = entity.trackId,
            verdict = verdict,
            score = entity.score,
            sourceGuess = guess,
            features = SpectralFeatures(
                sampleRateHz = entity.sampleRateHz,
                channels = track.audioFormat.channelCount,
                declaredBits = entity.declaredBits,
                effectiveBits = entity.effectiveBits,
                durationSec = durationSec,
                bandwidthHz = entity.bandwidthHz,
                cutoffSteepnessDb = entity.cutoffSteepnessDb,
                holeRatio = entity.holeRatio,
                ultrasonicEnergyDb = NOT_MEASURED_DB,
                noiseFloorDb = NOT_MEASURED_DB,
                dynamicRange = entity.dynamicRange,
                clippedSamples = entity.clippedSamples,
                analysedFrames = (durationSec * entity.sampleRateHz).toLong(),
                meanLevelDb = entity.meanLevelDb,
                isFloatSource = false
            ),
            evidence = decodeEvidence(entity.evidence),
            analyzedAtMs = entity.analyzedAt,
            analyzerVersion = entity.analyzerVersion
        )
    }

    /** Encodes each line as `CODE:TONE:hz:bits`, an absent value being an empty field. */
    fun encodeEvidence(evidence: List<QualityEvidence>): List<String> =
        evidence.map { line ->
            listOf(line.code.name, line.tone.name, line.hz?.toString().orEmpty(), line.bits?.toString().orEmpty())
                .joinToString(FIELD_SEPARATOR.toString())
        }

    /** Decodes [encoded] lines, skipping any whose code or tone this build does not know. */
    fun decodeEvidence(encoded: List<String>): List<QualityEvidence> =
        encoded.mapNotNull { raw ->
            val fields = raw.split(FIELD_SEPARATOR)
            if (fields.size != EVIDENCE_FIELDS) return@mapNotNull null
            val code = QualityEvidenceCode.entries.firstOrNull { it.name == fields[0] }
            val tone = QualityTone.entries.firstOrNull { it.name == fields[1] }
            if (code == null || tone == null) return@mapNotNull null
            QualityEvidence(code, tone, fields[2].toIntOrNull(), fields[3].toIntOrNull())
        }
}
