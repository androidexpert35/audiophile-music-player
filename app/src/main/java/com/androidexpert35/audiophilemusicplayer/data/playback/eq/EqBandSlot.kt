package com.androidexpert35.audiophilemusicplayer.data.playback.eq

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * One filter of [EqProcessor], with its own state for every channel.
 *
 * It is a trapezoidal state-variable filter: same response as the RBJ biquad, but it stays
 * stable while its parameters move. Changes that cannot be glided (a new type, another band
 * taking the slot) fade the filter out, swap it with a clean state, and fade it back in.
 *
 * @param sampleRateHz Sample rate of the audio.
 * @param channelCount Number of interleaved channels.
 */
internal class EqBandSlot(private val sampleRateHz: Int, private val channelCount: Int) {

    /** Band this slot belongs to, also while an older filter is still fading out of it. */
    var bandId: Int = NO_BAND
        private set

    /** Whether the slot is neither heard nor about to be. */
    val isSilent: Boolean get() = mix == 0.0 && !isWanted

    private var isWanted = false
    private var wantedType = EqFilterType.PEAK
    private var targetLogFrequency = 0.0
    private var targetGainDb = 0.0
    private var targetLogQ = 0.0

    // What is being heard now, which lags behind what is wanted.
    private var runningBandId = NO_BAND
    private var type = EqFilterType.PEAK
    private var logFrequency = 0.0
    private var gainDb = 0.0
    private var logQ = 0.0

    /** 0 = bypassed, 1 = filter fully heard. */
    private var mix = 0.0

    /** Whether the running filter is another band's or type's and must fade out first. */
    private val needsSwap: Boolean get() = runningBandId != bandId || type != wantedType

    private val state1 = DoubleArray(channelCount)
    private val state2 = DoubleArray(channelCount)

    // Coefficients reached at the end of the last block.
    private var a1 = 0.0
    private var a2 = 0.0
    private var a3 = 0.0
    private var m0 = 1.0
    private var m1 = 0.0
    private var m2 = 0.0

    /**
     * Sets what the slot should sound like.
     *
     * @param band Band that owns the slot from now on.
     * @param isAudible Whether the band contributes at this sample rate.
     */
    fun setTarget(band: EqBand, isAudible: Boolean) {
        bandId = band.id
        isWanted = isAudible
        // An inaudible band fades out as it was, or its last moments would sweep to the new values.
        if (!isAudible) return
        wantedType = band.type
        targetLogFrequency = ln(band.frequencyHz.toDouble())
        targetGainDb = band.gainDb.toDouble()
        targetLogQ = ln(band.q.toDouble())
    }

    /** Fades the slot out because its band was removed. */
    fun release() {
        bandId = NO_BAND
        isWanted = false
    }

    /** Clears past audio and starts at the target with no fade. */
    fun jumpToTarget() {
        if (isWanted) {
            startWantedFilter()
            mix = 1.0
        } else {
            mix = 0.0
        }
    }

    /**
     * Filters one block in place.
     *
     * @param buffer Interleaved samples.
     * @param frames Frames in the block, at most [BLOCK_FRAMES].
     * @param glide Share of the remaining distance that gliding parameters cover in this block.
     * @param fadeStep Change of the wet/dry mix per frame.
     */
    fun process(buffer: DoubleArray, frames: Int, glide: Double, fadeStep: Double) {
        if (mix == 0.0) {
            if (!isWanted) return
            startWantedFilter()
        }
        val mixStart = mix
        mix = moveLinearly(mix, if (isWanted && !needsSwap) 1.0 else 0.0, fadeStep * frames)
        val isGliding = !needsSwap && isWanted &&
            (logFrequency != targetLogFrequency || gainDb != targetGainDb || logQ != targetLogQ)
        if (isGliding || mixStart != 1.0 || mix != 1.0) {
            processMoving(buffer, frames, mixStart, if (isGliding) glide else 0.0)
        } else {
            processSteady(buffer, frames)
        }
        flushTinyStates()
    }

    private fun startWantedFilter() {
        state1.fill(0.0)
        state2.fill(0.0)
        runningBandId = bandId
        type = wantedType
        logFrequency = targetLogFrequency
        gainDb = targetGainDb
        logQ = targetLogQ
        updateCoefficients()
    }

