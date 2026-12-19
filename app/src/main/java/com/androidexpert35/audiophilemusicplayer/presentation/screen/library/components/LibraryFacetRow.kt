package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryFacet

/**
 * Entry-point row representing a genre, release year, or composer grouping.
 *
 * @param facet Metadata grouping to show.
 * @param onClick Opens the grouping's scrollable track list.
 * @param modifier Optional modifier for the row surface.
 */
@Composable
internal fun LibraryFacetRow(
    facet: LibraryFacet,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Editorial restyle: a flat row on the design's type scale; content unchanged.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LibraryEditorialTokens.PlaylistRowHeight)
            .clip(RoundedCornerShape(LibraryEditorialTokens.TrackRowCorner))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LibraryEditorialTokens.PlaylistRowGap),
    ) {
        Box(
            modifier = Modifier
                .size(LibraryEditorialTokens.PlaylistMosaicSize)
                .clip(RoundedCornerShape(LibraryEditorialTokens.PlaylistMosaicCorner))
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = facet.name,
                fontSize = LibraryEditorialTokens.TrackTitleSize,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.library_facet_track_count,
                    facet.trackCount,
                    facet.trackCount,
                ),
                fontSize = LibraryEditorialTokens.TrackSubtitleSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
