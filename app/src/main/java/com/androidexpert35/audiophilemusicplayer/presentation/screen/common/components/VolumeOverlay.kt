package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import kotlin.math.roundToInt

/**
 * Transient "pill" shown at the top of the screen when the user presses a physical volume key.
 *
 * The pill slides in from the top and shows a speaker icon that follows the level, a label,
 * the USB gain in decibels (USB path only), a slim slider the user can drag, and the
 * percentage. On the system output there is no dB value: Android does not guarantee a gain
 * curve for the stream volume. In native DSD the volume is locked, so the pill shows a lock
 * and a hint to use the DAC instead of the slider.
 *
 * Everything is measured on the shared 390 dp artboard through a single `AppViewport` that
 * ignores the system font scale, with the bundled Editorial font and fixed colours, so every
 * phone shows the same picture in light and dark theme.
 *
 * The fade runs in its own layer, which would cut the shadow at the content bounds, so the
 * side, top and a 64 dp bottom padding live inside the animation, around the pill. That empty
 * area lets touches through to the screen below.
 *
 * Dismissal timing is managed by the caller (typically `MainActivity` via a coroutine job that
 * auto-cancels after a short idle period).
 *
 * ### Usage
 *
 * ```kotlin
 * Box(Modifier.fillMaxSize()) {
 *     AppNavigator(...)
 *     UsbVolumeOverlay(
 *         isVisible = showOverlay,
 *         volumePct = currentPct,
 *         onVolumeChange = { viewModel.onEvent(SetVolume(it)) },
 *     )
 * }
 * ```
 *
 * @param isVisible      When `true` the overlay slides in; when `false` it slides back out.
 * @param volumePct      Current volume in `[0, 100]`.
 * @param onVolumeChange Callback emitted with the new integer percentage `[0, 100]` when the
 *   user drags the slider, only when the rounded value changes. The caller is responsible for
 *   forwarding this to [com.androidexpert35.audiophilemusicplayer.data.playback.usb.UsbVolumeController]
 *   (USB mode) or to [android.media.AudioManager] (system mode).
 * @param modifier       Optional [Modifier] applied to the outermost layout node.
 * @param isDsdLocked    When `true` the overlay shows the Native DSD volume-lock state
 *   instead of the interactive slider. Defaults to `false`.
 * @param isUsbMode      When `true` the overlay is labelled "USB volume" and shows the quartic
 *   gain in dB. When `false` (system path) it is labelled "Volume" and shows no dB.
 *   Defaults to `true`.
 */
