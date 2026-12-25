package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface

/** Outlined text button of the equalizer; [isPressed] marks a toggle that is on. */
@Composable
internal fun EqualizerPillButton(
    text: String,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isPressed: Boolean? = null,
    fill: Color = EqualizerTokens.CardFill,
    contentColor: Color = AudiophileOnSurface,
) {
    Box(
        modifier = modifier
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .alpha(if (isEnabled) 1f else EqualizerTokens.DisabledAlpha)
            .clip(shape)
            .background(fill)
            .border(1.dp, EqualizerTokens.Hairline, shape)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { if (isPressed != null) selected = isPressed },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = EqualizerTokens.ButtonText,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
