package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow

/** Shares the activity's routing and hardware volume controls with the full player. */
internal class PlayerVolumeSource(
    val usbVolume: StateFlow<Int>,
    val isUsbActive: () -> Boolean,
    val isLocked: () -> Boolean,
    val setVolume: (Int) -> Unit
)

/** Previews and hosts without a volume controller show a disabled slider. */
internal val LocalPlayerVolumeSource = staticCompositionLocalOf<PlayerVolumeSource?> { null }
