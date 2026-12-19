package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.annotation.DrawableRes
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes

/**
 * Enumeration of bottom navigation destinations in the floating composite panel.
 *
 * Three destinations are displayed left-to-right with Italian/English labels
 * and minimalist icons:
 * 1. **Library** — opens the music catalogue screen.
 * 2. **Cerca** — opens the search screen.
 * 3. **Impostazioni** — opens the settings screen.
 *
 * @property iconRes Line-icon vector drawable (24 dp, stroke only, from the Editorial mockups),
 *   tinted with the bar's selected / unselected colours.
 * @property labelRes String resource for the navigation label.
 * @property route Navigation route identifier matching [AppRoutes] entries.
 * @property isPlayerDestination `true` when tapping this item should open the now-playing
 *   overlay instead of navigating to a route. The shell ViewModel interprets this flag.
 */
enum class BottomNavDestination(
    @DrawableRes val iconRes: Int,
    val labelRes: Int,
    val route: String,
    val isPlayerDestination: Boolean = false
) {
    /** Local music catalogue — navigates to the library screen. */
    LIBRARY(
        iconRes = R.drawable.ic_nav_library,
        labelRes = R.string.nav_library,
        route = AppRoutes.Library.route,
        isPlayerDestination = false
    ),

    /** Full-text track/album/artist search destination. */
    SEARCH(
        iconRes = R.drawable.ic_nav_search,
        labelRes = R.string.nav_cerca,
        route = AppRoutes.Search.route
    ),

    /** App settings and audio preferences destination. */
    SETTINGS(
        iconRes = R.drawable.ic_nav_settings,
        labelRes = R.string.nav_impostazioni,
        route = AppRoutes.SettingsHub.route
    ),
}

