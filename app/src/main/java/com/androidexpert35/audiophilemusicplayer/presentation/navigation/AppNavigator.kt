package com.androidexpert35.audiophilemusicplayer.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.overlay.PlayerOverlayManager
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.AppShell
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialBackdrop
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.LocalEditorialBackdrop
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.editorialBackdropSource
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.AlbumCoverFlight
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.LocalAlbumCoverFlight
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.LocalPagesCovered
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.OverlayBackHandler
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.OverlayMotionState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberOverlayViewModelStoreOwner
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberOverlayViewModels
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.PageMotion
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.PlayerCoverFlightLayer
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.enter
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.exit
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberOverlayMotionState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.rememberPlayerCoverFlight
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.EqualizerScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.PlayerScreen
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellViewModel
import com.tony.coreui.presentation.navigation.NavigationManager
import com.tony.coreui.presentation.navigation.compose.NavigationCommandBridge
import com.tony.coreui.presentation.navigation.graph.NavigationRootNode

/**
 * Root composable that manages the app's navigation and hosts the global player overlay.
 *
 * Renders three distinct layers inside a [Box]:
 * 1. **[AppShell] + CoreUI navigator** — the full navigation host wrapped in the
 *    persistent shell chrome (mini-player + bottom nav). Always composed.
 * 2. **[PlayerScreen] overlay** — permanently composed and translated off-screen while closed.
 *    Because the composition tree and the GPU texture (BlurredBackground) are ready before the
 *    first open, the slide runs entirely in the GPU draw phase.
 * 3. **[EqualizerScreen] overlay** — the equalizer opened from the player, above it. The same
 *    screen reached from Settings is an ordinary page of layer 1.
 *
 * **One position per layer**: each overlay has one [OverlayMotionState], written by the finger,
 * the Back gesture and the settle spring alike, so motions never add up and can be caught or
 * reversed at any point. The cover between the mini player and the player follows the same value.
 *
 * **Startup cost control**:
 * - When [startDestination] resolves to [AppStartDestination.Main], the graph is
 *   entered through [AppRoutes.MainRoot] so onboarding is never composed and its
 *   navigation transition never runs — the library gets the first frame to itself.
 * - The heavy player overlay (its `PlayerViewModel` flow collection and the
 *   `BlurredBackground` GPU layer) is not composed until the first library frame has
 *   been drawn. It is still pre-warmed off-screen well before the user can open it,
 *   so the slide-in stays jank-free, but it no longer competes with the initial
 *   composition burst that made the engine stutter on launch.
 *
 * @param navigationManager The manager that provides navigation commands.
 * @param playerOverlayManager Coordinator for player open requests outside the NavHost.
 * @param startDestination Resolved launch graph; while [AppStartDestination.Deciding]
 *   a plain themed background is shown so no onboarding UI flashes.
 */
