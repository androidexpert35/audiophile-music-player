package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioTrackSink
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.LibusbPcmEnhancedSink
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.UsbAudioDeviceState
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.UsbAudioSinkFactory
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

/** Verifies that equalized float audio only ever reaches a sink that takes float. */
class BitPerfectSinkRouterEqTest {

    private val factory = mockk<UsbAudioSinkFactory>()
    private val router = BitPerfectSinkRouter(factory, mockk())
    private val eqStage = EqStage(44_100, 2, EqRuntimeHolder())

    @Before
    fun stubAndroidLog() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.i(any(), any()) } returns 0
    }

    @After
    fun restoreAndroidLog() {
        unmockkStatic(android.util.Log::class)
    }

    @Test
    fun `given the equalizer alone and a libusb dac when selecting sink then the enhanced transport is used`() {
        val sink = mockk<LibusbPcmEnhancedSink>()
        givenUsb(isLibusbReady = true, isDirectUsbReady = true)
        every { factory.createLibusbPcmEnhancedSink(FORMAT) } returns sink

        assertSame(sink, select())
    }

    @Test
    fun `given the equalizer and no dac when selecting sink then platform output is used`() {
        val sink = mockk<AudiophileOutputSink>()
        givenUsb(isLibusbReady = false, isDirectUsbReady = false)
        every { factory.create(FORMAT) } returns sink

        assertSame(sink, select())
    }

    @Test
    fun `given the equalizer and a dac of the legacy integer sink when selecting sink then that sink is avoided`() {
        val sink = mockk<AudioTrackSink>()
        givenUsb(isLibusbReady = false, isDirectUsbReady = true)
        every { factory.createPlatformFallback(FORMAT) } returns sink

        assertSame(sink, select())
        verify(exactly = 0) { factory.create(any(), any()) }
    }

    private fun select() = router.createSinkForTrackFormat(FORMAT, null, "/proc/self/fd/42", eqStage = eqStage)

    private fun givenUsb(isLibusbReady: Boolean, isDirectUsbReady: Boolean) {
        val state = mockk<UsbAudioDeviceState>()
        every { state.isLibusbReady } returns isLibusbReady
        every { state.isDirectUsbReady } returns isDirectUsbReady
        every { factory.currentUsbDeviceState() } returns state
    }

    private companion object {
        val FORMAT = AudioFormatInfo(
            sampleRateHz = 44_100,
            channelCount = 2,
            sourceBitDepth = 32,
            androidPcmEncoding = AudioFormat.ENCODING_PCM_FLOAT,
            bytesPerSample = 4,
            durationMs = 0L,
            bitrateKbps = 0,
            codec = AudioCodec.FLAC,
        )
    }
}
