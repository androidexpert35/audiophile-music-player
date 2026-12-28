package com.androidexpert35.audiophilemusicplayer.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.PageMotion
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.enter
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion.exit

/**
 * NavHost whose pages always follow [PageMotion], however the user moves between them.
 *
 * The Back gesture has transitions of its own in Navigation: when they are left out, the library
 * shrinks the page instead of sliding it under the finger.
 *
 * @param navController Controller owned by the app shell.
 * @param startDestination Route of the first page.
 * @param route Route of the graph.
 * @param isCovered Whether the player hides the pages when a navigation starts.
 * @param builder Registers the pages.
 */
@Composable
internal fun PageNavHost(
    navController: NavHostController,
    startDestination: String,
    route: String?,
    isCovered: () -> Boolean,
    builder: NavGraphBuilder.() -> Unit,
) {
    fun AnimatedContentTransitionScope<NavBackStackEntry>.motion(isBack: Boolean) = PageMotion.between(
        from = initialState.destination.route,
        to = targetState.destination.route,
        isBack = isBack,
        isCovered = isCovered(),
    )
    NavHost(
        navController = navController,
        startDestination = startDestination,
        route = route,
        enterTransition = { motion(isBack = false).enter(isBack = false) },
        exitTransition = { motion(isBack = false).exit(isBack = false) },
        popEnterTransition = { motion(isBack = true).enter(isBack = true) },
        popExitTransition = { motion(isBack = true).exit(isBack = true) },
        predictivePopEnterTransition = { motion(isBack = true).enter(isBack = true) },
        predictivePopExitTransition = { motion(isBack = true).exit(isBack = true) },
        builder = builder,
    )
}