@Composable
fun AppNavigator(
    navigationManager: NavigationManager,
    playerOverlayManager: PlayerOverlayManager,
    startDestination: AppStartDestination
) {
    if (startDestination is AppStartDestination.Deciding) {
        // Brief window while the persisted indexing flag is read: paint the eventual
        // background so the transition into the real start destination is invisible.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val startsOnMain = startDestination is AppStartDestination.Main

    val navController = rememberNavController()

    val shellViewModel: AppShellViewModel = hiltViewModel()
    val shellUiState by shellViewModel.uiState.collectAsState()
    val shellModel = shellUiState.data ?: AppShellUiModel()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // Before the NavHost reports its first entry, fall back to the route implied by
    // the chosen start destination so the shell chrome does not flip on launch.
    val defaultRoute = if (startsOnMain) AppRoutes.Library.route else AppRoutes.Onboarding.route
    val activeRoute = currentRoute ?: defaultRoute

    val showShellChrome = activeRoute != AppRoutes.Onboarding.route &&
        activeRoute != AppRoutes.SettingsEqualizer.route

    LaunchedEffect(playerOverlayManager) {
        playerOverlayManager.openRequests.collect {
            shellViewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
        }
    }

    val isPlayerOpen = shellModel.isPlayerOpen
    val isEqualizerOpen = shellModel.isEqualizerOverPlayer
    val playerMotion = rememberOverlayMotionState(isPlayerOpen)
    val equalizerMotion = rememberOverlayMotionState(isEqualizerOpen)
    val coverFlight = rememberPlayerCoverFlight(playerMotion)
    val hasMiniPlayer = showShellChrome && shellModel.playbackState.currentTrack != null
    SideEffect { coverFlight.hasMiniPlayer = hasMiniPlayer }
    // A mini player that disappears under the finger never reports the release.
    LaunchedEffect(hasMiniPlayer) { if (!hasMiniPlayer) playerMotion.settle(open = isPlayerOpen) }

    // Defer composing the heavy player overlay until the first library frame has been
    // drawn, then keep it composed for the jank-free slide-in. Opening the player very
    // early (e.g. via an ACTION_VIEW intent) forces it in immediately.
    var playerWarmedUp by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { } // let the initial library frame render first
        withFrameNanos { } // and settle before adding the overlay's GPU layer
        playerWarmedUp = true
    }
    val composePlayer = playerWarmedUp || isPlayerOpen

    // Menus open in their own window and frost whatever the app shows behind them.
    val menuBackdrop = remember { EditorialBackdrop() }
    CompositionLocalProvider(LocalEditorialBackdrop provides menuBackdrop) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(coverFlight.rootModifier)
                .editorialBackdropSource(menuBackdrop)
        ) {

            // ── Layer 1: Shell + NavHost ─────────────────────────────────────────
            AppShell(
                showShellChrome = showShellChrome,
                miniPlayerModifier = Modifier.swipeUpToOpen(playerMotion, isPlayerOpen, enabled = hasMiniPlayer) {
                    shellViewModel.onEvent(AppShellUiEvent.MiniPlayerClicked)
                },
                miniCoverModifier = coverFlight.miniCoverModifier,
            ) {
                CompositionLocalProvider(LocalPagesCovered provides isPlayerOpen) {
                    AppNavHost(
                        navigationManager = navigationManager,
                        navController = navController,
                        root = if (startsOnMain) AppRoutes.MainRoot else AppRoutes.Root,
                        isCovered = { playerMotion.hidden < 0.5f },
                    )
                }
            }
            OverlayScrim(playerMotion)

            // ── Layer 2: Full-screen player overlay ──────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = playerMotion.hidden * size.height
                        // Gives way to the equalizer like a page gives way to the next one.
                        translationX = -(1f - equalizerMotion.hidden) * MotionTokens.PageParallax * size.width
                    }
                    // Screen readers must not reach the player covered by the equalizer.
                    .then(if (isEqualizerOpen) Modifier.clearAndSetSemantics { } else Modifier)
            ) {
                if (composePlayer) {
                    Box(Modifier.fillMaxSize().then(coverFlight.sheetModifier)) {
                        PlayerScreen(
                            isOpen = isPlayerOpen,
                            motion = playerMotion,
                            onDismissRequest = { shellViewModel.onEvent(AppShellUiEvent.ClosePlayer) },
                            onOpenEqualizer = { shellViewModel.onEvent(AppShellUiEvent.OpenEqualizerFromPlayer) },
                            coverModifier = coverFlight.fullCoverModifier,
                        )
                    }
                }
            }
            if (composePlayer) {
                shellModel.playbackState.currentTrack?.let { PlayerCoverFlightLayer(coverFlight, it) }
            }

            // ── Layer 3: Equalizer opened from the player ────────────────────────
            EqualizerOverlay(
                isOpen = isEqualizerOpen,
                motion = equalizerMotion,
                onClose = { shellViewModel.onEvent(AppShellUiEvent.CloseEqualizerOverPlayer) },
            )
        }
    }
}

/**
 * Hosts every page with the app's own transitions and lets album covers travel between them.
 *
 * Replaces CoreUI's navigator, which cannot customise transitions, while keeping its bridge:
 * ViewModels still navigate only through [NavigationManager].
 *
 * @param navigationManager Source of navigation commands.
 * @param navController Controller owned by the app shell.
 * @param root Launch graph.
 * @param isCovered Whether the player hides the pages when a navigation starts.
 */
