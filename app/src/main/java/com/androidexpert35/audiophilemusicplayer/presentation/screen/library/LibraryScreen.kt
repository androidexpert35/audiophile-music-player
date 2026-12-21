package com.androidexpert35.audiophilemusicplayer.presentation.screen.library

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.CreatePlaylistDialog
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.PlaylistPickerDialog
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.EditorialTabRow
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryGridContent
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryMasthead
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryOverviewContent
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryListContent
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibrarySectionPager
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.libraryTabSection
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.rememberLibrarySectionPagerState
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryViewport
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryContentType
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiEffect
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibraryViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen
import com.tony.coreui.presentation.components.basescreen.BaseLoadingType

/**
 * Library screen entry point.
 *
 * Collects the library ViewModel state and renders the Editorial local catalogue: a
 * masthead, text tabs (Panoramica first), and per section either the overview or a
 * sort/view toggle bar over a dynamic list or grid.
 *
 * @param viewModel Hilt-provided library ViewModel instance.
 */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is LibraryUiEffect.PlaybackError -> snackbarHostState.showSnackbar(effect.message)
                is LibraryUiEffect.QueueUpdated -> snackbarHostState.showSnackbar(effect.message)
                is LibraryUiEffect.ScanError -> snackbarHostState.showSnackbar(effect.message)
                is LibraryUiEffect.ScanComplete -> Unit
                is LibraryUiEffect.PlaylistSuccess -> {
                    val message = effect.trackTitle?.let { trackTitle ->
                        context.getString(R.string.playlist_track_added_success, trackTitle, effect.playlistName)
                    } ?: context.getString(R.string.playlist_created_success, effect.playlistName)
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AppBaseScreen(
        uiState = uiState,
        onErrorDialogDismiss = viewModel::dismissErrorPopup,
        loadingType = BaseLoadingType.OVERLAY,
        content = { model ->
            LibraryContent(
                model = model,
                snackbarHostState = snackbarHostState,
                onEvent = viewModel::onEvent
            )
        }
    )
}

/**
 * The Library text tabs, underlining the section the pager is heading to.
 *
 * Its own restart scope: the pager's target page is read here, so only the tab row recomposes
 * when it changes, never the pages.
 */
@Composable
private fun LibrarySectionTabs(
    sections: List<LibraryContentType>,
    selected: LibraryContentType,
    pagerState: PagerState,
    onSelect: (LibraryContentType) -> Unit,
    modifier: Modifier = Modifier,
) {
    EditorialTabRow(
        sections = sections,
        selected = libraryTabSection(pagerState, sections, selected),
        onSelect = onSelect,
        modifier = modifier,
    )
}

/**
 * One Library pager page: the Panoramica overview, or a section's list/grid surface with
 * its own crossfade between the two modes.
 *
 * @param model Current library snapshot, shared by every page.
 * @param section Section this page draws.
 * @param playingTrackIdProvider Stable provider of the playing track id.
 * @param shellBottomPadding Space reserved for the floating shell panel, in the scaled unit.
 * @param onEvent Callback emitting user intents back to the ViewModel.
 */
@Composable
private fun LibrarySectionPage(
    model: LibraryUiModel,
    section: LibraryContentType,
    playingTrackIdProvider: () -> Long?,
    shellBottomPadding: Dp,
    onEvent: (LibraryUiEvent) -> Unit,
) {
    if (section == LibraryContentType.OVERVIEW) {
        LibraryOverviewContent(
            model = model,
            shellBottomPadding = shellBottomPadding,
            onEvent = onEvent
        )
        return
    }
    // Crossfade between list and grid modes when the view toggle is tapped.
    AnimatedContent(
        targetState = model.isGridViewFor(section),
        label = "LibraryViewModeTransition",
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            fadeIn(tween(MotionTokens.DurationMedium)) togetherWith
                fadeOut(tween(MotionTokens.DurationShort))
        }
    ) { isGrid ->
        if (isGrid) {
            LibraryGridContent(
                model = model,
                section = section,
                playingTrackIdProvider = playingTrackIdProvider,
                shellBottomPadding = shellBottomPadding,
                onEvent = onEvent
            )
        } else {
            LibraryListContent(
                model = model,
                section = section,
                playingTrackIdProvider = playingTrackIdProvider,
                shellBottomPadding = shellBottomPadding,
                onEvent = onEvent
            )
        }
    }
}

