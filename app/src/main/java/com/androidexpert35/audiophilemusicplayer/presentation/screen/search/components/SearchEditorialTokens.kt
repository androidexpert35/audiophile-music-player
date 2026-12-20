package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Measurements of the approved "Editorial" Search design that the Library does not already own.
 *
 * Reference: `docs/design/search-editorial/`, drawn at 390 CSS px; 1 px maps to 1 dp and a 1 px
 * font to 1 sp. Shared values stay in `LibraryEditorialTokens`.
 */
internal object SearchEditorialTokens {

    // --- Field ---
    val TitleToField = 16.dp
    val FieldHeight = 48.dp
    val FieldCorner = 24.dp
    val FieldStartPadding = 16.dp
    val FieldGap = 12.dp
    val FieldIconSize = 20.dp
    val FieldTextSize = 16.sp
    val FieldBorder = Color.White.copy(alpha = 0.08f)
    val ClearTargetSize = 44.dp
    val ClearIconSize = 18.dp
    val ClearEndPadding = 2.dp

    // --- Sections ---
    /** From a section title to its rows. */
    val HeaderToRows = 4.dp

    /** From a section title to genre tiles or album covers. */
    val HeaderToCovers = 12.dp

    /** The pressed and playing washes extend this far past the page padding. */
    val RowOuterInset = 8.dp

    // --- Genre tiles ---
    val GenreTileHeight = 84.dp
    val GenreTileCorner = 16.dp
    val GenreTileGap = 10.dp
    val GenreNameStart = 14.dp
    val GenreNameBottom = 12.dp
    val GenreNameSize = 16.sp
    val GenreNameLineHeight = 20.sp
    val GenreNameLetterSpacing = (-0.2).sp

    /** Opacity of the dark scrim over a genre cover at its left edge and at the middle. */
    const val GenreScrimStartAlpha = 0.60f
    const val GenreScrimMiddleAlpha = 0.45f

    // --- No results ---
    val EmptyTopGap = 132.dp
    val EmptyArtworkToTitle = 24.dp
    val EmptyTitleSize = 26.sp
    val EmptyTitleLineHeight = 32.sp
    val EmptyTitleLetterSpacing = (-0.6).sp
    val EmptyTitleToMessage = 8.dp
    val EmptyMessageSize = 14.sp
    val EmptyMessageLineHeight = 20.sp
    val EmptyMessageMaxWidth = 220.dp
}
