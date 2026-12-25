package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppDropdownMenu
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqCurveSampler
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiModel

/**
 * One preset: a thumbnail of its curve, its name and band count, and for the listener's own
 * presets the Rename / Delete menu.
 */
@Composable
internal fun EqualizerPresetRow(
    preset: EqPreset,
    isActive: Boolean,
    isModified: Boolean,
    onLoad: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = equalizerPresetName(preset)
    val color = if (isActive) AudiophilePrimary else AudiophileOnSurface
    val count = preset.curve.bands.size
    val bands = if (count == 0) {
        stringResource(R.string.equalizer_no_bands)
    } else {
        pluralStringResource(R.plurals.equalizer_band_count, count, count)
    }
    val use = when {
        !isActive -> ""
        isModified -> stringResource(R.string.equalizer_in_use_modified)
        else -> stringResource(R.string.equalizer_in_use)
    }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .clickable(role = Role.Button, onClick = onLoad)
                .semantics(mergeDescendants = true) { selected = isActive }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CurveThumbnail(preset, isActive)
            Column {
                Text(
                    text = name,
                    color = color,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (use.isEmpty()) bands else "$bands · $use",
                    color = AudiophileOnSurfaceVariant,
                    fontSize = EqualizerTokens.SmallTextSize,
                )
            }
        }
        if (!preset.isFactory) {
            var isMenuOpen by remember { mutableStateOf(false) }
            Box {
                EqualizerIconButton(
                    icon = EqualizerIcons.More,
                    contentDescription = stringResource(R.string.equalizer_preset_options, name),
                    onClick = { isMenuOpen = true },
                    shape = CircleShape,
                    tint = AudiophileOnSurfaceVariant,
                )
                AppDropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.equalizer_rename)) },
                        onClick = {
                            isMenuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.equalizer_delete)) },
                        onClick = {
                            isMenuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CurveThumbnail(preset: EqPreset, isActive: Boolean) {
    val samples = remember(preset.curve) {
        EqCurveSampler.sample(preset.curve.bands, EqualizerUiModel.DEFAULT_SAMPLE_RATE_HZ)
    }
    val color = if (isActive) AudiophilePrimary else AudiophileOnSurface
    Canvas(Modifier.size(56.dp, 30.dp)) {
        val unit = size.height / 30f
        drawLine(EqualizerTokens.ZeroLine, Offset(0f, 15f * unit), Offset(size.width, 15f * unit))
        val path = Path()
        samples.forEachIndexed { index, gain ->
            val x = index * size.width / (samples.size - 1)
            val y = (15f - gain.toFloat() * 1.5f).coerceIn(2f, 28f) * unit
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(2.dp.toPx()))
    }
}
