package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiEvent
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.onboarding.OnboardingUiModel
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Keeps the report action and its preparation result available on the current failure screen. */
@Composable
internal fun OnboardingReportAction(
    model: OnboardingUiModel,
    onEvent: (OnboardingUiEvent) -> Unit,
    outlined: Boolean = false,
) {
    val label = stringResource(if (model.preparingReport) R.string.bug_report_preparing else R.string.bug_report_action)
    val onClick = { onEvent(OnboardingUiEvent.ReportBug) }
    Column(Modifier.fillMaxWidth()) {
        if (outlined) {
            PillButton(label, onClick, PillButtonStyle.OUTLINED, Modifier.fillMaxWidth(),
                enabled = !model.preparingReport, centered = true)
        } else {
            Box(
                Modifier.fillMaxWidth().heightIn(min = T.TextActionHeight).clip(CircleShape)
                    .alpha(if (model.preparingReport) 0.5f else 1f)
                    .clickable(enabled = !model.preparingReport, role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = AudiophileOnSurfaceVariant, fontSize = T.TextActionSize,
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        }
        model.reportFailure?.let {
            Text(it, Modifier.fillMaxWidth().padding(top = T.ActionGap).semantics { liveRegion = LiveRegionMode.Polite },
                color = T.Error, fontSize = T.DetailSize, lineHeight = T.DetailHeight, textAlign = TextAlign.Center)
        }
    }
}

@Preview(widthDp = 358, showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun ReportActionPreview() = OnboardingReportAction(OnboardingUiModel(preparingReport = true), {})
