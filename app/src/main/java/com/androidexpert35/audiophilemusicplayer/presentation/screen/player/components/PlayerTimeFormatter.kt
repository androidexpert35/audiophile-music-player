package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import java.util.Locale

/**
 * Formats the elapsed and remaining time labels under the player seek bar.
 *
 * Minutes are not zero-padded (`"1:37"`); tracks of an hour or more gain an hour field
 * (`"1:02:05"`). The remaining label uses the U+2212 minus sign so it lines up with
 * tabular digits.
 */
internal object PlayerTimeFormatter {

    /** Typographic minus sign (U+2212) prefixed to the remaining time. */
    const val MINUS_SIGN: Char = '−'

    /**
     * Formats an elapsed position.
     *
     * @param positionMs Position in milliseconds; negative values count as zero.
     * @return Label such as `"1:37"`.
     */
    fun formatElapsed(positionMs: Long): String = formatClock(positionMs)

    /**
     * Formats the time left until the end of the track.
     *
     * @param positionMs Displayed position in milliseconds.
     * @param durationMs Track duration in milliseconds.
     * @return Label such as `"−7:48"`, rounded up to whole seconds; `"−0:00"` when the
     *   duration is unknown or passed.
     */
    fun formatRemaining(positionMs: Long, durationMs: Long): String {
        val remainingMs = (durationMs - positionMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        // Round up to whole seconds, so elapsed + remaining always adds up to the total
        // (1:37.4 of 9:25 shows −7:48, not −7:47).
        val roundedUpMs = (remainingMs + 999L) / 1000L * 1000L
        return "$MINUS_SIGN${formatClock(roundedUpMs)}"
    }

    private fun formatClock(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
