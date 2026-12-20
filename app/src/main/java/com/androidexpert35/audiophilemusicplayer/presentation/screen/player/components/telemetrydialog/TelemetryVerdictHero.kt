package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerOutputRoute
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import java.util.Locale

/** Test tag of the gold BIT-PERFECT badge. */
internal const val TelemetryGoldBadgeTag = "telemetry_badge_gold"

/** Test tag of the outlined route badge shown for every other verdict. */
internal const val TelemetryOutlinedBadgeTag = "telemetry_badge_outlined"

/** Test tag of the hero's large format row. */
internal const val TelemetryFormatRowTag = "telemetry_format_row"

/**
 * Flat verdict hero: badge and verdict sentence, the large engine output format, the mono
 * spec line and one plain sentence. Never shows a guessed Bluetooth format: the numbers
 * are always the engine output.
 *
 * @param audioFormat File-level format, for the channel layout.
 * @param telemetry Current telemetry snapshot.
 * @param modifier Optional [Modifier] for the hero column.
 */
@Composable
internal fun TelemetryVerdictHero(
    audioFormat: AudioFormat,
    telemetry: AudioTelemetry,
    modifier: Modifier = Modifier,
) {
    val accents = pathAccents(telemetry)
    val bluetooth = isBluetoothRoute(telemetry)
    val verdict = outputVerdict(telemetry)
    val stream = telemetry.streamInfo
    Column(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.BadgeRowGap),
        ) {
            if (accents.isGoldBadge) {
                GoldBadge(stringResource(R.string.telemetry_bit_perfect))
            } else {
                OutlinedBadge(routeLabel(telemetry), accents.accent)
            }
            Text(
                text = if (bluetooth) stringResource(R.string.telemetry_system_managed)
                    else standardOutputStateLabel(verdict),
                style = telemetryTextStyle(
                    TelemetryEditorialTokens.VerdictSize,
                    TelemetryEditorialTokens.VerdictLineHeight,
                    FontWeight.SemiBold,
                ),
                color = accents.accent,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Spacer(Modifier.height(TelemetryEditorialTokens.FormatTopGap))
        FormatRow(heroFormatParts(stream))
        Spacer(Modifier.height(TelemetryEditorialTokens.SpecLineTopGap))
        Text(
            text = heroSpecLine(
                stream = stream,
                channelCount = audioFormat.channelCount,
                deviceName = telemetry.bitPerfectDiagnostics?.activeDeviceName,
                bluetooth = bluetooth,
                engineOutputLabel = stringResource(R.string.telemetry_pipeline_engine_output),
                dsdModeLabel = (stream as? OutputStreamInfo.Dsd)?.let { formatDsdOutputMode(it.outputMode) },
            ),
            style = telemetryTextStyle(
                TelemetryEditorialTokens.SpecLineSize,
                TelemetryEditorialTokens.SpecLineLineHeight,
                letterSpacing = TelemetryEditorialTokens.SpecLineLetterSpacing,
                mono = true,
            ),
            color = AudiophileOnSurfaceVariant,
        )
        Spacer(Modifier.height(TelemetryEditorialTokens.SentenceTopGap))
        Text(
            text = heroSentenceRes(telemetry)?.let { stringResource(it) } ?: standardOutputExplanation(verdict),
            style = telemetryTextStyle(
                TelemetryEditorialTokens.SentenceSize,
                TelemetryEditorialTokens.SentenceLineHeight,
            ),
            color = AudiophileOnSurfaceVariant,
        )
    }
}

/** Localized route name shown, uppercase, in the outlined badge ("BLUETOOTH", "USB DAC"). */
@Composable
private fun routeLabel(telemetry: AudioTelemetry): String = stringResource(
    when (PlayerOutputRoute.from(telemetry)) {
        PlayerOutputRoute.USB_DAC -> R.string.player_output_usb_dac
        PlayerOutputRoute.BLUETOOTH -> R.string.player_output_bluetooth
        PlayerOutputRoute.WIRED -> R.string.player_output_wired
        PlayerOutputRoute.BUILT_IN -> R.string.player_output_speaker
        PlayerOutputRoute.GENERIC -> R.string.telemetry_output_device_fallback
    }
)