    private fun processSteady(buffer: DoubleArray, frames: Int) {
        val a1 = a1
        val a2 = a2
        val a3 = a3
        val m0 = m0
        val m1 = m1
        val m2 = m2
        val end = frames * channelCount
        for (channel in 0 until channelCount) {
            var s1 = state1[channel]
            var s2 = state2[channel]
            var i = channel
            while (i < end) {
                val input = buffer[i]
                val v3 = input - s2
                val v1 = a1 * s1 + a2 * v3
                val v2 = s2 + a2 * s1 + a3 * v3
                s1 = 2 * v1 - s1
                s2 = 2 * v2 - s2
                buffer[i] = m0 * input + m1 * v1 + m2 * v2
                i += channelCount
            }
            state1[channel] = s1
            state2[channel] = s2
        }
    }

    /** Same filter with coefficients and mix interpolated per frame, so no block edge is audible. */
    private fun processMoving(buffer: DoubleArray, frames: Int, mixStart: Double, glide: Double) {
        val startA1 = a1
        val startA2 = a2
        val startA3 = a3
        val startM0 = m0
        val startM1 = m1
        val startM2 = m2
        if (glide > 0.0) {
            logFrequency = approach(logFrequency, targetLogFrequency, glide)
            gainDb = approach(gainDb, targetGainDb, glide)
            logQ = approach(logQ, targetLogQ, glide)
            updateCoefficients()
        }
        for (channel in 0 until channelCount) {
            var s1 = state1[channel]
            var s2 = state2[channel]
            for (frame in 0 until frames) {
                val t = (frame + 1.0) / frames
                val a1 = startA1 + (a1 - startA1) * t
                val a2 = startA2 + (a2 - startA2) * t
                val a3 = startA3 + (a3 - startA3) * t
                val i = frame * channelCount + channel
                val input = buffer[i]
                val v3 = input - s2
                val v1 = a1 * s1 + a2 * v3
                val v2 = s2 + a2 * s1 + a3 * v3
                s1 = 2 * v1 - s1
                s2 = 2 * v2 - s2
                val output = (startM0 + (m0 - startM0) * t) * input +
                    (startM1 + (m1 - startM1) * t) * v1 +
                    (startM2 + (m2 - startM2) * t) * v2
                buffer[i] = input + (mixStart + (mix - mixStart) * t) * (output - input)
            }
            state1[channel] = s1
            state2[channel] = s2
        }
    }

    /** Silence would otherwise decay into denormals, which are very slow on some CPUs. */
    private fun flushTinyStates() {
        for (channel in 0 until channelCount) {
            if (abs(state1[channel]) < TINY_STATE) state1[channel] = 0.0
            if (abs(state2[channel]) < TINY_STATE) state2[channel] = 0.0
        }
    }

    /** Simper's trapezoidal SVF: https://cytomic.com/files/dsp/SvfLinearTrapOptimised2.pdf */
    private fun updateCoefficients() {
        val a = 10.0.pow(gainDb / 40)
        val damping = exp(-logQ)
        var g = tan(PI * exp(logFrequency) / sampleRateHz)
        var k = damping
        when (type) {
            EqFilterType.PEAK -> {
                k = damping / a
                m0 = 1.0
                m1 = k * (a * a - 1)
                m2 = 0.0
            }
            EqFilterType.LOW_SHELF -> {
                g /= sqrt(a)
                m0 = 1.0
                m1 = k * (a - 1)
                m2 = a * a - 1
            }
            EqFilterType.HIGH_SHELF -> {
                g *= sqrt(a)
                m0 = a * a
                m1 = k * (1 - a) * a
                m2 = 1 - a * a
            }
            EqFilterType.HIGH_PASS -> {
                m0 = 1.0
                m1 = -k
                m2 = -1.0
            }
            EqFilterType.LOW_PASS -> {
                m0 = 0.0
                m1 = 0.0
                m2 = 1.0
            }
        }
        a1 = 1 / (1 + g * (g + k))
        a2 = g * a1
        a3 = g * a2
    }

    internal companion object {
        /** Frames between two parameter updates. */
        const val BLOCK_FRAMES = 32
        const val NO_BAND = Int.MIN_VALUE
        private const val TINY_STATE = 1e-15
    }
}
