package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.runtime.Composable
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialPanelSheet
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqSheet
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiModel

/** Test tag of the equalizer bottom sheet. */
internal const val EQUALIZER_SHEET_TAG = "equalizer_sheet"

/** Hosts the preset and import sheets in the app's floating panel. */
@Composable
internal fun EqualizerSheets(model: EqualizerUiModel, onEvent: (EqualizerUiEvent) -> Unit) {
    val sheet = model.sheet ?: return
    EditorialPanelSheet(onDismiss = { onEvent(EqualizerUiEvent.CloseSheet) }, tag = EQUALIZER_SHEET_TAG) { close ->
        when (sheet) {
            EqSheet.Presets -> EqualizerPresetList(
                presets = model.presets,
                activePresetId = model.activePresetId,
                isModified = model.isModified,
                onSave = { onEvent(EqualizerUiEvent.SavePreset(it)) },
                onLoad = { id -> close { onEvent(EqualizerUiEvent.LoadPreset(id)) } },
                onRename = { id, name -> onEvent(EqualizerUiEvent.RenamePreset(id, name)) },
                onDelete = { onEvent(EqualizerUiEvent.DeletePreset(it)) },
                onImport = { onEvent(EqualizerUiEvent.RequestImport) },
            )
            is EqSheet.Import -> EqualizerImport(
                sheet = sheet,
                onCancel = { onEvent(EqualizerUiEvent.OpenPresets) },
                onImport = { text -> close { onEvent(EqualizerUiEvent.ConfirmImport(text)) } },
            )
        }
    }
}
