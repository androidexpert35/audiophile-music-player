package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialContentFrame
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTab
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTrackPhase

@Composable
private fun SheetFrame(model: QualityCheckUiModel) {
    AudiophileMusicPlayerTheme {
        EditorialContentFrame("quality-check") {
            QualityTrackSheetContent(QualityCheckSampleData.track(), model, {}, {})
        }
    }
}

private fun result(verdict: QualityVerdict, cutoff: Float, tab: QualityTab = QualityTab.SPECTROGRAM, why: Boolean = false) =
    QualityCheckUiModel(
        tab = tab, whyExpanded = why,
        phase = QualityTrackPhase.Result(QualityCheckSampleData.report(verdict)),
        spectrogram = QualityCheckSampleData.spectrogram(cutoff)
    )

@Preview(name = "Analysing", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AnalysingPreview() = SheetFrame(
    QualityCheckUiModel(phase = QualityTrackPhase.Analysing(.42f, QualityCheckSampleData.spectrogram(filledColumns = 108)))
)

@Preview(name = "Analysing, waiting", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun WaitingPreview() = SheetFrame(QualityCheckUiModel())

@Preview(name = "Genuine lossless", widthDp = 390, heightDp = 1100, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun AuthenticPreview() = SheetFrame(result(QualityVerdict.AUTHENTIC, .83f, why = true))

@Preview(name = "Hi-res from CD source", widthDp = 390, heightDp = 1000, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun CdSourcePreview() = SheetFrame(result(QualityVerdict.CD_SOURCE, .46f))

@Preview(name = "Likely lossy, average", widthDp = 390, heightDp = 1000, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun LossyPreview() = SheetFrame(result(QualityVerdict.LIKELY_LOSSY, .36f, QualityTab.AVERAGE))

@Preview(name = "Inconclusive", widthDp = 390, heightDp = 1000, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun InconclusivePreview() = SheetFrame(result(QualityVerdict.INCONCLUSIVE, .5f))

@Preview(name = "Error", widthDp = 390, heightDp = 600, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun ErrorPreview() = SheetFrame(QualityCheckUiModel(phase = QualityTrackPhase.Failed(QualityFailure.UNREADABLE)))

@Preview(name = "Cached spectrogram missing", widthDp = 390, heightDp = 1000, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SpectrogramMissingPreview() = SheetFrame(
    QualityCheckUiModel(
        phase = QualityTrackPhase.Result(QualityCheckSampleData.report(QualityVerdict.AUTHENTIC)),
        spectrogramMissing = true
    )
)
