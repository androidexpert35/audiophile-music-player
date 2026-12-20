package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import kotlinx.coroutines.launch

/** Opens a floating action panel; [content] receives a callback that hides it before running an action. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorialPanelSheet(
    onDismiss: () -> Unit,
    tag: String,
    content: @Composable ColumnScope.((() -> Unit) -> Unit) -> Unit,
) {
    val state = rememberSmoothSheetState(MotionTokens.SwipeDismissShortSheetDistance)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            closing = true
            scope.launch {
                state.hide()
                onDismiss()
                action()
            }
        }
    }
    SmoothModalBottomSheet(
        onDismissRequest = { if (!closing) onDismiss() },
        sheetState = state,
        containerColor = Color.Transparent,
        scrimColor = EditorialMenuTokens.PanelScrim,
        dragHandle = null,
        properties = DarkSheetProperties,
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Top) },
    ) {
        AppViewport(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val nav = WindowInsets.navigationBars.getBottom(density)
            val ime = WindowInsets.ime.getBottom(density)
            val bottom = with(density) {
                if (ime > nav) ime.toDp() + EditorialMenuTokens.PanelMargin
                else maxOf(EditorialMenuTokens.PanelBottom, nav.toDp() + EditorialMenuTokens.NavigationGap)
            }
            Box(
                Modifier.fillMaxWidth().padding(horizontal = EditorialMenuTokens.PanelMargin)
                    .padding(bottom = bottom),
                contentAlignment = Alignment.BottomCenter,
            ) {
                EditorialPanelFrame(tag, Modifier.widthIn(max = 370.dp).fillMaxWidth()) {
                    content(close)
                }
            }
        }
    }
}

/** Draws the floating panel independently of its hosting window, in viewport units. */
@Composable
internal fun EditorialPanelFrame(
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = EditorialMenuTokens
    val shape = RoundedCornerShape(t.PanelCorner)
    ProvideTextStyle(TextStyle(fontFamily = EditorialRoboto)) {
        Column(
            modifier.testTag(tag).shadow(ShellEditorialTokens.ShadowBlur / 2, shape)
                .clip(shape).background(t.Surface).border(t.Stroke, t.Outline, shape)
                .verticalScroll(rememberScrollState()).padding(t.PanelPadding + t.Stroke),
            content = content,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun PanelPreview() {
    EditorialPanelFrame("panel", Modifier.fillMaxWidth()) {
        EditorialDialogButtons("Annulla", "Crea", {}, {})
    }
}
