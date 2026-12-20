package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.glassCapsule
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack

/**
 * Keeps back navigation accessible over the scrolling artist portrait.
 *
 * @param onBack Returns to the previous destination.
 * @param modifier Positions the capsule below the system status bar.
 */
@Composable
internal fun ArtistEditorialBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    // Keep contrast safe even when the pinned button scrolls over a bright album cover.
    val scrim = AudiophileBlack.copy(alpha = 0.78f)
    val foreground = remember(scrim) { artworkContrastForeground(scrim) }
    Box(
        modifier = modifier.size(LibraryEditorialTokens.HeaderButtonSize)
            .clickable(role = Role.Button, onClick = onBack)
            .background(scrim, CircleShape)
            .glassCapsule(foreground),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.artist_description_back_content_description),
            tint = foreground,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ArtistEditorialBackButtonPreview() {
    AudiophileMusicPlayerTheme { ArtistEditorialBackButton({}) }
}
