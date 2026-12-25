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
    fun oneSecondOf192kHzStereoWithEightBandsTakesLessThan100Ms() {
        // Background priority puts the thread in the cpuset that holds only the efficiency cores.
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val bands = List(8) { EqBand(it, EqFilterType.PEAK, 60f * (1 shl it), 3f, 1f) }
        val processor = EqProcessor(RATE, CHANNELS).apply { setTarget(EqRuntimeSettings(EqCurve(bands))) }
        val random = Random(1)
        val source = FloatArray(CHUNK_FRAMES * CHANNELS) { random.nextFloat() - 0.5f }
        val chunk = FloatArray(source.size)

        fun secondOfAudioMs(): Double {
            val start = System.nanoTime()
            repeat(RATE / CHUNK_FRAMES) {
                source.copyInto(chunk)
                processor.process(chunk, CHUNK_FRAMES)
            }
            return (System.nanoTime() - start) / 1e6
        }

        repeat(WARM_UP_RUNS) { secondOfAudioMs() }
        val median = List(MEASURED_RUNS) { secondOfAudioMs() }.sorted()[MEASURED_RUNS / 2]
        Log.i("EqBenchmark", "1 s of 192 kHz stereo, 8 bands: $median ms")
        assertTrue("took $median ms", median < 100)
    }

    private companion object {
        const val RATE = 192_000
        const val CHANNELS = 2
        const val CHUNK_FRAMES = 1_920
        const val WARM_UP_RUNS = 5
        const val MEASURED_RUNS = 11
    }
}
