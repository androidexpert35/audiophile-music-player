package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainerHigh
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey

/**
 * Measurements of the approved "Editorial" Settings design.
 *
 * Reference: `docs/design/settings-editorial/settings-mockup.html` (root) and
 * `audio-engine-mockup.html` (Motore audio e DSP), 1 CSS px = 1 dp / 1 sp. Shared Library values
 * (page inset, masthead title, section titles, hairline) stay in
 * [com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens].
 */
internal object SettingsEditorialTokens {

    // --- Surfaces ---
    /** Translucent card fill, rgba(30,36,48,0.55). */
    val CardFill = AudiophileSurfaceContainer.copy(alpha = 0.55f)

    /** Dark chip and status-pill fill, rgba(9,11,16,0.6). */
    val ChipFill = AudiophileBlack.copy(alpha = 0.6f)

    /** Divider between rows inside a group (white at 6 %). */
    val RowDivider = Color.White.copy(alpha = 0.06f)

    /** Border of the glass Back button (white at 12 %). */
    val BackButtonBorder = Color.White.copy(alpha = 0.12f)

    /** Border of a toggle card while its option is on (teal at 28 %). */
    const val ActiveBorderAlpha = 0.28f

    /** Secondary caption colour (#9EA7B8). */
    val CaptionColor = LossyGrey

    /** Subtitle colour (#BCC6D8). */
    val SubtitleColor = AudiophileOnSurfaceVariant

    // --- Page ---
    val PageTopPadding = 12.dp
    val SectionTopGap = 28.dp
    val GroupTitleGap = 12.dp
    val SectionCaptionSize = 12.sp
    val SectionCaptionGap = 2.dp

    // --- Sub-page header ---
    val BackButtonSize = 44.dp
    val BackButtonIconSize = 20.dp
    val SubPageTitleTopGap = 14.dp
    val SubPageTitleSize = 30.sp
    val SubPageTitleLineHeight = 36.sp
    val SubPageTitleLetterSpacing = (-0.8).sp
    val SubPageCaptionSize = 13.sp
    val SubPageCaptionGap = 4.dp

    // --- Groups and rows ---
    val GroupCorner = 20.dp
    val RowHeight = 64.dp
    val RowHorizontalPadding = 14.dp
    val RowGap = 14.dp
    val TileSize = 36.dp
    val TileCorner = 10.dp
    val TileIconSize = 19.dp
    val RowTitleSize = 15.sp
    val RowSubtitleSize = 12.sp
    val RowTextGap = 2.dp
    val ChevronSize = 16.dp

    // --- Audio path card ---
    val PathCardTopGap = 20.dp
    val PathCardCorner = 22.dp
    val PathCardPadding = 18.dp
    val OverlineSize = 10.sp
    val OverlineLetterSpacing = 1.4.sp
    val PathTitleSize = 24.sp
    val PathTitleLineHeight = 30.sp
    val PathTitleLetterSpacing = (-0.5).sp
    val PathDotSize = 10.dp
    val PathGlowWidth = 4.dp
    val ChainTopGap = 14.dp
    val ChainGap = 6.dp
    val ChainArrowSize = 14.dp
    val ChipHeight = 28.dp
    val ChipHorizontalPadding = 10.dp
    val ChipTextSize = 11.sp
    val PathDividerTopGap = 16.dp
    val PathSwitchRowTopGap = 12.dp
    val PathSwitchRowGap = 12.dp

    // --- Toggle cards ---
    val ToggleCardTopGap = 12.dp
    val ToggleCardPadding = 16.dp
    val ToggleTitleSize = 16.sp
    val ToggleTitleLineHeight = 22.sp
    val ToggleDescriptionSize = 13.sp
    val ToggleDescriptionLineHeight = 19.sp
    val ToggleDescriptionGap = 6.dp
    val StatusPillTopGap = 12.dp
    val StatusPillMinHeight = 28.dp
    val StatusPillTextSize = 11.sp
    val StatusPillDotSize = 6.dp
    val StatusPillGap = 7.dp

    // --- Switch ---
    /** Track of an unchecked switch (#303848). */
    val SwitchTrackOff = AudiophileSurfaceContainerHigh

    /** Thumb of an unchecked switch (#BCC6D8). */
    val SwitchThumbOff = AudiophileOnSurfaceVariant
    val SwitchSlotSize = 52.dp
    val SwitchProgressSize = 24.dp
    val SwitchProgressStroke = 2.5.dp
}
