package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Small pill-shaped drag indicator displayed at the top of the player sheet.
 *
 * Signals that the sheet can be swiped down to dismiss: 36 × 4 dp, 2 dp corners,
 * `onSurface` at 35 % opacity. Purely decorative (the chevron button in
 * [PlayerHeader] is the accessible dismiss action).
 *
 * @param modifier Optional [Modifier] applied to the pill shape.
 */
@Composable
internal fun PlayerDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = PlayerLayoutTokens.HandleWidth, height = PlayerLayoutTokens.HandleHeight)
            .background(
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = HANDLE_ALPHA),
                shape = RoundedCornerShape(2.dp)
            )
    )
}

private const val HANDLE_ALPHA = 0.35f
