package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Initial-letter group header of the Songs list ("A", "B", … "#"), followed by a hairline.
 *
 * Shown only while the Songs section is sorted by title.
 *
 * @param letter Group initial.
 * @param modifier Optional [Modifier] for the row.
 */
@Composable
internal fun LetterHeader(
    letter: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = LibraryEditorialTokens.LetterHeaderTopGap)
            .height(LibraryEditorialTokens.LetterHeaderHeight)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.LetterHeaderGap),
    ) {
        Text(
            text = letter,
            fontSize = LibraryEditorialTokens.LetterSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = LibraryEditorialTokens.LetterLetterSpacing,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(LibraryEditorialTokens.StrokeWidth)
                .background(LibraryEditorialTokens.Hairline),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun LetterHeaderPreview() {
    AudiophileMusicPlayerTheme {
        LetterHeader(letter = "B", modifier = Modifier.padding(horizontal = 16.dp))
    }
}
