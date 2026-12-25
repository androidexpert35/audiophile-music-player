package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOutline
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey

/** Outlined dark text field of the equalizer sheets. */
@Composable
internal fun EqualizerTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isSingleLine: Boolean = true,
    textStyle: TextStyle = TextStyle(fontSize = EqualizerTokens.ButtonText),
) {
    val shape = RoundedCornerShape(EqualizerTokens.AddCorner)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = isSingleLine,
        textStyle = textStyle.copy(color = AudiophileOnSurface),
        cursorBrush = SolidColor(AudiophilePrimary),
        modifier = modifier
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .semantics { contentDescription = label },
        decorationBox = { field ->
            Box(
                modifier = Modifier
                    .background(AudiophileBlack, shape)
                    .border(1.dp, AudiophileOutline, shape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = if (isSingleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) Text(placeholder, color = LossyGrey, style = textStyle)
                field()
            }
        },
    )
}
