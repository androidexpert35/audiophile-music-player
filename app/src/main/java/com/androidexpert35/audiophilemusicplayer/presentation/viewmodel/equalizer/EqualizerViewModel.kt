package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

import androidx.lifecycle.viewModelScope
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioTelemetry
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.OutputStreamInfo
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqCurve
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqParseResult
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreset
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqResponse
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqState
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.preampDb
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.sanitized
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ImportEqCurveUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ManageEqPresetsUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveAudioTelemetryUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveEqualizerUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ReadTextDocumentUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetEqComparingUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.SetEqualizerEnabledUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.UpdateEqCurveUseCase
import com.tony.coreui.data.strings.StringResolver
import com.tony.coreui.presentation.error.UiErrorMapper
import com.tony.coreui.presentation.navigation.NavigationManager
import com.tony.coreui.presentation.viewmodel.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Drives the parametric equalizer screen: turns gestures and controls into curve edits, keeps
 * the undo history and reflects what the player can do with the curve right now.
 *
 * The repository behind the use cases is the truth for the curve; this class only holds what
 * belongs to the screen: the selected band and the undo steps.
 */
@HiltViewModel
class EqualizerViewModel @Inject constructor(
    private val observeEqualizerUseCase: ObserveEqualizerUseCase,
    private val setEqualizerEnabledUseCase: SetEqualizerEnabledUseCase,
    private val updateEqCurveUseCase: UpdateEqCurveUseCase,
    private val setEqComparingUseCase: SetEqComparingUseCase,
    private val manageEqPresetsUseCase: ManageEqPresetsUseCase,
    private val importEqCurveUseCase: ImportEqCurveUseCase,
    private val readTextDocumentUseCase: ReadTextDocumentUseCase,
    observeAudioTelemetryUseCase: ObserveAudioTelemetryUseCase,
    navigationManager: NavigationManager,
    stringResolver: StringResolver,
    uiErrorMapper: UiErrorMapper,
) : BaseViewModel<EqualizerUiModel, EqualizerUiEvent, EqualizerUiEffect>(
    navigationManager = navigationManager,
    stringResolver = stringResolver,
    uiErrorMapper = uiErrorMapper,
) {

    private data class Playback(val availability: EqAvailability, val sampleRateHz: Int)

    private data class ScreenState(
        val selectedBandId: Int? = null,
        val canUndo: Boolean = false,
        val sheet: EqSheet? = null,
    )

    private val history = EqUndoHistory()
    private val screen = MutableStateFlow(ScreenState())
    private var playback = Playback(EqAvailability.AVAILABLE, EqualizerUiModel.DEFAULT_SAMPLE_RATE_HZ)

    init {
        val playbackFlow = observeAudioTelemetryUseCase()
            .onStart { emit(AudioTelemetry.IDLE) }
            .map(::playbackOf)
            .distinctUntilChanged()
            .onEach {
                playback = it
                // Where the curve cannot act there is nothing to compare, and no button to stop it.
                if (it.availability != EqAvailability.AVAILABLE) setEqComparingUseCase(false)
                // A sheet left open would offer actions that the locked screen refuses.
                if (it.availability == EqAvailability.DSD_TRANSPORT) show(null)
            }

        combine(
            observeEqualizerUseCase(),
            setEqComparingUseCase.isComparing,
            manageEqPresetsUseCase.observe(),
            playbackFlow,
            screen,
        ) { state, isComparing, presets, playback, screenState ->
            render(state, isComparing, presets, playback, screenState)
        }
            .onEach { setSuccessState(it) }
            .launchIn(viewModelScope)
    }

    override fun handleEvent(event: EqualizerUiEvent) {
        when (event) {
            EqualizerUiEvent.NavigateBack -> navigateUp()
            EqualizerUiEvent.ScreenClosed -> setEqComparingUseCase(false)
            is EqualizerUiEvent.SetEnabled -> unlessLocked { setEqualizerEnabledUseCase(event.isEnabled) }
            is EqualizerUiEvent.SetComparing -> unlessLocked { setEqComparingUseCase(event.isComparing) }
            EqualizerUiEvent.Undo -> unlessLocked(::undo)
            is EqualizerUiEvent.SelectBand -> {
                history.endGesture()
                select(event.id)
            }
            EqualizerUiEvent.AddBand -> addBand(null, 0f)
            is EqualizerUiEvent.AddBandAt -> addBand(event.frequencyHz, event.gainDb)
            is EqualizerUiEvent.DragBand -> editBand(event.id, isGesture = true) { band ->
                band.copy(
                    frequencyHz = event.frequencyHz,
                    gainDb = if (EqGraphGeometry.hasGain(band.type)) event.gainDb else band.gainDb,
                )
            }
            EqualizerUiEvent.GestureEnded -> history.endGesture()
            is EqualizerUiEvent.SetType -> editSelected { it.copy(type = event.type) }
            EqualizerUiEvent.ToggleBandEnabled -> editSelected { it.copy(isEnabled = !it.isEnabled) }
            EqualizerUiEvent.DeleteBand -> deleteSelected()
            is EqualizerUiEvent.SetFrequency ->
                editSelected(isGesture = true) { it.copy(frequencyHz = event.frequencyHz) }
            is EqualizerUiEvent.SetGain -> editSelected(isGesture = true) { it.copy(gainDb = event.gainDb) }
            is EqualizerUiEvent.SetQ -> editSelected(isGesture = true) { it.copy(q = event.q) }
            is EqualizerUiEvent.TypeValue -> typeValue(event)
            is EqualizerUiEvent.SetPreamp -> edit(isGesture = true) {
                it.copy(preamp = EqPreamp.Manual((event.db * 10f).roundToInt() / 10f))
            }
            EqualizerUiEvent.ToggleAutoPreamp -> toggleAutoPreamp()
            is EqualizerUiEvent.LoadPreset -> unlessLocked { loadPreset(event.id) }
            is EqualizerUiEvent.SavePreset -> manageEqPresetsUseCase.save(event.name)
            is EqualizerUiEvent.RenamePreset -> rename(event)
            is EqualizerUiEvent.DeletePreset -> manageEqPresetsUseCase.delete(event.id)
            EqualizerUiEvent.OpenPresets -> unlessLocked { show(EqSheet.Presets) }
            EqualizerUiEvent.CloseSheet -> show(null)
            EqualizerUiEvent.RequestImport -> emitEffect(EqualizerUiEffect.OpenDocumentPicker)
            is EqualizerUiEvent.DocumentPicked -> openImport(event.uri)
            is EqualizerUiEvent.ConfirmImport -> unlessLocked { import(event.text) }
        }
    }

    override fun onCleared() {
        setEqComparingUseCase(false)
        super.onCleared()
    }

    private fun playbackOf(telemetry: AudioTelemetry): Playback {
        val stream = telemetry.streamInfo
        val availability = when {
            stream is OutputStreamInfo.Dsd && !stream.isResampled -> EqAvailability.DSD_TRANSPORT
            telemetry.eqStatus == EqStatus.UnsupportedByDac -> EqAvailability.UNSUPPORTED_BY_DAC
            else -> EqAvailability.AVAILABLE
        }
        val rate = (stream as? OutputStreamInfo.Pcm)?.sampleRateHz
            ?: (stream as? OutputStreamInfo.Dsd)?.pcmOutput?.sampleRateHz
        return Playback(availability, rate?.takeIf { it > 0 } ?: EqualizerUiModel.DEFAULT_SAMPLE_RATE_HZ)
    }

    private fun render(
        state: EqState,
        isComparing: Boolean,
        presets: List<EqPreset>,
        playback: Playback,
        screen: ScreenState,
    ): EqualizerUiModel {
        val curve = state.curve
        val rate = playback.sampleRateHz
        val preamp = curve.preampDb(rate)
        return EqualizerUiModel(
            isEnabled = state.isEnabled,
            availability = playback.availability,
            curve = curve,
            selectedBandId = selectedIn(curve, screen.selectedBandId),
            sampleRateHz = rate,
            isComparing = isComparing,
            canUndo = screen.canUndo,
            presets = presets,
            activePresetId = state.activePresetId,
            isModified = state.isModified,
            preampDb = preamp,
            peakAfterPreampDb = EqResponse.peakDb(curve.bands, rate) + preamp,
            compareLevelDb = if (isComparing) preamp + EqResponse.levelMatchDb(curve.bands, rate) else 0.0,
            sheet = screen.sheet,
        )
    }

    /** The wanted band when the curve still has it, otherwise the lowest one. */
    private fun selectedIn(curve: EqCurve, wanted: Int?): Int? =
        curve.bands.firstOrNull { it.id == wanted }?.id ?: EqBandNumbering.ordered(curve.bands).firstOrNull()?.id

    private fun currentStep(): EqUndoStep {
        val state = observeEqualizerUseCase().value
        return EqUndoStep(state.curve, state.activePresetId, selectedIn(state.curve, screen.value.selectedBandId))
    }

    private inline fun unlessLocked(action: () -> Unit) {
        if (playback.availability != EqAvailability.DSD_TRANSPORT) action()
    }

    private fun select(id: Int?) = screen.update { it.copy(selectedBandId = id) }

    private fun refreshUndo() = screen.update { it.copy(canUndo = history.canUndo) }

    /** Applies a change to the curve and records it, unless it changes nothing. */
    private fun edit(isGesture: Boolean = false, change: (EqCurve) -> EqCurve) = unlessLocked {
        val step = currentStep()
        val after = change(step.curve).sanitized()
        if (after != step.curve) {
            if (isGesture) history.recordGesture(step) else history.record(step)
            // Until a band is picked the lowest one is shown. From the first edit it is pinned by id,
            // or moving it past its neighbour would hand the rest of the gesture to that one.
            select(step.selectedBandId)
            updateEqCurveUseCase(after)
            refreshUndo()
        }
    }

    private fun editBand(id: Int?, isGesture: Boolean = false, change: (EqBand) -> EqBand) =
        edit(isGesture) { curve ->
            curve.copy(bands = curve.bands.map { if (it.id == id) change(it) else it })
        }

    private fun editSelected(isGesture: Boolean = false, change: (EqBand) -> EqBand) =
        editBand(currentStep().selectedBandId, isGesture, change)

    private fun addBand(frequencyHz: Float?, gainDb: Float) = unlessLocked {
        val bands = observeEqualizerUseCase().value.curve.bands
        if (bands.size >= EqLimits.MAX_BANDS) return@unlessLocked
        val band = EqBandPlacement.newPeak(bands, frequencyHz ?: EqBandPlacement.widestGapHz(bands), gainDb)
        edit { it.copy(bands = it.bands + band) }
        select(band.id)
    }

    private fun deleteSelected() = unlessLocked {
        val step = currentStep()
        val id = step.selectedBandId ?: return@unlessLocked
        val ordered = EqBandNumbering.ordered(step.curve.bands)
        val index = ordered.indexOfFirst { it.id == id }
        val next = ordered.getOrNull(index - 1) ?: ordered.getOrNull(index + 1)
        edit { curve -> curve.copy(bands = curve.bands.filterNot { it.id == id }) }
        select(next?.id)
    }

    private fun typeValue(event: EqualizerUiEvent.TypeValue) {
        val value = EqValueText.parse(event.text) ?: return
        editBand(event.bandId) { band ->
            when (event.parameter) {
                EqParameter.FREQUENCY -> band.copy(frequencyHz = value.roundToInt().toFloat())
                EqParameter.GAIN -> band.copy(gainDb = value)
                EqParameter.Q -> band.copy(q = value)
            }
        }
    }

    private fun toggleAutoPreamp() {
        val rate = playback.sampleRateHz
        val current = observeEqualizerUseCase().value.curve
        if (current.preamp == EqPreamp.Auto && current.preampDb(rate) < EqLimits.PREAMP_DB.start) {
            // The manual range ends above this level: switching would make the music suddenly louder.
            emitEffect(EqualizerUiEffect.Message(resolveString(R.string.equalizer_preamp_auto_only)))
            return
        }
        edit { curve ->
            val preamp = when (curve.preamp) {
                EqPreamp.Auto -> EqPreamp.Manual((curve.preampDb(rate) * 10).roundToInt() / 10f)
                is EqPreamp.Manual -> EqPreamp.Auto
            }
            curve.copy(preamp = preamp)
        }
    }

    private fun loadPreset(id: String) {
        val step = currentStep()
        if (!manageEqPresetsUseCase.load(id)) return
        val state = observeEqualizerUseCase().value
        if (state.curve != step.curve || state.activePresetId != step.activePresetId) history.record(step)
        select(selectedIn(state.curve, null))
        refreshUndo()
        show(null)
    }

    private fun undo() {
        val step = history.undo() ?: return
        val presetId = step.activePresetId?.takeIf { id -> manageEqPresetsUseCase.observe().value.any { it.id == id } }
        updateEqCurveUseCase(step.curve, presetId)
        select(step.selectedBandId)
        refreshUndo()
    }

    private fun show(sheet: EqSheet?) = screen.update { it.copy(sheet = sheet) }

    private fun openImport(uri: String?) {
        if (uri == null) {
            // Nothing picked: the sheet still opens, so a curve can be pasted.
            show(EqSheet.Import())
            return
        }
        viewModelScope.launch {
            val text = readTextDocumentUseCase(uri)
            show(if (text == null) EqSheet.Import(isUnreadable = true) else EqSheet.Import(text))
        }
    }

    private fun import(text: String) {
        val step = currentStep()
        val name = EqPresetNaming.unused(
            base = resolveString(R.string.equalizer_imported_name),
            taken = manageEqPresetsUseCase.observe().value.map { it.name },
        )
        if (importEqCurveUseCase(text, name) !is EqParseResult.Success) return
        history.record(step)
        select(selectedIn(observeEqualizerUseCase().value.curve, null))
        refreshUndo()
        show(null)
    }

    private fun rename(event: EqualizerUiEvent.RenamePreset) {
        if (!manageEqPresetsUseCase.rename(event.id, event.name)) {
            emitEffect(EqualizerUiEffect.Message(resolveString(R.string.equalizer_rename_refused)))
        }
    }
}
