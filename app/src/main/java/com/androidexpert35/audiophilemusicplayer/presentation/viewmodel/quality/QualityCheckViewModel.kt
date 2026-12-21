package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import androidx.lifecycle.viewModelScope
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.CancelQualityCheckUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.LoadSpectrogramUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.ObserveQualityReportUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.ObserveQualityRunUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.StartQualityCheckUseCase
import com.tony.coreui.data.strings.StringResolver
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.presentation.error.UiErrorMapper
import com.tony.coreui.presentation.navigation.NavigationManager
import com.tony.coreui.presentation.viewmodel.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Drives the "Verifica qualità" sheet: tells the listener whether a lossless file really holds
 * lossless or hi-res content, by showing the stored verdict or the live analysis of one track.
 *
 * Opening the sheet is the start of the check ([QualityCheckUiEvent.BindTrack]): a track with a
 * valid report shows it at once, any other is queued. Closing the sheet never cancels the work
 * ([QualityCheckUiEvent.Release] only stops following it); only [QualityCheckUiEvent.Cancel]
 * does. The domain emits a failure for a queued track only until the next track starts, so the
 * failure of the bound track is latched here until a new attempt begins.
 *
 * The bound target is a single [Track] today; the model keeps the target apart from the phase so
 * an album target can be added next to it.
 *
 * @property observeQualityReportUseCase Stored, still valid report of a track.
 * @property observeQualityRunUseCase Live state of the single background analysis.
 * @property startQualityCheckUseCase Queues the analysis, optionally forcing a new one.
 * @property cancelQualityCheckUseCase Stops the running analysis and empties the queue.
 * @property loadSpectrogramUseCase Reads the cached spectrogram of a result.
 */
