package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRoboto
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono

/**
 * Builds a text style of the Editorial audio details sheet.
 *
 * Text is centred in its line box like CSS half-leading, so the mockup's line heights
 * translate one to one.
 *
 * @param size Font size in reference sp.
 * @param lineHeight Line box height in reference sp.
 * @param weight Font weight.
 * @param letterSpacing Tracking in reference sp.
 * @param mono Whether to use Roboto Mono, reserved for technical values.
 * @return The style; colour is left to the caller.
 */
internal fun telemetryTextStyle(
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    letterSpacing: TextUnit = 0.sp,
    mono: Boolean = false,
): TextStyle = TextStyle(
    fontFamily = if (mono) EditorialRobotoMono else EditorialRoboto,
    fontSize = size,
    lineHeight = lineHeight,
    fontWeight = weight,
    letterSpacing = letterSpacing,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)
