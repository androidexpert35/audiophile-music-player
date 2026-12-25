package com.androidexpert35.audiophilemusicplayer.data.playback.engine

import android.media.AudioFormat
import android.util.Log
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.domain.repository.EqualizerRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Verifies that only the switch reloads a track, and only where the output has to change. */
@OptIn(ExperimentalCoroutinesApi::class)
class EqualizerSettingsCoordinatorTest {

    private val state = MutableStateFlow(EqState.DEFAULT)
    private val isComparing = MutableStateFlow(false)
    private val repository = mockk<EqualizerRepository> {
        every { state } returns this@EqualizerSettingsCoordinatorTest.state
        every { isComparing } returns this@EqualizerSettingsCoordinatorTest.isComparing
    }
    private val engineType = MutableStateFlow(EngineType.AUDIOPHILE)
    private val currentFormat = MutableStateFlow<AudioFormatInfo?>(FORMAT)
    private val engineManager = mockk<AudioEngineManager>(relaxed = true) {
        every { activeEngineType } returns this@EqualizerSettingsCoordinatorTest.engineType
        every { currentFormat } returns this@EqualizerSettingsCoordinatorTest.currentFormat
    }
    private val holder = EqRuntimeHolder()

    @Before
    fun stubAndroidLog() {
        mockkStatic(Log::class)
        every { Log.i(any(), any()) } returns 0
        every { Log.e(any(), any(), any()) } returns 0
    }

    @After
    fun restoreAndroidLog() {
        unmockkStatic(Log::class)
    }

    @Test
    fun `given an equalizer saved as on when starting then it is published without a reload`() = runTest {
        state.value = EqState.DEFAULT.copy(isEnabled = true, curve = CURVE)

        start()

        assertTrue(holder.isEnabled)
        assertEquals(CURVE, holder.settings.curve)
        verifyReloads(0)
    }

    @Test
    fun `given the audiophile engine when switching then the holder is written before each reload`() = runTest {
        val enabledAtReload = mutableListOf<Boolean>()
        every { engineManager.reloadCurrentTrack() } answers { enabledAtReload += holder.isEnabled }
        start()

        state.value = state.value.copy(isEnabled = true)
        state.value = state.value.copy(isEnabled = false)

        assertEquals(listOf(true, false), enabledAtReload)
    }

    @Test
    fun `given the equalizer is on when the curve or the comparison changes then nothing is reloaded`() = runTest {
        state.value = EqState.DEFAULT.copy(isEnabled = true)
        start()

        state.value = state.value.copy(curve = CURVE)
        isComparing.value = true

        assertEquals(CURVE, holder.settings.curve)
        assertTrue(holder.settings.isComparing)
        verifyReloads(0)
    }

    @Test
    fun `given unchanged settings when only the preset changes then the audio thread sees the same instance`() = runTest {
        start()
        val before = holder.settings

        state.value = state.value.copy(activePresetId = null)

        assertSame(before, holder.settings)
    }

    @Test
    fun `given a dsd transport when switching then the track keeps playing`() = runTest {
        currentFormat.value = FORMAT.copy(isDsd = true)
        start()

        state.value = state.value.copy(isEnabled = true)

        assertTrue(holder.isEnabled)
        verifyReloads(0)
    }

    @Test
    fun `given dsd decoded to pcm when switching then the track is reloaded`() = runTest {
        currentFormat.value = FORMAT.copy(isResampledDsd = true)
        start()

        state.value = state.value.copy(isEnabled = true)

        verifyReloads(1)
    }

    @Test
    fun `given the standard engine when switching then nothing is reloaded`() = runTest {
        engineType.value = EngineType.STANDARD
        state.value = state.value.copy(isEnabled = true)
        start()

        state.value = state.value.copy(isEnabled = false)

        assertFalse(holder.isEnabled)
        verifyReloads(0)
    }

    private fun TestScope.start() = EqualizerSettingsCoordinator(
        equalizerRepository = repository,
        runtimeHolder = holder,
        engineManager = engineManager,
        appScope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
    ).start()

    private fun verifyReloads(count: Int) = verify(exactly = count) { engineManager.reloadCurrentTrack() }

    private companion object {
        val CURVE = EqCurve(listOf(EqBand(1, EqFilterType.PEAK, 1_000f, 6f, 1f)))
        val FORMAT = AudioFormatInfo(
            sampleRateHz = 44_100,
            channelCount = 2,
            sourceBitDepth = 16,
            androidPcmEncoding = AudioFormat.ENCODING_PCM_16BIT,
            bytesPerSample = 2,
            durationMs = 0L,
            bitrateKbps = 0,
            codec = AudioCodec.FLAC,
        )
    }
}
