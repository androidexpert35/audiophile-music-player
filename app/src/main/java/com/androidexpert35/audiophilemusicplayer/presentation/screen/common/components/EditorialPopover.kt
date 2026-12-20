package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.androidexpert35.audiophilemusicplayer.R
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.paneTitle
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Anchors a menu to a screen-space trigger, redrawing its active state over the scrim. */
@Composable
internal fun EditorialPopover(
    anchor: Rect,
    width: Dp,
    onDismiss: () -> Unit,
    tag: String,
    trigger: @Composable () -> Unit,
    content: @Composable ColumnScope.((() -> Unit) -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, tween(MotionTokens.DurationShort))
                if (scope.isActive) {
                    onDismiss()
                    action()
                }
            }
        }
    }
    Dialog(onDismissRequest = { close {} }, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
    )) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        LaunchedEffect(Unit) { if (!closing) progress.animateTo(1f, tween(MotionTokens.DurationShort)) }
        AppViewport(Modifier.fillMaxSize()) {
            val t = EditorialMenuTokens
            val density = LocalDensity.current
            var root by remember { mutableStateOf(Offset.Zero) }
            var menuHeight by remember { mutableIntStateOf(0) }
            BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { root = it.positionOnScreen() }) {
                val windowWidth = constraints.maxWidth
                val windowHeight = constraints.maxHeight
                val menuWidth = with(density) { width.roundToPx() }
                val gap = with(density) { t.PopoverGap.roundToPx() }
                val margin = with(density) { t.PopoverMargin.roundToPx() }
                val left = (anchor.right - root.x - menuWidth).roundToInt()
                    .coerceIn(margin, maxOf(margin, windowWidth - menuWidth - margin))
                val below = (anchor.bottom - root.y).roundToInt() + gap
                val above = (anchor.top - root.y).roundToInt() - gap - menuHeight
                val top = (if (below + menuHeight <= windowHeight - margin) below else above)
                    .coerceIn(margin, maxOf(margin, windowHeight - menuHeight - margin))
                Box(Modifier.fillMaxSize().background(t.PopoverScrim.copy(alpha = t.PopoverScrim.alpha * progress.value))
                    .clickable(interactionSource = null, indication = null) { close {} }
                    .clearAndSetSemantics {})
                Box(Modifier.offset { IntOffset((anchor.left - root.x).roundToInt(), (anchor.top - root.y).roundToInt()) }
                    .size(with(density) { anchor.width.toDp() }, with(density) { anchor.height.toDp() })
                    .clearAndSetSemantics {}) {
                    trigger()
                    Box(Modifier.matchParentSize().clickable(interactionSource = null, indication = null) { close {} }
                        .clearAndSetSemantics {})
                }
                EditorialPopoverFrame(tag, Modifier.offset { IntOffset(left, top) }.width(width)
                    .heightIn(max = with(density) { (windowHeight - 2 * margin).coerceAtLeast(1).toDp() })
                    .onGloballyPositioned { menuHeight = it.size.height }
                    .graphicsLayer {
                        alpha = progress.value
                        scaleX = .94f + .06f * progress.value
                        scaleY = scaleX
                        transformOrigin = TransformOrigin(1f, 0f)
                    }) { content(close) }
            }
        }
    }
}

/** Draws an anchored menu body in viewport units with no window dependencies. */
@Composable
internal fun EditorialPopoverFrame(
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = EditorialMenuTokens
    val shape = RoundedCornerShape(t.PopoverCorner)
    val title = stringResource(if (tag == "sort-open") R.string.editorial_sort_by else R.string.cd_player_more_actions)
    ProvideTextStyle(TextStyle(fontFamily = EditorialRoboto)) {
        Column(modifier.testTag(tag).semantics { paneTitle = title }.shadow(ShellEditorialTokens.ShadowBlur / 2, shape)
            .clip(shape).background(t.Surface).border(t.Stroke, t.Outline, shape)
            .verticalScroll(rememberScrollState()).padding(t.PopoverPadding + t.Stroke),
            content = content)
    }
}

@Preview
@Composable
private fun PopoverPreview() {
    EditorialPopoverFrame("popover") { EditorialSectionHeader("Ordina per") }
}
