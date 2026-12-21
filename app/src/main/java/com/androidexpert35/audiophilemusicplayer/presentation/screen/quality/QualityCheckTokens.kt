package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Measurements and colours of the quality sheet on the 390 dp reference artboard. Values that
 * already exist in [com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuTokens]
 * (sheet title, hairline, button height) are reused from there rather than repeated.
 */
internal object QualityCheckTokens {
    val Ok = Color(0xFF6AE7D4)
    val Warn = Color(0xFFF0C96C)
    val Bad = Color(0xFFFF9E8A)
    val Neutral = Color(0xFF9EA7B8)
    val Muted = Color(0xFF9EA7B8)
    val NotVerifiable = Color(0xFF3A4150)
    val Ground = Color(0xFF090B10)
    val Text = Color(0xFFF4F7FF)
    val Text2 = Color(0xFFBCC6D8)
    val FilledButtonInk = Color(0xFF06231F)
    val ChartFill = Color(0xFF0B0E14)
    val Tile = Color(0xFFF4F7FF).copy(alpha = .07f)
    val Hairline = Color.White.copy(alpha = .08f)
    val AnalysingFill = Color.White.copy(alpha = .06f)
    val AnalysingBorder = Color.White.copy(alpha = .10f)
    val ProgressTrack = Color.White.copy(alpha = .12f)
    val OutlinedButton = Color.White.copy(alpha = .14f)
    val GridLine = Color.White.copy(alpha = .06f)
    val LabelPill = Color(0xFF090B10).copy(alpha = .75f)

    val EyebrowText = 13.sp
    val EyebrowLine = 15.sp
    val MetaText = 13.sp
    val MetaLine = 16.sp
    val MetaMonoText = 12.sp

    val MetaGap = 6.dp
    val CardGap = 14.dp
    val CardHeight = 96.dp
    val CardCorner = 22.dp
    val CardPadding = 18.dp
    val CardPaddingTop = 16.dp
    val VerdictText = 19.sp
    val VerdictLine = 24.sp
    val VerdictTracking = (-.4).sp
    val SubtitleText = 13.sp
    val SubtitleLine = 18.sp
    val ValueText = 32.sp
    val ValueLine = 38.sp
    val ValueTracking = (-.9).sp
    val ValueLabelText = 12.sp
    val ValueLabelLine = 14.sp
    val ProgressHeight = 4.dp
    val ProgressGap = 10.dp
    val RetryGap = 16.dp

    val SectionGap = 16.dp
    val TabsHeight = 36.dp
    val TabsCorner = 18.dp
    val TabInset = 2.dp
    val TabCorner = 16.dp
    val TabText = 13.sp
    val TabLine = 16.sp

    val ChartHeight = 180.dp
    val ChartCorner = 14.dp
    val ChartAxisGap = 8.dp
    val PillText = 11.sp
    val PillLine = 13.sp
    val PillCorner = 4.dp
    val PillPaddingH = 5.dp
    val PillPaddingV = 1.dp
    val PillInsetEnd = 8.dp
    val PillInsetTop = 6.dp
    val ReferenceStroke = 1.5.dp
    val ReferenceDash = 5.dp
    val ReferenceGap = 4.dp
    val FrontStroke = 2.dp
    val CurveStroke = 2.dp
    val AxisText = 11.sp
    val AxisLine = 13.sp
    val LegendWidth = 154.dp
    val LegendHeight = 12.dp
    val LegendBar = 6.dp
    val LegendText = 10.sp
    val LegendLine = 12.sp
    val AxisToMetrics = 19.dp

    val MetricGap = 10.dp
    val MetricHeight = 64.dp
    val MetricCorner = 16.dp
    val MetricPaddingH = 12.dp
    val MetricPaddingV = 11.dp
    val MetricLabelText = 12.sp
    val MetricLabelLine = 14.sp
    val MetricValueText = 16.sp
    val MetricValueLine = 19.sp
    val MetricValueGap = 6.dp

    val MetricsToWhy = 16.dp
    val WhyButtonHeight = 48.dp
    val WhyTitleText = 15.sp
    val WhyTitleLine = 18.sp
    val WhyChevron = 16.dp
    val WhyListTop = 3.dp
    val WhyItemGap = 12.dp
    val WhyDot = 20.dp
    val WhyDotGlyph = 12.sp
    val WhyDotGap = 10.dp
    val WhyText = 14.sp
    val WhyLine = 20.sp
    val FooterTopOpen = 16.dp
    val FooterTopClosed = 15.dp
    val FooterText = 12.sp
    val FooterLine = 18.sp

    val ActionHeight = 48.dp
    val ActionCorner = 24.dp
    val ActionTop = 24.dp
    val ActionText = 15.sp
    val ActionLine = 18.sp
    val KeepRunningTop = 16.dp
    val KeepRunningText = 13.sp
    val KeepRunningLine = 18.sp
    val BottomPadding = 20.dp
}