@Composable
private fun AppNavHost(
    navigationManager: NavigationManager,
    navController: NavHostController,
    root: NavigationRootNode,
    isCovered: () -> Boolean,
) {
    NavigationCommandBridge(navigationManager = navigationManager, navController = navController)
    // Black below the pages: a covered page fades towards it, which reads as a dim.
    SharedTransitionLayout(Modifier.fillMaxSize().background(AudiophileBlack)) {
        val albumCoverFlight = remember(this) { AlbumCoverFlight(this) }
        CompositionLocalProvider(LocalAlbumCoverFlight provides albumCoverFlight) {
            fun AnimatedContentTransitionScope<NavBackStackEntry>.motion(isBack: Boolean) = PageMotion.between(
                from = initialState.destination.route,
                to = targetState.destination.route,
                isBack = isBack,
                isCovered = isCovered(),
            )
            NavHost(
                navController = navController,
                startDestination = root.startDestination.route,
                route = root.route,
                enterTransition = { motion(isBack = false).enter(isBack = false) },
                exitTransition = { motion(isBack = false).exit(isBack = false) },
                popEnterTransition = { motion(isBack = true).enter(isBack = true) },
                popExitTransition = { motion(isBack = true).exit(isBack = true) },
            ) {
                appNavigationGraph(navigationManager)
            }
        }
    }
}

/**
 * Shows the equalizer above the player, which stays open and in place underneath.
 *
 * @param isOpen Whether the equalizer is logically open.
 * @param motion Position of the equalizer layer.
 * @param onClose Returns to the player.
 */
@Composable
private fun EqualizerOverlay(isOpen: Boolean, motion: OverlayMotionState, onClose: () -> Unit) {
    val isOnScreen by remember(motion) { derivedStateOf { motion.hidden < 1f } }
    OverlayScrim(motion)
    val viewModels = rememberOverlayViewModels(key = "EqualizerOverPlayer")
    if (!isOpen && !isOnScreen) {
        // Editing state such as undo ends with the overlay, as it does with the Settings page.
        LaunchedEffect(viewModels) { viewModels.clear() }
        return
    }
    if (isOpen) {
        OverlayBackHandler(motion, onClose)
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = motion.hidden * size.width }
            .background(MaterialTheme.colorScheme.background)
            // Empty areas belong to the equalizer, not to the player underneath.
            .pointerInput(Unit) { },
    ) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides rememberOverlayViewModelStoreOwner(viewModels)) {
            EqualizerScreen(onBack = onClose)
        }
    }
}

/**
 * Darkens whatever lies under a layer as the layer covers it.
 *
 * @param motion Position of the covering layer.
 */
@Composable
private fun OverlayScrim(motion: OverlayMotionState) {
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val alpha = (1f - motion.hidden) * MotionTokens.OverlayScrimAlpha
            if (alpha > 0f) drawRect(Color.Black, alpha = alpha)
        }
    )
}

/**
 * Pulls the player up from the mini player.
 *
 * @param motion Position of the player layer.
 * @param isOpen Whether the player is logically open; a rejected pull settles back to it.
 * @param enabled Whether the mini player is on screen.
 * @param onOpen Marks the player open once the gesture is accepted.
 * @return This modifier with the upward drag installed.
 */
@Composable
private fun Modifier.swipeUpToOpen(
    motion: OverlayMotionState,
    isOpen: Boolean,
    enabled: Boolean,
    onOpen: () -> Unit,
): Modifier {
    val currentIsOpen by rememberUpdatedState(isOpen)
    val screenHeightPx = LocalWindowInfo.current.containerSize.height.coerceAtLeast(1).toFloat()
    val openVelocity = with(LocalDensity.current) {
        MotionTokens.SwipeDismissVelocityThreshold.toPx()
    } / screenHeightPx
    return draggable(
        enabled = enabled,
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta -> motion.dragBy(delta / screenHeightPx) },
        onDragStarted = { motion.hold() },
        onDragStopped = { velocityPx ->
            val velocity = velocityPx / screenHeightPx
            val isPastThreshold =
                velocity <= 0f && motion.hidden <= 1f - MotionTokens.SwipeDismissDistanceFraction
            val opens = velocity < -openVelocity || isPastThreshold
            motion.settle(open = opens || currentIsOpen, releaseVelocity = velocity)
            if (opens) onOpen()
        },
    )
}
