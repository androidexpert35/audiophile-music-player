package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnPrimaryContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimaryContainer
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqValueText

/**
 * Preamp value and slider, what the curve plus preamp means for clipping, and the Auto switch.
 *
 * @param preampDb Level change in use.
 * @param peakAfterPreampDb Highest point of the curve once the preamp is applied.
 * @param isAuto The preamp follows the curve; the slider is then disabled.
 */
@Composable
internal fun EqualizerPreampRow(
    preampDb: Double,
    peakAfterPreampDb: Double,
    isAuto: Boolean,
    onSlide: (Float) -> Unit,
    onSlideFinished: () -> Unit,
    onToggleAuto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val label = stringResource(R.string.equalizer_preamp)
    val value = EqValueText.signedDb(preampDb, locale) + " dB"
    val isOver = peakAfterPreampDb > 0.05
    val clip = when {
        isOver -> stringResource(
            R.string.equalizer_clip_over,
            EqValueText.decimal(peakAfterPreampDb, 1, locale),
        )
        peakAfterPreampDb > -0.1 -> stringResource(R.string.equalizer_clip_none)
        else -> stringResource(
            R.string.equalizer_clip_margin,
            EqValueText.decimal(-peakAfterPreampDb, 1, locale),
        )
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 13.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EqualizerTokens.RowGap),
    ) {
        Column(Modifier.width(EqualizerTokens.LabelWidth)) {
            Text(label, color = AudiophileOnSurfaceVariant, fontSize = EqualizerTokens.LabelSize)
            Text(
                text = value,
                color = AudiophileOnSurface,
                fontSize = EqualizerTokens.LabelSize,
                fontFamily = EditorialRobotoMono,
            )
        }
        Column(Modifier.weight(1f)) {
            Slider(
                value = preampDb.toFloat().coerceIn(EqLimits.PREAMP_DB),
                onValueChange = onSlide,
                onValueChangeFinished = onSlideFinished,
                valueRange = EqLimits.PREAMP_DB,
                enabled = !isAuto,
                colors = SliderDefaults.colors(thumbColor = AudiophilePrimary, activeTrackColor = AudiophilePrimary),
                modifier = Modifier.semantics {
                    contentDescription = label
                    stateDescription = value
                },
            )
            Text(
                text = clip,
                color = if (isOver) EqualizerTokens.ClipWarning else AudiophileOnSurfaceVariant,
                fontSize = EqualizerTokens.SmallTextSize,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        EqualizerPillButton(
            text = stringResource(R.string.equalizer_auto),
            onClick = onToggleAuto,
            shape = CircleShape,
            isPressed = isAuto,
            fill = if (isAuto) AudiophilePrimaryContainer else EqualizerTokens.CardFill,
            contentColor = if (isAuto) AudiophileOnPrimaryContainer else AudiophileOnSurface,
            modifier = Modifier.width(EqualizerTokens.AutoWidth),
        )
    }
}
