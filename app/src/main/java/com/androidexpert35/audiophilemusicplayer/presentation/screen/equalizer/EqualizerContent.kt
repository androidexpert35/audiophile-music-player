package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFactoryPresets
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerBandCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerBandStrip
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerDsdCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerGraph
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerHeader
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerPreampRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerSheets
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerToolbar
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.EqualizerTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components.equalizerPresetName
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsViewport
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqAvailability
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiModel

/**
 * The equalizer page: header, preset toolbar, graph, then the band controls, or the DSD
 * explanation while nothing can be changed.
 *
 * Each part receives only what it shows, so a drag redraws the graph and the values but leaves
 * the header and toolbar alone.
 */
@Composable
internal fun EqualizerContent(
    model: EqualizerUiModel,
    onEvent: (EqualizerUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
) {
    val focusManager = LocalFocusManager.current
    val currentOnEvent by rememberUpdatedState(onEvent)
    // Any control takes the focus away from an exact field first, so what was typed is kept.
    val dispatch = remember(focusManager) {
        { event: EqualizerUiEvent ->
            if (event !is EqualizerUiEvent.TypeValue) focusManager.clearFocus()
            currentOnEvent(event)
        }
    }
    val bandCount = model.curve.bands.size
    val status = when {
        model.isLocked -> stringResource(R.string.equalizer_status_dsd)
        model.availability == EqAvailability.UNSUPPORTED_BY_DAC ->
            stringResource(R.string.equalizer_status_unsupported)
        !model.isEnabled -> stringResource(R.string.equalizer_status_off)
        else -> pluralStringResource(R.plurals.equalizer_status_bands, bandCount, bandCount, EqLimits.MAX_BANDS)
    }
    SettingsViewport(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EqualizerTokens.PagePadding, vertical = EqualizerTokens.PageTopPadding),
            verticalArrangement = Arrangement.spacedBy(EqualizerTokens.PageGap),
        ) {
            EqualizerHeader(
                status = status,
                isEnabled = model.isEnabled,
                isLocked = model.isLocked,
                onBack = remember(dispatch) { { dispatch(EqualizerUiEvent.NavigateBack) } },
                onEnabledChange = remember(dispatch) { { dispatch(EqualizerUiEvent.SetEnabled(it)) } },
            )
            EqualizerToolbar(
                presetName = equalizerPresetName(model.presets.firstOrNull { it.id == model.activePresetId }),
                isModified = model.isModified,
                canUndo = model.canUndo,
                canCompare = model.canCompare,
                isComparing = model.isComparing,
                isLocked = model.isLocked,
                onPresets = remember(dispatch) { { dispatch(EqualizerUiEvent.OpenPresets) } },
                onUndo = remember(dispatch) { { dispatch(EqualizerUiEvent.Undo) } },
                onCompare = remember(dispatch, model.isComparing) {
                    { dispatch(EqualizerUiEvent.SetComparing(!model.isComparing)) }
                },
            )
            EqualizerGraph(
                bands = model.curve.bands,
                selectedBandId = model.selectedBandId,
                sampleRateHz = model.sampleRateHz,
                isLive = model.isLive,
                isLocked = model.isLocked,
                compareLevelDb = model.compareLevelDb.takeIf { model.isComparing },
                onEvent = dispatch,
            )
            if (model.isLocked) {
                EqualizerDsdCard()
            } else {
                EqualizerBandStrip(
                    bands = model.curve.bands,
                    selectedBandId = model.selectedBandId,
                    canAdd = model.canAddBand,
                    onSelect = remember(dispatch) { { dispatch(EqualizerUiEvent.SelectBand(it)) } },
                    onAdd = remember(dispatch) { { dispatch(EqualizerUiEvent.AddBand) } },
                )
                EqualizerBandCard(band = model.selectedBand, onEvent = dispatch)
                EqualizerPreampRow(
                    preampDb = model.preampDb,
                    peakAfterPreampDb = model.peakAfterPreampDb,
                    isAuto = model.curve.preamp == EqPreamp.Auto,
                    onSlide = remember(dispatch) { { dispatch(EqualizerUiEvent.SetPreamp(it)) } },
                    onSlideFinished = remember(dispatch) { { dispatch(EqualizerUiEvent.GestureEnded) } },
                    onToggleAuto = remember(dispatch) { { dispatch(EqualizerUiEvent.ToggleAutoPreamp) } },
                )
            }
        }
        EqualizerSheets(model = model, onEvent = dispatch)
        if (snackbarHostState != null) {
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

private val previewBands = listOf(
    EqBand(1, EqFilterType.LOW_SHELF, 70f, 4f, 0.7f),
    EqBand(2, EqFilterType.PEAK, 230f, -2.5f, 1.1f),
    EqBand(3, EqFilterType.PEAK, 1_400f, 1.5f, 1.2f),
    EqBand(4, EqFilterType.PEAK, 4_200f, -3.5f, 2.4f),
    EqBand(5, EqFilterType.HIGH_SHELF, 9_500f, 2.5f, 0.7f),
)

private val previewEightBands = previewBands + listOf(
    EqBand(6, EqFilterType.PEAK, 567f, 1f, 1f),
    EqBand(7, EqFilterType.PEAK, 127f, -1f, 1f),
    EqBand(8, EqFilterType.PEAK, 2_425f, -1.5f, 1.5f),
)

private fun previewModel(
    bands: List<EqBand> = previewBands,
    isEnabled: Boolean = true,
    availability: EqAvailability = EqAvailability.AVAILABLE,
    isComparing: Boolean = false,
) = EqualizerUiModel(
    isEnabled = isEnabled,
    availability = availability,
    curve = EqCurve(bands),
    selectedBandId = bands.getOrNull(3)?.id,
    isComparing = isComparing,
    canUndo = true,
    presets = EqFactoryPresets.ALL,
    activePresetId = EqFactoryPresets.VOCAL_ID,
    isModified = true,
    preampDb = -3.9,
    peakAfterPreampDb = 0.0,
    compareLevelDb = -2.8,
)

@Composable
private fun PreviewPage(model: EqualizerUiModel) {
    AudiophileMusicPlayerTheme { EqualizerContent(model = model, onEvent = {}) }
}

@Preview(name = "On", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EqualizerOnPreview() = PreviewPage(previewModel())

@Preview(name = "Off", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EqualizerOffPreview() = PreviewPage(previewModel(isEnabled = false))

@Preview(name = "No bands", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EqualizerEmptyPreview() = PreviewPage(previewModel(bands = emptyList()))

@Preview(name = "Eight bands", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EqualizerEightBandsPreview() = PreviewPage(previewModel(bands = previewEightBands))

@Preview(name = "Comparing", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EqualizerComparingPreview() = PreviewPage(previewModel(isComparing = true))

@Preview(name = "DSD", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EqualizerDsdPreview() =
    PreviewPage(previewModel(availability = EqAvailability.DSD_TRANSPORT))

@Preview(name = "Unsupported DAC", widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun EqualizerUnsupportedPreview() =
    PreviewPage(previewModel(availability = EqAvailability.UNSUPPORTED_BY_DAC))

@Preview(
    name = "Font 1.3",
    widthDp = 390,
    heightDp = 844,
    fontScale = 1.3f,
    showBackground = true,
    backgroundColor = 0xFF090B10,
)
@Composable
private fun EqualizerLargeFontPreview() = PreviewPage(previewModel())
