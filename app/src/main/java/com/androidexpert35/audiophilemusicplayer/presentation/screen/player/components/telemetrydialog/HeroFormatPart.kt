package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

/**
 * One number of the hero's large format row, such as `96` + `kHz` or `DSD128` alone.
 *
 * @property number Value drawn at the large size.
 * @property unit Unit drawn after a space at the small size, or `null` for none.
 */
internal data class HeroFormatPart(val number: String, val unit: String?)
