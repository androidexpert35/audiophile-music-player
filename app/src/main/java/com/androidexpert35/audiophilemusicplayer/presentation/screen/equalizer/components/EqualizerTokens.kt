package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Sizes and colours of the equalizer mockup, in the 390 dp reference. */
internal object EqualizerTokens {
    val PagePadding = 16.dp
    val PageTopPadding = 8.dp
    val PageGap = 10.dp

    val HeaderMinHeight = 48.dp
    val HeaderGap = 12.dp
    val RoundButton = 44.dp
    val IconSize = 20.dp
    val TitleSize = 24.sp
    val TitleLineHeight = 28.sp
    val TitleTracking = (-0.6).sp
    val StatusSize = 12.sp
    val StatusLineHeight = 17.sp

    val SwitchWidth = 52.dp

    val ToolbarGap = 8.dp
    val CompareWidth = 104.dp
    val ButtonText = 14.sp
    val ModifiedDot = 7.dp
    val DisabledAlpha = 0.4f
    val SliderThumb = 22.dp
    val SliderTrack = 4.dp
    val SliderTrackColor = Color(0xFF465062)

    val GraphCorner = 20.dp
    const val GraphRatio = 358f / 290f
    val GraphLabelSize = 11.sp
    val NodeSize = 22.dp
    val SelectedNodeSize = 32.dp
    val BubbleWidth = 132.dp
    val BubbleHeight = 30.dp
    val PillText = 12.sp

    val ChipHeight = 48.dp
    val ChipMaxWidth = 58.dp
    val ChipGap = 4.dp
    val ChipCorner = 12.dp
    val AddCorner = 14.dp
    val ChipNumberSize = 13.sp
    val ChipFrequencySize = 11.sp

    val CardCorner = 20.dp
    val CardPadding = 12.dp
    val CardMinHeight = 208.dp
    val ControlHeight = 48.dp
    val RowGap = 10.dp
    val LabelWidth = 74.dp
    val FieldWidth = 66.dp
    val FieldHeight = 34.dp
    val FieldCorner = 10.dp
    val UnitWidth = 18.dp
    val LabelSize = 13.sp
    val TypeTextSize = 11.sp
    val SmallTextSize = 12.sp
    val AutoWidth = 64.dp

    val CardFill = Color(0x8C1E2430)
    val Hairline = Color(0x1FFFFFFF)
    val SegmentFill = Color(0x99090B10)
    val GridLine = Color(0x12FFFFFF)
    val ZeroLine = Color(0x3DFFFFFF)
    val ClipWarning = Color(0xFFFF9E8A)
    val Muted = Color(0xFF7E889B)

    /** Largest text zoom the fixed columns follow, so the slider always keeps a usable length. */
    private const val MaxColumnScale = 1.4f

    /** Widens a fixed text column with the user's font size, so a short label is never split mid-word. */
    @Composable
    @ReadOnlyComposable
    fun textColumn(width: Dp): Dp = width * LocalDensity.current.fontScale.coerceIn(1f, MaxColumnScale)
}
