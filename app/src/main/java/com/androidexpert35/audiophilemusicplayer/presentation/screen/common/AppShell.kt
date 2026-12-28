package com.androidexpert35.audiophilemusicplayer.presentation.screen.common

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioCodec
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.AudioFormat
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackState
import com.androidexpert35.audiophilemusicplayer.domain.model.playback.PlaybackStatus
import com.androidexpert35.audiophilemusicplayer.domain.model.track.Track
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.AppViewport
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.BottomNavDestination
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.ShellBottomPanel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.ShellEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellViewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/**
 * Global app shell that wraps all screen content with a floating bottom panel.
 *
 * The bottom panel is overlaid on top of screen content — screens scroll
 * *underneath* it for an immersive, edge-to-edge experience. It contains:
 * 1. A **mini-player bar** (visible whenever a track is loaded), fused
 *    visually with:
 * 2. The **bottom navigation bar** (always visible while shell chrome is active).
 *
 * The full-screen player overlay is managed one level above this composable in
 * [com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppNavigator],
 * so the shell chrome remains composed and untouched while the player is open.
 * Swiping the player down naturally reveals the mini-player and bottom nav
 * that were always live underneath it.
 *
 * @param showShellChrome Whether to render the mini-player and bottom nav (hidden on onboarding).
 * @param miniPlayerModifier Gesture of the mini player row (swipe up to open the player).
 * @param miniCoverModifier Marks the mini player cover that travels to the player.
 * @param viewModel Shell-scoped ViewModel observing playback state and route.
 * @param content The screen content slot (typically the navigation host).
 */
@Composable
fun AppShell(
    showShellChrome: Boolean = true,
    miniPlayerModifier: Modifier = Modifier,
    miniCoverModifier: Modifier = Modifier,
    viewModel: AppShellViewModel = hiltViewModel(),
    content: @Composable () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val model = uiState.data ?: AppShellUiModel()
    val snackbarHostState = remember { SnackbarHostState() }
    // One slot is enough: a re-tap landing while the previous one is handled is redundant.
    val reselections = remember {
        MutableSharedFlow<BottomNavDestination>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }

    // Collect one-shot effects (playback errors from mini-player, tab re-taps)
    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                // Launched so a showing snackbar never holds back a later effect.
                is AppShellUiEffect.PlaybackError -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
                is AppShellUiEffect.DestinationReselected -> reselections.tryEmit(effect.destination)
            }
        }
    }

    CompositionLocalProvider(LocalShellReselections provides reselections) {
        AppShellContent(
            model = model,
            showShellChrome = showShellChrome,
            snackbarHostState = snackbarHostState,
            onEvent = viewModel::onEvent,
            miniPlayerModifier = miniPlayerModifier,
            miniCoverModifier = miniCoverModifier,
            content = content
        )
    }
}

/**
 * Stateless content composable for the app shell.
 *
 * Uses a [Box] overlay approach: screen content fills the entire area while
 * [ShellBottomPanel] sits on top at the bottom edge, allowing content to scroll
 * behind it. The player overlay lives one level above (in
 * [com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppNavigator]),
 * so the shell remains composed and untouched while the player is open.
 *
 * @param model Current immutable shell UI state.
 * @param showShellChrome Whether the bottom panel is visible.
 * @param snackbarHostState Host for transient error messages.
 * @param onEvent Callback emitting shell user intents.
 * @param miniPlayerModifier Gesture of the mini player row.
 * @param miniCoverModifier Marks the cover inside the mini player.
 * @param content The screen content slot.
 */
