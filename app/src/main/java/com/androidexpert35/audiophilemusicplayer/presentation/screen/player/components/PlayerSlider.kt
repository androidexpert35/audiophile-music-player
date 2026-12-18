package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Keeps the entire track touchable while drawing a thin, continuous progress line. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val state = remember { SliderState() }
    state.value = value.coerceIn(0f, 1f)
    Slider(
        state = state,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        thumb = {},
        track = {
            Box(
                Modifier.fillMaxWidth().height(6.dp)
                    .background(Color.White.copy(alpha = 0.32f), CircleShape)
            ) {
                Box(
                    Modifier.fillMaxWidth(state.value).height(6.dp)
                        .background(Color.White.copy(alpha = if (enabled) 1f else 0.4f), CircleShape)
                )
            }
        }
    )
}
