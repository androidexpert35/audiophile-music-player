package com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButton
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.PillButtonStyle
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsLineIcons
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.SettingsTileTint
import com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components.settingsCardSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.screen.onboarding.components.OnboardingEditorialTokens as T

/** Offers the optional audio permission that speeds up the existing folder scan. */
@Composable
internal fun OnboardingPermissionCard(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    val optional = stringResource(R.string.onboarding_permission_optional_prefix)
    val body = stringResource(R.string.onboarding_permission_optional_message)
    Column(modifier.fillMaxWidth().settingsCardSurface().padding(LibraryEditorialTokens.StrokeWidth).padding(T.CardPadding),
        verticalArrangement = Arrangement.spacedBy(T.CardPadding)) {
        Row(horizontalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.RowGap)) {
            Box(Modifier.size(SettingsEditorialTokens.TileSize).background(
                SettingsTileTint.BLUE.background, RoundedCornerShape(SettingsEditorialTokens.TileCorner)),
                contentAlignment = Alignment.Center) {
                Icon(SettingsLineIcons.Bolt, null, tint = SettingsTileTint.BLUE.foreground,
                    modifier = Modifier.size(SettingsEditorialTokens.TileIconSize))
            }
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = AudiophileOnSurface, fontWeight = FontWeight.SemiBold)) { append(optional) }
                    append(" ")
                    append(body)
                },
                modifier = Modifier.weight(1f), color = AudiophileOnSurfaceVariant,
                fontSize = T.DetailSize, lineHeight = T.DetailHeight,
                style = LocalTextStyle.current.copy(lineBreak = LineBreak.Paragraph),
            )
        }
        PillButton(stringResource(R.string.onboarding_permission_optional_action), onRequest,
            PillButtonStyle.OUTLINED, Modifier.fillMaxWidth(), centered = true)
    }
}

@Preview(widthDp = 358, locale = "it", showBackground = true, backgroundColor = 0xFF090B10)
@Composable
private fun PermissionCardPreview() = OnboardingPermissionCard({})
