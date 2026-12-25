package com.androidexpert35.audiophilemusicplayer.presentation.screen

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.data.repository.EqualizerRepositoryImpl
import com.androidexpert35.audiophilemusicplayer.data.repository.SessionDiagnostics
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.repository.AudioTelemetryRepository
import com.androidexpert35.audiophilemusicplayer.domain.repository.TextDocumentRepository
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ImportEqCurveUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ManageEqPresetsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveAudioTelemetryUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveEqualizerUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ReadTextDocumentUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetEqComparingUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetEqualizerEnabledUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.UpdateEqCurveUseCase
import com.androidexpert35.audiophilemusicplayer.presentation.error.AudiophileUiErrorMapper
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.EqualizerContent
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EQUALIZER_GRAPH_TAG
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqGraphGeometry
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerViewModel
import com.tony.coreui.data.navigation.NavigationManagerImpl
import com.tony.coreui.data.strings.AndroidStringResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The equalizer's main flow on a real ViewModel and repository: switch on, add bands with "+"
 * and a double tap, drag a point, undo, load a preset and compare.
 */
class EqualizerFlowTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @After
    fun tearDown() = scope.cancel()

    private fun viewModel(): EqualizerViewModel {
        val preferences = context.getSharedPreferences("equalizer_flow_test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val repository = EqualizerRepositoryImpl(preferences, scope)
        val resolver = AndroidStringResolver(context)
        return EqualizerViewModel(
            observeEqualizerUseCase = ObserveEqualizerUseCase(repository),
            setEqualizerEnabledUseCase = SetEqualizerEnabledUseCase(repository),
            updateEqCurveUseCase = UpdateEqCurveUseCase(repository),
            setEqComparingUseCase = SetEqComparingUseCase(repository),
            manageEqPresetsUseCase = ManageEqPresetsUseCase(repository),
            importEqCurveUseCase = ImportEqCurveUseCase(repository),
            readTextDocumentUseCase = ReadTextDocumentUseCase(
                object : TextDocumentRepository {
                    override suspend fun readText(uri: String, maxChars: Int): String? = null
                },
            ),
            observeAudioTelemetryUseCase = ObserveAudioTelemetryUseCase(
                object : AudioTelemetryRepository {
                    override fun observeAudioTelemetry() = flowOf(AudioTelemetry.IDLE)
                    override fun reloadTelemetry() = Unit
                },
            ),
            navigationManager = NavigationManagerImpl(),
            stringResolver = resolver,
            uiErrorMapper = AudiophileUiErrorMapper(resolver, SessionDiagnostics),
        )
    }

    private fun band(number: Int, frequency: String) =
        context.getString(R.string.equalizer_band_label, number, frequency)

    @Test
    fun mainFlow() {
        lateinit var viewModel: EqualizerViewModel
        compose.runOnUiThread { viewModel = viewModel() }
        compose.setContent {
            val state by viewModel.uiState.collectAsState()
            AudiophileMusicPlayerTheme {
                state.data?.let { EqualizerContent(model = it, onEvent = viewModel::onEvent) }
            }
        }
        fun model() = requireNotNull(viewModel.uiState.value.data)

        compose.onNodeWithText(context.getString(R.string.equalizer_status_off)).assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.equalizer_title)).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.equalizer_add_band))
            .performScrollTo().performClick()
        compose.onNodeWithContentDescription(band(1, "800")).performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag(EQUALIZER_GRAPH_TAG).performScrollTo().performTouchInput {
            doubleClick(Offset(width * 0.15f, height * 0.3f))
        }
        compose.runOnIdle { assertEquals(2, model().curve.bands.size) }

        compose.onNodeWithTag(EQUALIZER_GRAPH_TAG).performTouchInput {
            val x = EqGraphGeometry.x(800f) / EqGraphGeometry.WIDTH * width
            val y = EqGraphGeometry.ZERO_Y / EqGraphGeometry.HEIGHT * height
            swipe(Offset(x, y), Offset(x, y - height * 0.2f))
        }
        compose.runOnIdle { assert(model().selectedBand?.let { it.gainDb > 0f } == true) }
        compose.onNodeWithContentDescription(context.getString(R.string.equalizer_cd_undo))
            .performScrollTo().performClick()
        compose.runOnIdle { assertEquals(0f, model().selectedBand?.gainDb) }

        val flat = context.getString(R.string.equalizer_preset_flat)
        compose.onNodeWithContentDescription(context.getString(R.string.equalizer_cd_open_presets, flat))
            .performClick()
        compose.onNodeWithText(context.getString(R.string.equalizer_preset_vocal))
            .performScrollTo().performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(4, model().curve.bands.size) }

        compose.onNodeWithText(context.getString(R.string.equalizer_compare)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, model().isComparing) }
    }
}
