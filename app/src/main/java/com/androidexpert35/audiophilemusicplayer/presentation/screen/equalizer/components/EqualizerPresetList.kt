package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainerHigh

/**
 * The preset sheet: save the current curve under a name, load a preset, rename or delete the
 * listener's own ones, or start an import.
 */
@Composable
internal fun EqualizerPresetList(
    presets: List<EqPreset>,
    activePresetId: String?,
    isModified: Boolean,
    onSave: (String) -> Unit,
    onLoad: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var newName by rememberSaveable { mutableStateOf("") }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = stringResource(R.string.equalizer_presets_title),
            color = AudiophileOnSurface,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
        )
        NameRow(
            name = newName,
            onNameChange = { newName = it },
            label = stringResource(R.string.equalizer_new_preset_name),
            placeholder = stringResource(R.string.equalizer_new_preset_hint),
            isValid = newName.isNotBlank(),
            onSubmit = {
                onSave(newName)
                newName = ""
            },
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(EqualizerTokens.CardCorner))
                .background(AudiophileSurfaceContainer),
        ) {
            presets.forEachIndexed { index, preset ->
                if (index > 0) HorizontalDivider(color = EqualizerTokens.Hairline)
                if (preset.id == renamingId) {
                    var renamed by rememberSaveable(preset.id) { mutableStateOf(preset.name) }
                    val isTaken = presets.any {
                        it.id != preset.id && !it.isFactory && it.name.equals(renamed.trim(), ignoreCase = true)
                    }
                    Column(Modifier.padding(8.dp)) {
                        NameRow(
                            name = renamed,
                            onNameChange = { renamed = it },
                            label = stringResource(R.string.equalizer_rename),
                            isValid = renamed.isNotBlank() && !isTaken,
                            onSubmit = {
                                onRename(preset.id, renamed)
                                renamingId = null
                            },
                        )
                        if (isTaken) {
                            Text(
                                text = stringResource(R.string.equalizer_rename_refused),
                                color = EqualizerTokens.ClipWarning,
                                fontSize = EqualizerTokens.SmallTextSize,
                            )
                        }
                    }
                } else {
                    EqualizerPresetRow(
                        preset = preset,
                        isActive = preset.id == activePresetId,
                        isModified = isModified,
                        onLoad = { onLoad(preset.id) },
                        onRename = { renamingId = preset.id },
                        onDelete = { onDelete(preset.id) },
                    )
                }
            }
        }
        EqualizerPillButton(
            text = stringResource(R.string.equalizer_import_file),
            onClick = onImport,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun NameRow(
    name: String,
    onNameChange: (String) -> Unit,
    label: String,
    isValid: Boolean,
    onSubmit: () -> Unit,
    placeholder: String = "",
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        EqualizerTextInput(
            value = name,
            onValueChange = onNameChange,
            label = label,
            placeholder = placeholder,
            modifier = Modifier.weight(1f),
        )
        EqualizerPillButton(
            text = stringResource(R.string.equalizer_save),
            onClick = onSubmit,
            shape = RoundedCornerShape(EqualizerTokens.AddCorner),
            modifier = Modifier.width(76.dp),
            isEnabled = isValid,
            fill = if (isValid) AudiophilePrimary else AudiophileSurfaceContainerHigh,
            contentColor = if (isValid) AudiophileBlack else AudiophileOnSurface,
        )
    }
}
