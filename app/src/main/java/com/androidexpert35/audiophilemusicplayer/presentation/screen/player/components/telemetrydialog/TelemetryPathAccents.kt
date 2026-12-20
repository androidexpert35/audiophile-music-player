package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.ui.graphics.Color

/**
 * Colours of the hero badge, the signal-path rail and the output stage for one snapshot.
 *
 * Gold is reserved for bit-perfect evidence (badge and verdict), teal marks a confirmed
 * signal path, lavender marks Bluetooth, and everything else stays neutral.
 *
 * @property isGoldBadge Whether the badge is the gold BIT-PERFECT seal.
 * @property accent Badge outline/text and verdict sentence colour.
 * @property rail Colour of the connecting rail.
 * @property outputRing Ring colour of the output stage circle.
 * @property outputIcon Icon colour of the output stage.
 */
internal data class TelemetryPathAccents(
    val isGoldBadge: Boolean,
    val accent: Color,
    val rail: Color,
    val outputRing: Color,
    val outputIcon: Color,
)
