package com.androidexpert35.audiophilemusicplayer.presentation.screen.quality

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityVerdict
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialContentFrame
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality.QualityCheckUiEvent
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
            var model by mutableStateOf(initial)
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
            EditorialContentFrame("quality-check") {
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
        compose.onNodeWithText(string(R.string.quality_word_yes), substring = true).assertExists()
        assertEquals(QualityCheckUiEvent.ToggleWhy, events.last())
    }

    @Test
    fun tabsSwitchTheChart() {
        show(result(QualityVerdict.AUTHENTIC))
        compose.onNodeWithText(string(R.string.quality_tab_spectrogram)).assertIsSelected()
        compose.onNodeWithText(string(R.string.quality_tab_average)).performClick()
        compose.onNodeWithText(string(R.string.quality_tab_average)).assertIsSelected()
        assertEquals(QualityCheckUiEvent.SelectTab(QualityTab.AVERAGE), events.last())
        compose.onNodeWithText("0 Hz").assertIsDisplayed()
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
}
