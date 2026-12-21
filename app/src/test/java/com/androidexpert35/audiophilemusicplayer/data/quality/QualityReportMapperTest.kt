package com.androidexpert35.audiophilemusicplayer.data.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityAnalyzerVersion
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidence
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityTone
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.SpectralFeatures
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityReportMapperTest {

    private val code = QualityEvidenceCode.entries.first()
    private val tone = QualityTone.WARN

    private val track = Track(
        id = 5L, title = "t", artistName = "a", albumTitle = "al", albumId = 1L,
        durationMs = 240_000L, uri = "content://x/5", trackNumber = 1, discNumber = 1,
        audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true),
        fileSizeBytes = 99_000L, dateAdded = 0L
    )

    private val report = QualityReport(
        trackId = 5L,
        verdict = QualityVerdict.CD_SOURCE,
        score = 0.8f,
        sourceGuess = null,
        features = SpectralFeatures(
            sampleRateHz = 96_000, channels = 2, declaredBits = 24, effectiveBits = 16,
            durationSec = 240f, bandwidthHz = 21_000, cutoffSteepnessDb = 40f, holeRatio = 0.1f,
            ultrasonicEnergyDb = -90f, noiseFloorDb = -110f, dynamicRange = null,
            clippedSamples = 3L, analysedFrames = 23_040_000L, meanLevelDb = -18f
        ),
        evidence = listOf(QualityEvidence(code, tone, hz = 21_000, bits = 16)),
        analyzedAtMs = 1_700_000_000_000L,
        analyzerVersion = QualityAnalyzerVersion.CURRENT
    )

    @Test
    fun `evidence is encoded as code tone hz bits`() {
        val encoded = QualityReportMapper.encodeEvidence(
            listOf(
                QualityEvidence(code, tone, hz = 16_000, bits = 24),
                QualityEvidence(code, QualityTone.OK),
                QualityEvidence(code, QualityTone.BAD, hz = 20_000),
                QualityEvidence(code, QualityTone.NEUTRAL, bits = 16)
            )
        )

        assertEquals(
            listOf(
                "${code.name}:WARN:16000:24",
                "${code.name}:OK::",
                "${code.name}:BAD:20000:",
                "${code.name}:NEUTRAL::16"
            ),
            encoded
        )
    }

    @Test
    fun `evidence decodes back with null hz and bits kept null`() {
        val original = listOf(
            QualityEvidence(code, tone, hz = 16_000, bits = 24),
            QualityEvidence(code, QualityTone.OK)
        )

        assertEquals(original, QualityReportMapper.decodeEvidence(QualityReportMapper.encodeEvidence(original)))
    }

    @Test
    fun `unknown or malformed evidence lines are skipped`() {
        val decoded = QualityReportMapper.decodeEvidence(
            listOf("NOT_A_CODE:OK::", "${code.name}:NOT_A_TONE::", "${code.name}:OK", "${code.name}:OK:1:2:3", "${code.name}:OK:5:")
        )

        assertEquals(listOf(QualityEvidence(code, QualityTone.OK, hz = 5)), decoded)
    }

    @Test
    fun `report survives the entity round trip`() {
        val restored = QualityReportMapper.toDomain(QualityReportMapper.toEntity(report, track), track)

        assertNotNull(restored)
        assertEquals(report.verdict, restored!!.verdict)
        assertEquals(report.score, restored.score)
        assertEquals(report.evidence, restored.evidence)
        assertEquals(report.analyzedAtMs, restored.analyzedAtMs)
        assertEquals(report.features.effectiveBits, restored.features.effectiveBits)
        assertNull(restored.features.dynamicRange)
        assertEquals(2, restored.features.channels)
        assertEquals(240f, restored.features.durationSec)
    }

    @Test
    fun `row is invalid when the file changed or the analyzer moved on`() {
        val entity = QualityReportMapper.toEntity(report, track)

        assertTrue(QualityReportMapper.isValid(entity, track))
        assertFalse(QualityReportMapper.isValid(entity, track.copy(uri = "content://x/other")))
        assertFalse(QualityReportMapper.isValid(entity, track.copy(fileSizeBytes = 1L)))
        assertFalse(QualityReportMapper.isValid(entity, track.copy(durationMs = 1L)))
        assertFalse(QualityReportMapper.isValid(entity.copy(analyzerVersion = QualityAnalyzerVersion.CURRENT + 1), track))
        assertNull(QualityReportMapper.toDomain(entity.copy(verdict = "FROM_THE_FUTURE"), track))
    }
}
