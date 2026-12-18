package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Gives listeners one fine-grained volume control for the active player output.
 *
 * Direct libusb PCM uses the existing per-DAC software gain. Other routes use
 * Android's music stream volume. The native DSD path is locked because changing
 * either software level cannot attenuate its raw one-bit output.
 *
 * @param modifier Layout and input modifier applied to the row.
 */
@Composable
internal fun PlayerVolumeRow(modifier: Modifier = Modifier) {
    val source = LocalPlayerVolumeSource.current
    if (source == null) {
        PlayerVolumeTrack(modifier, PREVIEW_VOLUME, enabled = false, onValueChange = {})
        return
    }

    val level = if (source.isUsbActive()) {
        source.usbVolume.collectAsStateWithLifecycle().value
    } else {
        val context = LocalContext.current.applicationContext
        val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
        if (audioManager == null) return
        val observed by remember(context, audioManager) {
            observeMusicVolume(context, audioManager)
        }.collectAsStateWithLifecycle(initialValue = remember(audioManager) { readMusicVolumePct(audioManager) })
        observed
    }
    PlayerVolumeTrack(
        modifier = modifier,
        value = level / MAX_VOLUME_PCT.toFloat(),
        enabled = !source.isLocked(),
        onValueChange = { source.setVolume((it * MAX_VOLUME_PCT).roundToInt()) }
    )
}

@Composable
private fun PlayerVolumeTrack(
    modifier: Modifier,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val description = stringResource(R.string.cd_player_volume)
    val tint = Color.White.copy(alpha = if (enabled) 0.85f else 0.45f)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.VolumeDown, null, Modifier.size(20.dp), tint)
        PlayerSlider(
            value = value,
            enabled = enabled,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                .semantics { contentDescription = description }
        )
        Icon(Icons.Rounded.VolumeUp, null, Modifier.size(20.dp), tint)
    }
}

private fun observeMusicVolume(context: Context, audioManager: AudioManager) = callbackFlow {
    fun currentPct(): Int = readMusicVolumePct(audioManager)

    trySend(currentPct())
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_VOLUME_CHANGED) trySend(currentPct())
        }
    }
    context.registerReceiver(receiver, IntentFilter(ACTION_VOLUME_CHANGED), Context.RECEIVER_NOT_EXPORTED)
    awaitClose { context.unregisterReceiver(receiver) }
}.map { it.coerceIn(0, MAX_VOLUME_PCT) }.distinctUntilChanged()

private fun readMusicVolumePct(audioManager: AudioManager): Int {
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    if (max <= 0) return 0
    return (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max * MAX_VOLUME_PCT)
        .roundToInt().coerceIn(0, MAX_VOLUME_PCT)
}

private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
private const val MAX_VOLUME_PCT = 100
private const val PREVIEW_VOLUME = 0.6f
