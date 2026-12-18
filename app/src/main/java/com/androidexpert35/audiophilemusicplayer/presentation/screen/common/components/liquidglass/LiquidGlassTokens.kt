package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Shared material parameters of the app's Liquid Glass, so every glass surface (the shell
 * panel, the tab droplet, the player card and its controls) reads as one material.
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

    /** Refracting rim band of a glass button (transport controls, action chips). */
    val ButtonLensHeight = 12.dp

    /** Lens displacement of a glass button. */
    val ButtonLensAmount = 20.dp

    /**
     * How far a pressed glass button swells, added to its height (iOS-style press swell).
     * Expressed as a length so small and large buttons grow by the same visual amount.
     */
    val ButtonPressSwell = 6.dp

    /** Rim band of a small glass chip (the audio-format pill), sized for its ~28 dp height. */
    val ChipLensHeight = 8.dp

    /** Lens displacement of a small glass chip. */
    val ChipLensAmount = 12.dp

    /** Press swell of a small glass chip; the button swell would balloon a short pill. */
    val ChipPressSwell = 3.dp

    /**
     * Warm-brown fill of the hi-res audio-format pill (the Tidal-style badge brown `#3B2E25`)
     * at 45 % so the glass still shows through.
     */
    val HiResChipTint = Color(0x733B2E25)

    /** Alpha of the neutral surface tint on an idle glass button. */
    const val ButtonTintAlpha = 0.30f

    /** Alpha of the accent-container fill on an active toggle button (shuffle / repeat on). */
    const val ActiveButtonTintAlpha = 0.75f

    /** Shadow radius of a free-floating glass button (action chips). */
    val ButtonShadowRadius = 12.dp

    /** Shadow opacity of a free-floating glass button. */
    const val ButtonShadowAlpha = 0.25f

    /** Alpha of the accent fill on the primary (play / pause) glass button. */
    const val AccentButtonTintAlpha = 0.88f

    /** Width of the seek-bar glass thumb. */
    val SeekThumbWidth = 31.dp

    /** Height of the seek-bar glass thumb. */
    val SeekThumbHeight = 20.dp

    /** Scale of the seek-bar thumb while it is held, when it turns into a clear lens. */
    const val SeekThumbPressedScale = 1.5f

    /** Height of the seek-bar track the thumb slides along. */
    val SeekTrackHeight = 6.dp

    /**
     * Height of the seek slider: the 6 dp track sits 12 dp from the time labels above and
     * exactly fits the held thumb (20 dp × 1.5). The Material slider it replaced took 48 dp;
     * the difference is returned around the seek bar ([SeekBarVerticalInset]) and in the
     * player card's row spacing, so the card and the artwork keep their original size
     * (checked side by side on the Oppo).
     */
    val SeekTouchHeight = 30.dp

    /**
     * Space added above the time labels and below the slider, so tightening the labels to the
     * track does not shrink the player card.
     */
    val SeekBarVerticalInset = 6.dp

    /** Rim band of the held seek thumb's lens. */
    val SeekThumbLensHeight = 10.dp

    /** Lens displacement of the held seek thumb. */
    val SeekThumbLensAmount = 14.dp

    /** Drop-shadow radius of the seek thumb. */
    val SeekThumbShadowRadius = 6.dp

    /** Inner-shadow radius of the held seek thumb. */
    val SeekThumbInnerShadowRadius = 5.dp

    /** Fraction moved by one arrow-key press on the seek slider. */
    const val SeekKeyStep = 0.05f
}
