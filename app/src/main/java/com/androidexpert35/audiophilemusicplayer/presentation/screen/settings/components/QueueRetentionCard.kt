package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Card controlling whether task removal from recents clears the active playback queue, drawn as
 * a [SettingsToggleCard].
 *
 * @param enabled Whether task removal also clears the queue.
 * @param onToggle Invoked with the new queue-retention policy.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
internal fun QueueRetentionCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsToggleCard(
        title = stringResource(R.string.settings_clear_queue_on_exit_title),
        description = stringResource(R.string.settings_clear_queue_on_exit_description),
        checked = enabled,
        onCheckedChange = onToggle,
        modifier = modifier,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun QueueRetentionCardPreview() {
    AudiophileMusicPlayerTheme {
        QueueRetentionCard(enabled = true, onToggle = {})
    }
}
