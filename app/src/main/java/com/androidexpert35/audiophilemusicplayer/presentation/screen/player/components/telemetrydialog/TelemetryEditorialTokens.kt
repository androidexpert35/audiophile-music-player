package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold

/**
 * Measurements of the approved "Editorial" audio details sheet.
 *
 * Reference: `docs/design/audio-details-editorial/` (USB bit-perfect, Bluetooth and DSD
 * mockups), drawn at 390 CSS px; 1 px maps to 1 dp and a 1 px font to 1 sp inside the
 * shared 390 dp `AppViewport`. Keep every magic number of the sheet here, like
 * `LibraryEditorialTokens` does for the Library.
 */
internal object TelemetryEditorialTokens {

    // --- Sheet surface ---
    /** Top corner radius of the sheet. */
    val SheetCorner = 28.dp

    /** Outline around the sheet (white at 6 %). */
    val SheetOutline = Color.White.copy(alpha = 0.06f)

    /** Height of the cover-colour wash at the top of the sheet. */
    val WashHeight = 460.dp

    /** Blur radius of the cover art inside the wash. */
    val WashBlur = 80.dp

    /** Opacity of the blurred cover art. */
    const val WashImageAlpha = 0.6f

    /** Scrim alpha at the top of the wash. */
    const val WashScrimTopAlpha = 0.25f

    /** Scrim alpha at [WashScrimMidStop]. */
    const val WashScrimMidAlpha = 0.6f

    /** Position of the middle scrim stop. */
    const val WashScrimMidStop = 0.55f

    /** Navy blob of the no-cover fallback. */
    val FallbackNavy = Color(0xFF1C2C52)

    /** Warm circle of the no-cover fallback. */
    val FallbackWarm = Color(0xFF8A6A2A)

    /** Fallback geometry in sheet coordinates (the mockup's wash box sits at -80, -120). */
    val FallbackNavyLeft = (-50).dp
    val FallbackNavyTop = (-60).dp
    val FallbackNavyWidth = 340.dp
    val FallbackNavyHeight = 300.dp
    val FallbackWarmCenterX = 340.dp
    val FallbackWarmCenterY = 80.dp
    val FallbackWarmRadius = 100.dp

    // Line heights follow CSS `normal` for Roboto (about 1.17 × the font size) where the
    // mockup sets none.

    // --- Content column ---
    /** Horizontal inset of the content. */
    val ContentPadding = 20.dp

    /** Room after the last section, above the navigation bar. */
    val ContentBottomPadding = 32.dp

    /** Hairline between sections, rows and the format numbers (white at 8 %). */
    val Hairline = Color.White.copy(alpha = 0.08f)

    /** Divider under signal stages and detail rows (white at 6 %). */
    val RowDivider = Color.White.copy(alpha = 0.06f)

    /** Width of every hairline, divider and outline. */
    val StrokeWidth = 1.dp

    // --- Drag handle ---
    val HandleAreaHeight = 40.dp
    val HandleWidth = 36.dp
    val HandleHeight = 4.dp
    val HandleCorner = 2.dp
    val HandleColor = AudiophileOnSurface.copy(alpha = 0.22f)

    // --- Header ---
    val HeaderTopGap = 2.dp
    val HeaderGap = 12.dp
    val TitleSize = 32.sp
    val TitleLineHeight = 38.sp
    val TitleLetterSpacing = (-0.9).sp
    val CloseButtonSize = 44.dp
    const val CloseButtonFillAlpha = 0.55f
    val CloseButtonOutline = Color.White.copy(alpha = 0.12f)
    val CloseIconSize = 18.dp

    // --- Verdict hero ---
    val HeroTopGap = 24.dp
    val BadgeRowGap = 8.dp
    val BadgeCorner = 4.dp
    val BadgeTextSize = 10.sp
    val BadgeLineHeight = 12.sp

    /** Gold bit-perfect badge: padding, tracking and the 135° gradient stops. */
    val GoldBadgeHorizontalPadding = 8.dp
    val GoldBadgeVerticalPadding = 3.dp
    val GoldBadgeLetterSpacing = 1.sp
    val GoldBadgeLight = Color(0xFFF8E1A0)
    val GoldBadgeMid = HiResGold
    val GoldBadgeDark = Color(0xFFC99A3A)
    const val GoldBadgeMidStop = 0.45f
    val GoldBadgeInk = Color(0xFF2A1E05)
    val GoldBadgeGlowRadius = 18.dp
    val GoldBadgeGlow = HiResGold.copy(alpha = 0.28f)

