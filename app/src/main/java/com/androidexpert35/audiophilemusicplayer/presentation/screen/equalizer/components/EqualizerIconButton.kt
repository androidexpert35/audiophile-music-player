package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface

/** Icon button of the equalizer, never smaller than the minimum touch target. */
@Composable
internal fun EqualizerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    fill: Color = Color.Transparent,
    outline: Color = Color.Transparent,
    tint: Color = AudiophileOnSurface,
) {
    Box(
        modifier = modifier
            .size(LocalMinimumInteractiveComponentSize.current)
            .alpha(if (isEnabled) 1f else EqualizerTokens.DisabledAlpha)
            .clip(shape)
            .background(fill)
            .border(1.dp, outline, shape)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(EqualizerTokens.IconSize), tint = tint)
    }
}
