package com.androidexpert35.audiophilemusicplayer.data.playback.engine.audiophile

import java.nio.ByteBuffer

/**
 * One chunk of PCM ready for [AudiophileOutputSink.write].
 *
 * @property buffer Direct buffer holding the chunk from position 0.
 * @property bytesToWrite Number of valid bytes in [buffer].
 */
internal data class PcmWritePayload(
    val buffer: ByteBuffer,
    val bytesToWrite: Int,
)
