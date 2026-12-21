package com.androidexpert35.audiophilemusicplayer.data.quality

import java.io.Closeable

/**
 * One analysis of one file: advanced in short steps so it can be cancelled and so its partial
 * spectrogram can be shown while it runs. Closing releases the decoder and the file source.
 */
interface QualityAnalysisSession : Closeable {

    /**
     * Analyses for about [budgetMs] milliseconds.
     *
     * @return Progress in permille (`0..1000`, `1000` = finished) or a negative value on error.
     */
    fun step(budgetMs: Int): Int

    /**
     * Copies the spectrogram columns completed so far.
     *
     * @param cells Destination, `Spectrogram.COLUMNS * Spectrogram.ROWS` bytes, column-major.
     * @return Number of completed columns, or a negative value on error.
     */
    fun snapshot(cells: ByteArray): Int

    /**
     * Reads the final result once [step] reported `1000`.
     *
     * @return The result, or `null` when the analysis did not finish or failed.
     */
    fun result(): QualityAnalysisResult?
}
