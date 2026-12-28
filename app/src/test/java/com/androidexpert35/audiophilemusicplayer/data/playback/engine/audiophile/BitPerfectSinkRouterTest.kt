package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import com.androidexpert35.audiophilemusicplayer.data.playback.dsd.DsdCapabilityDetector
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioTrackSink
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.LibusbDsdAudioSink
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.LibusbPcmAudioSink
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.LibusbPcmEnhancedSink
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.UsbAudioDeviceState
import com.androidexpert35.audiophilemusicplayer.data.playback.usb.UsbAudioSinkFactory
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdOutputMode
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.DsdRate
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.Assert.assertSame
import org.junit.After
import org.junit.Before
import org.junit.Test

/** Verifies PCM transport selection remains valid with and without a USB DAC. */
class BitPerfectSinkRouterTest {

    private val usbAudioSinkFactory = mockk<UsbAudioSinkFactory>()
    private val router = BitPerfectSinkRouter(
        usbAudioSinkFactory = usbAudioSinkFactory,
        dsdCapabilityDetector = mockk<DsdCapabilityDetector>(),
    )

    @Test
    fun `focus recovery bypasses USB negotiation only for the automatic reload`() {
        val format = enhancedFormat()
        val platform = mockk<AudioTrackSink>()
        val regular = mockk<AudiophileOutputSink>()
        every { usbAudioSinkFactory.currentUsbDeviceState() } returns UsbAudioDeviceState()
        every { usbAudioSinkFactory.createPlatformFallback(format) } returns platform
        every { usbAudioSinkFactory.create(format) } returns regular

        router.withPlatformOutput {
            assertSame(platform, router.createSinkForTrackFormat(format, null, "/music/file"))
            org.junit.Assert.assertTrue(router.buildBitPerfectDsdCandidates(format).isEmpty())
        }
        assertSame(regular, router.createSinkForTrackFormat(format, null, "/music/file"))
    }

