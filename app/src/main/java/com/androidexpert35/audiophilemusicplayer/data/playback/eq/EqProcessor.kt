package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqResponse
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.isAudibleAt
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Applies the listener's equalizer curve to PCM audio, sample for sample and without latency.
 *
 * Every edit is glided or cross-faded, so the curve can be changed while music plays. A flat
 * curve returns the input unchanged.
 *
 * Not thread-safe by design: one owner calls everything from its audio thread, so [process]
 * needs no lock and allocates nothing.
 *
 * @param sampleRateHz Sample rate of the audio.
 * @param channelCount Number of interleaved channels.
 */
internal class EqProcessor(private val sampleRateHz: Int, private val channelCount: Int) {

    private val slots = Array(EqLimits.MAX_BANDS) { EqBandSlot(sampleRateHz, channelCount) }
    private val wet = DoubleArray(BLOCK_FRAMES * channelCount)
    private val dry = DoubleArray(BLOCK_FRAMES * channelCount)

    private val fadeStep = 1.0 / (FADE_SECONDS * sampleRateHz)
    private val glide = 1 - exp(-BLOCK_FRAMES / (FADE_SECONDS * sampleRateHz))
    private val limiterRelease = 1 - exp(-1 / (LIMITER_RELEASE_SECONDS * sampleRateHz))

    private var settings: EqRuntimeSettings? = null

    private var preampGain = 1.0
    private var preampTarget = 1.0

    /** Growth per frame of the attenuation factor (1 / gain) while the preamp is being lowered. */
    private var attenuationStep = 0.0

    /** Level of the original while comparing: the preamp plus the curve's average gain. */
    private var dryGain = 1.0
    private var dryTarget = 1.0

    /** 0 = equalized, 1 = original. */
    private var compareMix = 0.0
    private var compareTarget = 0.0

    private var limiterGain = 1.0

    /**
     * Moves towards new settings from the next processed frame.
     *
     * Cheap when nothing changed. The first call takes effect immediately.
     *
     * @param settings Settings to reach.
     */
    fun setTarget(settings: EqRuntimeSettings) {
        val previous = this.settings
        if (settings === previous) return
        this.settings = settings
        if (previous == null || settings.curve != previous.curve) {
            assignBands(settings.curve.bands)
            preampTarget = decibelsToGain(preampDb(settings))
            attenuationStep = max(0.0, 1 / preampTarget - 1 / preampGain) * fadeStep
        }
        compareTarget = if (settings.isComparing) 1.0 else 0.0
        if (settings.isComparing) {
            dryTarget = preampTarget * decibelsToGain(EqResponse.levelMatchDb(settings.curve.bands, sampleRateHz))
            // Nothing of the original is heard yet, so its level needs no glide.
            if (compareMix == 0.0) dryGain = dryTarget
        }
        if (previous == null) reset()
    }

    /**
     * Filters audio in place. One input frame gives exactly one output frame.
     *
     * @param samples Interleaved samples, full scale at 1.0; overwritten with the result.
     * @param frames Number of frames to process from the start of [samples].
     */
    fun process(samples: FloatArray, frames: Int) {
        var done = 0
        while (done < frames) {
            val count = min(BLOCK_FRAMES, frames - done)
            processBlock(samples, done * channelCount, count)
            done += count
        }
    }

    /** Forgets past audio and jumps to the current target, as needed after a seek. */
    fun reset() {
        for (slot in slots) slot.jumpToTarget()
        preampGain = preampTarget
        dryGain = dryTarget
        compareMix = compareTarget
        limiterGain = 1.0
    }

    /**
     * Gives every band a slot, keeping bands on the slot they already have.
     *
     * A removed band therefore fades out without disturbing the filters of the others.
     */
    private fun assignBands(bands: List<EqBand>) {
        val taken = BooleanArray(slots.size)
        val waiting = ArrayList<EqBand>()
        for (band in bands.take(slots.size)) {
            val index = slots.indices.firstOrNull { !taken[it] && slots[it].bandId == band.id }
            if (index == null) {
                waiting += band
            } else {
                taken[index] = true
                slots[index].setTarget(band, band.isAudibleAt(sampleRateHz))
            }
        }
        for (band in waiting) {
            // A silent slot starts at once; otherwise one that is fading out is reused after its fade.
            val index = slots.indices.firstOrNull { !taken[it] && slots[it].isSilent }
                ?: slots.indices.first { !taken[it] }
            taken[index] = true
            slots[index].setTarget(band, band.isAudibleAt(sampleRateHz))
        }
        for (index in slots.indices) if (!taken[index]) slots[index].release()
    }

