package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface

/**
 * The thin slider of the equalizer: a plain track, since zero is not at its start for most values
 * and a filled part would suggest an amount.
 *
 * @param value Current position within [valueRange].
 * @param onValueChange Receives every position while sliding.
 * @param onValueChangeFinished Called once when the finger lifts.
 * @param valueRange Range of the slider.
 * @param isEnabled Whether the value can be changed.
 * @param modifier Layout and semantics.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EqualizerSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    // Only the state-based overload has slots for the thumb and the track. The state mirrors the
    // value on each composition, as Slider(value) does.
    val span = valueRange.endInclusive - valueRange.start
    val fraction = (value - valueRange.start) / span
    val state = remember { SliderState(value = fraction) }
    state.value = fraction
    Slider(
        state = state,
        onValueChange = { onValueChange(valueRange.start + it * span) },
        onValueChangeFinished = onValueChangeFinished,
        enabled = isEnabled,
        thumb = { Box(Modifier.size(EqualizerTokens.SliderThumb).background(AudiophileOnSurface, CircleShape)) },
        track = {
            Box(
                Modifier.fillMaxWidth().height(EqualizerTokens.SliderTrack)
                    .background(EqualizerTokens.SliderTrackColor, CircleShape),
            )
        },
        modifier = modifier.alpha(if (isEnabled) 1f else EqualizerTokens.DisabledAlpha),
    )
}
