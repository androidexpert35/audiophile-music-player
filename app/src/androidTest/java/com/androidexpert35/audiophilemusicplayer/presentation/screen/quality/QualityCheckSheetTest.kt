package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialContentFrame
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumPhase
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumRow
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityAlbumRowState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTarget
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTab
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityTrackPhase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Renders the stateless track sheet in each state; no window, ViewModel or analysis is needed. */
class QualityCheckSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private fun string(id: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    private val events = mutableListOf<QualityCheckUiEvent>()

    private fun show(initial: QualityCheckUiModel) {
        compose.setContent {
            var model by remember { mutableStateOf(initial) }
            Sheet(model) { event ->
                events += event
                if (event is QualityCheckUiEvent.SelectTab) model = model.copy(tab = event.tab)
                if (event is QualityCheckUiEvent.ToggleWhy) model = model.copy(whyExpanded = !model.whyExpanded)
            }
        }
    }

    @Composable
    private fun Sheet(model: QualityCheckUiModel, onEvent: (QualityCheckUiEvent) -> Unit) {
        AudiophileMusicPlayerTheme {
            EditorialContentFrame("quality-check", modifier = Modifier.height(640.dp)) {
                QualityTrackSheetContent(QualityCheckSampleData.track(), model, onEvent, {})
            }
        }
    }

    private fun result(verdict: QualityVerdict) = QualityCheckUiModel(
        phase = QualityTrackPhase.Result(QualityCheckSampleData.report(verdict)),
        spectrogram = QualityCheckSampleData.spectrogram()
    )

    @Test
    fun analysingShowsProgressAndCancelButNoWhy() {
        show(QualityCheckUiModel(phase = QualityTrackPhase.Analysing(.42f, null)))
        compose.onNodeWithText(string(R.string.quality_analyzing)).assertIsDisplayed()
        compose.onNodeWithText("42%").assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_cancel)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_why)).assertDoesNotExist()
    }

    @Test
    fun resultShowsVerdictLevelWordAndFooter() {
        show(result(QualityVerdict.LIKELY_LOSSY))
        compose.onNodeWithText(string(R.string.quality_verdict_lossy)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_confidence_medium)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_disclaimer)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_reanalyze)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun whyOpensTheEvidenceList() {
        show(result(QualityVerdict.AUTHENTIC))
        compose.onNodeWithText(string(R.string.quality_word_yes), substring = true).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.quality_why)).performScrollTo().performClick()
        // Three of the four sample findings are positive; each line carries its word.
        compose.onAllNodesWithText(string(R.string.quality_word_yes), substring = true).assertCountEquals(3)
        assertEquals(QualityCheckUiEvent.ToggleWhy, events.last())
    }

    @Test
    fun tabsSwitchTheChart() {
        show(result(QualityVerdict.AUTHENTIC))
        compose.onNodeWithText(string(R.string.quality_tab_spectrogram)).assertIsSelected()
        compose.onNodeWithText(string(R.string.quality_tab_average)).performClick()
        compose.onNodeWithText(string(R.string.quality_tab_average)).assertIsSelected()
        assertEquals(QualityCheckUiEvent.SelectTab(QualityTab.AVERAGE), events.last())
        compose.onNodeWithText("0 Hz").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun draggingUpFromSpectrogramScrollsToTheTrackDetails() {
        show(result(QualityVerdict.AUTHENTIC))

        compose.onNodeWithContentDescription(string(R.string.quality_tab_spectrogram), substring = true)
            .performTouchInput { swipeUp() }

        compose.onNodeWithText(string(R.string.quality_disclaimer)).assertIsDisplayed()
    }

    @Test
    fun errorShowsReasonAndRetryOnly() {
        show(QualityCheckUiModel(phase = QualityTrackPhase.Failed(QualityFailure.UNREADABLE)))
        compose.onNodeWithText(string(R.string.quality_error)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_error_unreadable)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_retry)).performClick()
        assertEquals(QualityCheckUiEvent.Retry, events.last())
        compose.onNodeWithText(string(R.string.quality_tab_average)).assertDoesNotExist()
    }

    @Test
    fun missingSpectrogramShowsReportAndPlaceholder() {
        show(
            QualityCheckUiModel(
                phase = QualityTrackPhase.Result(QualityCheckSampleData.report(QualityVerdict.AUTHENTIC)),
                spectrogramMissing = true
            )
        )
        compose.onNodeWithText(string(R.string.quality_verdict_authentic)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.quality_chart_missing)).assertIsDisplayed()
    }

    private fun albumModel(drilled: Boolean = false): QualityCheckUiModel {
        val tracks = QualityCheckSampleData.albumTracks()
        val lossy = QualityCheckSampleData.report(QualityVerdict.LIKELY_LOSSY)
        val rows = listOf(
            QualityAlbumRow(tracks[0], QualityAlbumRowState.Result(lossy)),
            QualityAlbumRow(tracks[1], QualityAlbumRowState.Running(.5f)),
            QualityAlbumRow(tracks[2], QualityAlbumRowState.Waiting),
            QualityAlbumRow(tracks[3], QualityAlbumRowState.NotVerifiable("DSD64"))
        )
        return QualityCheckUiModel(
            album = QualityTarget.OfAlbum("Night Sessions", "Aria Lenz", tracks),
            albumRows = rows,
            albumPhase = QualityAlbumPhase.Analysing(2, 3, .4f),
            track = if (drilled) tracks[0] else null,
            phase = QualityTrackPhase.Result(lossy),
            spectrogram = QualityCheckSampleData.spectrogram()
        )
    }

    @Test
    fun albumRowOpensTheTrackSheetAndBackReturns() {
        compose.setContent {
            var model by remember { mutableStateOf(albumModel()) }
            AudiophileMusicPlayerTheme {
                EditorialContentFrame("quality-check", modifier = Modifier.height(640.dp)) {
                    val onEvent: (QualityCheckUiEvent) -> Unit = { event ->
                        events += event
                        if (event is QualityCheckUiEvent.OpenTrack) model = albumModel(drilled = true)
                        if (event is QualityCheckUiEvent.BackToAlbum) model = albumModel()
                    }
                    val track = model.track
                    if (track == null) {
                        QualityAlbumSheetContent(model, onEvent, {})
                    } else {
                        QualityTrackSheetContent(track, model, onEvent, { onEvent(QualityCheckUiEvent.BackToAlbum) }, showBack = true)
                    }
                }
            }
        }
        compose.onNodeWithContentDescription(string(R.string.quality_waiting), substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription(string(R.string.quality_running), substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription(QualityCheckSampleData.albumTracks()[0].title, substring = true).performScrollTo().performClick()
        assertEquals(QualityCheckUiEvent.OpenTrack(QualityCheckSampleData.albumTracks()[0]), events.last())
        compose.onNodeWithText(string(R.string.quality_verdict_lossy)).assertIsDisplayed()
        compose.onNodeWithContentDescription(string(R.string.quality_back)).performClick()
        assertEquals(QualityCheckUiEvent.BackToAlbum, events.last())
        compose.onNodeWithContentDescription(string(R.string.quality_waiting), substring = true).performScrollTo().assertIsDisplayed()
    }
}
