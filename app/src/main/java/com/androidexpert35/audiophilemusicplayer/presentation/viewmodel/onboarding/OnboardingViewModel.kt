package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding

import androidx.lifecycle.viewModelScope
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.usecase.AddMusicFolderUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.HasMusicFoldersUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.IsMediaLibraryIndexedUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ObserveMusicFoldersUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ReportBugUseCase
import com.androidexpert35.audiophilemusicplayer.domain.usecase.ScanAndIndexMediaUseCase
import com.tony.coreui.data.strings.StringResolver
import com.tony.coreui.domain.resource.Resource
import com.tony.coreui.presentation.error.UiErrorMapper
import com.tony.coreui.presentation.navigation.NavigationManager
import com.tony.coreui.presentation.viewmodel.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel coordinating the folder-selection and media-indexing onboarding flow.
 *
 * It keeps the screen fully state-driven: permission and folder prompts are emitted as
 * one-shot effects, indexing progress is exposed as immutable state, and completion
 * triggers a navigation effect.
 *
 * The folder step is deliberately mandatory. The library is indexed only from folders
 * the user names, which is both what keeps unrelated audio (messenger voice notes) out
 * of the catalogue and the only mechanism that makes DSD files readable — Android grants
 * no access to `.dsf` / `.dff` through the audio permission alone.
 *
 * The "Music and audio" permission, by contrast, is optional: every track is read and
 * played through the granted folders, and the permission only lets the scan reuse
 * MediaStore tags for folders on internal storage or an SD card. Denying it never blocks
 * onboarding, which matters on players whose folder picker or permission dialog behaves
 * differently from stock Android.
 *
 * Folders picked here accumulate: the user can add several (for example `Music` on the
 * internal storage and the SD card) and then start the scan with
 * [OnboardingUiEvent.ContinueWithSelectedFolders]. Cancelling a later pick keeps the
 * folders already chosen.
 *
 * @property scanAndIndexMediaUseCase Executes the scan-to-Room indexing workflow.
 * @property isMediaLibraryIndexedUseCase Checks whether onboarding can be skipped on launch.
 * @property hasMusicFoldersUseCase Checks whether the user already named their music folders.
 * @property addMusicFolderUseCase Persists the folder chosen in the system chooser.
 * @property reportBugUseCase Opens a diagnostic email draft at the user's request.
 * @param observeMusicFoldersUseCase Live list of the selected folders shown on the folder step.
 * @param navigationManager Shared navigation manager required by the base ViewModel contract.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val scanAndIndexMediaUseCase: ScanAndIndexMediaUseCase,
    private val isMediaLibraryIndexedUseCase: IsMediaLibraryIndexedUseCase,
    private val hasMusicFoldersUseCase: HasMusicFoldersUseCase,
    private val addMusicFolderUseCase: AddMusicFolderUseCase,
    private val reportBugUseCase: ReportBugUseCase,
    observeMusicFoldersUseCase: ObserveMusicFoldersUseCase,
    navigationManager: NavigationManager,
    stringResolver: StringResolver,
    uiErrorMapper: UiErrorMapper
) : BaseViewModel<OnboardingUiModel, OnboardingUiEvent, OnboardingUiEffect>(
    navigationManager = navigationManager,
    stringResolver = stringResolver,
    uiErrorMapper = uiErrorMapper
) {

    private var hasInitialized: Boolean = false
    private val onboardingErrorMapper = uiErrorMapper
    private var currentFailure: LibraryResourceError? = null

    init {
        setSuccessState(OnboardingUiModel())
        observeMusicFoldersUseCase()
            .onEach { folders -> updateDetails { it.copy(selectedFolders = folders) } }
            .catch { /* The list is informative only; the scan re-reads the selection itself. */ }
            .launchIn(viewModelScope)
    }

    override fun handleEvent(event: OnboardingUiEvent) {
        when (event) {
            is OnboardingUiEvent.Initialize -> initialize(event.hasMediaPermission)
            OnboardingUiEvent.RequestPermissionTapped -> emitEffect(OnboardingUiEffect.RequestPermission)
            is OnboardingUiEvent.PermissionResult ->
                updateDetails { it.copy(audioPermissionGranted = event.granted) }
            OnboardingUiEvent.AddMusicFolderTapped -> emitEffect(OnboardingUiEffect.PickMusicFolder)
            is OnboardingUiEvent.MusicFolderPicked -> handleMusicFolderPicked(event.folderId)
            // Not recoverable by retrying the tap, so no retry action is offered and the
            // chooser is never relaunched in a loop; the current step stays as it is.
            OnboardingUiEvent.MusicFolderPickerUnavailable ->
                showFailure(LibraryResourceError.FOLDER_PICKER_UNAVAILABLE) { }
            OnboardingUiEvent.ContinueWithSelectedFolders -> continueWithSelectedFolders()
            OnboardingUiEvent.RetryIndexing -> startIndexing()
            OnboardingUiEvent.ReportBug -> reportBug()
        }
    }

    /**
     * Decides the first step once, when the screen first appears.
     *
     * A cached index is only trusted when the user has also named at least one music
     * folder. Anything indexed before folders existed came from a whole-device scan, so
     * it is re-built rather than shown as-is. The permission state is recorded for the
     * optional offer but never decides the step.
     *
     * @param hasMediaPermission Whether the optional audio permission is already granted.
     */
    private fun initialize(hasMediaPermission: Boolean) {
        if (hasInitialized) return
        hasInitialized = true
        updateDetails { it.copy(audioPermissionGranted = hasMediaPermission) }

        viewModelScope.launch(exceptionHandler) {
            when {
                !hasMusicFoldersUseCase() -> setStep(OnboardingState.RequiresMusicFolder())
                isMediaLibraryIndexedUseCase() -> completeOnboarding()
                else -> startIndexing()
            }
        }
    }

    /**
     * Persists the folder chosen in the system chooser and keeps the user on the folder
     * step, so more folders can be added before the scan starts.
     *
     * @param folderId Chosen folder identifier, or `null` when the chooser was dismissed.
     */
    private fun handleMusicFolderPicked(folderId: String?) {
        if (folderId.isNullOrBlank()) {
            if (uiState.value.data?.state is OnboardingState.IndexingFailed) return
            // A dismissed second pick is not a failure: the folders already chosen stay.
            val hasSelection = uiState.value.data?.selectedFolders?.isNotEmpty() == true
            setStep(OnboardingState.RequiresMusicFolder(hasFailedAttempt = !hasSelection))
            return
        }

        viewModelScope.launch(exceptionHandler) {
            when (val result = addMusicFolderUseCase(folderId)) {
                is Resource.Success -> setStep(OnboardingState.RequiresMusicFolder())

                is Resource.Error -> {
                    val failure = result.data as? LibraryResourceError ?: LibraryResourceError.FOLDER_FAILED
                    setStep(
                        OnboardingState.RequiresMusicFolder(
                            hasFailedAttempt = true,
                            errorMessage = onboardingErrorMapper.mapResourceError(failure).message
                        )
                    )
                    showFailure(failure) { handleMusicFolderPicked(folderId) }
                }
            }
        }
    }

    /** Starts the scan once at least one folder is selected. */
    private fun continueWithSelectedFolders() {
        viewModelScope.launch(exceptionHandler) {
            if (hasMusicFoldersUseCase()) {
                startIndexing()
            } else {
                setStep(OnboardingState.RequiresMusicFolder(hasFailedAttempt = true))
            }
        }
    }

    /**
     * Starts indexing the local library and publishes progress as immutable UI state.
     */
    private fun startIndexing() {
        val currentState = uiState.value.data?.state
        if (currentState is OnboardingState.Scanning) return
        currentFailure = null

        setStep(OnboardingState.Scanning(progress = 0f, currentFile = ""))

        viewModelScope.launch(exceptionHandler) {
            var indexingFailed = false

            scanAndIndexMediaUseCase().catch {
                emit(Resource.Error(LibraryResourceError.SCAN_FAILED))
            }.collect { resource ->
                if (indexingFailed) return@collect
                when (resource) {
                    is Resource.Success -> setStep(
                        OnboardingState.Scanning(
                            progress = resource.data.progress.coerceIn(0f, 1f),
                            currentFile = resource.data.currentFile
                        )
                    )

                    is Resource.Error -> {
                        indexingFailed = true
                        val failure = resource.data as? LibraryResourceError ?: LibraryResourceError.SCAN_FAILED
                        // Preserve the reason in the screen itself, including after a dialog
                        // dismissal. A storage or database failure does not require a new grant.
                        setStep(
                            OnboardingState.IndexingFailed(
                                onboardingErrorMapper.mapResourceError(failure).message,
                                canRetry = failure.isRecoverable
                            )
                        )
                        showFailure(failure, ::startIndexing)
                    }
                }
            }

            if (!indexingFailed) {
                completeOnboarding()
            }
        }
    }

    private fun showFailure(failure: LibraryResourceError, retry: () -> Unit) {
        currentFailure = failure
        // CoreUI preserves the current model and shows the dialog only without a state callback.
        handleError(
            errorObject = failure,
            retryAction = retry.takeIf { failure.isRecoverable }
        )
    }

    private fun reportBug() {
        val failure = currentFailure ?: return
        val model = uiState.value.data ?: return
        if (model.preparingReport) return
        updateUiData(model.copy(preparingReport = true, reportFailure = null))
        viewModelScope.launch(exceptionHandler) {
            val result = reportBugUseCase(failure)
            uiState.value.data?.let {
                updateUiData(it.copy(
                    preparingReport = false,
                    reportFailure = (result as? Resource.Error)?.let { error ->
                        onboardingErrorMapper.mapResourceError(error.data).message
                    }
                ))
            }
        }
    }

    /** Replaces the current step while keeping the folder list and permission flag. */
    private fun setStep(state: OnboardingState) {
        updateModel { it.copy(state = state) }
    }

    private fun updateModel(transform: (OnboardingUiModel) -> OnboardingUiModel) {
        setSuccessState(transform(uiState.value.data ?: OnboardingUiModel()))
    }

    /**
     * Updates the folder list or permission flag without touching the step or an error
     * dialog that may be showing: a folder-list emission must not dismiss a failure.
     */
    private fun updateDetails(transform: (OnboardingUiModel) -> OnboardingUiModel) {
        val current = uiState.value.data
        if (current == null) setSuccessState(transform(OnboardingUiModel())) else updateUiData(transform(current))
    }

    /** Marks the flow as completed and asks the host to navigate into the main app graph. */
    private fun completeOnboarding() {
        setStep(OnboardingState.Completed)
        emitEffect(OnboardingUiEffect.NavigateToHome)
    }
}
