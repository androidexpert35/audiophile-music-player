package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

/** Opens a full-width Editorial sheet with a cover wash and an animated close action. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorialContentSheet(
    onDismiss: () -> Unit,
    tag: String,
    artwork: Any? = null,
    fallbackFirst: Color = EditorialMenuTokens.Navy,
    fallbackSecond: Color = EditorialMenuTokens.Warm,
    dismissOnAction: Boolean = true,
    content: @Composable ColumnScope.((() -> Unit) -> Boolean) -> Unit,
) {
    val state = rememberSmoothSheetState()
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> Boolean = { action ->
        if (closing) {
            false
        } else {
            closing = true
            scope.launch {
                try {
                    state.hide()
                } finally {
                    // A Back/drag animation may interrupt hide. The accepted action still
                    // owns dismissal, unless the whole composition has been disposed.
                    if (scope.isActive) {
                        if (dismissOnAction) onDismiss()
                        action()
                    }
                }
            }
            true
        }
    }
    SmoothModalBottomSheet(
        onDismissRequest = {
            if (!closing) {
                closing = true
                onDismiss()
            }
        },
        sheetState = state,
        containerColor = Color.Transparent,
        scrimColor = EditorialMenuTokens.SheetScrim,
        dragHandle = null,
        properties = DarkSheetProperties,
        // Material consumes the top inset by the sheet's offset, so a top-inset padding shrinks
        // as soon as a tall sheet is dragged: its height then changes under the finger, the
        // expanded anchor moves and the sheet jumps while scrolling or swiping it closed. Keep
        // the height fixed instead: no inset padding, and the sheet capped below the top inset.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        AppViewport(Modifier.fillMaxWidth().belowTopInset(WindowInsets.safeDrawing)) {
            EditorialContentFrame(tag, artwork, fallbackFirst, fallbackSecond,
                Modifier.fillMaxWidth().padding(top = EditorialMenuTokens.SheetTop)
                    .editorialBackdropSource(LocalEditorialBackdrop.current), padNavigation = true) {
                content(close)
            }
        }
    }
}

/**
 * Caps the height at the incoming maximum less the top of [insets], so the sheet stops below it.
 * The inset is read in measure (like inset padding, so the first frame already has it) and raw:
 * `getTop` ignores the sheet's offset-based consumption, unlike inset padding modifiers.
 */
private fun Modifier.belowTopInset(insets: WindowInsets): Modifier = layout { measurable, constraints ->
    val topInsetPx = insets.getTop(this)
    val capped = if (constraints.hasBoundedHeight) {
        constraints.copy(maxHeight = (constraints.maxHeight - topInsetPx).coerceAtLeast(constraints.minHeight))
    } else {
        constraints
    }
    val placeable = measurable.measure(capped)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Draws the sheet background, handle and content independently of its window. */
@Composable
internal fun EditorialContentFrame(
    tag: String,
    artwork: Any? = null,
    fallbackFirst: Color = EditorialMenuTokens.Navy,
    fallbackSecond: Color = EditorialMenuTokens.Warm,
    modifier: Modifier = Modifier,
    padNavigation: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = EditorialMenuTokens
    val shape = RoundedCornerShape(topStart = t.SheetCorner, topEnd = t.SheetCorner)
    CompositionLocalProvider(
        LocalTextStyle provides TextStyle(fontFamily = EditorialRoboto),
        LocalContentColor provides AudiophileOnSurface,
    ) {
        Box(modifier.testTag(tag).clip(shape).background(AudiophileBlack)
            .border(t.Stroke, Color.White.copy(alpha = .06f), shape)) {
            EditorialArtworkWash(
                artwork = artwork,
                blur = t.WashBlur,
                imageAlpha = t.WashAlpha,
                scrim = Brush.verticalGradient(
                    0f to AudiophileBlack.copy(alpha = .25f),
                    .55f to AudiophileBlack.copy(alpha = .60f),
                    1f to AudiophileBlack,
                ),
                modifier = Modifier.fillMaxWidth().height(t.WashHeight),
                fallback = {
                    Box(Modifier.offset(t.NavyX, t.NavyY).size(t.NavyWidth, t.NavyHeight)
                        .blur(t.WashBlur).background(fallbackFirst, CircleShape))
                    Box(Modifier.offset(t.WarmX, t.WarmY).size(t.WarmSize)
                        .blur(t.WashBlur).background(fallbackSecond, CircleShape))
                },
            )
            Column(Modifier.fillMaxWidth().then(if (padNavigation) Modifier.navigationBarsPadding() else Modifier).padding(horizontal = t.SheetPadding)) {
                Box(Modifier.fillMaxWidth().height(t.HandleArea), contentAlignment = Alignment.Center) {
                    Spacer(Modifier.size(t.HandleWidth, t.HandleHeight)
                        .background(AudiophileOnSurface.copy(alpha = .22f), CircleShape))
                }
                Spacer(Modifier.height(t.HeaderGap))
                content()
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SheetPreview() {
    EditorialContentFrame("sheet") {
        EditorialSectionHeader("Coda")
    }
}
