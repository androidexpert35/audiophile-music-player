package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import androidx.compose.ui.unit.dp

/**
 * Shared material parameters of the app's Liquid Glass panels, so every glass section of
 * the audio-details sheet reads as one material.
 */
internal object LiquidGlassTokens {
    /** Frosted blur radius of the panel glass. */
    val PanelBlur = 10.dp

    /** Height of the refracting rim band of the panel lens. */
    val PanelLensHeight = 20.dp

    /** Strength of the panel lens displacement. */
    val PanelLensAmount = 32.dp
}
