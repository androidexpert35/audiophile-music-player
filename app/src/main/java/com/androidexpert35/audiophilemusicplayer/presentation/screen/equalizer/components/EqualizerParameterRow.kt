package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOutline
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey

/**
 * Label, slider and exact field of one band value.
 *
 * The field is committed on Done or when it loses focus, and only if its text changed, so that
 * passing through it never rounds the value.
 *
 * @param fieldKey Changes when the row starts editing another band, dropping the typed text.
 * @param text The current value as shown in the field.
 * @param position Slider position within [range].
 */
@Composable
internal fun EqualizerParameterRow(
    label: String,
    unit: String,
    fieldKey: Any,
    text: String,
    position: Float,
    range: ClosedFloatingPointRange<Float>,
    isEnabled: Boolean,
    onSlide: (Float) -> Unit,
    onSlideFinished: () -> Unit,
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember(fieldKey, text) { mutableStateOf(text) }
    val focusManager = LocalFocusManager.current
    val spoken = "$text $unit".trim()
    val exact = stringResource(R.string.equalizer_exact_value, label)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .alpha(if (isEnabled) 1f else EqualizerTokens.DisabledAlpha),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EqualizerTokens.RowGap),
    ) {
        Text(
            text = label,
            color = AudiophileOnSurfaceVariant,
            fontSize = EqualizerTokens.LabelSize,
            modifier = Modifier.width(EqualizerTokens.textColumn(EqualizerTokens.LabelWidth)),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        EqualizerSlider(
            value = position,
            onValueChange = onSlide,
            onValueChangeFinished = onSlideFinished,
            valueRange = range,
            isEnabled = isEnabled,
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = label
                    stateDescription = spoken
                },
        )
        val shape = RoundedCornerShape(EqualizerTokens.FieldCorner)
        BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            enabled = isEnabled,
            singleLine = true,
            textStyle = TextStyle(
                color = AudiophileOnSurface,
                fontSize = EqualizerTokens.LabelSize,
                fontFamily = EditorialRobotoMono,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(AudiophilePrimary),
            // A text keyboard, because the field takes a minus sign and the "k" suffix.
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .width(EqualizerTokens.FieldWidth)
                .heightIn(min = LocalMinimumInteractiveComponentSize.current)
                .onFocusChanged { focus ->
                    if (!focus.isFocused && draft != text) {
                        onCommit(draft)
                        draft = text
                    }
                }
                .semantics { contentDescription = exact },
            decorationBox = { field ->
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .width(EqualizerTokens.FieldWidth)
                            .heightIn(min = EqualizerTokens.FieldHeight)
                            .background(AudiophileBlack, shape)
                            .border(1.dp, AudiophileOutline, shape),
                        contentAlignment = Alignment.Center,
                    ) { field() }
                }
            },
        )
        Text(
            text = unit,
            color = LossyGrey,
            fontSize = EqualizerTokens.SmallTextSize,
            modifier = Modifier.width(EqualizerTokens.textColumn(EqualizerTokens.UnitWidth)),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
