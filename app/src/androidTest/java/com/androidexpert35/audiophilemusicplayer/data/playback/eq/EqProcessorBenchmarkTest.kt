package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import android.os.Process
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/**
 * Cost gate for keeping the equalizer in Kotlin: the heaviest realistic stream must leave the
 * audio thread idle at least 90% of the time, on the slowest cores of the phone.
 */
@RunWith(AndroidJUnit4::class)
class EqProcessorBenchmarkTest {

    @Test
    fun oneSecondOf192kHzStereoWithEightBandsTakesLessThan100Ms() = assertCost("steady") { _, _ -> }

    /** The worst the listener can cause: every band gliding, with a new target on each display frame. */
    @Test
    fun theSameSecondWhileTheCurveIsDraggedTakesLessThan100Ms() = assertCost("dragging") { processor, chunk ->
        if (chunk % 2 == 0) processor.setTarget(settings(gainDb = 3f + (chunk / 2) % 8))
    }

    private fun settings(gainDb: Float) =
        EqRuntimeSettings(EqCurve(List(8) { EqBand(it, EqFilterType.PEAK, 60f * (1 shl it), gainDb, 1f) }))

    private fun assertCost(name: String, beforeChunk: (EqProcessor, Int) -> Unit) {
        // Background priority puts the thread in the cpuset that holds only the efficiency cores.
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val processor = EqProcessor(RATE, CHANNELS).apply { setTarget(settings(gainDb = 3f)) }
        val random = Random(1)
        val source = FloatArray(CHUNK_FRAMES * CHANNELS) { random.nextFloat() - 0.5f }
        val chunk = FloatArray(source.size)

        fun secondOfAudioMs(): Double {
            val start = System.nanoTime()
            repeat(RATE / CHUNK_FRAMES) { index ->
                beforeChunk(processor, index)
                source.copyInto(chunk)
                processor.process(chunk, CHUNK_FRAMES)
            }
            return (System.nanoTime() - start) / 1e6
        }

        repeat(WARM_UP_RUNS) { secondOfAudioMs() }
        val median = List(MEASURED_RUNS) { secondOfAudioMs() }.sorted()[MEASURED_RUNS / 2]
        Log.i("EqBenchmark", "1 s of 192 kHz stereo, 8 bands, $name: $median ms")
        assertTrue("$name took $median ms", median < 100)
    }

    private companion object {
        const val RATE = 192_000
        const val CHANNELS = 2
        const val CHUNK_FRAMES = 1_920
        const val WARM_UP_RUNS = 5
        const val MEASURED_RUNS = 11
    }
}
