package com.androidexpert35.audiophilemusicplayer.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stores the summary of one finished quality check so a track's verdict is shown at once on every
 * later visit, without decoding the file again.
 *
 * A row is only trusted while [uri], [fileSizeBytes] and [durationMs] still match the indexed
 * track and [analyzerVersion] is the current one; otherwise it is ignored and replaced by the next
 * analysis. There is deliberately no foreign key to `tracks`: a library re-index must never
 * cascade-delete reports (orphans are swept once per process instead).
 *
 * @property trackId Library track id, the primary key.
 * @property uri Track URI at analysis time.
 * @property fileSizeBytes File size at analysis time.
 * @property durationMs Duration at analysis time.
 * @property analyzerVersion Version of the analysis and verdict rules that produced the row.
 * @property verdict Name of the verdict enum.
 * @property score Raw verdict score.
 * @property sourceGuess Name of the lossy-source guess enum, `null` when none.
 * @property sampleRateHz Measured sample rate.
 * @property declaredBits Declared bit depth.
 * @property effectiveBits Measured effective bit depth.
 * @property bandwidthHz Measured spectral bandwidth.
 * @property cutoffSteepnessDb Steepness of the spectral cut-off.
 * @property holeRatio Fraction of spectral holes.
 * @property dynamicRange Dynamic-range value, `null` when unknown.
 * @property clippedSamples Number of clipped samples.
 * @property meanLevelDb Mean level.
 * @property evidence Evidence lines encoded as `CODE:TONE:hz:bits`.
 * @property analyzedAt Epoch milliseconds when the analysis finished.
 */
@Entity(tableName = "quality_reports")
data class QualityReportEntity(
    @PrimaryKey val trackId: Long,
    val uri: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val analyzerVersion: Int,
    val verdict: String,
    val score: Float,
    val sourceGuess: String?,
    val sampleRateHz: Int,
    val declaredBits: Int,
    val effectiveBits: Int,
    val bandwidthHz: Int,
    val cutoffSteepnessDb: Float,
    val holeRatio: Float,
    val dynamicRange: Int?,
    val clippedSamples: Long,
    val meanLevelDb: Float,
    val evidence: List<String>,
    val analyzedAt: Long
)
