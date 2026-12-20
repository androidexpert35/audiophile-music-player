package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Measurements of the approved "Editorial" Library design.
 *
 * Reference: Claude Design artboards `project/Editorial.dc.html` (Panoramica) and
 * `project/EditorialBrani.dc.html` (Brani), drawn at 390 × 844 CSS px; 1 px maps to
 * 1 dp and a 1 px font to 1 sp. Keep every Library magic number here, like
 * `PlayerLayoutTokens` does for the now-playing screen.
 */
internal object LibraryEditorialTokens {

    // --- Page ---
    /** Horizontal page inset. */
    val PagePadding = 16.dp

    /** Hairline under the tab row and beside the letter headers (white at 8 %). */
    val Hairline = Color.White.copy(alpha = 0.08f)

    /** Outline of the circle and pill buttons (white at 14 %). */
    val Outline = Color.White.copy(alpha = 0.14f)

    /** Width of every hairline and outline. */
    val StrokeWidth = 1.dp

    /** Dark ink drawn on the teal play buttons. */
    val OnTeal = Color(0xFF06231F)

    // --- Masthead ---
    val TitleSize = 40.sp
    val TitleLineHeight = 46.sp
    val TitleLetterSpacing = (-1.2).sp
    val MastheadTopPadding = 12.dp
    val HeaderButtonSize = 44.dp
    val HeaderButtonIconSize = 18.dp
    val HeaderButtonGap = 8.dp

    // --- Text tabs ---
    val TabsTopGap = 14.dp
    val TabHeight = 36.dp
    val TabGap = 18.dp
    val TabTextSize = 15.sp
    val TabIndicatorHeight = 2.dp

    // --- Section headers ---
    val SectionTitleSize = 21.sp
    val SectionTitleLineHeight = 26.sp
    val SectionTitleLetterSpacing = (-0.4).sp
    val SectionActionSize = 13.sp
    val SectionCountSize = 15.sp
    val SectionCountGap = 8.dp
    val SectionTopGap = 28.dp

    // --- Letter headers ---
    val LetterSize = 22.sp
    val LetterLetterSpacing = (-0.4).sp
    val LetterHeaderHeight = 30.dp
    val LetterHeaderTopGap = 14.dp
    val LetterHeaderGap = 12.dp

    // --- Pills ---
    val PillHeight = 44.dp
    val LargePillHeight = 52.dp
    val LargePillTextSize = 15.sp
    val LargePillIconSize = 19.dp
    val LargeOutlinedPillIconSize = 18.dp
    val LargePillIconGap = 9.dp
    val PillTextSize = 14.sp
    val PillIconSize = 18.dp
    val PillIconGap = 8.dp
    val PillHorizontalPadding = 18.dp
    val OutlinedPillHorizontalPadding = 17.dp
    val OutlinedPillIconSize = 17.dp
    val CompactPillHeight = 32.dp
    val CompactPillTextSize = 12.sp
    val CompactPillHorizontalPadding = 12.dp
    val PillGap = 10.dp
    val FilterGap = 8.dp

    // --- Track rows ---
    val TrackRowHeight = 62.dp
    val TrackRowCorner = 14.dp
    val TrackRowInset = 8.dp
    val AlbumTrackRowHeight = 58.dp
    val AlbumTrackRowStartPadding = 12.dp
    val AlbumTrackRowEndPadding = 8.dp
    val TrackRowGap = 12.dp
    val TrackCoverSize = 46.dp
    val TrackCoverCorner = 10.dp
    val TrackTitleSize = 15.sp
    val TrackTitleLineHeight = 18.sp
    val TrackSubtitleSize = 12.sp
    val TrackSubtitleLineHeight = 14.sp
    val TrackSpecSize = 11.sp
    val TrackSpecLineHeight = 13.sp
    val TrackTextGap = 3.dp
    val TrackTrailingGap = 4.dp
    val TrackMenuWidth = 32.dp
    val TrackMenuIconSize = 18.dp

    /** Teal wash behind the playing row. */
    const val PlayingRowAlpha = 0.08f

    /** Dim layer over the cover behind the equaliser bars. */
    const val EqualizerScrimAlpha = 0.6f
    val EqualizerBarWidth = 3.dp
    val EqualizerBarHeight = 18.dp
    val EqualizerBarGap = 3.dp
    val EqualizerBottomPadding = 13.dp

    // --- Panoramica ---
    val HeroTopGap = 20.dp
    val HeroHeight = 212.dp
    val HeroCorner = 22.dp
    val HeroContentPadding = 20.dp
    val HeroBottomPadding = 18.dp
    val HeroKickerSize = 10.sp
    val HeroKickerLetterSpacing = 1.4.sp
    val HeroTitleSize = 26.sp
    val HeroTitleLineHeight = 30.sp
    val HeroTitleLetterSpacing = (-0.6).sp
    val HeroPlayButtonSize = 52.dp
    val HeroPlayIconSize = 24.dp

    /**
     * Glass rim of the hero, lit from above (white 18 % → 10 %). The old 6 % artwork
     * hairline vanished against the page, so dark covers lost the card's outline.
     */
    val HeroRimTop = Color.White.copy(alpha = 0.18f)
    val HeroRimBottom = Color.White.copy(alpha = 0.10f)

    /** Lifted-surface scrim opacity just above the kicker (eased, not linear). */
    const val HeroScrimMidAlpha = 0.45f

    /** Lifted-surface scrim opacity at the title, where the text needs most contrast. */
    const val HeroScrimTextAlpha = 0.78f

    /** Opacity of the lifted-surface scrim at the hero's bottom edge. */
    const val HeroScrimEndAlpha = 0.94f

    /** Blur radius of the frosted-glass copy of the artwork behind the hero text. */
    val HeroFrostBlur = 28.dp

    /** Decode size (px) of the frosted copy: it is blurred anyway, so keep it cheap. */
    const val HeroFrostSourcePx = 256

    /** Opacity of the soft shadow under the hero text, for very bright covers. */
    const val HeroTextShadowAlpha = 0.45f
    val CarouselCoverSize = 150.dp
    val CarouselCoverCorner = 14.dp
    val CarouselGap = 14.dp
    val CarouselTitleSize = 14.sp
    val PlaylistRowHeight = 64.dp
    val PlaylistMosaicSize = 52.dp
    val PlaylistMosaicCorner = 12.dp
    val PlaylistRowGap = 14.dp
}