/** Gold gradient seal with a soft glow, reserved for a confirmed bit-perfect path. */
@Composable
private fun GoldBadge(label: String) {
    val shape = RoundedCornerShape(TelemetryEditorialTokens.BadgeCorner)
    Text(
        text = label.uppercase(Locale.getDefault()),
        style = telemetryTextStyle(
            TelemetryEditorialTokens.BadgeTextSize,
            TelemetryEditorialTokens.BadgeLineHeight,
            FontWeight.ExtraBold,
            TelemetryEditorialTokens.GoldBadgeLetterSpacing,
        ),
        color = TelemetryEditorialTokens.GoldBadgeInk,
        maxLines = 1,
        modifier = Modifier
            .testTag(TelemetryGoldBadgeTag)
            .dropShadow(
                shape,
                Shadow(TelemetryEditorialTokens.GoldBadgeGlowRadius, TelemetryEditorialTokens.GoldBadgeGlow),
            )
            .background(GoldBadgeBrush, shape)
            .padding(
                horizontal = TelemetryEditorialTokens.GoldBadgeHorizontalPadding,
                vertical = TelemetryEditorialTokens.GoldBadgeVerticalPadding,
            ),
    )
}

/** CSS `linear-gradient(135deg, …)`: from the top-left corner to the bottom-right one. */
private val GoldBadgeBrush = Brush.linearGradient(
    0f to TelemetryEditorialTokens.GoldBadgeLight,
    TelemetryEditorialTokens.GoldBadgeMidStop to TelemetryEditorialTokens.GoldBadgeMid,
    1f to TelemetryEditorialTokens.GoldBadgeDark,
)

/** Outlined badge in the verdict accent, for every verdict but bit-perfect. */
@Composable
private fun OutlinedBadge(label: String, accent: Color) {
    val shape = RoundedCornerShape(TelemetryEditorialTokens.BadgeCorner)
    Text(
        text = label.uppercase(Locale.getDefault()),
        style = telemetryTextStyle(
            TelemetryEditorialTokens.BadgeTextSize,
            TelemetryEditorialTokens.BadgeLineHeight,
            FontWeight.Bold,
            TelemetryEditorialTokens.OutlinedBadgeLetterSpacing,
        ),
        color = accent,
        maxLines = 1,
        modifier = Modifier
            .testTag(TelemetryOutlinedBadgeTag)
            .border(
                TelemetryEditorialTokens.StrokeWidth,
                accent.copy(alpha = TelemetryEditorialTokens.OutlinedBadgeBorderAlpha),
                shape,
            )
            .padding(
                horizontal = TelemetryEditorialTokens.OutlinedBadgeHorizontalPadding,
                vertical = TelemetryEditorialTokens.OutlinedBadgeVerticalPadding,
            ),
    )
}

/** Large format numbers on one baseline, split by a short vertical hairline. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormatRow(parts: List<HeroFormatPart>) {
    val numberStyle = telemetryTextStyle(
        TelemetryEditorialTokens.FormatNumberSize,
        TelemetryEditorialTokens.FormatNumberLineHeight,
        FontWeight.SemiBold,
        TelemetryEditorialTokens.FormatNumberLetterSpacing,
    ).copy(fontFeatureSettings = "tnum", color = AudiophileOnSurface)
    val unitStyle = SpanStyle(
        fontFamily = EditorialRoboto,
        fontSize = TelemetryEditorialTokens.FormatUnitSize,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        color = AudiophileOnSurfaceVariant,
    )
    // Wraps instead of clipping when a large font makes "DSD256 | 11,3 MHz" wider than the column.
    FlowRow(Modifier.testTag(TelemetryFormatRowTag), itemVerticalAlignment = Alignment.CenterVertically) {
        parts.forEachIndexed { index, part ->
            if (index > 0) {
                Spacer(
                    Modifier
                        .padding(horizontal = TelemetryEditorialTokens.FormatSeparatorGap)
                        .width(TelemetryEditorialTokens.StrokeWidth)
                        .height(TelemetryEditorialTokens.FormatSeparatorHeight)
                        .background(TelemetryEditorialTokens.FormatSeparatorColor),
                )
            }
            Text(
                text = buildAnnotatedString {
                    append(part.number)
                    part.unit?.let { unit -> withStyle(unitStyle) { append(" $unit") } }
                },
                style = numberStyle,
                maxLines = 1,
            )
        }
    }
}