@HiltViewModel
class QualityCheckViewModel @Inject constructor(
    private val observeQualityReportUseCase: ObserveQualityReportUseCase,
    private val observeQualityRunUseCase: ObserveQualityRunUseCase,
    private val startQualityCheckUseCase: StartQualityCheckUseCase,
    private val cancelQualityCheckUseCase: CancelQualityCheckUseCase,
    private val loadSpectrogramUseCase: LoadSpectrogramUseCase,
    navigationManager: NavigationManager,
    stringResolver: StringResolver,
    uiErrorMapper: UiErrorMapper
) : BaseViewModel<QualityCheckUiModel, QualityCheckUiEvent, QualityCheckUiEffect>(
    navigationManager = navigationManager,
    stringResolver = stringResolver,
    uiErrorMapper = uiErrorMapper
) {

    private var observeJob: Job? = null
    private var spectrogramJob: Job? = null

    /** Failure of the bound track, kept until the next attempt starts. */
    private var latchedFailure: QualityFailure? = null

    /** Timestamp of the report a re-analysis replaces, while that re-analysis has not begun. */
    private var restartAfterMs: Long? = null

    /** Last values seen, to settle the phase when a start queues nothing new. */
    private var lastReport: QualityReport? = null
    private var lastRun: QualityRun = QualityRun.Idle

    /** A failed run the listener already answered with a new attempt; it must not latch again. */
    private var ignoredRun: QualityRun? = null

    /** Track and report the shown spectrogram belongs to, to avoid reading it twice. */
    private var spectrogramKey: Pair<Long, Long>? = null

    init {
        setSuccessState(QualityCheckUiModel())
    }

    override fun handleEvent(event: QualityCheckUiEvent) {
        when (event) {
            is QualityCheckUiEvent.BindTrack -> bind(event.track)
            QualityCheckUiEvent.Release -> release()
            is QualityCheckUiEvent.SelectTab -> update { it.copy(tab = event.tab) }
            QualityCheckUiEvent.ToggleWhy -> update { it.copy(whyExpanded = !it.whyExpanded) }
            QualityCheckUiEvent.Cancel -> cancel()
            QualityCheckUiEvent.Retry -> restart(force = false)
            QualityCheckUiEvent.Reanalyze -> restart(force = true)
        }
    }

    /**
     * Describes what the menu row of [track] shows: the hint, the stored verdict or the live
     * progress. It does not bind the track, so a menu can show it without opening a sheet.
     */
    fun observeRowState(track: Track): Flow<QualityRowState> = combine(
        observeQualityReportUseCase(track),
        observeQualityRunUseCase()
    ) { report, run ->
        val running = run as? QualityRun.Running
        when {
            running?.trackId == track.id -> QualityRowState.Analysing((running.progress * 100f).roundToInt().coerceIn(0, 100))
            running != null && track.id in running.queue -> QualityRowState.Analysing(0)
            report != null -> QualityRowState.Verdict(report.verdict, report.score)
            else -> QualityRowState.Hint
        }
    }

    private fun bind(track: Track) {
        val current = uiState.value.data
        if (current?.track?.id == track.id && observeJob?.isActive == true) return
        resetBinding()
        update { it.copy(track = track, whyExpanded = false, phase = QualityTrackPhase.Analysing(), spectrogram = null, spectrogramMissing = false) }
        observeJob = combine(observeQualityReportUseCase(track), observeQualityRunUseCase()) { report, run ->
            derivePhase(track, report, run)
        }.launchIn(viewModelScope)
        start(track, force = false)
    }

    private fun release() {
        resetBinding()
        update { it.copy(track = null, whyExpanded = false, phase = QualityTrackPhase.Analysing(), spectrogram = null, spectrogramMissing = false) }
    }

    private fun cancel() {
        cancelQualityCheckUseCase()
        release()
    }

    private fun restart(force: Boolean) {
        val model = uiState.value.data ?: return
        val track = model.track ?: return
        val phase = model.phase
        // A second tap while the analysis is queued or running must not queue it again.
        if (phase is QualityTrackPhase.Analysing) return
        ignoredRun = lastRun
        latchedFailure = null
        restartAfterMs = if (force) (phase as? QualityTrackPhase.Result)?.report?.analyzedAtMs ?: 0L else null
        spectrogramKey = null
        update { it.copy(phase = QualityTrackPhase.Analysing(), spectrogram = null, spectrogramMissing = false) }
        start(track, force)
    }

    private fun start(track: Track, force: Boolean) {
        viewModelScope.launch {
            when (val result = startQualityCheckUseCase(listOf(track), force)) {
                is Resource.Success -> {
                    // Nothing was queued (a valid report already exists): settle on what is stored.
                    if (uiState.value.data?.track?.id == track.id && result.data.isEmpty()) {
                        restartAfterMs = null
                        derivePhase(track, lastReport, lastRun)
                    }
                }
                is Resource.Error -> {
                    if (uiState.value.data?.track?.id != track.id) return@launch
                    restartAfterMs = null
                    latchedFailure = QualityFailure.ANALYSIS_FAILED
                    update { it.copy(phase = QualityTrackPhase.Failed(QualityFailure.ANALYSIS_FAILED)) }
                    emitEffect(QualityCheckUiEffect.QueueFailed)
                }
            }
        }
    }

    private fun resetBinding() {
        observeJob?.cancel()
        observeJob = null
        spectrogramJob?.cancel()
        spectrogramJob = null
        latchedFailure = null
        restartAfterMs = null
        spectrogramKey = null
        lastReport = null
        lastRun = QualityRun.Idle
        ignoredRun = null
    }

    private fun derivePhase(track: Track, report: QualityReport?, run: QualityRun) {
        lastReport = report
        lastRun = run
        val running = run as? QualityRun.Running
        val isRunning = running?.trackId == track.id
        val isWaiting = running != null && track.id in running.queue
        if (run is QualityRun.Failed && run.trackId == track.id && run !== ignoredRun) {
            latchedFailure = run.reason
            restartAfterMs = null
        }
        if (isRunning || isWaiting) {
            latchedFailure = null
            restartAfterMs = null
        }
        val baseline = restartAfterMs
        if (baseline != null && report != null && report.analyzedAtMs > baseline) restartAfterMs = null

        val failure = latchedFailure
        val phase = when {
            isRunning && running != null -> QualityTrackPhase.Analysing(running.progress, running.partial)
            isWaiting -> QualityTrackPhase.Analysing()
            restartAfterMs != null -> QualityTrackPhase.Analysing()
            failure != null -> QualityTrackPhase.Failed(failure)
            report != null -> QualityTrackPhase.Result(report)
            else -> QualityTrackPhase.Analysing()
        }
        update {
            if (it.track?.id != track.id) it
            else if (phase is QualityTrackPhase.Result) it.copy(phase = phase)
            else it.copy(phase = phase, spectrogram = null, spectrogramMissing = false)
        }
        if (phase is QualityTrackPhase.Result) loadSpectrogram(track, phase.report) else spectrogramKey = null
    }

    private fun loadSpectrogram(track: Track, report: QualityReport) {
        val key = track.id to report.analyzedAtMs
        if (key == spectrogramKey) return
        spectrogramKey = key
        spectrogramJob?.cancel()
        spectrogramJob = viewModelScope.launch {
            val loaded = when (val result = loadSpectrogramUseCase(track)) {
                is Resource.Success -> result.data
                is Resource.Error -> null
            }
            update {
                if (it.track?.id != track.id) it
                else it.copy(spectrogram = loaded, spectrogramMissing = loaded == null)
            }
        }
    }

    private inline fun update(transform: (QualityCheckUiModel) -> QualityCheckUiModel) {
        setSuccessState(transform(uiState.value.data ?: QualityCheckUiModel()))
    }
}
