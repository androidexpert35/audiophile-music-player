package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidexpert35.audiophilemusicplayer.BuildConfig
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.AboutAppIntro
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.DonationCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.OpenSourceCard
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsSubPage
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.settingsCardSurface
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.AboutSettingsUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.AboutSettingsUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings.AboutSettingsViewModel
import com.tony.coreui.presentation.components.basescreen.AppBaseScreen

/**
 * Presents the Audiophile project story and ways to support or inspect the app.
 *
 * @param viewModel Coordinates preparation of the session diagnostic report.
 */
@Composable
fun AboutSettingsScreen(viewModel: AboutSettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AppBaseScreen(uiState = uiState, onErrorDialogDismiss = viewModel::dismissErrorPopup) { model ->
        AboutSettingsContent(model = model, onEvent = viewModel::onEvent)
    }
}

/** Stateless content composable for the App information sub-screen. */
@Composable
private fun AboutSettingsContent(
    model: AboutSettingsUiModel,
    onEvent: (AboutSettingsUiEvent) -> Unit,
) {
    SettingsSubPage(
        title = stringResource(R.string.settings_category_about_title),
        onBack = { onEvent(AboutSettingsUiEvent.NavigateBack) },
    ) {
        AboutAppIntro(
            versionName = BuildConfig.VERSION_NAME,
            modifier = Modifier.padding(top = SettingsEditorialTokens.PathCardTopGap),
        )
        Column(
            modifier = Modifier
                .padding(top = SettingsEditorialTokens.SectionTopGap)
                .fillMaxWidth()
                .settingsCardSurface()
                .padding(SettingsEditorialTokens.ToggleCardPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.ToggleDescriptionGap),
        ) {
            Text(
                text = stringResource(R.string.bug_report_action),
                fontSize = SettingsEditorialTokens.ToggleTitleSize,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.bug_report_session_description),
                fontSize = SettingsEditorialTokens.ToggleDescriptionSize,
                lineHeight = SettingsEditorialTokens.ToggleDescriptionLineHeight,
                color = SettingsEditorialTokens.SubtitleColor,
            )
            PillButton(
                text = stringResource(
                    if (model.preparingReport) R.string.bug_report_preparing else R.string.bug_report_action
                ),
                onClick = { onEvent(AboutSettingsUiEvent.ReportBug) },
                style = PillButtonStyle.OUTLINED,
                compact = true,
                enabled = !model.preparingReport,
                modifier = Modifier
                    .padding(top = SettingsEditorialTokens.ToggleDescriptionGap)
                    .minimumInteractiveComponentSize(),
            )
        }
        DonationCard(modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleCardTopGap))
        OpenSourceCard(modifier = Modifier.padding(top = SettingsEditorialTokens.ToggleCardTopGap))
    }
}
