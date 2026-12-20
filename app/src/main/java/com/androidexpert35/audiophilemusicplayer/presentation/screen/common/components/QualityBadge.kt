package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileTertiary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold

/** Tag text size from the Editorial artboards (9 px). */
private val BadgeTextSize = 9.sp

/** Tag line height: a 14 dp tall pill around the 9 sp label. */
private val BadgeLineHeight = 14.sp

/** Tracking of the uppercase label. */
private val BadgeLetterSpacing = 0.8.sp

/** Corner radius of the outline. */
private val BadgeCorner = 4.dp

/** Horizontal inset of the label inside the outline. */
private val BadgeHorizontalPadding = 6.dp

/** The outline is part of the 16 dp badge height. */
private val BadgeVerticalPadding = 1.dp

/** Outline alpha for the gold Hi-Res tag. */
private const val HiResBorderAlpha = 0.6f

/** Outline alpha for the violet DSD tag. */
private const val DsdBorderAlpha = 0.55f

/**
 * Small outlined quality tag: gold "HI-RES" for Hi-Res PCM, violet "DSD64"/"DSD128" for DSD.
 *
 * Shares [PlayerQualityTag] with the now-playing signal line so a track carries the same
 * tag everywhere; only the colour differs (the Library tells DSD apart in violet). Drawn
 * with a plain border, never glass, so it stays cheap inside long lists.
 *
 * @param tag Quality tag to render.
 * @param modifier Optional [Modifier] for the tag.
 */
@Composable
internal fun QualityBadge(
    tag: PlayerQualityTag,
    modifier: Modifier = Modifier,
) {
    val (label, color, borderAlpha) = when (tag) {
        PlayerQualityTag.HiRes -> Triple(stringResource(R.string.player_hires_tag), HiResGold, HiResBorderAlpha)
        is PlayerQualityTag.Dsd -> Triple(tag.rateLabel, AudiophileTertiary, DsdBorderAlpha)
    }
    Text(
        text = label,
        style = TextStyle(
            fontFamily = EditorialRoboto,
            fontSize = BadgeTextSize,
            lineHeight = BadgeLineHeight,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            fontWeight = FontWeight.Bold,
            letterSpacing = BadgeLetterSpacing,
        ),
        color = color,
        maxLines = 1,
        modifier = modifier
            .border(
                width = 1.dp,
                color = color.copy(alpha = borderAlpha),
                shape = RoundedCornerShape(BadgeCorner),
            )
            .padding(horizontal = BadgeHorizontalPadding, vertical = BadgeVerticalPadding),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun QualityBadgePreview() {
    AudiophileMusicPlayerTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QualityBadge(tag = PlayerQualityTag.HiRes)
            QualityBadge(tag = PlayerQualityTag.Dsd("DSD64"))
            QualityBadge(tag = PlayerQualityTag.Dsd("DSD128"))
        }
    }
}
