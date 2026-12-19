package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components.LibraryEditorialTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileMusicPlayerTheme
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary

/**
 * "Percorso audio" card at the top of the Settings root: the live engine status with a glowing
 * dot, the `engine → output` signal chain and the Modalità audiofilo switch.
 *
 * The source chip of the mockup is left out: no flow the Settings hub observes exposes the
 * current track's format, and the design asks not to add plumbing for it.
 *
 * @param audiophileEngineEnabled Whether the bit-perfect engine is on.
 * @param isUsbDacConnected Whether a USB DAC is connected; picks the output chip.
 * @param isUsbDirectOutputReady Whether direct USB output is permitted and ready; only then does
 *   the subtitle say Android is bypassed.
 * @param inProgress Whether the engine is hot-swapping; disables the switch.
 * @param onToggle Invoked with the new value when the user flips the switch.
 * @param modifier Optional [Modifier] for the card.
 */
@Composable
internal fun SettingsAudioPathCard(
    audiophileEngineEnabled: Boolean,
    isUsbDacConnected: Boolean,
    isUsbDirectOutputReady: Boolean,
    inProgress: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColor = if (audiophileEngineEnabled) AudiophilePrimary else MaterialTheme.colorScheme.onSurface
    val dotColor = if (audiophileEngineEnabled) AudiophilePrimary else SettingsEditorialTokens.CaptionColor
    val glowColor = dotColor.copy(alpha = if (audiophileEngineEnabled) 0.18f else 0.15f)
    val modeSubtitle = stringResource(
        when {
            inProgress && audiophileEngineEnabled -> R.string.settings_audiophile_mode_switching_disabled
            inProgress -> R.string.settings_audiophile_mode_switching_enabled
            !audiophileEngineEnabled -> R.string.settings_audio_path_mode_off
            isUsbDirectOutputReady -> R.string.settings_audio_path_mode_on
            isUsbDacConnected -> R.string.settings_audio_path_mode_on_not_ready
            else -> R.string.settings_audio_path_mode_on_no_dac
        }
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .settingsCardSurface(corner = SettingsEditorialTokens.PathCardCorner)
            .padding(SettingsEditorialTokens.PathCardPadding),
    ) {
        Text(
            text = stringResource(R.string.settings_audio_path_overline),
            fontSize = SettingsEditorialTokens.OverlineSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = SettingsEditorialTokens.OverlineLetterSpacing,
            color = SettingsEditorialTokens.SubtitleColor,
        )
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(SettingsEditorialTokens.PathDotSize)
                    .drawBehind {
                        // 4 dp glow ring around the dot, like the mockup's box-shadow.
                        drawCircle(
                            color = glowColor,
                            radius = size.minDimension / 2 + SettingsEditorialTokens.PathGlowWidth.toPx(),
                        )
                    }
                    .background(dotColor, CircleShape),
            )
            Text(
                text = stringResource(
                    if (audiophileEngineEnabled) {
                        R.string.settings_audio_path_bit_perfect
                    } else {
                        R.string.settings_audio_path_standard
                    }
                ),
                style = TextStyle(
                    fontSize = SettingsEditorialTokens.PathTitleSize,
                    lineHeight = SettingsEditorialTokens.PathTitleLineHeight,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = SettingsEditorialTokens.PathTitleLetterSpacing,
                ),
                color = statusColor,
            )
        }
        val engineLabel = stringResource(
            if (audiophileEngineEnabled) {
                R.string.settings_audio_path_engine_audiophile
            } else {
                R.string.settings_audio_path_engine_android
            }
        )
        val outputLabel = stringResource(
            if (isUsbDacConnected) R.string.settings_audio_path_output_usb else R.string.settings_audio_path_output_mixer
        )
        val chainDescription = stringResource(R.string.settings_audio_path_chain_cd, engineLabel, outputLabel)
        Row(
            modifier = Modifier
                .padding(top = SettingsEditorialTokens.ChainTopGap)
                .semantics(mergeDescendants = true) { contentDescription = chainDescription },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.ChainGap),
        ) {
            ChainChip(label = engineLabel)
            Icon(
                imageVector = SettingsLineIcons.ChainArrow,
                contentDescription = null,
                tint = SettingsEditorialTokens.CaptionColor,
                modifier = Modifier.size(SettingsEditorialTokens.ChainArrowSize),
            )
            ChainChip(label = outputLabel)
        }
        Box(
            modifier = Modifier
                .padding(top = SettingsEditorialTokens.PathDividerTopGap)
                .fillMaxWidth()
                .height(LibraryEditorialTokens.StrokeWidth)
                .background(LibraryEditorialTokens.Hairline),
        )
        Row(
            modifier = Modifier.padding(top = SettingsEditorialTokens.PathSwitchRowTopGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.PathSwitchRowGap),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SettingsEditorialTokens.RowTextGap),
            ) {
                Text(
                    text = stringResource(R.string.settings_audiophile_mode_title),
                    fontSize = SettingsEditorialTokens.RowTitleSize,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = modeSubtitle,
                    fontSize = SettingsEditorialTokens.RowSubtitleSize,
                    color = SettingsEditorialTokens.SubtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SettingsSwitch(
                contentDescription = stringResource(R.string.settings_audiophile_mode_title),
                checked = audiophileEngineEnabled,
                onCheckedChange = onToggle,
                inProgress = inProgress,
            )
        }
    }
}

@Composable
private fun ChainChip(label: String) {
    Box(
        modifier = Modifier
            .heightIn(min = SettingsEditorialTokens.ChipHeight)
            .background(SettingsEditorialTokens.ChipFill, RoundedCornerShape(SettingsEditorialTokens.ChipHeight / 2))
            .padding(horizontal = SettingsEditorialTokens.ChipHorizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = SettingsEditorialTokens.ChipTextSize,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "Audio path – bit-perfect + DAC")
@Composable
private fun SettingsAudioPathCardOnPreview() {
    AudiophileMusicPlayerTheme {
        SettingsAudioPathCard(
            audiophileEngineEnabled = true,
            isUsbDacConnected = true,
            isUsbDirectOutputReady = true,
            inProgress = false,
            onToggle = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "Audio path – standard")
@Composable
private fun SettingsAudioPathCardOffPreview() {
    AudiophileMusicPlayerTheme {
        SettingsAudioPathCard(
            audiophileEngineEnabled = false,
            isUsbDacConnected = false,
            isUsbDirectOutputReady = false,
            inProgress = false,
            onToggle = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
