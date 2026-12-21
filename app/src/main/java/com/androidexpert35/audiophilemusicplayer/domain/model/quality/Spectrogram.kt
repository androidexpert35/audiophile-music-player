package com.androidexpert35.audiophilemusicplayer.domain.model.quality

/**
 * Time × frequency picture of a track, plus its average spectrum, drawn by the quality sheet.
 *
 * Cells and average points are u8 levels: 0 = −120 dBFS or lower, 255 = 0 dBFS
 * (`round((clamp(db, −120, 0) + 120) / 120 × 255)`).
 *
 * @property columns Time columns, [COLUMNS] for a finished analysis.
 * @property rows Frequency rows from 0 Hz to [nyquistHz], [ROWS] for a finished analysis.
 * @property cells Column-major levels: for each column, rows from 0 Hz upward; size = columns × rows.
 *   During an analysis only the completed leading columns are meaningful.
 * @property average Average spectrum, [AVERAGE_POINTS] levels from 0 Hz to [nyquistHz].
 * @property nyquistHz Half the sample rate: the top of the frequency axis.
 * @property durationMs Track duration: the end of the time axis.
 */
data class Spectrogram(
    val columns: Int = COLUMNS,
    val rows: Int = ROWS,
    val cells: ByteArray,
    val average: ByteArray,
    val nyquistHz: Int,
    val durationMs: Long
) {
    /** Content equality: arrays are compared element by element. */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Spectrogram) return false
        return columns == other.columns &&
            rows == other.rows &&
            nyquistHz == other.nyquistHz &&
            durationMs == other.durationMs &&
            cells.contentEquals(other.cells) &&
            average.contentEquals(other.average)
    }

    /** Content hash consistent with [equals]. */
    override fun hashCode(): Int {
        var result = columns
        result = 31 * result + rows
        result = 31 * result + cells.contentHashCode()
        result = 31 * result + average.contentHashCode()
        result = 31 * result + nyquistHz
        result = 31 * result + durationMs.hashCode()
        return result
    }

    /** Fixed geometry shared by the analyzer, the file cache and the charts. */
    companion object {
        /** Time columns of a finished spectrogram. */
        const val COLUMNS: Int = 256

        /** Frequency rows of a finished spectrogram. */
        const val ROWS: Int = 128

        /** Points of the average spectrum. */
        const val AVERAGE_POINTS: Int = 512
    }
}
