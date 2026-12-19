package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Editorial section title ("Nuovi nella cartella", "Le tue playlist") with an optional
 * teal text action on the right ("Tutti").
 *
 * @param title Section title, 21 sp ExtraBold.
 * @param modifier Optional [Modifier] for the row.
 * @param actionLabel Text of the trailing action, or `null` for none.
 * @param onAction Invoked when the trailing action is tapped.
 */
@Composable
internal fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = LibraryEditorialTokens.SectionTitleSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = LibraryEditorialTokens.SectionTitleLetterSpacing,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actionLabel?.let { label ->
            Text(
                text = label,
                fontSize = LibraryEditorialTokens.SectionActionSize,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    // 48 dp-class touch area around the short link text.
                    .heightIn(min = 40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SectionHeaderPreview() {
    AudiophileMusicPlayerTheme {
        SectionHeader(
            title = "Nuovi nella cartella",
            actionLabel = "Tutti",
            modifier = Modifier.padding(16.dp),
        )
    }
}
