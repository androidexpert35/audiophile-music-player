package com.androidexpert35.audiophilemusicplayer.data.playback.engine.standard

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqProcessor
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.EqRuntimeHolder
import com.androidexpert35.audiophilemusicplayer.data.playback.eq.moveLinearly
import java.nio.ByteBuffer
import kotlin.math.floor

/**
 * Applies the listener's equalizer inside the Standard engine.
 *
 * Stays in the pipeline while the equalizer is off, copying the audio byte for byte. The switch
 * therefore works in the middle of a song, with a short cross-fade and without a flush.
 *
 * Runs on ExoPlayer's playback thread only.
 *
 * @param eqRuntime The listener's equalizer, read once per chunk.
 */
@OptIn(UnstableApi::class)
internal class EqAudioProcessor(private val eqRuntime: EqRuntimeHolder) : BaseAudioProcessor() {

    private var processor: EqProcessor? = null
    private var processorFormat = AudioProcessor.AudioFormat.NOT_SET
    private var samples = FloatArray(0)

    /** 0 = original, 1 = equalized. */
    private var wetMix = 0.0
    private var fadeStep = 1.0
    private var hasReachedEnd = false
    private var noise = NOISE_SEED

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)
        val isEnabled = eqRuntime.isEnabled
        val processor = processor
        if (processor == null || (!isEnabled && wetMix == 0.0)) {
            output.put(inputBuffer)
        } else {
            equalize(processor, isEnabled, inputBuffer, output)
            inputBuffer.position(inputBuffer.limit())
        }
        output.flip()
    }

    override fun onQueueEndOfStream() {
        hasReachedEnd = true
    }

    /**
     * Prepares for the audio that follows a seek or a track change.
     *
     * A flush after the end of a track with the same format is a gapless join: the filters keep
     * running, because clearing them would click between two connected tracks. A seek during the
     * last buffered moments of a track looks the same and keeps them too; the leftover of the old
     * audio is a few milliseconds of filter ringing.
     */
    override fun onFlush(streamMetadata: StreamMetadata) {
        val isGaplessJoin = hasReachedEnd && processor != null && inputAudioFormat == processorFormat
        hasReachedEnd = false
        if (isGaplessJoin || inputAudioFormat == AudioProcessor.AudioFormat.NOT_SET) return
        val current = processor?.takeIf { inputAudioFormat == processorFormat }
            ?: EqProcessor(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        current.setTarget(eqRuntime.settings)
        current.reset()
        processor = current
        processorFormat = inputAudioFormat
        fadeStep = 1 / (FADE_SECONDS * inputAudioFormat.sampleRate)
        wetMix = if (eqRuntime.isEnabled) 1.0 else 0.0
    }

    override fun onReset() {
        processor = null
        processorFormat = AudioProcessor.AudioFormat.NOT_SET
        samples = FloatArray(0)
        hasReachedEnd = false
    }

    private fun equalize(processor: EqProcessor, isEnabled: Boolean, input: ByteBuffer, output: ByteBuffer) {
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val channelCount = inputAudioFormat.channelCount
        val start = input.position()
        val frames = input.remaining() / inputAudioFormat.bytesPerFrame
        val count = frames * channelCount
        if (samples.size < count) samples = FloatArray(count)
        for (i in 0 until count) samples[i] = input.sampleAt(start, i, isFloat)

        processor.setTarget(eqRuntime.settings)
        // Switched on just now: audio from before the last switch-off must not ring into this.
        if (wetMix == 0.0) processor.reset()
        processor.process(samples, frames)

        val target = if (isEnabled) 1.0 else 0.0
        for (frame in 0 until frames) {
            wetMix = moveLinearly(wetMix, target, fadeStep)
            for (i in frame * channelCount until (frame + 1) * channelCount) {
                if (wetMix == 0.0 && !isFloat) {
                    // The fade-out is over inside this chunk: untouched samples need no dither.
                    output.putShort(input.getShort(start + i * Short.SIZE_BYTES))
                    continue
                }
                var sample = samples[i]
                if (wetMix < 1.0) {
                    val original = input.sampleAt(start, i, isFloat)
                    sample = (original + wetMix * (sample - original)).toFloat()
                }
                if (isFloat) output.putFloat(sample) else output.putShort(toDithered16Bit(sample))
            }
        }
    }

    private fun ByteBuffer.sampleAt(start: Int, index: Int, isFloat: Boolean): Float =
        if (isFloat) getFloat(start + index * Float.SIZE_BYTES) else getShort(start + index * Short.SIZE_BYTES) / FULL_SCALE_16

    /** Rounds to 16 bits with triangular noise, so quiet passages fade into hiss, not distortion. */
    private fun toDithered16Bit(sample: Float): Short =
        floor(sample * FULL_SCALE_16 + nextNoise() + nextNoise() + 0.5f)
            .coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat())
            .toInt().toShort()

    /** Next value of an allocation-free xorshift generator, evenly spread between -0.5 and 0.5. */
    private fun nextNoise(): Float {
        noise = noise xor (noise shl 13)
        noise = noise xor (noise ushr 17)
        noise = noise xor (noise shl 5)
        return noise * NOISE_SCALE
    }

    private companion object {
        const val FADE_SECONDS = 0.020
        const val FULL_SCALE_16 = 32_768f

        /** Any non-zero value works. */
        const val NOISE_SEED = 0x2545F491
        const val NOISE_SCALE = 1f / 4_294_967_296f
    }
}
