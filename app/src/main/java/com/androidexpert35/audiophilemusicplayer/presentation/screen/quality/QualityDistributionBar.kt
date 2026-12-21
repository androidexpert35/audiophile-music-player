package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.AlbumQualitySummary
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle

/**
 * One segment per verdict, as wide as its track count, with the not-verifiable tracks last, and
 * a legend under it that names every count so colour is never the only signal.
 *
 * @param summary Album result to draw.
 */
@Composable
internal fun QualityDistributionBar(summary: AlbumQualitySummary, modifier: Modifier = Modifier) {
    val t = QualityCheckTokens
    val segments = listOf(
        (summary.counts[QualityVerdict.AUTHENTIC] ?: 0) to t.Ok,
        (summary.counts[QualityVerdict.CD_SOURCE] ?: 0) to t.Warn,
        (summary.counts[QualityVerdict.LIKELY_LOSSY] ?: 0) to t.Bad,
        (summary.counts[QualityVerdict.INCONCLUSIVE] ?: 0) to t.Neutral,
        summary.notVerifiable to t.NotVerifiable
    ).filter { it.first > 0 }
    val description = stringResource(R.string.quality_distribution_description)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = description },
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            segments.forEachIndexed { index, (count, colour) ->
                val outer = 4.dp
                val shape = RoundedCornerShape(
                    topStart = if (index == 0) outer else 0.dp, bottomStart = if (index == 0) outer else 0.dp,
                    topEnd = if (index == segments.lastIndex) outer else 0.dp,
                    bottomEnd = if (index == segments.lastIndex) outer else 0.dp
                )
                Box(Modifier.weight(count.toFloat()).height(8.dp).background(colour, shape))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            QualityTextResolver.albumLegend(summary), color = t.Text2,
            style = editorialMenuTextStyle(t.ValueLabelText, t.ValueLabelLine)
        )
    }
}
