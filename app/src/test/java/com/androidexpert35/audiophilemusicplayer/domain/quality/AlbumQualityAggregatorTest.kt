package com.androidexpert35.audiophilemusicplayer.domain.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.AlbumQualityAggregator
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict.AUTHENTIC
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict.INCONCLUSIVE
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict.LIKELY_LOSSY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumQualityAggregatorTest {

    @Test
    fun `majority verdict wins and its tracks set the score`() {
        val summary = AlbumQualityAggregator.aggregate(
            reports = listOf(
                qualityReport(1L, AUTHENTIC, 0.9f),
                qualityReport(2L, AUTHENTIC, 0.7f),
                qualityReport(3L, LIKELY_LOSSY, 0.95f)
            ),
            verifiableTrackIds = setOf(1L, 2L, 3L, 4L),
            notVerifiable = 2
        )
        requireNotNull(summary)
        assertEquals(AUTHENTIC, summary.verdict)
        assertEquals(0.8f, summary.score, 1e-5f)
        assertEquals(mapOf(AUTHENTIC to 2, LIKELY_LOSSY to 1), summary.counts)
        assertEquals(2, summary.majorityCount)
        assertEquals(3, summary.analysed)
        assertEquals(4, summary.verifiable)
        assertEquals(2, summary.notVerifiable)
        assertFalse(summary.isComplete)
    }

    @Test
    fun `a tie is inconclusive`() {
        val summary = AlbumQualityAggregator.aggregate(
            reports = listOf(qualityReport(1L, AUTHENTIC), qualityReport(2L, LIKELY_LOSSY)),
            verifiableTrackIds = setOf(1L, 2L),
            notVerifiable = 0
        )
        requireNotNull(summary)
        assertEquals(INCONCLUSIVE, summary.verdict)
        assertEquals(0.40f, summary.score, 1e-6f)
        assertEquals(0, summary.majorityCount)
        assertTrue(summary.isComplete)
    }

    @Test
    fun `all inconclusive stays inconclusive`() {
        val summary = AlbumQualityAggregator.aggregate(
            reports = listOf(qualityReport(1L, INCONCLUSIVE, 0.4f), qualityReport(2L, INCONCLUSIVE, 0.4f)),
            verifiableTrackIds = setOf(1L, 2L),
            notVerifiable = 0
        )
        assertEquals(INCONCLUSIVE, summary?.verdict)
        assertEquals(2, summary?.majorityCount)
    }

    @Test
    fun `reports of tracks that are not verifiable are excluded`() {
        val summary = AlbumQualityAggregator.aggregate(
            reports = listOf(
                qualityReport(1L, AUTHENTIC),
                qualityReport(8L, LIKELY_LOSSY),
                qualityReport(9L, LIKELY_LOSSY)
            ),
            verifiableTrackIds = setOf(1L),
            notVerifiable = 2
        )
        requireNotNull(summary)
        assertEquals(AUTHENTIC, summary.verdict)
        assertEquals(1, summary.analysed)
        assertEquals(mapOf(AUTHENTIC to 1), summary.counts)
    }

    @Test
    fun `no report yet gives no summary`() {
        assertNull(AlbumQualityAggregator.aggregate(emptyList(), setOf(1L), notVerifiable = 0))
    }
}
