package com.androidexpert35.audiophilemusicplayer.presentation.screen.search.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Tells the listener that nothing in the library matches the query.
 *
 * @param modifier Optional [Modifier] for the centred block.
 */
@Composable
internal fun SearchNoResults(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painter = painterResource(R.drawable.ic_search_no_results), contentDescription = null)
        Text(
            text = stringResource(R.string.search_no_results_title),
            fontSize = SearchEditorialTokens.EmptyTitleSize,
            lineHeight = SearchEditorialTokens.EmptyTitleLineHeight,
            letterSpacing = SearchEditorialTokens.EmptyTitleLetterSpacing,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = SearchEditorialTokens.EmptyArtworkToTitle)
                .semantics { heading() },
        )
        Text(
            text = stringResource(R.string.search_no_results_message),
            fontSize = SearchEditorialTokens.EmptyMessageSize,
            lineHeight = SearchEditorialTokens.EmptyMessageLineHeight,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = SearchEditorialTokens.EmptyTitleToMessage)
                .widthIn(max = SearchEditorialTokens.EmptyMessageMaxWidth),
        )
    }
}

@Preview(widthDp = 390, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SearchNoResultsPreview() {
    AudiophileMusicPlayerTheme { SearchNoResults() }
}
