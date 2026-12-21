package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.withStyle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.AlbumQualitySummary
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.LossySourceGuess
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityConfidenceLevel
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityConfidencePolicy
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidence
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEvidenceCode
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityTone
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumRowState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTab
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.roundToInt

/**
 * Turns the domain's verdicts, evidence codes and failures into the words, colours and numbers
 * the sheet and the menu rows show, so no composable decides wording itself. The verdict is
 * always worded ("probabile", never "falso"); the confidence is a level word until the score
 * is calibrated ([QualityConfidencePolicy.SHOW_PERCENT]).
 */
internal object QualityTextResolver {

    /** Colour of a verdict; the word always accompanies it. */
    fun verdictColor(verdict: QualityVerdict): Color = when (verdict) {
        QualityVerdict.AUTHENTIC -> QualityCheckTokens.Ok
        QualityVerdict.CD_SOURCE -> QualityCheckTokens.Warn
        QualityVerdict.LIKELY_LOSSY -> QualityCheckTokens.Bad
        QualityVerdict.INCONCLUSIVE -> QualityCheckTokens.Neutral
    }

    /** Colour of an evidence line. */
    fun toneColor(tone: QualityTone): Color = when (tone) {
        QualityTone.OK -> QualityCheckTokens.Ok
        QualityTone.WARN -> QualityCheckTokens.Warn
        QualityTone.BAD -> QualityCheckTokens.Bad
        QualityTone.NEUTRAL -> QualityCheckTokens.Neutral
    }

    /** Glyph of an evidence dot, so the tone is readable without colour. */
    fun toneGlyph(tone: QualityTone): String = when (tone) {
        QualityTone.OK -> "✓"
        QualityTone.WARN, QualityTone.BAD -> "!"
        QualityTone.NEUTRAL -> "–"
    }

    @StringRes
    private fun verdictRes(verdict: QualityVerdict): Int = when (verdict) {
        QualityVerdict.AUTHENTIC -> R.string.quality_verdict_authentic
        QualityVerdict.CD_SOURCE -> R.string.quality_verdict_cd_source
        QualityVerdict.LIKELY_LOSSY -> R.string.quality_verdict_lossy
        QualityVerdict.INCONCLUSIVE -> R.string.quality_verdict_inconclusive
    }

    @StringRes
    private fun levelRes(level: QualityConfidenceLevel): Int = when (level) {
        QualityConfidenceLevel.HIGH -> R.string.quality_confidence_high
        QualityConfidenceLevel.MEDIUM -> R.string.quality_confidence_medium
        QualityConfidenceLevel.LOW -> R.string.quality_confidence_low
    }

    /** Name of a verdict. */
    @Composable
    fun verdictTitle(verdict: QualityVerdict): String = stringResource(verdictRes(verdict))

    /** Level word (Alta / Media / Bassa) of a score. */
    @Composable
    fun levelWord(score: Float): String = stringResource(levelRes(QualityConfidencePolicy.level(score)))

    /** Big number of the verdict card: the percent only once the score is calibrated. */
    @Composable
    fun confidenceValue(score: Float): String =
        if (QualityConfidencePolicy.SHOW_PERCENT) "${QualityConfidencePolicy.percent(score)}%" else levelWord(score)

    /** Value appended to the "Perché" button; empty while only the level word is shown. */
    fun whyValue(score: Float): String =
        if (QualityConfidencePolicy.SHOW_PERCENT) "${QualityConfidencePolicy.percent(score)}%" else ""

    /** One sentence under the verdict that says what the analysis found. */
    @Composable
    fun verdictSubtitle(report: QualityReport): String {
        val locale = Locale.current
        val f = report.features
        return when (report.verdict) {
            QualityVerdict.AUTHENTIC ->
                stringResource(R.string.quality_verdict_sub_authentic, formatKhz(f.bandwidthHz, locale, trimWhole = true))
            QualityVerdict.CD_SOURCE -> stringResource(
                R.string.quality_verdict_sub_cd_source,
                f.declaredBits,
                formatKhz(f.sampleRateHz, locale, trimWhole = true)
            )
            QualityVerdict.LIKELY_LOSSY -> {
                val cut = formatKhz(f.bandwidthHz, locale, trimWhole = true)
                val guess = report.sourceGuess
                if (guess == null) stringResource(R.string.quality_verdict_sub_lossy_unknown, cut)
                else stringResource(R.string.quality_verdict_sub_lossy, cut, stringResource(guessRes(guess)))
            }
            QualityVerdict.INCONCLUSIVE -> stringResource(R.string.quality_verdict_sub_inconclusive)
        }
    }

    @StringRes
    private fun guessRes(guess: LossySourceGuess): Int = when (guess) {
        LossySourceGuess.MP3_128 -> R.string.quality_guess_mp3_128
        LossySourceGuess.MP3_160 -> R.string.quality_guess_mp3_160
        LossySourceGuess.MP3_192_256 -> R.string.quality_guess_mp3_192_256
        LossySourceGuess.MP3_320_OR_AAC -> R.string.quality_guess_mp3_320_or_aac
    }