/**
 * Stateless Editorial library catalogue content.
 *
 * Provides a sticky header area (masthead + text tabs) that remains visible
 * at all times; below it [LibrarySectionPager] shows one page per visible section, so a
 * sideways swipe changes tab and a tab tap slides to its page.
 * The mini-player and bottom navigation bar are managed by the shared [AppShell].
 *
 * @param model Current immutable library UI snapshot.
 * @param snackbarHostState Host for transient error messages.
 * @param onEvent Callback emitting user intents back to the ViewModel.
 */
@Composable
private fun LibraryContent(
    model: LibraryUiModel,
    snackbarHostState: SnackbarHostState,
    onEvent: (LibraryUiEvent) -> Unit
) {
    // Bottom padding sourced from the shell panel so content is never hidden under
    // the floating mini-player + bottom navigation bar.
    val shellBottomPadding = LocalShellBottomPadding.current

    // rememberUpdatedState keeps the same State<Long?> reference across recompositions, so the
    // provider lambda never changes identity and each row's derivedStateOf scopes its own
    // isCurrentlyPlaying recomposition: only the two rows swapping playing state recompose.
    val currentPlayingTrackIdState = rememberUpdatedState(model.currentPlayingTrackId)
    val playingTrackIdProvider: () -> Long? = remember { { currentPlayingTrackIdState.value } }
    val pagerState = rememberLibrarySectionPagerState(model.visibleOrderedSections, model.selectedContentType)

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = shellBottomPadding)
            )
        }
    ) { innerPadding ->
        // Lays the Library out on the 390 dp artboard so zoomed Samsung/Oppo displays match
        // the mockup; the system-dp top inset is applied outside the scaled frame.
        LibraryViewport(
            shellBottomPadding = shellBottomPadding,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) { scaledShellBottomPadding ->
        Column(modifier = Modifier.fillMaxSize()) {
            // "Libreria" | Aggiorna | + (new playlist) — Editorial masthead, no stats line.
            LibraryMasthead(
                isRefreshing = model.isRefreshing,
                onRefreshClick = { onEvent(LibraryUiEvent.RefreshLibrary) },
                onAddClick = { onEvent(LibraryUiEvent.ShowCreatePlaylistDialog) }
            )

            // Non-modal: the last committed catalogue stays usable while a scan keeps failing.
            model.catalogueStaleMessage?.let { message ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Panoramica · Album · Artisti · Brani · Playlist (+ the user's extra sections).
            LibrarySectionTabs(
                sections = model.visibleOrderedSections,
                selected = model.selectedContentType,
                pagerState = pagerState,
                onSelect = { onEvent(LibraryUiEvent.SelectContentType(it)) },
                modifier = Modifier.padding(top = LibraryEditorialTokens.TabsTopGap)
            )

            // One page per visible section: a sideways swipe moves to the neighbouring tab,
            // a horizontal row inside a page (e.g. "Nuovi nella cartella") scrolls first.
            LibrarySectionPager(
                sections = model.visibleOrderedSections,
                selected = model.selectedContentType,
                onSelect = { onEvent(LibraryUiEvent.SelectContentType(it)) },
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { section ->
                // Every page shares the one model snapshot (no copies: its lazily derived
                // lists are computed once) and is told which section it draws.
                LibrarySectionPage(
                    model = model,
                    section = section,
                    playingTrackIdProvider = playingTrackIdProvider,
                    shellBottomPadding = scaledShellBottomPadding,
                    onEvent = onEvent,
                )
            }
        }
        }

        // Dialogs establish the same shared viewport in their own window.
        if (model.isCreatePlaylistDialogVisible) {
                CreatePlaylistDialog(
                    retry = model.createPlaylistRetry,
                    onDismiss = { onEvent(LibraryUiEvent.DismissCreatePlaylistDialog) },
                    onConfirm = { name -> onEvent(LibraryUiEvent.CreatePlaylist(name)) }
                )
            }

            model.playlistPickerTrack?.takeUnless { model.isCreatePlaylistDialogVisible }?.let {
                PlaylistPickerDialog(
                    retry = model.playlistPickerRetry,
                    track = it,
                    onCreate = { onEvent(LibraryUiEvent.ShowCreatePlaylistDialog) },
                    playlists = model.playlists,
                    onDismiss = { onEvent(LibraryUiEvent.DismissPlaylistPicker) },
                    onPlaylistSelected = { playlistId ->
                        onEvent(LibraryUiEvent.AddTrackToPlaylist(playlistId))
                    }
                )
            }
    }
}
