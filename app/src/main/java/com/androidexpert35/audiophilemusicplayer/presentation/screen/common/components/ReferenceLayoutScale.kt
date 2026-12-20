package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

/** Width of the shared Editorial artboard in system dp. */
internal const val ReferenceLayoutWidthDp = 390f

/** Maps the available system [widthDp] to the Editorial reference frame. */
internal fun appLayoutScale(widthDp: Float): Float =
    (widthDp / ReferenceLayoutWidthDp).coerceIn(0.8f, 1.15f)
