package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolder
import com.androidexpert35.audiophilemusicplayer.domain.model.library.MusicFolderStatus
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsViewport
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingFailure
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingScreenKind
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingState
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.screenKind
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/**
 * Renders every onboarding state inside the shared scaled viewport.
 *
 * The canvas persists across waveform states. Only the copy and actions transition.
 */
@Composable
internal fun OnboardingEditorialContent(model: OnboardingUiModel, onEvent: (OnboardingUiEvent) -> Unit) {
    Box(Modifier.fillMaxSize().background(AudiophileBlack), contentAlignment = Alignment.TopCenter) {
        AnimatedContent(
            targetState = model,
            modifier = Modifier.widthIn(max = T.FrameWidth).fillMaxWidth().fillMaxHeight(),
            contentKey = { it.screenKind() == OnboardingScreenKind.Folders },
            transitionSpec = {
                fadeIn(tween(MotionTokens.DurationMedium)) togetherWith fadeOut(tween(MotionTokens.DurationShort))
            },
            label = "Onboarding layout",
        ) { snapshot ->
            val kind = snapshot.screenKind()
            if (kind == OnboardingScreenKind.Folders) {
                OnboardingFolders(snapshot, onEvent)
            } else {
                OnboardingArtScreen(snapshot, kind, onEvent)
            }
        }
    }
}

@Composable
private fun PreviewModel(model: OnboardingUiModel) {
    AudiophileMusicPlayerTheme {
        SettingsViewport { OnboardingEditorialContent(model) {} }
    }
}

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun WelcomePreview() = PreviewModel(OnboardingUiModel(OnboardingState.RequiresMusicFolder()))

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun WelcomeRequiredPreview() = PreviewModel(OnboardingUiModel(OnboardingState.RequiresMusicFolder(true)))

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun FoldersPreview() = PreviewModel(
    OnboardingUiModel(
        OnboardingState.RequiresMusicFolder(),
        listOf(MusicFolder("internal", "Music", "Memoria interna"), MusicFolder("sd", "FLAC/Hi-Res", "Scheda SD"))
    )
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun ScanningPreview() = PreviewModel(
    OnboardingUiModel(OnboardingState.Scanning(0.62f, "Music/Aria Lenz/Night Sessions/02 Nocturne in Blue.flac"))
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun ReadyPreview() = PreviewModel(OnboardingUiModel(OnboardingState.Completed))

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun ScanFailedPreview() = PreviewModel(
    OnboardingUiModel(OnboardingState.IndexingFailed(
        OnboardingFailure(LibraryResourceError.STORAGE_UNAVAILABLE, "La memoria che contiene la musica non è disponibile. Ricollega la scheda SD o l’unità USB, poi riprova.")
    ))
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun ScanFailedWithFoldersPreview() = PreviewModel(
    OnboardingUiModel(
        OnboardingState.IndexingFailed(OnboardingFailure(LibraryResourceError.STORAGE_UNAVAILABLE, "")),
        listOf(
            MusicFolder("internal", "Music", "Memoria interna"),
            MusicFolder("sd", "FLAC/Hi-Res", "Scheda SD", MusicFolderStatus.STORAGE_UNAVAILABLE),
            MusicFolder("download", "Download/Album", "Memoria interna"),
        ),
    )
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun FolderFailedPreview() = PreviewModel(
    OnboardingUiModel(OnboardingState.RequiresMusicFolder(true,
        OnboardingFailure(LibraryResourceError.FOLDER_PERMISSION_DENIED, "L’accesso a questa cartella non è stato concesso. Selezionala di nuovo e autorizza l’accesso quando richiesto.")
    ))
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun CheckingPreview() = PreviewModel(OnboardingUiModel())


@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun FoldersPermissionGrantedPreview() = PreviewModel(
    OnboardingUiModel(OnboardingState.RequiresMusicFolder(),
        listOf(MusicFolder("internal", "Music", "Memoria interna")), audioPermissionGranted = true)
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun FoldersFailurePreview() = PreviewModel(
    OnboardingUiModel(
        OnboardingState.RequiresMusicFolder(true,
            OnboardingFailure(LibraryResourceError.FOLDER_SAVE_FAILED, "Non è stato possibile salvare la cartella.")),
        listOf(MusicFolder("internal", "Music", "Memoria interna")),
    )
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun RecoverableFolderFailurePreview() = PreviewModel(
    OnboardingUiModel(OnboardingState.RequiresMusicFolder(true,
        OnboardingFailure(LibraryResourceError.FOLDER_SAVE_FAILED, "Non è stato possibile salvare la cartella.")))
)

@Preview(widthDp = 390, heightDp = 844, locale = "it")
@Composable
private fun NonRecoverableScanFailurePreview() = PreviewModel(
    OnboardingUiModel(OnboardingState.IndexingFailed(
        OnboardingFailure(LibraryResourceError.SCAN_FAILED, "Non è stato possibile indicizzare la libreria.")
    ), preparingReport = true)
)

@Preview(widthDp = 360, heightDp = 780, fontScale = 1.3f, locale = "it")
@Composable
private fun ReportFailedPreview() = PreviewModel(
    OnboardingUiModel(OnboardingState.IndexingFailed(
        OnboardingFailure(LibraryResourceError.STORAGE_UNAVAILABLE, "La memoria che contiene la musica non è disponibile.")
    ), reportFailure = "Non è stato possibile preparare la segnalazione.")
)
