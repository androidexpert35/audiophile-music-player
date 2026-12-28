package com.androidexpert35.audiophilemusicplayer.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.LocalPageVisibility
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.AlbumOverviewScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.ArtistDescriptionScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.LibraryFacetTracksScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.LibraryScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.PlaylistOverviewScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.OnboardingScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.search.SearchScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.AboutSettingsScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.EqualizerScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.AudioEngineSettingsScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.LibraryFoldersSettingsScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.LibrarySectionsSettingsScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.PlaybackBehaviorSettingsScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.SettingsScreen
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.UsbSettingsScreen
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryFacetFilter
import com.tony.coreui.presentation.navigation.NavigationManager
import com.tony.coreui.presentation.navigation.graph.NavigationDestination
import com.tony.coreui.presentation.navigation.graph.flow

/**
 * Registers every Audiophile destination in a CoreUI-backed graph.
 */
fun NavGraphBuilder.appNavigationGraph(navigationManager: NavigationManager) {
    page(AppRoutes.Onboarding) {
        OnboardingScreen(
            onNavigateToHome = {
                navigationManager.navigateAndClearBackStack(
                    route = AppRoutes.MainFlow.route,
                    popUpToRoute = AppRoutes.Onboarding.route,
                    inclusive = true
                )
            }
        )
    }
    mainNavGraph()
}

/**
 * Defines the main navigation flow with the library screen as the start destination.
 *
 * The player is intentionally absent because it is a persistent overlay
 * is rendered as a persistent overlay inside the app shell so the library remains
 * in composition while the player is open.
 */
fun NavGraphBuilder.mainNavGraph() {
    flow(AppRoutes.MainFlow) {
        page(AppRoutes.Library) {
            LibraryScreen()
        }
        page(AppRoutes.LibraryFacetTracks) { backStackEntry ->
            val section = AppRoutes.LibraryFacetTracks.routeDefinition.requireArgument(
                backStackEntry,
                AppRoutes.facetSection,
            )
            val name = AppRoutes.LibraryFacetTracks.routeDefinition.requireArgument(
                backStackEntry,
                AppRoutes.facetName,
            )
            LibraryFacetFilter.fromRoute(section, name)?.let { filter ->
                LibraryFacetTracksScreen(filter = filter)
            }
        }
        page(AppRoutes.AlbumOverview) { backStackEntry ->
            val albumId = AppRoutes.AlbumOverview.routeDefinition.requireArgument(
                backStackEntry,
                AppRoutes.albumId
            )
            AlbumOverviewScreen(albumId = albumId)
        }
        page(AppRoutes.PlaylistOverview) { backStackEntry ->
            val playlistId = AppRoutes.PlaylistOverview.routeDefinition.requireArgument(
                backStackEntry,
                AppRoutes.playlistId
            )
            PlaylistOverviewScreen(playlistId = playlistId)
        }
        page(AppRoutes.ArtistDescription) { backStackEntry ->
            val artistName = AppRoutes.ArtistDescription.routeDefinition.requireArgument(
                backStackEntry,
                AppRoutes.artistName
            )
            ArtistDescriptionScreen(artistName = artistName)
        }
        page(AppRoutes.Search) {
            SearchScreen()
        }
        flow(AppRoutes.SettingsFlow) {
            page(AppRoutes.SettingsHub) {
                SettingsScreen()
            }
            page(AppRoutes.SettingsAudioEngine) {
                AudioEngineSettingsScreen()
            }
            page(AppRoutes.SettingsEqualizer) {
                EqualizerScreen()
            }
            page(AppRoutes.SettingsUsb) {
                UsbSettingsScreen()
            }
            page(AppRoutes.SettingsLibraryFolders) {
                LibraryFoldersSettingsScreen()
            }
            page(AppRoutes.SettingsLibrarySections) {
                LibrarySectionsSettingsScreen()
            }
            page(AppRoutes.SettingsPlaybackBehavior) {
                PlaybackBehaviorSettingsScreen()
            }
            page(AppRoutes.SettingsAbout) {
                AboutSettingsScreen()
            }
        }
    }
}

/**
 * Registers a page and tells its content which visibility it animates with, so covers can
 * travel in and out of it.
 *
 * @param destination Typed destination of the page.
 * @param content Page content.
 */
private fun NavGraphBuilder.page(
    destination: NavigationDestination,
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(
        route = destination.route,
        arguments = destination.routeDefinition.navArguments,
    ) { backStackEntry ->
        CompositionLocalProvider(LocalPageVisibility provides this) { content(backStackEntry) }
    }
}
