package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * Secondary player actions rendered as **Liquid Glass** chips.
 *
 * Each chip is frosted glass over the player background, with a refracting rim, a soft
 * shadow, and the same press swell and glow as the transport buttons, so the chips read
 * as the same material as the control card.
 *
 * @param isQueueEnabled Whether the queue action should be enabled.
 * @param isLyricsEnabled Whether the lyrics action should be enabled.
 * @param isDestinationEnabled Whether the contextual navigation action should be enabled.
 * @param onQueueClick Callback opening the playback queue.
 * @param onLyricsClick Callback opening the lyrics sheet.
 * @param onDestinationClick Callback opening the album/artist destination chooser.
 * @param backdrop Player background the chips sample; must not contain this row.
 * @param modifier Optional [Modifier] for the root container.
 */
@Composable
internal fun PlayerContextActionsRow(
    modifier: Modifier = Modifier,
    isQueueEnabled: Boolean,
    isLyricsEnabled: Boolean,
    isDestinationEnabled: Boolean,
    onQueueClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onDestinationClick: () -> Unit,
    backdrop: Backdrop,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassActionChip(
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = stringResource(R.string.cd_open_playback_queue),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            },
            label = stringResource(R.string.player_queue_action),
            enabled = isQueueEnabled,
            backdrop = backdrop,
            onClick = onQueueClick
        )
        GlassActionChip(
            icon = {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = stringResource(R.string.cd_open_lyrics),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            },
            label = stringResource(R.string.player_lyrics_action),
            enabled = isLyricsEnabled,
            backdrop = backdrop,
            onClick = onLyricsClick
        )
        GlassActionChip(
            icon = {
                Icon(
                    imageVector = Icons.Filled.Explore,
                    contentDescription = stringResource(R.string.cd_open_track_destinations),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            },
            label = stringResource(R.string.player_go_to_action),
            enabled = isDestinationEnabled,
            backdrop = backdrop,
            onClick = onDestinationClick
        )
    }
}

/**
 * Liquid Glass action chip matching the player control card material.
 *
 * @param icon Leading icon composable.
 * @param label Text label displayed next to the icon.
 * @param enabled Whether the chip is interactive.
 * @param backdrop Player background sampled by the chip glass.
 * @param onClick Callback when the chip is tapped.
 */
@Composable
private fun GlassActionChip(
    icon: @Composable () -> Unit,
    label: String,
    enabled: Boolean,
    backdrop: Backdrop,
    onClick: () -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.45f

    LiquidGlassButton(
        onClick = onClick,
        backdrop = backdrop,
        shape = MaterialTheme.shapes.large,
        enabled = enabled,
        surfaceColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = LiquidGlassTokens.TintAlpha),
        blurRadius = LiquidGlassTokens.PanelBlur,
        castShadow = true
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .alpha(contentAlpha),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                icon()
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF101114)
@Composable
private fun PlayerContextActionsRowPreview() {
    AudiophileMusicPlayerTheme {
        val backdrop = rememberLayerBackdrop()
        Box {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .layerBackdrop(backdrop)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF3A1C71), Color(0xFFD76D77))))
            )
            PlayerContextActionsRow(
                isQueueEnabled = true,
                isLyricsEnabled = true,
                isDestinationEnabled = false,
                onQueueClick = {},
                onLyricsClick = {},
                onDestinationClick = {},
                backdrop = backdrop,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
