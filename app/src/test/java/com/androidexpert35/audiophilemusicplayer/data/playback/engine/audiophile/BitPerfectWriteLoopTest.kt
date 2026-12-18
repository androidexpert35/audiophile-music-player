package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.os.Handler
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercises the audio queue across repeated DSP reloads, seeks and delayed retries. */
class BitPerfectWriteLoopTest {
    @Test
    fun `restarting playback cannot multiply pending writes or revive old retries`() {
        val queue = mutableListOf<Pair<Runnable, Long>>()
        val handler = mockk<Handler>()
        every { handler.postDelayed(any<Runnable>(), any<Long>()) } answers {
            queue.add(firstArg<Runnable>() to secondArg<Long>())
        }
        every { handler.removeCallbacks(any<Runnable>()) } answers {
            val callback = firstArg<Runnable>()
            queue.removeAll { it.first === callback }
            Unit
        }
        lateinit var loop: BitPerfectWriteLoop
        var writes = 0
        loop = BitPerfectWriteLoop(handler) {
            writes++
            loop.schedule(if (writes % 2 == 0) 10L else 0L)
        }
        loop.schedule()
        repeat(100) {
            queue.removeAt(0).first.run()
            loop.cancel()
            loop.schedule()
            loop.schedule()
            assertEquals(0L, queue.single().second)
        }
        assertEquals(100, writes)
        loop.cancel()
        assertTrue(queue.isEmpty())
    }

    @Test
    fun `PCM view shares the transport buffer and caps whole frames even after high rate playback`() {
        val buffers = BitPerfectTransportBuffers()
        val cd = AudioFormatInfo(44_100, 2, 16, 2, 2, 90_000L, 900, AudioCodec.FLAC)
        buffers.ensureFor(cd.copy(sampleRateHz = 384_000, channelCount = 8, bytesPerSample = 4), null)
        assertEquals(4096 * 32, buffers.pcmReadView.capacity())
        buffers.ensureFor(cd, null)
        assertEquals(882 * 4, buffers.pcmReadView.capacity())
        buffers.pcmReadView.putInt(0, 12345)
        assertEquals(12345, buffers.pcmBuffer.getInt(0))
        assertEquals(960, pcmBlockFrames(48_000))
    }
}
