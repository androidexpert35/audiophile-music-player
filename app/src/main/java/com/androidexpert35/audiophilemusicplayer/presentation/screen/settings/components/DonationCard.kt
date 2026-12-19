package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme

/**
 * Card that opens the project's PayPal page for optional community support.
 *
 * @param modifier Optional modifier applied to the full-width card.
 */
@Composable
fun DonationCard(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current

    Surface(
        onClick = { uriHandler.openUri(SettingsLinks.DONATION) },
        color = SettingsEditorialTokens.CardFill,
        shape = RoundedCornerShape(SettingsEditorialTokens.GroupCorner),
        border = BorderStroke(LibraryEditorialTokens.StrokeWidth, LibraryEditorialTokens.Hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(SettingsEditorialTokens.TileSize)
                    .background(SettingsTileTint.GOLD.background, RoundedCornerShape(SettingsEditorialTokens.TileCorner)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SettingsLineIcons.Coffee,
                    contentDescription = null,
                    tint = SettingsTileTint.GOLD.foreground,
                    modifier = Modifier.size(SettingsEditorialTokens.TileIconSize),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_donation_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.settings_donation_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SettingsEditorialTokens.SubtitleColor,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = SettingsEditorialTokens.CaptionColor,
            )
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DonationCardPreview() {
    AudiophileMusicPlayerTheme {
        DonationCard()
    }
}
