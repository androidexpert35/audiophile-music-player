package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import java.util.Locale
import kotlin.math.log10

/** Speaker glyph chosen from the volume level. */
internal enum class VolumeIconLevel { Muted, Low, High }

/** Pure text and icon decisions of the volume overlay, kept apart from Compose for unit tests. */
internal object VolumeOverlayFormatter {
    /** Highest percentage that still shows the one-wave speaker. */
    private const val LOW_MAX_PCT = 50

    /**
     * Gain of the USB path under the quartic taper applied by the native pump
     * (`gain = position^4`), as text: `20 * log10(position^4) = 80 * log10(pct / 100)`.
     *
     * The decimal separator is always a point and the sign is the real minus (U+2212),
     * whatever the device locale.
     *
     * | Volume | Result       |
     * |--------|--------------|
     * | 100 %  | `0.0 dB`     |
     * |  75 %  | `−10.0 dB`   |
     * |  50 %  | `−24.1 dB`   |
     * |   1 %  | `−160.0 dB`  |
     * |   0 %  | `null` (mute)|
     *
     * @param pct Volume percentage; values above 100 behave like 100.
     * @return The gain text, or `null` at 0 % (or below), where the caller shows "mute".
     */
    fun usbGainText(pct: Int): String? {
        if (pct <= 0) return null
        if (pct >= 100) return "0.0 dB"
        val gainDb = 80.0 * log10(pct / 100.0)
        return String.format(Locale.ROOT, "%.1f dB", gainDb).replace('-', '\u2212')
    }

    /**
     * Speaker glyph for a volume level: muted at 0 %, one wave up to 50 %, two waves above.
     *
     * @param pct Volume percentage.
     */
    fun iconLevel(pct: Int): VolumeIconLevel = when {
        pct <= 0 -> VolumeIconLevel.Muted
        pct <= LOW_MAX_PCT -> VolumeIconLevel.Low
        else -> VolumeIconLevel.High
    }
}
