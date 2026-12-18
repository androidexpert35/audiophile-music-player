package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import androidx.compose.ui.unit.dp

/**
 * Shared material parameters of the shell's Liquid Glass, so every layer that imitates
 * the panel glass (the panel itself and the droplet's accent copy) matches exactly.
 */
internal object LiquidGlassTokens {
    /** Frosted blur radius of the panel glass. */
    val PanelBlur = 10.dp

    /** Height of the refracting rim band of the panel lens. */
    val PanelLensHeight = 20.dp

    /** Strength of the panel lens displacement. */
    val PanelLensAmount = 32.dp

    /** Alpha of the surface-container tint laid over the glass for legibility. */
    const val TintAlpha = 0.42f
}
