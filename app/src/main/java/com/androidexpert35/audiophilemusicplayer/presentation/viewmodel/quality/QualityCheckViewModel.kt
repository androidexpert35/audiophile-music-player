package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.quality

import androidx.lifecycle.viewModelScope
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.AlbumQualityAggregator
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityEligibility
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityFailure
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityReport
import com.androidexpert35.audiophilemusicplayer.domain.model.quality.QualityRun
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.CancelQualityCheckUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.LoadSpectrogramUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.ObserveQualityReportUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.quality.ObserveQualityReportsUseCase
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
 * An album target ([QualityCheckUiEvent.BindAlbum]) follows the reports of its verifiable tracks and
 * the single analysis queue; a row can be opened as a track sheet ([QualityCheckUiEvent.OpenTrack])
 * and left again ([QualityCheckUiEvent.BackToAlbum]) without losing the album.
 *
 * @property observeQualityReportUseCase Stored, still valid report of a track.
 * @property observeQualityReportsUseCase Stored, still valid reports of an album's tracks.
 * @property observeQualityRunUseCase Live state of the single background analysis.
 * @property startQualityCheckUseCase Queues the analysis, optionally forcing a new one.
 * @property cancelQualityCheckUseCase Stops the running analysis and empties the queue.
 * @property loadSpectrogramUseCase Reads the cached spectrogram of a result.
 */