    private fun preampDb(settings: EqRuntimeSettings): Double = when (val preamp = settings.curve.preamp) {
        EqPreamp.Auto -> EqResponse.autoPreampDb(settings.curve.bands, sampleRateHz)
        is EqPreamp.Manual -> preamp.db.toDouble()
    }

    private fun processBlock(samples: FloatArray, offset: Int, frames: Int) {
        val length = frames * channelCount
        for (i in 0 until length) {
            val sample = samples[offset + i]
            // One NaN or infinity would stay in the filter state forever.
            wet[i] = if (sample.isFinite()) sample.toDouble() else 0.0
        }
        val comparing = compareMix > 0.0 || compareTarget > 0.0
        if (comparing) wet.copyInto(dry, 0, 0, length)

        val blockGlide = if (frames == BLOCK_FRAMES) glide else glide * frames / BLOCK_FRAMES
        // The filters keep running while comparing, so returning to them is seamless.
        for (slot in slots) slot.process(wet, frames, blockGlide, fadeStep)

        val preampStart = preampGain
        // A band fading in raises the level linearly, so the attenuation factor grows linearly with it.
        // Any slower, and switching a band on would briefly sound louder than either setting.
        preampGain = if (preampTarget < preampGain) {
            max(preampTarget, 1 / (1 / preampGain + attenuationStep * frames))
        } else {
            // In decibels, like the gain of a band: the two then cancel out while both glide back.
            val next = preampTarget * (preampGain / preampTarget).pow(1 - blockGlide)
            if (preampTarget - next < 1e-5) preampTarget else next
        }
        applyGain(wet, frames, preampStart, preampGain)
        if (comparing) mixOriginal(frames, blockGlide)
        limitInto(samples, offset, frames)
    }

    private fun applyGain(buffer: DoubleArray, frames: Int, start: Double, end: Double) {
        if (start == 1.0 && end == 1.0) return
        val step = (end - start) / frames
        for (frame in 0 until frames) {
            val gain = if (frame == frames - 1) end else start + step * (frame + 1)
            for (i in frame * channelCount until (frame + 1) * channelCount) buffer[i] *= gain
        }
    }

    private fun mixOriginal(frames: Int, blockGlide: Double) {
        val dryStart = dryGain
        dryGain = approach(dryGain, dryTarget, blockGlide)
        applyGain(dry, frames, dryStart, dryGain)
        val mixStart = compareMix
        compareMix = moveLinearly(compareMix, compareTarget, fadeStep * frames)
        val step = (compareMix - mixStart) / frames
        for (frame in 0 until frames) {
            val mix = if (frame == frames - 1) compareMix else mixStart + step * (frame + 1)
            for (i in frame * channelCount until (frame + 1) * channelCount) wet[i] += mix * (dry[i] - wet[i])
        }
    }

    /**
     * Safety net against clipping: the automatic preamp bounds the frequency response, not every
     * waveform peak, and a manual preamp can exceed full scale. Leaves quieter audio untouched.
     */
    private fun limitInto(samples: FloatArray, offset: Int, frames: Int) {
        for (frame in 0 until frames) {
            val first = frame * channelCount
            var peak = 0.0
            for (i in first until first + channelCount) peak = max(peak, abs(wet[i]))
            var gain = limiterGain
            if (gain < 1.0) {
                gain += (1 - gain) * limiterRelease
                if (gain > LIMITER_UNITY) gain = 1.0
            }
            // All channels share one gain, so the stereo image does not move.
            if (peak * gain > 1.0) gain = 1 / peak
            limiterGain = gain
            if (gain == 1.0) {
                for (i in first until first + channelCount) samples[offset + i] = wet[i].toFloat()
            } else {
                for (i in first until first + channelCount) {
                    samples[offset + i] = (wet[i] * gain).toFloat().coerceIn(-1f, 1f)
                }
            }
        }
    }

    private companion object {
        /** Duration of every glide and cross-fade: too fast to notice, too slow to click. */
        const val FADE_SECONDS = 0.020
        const val LIMITER_RELEASE_SECONDS = 0.050
        const val LIMITER_UNITY = 0.99999
        const val BLOCK_FRAMES = EqBandSlot.BLOCK_FRAMES
    }
}

/** Converts decibels to a linear gain; exactly 1 at 0 dB. */
internal fun decibelsToGain(decibels: Double): Double = 10.0.pow(decibels / 20)

/** One step of an exponential glide that lands exactly on [target] once the rest is inaudible. */
internal fun approach(current: Double, target: Double, amount: Double): Double {
    val next = current + (target - current) * amount
    return if (abs(target - next) < 1e-5) target else next
}

/** One step of a constant-speed fade that never overshoots [target]. */
internal fun moveLinearly(current: Double, target: Double, step: Double): Double =
    if (current < target) min(target, current + step) else max(target, current - step)