    /** Outlined badge of every other verdict; the border is the accent at 60 %. */
    val OutlinedBadgeHorizontalPadding = 7.dp
    val OutlinedBadgeVerticalPadding = 2.dp
    val OutlinedBadgeLetterSpacing = 0.9.sp
    const val OutlinedBadgeBorderAlpha = 0.6f

    val VerdictSize = 13.sp
    val VerdictLineHeight = 16.sp

    val FormatTopGap = 12.dp
    val FormatNumberSize = 42.sp
    val FormatNumberLineHeight = 48.sp
    val FormatNumberLetterSpacing = (-0.8).sp
    val FormatUnitSize = 19.sp
    val FormatSeparatorHeight = 28.dp
    val FormatSeparatorGap = 14.dp
    val FormatSeparatorColor = Color.White.copy(alpha = 0.16f)

    val SpecLineTopGap = 6.dp
    val SpecLineSize = 12.sp
    val SpecLineLineHeight = 14.sp
    val SpecLineLetterSpacing = 0.4.sp

    val SentenceTopGap = 12.dp
    val SentenceSize = 14.sp
    val SentenceLineHeight = 20.sp

    // --- Section headers ---
    val SectionTopGap = 26.dp
    val SectionHeaderHeight = 30.dp
    val SectionTitleSize = 22.sp
    val SectionTitleLineHeight = 26.sp
    val SectionTitleLetterSpacing = (-0.4).sp
    val SectionHairlineGap = 12.dp

    /** Gap between a section header and its first row. */
    val SectionContentGap = 2.dp

    // --- Signal path ---
    val StageMinHeight = 62.dp
    val StageGap = 14.dp
    val StageCircleSize = 32.dp
    val StageIconSize = 18.dp
    val StageRingColor = Color.White.copy(alpha = 0.18f)
    val RailWidth = 2.dp

    /** Rail colour when the path is not confirmed bit-perfect. */
    val RailNeutral = AudiophileOnSurface.copy(alpha = 0.26f)
    val StageTextVerticalPadding = 10.dp
    val StageValueGap = 10.dp
    val StageBadgeGap = 6.dp
    val StageTitleSize = 15.sp
    val StageTitleLineHeight = 18.sp
    val StageSubtitleTopGap = 2.dp
    val StageSubtitleSize = 12.sp
    val StageSubtitleLineHeight = 14.sp
    val StageValueSize = 12.sp
    val StageValueLineHeight = 14.sp

    /** Text column width under which the value moves below the title (scaled by font scale). */
    val StageStackThreshold = 232.dp

    /** Largest share of the text column the inline value may take. */
    const val StageValueMaxFraction = 0.55f

    // --- Disclosure & detail rows ---
    val DisclosureTopGap = 19.dp
    val DisclosureMinHeight = 44.dp
    val ChevronSize = 18.dp
    val DetailsBodyTopGap = 6.dp
    val DetailsSentenceSize = 13.sp
    val DetailsSentenceLineHeight = 19.sp
    val DetailsSentenceBottomGap = 6.dp
    val DetailRowMinHeight = 44.dp
    val DetailRowGap = 12.dp
    val DetailLabelSize = 14.sp
    val DetailLabelLineHeight = 17.sp
    val DetailValueSize = 14.sp
    val DetailValueLineHeight = 17.sp
    val StatusDotSize = 6.dp
    val StatusDotGap = 6.dp

    /** DSD row values: mono 12 sp plain, mono 11 sp Medium inside the violet outline. */
    val DsdValueSize = 12.sp
    val DsdValueLineHeight = 14.sp
    val DsdBadgeTextSize = 11.sp
    val DsdBadgeLineHeight = 13.sp
    val DsdBadgeHorizontalPadding = 7.dp
    val DsdBadgeVerticalPadding = 2.dp
    val DsdNoteSize = 12.sp
    val DsdNoteLineHeight = 17.sp
    val DsdNoteTopGap = 8.dp

    // --- Bluetooth note ---
    val NoteTopGap = 24.dp
    val NoteHorizontalPadding = 16.dp
    val NoteVerticalPadding = 14.dp
    val NoteCorner = 16.dp
    const val NoteFillAlpha = 0.06f
    const val NoteBorderAlpha = 0.16f
    val NoteIconSize = 20.dp
    val NoteIconTopOffset = 1.dp
    val NoteGap = 12.dp
    val NoteTextSize = 13.sp
    val NoteTextLineHeight = 19.sp
}
