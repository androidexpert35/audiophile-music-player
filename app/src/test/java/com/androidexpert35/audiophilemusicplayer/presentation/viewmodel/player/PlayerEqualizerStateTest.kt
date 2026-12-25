package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFactoryPresets
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqAvailability
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerEqualizerStateTest {

    private val on = EqState.DEFAULT.copy(isEnabled = true)

    private fun stateOf(equalizer: EqState, availability: EqAvailability = EqAvailability.AVAILABLE) =
        PlayerEqualizerState.of(equalizer, EqFactoryPresets.ALL, availability)

    @Test
    fun `given the equalizer is off then it reads off even with DSD`() {
        assertEquals(PlayerEqualizerState.Off, stateOf(EqState.DEFAULT))
        assertEquals(PlayerEqualizerState.Off, stateOf(EqState.DEFAULT, EqAvailability.DSD_TRANSPORT))
    }

    @Test
    fun `given the equalizer is on then it names the preset in use`() {
        val vocal = EqFactoryPresets.ALL.first { it.id == EqFactoryPresets.VOCAL_ID }
        assertEquals(PlayerEqualizerState.On(vocal), stateOf(on.copy(activePresetId = EqFactoryPresets.VOCAL_ID)))
    }

    @Test
    fun `given a curve without a preset then no preset is named`() {
        assertEquals(PlayerEqualizerState.On(null), stateOf(on.copy(activePresetId = null)))
        assertEquals(PlayerEqualizerState.On(null), stateOf(on.copy(activePresetId = "deleted")))
    }

    @Test
    fun `given the equalizer is on but cannot act then the reason is shown`() {
        assertEquals(PlayerEqualizerState.PausedByDsd, stateOf(on, EqAvailability.DSD_TRANSPORT))
        assertEquals(PlayerEqualizerState.UnsupportedByDac, stateOf(on, EqAvailability.UNSUPPORTED_BY_DAC))
    }
}