@Composable
private fun AppShellContent(
    model: AppShellUiModel,
    showShellChrome: Boolean,
    snackbarHostState: SnackbarHostState,
    onEvent: (AppShellUiEvent) -> Unit,
    miniPlayerModifier: Modifier = Modifier,
    miniCoverModifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val backdrop = rememberLayerBackdrop()
    var panelHeightPx by remember { mutableIntStateOf(0) }

    // Stable lambda references — same instances across recompositions so child
    // composables can skip recomposition when unrelated shell state changes.
    val onPlayPauseClick    = remember(onEvent) { { onEvent(AppShellUiEvent.TogglePlayPause) } }
    val onSkipNextClick     = remember(onEvent) { { onEvent(AppShellUiEvent.SkipNext) } }
    val onMiniPlayerClick   = remember(onEvent) { { onEvent(AppShellUiEvent.MiniPlayerClicked) } }
    val onDestinationSelected = remember(onEvent) {
        { destination: BottomNavDestination ->
            onEvent(AppShellUiEvent.BottomNavDestinationSelected(destination))
        }
    }

    CompositionLocalProvider(
        LocalShellBottomPadding provides with(density) { panelHeightPx.toDp() + 8.dp }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                content()
                val isOverview = model.currentRoute?.let { route ->
                    route.startsWith(AppRoutes.AlbumOverview.routeDefinition.baseRoute) ||
                        route.startsWith(AppRoutes.ArtistDescription.routeDefinition.baseRoute)
                } == true
                // Follows the page slide instead of popping in the middle of it.
                val fade = tween<Float>(MotionTokens.PageSlideDuration)
                val fadeAlpha by animateFloatAsState(
                    if (showShellChrome && !isOverview) 1f else 0f, fade, label = "ShellFadeAlpha"
                )
                val isFadeVisible by remember { derivedStateOf { fadeAlpha > 0f } }
                if (isFadeVisible) {
                    AppViewport(
                        Modifier.fillMaxWidth().align(Alignment.BottomCenter).graphicsLayer { alpha = fadeAlpha }
                    ) {
                        val height = animateDpAsState(
                            if (model.currentRoute in AppRoutes.settingsRoutes) ShellEditorialTokens.SettingsFadeHeight
                            else ShellEditorialTokens.FadeHeight,
                            tween(MotionTokens.PageSlideDuration), label = "ShellFadeHeight"
                        )
                        Box(
                            Modifier.fillMaxWidth().layout { measurable, constraints ->
                                // Read here so the animation measures without recomposing.
                                val heightPx = height.value.roundToPx()
                                val placeable = measurable.measure(
                                    constraints.copy(minHeight = heightPx, maxHeight = heightPx)
                                )
                                layout(placeable.width, heightPx) { placeable.place(0, 0) }
                            }.background(
                                Brush.verticalGradient(
                                    0f to AudiophileBlack.copy(alpha = 0f),
                                    0.55f to AudiophileBlack.copy(alpha = 0.85f),
                                    1f to AudiophileBlack,
                                )
                            )
                        )
                    }
                }
            }

            ShellBottomPanel(
                backdrop = backdrop,
                model = model,
                visible = showShellChrome,
                onPlayPauseClick = onPlayPauseClick,
                onSkipNextClick = onSkipNextClick,
                onMiniPlayerClick = onMiniPlayerClick,
                onDestinationSelected = onDestinationSelected,
                miniPlayerModifier = miniPlayerModifier,
                miniCoverModifier = miniCoverModifier,
                onHeightChanged = { if (panelHeightPx != it) panelHeightPx = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
            )

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = LocalShellBottomPadding.current + 16.dp)
            )
        }
    }
}



@Preview(name = "360 dp", widthDp = 360, heightDp = 460)
@Preview(name = "390 dp", widthDp = 390, heightDp = 460)
@Preview(name = "411 dp", widthDp = 411, heightDp = 460)
@Preview(name = "448 dp", widthDp = 448, heightDp = 460)
@Composable
private fun EditorialShellPreview() {
    ShellPreview(hasTrack = true)
}

@Preview(name = "No track", widthDp = 390, heightDp = 460)
@Composable
private fun EmptyEditorialShellPreview() {
    ShellPreview(hasTrack = false)
}

@Composable
private fun ShellPreview(hasTrack: Boolean) {
    val track = Track(
        id = 1L, title = "Nocturne in Blue", artistName = "Aria Lenz",
        albumTitle = "Night Sessions", albumId = 1L, durationMs = 240_000L,
        uri = "content://tracks/1", trackNumber = 1, discNumber = 1,
        audioFormat = AudioFormat(96_000, 24, 2, AudioCodec.FLAC, true),
        fileSizeBytes = 30_000_000L, dateAdded = 0L,
    )
    AudiophileMusicPlayerTheme {
        AppShellContent(
            model = AppShellUiModel(
                currentRoute = AppRoutes.Library.route,
                playbackState = if (hasTrack) PlaybackState(PlaybackStatus.PLAYING, track) else PlaybackState.IDLE,
            ),
            showShellChrome = true,
            snackbarHostState = remember { SnackbarHostState() },
            onEvent = {},
        ) {
            AppViewport(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().background(AudiophileBlack)) {
                    listOf(0xFF17284A, 0xFFD3A04A, 0xFF7A2E3A, 0xFF2F6B5E, 0xFF4B3A78, 0xFF8A5A2B).forEachIndexed { index, color ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(60.dp).background(Color(color), RoundedCornerShape(10.dp)))
                            Text("Contenuto della schermata ${index + 1}", color = AudiophileOnSurface)
                        }
                    }
                }
            }
        }
    }
}
