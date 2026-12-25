package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqBand
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqFilterType
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnPrimaryContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimaryContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.LossyGrey
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqGraphGeometry
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqParameter
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqSliderMapping
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqValueText
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqualizerUiEvent
import kotlin.math.roundToInt

/**
 * The selected band: filter type, on/off, delete, and frequency, gain and Q. Without bands it
 * explains how to add the first one.
 */
@Composable
internal fun EqualizerBandCard(
    band: EqBand?,
    onEvent: (EqualizerUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(EqualizerTokens.CardCorner)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = EqualizerTokens.CardMinHeight)
            .background(EqualizerTokens.CardFill, shape)
            .border(1.dp, EqualizerTokens.Hairline, shape)
            .padding(EqualizerTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        if (band == null) {
            EmptyCurve()
        } else {
            FilterRow(band, onEvent)
            BandValues(band, onEvent)
        }
    }
}

@Composable
private fun EmptyCurve() {
    Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.equalizer_flat_title),
            color = AudiophileOnSurface,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.equalizer_flat_body),
            color = AudiophileOnSurfaceVariant,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )
    }
}

@Composable
private fun FilterRow(band: EqBand, onEvent: (EqualizerUiEvent) -> Unit) {
    val group = stringResource(R.string.equalizer_type_group)
    val activeLabel = stringResource(R.string.equalizer_band_active)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .background(EqualizerTokens.SegmentFill, RoundedCornerShape(EqualizerTokens.ChipCorner))
                .semantics { contentDescription = group },
        ) {
            EqFilterType.entries.forEach { type ->
                TypeSegment(
                    type = type,
                    isSelected = type == band.type,
                    onClick = { onEvent(EqualizerUiEvent.SetType(type)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        EqualizerIconButton(
            icon = EqualizerIcons.Power,
            contentDescription = activeLabel,
            onClick = { onEvent(EqualizerUiEvent.ToggleBandEnabled) },
            shape = RoundedCornerShape(EqualizerTokens.ChipCorner),
            tint = if (band.isEnabled) AudiophilePrimary else LossyGrey,
            modifier = Modifier
                .width(44.dp)
                .semantics { toggleableState = ToggleableState(band.isEnabled) },
        )
        EqualizerIconButton(
            icon = EqualizerIcons.Trash,
            contentDescription = stringResource(R.string.equalizer_delete_band),
            onClick = { onEvent(EqualizerUiEvent.DeleteBand) },
            shape = RoundedCornerShape(EqualizerTokens.ChipCorner),
            tint = AudiophileOnSurfaceVariant,
            modifier = Modifier.width(44.dp),
        )
    }
}

@Composable
private fun TypeSegment(
    type: EqFilterType,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (short, long) = when (type) {
        EqFilterType.PEAK -> R.string.equalizer_type_peak to R.string.equalizer_type_peak_cd
        EqFilterType.LOW_SHELF -> R.string.equalizer_type_low to R.string.equalizer_type_low_cd
        EqFilterType.HIGH_SHELF -> R.string.equalizer_type_high to R.string.equalizer_type_high_cd
        EqFilterType.HIGH_PASS -> R.string.equalizer_type_hp to R.string.equalizer_type_hp_cd
        EqFilterType.LOW_PASS -> R.string.equalizer_type_lp to R.string.equalizer_type_lp_cd
    }
    val description = stringResource(long)
    val content = if (isSelected) AudiophileOnPrimaryContainer else AudiophileOnSurfaceVariant
    Column(
        modifier = modifier
            .heightIn(min = LocalMinimumInteractiveComponentSize.current)
            .clip(RoundedCornerShape(EqualizerTokens.ChipCorner))
            .background(if (isSelected) AudiophilePrimaryContainer else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                selected = isSelected
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(EqualizerIcons.of(type), contentDescription = null, tint = content)
        Text(
            text = stringResource(short),
            color = content,
            fontSize = EqualizerTokens.TypeTextSize,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun BandValues(band: EqBand, onEvent: (EqualizerUiEvent) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val hasGain = EqGraphGeometry.hasGain(band.type)
    val finish = { onEvent(EqualizerUiEvent.GestureEnded) }
    fun commit(parameter: EqParameter) = { text: String ->
        onEvent(EqualizerUiEvent.TypeValue(band.id, parameter, text))
    }
    Column {
        EqualizerParameterRow(
            label = stringResource(R.string.equalizer_frequency),
            unit = "Hz",
            fieldKey = band.id,
            text = band.frequencyHz.roundToInt().toString(),
            position = EqSliderMapping.frequencyPosition(band.frequencyHz),
            range = 0f..1f,
            isEnabled = true,
            onSlide = { onEvent(EqualizerUiEvent.SetFrequency(EqSliderMapping.frequencyAt(it))) },
            onSlideFinished = finish,
            onCommit = commit(EqParameter.FREQUENCY),
        )
        EqualizerParameterRow(
            label = stringResource(R.string.equalizer_gain),
            unit = "dB",
            fieldKey = band.id,
            text = if (hasGain) EqValueText.signedDb(band.gainDb.toDouble(), locale) else "—",
            position = band.gainDb,
            range = EqLimits.GAIN_DB,
            isEnabled = hasGain,
            onSlide = { onEvent(EqualizerUiEvent.SetGain((it * 10f).roundToInt() / 10f)) },
            onSlideFinished = finish,
            onCommit = commit(EqParameter.GAIN),
        )
        EqualizerParameterRow(
            label = stringResource(R.string.equalizer_q),
            unit = "",
            fieldKey = band.id,
            text = EqValueText.decimal(band.q.toDouble(), 2, locale),
            position = EqSliderMapping.qPosition(band.q),
            range = 0f..1f,
            isEnabled = true,
            onSlide = { onEvent(EqualizerUiEvent.SetQ(EqSliderMapping.qAt(it))) },
            onSlideFinished = finish,
            onCommit = commit(EqParameter.Q),
        )
    }
}