    @Before
    fun setUpAndroidLog() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.i(any(), any()) } returns 0
    }

    @After
    fun tearDownAndroidLog() {
        unmockkStatic(android.util.Log::class)
    }

    @Test
    fun `given active enhancement and no usb dac when selecting sink then platform output remains available`() {
        val format = enhancedFormat()
        val sueStage = mockk<SueStage>()
        val platformSink = mockk<AudiophileOutputSink>()

        every { sueStage.isActive } returns true
        every { usbAudioSinkFactory.currentUsbDeviceState() } returns UsbAudioDeviceState()
        every { usbAudioSinkFactory.create(format) } returns platformSink

        val selected = router.createSinkForTrackFormat(
            format = format,
            dsdPlaybackContext = null,
            sourcePath = "/proc/self/fd/42",
            sueStage = sueStage,
        )

        assertSame(platformSink, selected)
        verify(exactly = 1) { usbAudioSinkFactory.create(format) }
        verify(exactly = 0) { usbAudioSinkFactory.createLibusbPcmEnhancedSink(any()) }
        verify(exactly = 0) { usbAudioSinkFactory.createLibusbPcmSink(any(), any()) }
    }

    @Test
    fun `given active enhancement and libusb dac when selecting sink then enhanced usb transport is retained`() {
        val format = enhancedFormat()
        val sueStage = mockk<SueStage>()
        val usbState = mockk<UsbAudioDeviceState>()
        val enhancedSink = mockk<LibusbPcmEnhancedSink>()

        every { sueStage.isActive } returns true
        every { usbState.isLibusbReady } returns true
        every { usbAudioSinkFactory.currentUsbDeviceState() } returns usbState
        every { usbAudioSinkFactory.createLibusbPcmEnhancedSink(format) } returns enhancedSink

        val selected = router.createSinkForTrackFormat(
            format = format,
            dsdPlaybackContext = null,
            sourcePath = "/proc/self/fd/42",
            sueStage = sueStage,
        )

        assertSame(enhancedSink, selected)
        verify(exactly = 1) { usbAudioSinkFactory.createLibusbPcmEnhancedSink(format) }
        verify(exactly = 0) { usbAudioSinkFactory.create(any()) }
        verify(exactly = 0) { usbAudioSinkFactory.createLibusbPcmSink(any(), any()) }
    }

    @Test
    fun `given no enhancement and libusb dac when selecting sink then the native pump gets the untouched format`() {
        val format = sourceFormat()
        val nativePump = mockk<LibusbPcmAudioSink>()
        givenLibusbDac()
        every { usbAudioSinkFactory.createLibusbPcmSink(format, SOURCE_PATH) } returns nativePump

        val selected = router.createSinkForTrackFormat(format, dsdPlaybackContext = null, sourcePath = SOURCE_PATH)

        assertSame(nativePump, selected)
        verify(exactly = 1) { usbAudioSinkFactory.createLibusbPcmSink(format, SOURCE_PATH) }
        verify(exactly = 0) { usbAudioSinkFactory.createLibusbPcmEnhancedSink(any()) }
        verify(exactly = 0) { usbAudioSinkFactory.create(any()) }
    }

    @Test
    fun `given an enhancement that failed to start and libusb dac when selecting sink then the native pump is used`() {
        val format = sourceFormat()
        val nativePump = mockk<LibusbPcmAudioSink>()
        val sueStage = mockk<SueStage> { every { isActive } returns false }
        givenLibusbDac()
        every { usbAudioSinkFactory.createLibusbPcmSink(format, SOURCE_PATH) } returns nativePump

        assertSame(nativePump, router.createSinkForTrackFormat(format, null, SOURCE_PATH, sueStage))
    }

    @Test
    fun `given no enhancement and no usb dac when selecting sink then platform output gets the untouched format`() {
        val format = sourceFormat()
        val platformSink = mockk<AudiophileOutputSink>()
        every { usbAudioSinkFactory.currentUsbDeviceState() } returns UsbAudioDeviceState()
        every { usbAudioSinkFactory.create(format) } returns platformSink

        assertSame(platformSink, router.createSinkForTrackFormat(format, null, SOURCE_PATH))
        verify(exactly = 1) { usbAudioSinkFactory.create(format) }
    }

    @Test
    fun `given a libusb dac but no source path when selecting sink then platform output is used`() {
        val format = sourceFormat()
        val platformSink = mockk<AudiophileOutputSink>()
        givenLibusbDac()
        every { usbAudioSinkFactory.create(format) } returns platformSink

        assertSame(platformSink, router.createSinkForTrackFormat(format, null, sourcePath = null))
    }

    @Test
    fun `given native dsd and libusb dac when selecting sink then the dsd transport is used`() {
        val dsdSink = mockk<LibusbDsdAudioSink>()
        val context = DsdPlaybackContext(
            sourceRate = DsdRate.DSD64,
            effectiveRate = DsdRate.DSD64,
            outputMode = DsdOutputMode.NativeDsd(DsdRate.DSD64),
            sourceFormat = "DSF",
            dopPcmRate = null,
            dopEncoder = null,
        )
        givenLibusbDac()
        every { usbAudioSinkFactory.createLibusbDsdSink(DsdRate.DSD64, SOURCE_PATH) } returns dsdSink

        assertSame(dsdSink, router.createSinkForTrackFormat(sourceFormat(), context, SOURCE_PATH))
    }

    private fun givenLibusbDac() {
        val usbState = mockk<UsbAudioDeviceState> { every { isLibusbReady } returns true }
        every { usbAudioSinkFactory.currentUsbDeviceState() } returns usbState
    }

    private fun sourceFormat(): AudioFormatInfo = AudioFormatInfo(
        sampleRateHz = 44_100,
        channelCount = 2,
        sourceBitDepth = 24,
        androidPcmEncoding = AudioFormat.ENCODING_PCM_32BIT,
        bytesPerSample = 4,
        durationMs = 0L,
        bitrateKbps = 0,
        codec = AudioCodec.FLAC,
    )

    private fun enhancedFormat(): AudioFormatInfo = AudioFormatInfo(
        sampleRateHz = 96_000,
        channelCount = 2,
        sourceBitDepth = 32,
        androidPcmEncoding = AudioFormat.ENCODING_PCM_FLOAT,
        bytesPerSample = Float.SIZE_BYTES,
        durationMs = 0L,
        bitrateKbps = 256,
        codec = AudioCodec.AAC,
    )

    private companion object {
        const val SOURCE_PATH = "/proc/self/fd/42"
    }
}