@HiltViewModel
class QualityCheckViewModel @Inject constructor(
    private val observeQualityReportUseCase: ObserveQualityReportUseCase,
    private val observeQualityReportsUseCase: ObserveQualityReportsUseCase,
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

    /** Timestamp of the report a user-forced re-analysis replaces, until the new report arrives. */
    private var restartAfterMs: Long? = null

    /** Whether the forced re-analysis has been seen queued or running. */
    private var restartSeen = false

    /** Whether a picture rebuild of the bound track's valid report has been seen running. */
    private var rebuildSeen = false

    /** Tracks the listener asked to analyse again: their stored verdict is replaced, not just kept. */
    private val forcedIds = mutableSetOf<Long>()

    /** True until the first run of a new binding arrives, so an old failure is not mistaken for ours. */
    private var awaitingFirstRun = false

    /** Last values seen, to settle the phase when a start queues nothing new. */
    private var lastReport: QualityReport? = null
    private var lastRun: QualityRun = QualityRun.Idle

    /** A failed run the listener already answered with a new attempt; it must not latch again. */
    private var ignoredRun: QualityRun? = null

    private var albumJob: Job? = null

    /** Failures of the album's tracks, kept like [latchedFailure] until a new attempt begins. */
    private val albumFailures = mutableMapOf<Long, QualityFailure>()

    /** Reports of tracks being analysed again, keyed to the timestamp they must outdate. */
    private val staleSinceMs = mutableMapOf<Long, Long>()
    private var lastAlbumReports: Map<Long, QualityReport> = emptyMap()

    /** Track and report the shown spectrogram belongs to, to avoid reading it twice. */
    private var spectrogramKey: Pair<Long, Long>? = null

    init {
        setSuccessState(QualityCheckUiModel())
    }

    override fun handleEvent(event: QualityCheckUiEvent) {
        when (event) {
            is QualityCheckUiEvent.BindTrack -> bind(event.track)
            is QualityCheckUiEvent.BindAlbum -> bindAlbum(event.album)
            is QualityCheckUiEvent.OpenTrack -> openTrack(event.track)
            QualityCheckUiEvent.BackToAlbum -> backToAlbum()
            QualityCheckUiEvent.ReanalyzeAlbum -> reanalyzeAlbum()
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
     *
     * This is a read-only, per-row projection that composables collect directly: a list can have
     * many menus, none of which owns the single bound target of [uiState], so it cannot live in
     * the UiModel. A valid verdict stays shown while only its picture is rebuilt.
     */
    fun observeRowState(track: Track): Flow<QualityRowState> = combine(
        observeQualityReportUseCase(track),
        observeQualityRunUseCase()
    ) { report, run ->
        val running = run as? QualityRun.Running
        val replacing = report == null || track.id in forcedIds
        when {
            running?.trackId == track.id && replacing -> QualityRowState.Analysing((running.progress * 100f).roundToInt().coerceIn(0, 100))
            running != null && track.id in running.queue && replacing -> QualityRowState.Analysing(0)
            report != null -> QualityRowState.Verdict(report.verdict, report.score)
            else -> QualityRowState.Hint
        }
    }

    private fun bind(track: Track) {
        val current = uiState.value.data
        if (current?.track?.id == track.id && observeJob?.isActive == true) return
        resetBinding()
        awaitingFirstRun = true
        followTrack(track)
        start(track, force = false)
    }

    /** Starts following [track]: shows it as analysing until the first report or run arrives. */
    private fun followTrack(track: Track) {
        update {
            it.copy(
                track = track, whyExpanded = false, phase = QualityTrackPhase.Analysing(),
                spectrogram = null, spectrogramMissing = false
            )
        }
        observeJob = combine(observeQualityReportUseCase(track), observeQualityRunUseCase()) { report, run ->
            derivePhase(track, report, run)
        }.launchIn(viewModelScope)
    }

    private fun bindAlbum(album: QualityTarget.OfAlbum) {
        val current = uiState.value.data
        if (current?.album == album && albumJob?.isActive == true) return
        resetBinding()
        awaitingFirstRun = true
        val verifiable = album.tracks.filter(QualityEligibility::isVerifiable)
        val ids = verifiable.map { it.id }.toSet()
        update {
            it.copy(
                album = album, track = null, whyExpanded = false,
                albumRows = emptyList(), albumPhase = QualityAlbumPhase.Analysing(1, verifiable.size, 0f),
                phase = QualityTrackPhase.Analysing(), spectrogram = null, spectrogramMissing = false
            )
        }
        albumJob = combine(observeQualityReportsUseCase(verifiable), observeQualityRunUseCase()) { reports, run ->
            deriveAlbum(album, ids, reports, run)
        }.launchIn(viewModelScope)
        startAlbum(album, verifiable, force = false)
    }

    private fun reanalyzeAlbum() {
        val album = uiState.value.data?.album ?: return
        if (uiState.value.data?.albumPhase is QualityAlbumPhase.Analysing) return
        val verifiable = album.tracks.filter(QualityEligibility::isVerifiable)
        albumFailures.clear()
        verifiable.forEach { track -> lastAlbumReports[track.id]?.let { staleSinceMs[track.id] = it.analyzedAtMs; forcedIds += track.id } }
        ignoredRun = lastRun
        update { it.copy(albumPhase = QualityAlbumPhase.Analysing(1, verifiable.size, 0f)) }
        startAlbum(album, verifiable, force = true)
    }

    private fun startAlbum(album: QualityTarget.OfAlbum, verifiable: List<Track>, force: Boolean) {
        viewModelScope.launch {
            when (val result = startQualityCheckUseCase(verifiable, force)) {
                is Resource.Success -> {
                    if (uiState.value.data?.album != album) return@launch
                    // Tracks that were not queued keep their stored report: nothing to wait for.
                    staleSinceMs.keys.retainAll(result.data.toSet())
                    forcedIds.retainAll(result.data.toSet())
                    deriveAlbum(album, verifiable.map { it.id }.toSet(), lastAlbumReports, lastRun)
                }
                is Resource.Error -> {
                    if (uiState.value.data?.album != album) return@launch
                    staleSinceMs.clear()
                    forcedIds.removeAll(verifiable.map { it.id }.toSet())
                    verifiable.filter { it.id !in lastAlbumReports }.forEach { albumFailures[it.id] = QualityFailure.ANALYSIS_FAILED }
                    deriveAlbum(album, verifiable.map { it.id }.toSet(), lastAlbumReports, lastRun)
                }
            }
        }
    }

    private fun openTrack(track: Track) {
        val album = uiState.value.data?.album ?: return
        if (album.tracks.none { it.id == track.id }) return
        resetTrackBinding()
        ignoredRun = lastRun
        latchedFailure = albumFailures[track.id]
        followTrack(track)
    }

    private fun backToAlbum() {
        if (uiState.value.data?.album == null) return
        resetTrackBinding()
        update {
            it.copy(
                track = null, whyExpanded = false, phase = QualityTrackPhase.Analysing(),
                spectrogram = null, spectrogramMissing = false
            )
        }
    }

    private fun deriveAlbum(album: QualityTarget.OfAlbum, verifiableIds: Set<Long>, reports: Map<Long, QualityReport>, run: QualityRun) {
        lastAlbumReports = reports
        lastRun = run
        if (awaitingFirstRun) {
            awaitingFirstRun = false
            if (run is QualityRun.Failed) ignoredRun = run
        }
        val running = run as? QualityRun.Running
        if (run is QualityRun.Failed && run.trackId in verifiableIds && run !== ignoredRun) {
            albumFailures[run.trackId] = run.reason
            staleSinceMs.remove(run.trackId)
            forcedIds.remove(run.trackId)
        }
        running?.let { albumFailures.remove(it.trackId) }
        running?.queue?.forEach { albumFailures.remove(it) }
        val fresh = reports.filter { (id, report) ->
            val stale = staleSinceMs[id]
            val isFresh = stale == null || report.analyzedAtMs > stale
            if (isFresh) {
                staleSinceMs.remove(id)
                forcedIds.remove(id)
            }
            isFresh
        }
        fresh.keys.forEach { albumFailures.remove(it) }
        val rows = album.tracks.map { track ->
            val state = when {
                track.id !in verifiableIds -> QualityAlbumRowState.NotVerifiable(track.audioFormat.codec.displayName)
                // A valid report whose picture is only being rebuilt stays a result.
                running?.trackId == track.id && fresh[track.id] == null -> QualityAlbumRowState.Running(running.progress)
                running != null && track.id in running.queue && fresh[track.id] == null -> QualityAlbumRowState.Waiting
                albumFailures[track.id] != null -> QualityAlbumRowState.Failed(albumFailures.getValue(track.id))
                fresh[track.id] != null -> QualityAlbumRowState.Result(fresh.getValue(track.id))
                else -> QualityAlbumRowState.Waiting
            }
            QualityAlbumRow(track, state)
        }
        val verifiableRows = rows.filter { it.track.id in verifiableIds }
        val busy = verifiableRows.any { it.state is QualityAlbumRowState.Running || it.state is QualityAlbumRowState.Waiting }
        val phase = if (busy) {
            val total = verifiableRows.size
            val done = verifiableRows.count { it.state is QualityAlbumRowState.Result || it.state is QualityAlbumRowState.Failed }
            val live = verifiableRows.firstNotNullOfOrNull { (it.state as? QualityAlbumRowState.Running)?.progress } ?: 0f
            QualityAlbumPhase.Analysing(
                current = (done + 1).coerceAtMost(total.coerceAtLeast(1)), total = total,
                progress = ((done + live) / total.coerceAtLeast(1)).coerceIn(0f, 1f)
            )
        } else {
            val summary = AlbumQualityAggregator.aggregate(fresh.values, verifiableIds, album.tracks.size - verifiableIds.size)
            QualityAlbumPhase.Result(summary, fresh.values.maxOfOrNull { it.analyzedAtMs } ?: 0L)
        }
        update { if (it.album != album) it else it.copy(albumRows = rows, albumPhase = phase) }
    }

    /**
     * Describes what the menu row of an album shows: the hint, the album verdict once every
     * verifiable track has a valid report, or the live overall progress.
     *
     * Like [observeRowState] this is a read-only, per-row projection collected by the menu.
     */
    fun observeAlbumRowState(tracks: List<Track>): Flow<QualityRowState> {
        val verifiable = tracks.filter(QualityEligibility::isVerifiable)
        val ids = verifiable.map { it.id }.toSet()
        return combine(observeQualityReportsUseCase(verifiable), observeQualityRunUseCase()) { reports, run ->
            val running = run as? QualityRun.Running
            // Tracks being analysed for the first time or on request; a picture rebuild is not progress.
            val pending = if (running == null) emptySet() else (listOf(running.trackId) + running.queue)
                .filter { it in ids && (it !in reports || it in forcedIds) }.toSet()
            if (running != null && pending.isNotEmpty()) {
                val live = if (running.trackId in pending) running.progress else 0f
                val done = ids.count { it in reports && it !in pending }
                QualityRowState.Analysing((((done + live) / ids.size.coerceAtLeast(1)) * 100f).roundToInt().coerceIn(0, 100))
            } else {
                val summary = AlbumQualityAggregator.aggregate(reports.values, ids, tracks.size - ids.size)
                if (summary != null && summary.isComplete) {
                    QualityRowState.AlbumVerdict(
                        summary.verdict, summary.score,
                        summary.majorityCount.takeIf { it > 0 } ?: summary.analysed, summary.verifiable
                    )
                } else {
                    QualityRowState.AlbumHint(ids.size)
                }
            }
        }
    }

    private fun release() {
        resetBinding()
        update {
            it.copy(
                track = null, album = null, albumRows = emptyList(), albumPhase = QualityAlbumPhase.Analysing(),
                whyExpanded = false, phase = QualityTrackPhase.Analysing(), spectrogram = null, spectrogramMissing = false
            )
        }
    }

    private fun cancel() {
        cancelQualityCheckUseCase()
        forcedIds.clear()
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
        restartSeen = false
        if (force) forcedIds += track.id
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
                        finishRestart(track.id)
                        derivePhase(track, lastReport, lastRun)
                    }
                }
                is Resource.Error -> {
                    if (uiState.value.data?.track?.id != track.id) return@launch
                    finishRestart(track.id)
                    latchedFailure = QualityFailure.ANALYSIS_FAILED
                    update { it.copy(phase = QualityTrackPhase.Failed(QualityFailure.ANALYSIS_FAILED)) }
                }
            }
        }
    }

    private fun resetBinding() {
        resetTrackBinding()
        albumJob?.cancel()
        albumJob = null
        albumFailures.clear()
        staleSinceMs.clear()
        lastAlbumReports = emptyMap()
        lastRun = QualityRun.Idle
        ignoredRun = null
        awaitingFirstRun = false
    }

    private fun resetTrackBinding() {
        observeJob?.cancel()
        observeJob = null
        spectrogramJob?.cancel()
        spectrogramJob = null
        latchedFailure = null
        restartAfterMs = null
        restartSeen = false
        rebuildSeen = false
        spectrogramKey = null
        lastReport = null
    }

    private fun finishRestart(trackId: Long) {
        restartAfterMs = null
        restartSeen = false
        forcedIds.remove(trackId)
    }

    private fun derivePhase(track: Track, report: QualityReport?, run: QualityRun) {
        lastReport = report
        lastRun = run
        if (awaitingFirstRun) {
            awaitingFirstRun = false
            // A failure published before this binding began is history, not our result.
            if (run is QualityRun.Failed) ignoredRun = run
        }
        val running = run as? QualityRun.Running
        val isRunning = running?.trackId == track.id
        val isWaiting = running != null && track.id in running.queue
        val busy = isRunning || isWaiting
        if (run is QualityRun.Failed && run.trackId == track.id && run !== ignoredRun) {
            latchedFailure = run.reason
            finishRestart(track.id)
        }
        if (busy) latchedFailure = null
        val baseline = restartAfterMs
        if (baseline != null) {
            if (report != null && report.analyzedAtMs > baseline) {
                finishRestart(track.id)
            } else if (busy) {
                restartSeen = true
            } else if (restartSeen) {
                // The forced run ended without a newer report: settle on what is stored.
                finishRestart(track.id)
            }
        }

        val forced = restartAfterMs != null
        // A stored verdict stays valid while only its picture is rebuilt (SPEC 7.2).
        val rebuilding = busy && report != null && !forced
        if (rebuilding) {
            rebuildSeen = true
        } else if (rebuildSeen) {
            rebuildSeen = false
            spectrogramKey = null
        }
        val failure = latchedFailure
        val phase = when {
            rebuilding && report != null -> QualityTrackPhase.Result(report)
            isRunning && running != null -> QualityTrackPhase.Analysing(running.progress, running.partial)
            isWaiting -> QualityTrackPhase.Analysing()
            forced -> QualityTrackPhase.Analysing()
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
