package com.androidexpert35.audiophilemusicplayer.data.playback.service

import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.SessionCommand

/** Defines Media3 commands shared by the playback notification and app controller. */
internal object PlaybackSessionCommands {
    private const val ACTION_RELEASE_USB_AUDIO =
        "com.androidexpert35.audiophilemusicplayer.command.RELEASE_USB_AUDIO"
    private const val ACTION_MARK_USB_STUTTER =
        "com.androidexpert35.audiophilemusicplayer.command.MARK_USB_STUTTER"

    /** Releases the active exclusive DAC session while preserving queue and playhead. */
    val releaseUsbAudio = SessionCommand(ACTION_RELEASE_USB_AUDIO, Bundle.EMPTY)

    /** Captures the USB transport history around an audible stutter. */
    val markUsbStutter = SessionCommand(ACTION_MARK_USB_STUTTER, Bundle.EMPTY)

    /** Builds the persistent notification action for releasing the active DAC. */
    fun releaseUsbAudioButton(displayName: String): CommandButton =
        CommandButton.Builder(CommandButton.ICON_VOLUME_OFF)
            .setDisplayName(displayName)
            .setSessionCommand(releaseUsbAudio)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    /** Builds the debug-only marker action in the playback notification. */
    fun markUsbStutterButton(displayName: String): CommandButton =
        CommandButton.Builder(CommandButton.ICON_FLAG_UNFILLED)
            .setDisplayName(displayName)
            .setSessionCommand(markUsbStutter)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()
}
