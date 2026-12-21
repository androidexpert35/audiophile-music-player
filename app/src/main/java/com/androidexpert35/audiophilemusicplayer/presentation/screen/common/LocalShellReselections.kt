package com.androidexpert35.audiophilemusicplayer.presentation.screen.common

import androidx.compose.runtime.staticCompositionLocalOf
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.BottomNavDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Lets a tab's root screen react when its bottom-bar tab is tapped again while already open.
 *
 * [AppShell] publishes one emission per re-tap, as decided by
 * [com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.shell.AppShellViewModel];
 * a screen collects it and filters for its own [BottomNavDestination] — the Search page,
 * for example, scrolls back to its field and opens the keyboard. Outside the shell (previews,
 * tests) nothing is ever emitted.
 */
val LocalShellReselections = staticCompositionLocalOf<Flow<BottomNavDestination>> { emptyFlow() }
