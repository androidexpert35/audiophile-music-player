package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

/** Width in dp of the reference phone the designs are checked on (1080 px at 420 dpi). */
internal const val ReferenceLayoutWidthDp = 411.43f

/** Smallest scale applied, so split screen and very narrow windows stay usable. */
private const val MinReferenceLayoutScale = 0.8f

/**
 * Scale that fits a layout designed on the reference phone to the current window width.
 *
 * OEM skins (Samsung, Oppo…) ship a larger default display size, which leaves fewer dp across the
 * screen and makes every dp-sized control look bigger. Multiplying the density by this factor gives
 * the layout the same proportions as on the reference phone. Wider windows keep scale 1.
 *
 * @param widthDp Available width in system dp.
 */
internal fun referenceLayoutScale(widthDp: Float): Float =
    (widthDp / ReferenceLayoutWidthDp).coerceIn(MinReferenceLayoutScale, 1f)
