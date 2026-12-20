package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

/**
 * Classifies the shared quality badges used in the player, library and album carousel.
 */
internal sealed interface PlayerQualityTag {

    /** Hi-Res source, rendered with the localized "HI-RES" label. */
    data object HiRes : PlayerQualityTag

    /**
     * Native DSD source, rendered with its rate family label.
     *
     * @property rateLabel DSD family name such as `"DSD64"`.
     */
    data class Dsd(val rateLabel: String) : PlayerQualityTag
}