    /** Why an analysis did not complete. */
    @Composable
    fun failureText(reason: QualityFailure): String = stringResource(
        when (reason) {
            QualityFailure.UNREADABLE -> R.string.quality_error_unreadable
            QualityFailure.ANALYSIS_FAILED -> R.string.quality_error_failed
        }
    )

    /** "Sì:", "Sospetto:" or "Neutro:" that leads an evidence line. */
    @Composable
    fun evidenceWord(tone: QualityTone): String = stringResource(
        when (tone) {
            QualityTone.OK -> R.string.quality_word_yes
            QualityTone.WARN, QualityTone.BAD -> R.string.quality_word_suspect
            QualityTone.NEUTRAL -> R.string.quality_word_neutral
        }
    )

    /** Sentence of one evidence line, with its frequency or bit count when it has one. */
    @Composable
    fun evidenceText(evidence: QualityEvidence): String {
        val locale = Locale.current
        val khz = evidence.hz?.let { formatKhz(it, locale) }
        val bits = evidence.bits
        return when (evidence.code) {
            QualityEvidenceCode.CONTENT_ABOVE_22K -> stringResource(R.string.quality_ev_content_above_22k)
            QualityEvidenceCode.NO_SHARP_CUTOFF -> stringResource(R.string.quality_ev_no_sharp_cutoff)
            QualityEvidenceCode.FULL_BIT_DEPTH ->
                if (bits != null) stringResource(R.string.quality_ev_full_bit_depth, bits)
                else stringResource(R.string.quality_ev_full_bit_depth_plain)
            QualityEvidenceCode.LOW_ULTRASONIC_ENERGY ->
                if (khz != null) stringResource(R.string.quality_ev_low_ultrasonic, khz)
                else stringResource(R.string.quality_ev_low_ultrasonic_plain)
            QualityEvidenceCode.SHARP_CUTOFF ->
                if (khz != null) stringResource(R.string.quality_ev_sharp_cutoff, khz)
                else stringResource(R.string.quality_ev_sharp_cutoff_plain)
            QualityEvidenceCode.MIRRORED_BANDS -> stringResource(R.string.quality_ev_mirrored_bands)
            QualityEvidenceCode.SPECTRAL_HOLES ->
                if (khz != null) stringResource(R.string.quality_ev_spectral_holes, khz)
                else stringResource(R.string.quality_ev_spectral_holes_plain)
            QualityEvidenceCode.BIT_DEPTH_UNINFORMATIVE ->
                if (bits != null) stringResource(R.string.quality_ev_bit_depth_uninformative, bits)
                else stringResource(R.string.quality_ev_bit_depth_uninformative_plain)
            QualityEvidenceCode.NO_CONTENT_ABOVE_22K -> stringResource(R.string.quality_ev_no_content_above_22k)
            QualityEvidenceCode.STEEP_ANTI_ALIAS ->
                if (khz != null) stringResource(R.string.quality_ev_steep_anti_alias, khz)
                else stringResource(R.string.quality_ev_steep_anti_alias_plain)
            QualityEvidenceCode.PADDED_LOW_BITS ->
                if (bits != null) stringResource(R.string.quality_ev_padded_low_bits, bits)
                else stringResource(R.string.quality_ev_padded_low_bits_plain)
            QualityEvidenceCode.GENTLE_ROLLOFF ->
                if (khz != null) stringResource(R.string.quality_ev_gentle_rolloff, khz)
                else stringResource(R.string.quality_ev_gentle_rolloff_plain)
            QualityEvidenceCode.NO_ENCODER_HOLES -> stringResource(R.string.quality_ev_no_encoder_holes)
            QualityEvidenceCode.QUIET_TRACK -> stringResource(R.string.quality_ev_quiet_track)
            QualityEvidenceCode.SHORT_TRACK -> stringResource(R.string.quality_ev_short_track)
        }
    }

    /** Subtitle of the album card: "N brani su M" followed by one clause per other verdict. */
    @Composable
    fun albumSummaryText(summary: AlbumQualitySummary): String {
        val n = summary.majorityCount.takeIf { it > 0 } ?: summary.analysed
        val head = pluralStringResource(R.plurals.quality_album_summary, n, n, summary.verifiable)
        val exceptions = listOf(
            QualityVerdict.AUTHENTIC to R.plurals.quality_album_exc_authentic,
            QualityVerdict.CD_SOURCE to R.plurals.quality_album_exc_cd_source,
            QualityVerdict.LIKELY_LOSSY to R.plurals.quality_album_exc_lossy,
            QualityVerdict.INCONCLUSIVE to R.plurals.quality_album_exc_inconclusive
        ).filter { it.first != summary.verdict }.mapNotNull { (verdict, res) ->
            val count = summary.counts[verdict] ?: 0
            if (count > 0) pluralStringResource(res, count, count) else null
        }
        return (listOf(head) + exceptions).joinToString(" · ")
    }

