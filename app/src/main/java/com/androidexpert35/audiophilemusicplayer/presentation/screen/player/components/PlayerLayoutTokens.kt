package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Measurements of the now-playing screen (design "Variant B — senza card", 390 × 844 dp
 * reference frame).
 *
 * The design draws 44 dp icon buttons. They are laid out here as 48 dp touch targets
 * with the glyph centred, so every horizontal inset below is the design inset minus
 * 2 dp: the glyph centres land exactly where the design puts them.
 */
internal object PlayerLayoutTokens {

    /** Half the difference between [IconButtonTouch] and [IconButtonVisual]. */
    val TouchSlack: Dp get() = 2.dp

    // --- Screen insets ---

    /** Design horizontal screen padding. */
    val ScreenPadding = 16.dp

    /** Inset of rows whose outer elements are 48 dp touch boxes standing for 44 dp ones. */
    val TouchRowPadding = ScreenPadding - TouchSlack

    /** Inset of the track info, signal line and seek bar (screen padding + 4 dp). */
    val ContentPadding = 20.dp

    /** Inset of the transport row (screen padding + 4 + 2 dp, minus touch slack). */
    val TransportPadding = 22.dp - TouchSlack

    /** Inset of the bottom utility row (screen padding + 4 dp, minus touch slack). */
    val UtilityPadding = 20.dp - TouchSlack

    // --- Vertical rhythm (dp between visual edges) ---

    /** Gap between the status bar and the drag handle. */
    val HandleTop = 4.dp

    /** Gap between the drag handle and the 44 dp header (minus touch slack). */
    val HeaderTop = 10.dp - TouchSlack

    /** Gap between the header and the artwork (minus touch slack). */
    val ArtworkTop = 14.dp - TouchSlack

    /** Gap between the artwork and the track title. */
    val TitleTop = 26.dp

    /** Gap between the artist line and the signal line. */
    val SignalTop = 8.dp

    /** Gap between the signal line and the seek bar. */
    val SeekTop = 18.dp

    /** Gap between the time labels and the transport row. */
    val TransportTop = 8.dp

    /** Smallest gap kept between the transport row and the utility row on short screens. */
    val UtilityMinTop = 8.dp

    /** Below this content height (landscape, split screen) the player scrolls instead. */
    val ShortWindowHeight = 480.dp

    /** Artwork size used while the player scrolls in a short window. */
    val ShortWindowArtwork = 240.dp

    // --- Elements ---

    /** Visual size of the design's small icon buttons. */
    val IconButtonVisual = 44.dp

    /** Touch box used for every small icon button. */
    val IconButtonTouch = 48.dp

    val HandleWidth = 36.dp
    val HandleHeight = 4.dp
    val HandleCorner = 2.dp
    const val HandleAlpha = 0.35f

    val HeaderChevronIcon = 24.dp
    val HeaderMoreIcon = 22.dp
    val HeaderLabelLetterSpacing = 0.9.sp
    val HeaderLineGap = 2.dp

    val ArtworkCorner = 20.dp
    val ArtworkShadow = 24.dp
    val ArtworkHairline = 1.dp

    val TitleSize = 22.sp
    val TitleLineHeight = 28.sp
    val TitleLetterSpacing = (-0.4).sp
    val ArtistSize = 14.sp
    val ArtistLineHeight = 20.sp
    val ArtistTop = 3.dp
    val LikeIcon = 22.dp
    val TitleLikeGap = 12.dp

    val SignalMinHeight = 28.dp
    val SignalGap = 8.dp
    val SignalTextSize = 12.sp
    val TagTextSize = 9.sp

    /** Line height of the 9 sp tag text, so the outlined tag stays about 17 dp tall. */
    val TagLineHeight = 11.sp
    val TagLetterSpacing = 0.8.sp
    val TagCorner = 4.dp
    val TagBorder = 1.dp
    // CSS padding includes an additional 1 dp for the border drawn inside Compose bounds.
    val TagPaddingHorizontal = 7.dp
    val TagPaddingVertical = 3.dp
    const val TagBorderAlpha = 0.6f
    val StatusDot = 5.dp
    val StatusDotGap = 5.dp

    val SeekBarHeight = 16.dp
    val SeekTrackHeight = 4.dp
    val SeekThumb = 12.dp

    /** Half of M3's minimum thumb width, cancelled so the track runs edge to edge. */
    val SeekThumbInset = 2.dp
    val SeekHalo = 4.dp
    val SeekHaloDragging = 7.dp
    const val SeekHaloAlpha = 0.18f
    const val SeekInactiveAlpha = 0.22f
    val TimesTop = 4.dp
    val TimesSize = 11.sp

    val ToggleIcon = 20.dp
    val ToggleDot = 4.dp
    /** Dot inset from the bottom of the 44 dp visual box, measured in the 48 dp touch box. */
    val ToggleDotBottom = 4.dp + TouchSlack
    val SkipButton = 56.dp
    val SkipIcon = 30.dp
    val PlayButton = 68.dp
    val PlayIcon = 30.dp
    val PlayShadow = 8.dp

    val UtilityIcon = 21.dp
    val PillHeight = 36.dp
    val PillPaddingHorizontal = 14.dp
    val PillGap = 8.dp
    val PillIcon = 16.dp
    val PillBorder = 1.dp
    const val PillBackgroundAlpha = 0.5f
    const val DisabledAlpha = 0.45f
}
