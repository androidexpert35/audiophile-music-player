package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer

/**
 * Search field of the Editorial design: a 48 dp pill with the magnifier, the text and a clear cross.
 *
 * The keyboard opens only when the field is tapped (or the Search tab is tapped again, through
 * [focusRequester]), so recents and genres stay visible on entry.
 *
 * @param query Current search text managed by the caller.
 * @param onQueryChanged Invoked on every text change.
 * @param onClearQuery Invoked when the clear cross is tapped; the field keeps the focus.
 * @param onSearch Invoked by the Search key of the keyboard.
 * @param modifier Optional [Modifier] for the field.
 * @param focusRequester Lets the page focus the field from outside.
 */
@Composable
internal fun SearchInputBar(
    query: String,
    onQueryChanged: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val fieldName = stringResource(R.string.cd_search_library)
    val shape = RoundedCornerShape(SearchEditorialTokens.FieldCorner)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val textStyle = LocalTextStyle.current.copy(
        fontSize = SearchEditorialTokens.FieldTextSize,
        color = MaterialTheme.colorScheme.onSurface,
    )
    // CSS padding starts inside the border.
    val endPadding = LibraryEditorialTokens.StrokeWidth +
        if (query.isEmpty()) SearchEditorialTokens.FieldStartPadding else SearchEditorialTokens.ClearEndPadding

    BasicTextField(
        value = query,
        onValueChange = onQueryChanged,
        modifier = modifier
            .fillMaxWidth()
            .height(SearchEditorialTokens.FieldHeight)
            .focusRequester(focusRequester)
            // A description on a filled field could be read instead of the typed text.
            .semantics { if (query.isEmpty()) contentDescription = fieldName },
        textStyle = textStyle,
        singleLine = true,
        cursorBrush = SolidColor(primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .background(AudiophileSurfaceContainer, shape)
                    .border(LibraryEditorialTokens.StrokeWidth, SearchEditorialTokens.FieldBorder, shape)
                    .padding(
                        start = SearchEditorialTokens.FieldStartPadding + LibraryEditorialTokens.StrokeWidth,
                        end = endPadding,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SearchEditorialTokens.FieldGap),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search_field),
                    contentDescription = null,
                    tint = if (query.isEmpty()) secondary else primary,
                    modifier = Modifier.size(SearchEditorialTokens.FieldIconSize),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = textStyle,
                            color = secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(SearchEditorialTokens.ClearTargetSize)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                onClearQuery()
                                focusRequester.requestFocus()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search_clear),
                            contentDescription = stringResource(R.string.search_clear_content_description),
                            tint = secondary,
                            modifier = Modifier.size(SearchEditorialTokens.ClearIconSize),
                        )
                    }
                }
            }
        },
    )
}

@Preview(widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SearchInputBarPreview() {
    AudiophileMusicPlayerTheme { SearchInputBar("blue", {}, {}, {}, Modifier.padding(16.dp)) }
}
