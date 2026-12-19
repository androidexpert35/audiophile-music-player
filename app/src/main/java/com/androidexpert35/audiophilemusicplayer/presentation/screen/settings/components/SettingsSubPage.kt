package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.LocalShellBottomPadding
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Scrolling frame of a Settings sub-page without a dedicated mockup (USB e DAC, Cartelle,
 * Sezioni, Comportamento riproduzione, Informazioni): status-bar inset, the
 * [SettingsPageHeader] with its glass Back button, the page body and an optional snackbar host
 * kept above the shell's bottom bar.
 *
 * @param title Page title.
 * @param onBack Invoked when the Back button is tapped.
 * @param modifier Optional [Modifier] for the page.
 * @param caption Optional one-line caption under the title.
 * @param snackbarHostState Snackbar host for the page's transient messages, or `null` for none.
 * @param content Page body, laid out below the header.
 */
@Composable
internal fun SettingsSubPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shellBottomPadding = LocalShellBottomPadding.current
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(
                    start = LibraryEditorialTokens.PagePadding,
                    end = LibraryEditorialTokens.PagePadding,
                    top = SettingsEditorialTokens.PageTopPadding,
                    bottom = shellBottomPadding + LibraryEditorialTokens.PagePadding,
                ),
        ) {
            SettingsPageHeader(title = title, caption = caption, onBack = onBack)
            content()
        }
        snackbarHostState?.let { hostState ->
            SnackbarHost(
                hostState = hostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = shellBottomPadding),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun SettingsSubPagePreview() {
    AudiophileMusicPlayerTheme {
        SettingsSubPage(title = "USB e DAC", onBack = {}) {
            SettingsGroup(title = "DAC") { Text("…", modifier = Modifier.padding(SettingsEditorialTokens.ToggleCardPadding)) }
        }
    }
}