    /** Legend of the distribution bar: each count in the colour and word of its verdict. */
    @Composable
    fun albumLegend(summary: AlbumQualitySummary): AnnotatedString {
        val parts = listOf(
            Triple(summary.counts[QualityVerdict.AUTHENTIC] ?: 0, R.plurals.quality_legend_authentic, QualityCheckTokens.Ok),
            Triple(summary.counts[QualityVerdict.CD_SOURCE] ?: 0, R.plurals.quality_legend_cd_source, QualityCheckTokens.Warn),
            Triple(summary.counts[QualityVerdict.LIKELY_LOSSY] ?: 0, R.plurals.quality_legend_lossy, QualityCheckTokens.Bad),
            Triple(summary.counts[QualityVerdict.INCONCLUSIVE] ?: 0, R.plurals.quality_legend_inconclusive, QualityCheckTokens.Neutral),
            Triple(summary.notVerifiable, R.plurals.quality_legend_not_verifiable, QualityCheckTokens.Muted)
        ).filter { it.first > 0 }.map { (count, res, colour) -> pluralStringResource(res, count, count) to colour }
        return buildAnnotatedString {
            parts.forEachIndexed { index, (text, colour) ->
                if (index > 0) append(" · ")
                withStyle(SpanStyle(color = colour, fontWeight = FontWeight.SemiBold)) { append(text) }
            }
        }
    }

    /** Status line of an album list row, in the style of the menu rows. */
    @Composable
    fun albumRowStatus(state: QualityAlbumRowState): QualityMenuRowStyle = when (state) {
        is QualityAlbumRowState.Result -> QualityMenuRowStyle(
            stringResource(R.string.quality_menu_row_verdict, verdictTitle(state.report.verdict), levelWord(state.report.score)),
            verdictColor(state.report.verdict), FontWeight.SemiBold
        )
        is QualityAlbumRowState.Running ->
            QualityMenuRowStyle(stringResource(R.string.quality_running), QualityCheckTokens.Text, FontWeight.SemiBold)
        QualityAlbumRowState.Waiting ->
            QualityMenuRowStyle(stringResource(R.string.quality_waiting), QualityCheckTokens.Muted, FontWeight.Normal)
        is QualityAlbumRowState.NotVerifiable -> QualityMenuRowStyle(
            stringResource(R.string.quality_menu_row_verdict, stringResource(R.string.quality_not_verifiable), state.codecName),
            QualityCheckTokens.Muted, FontWeight.SemiBold
        )
        is QualityAlbumRowState.Failed ->
            QualityMenuRowStyle(stringResource(R.string.quality_error), QualityCheckTokens.Neutral, FontWeight.SemiBold)
    }

    /** Spoken description of a chart: what it shows for the current state of the check. */
    @Composable
    fun chartDescription(tab: QualityTab, report: QualityReport?, analysingPercent: Int?, missing: Boolean): String {
        val locale = Locale.current
        return when {
            analysingPercent != null -> stringResource(R.string.quality_chart_description_progress, analysingPercent)
            report == null || missing -> stringResource(R.string.quality_chart_missing_description)
            else -> {
                val cut = report.verdict == QualityVerdict.LIKELY_LOSSY
                val khz = formatKhz(report.features.bandwidthHz, locale, trimWhole = true)
                stringResource(
                    when (tab) {
                        QualityTab.SPECTROGRAM ->
                            if (cut) R.string.quality_chart_description_spectrogram_cut else R.string.quality_chart_description_spectrogram
                        QualityTab.AVERAGE ->
                            if (cut) R.string.quality_chart_description_average_cut else R.string.quality_chart_description_average
                    },
                    khz
                )
            }
        }
    }

    /**
     * Frequency in kHz with the decimal mark of [locale]: one decimal ("16,0"), two when the value
     * is not a multiple of 100 Hz ("22,05"); whole kHz without decimals when [trimWhole].
     */
    fun formatKhz(hz: Int, locale: Locale, trimWhole: Boolean = false): String {
        val javaLocale = locale.platformLocale
        return when {
            trimWhole && hz % 1000 == 0 -> String.format(javaLocale, "%d", hz / 1000)
            hz % 100 == 0 -> String.format(javaLocale, "%.1f", hz / 1000.0)
            else -> String.format(javaLocale, "%.2f", hz / 1000.0)
        }
    }

    /** Frequency on a chart axis or reference line: whole kHz, e.g. "22k". */
    fun formatAxisKhz(hz: Int): String = "${(hz / 1000.0).roundToInt()}k"

    /** Duration as "m:ss" for the time axis. */
    fun formatDuration(durationMs: Long): String {
        val seconds = (durationMs / 1000L).coerceAtLeast(0L)
        return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L)
    }

    /** Short date with the device locale, e.g. "21 dic". */
    fun formatShortDate(epochMs: Long, locale: Locale): String {
        val javaLocale = locale.platformLocale
        val pattern = DateFormat.getBestDateTimePattern(javaLocale, "dMMM")
        return SimpleDateFormat(pattern, javaLocale).format(Date(epochMs))
    }
}
