package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.androidexpert35.audiophilemusicplayer.R
import androidx.compose.ui.res.stringResource
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle

/**
 * Three equal tiles under the chart: bandwidth, effective bits and dynamic range. Values that
 * are unknown, or not measured yet while the analysis runs, show a dash.
 *
 * @param bandwidth Text of the highest frequency with content, e.g. "40,2 kHz".
 * @param bits Text of the effective bit depth.
 * @param dynamicRange Text of the dynamic range, e.g. "DR 11".
 */
@Composable
internal fun QualityMetricTiles(
    bandwidth: String,
    bits: String,
    dynamicRange: String,
    modifier: Modifier = Modifier
) {
    val t = QualityCheckTokens
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(t.MetricGap)
    ) {
        MetricTile(stringResource(R.string.quality_metric_bandwidth), bandwidth)
        MetricTile(stringResource(R.string.quality_metric_bits), bits)
        MetricTile(stringResource(R.string.quality_metric_dr), dynamicRange)
    }
}

@Composable
private fun RowScope.MetricTile(label: String, value: String) {
    val t = QualityCheckTokens
    Column(
        Modifier.weight(1f).fillMaxHeight().heightIn(min = t.MetricHeight)
            .clip(RoundedCornerShape(t.MetricCorner)).background(t.Tile)
            .padding(horizontal = t.MetricPaddingH, vertical = t.MetricPaddingV)
            .semantics(mergeDescendants = true) {}
    ) {
        Text(label, color = t.Text2, style = editorialMenuTextStyle(t.MetricLabelText, t.MetricLabelLine))
        Spacer(Modifier.height(t.MetricValueGap))
        Text(value, color = t.Text, style = editorialMenuTextStyle(t.MetricValueText, t.MetricValueLine, FontWeight.Bold))
    }
}
