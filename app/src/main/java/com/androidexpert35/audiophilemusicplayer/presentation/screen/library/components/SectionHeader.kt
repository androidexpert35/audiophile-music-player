package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Editorial section title ("Nuovi nella cartella", "Le tue playlist") with an optional
 * teal text action on the right ("Tutti").
 *
 * @param title Section title, 21 sp ExtraBold.
 * @param modifier Optional [Modifier] for the row.
 * @param actionLabel Text of the trailing action, or `null` for none.
 * @param onAction Invoked when the trailing action is tapped.
 * @param count Number of items drawn 8 dp after the title on its baseline, or `null` for none.
 * @param countDescription What screen readers say for [count], e.g. "10 results".
 * @param isActionOnBaseline Whether the action shares the title baseline instead of being centred.
 *   Its touch target then reaches the minimum size by growing upwards, away from the first row.
 */
@Composable
internal fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    count: Int? = null,
    countDescription: String? = null,
    isActionOnBaseline: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = LibraryEditorialTokens.SectionTitleSize,
            lineHeight = LibraryEditorialTokens.SectionTitleLineHeight,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = LibraryEditorialTokens.SectionTitleLetterSpacing,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                // A count follows the title, so the title only takes the width it needs.
                .weight(1f, fill = count == null)
                .then(if (count != null || isActionOnBaseline) Modifier.alignByBaseline() else Modifier)
                .semantics { heading() },
        )
        count?.let { value ->
            Text(
                text = value.toString(),
                fontSize = LibraryEditorialTokens.SectionCountSize,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .padding(start = LibraryEditorialTokens.SectionCountGap)
                    .alignByBaseline()
                    .semantics { countDescription?.let { contentDescription = it } },
            )
        }
        actionLabel?.let { label ->
            val growUp = LocalMinimumInteractiveComponentSize.current
                .let { if (it.isSpecified) it else 48.dp } - SectionActionHeight - SectionActionGrowDown
            Text(
                text = label,
                fontSize = LibraryEditorialTokens.SectionActionSize,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .then(if (isActionOnBaseline) Modifier.alignByBaseline() else Modifier)
                    .then(if (isActionOnBaseline) Modifier.growUnseen(growUp, SectionActionGrowDown) else Modifier)
                    // The click target expands independently of the 26 dp title row.
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onAction)
                    .then(
                        if (isActionOnBaseline) {
                            Modifier.padding(top = growUp, bottom = SectionActionGrowDown)
                        } else {
                            Modifier
                        }
                    ),
            )
        }
    }
}

/** Height of the action text. */
private val SectionActionHeight = 16.dp

/** Room under the action before the first row of the section begins. */
private val SectionActionGrowDown = 6.dp

/** Reports the size without [up] and [down], so a larger touch area does not move its neighbours. */
private fun Modifier.growUnseen(up: Dp, down: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height - up.roundToPx() - down.roundToPx()) {
        placeable.place(0, -up.roundToPx())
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
