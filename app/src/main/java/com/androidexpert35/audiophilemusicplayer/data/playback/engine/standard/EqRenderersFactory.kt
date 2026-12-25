package com.androidexpert35.audiophilemusicplayer.data.playback.engine.standard

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * Puts the listener's equalizer into ExoPlayer's audio output; everything else stays the default.
 *
 * @param context Application context.
 * @param equalizer Processor to run on the decoded audio.
 */
@OptIn(UnstableApi::class)
internal class EqRenderersFactory(
    context: Context,
    private val equalizer: AudioProcessor,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
        .setAudioProcessors(arrayOf(equalizer))
        .build()
}
