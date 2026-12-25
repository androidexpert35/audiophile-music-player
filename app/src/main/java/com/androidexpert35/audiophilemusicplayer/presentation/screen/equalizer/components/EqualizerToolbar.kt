package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey

/** Preset in use (a gold dot marks a modified one), Undo and Compare. */
@Composable
internal fun EqualizerToolbar(
    presetName: String,
    isModified: Boolean,
    canUndo: Boolean,
    canCompare: Boolean,
    isComparing: Boolean,
    isLocked: Boolean,
    onPresets: () -> Unit,
    onUndo: () -> Unit,
    onCompare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.equalizer_cd_open_presets, presetName)
    val modified = stringResource(R.string.equalizer_cd_modified)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(EqualizerTokens.ToolbarGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = LocalMinimumInteractiveComponentSize.current)
                .alpha(if (isLocked) EqualizerTokens.DisabledAlpha else 1f)
                .clip(CircleShape)
                .background(EqualizerTokens.CardFill)
                .border(1.dp, EqualizerTokens.Hairline, CircleShape)
                .clickable(enabled = !isLocked, role = Role.Button, onClick = onPresets)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    if (isModified) stateDescription = modified
                }
                .padding(start = 14.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = presetName,
                    color = AudiophileOnSurface,
                    fontSize = EqualizerTokens.ButtonText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isModified) {
                    Box(
                        Modifier.padding(start = 8.dp).size(EqualizerTokens.ModifiedDot)
                            .background(HiResGold, CircleShape),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(EqualizerIcons.ChevronDown, null, Modifier.size(18.dp), tint = LossyGrey)
        }
        EqualizerIconButton(
            icon = EqualizerIcons.Undo,
            contentDescription = stringResource(R.string.equalizer_cd_undo),
            onClick = onUndo,
            shape = CircleShape,
            isEnabled = canUndo && !isLocked,
            fill = EqualizerTokens.CardFill,
            outline = EqualizerTokens.Hairline,
        )
        EqualizerPillButton(
            text = stringResource(R.string.equalizer_compare),
            onClick = onCompare,
            shape = CircleShape,
            modifier = Modifier.width(EqualizerTokens.CompareWidth),
            isEnabled = canCompare,
            isPressed = isComparing,
            fill = if (isComparing) HiResGold else EqualizerTokens.CardFill,
            contentColor = if (isComparing) AudiophileBlack else AudiophileOnSurface,
        )
    }
}