@Composable
fun UsbVolumeOverlay(
    isVisible: Boolean,
    volumePct: Int,
    onVolumeChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isDsdLocked: Boolean = false,
    isUsbMode: Boolean = true,
) {
    val t = VolumeOverlayTokens
    AppViewport(Modifier.fillMaxWidth(), useSystemFontScale = false) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedVisibility(
                visible = isVisible,
                enter = fadeIn(tween(MotionTokens.DurationShort)) +
                    slideInVertically(
                        animationSpec = tween(MotionTokens.DurationMedium),
                        initialOffsetY = { -it },
                    ),
                exit = fadeOut(tween(MotionTokens.DurationShort)) +
                    slideOutVertically(
                        animationSpec = tween(MotionTokens.DurationShort),
                        targetOffsetY = { -it },
                    ),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = t.SideMargin, end = t.SideMargin, top = t.TopGap, bottom = t.ShadowRoom),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    VolumePill(
                        volumePct = volumePct,
                        onVolumeChange = onVolumeChange,
                        isDsdLocked = isDsdLocked,
                        isUsbMode = isUsbMode,
                        modifier = Modifier.widthIn(max = t.PillMaxWidth).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * Stateless pill: a 64 dp rounded surface (fill, border, drop shadow) with either the normal
 * content or, when [isDsdLocked], the native DSD lock. It consumes taps on its own empty pixels
 * so they do not reach the screen underneath, like the shell bottom panel.
 *
 * @param volumePct      Current volume in `[0, 100]`.
 * @param onVolumeChange Callback with the new integer percentage, sent only when it changes.
 * @param isDsdLocked    When `true` renders the native DSD volume-lock state.
 * @param isUsbMode      When `true` uses the USB label and shows the gain in dB.
 * @param modifier       Modifier for the pill; the caller decides its width.
 */
@Composable
internal fun VolumePill(
    volumePct: Int,
    onVolumeChange: (Int) -> Unit,
    isDsdLocked: Boolean,
    isUsbMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val t = VolumeOverlayTokens
    val shape = RoundedCornerShape(t.PillCorner)
    // CSS shadow blur is twice its Gaussian sigma; Android's mask filter takes a radius instead.
    // Same conversion as ShellBottomPanel.
    val shadowRadius = with(LocalDensity.current) {
        ((t.ShadowBlur.toPx() / 2f - 0.5f) / 0.57735f).coerceAtLeast(0f).toDp()
    }
    ProvideTextStyle(TextStyle(fontFamily = EditorialRoboto)) {
        Box(
            modifier = modifier
                .height(t.PillHeight)
                .testTag(VolumePillTag)
                .dropShadow(
                    shape,
                    Shadow(
                        radius = shadowRadius,
                        color = Color.Black.copy(alpha = t.ShadowAlpha),
                        offset = DpOffset(0.dp, t.ShadowOffsetY),
                    ),
                )
                .background(t.PillFill.copy(alpha = t.PillFillAlpha), shape)
                .border(t.BorderWidth, Color.White.copy(alpha = t.BorderAlpha), shape)
                .pointerInput(Unit) {
                    // Empty pill pixels are part of the chrome, not the screen below.
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
                },
        ) {
            if (isDsdLocked) {
                DsdLockedContent()
            } else {
                VolumeContent(volumePct, onVolumeChange, isUsbMode)
            }
        }
    }
}

/** Bundled-font style with explicit line height, so every phone lays the text out alike. */
@Suppress("DEPRECATION")
private fun volumeTextStyle(
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight,
    tracking: TextUnit = 0.sp,
    tabular: Boolean = false,
): TextStyle = TextStyle(
    fontFamily = EditorialRoboto,
    fontSize = size,
    lineHeight = lineHeight,
    fontWeight = weight,
    letterSpacing = tracking,
    fontFeatureSettings = if (tabular) "tnum" else null,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Icon, label with dB, slider and percentage of the normal state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VolumeContent(volumePct: Int, onVolumeChange: (Int) -> Unit, isUsbMode: Boolean) {
    val t = VolumeOverlayTokens
    val pct = volumePct.coerceIn(0, 100)
    val label = stringResource(
        if (isUsbMode) R.string.volume_overlay_label_usb else R.string.volume_overlay_label_system,
    )
    val dbText: String? = if (isUsbMode) {
        VolumeOverlayFormatter.usbGainText(pct) ?: stringResource(R.string.volume_overlay_mute)
    } else {
        null
    }
    val stateText = if (dbText != null) {
        stringResource(R.string.volume_overlay_state_usb, pct, dbText)
    } else {
        stringResource(R.string.volume_overlay_state_system, pct)
    }
    val icon: ImageVector = when (VolumeOverlayFormatter.iconLevel(pct)) {
        VolumeIconLevel.Muted -> EditorialMenuIcons.VolumeMuted
        VolumeIconLevel.Low -> EditorialMenuIcons.VolumeLow
        VolumeIconLevel.High -> EditorialMenuIcons.VolumeHigh
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val haloWidth by animateDpAsState(
        targetValue = if (isDragged || isPressed) t.HaloHeld else t.Halo,
        animationSpec = tween(MotionTokens.DurationShort, easing = MotionTokens.EasingStandard),
        label = "volume_halo",
    )
    val haloColor = remember { AudiophilePrimary.copy(alpha = t.HaloAlpha) }
    val inactiveColor = remember { AudiophileOnSurfaceVariant.copy(alpha = t.InactiveAlpha) }

    // The latest value, so a drag callback never compares against a stale composition.
    val lastPct = remember { mutableIntStateOf(pct) }
    SideEffect { lastPct.intValue = pct }
    val currentOnChange by rememberUpdatedState(onVolumeChange)
    val sliderState = remember { SliderState(value = pct / 100f) }
    sliderState.value = pct / 100f

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = t.ContentStart, end = t.ContentEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.ContentGap),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AudiophileOnSurface,
            modifier = Modifier.size(t.IconSize).testTag(VolumeIconTag),
        )
        Column(
            modifier = Modifier.weight(1f).padding(top = t.ColumnTop),
            verticalArrangement = Arrangement.spacedBy(t.ColumnGap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    style = volumeTextStyle(t.TextSize, t.TextLine, FontWeight.Medium),
                    color = AudiophileOnSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (dbText != null) {
                    Text(
                        text = dbText,
                        style = volumeTextStyle(t.TextSize, t.TextLine, FontWeight.Medium, tabular = true),
                        color = AudiophileOnSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Slider(
                state = sliderState,
                onValueChange = { raw ->
                    val target = (raw * 100f).roundToInt().coerceIn(0, 100)
                    if (target != lastPct.intValue) {
                        lastPct.intValue = target
                        currentOnChange(target)
                    }
                },
                interactionSource = interactionSource,
                thumb = {
                    EditorialSliderThumb(
                        color = AudiophilePrimary,
                        haloColor = haloColor,
                        haloWidth = haloWidth,
                        thumbSize = t.ThumbSize,
                        maxHaloWidth = t.HaloHeld,
                        modifier = Modifier.testTag(VolumeThumbTag),
                    )
                },
                track = { state ->
                    EditorialSliderTrack(
                        sliderState = state,
                        activeColor = AudiophilePrimary,
                        inactiveColor = inactiveColor,
                        trackHeight = t.TrackHeight,
                        modifier = Modifier.testTag(VolumeTrackTag),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .editorialSliderBounds(t.SliderHeight, t.ThumbInset)
                    .semantics {
                        contentDescription = label
                        stateDescription = stateText
                    },
            )
        }
        Box(Modifier.width(t.PercentWidth).fillMaxHeight()) {
            Row(Modifier.align(Alignment.TopEnd).padding(top = t.PercentTop)) {
                Text(
                    text = pct.toString(),
                    style = volumeTextStyle(
                        t.PercentSize, t.PercentLine, FontWeight.Bold, t.PercentTracking, tabular = true,
                    ),
                    color = AudiophileOnSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline(),
                )
                Spacer(Modifier.width(t.PercentSignGap))
                Text(
                    text = "%",
                    style = volumeTextStyle(t.TextSize, t.TextLine, FontWeight.Medium),
                    color = AudiophileOnSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}

/** Lock circle with the title and the hint of the native DSD state; nothing is interactive. */
@Composable
private fun DsdLockedContent() {
    val t = VolumeOverlayTokens
    Row(
        modifier = Modifier.fillMaxSize().padding(start = t.DsdStart, end = t.DsdStart),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.DsdGap),
    ) {
        Box(
            modifier = Modifier
                .size(t.DsdCircle)
                .testTag(VolumeDsdCircleTag)
                .background(AudiophileOnSurface.copy(alpha = t.DsdCircleAlpha), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = EditorialMenuIcons.Lock,
                contentDescription = null,
                tint = HiResGold,
                modifier = Modifier.size(t.DsdLock).testTag(VolumeIconTag),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.DsdTextGap),
        ) {
            Text(
                text = stringResource(R.string.settings_dsd_output_mode_native),
                style = volumeTextStyle(t.DsdTitleSize, t.DsdTitleLine, FontWeight.SemiBold),
                color = AudiophileOnSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.volume_overlay_dsd_text),
                style = volumeTextStyle(t.TextSize, t.TextLine, FontWeight.Normal),
                color = AudiophileOnSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ── Previews (390 dp reference width) ─────────────────────────────────────────

@Composable
private fun PillPreview(pct: Int, isUsbMode: Boolean = true, isDsdLocked: Boolean = false) {
    AudiophileMusicPlayerTheme(darkTheme = true) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            VolumePill(
                volumePct = pct,
                onVolumeChange = {},
                isDsdLocked = isDsdLocked,
                isUsbMode = isUsbMode,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(name = "Volume pill - USB 75%", widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PreviewUsb75() = PillPreview(75)

@Preview(name = "Volume pill - system 60%", widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PreviewSystem60() = PillPreview(60, isUsbMode = false)

@Preview(name = "Volume pill - USB mute", widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PreviewUsbMute() = PillPreview(0)

@Preview(name = "Volume pill - USB 100%", widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PreviewUsb100() = PillPreview(100)

@Preview(name = "Volume pill - native DSD", widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PreviewDsd() = PillPreview(75, isDsdLocked = true)
