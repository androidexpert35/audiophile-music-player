package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand

/**
 * Numbers bands the way the listener reads them: left to right by frequency.
 *
 * A number is only a label. Selection always follows the band id, so a point dragged past its
 * neighbour takes the neighbour's number while staying selected.
 */
object EqBandNumbering {
    /** Bands from the lowest to the highest frequency; equal frequencies keep their order. */
    fun ordered(bands: List<EqBand>): List<EqBand> = bands.sortedBy { it.frequencyHz }

    /** Number shown for each band id, starting at 1. */
    fun numbers(bands: List<EqBand>): Map<Int, Int> =
        ordered(bands).mapIndexed { index, band -> band.id to index + 1 }.toMap()
}
