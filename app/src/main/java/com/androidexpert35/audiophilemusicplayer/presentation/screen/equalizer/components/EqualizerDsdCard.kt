package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant

/** Why the equalizer does nothing while DSD goes straight to the DAC. */
@Composable
internal fun EqualizerDsdCard(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(EqualizerTokens.CardCorner)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EqualizerTokens.CardFill, shape)
            .border(1.dp, EqualizerTokens.Hairline, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.equalizer_dsd_title),
            color = AudiophileOnSurface,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        listOf(R.string.equalizer_dsd_body, R.string.equalizer_dsd_note).forEach {
            Text(stringResource(it), color = AudiophileOnSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}
