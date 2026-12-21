package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialMenuTextStyle

/** Small mono label on a dark pill, drawn over a chart so it stays readable on any colour. */
@Composable
internal fun QualityChartLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    val t = QualityCheckTokens
    Text(
        text,
        modifier.clip(RoundedCornerShape(t.PillCorner)).background(t.LabelPill)
            .padding(horizontal = t.PillPaddingH, vertical = t.PillPaddingV),
        color = color,
        style = editorialMenuTextStyle(t.PillText, t.PillLine, mono = true),
        maxLines = 1
    )
}
