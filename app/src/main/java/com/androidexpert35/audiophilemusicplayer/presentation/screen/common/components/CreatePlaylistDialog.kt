package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*

/** Collects a new playlist name and closes its window before sending the selected action. */
@Composable
fun CreatePlaylistDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit, retry: Int = 0) {
    var name by rememberSaveable { mutableStateOf("") }
    key(retry) {
        var submitting by remember { mutableStateOf(false) }
        EditorialPanelSheet({ if (!submitting) onDismiss() }, "create-playlist") { close ->
            CreatePlaylistContent(name, { name = it }, { close {} }, {
                submitting = true
                close { onConfirm(name.trim()) }
            }, true)
        }
    }
}

/** Draws an editable playlist-name panel independently of its hosting window. */
@Composable
internal fun CreatePlaylistContent(name: String, onName: (String) -> Unit, onCancel: () -> Unit, onConfirm: () -> Unit, focus: Boolean = false) {
    val t = EditorialMenuTokens
    val enabled = name.isNotBlank()
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxWidth().padding(t.PlaylistInset)) {
        Text(stringResource(R.string.playlist_create_title), Modifier.heightIn(min = t.PlaylistTitleHeight), style = editorialMenuTextStyle(t.PlaylistTitleText, t.PlaylistTitleLine, FontWeight.ExtraBold, t.PlaylistTitleTracking))
        Spacer(Modifier.height(t.OptionHeaderGap))
        Text(stringResource(R.string.playlist_create_description), Modifier.heightIn(min = t.PlaylistLabelHeight), style = editorialMenuTextStyle(t.OptionSmallText, t.OptionSmallLine), color = AudiophileOnSurfaceVariant)
        Spacer(Modifier.height(t.OptionHeaderPadding))
        val shape = RoundedCornerShape(t.PlaylistFieldRadius)
        val fieldLabel = stringResource(R.string.playlist_name_label)
        BasicTextField(name, onName, modifier = Modifier.fillMaxWidth().heightIn(min = t.PlaylistField).focusRequester(requester).semantics { contentDescription = fieldLabel }
            .background(t.PlaylistFieldFill, shape).border(t.Stroke, AudiophilePrimary, shape),
            textStyle = editorialMenuTextStyle(t.PlaylistFieldText, t.PlaylistFieldLine, FontWeight.SemiBold).copy(color = AudiophileOnSurface),
            singleLine = true, cursorBrush = SolidColor(AudiophilePrimary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (enabled) onConfirm() }),
            decorationBox = { inner -> Box(Modifier.fillMaxWidth().heightIn(min = t.PlaylistField).padding(horizontal = t.PlaylistInset), contentAlignment = Alignment.CenterStart) { inner() } })
        if (focus) LaunchedEffect(Unit) { requester.requestFocus(); keyboard?.show() }
    }
    EditorialDialogButtons(stringResource(R.string.action_cancel), stringResource(R.string.editorial_create), onCancel, onConfirm,
        modifier = Modifier.padding(horizontal = t.PlaylistButtonInset).padding(top = t.CreateButtonTopPadding, bottom = t.CreateButtonBottomPadding), enabled = enabled)
}

@Preview(widthDp = 390)
@Composable
private fun CreatePlaylistPreview() {
    AudiophileMusicPlayerTheme {
        EditorialPanelFrame("create-playlist", Modifier.width(370.dp)) {
            CreatePlaylistContent("Notte in cuffia", {}, {}, {})
        }
    }
}
