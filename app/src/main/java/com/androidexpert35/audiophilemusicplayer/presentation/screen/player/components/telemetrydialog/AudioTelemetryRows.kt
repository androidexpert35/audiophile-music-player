package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.TelemetryStatus
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileTertiary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold

/** How a [TelemetryValueRow] draws its value. */
internal enum class TelemetryValueStyle {
    /** 14 sp SemiBold, used by the technical details. */
    TEXT,

    /** Plain mono 12 sp, used by the DSD rows. */
    MONO,

    /** Mono 11 sp Medium inside an outline, used by the DSD rate and mode. */
    BADGE,
}

/**
 * Label/value row of the technical details and DSD sections: 44 dp minimum height and
 * a 6 % white divider along the bottom.
 *
 * @param label Left-aligned parameter name.
 * @param value Right-aligned value.
 * @param style How the value is drawn.
 * @param badgeColor Outline and text colour of a [TelemetryValueStyle.BADGE] value.
 */
@Composable
internal fun TelemetryValueRow(
    label: String,
    value: String,
    style: TelemetryValueStyle = TelemetryValueStyle.TEXT,
    badgeColor: Color = AudiophileTertiary,
) {
    TelemetryRow(label) {
        when (style) {
            TelemetryValueStyle.TEXT -> Text(
                text = value,
                style = telemetryTextStyle(
                    TelemetryEditorialTokens.DetailValueSize,
                    TelemetryEditorialTokens.DetailValueLineHeight,
                    FontWeight.SemiBold,
                ),
                color = AudiophileOnSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f, fill = false),
            )
            TelemetryValueStyle.MONO -> Text(
                text = value,
                style = telemetryTextStyle(
                    TelemetryEditorialTokens.DsdValueSize,
                    TelemetryEditorialTokens.DsdValueLineHeight,
                    mono = true,
                ),
                color = AudiophileOnSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f, fill = false),
            )
            TelemetryValueStyle.BADGE -> Text(
                text = value,
                style = telemetryTextStyle(
                    TelemetryEditorialTokens.DsdBadgeTextSize,
                    TelemetryEditorialTokens.DsdBadgeLineHeight,
                    FontWeight.Medium,
                    mono = true,
                ),
                color = badgeColor,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .border(
                        TelemetryEditorialTokens.StrokeWidth,
                        badgeColor.copy(alpha = TelemetryEditorialTokens.OutlinedBadgeBorderAlpha),
                        RoundedCornerShape(TelemetryEditorialTokens.BadgeCorner),
                    )
                    .padding(
                        horizontal = TelemetryEditorialTokens.DsdBadgeHorizontalPadding,
                        vertical = TelemetryEditorialTokens.DsdBadgeVerticalPadding,
                    ),
            )
        }
    }
}

/** Which flag a [TelemetryStatusRow] reports; it decides the active colour. */
internal enum class TelemetryStatusKind {
    /** Direct playback: part of the signal path, teal when active. */
    DIRECT_PLAYBACK,

    /** Bit-perfect: gold when confirmed active. */
    BIT_PERFECT,
}

/**
 * Colour of a status value: teal for an active direct path, gold for an active bit-perfect
 * flag on a confirmed bit-perfect route, plain text for any other active state and the
 * secondary text colour when inactive.
 *
 * @param kind Which flag is reported.
 * @param status Current status.
 * @param isBitPerfectRoute Whether the route verdict is the confirmed bit-perfect one; gold
 *   never appears without it.
 * @return The colour, and whether the status dot is drawn.
 */
internal fun statusAppearance(
    kind: TelemetryStatusKind,
    status: TelemetryStatus,
    isBitPerfectRoute: Boolean,
): Pair<Color, Boolean> =
    when (status) {
        TelemetryStatus.ACTIVE -> when (kind) {
            TelemetryStatusKind.DIRECT_PLAYBACK -> AudiophilePrimary
            TelemetryStatusKind.BIT_PERFECT -> if (isBitPerfectRoute) HiResGold else AudiophileOnSurface
        } to true
        TelemetryStatus.ACTIVE_UNCONFIRMED -> AudiophileOnSurface to true
        TelemetryStatus.INACTIVE, TelemetryStatus.UNAVAILABLE -> AudiophileOnSurfaceVariant to false
    }

/**
 * Status row: a 6 dp dot and the state in the status colour; no dot when inactive.
 *
 * @param label Left-aligned parameter name.
 * @param kind Which flag is reported.
 * @param activeStatus Current status of the flag.
 * @param isBitPerfectRoute Whether the route verdict is the confirmed bit-perfect one.
 */
@Composable
internal fun TelemetryStatusRow(
    label: String,
    kind: TelemetryStatusKind,
    activeStatus: TelemetryStatus,
    isBitPerfectRoute: Boolean,
) {
    val (color, dot) = statusAppearance(kind, activeStatus, isBitPerfectRoute)
    val statusText = when (activeStatus) {
        TelemetryStatus.ACTIVE -> stringResource(R.string.telemetry_active)
        TelemetryStatus.ACTIVE_UNCONFIRMED -> stringResource(R.string.telemetry_active_unconfirmed)
        TelemetryStatus.INACTIVE -> stringResource(R.string.telemetry_inactive)
        TelemetryStatus.UNAVAILABLE -> stringResource(R.string.telemetry_diagnostic_unavailable)
    }
    TelemetryRow(label) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.StatusDotGap),
        ) {
            if (dot) {
                Box(
                    Modifier
                        .size(TelemetryEditorialTokens.StatusDotSize)
                        .background(color, CircleShape),
                )
            }
            Text(
                text = statusText,
                style = telemetryTextStyle(
                    TelemetryEditorialTokens.DetailValueSize,
                    TelemetryEditorialTokens.DetailValueLineHeight,
                    FontWeight.SemiBold,
                ),
                color = color,
            )
        }
    }
}

/** Shared row frame: label on the start, [value] on the end, divider along the bottom. */
@Composable
private fun TelemetryRow(label: String, value: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TelemetryEditorialTokens.DetailRowMinHeight)
            .semantics(mergeDescendants = true) {}
            .drawBehind {
                val stroke = TelemetryEditorialTokens.StrokeWidth.toPx()
                val y = size.height - stroke / 2
                drawLine(TelemetryEditorialTokens.RowDivider, Offset(0f, y), Offset(size.width, y), stroke)
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Label and value share the width evenly at most, so neither can push the other
        // out; SpaceBetween keeps the value on the end edge when both are short.
        Text(
            text = label,
            style = telemetryTextStyle(
                TelemetryEditorialTokens.DetailLabelSize,
                TelemetryEditorialTokens.DetailLabelLineHeight,
            ),
            color = AudiophileOnSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false).padding(end = TelemetryEditorialTokens.DetailRowGap),
        )
        value()
    }
}
