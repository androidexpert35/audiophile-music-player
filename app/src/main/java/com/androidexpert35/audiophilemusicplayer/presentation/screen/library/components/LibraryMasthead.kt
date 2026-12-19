package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/** One full turn of the refresh glyph while a re-index runs. */
private const val REFRESH_SPIN_MILLIS = 800

/**
 * Editorial Library masthead: "Libreria" at 40 sp ExtraBold, with the outlined circle
 * buttons Aggiorna (refresh) and + (new playlist) on the right. There is no stats line
 * under the title: the user removed it from the approved design.
 *
 * The refresh glyph spins while [isRefreshing] is `true` and the button is disabled, so a
 * second tap cannot start an overlapping scan.
 *
 * @param isRefreshing `true` while the library is being re-indexed.
 * @param onRefreshClick Invoked when the refresh button is tapped.
 * @param onAddClick Invoked when the + (new playlist) button is tapped.
 * @param modifier Optional [Modifier] for the row.
 */
@Composable
internal fun LibraryMasthead(
    isRefreshing: Boolean,
    onRefreshClick: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = LibraryEditorialTokens.PagePadding,
                end = LibraryEditorialTokens.PagePadding,
                top = LibraryEditorialTokens.MastheadTopPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.library_title),
            fontSize = LibraryEditorialTokens.TitleSize,
            lineHeight = LibraryEditorialTokens.TitleLineHeight,
            letterSpacing = LibraryEditorialTokens.TitleLetterSpacing,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.HeaderButtonGap)) {
            RefreshCircleButton(isRefreshing = isRefreshing, onClick = onRefreshClick)
            OutlinedCircleButton(
                icon = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_new_playlist),
                onClick = onAddClick,
            )
        }
    }
}

/**
 * The spinning transition lives in its own composable so starting or stopping a refresh
 * never recomposes the title, and nothing animates while the library is idle.
 */
@Composable
private fun RefreshCircleButton(isRefreshing: Boolean, onClick: () -> Unit) {
    val iconModifier = if (isRefreshing) {
        val transition = rememberInfiniteTransition(label = "RefreshIconSpin")
        val rotation = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(REFRESH_SPIN_MILLIS, easing = LinearEasing)),
            label = "RefreshIconRotation",
        )
        // Read in the layer block: the spin redraws without recomposing.
        Modifier.graphicsLayer { rotationZ = rotation.value }
    } else {
        Modifier
    }
    OutlinedCircleButton(
        icon = Icons.Rounded.Refresh,
        contentDescription = stringResource(R.string.cd_refresh_library),
        onClick = onClick,
        enabled = !isRefreshing,
        iconModifier = iconModifier,
    )
}

@Composable
private fun OutlinedCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconModifier: Modifier = Modifier,
) {
    Box(
        modifier = Modifier
            .size(LibraryEditorialTokens.HeaderButtonSize)
            .clip(CircleShape)
            .border(LibraryEditorialTokens.StrokeWidth, LibraryEditorialTokens.Outline, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = iconModifier.size(LibraryEditorialTokens.HeaderButtonIconSize),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "LibraryMasthead – idle")
@Composable
private fun LibraryMastheadPreview() {
    AudiophileMusicPlayerTheme {
        LibraryMasthead(isRefreshing = false, onRefreshClick = {}, onAddClick = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "LibraryMasthead – refreshing")
@Composable
private fun LibraryMastheadRefreshingPreview() {
    AudiophileMusicPlayerTheme {
        LibraryMasthead(isRefreshing = true, onRefreshClick = {}, onAddClick = {})
    }
}
