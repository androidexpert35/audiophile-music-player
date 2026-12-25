package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnPrimaryContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimaryContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqBandNumbering
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqValueText

/**
 * One button per band, all visible at once, numbered from the lowest frequency, plus "+" while
 * there is room.
 */
@Composable
internal fun EqualizerBandStrip(
    bands: List<EqBand>,
    selectedBandId: Int?,
    canAdd: Boolean,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(EqualizerTokens.ChipGap),
        ) {
            EqBandNumbering.ordered(bands).forEachIndexed { index, band ->
                BandChip(
                    number = index + 1,
                    band = band,
                    isSelected = band.id == selectedBandId,
                    onSelect = onSelect,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = EqualizerTokens.ChipMaxWidth)
                        .fillMaxWidth(),
                )
            }
        }
        if (canAdd) {
            EqualizerIconButton(
                icon = EqualizerIcons.Plus,
                contentDescription = stringResource(R.string.equalizer_add_band),
                onClick = onAdd,
                shape = RoundedCornerShape(EqualizerTokens.AddCorner),
                fill = AudiophilePrimaryContainer,
                tint = AudiophileOnPrimaryContainer,
            )
        }
    }
}

@Composable
private fun BandChip(
    number: Int,
    band: EqBand,
    isSelected: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val frequency = EqValueText.shortFrequency(band.frequencyHz, LocalConfiguration.current.locales[0])
    val label = stringResource(
        if (band.isEnabled) R.string.equalizer_band_label else R.string.equalizer_band_label_off,
        number,
        frequency,
    )
    val shape = RoundedCornerShape(EqualizerTokens.ChipCorner)
    val content = when {
        isSelected -> AudiophileBlack
        band.isEnabled -> AudiophileOnSurface
        else -> LossyGrey
    }
    Column(
        modifier = modifier
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .clip(shape)
            .background(if (isSelected) AudiophileOnSurface else EqualizerTokens.CardFill)
            .border(1.dp, if (isSelected) AudiophileOnSurface else EqualizerTokens.Hairline, shape)
            .clickable { onSelect(band.id) }
            .clearAndSetSemantics {
                contentDescription = label
                selected = isSelected
                role = Role.Button
                onClick {
                    onSelect(band.id)
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = number.toString(),
            color = content,
            fontSize = EqualizerTokens.ChipNumberSize,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = frequency,
            color = content,
            fontSize = EqualizerTokens.ChipFrequencySize,
            fontFamily = EditorialRobotoMono,
            textDecoration = if (band.isEnabled) null else TextDecoration.LineThrough,
            maxLines = 1,
            softWrap = false,
        )
    }
}
