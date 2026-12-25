package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqProcessor
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Applies the listener's equalizer as the last step before the Audiophile engine's output.
 *
 * Accepts every PCM layout the decoder can produce, as well as the output of [SueStage], and always
 * delivers float32 at the same rate: one frame in, one frame out, with no latency. Playhead, seek and
 * gapless arithmetic are therefore the same with and without it.
 *
 * While a track is loaded the stage keeps filtering even if the listener switches the equalizer off:
 * the output is a float one until the reload that follows the switch.
 *
 * Owned by the audio thread. Buffers grow when a larger chunk arrives, never per chunk.
 *
 * @property sampleRateHz Rate of the audio passing through, which is the rate of the sink.
 * @property channelCount Number of interleaved channels.
 * @property eqRuntime Where the listener's current curve is read from, once per chunk.
 */
internal class EqStage(
    val sampleRateHz: Int,
    val channelCount: Int,
    private val eqRuntime: EqRuntimeHolder,
) {
    private val processor = EqProcessor(sampleRateHz, channelCount)
    private var samples = FloatArray(INITIAL_FRAMES * channelCount)

    /** Equalized float32 audio of the last call, from position 0 to the limit. */
    var outputBuffer: ByteBuffer = allocateOutput(samples.size)
        private set

    /**
     * Creates a stage for the same channels at another rate, with its filters at rest.
     *
     * @param sampleRateHz Rate the new stage runs at.
     */
    fun atRate(sampleRateHz: Int): EqStage = EqStage(sampleRateHz, channelCount, eqRuntime)

    /**
     * Tells whether a track reaches this stage at the rate its sink was opened with.
     *
     * @param format Decoded format of the track.
     * @param sueStage Enhancement stage of the track, or `null`.
     */
    fun canFollow(format: AudioFormatInfo, sueStage: SueStage?): Boolean =
        sampleRateHz == carrierSampleRateHz(format, sueStage)

    /**
     * Equalizes one chunk into [outputBuffer].
     *
     * @param input Interleaved PCM starting at index 0, in native byte order. Left untouched.
     * @param encoding `AudioFormat.ENCODING_PCM_*` layout of [input].
     * @param frames Number of frames to read.
     */
    fun process(input: ByteBuffer, encoding: Int, frames: Int) {
        val count = prepare(frames)
        when (encoding) {
            AudioFormat.ENCODING_PCM_FLOAT ->
                for (i in 0 until count) samples[i] = input.getFloat(i * Float.SIZE_BYTES)
            AudioFormat.ENCODING_PCM_16BIT ->
                for (i in 0 until count) samples[i] = input.getShort(i * Short.SIZE_BYTES) / FULL_SCALE_16
            AudioFormat.ENCODING_PCM_24BIT_PACKED ->
                for (i in 0 until count) samples[i] = input.packed24At(i * PACKED_24_BYTES) / FULL_SCALE_24
            AudioFormat.ENCODING_PCM_32BIT ->
                for (i in 0 until count) samples[i] = input.getInt(i * Int.SIZE_BYTES) / FULL_SCALE_32
            else -> error("Unsupported PCM encoding $encoding")
        }
        equalize(frames, count)
    }

    /**
     * Fills [outputBuffer] with silence, for a chunk that exists only at another sample rate.
     *
     * @param frames Number of silent frames at [sampleRateHz].
     */
    fun processSilence(frames: Int) {
        val count = prepare(frames)
        samples.fill(0f, 0, count)
        equalize(frames, count)
    }

    /** Forgets past audio after a seek, so nothing from the old position rings into the new one. */
    fun reset() {
        processor.setTarget(eqRuntime.settings)
        processor.reset()
    }

    private fun equalize(frames: Int, count: Int) {
        processor.setTarget(eqRuntime.settings)
        processor.process(samples, frames)
        for (i in 0 until count) outputBuffer.putFloat(samples[i])
        outputBuffer.flip()
    }

    /** Makes room for a chunk and returns its number of samples. */
    private fun prepare(frames: Int): Int {
        val count = frames * channelCount
        if (samples.size < count) {
            samples = FloatArray(count)
            outputBuffer = allocateOutput(count)
        }
        outputBuffer.clear()
        return count
    }

    private fun allocateOutput(sampleCount: Int): ByteBuffer = ByteBuffer
        .allocateDirect(sampleCount * Float.SIZE_BYTES)
        .order(ByteOrder.nativeOrder())

    /** Reads a little-endian signed 24-bit sample; every ABI the app ships for is little-endian. */
    private fun ByteBuffer.packed24At(index: Int): Int =
        (get(index).toInt() and 0xFF) or
            ((get(index + 1).toInt() and 0xFF) shl 8) or
            (get(index + 2).toInt() shl 16)

    private companion object {
        const val INITIAL_FRAMES = 4_096
        const val PACKED_24_BYTES = 3
        const val FULL_SCALE_16 = 32_768f
        const val FULL_SCALE_24 = 8_388_608f
        const val FULL_SCALE_32 = 2_147_483_648f
    }
}
