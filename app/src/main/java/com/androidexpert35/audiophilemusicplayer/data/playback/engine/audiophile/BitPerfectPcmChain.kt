package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import android.media.AudioFormat
import android.util.Log
import com.androidexpert35.audiophilemusicplayer.data.playback.native_.AudioFormatInfo
import java.nio.ByteBuffer

private const val TAG = "AudiophileEngine"

/**
 * Runs one decoded chunk through the active processing stages, in order: enhancement, then equalizer.
 *
 * Without stages the decoder's buffer is returned as it is, byte for byte.
 *
 * @param pcmBuffer Decoder output, starting at index 0.
 * @param read      Number of valid bytes in [pcmBuffer].
 * @param format    Decoded source format for the current track.
 * @param sueStage  Enhancement stage of the current track, or `null`.
 * @param eqStage   Equalizer stage of the current track, or `null` when the equalizer is off.
 * @return The chunk to write, or `null` while the enhancement stage is still warming up.
 */
internal fun preparePcmWritePayload(
    pcmBuffer: ByteBuffer,
    read: Int,
    format: AudioFormatInfo,
    sueStage: SueStage?,
    eqStage: EqStage?,
): PcmWritePayload? {
    pcmBuffer.position(0)
    pcmBuffer.limit(read)
    val sourceFrames = read / format.bytesPerFrame

    if (sueStage != null && sueStage.isActive) {
        val sueFrames = sueStage.process(pcmBuffer, sourceFrames)
        if (sueFrames > 0) return sueStage.outputPayload(sueFrames, eqStage)
        if (sueFrames == 0) return null
        Log.w(TAG, "SUE stage error (result=$sueFrames) — bypassing enhancement for this chunk")
    }

    if (eqStage == null) return PcmWritePayload(pcmBuffer, pcmBuffer.limit())
    if (eqStage.sampleRateHz == format.sampleRateHz) {
        eqStage.process(pcmBuffer, format.androidPcmEncoding, sourceFrames)
    } else {
        // The enhancer was also converting the rate. Its input would play at the wrong speed and
        // pitch, which is worse than a short silence.
        eqStage.processSilence((sourceFrames.toLong() * eqStage.sampleRateHz / format.sampleRateHz).toInt())
    }
    return PcmWritePayload(eqStage.outputBuffer, eqStage.outputBuffer.limit())
}

/**
 * Collects the notes still inside the enhancement stage when a track ends.
 *
 * The equalizer holds nothing back, but the enhancer's tail must pass through it like the rest.
 *
 * @param sueStage Enhancement stage of the ending track, or `null`.
 * @param eqStage  Equalizer stage of the ending track, or `null`.
 * @return The tail to write, or `null` when there is none.
 */
internal fun drainPcmTail(sueStage: SueStage?, eqStage: EqStage?): PcmWritePayload? {
    if (sueStage == null || !sueStage.isActive) return null
    val tailFrames = sueStage.flush()
    return if (tailFrames > 0) sueStage.outputPayload(tailFrames, eqStage) else null
}

private fun SueStage.outputPayload(frames: Int, eqStage: EqStage?): PcmWritePayload {
    if (eqStage == null) return PcmWritePayload(outputBuffer, outputBuffer.limit())
    eqStage.process(outputBuffer, AudioFormat.ENCODING_PCM_FLOAT, frames)
    return PcmWritePayload(eqStage.outputBuffer, eqStage.outputBuffer.limit())
}
