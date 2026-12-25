package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/** Verifies what the listener is told about the equalizer. */
class EqStatusResolverTest {

    private val runtime = EqRuntimeHolder().apply { update(EqState.DEFAULT.copy(isEnabled = true, curve = CURVE), false) }

    @Test
    fun `given each outcome of a load when describing it then the reason is exact`() {
        assertEquals(EqStatus.Off, sessionEqStatus(null, isDsdTransport = true, stageRateHz = null, isRefusedByDac = false))
        assertEquals(EqStatus.BypassedDsd, sessionEqStatus(runtime, isDsdTransport = true, stageRateHz = null, isRefusedByDac = false))
        assertEquals(EqStatus.UnsupportedByDac, sessionEqStatus(runtime, isDsdTransport = false, stageRateHz = null, isRefusedByDac = true))
        assertEquals(EqStatus.Active(2, -3f), sessionEqStatus(runtime, isDsdTransport = false, stageRateHz = 96_000, isRefusedByDac = false))
    }

    @Test
    fun `given a band above the range of the track when counting then it is left out`() {
        assertEquals(1, activeEqStatus(CURVE, 32_000).bandCount)
    }

    @Test
    fun `given a flat curve when describing it then the preamp is a plain zero`() {
        assertEquals("0.0", activeEqStatus(EqCurve.FLAT, 48_000).preampDb.toString())
    }

    private companion object {
        val CURVE = EqCurve(
            bands = listOf(
                EqBand(1, EqFilterType.PEAK, 1_000f, 3f, 1f),
                EqBand(2, EqFilterType.PEAK, 18_000f, 3f, 1f),
                EqBand(3, EqFilterType.PEAK, 2_000f, 3f, 1f, isEnabled = false),
            ),
            preamp = EqPreamp.Manual(-3f),
        )
    }
}
