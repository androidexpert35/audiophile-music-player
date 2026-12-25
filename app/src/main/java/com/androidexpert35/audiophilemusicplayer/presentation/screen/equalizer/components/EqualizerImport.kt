package com.androidexpert35.audiophilemusicplayer.presentation.screen.equalizer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqLimits
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqParseResult
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.EqPreamp
import com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq.ParametricEqParser
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileBlack
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSurfaceContainerHigh
import com.androidexpert35.audiophilemusicplayer.presentation.theme.EditorialRobotoMono
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqSheet
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer.EqValueText

/**
 * The import sheet: the file's text, editable so that a curve can also be pasted, with what the
 * parser makes of it.
 */
@Composable
internal fun EqualizerImport(
    sheet: EqSheet.Import,
    onCancel: () -> Unit,
    onImport: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable(sheet.text) { mutableStateOf(sheet.text) }
    val result = remember(text) { ParametricEqParser.parse(text) }
    val canImport = result is EqParseResult.Success
    val info = when {
        sheet.isUnreadable && text.isEmpty() -> stringResource(R.string.equalizer_import_unreadable)
        result is EqParseResult.Success -> importSummary(result)
        result is EqParseResult.TooManyBands ->
            stringResource(R.string.equalizer_import_too_many, result.count, EqLimits.MAX_BANDS)
        else -> stringResource(R.string.equalizer_import_no_bands)
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = stringResource(R.string.equalizer_import_title),
            color = AudiophileOnSurface,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
        )
        Text(
            text = stringResource(R.string.equalizer_import_description),
            color = AudiophileOnSurfaceVariant,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )
        EqualizerTextInput(
            value = text,
            onValueChange = { text = it },
            label = stringResource(R.string.equalizer_import_content),
            placeholder = stringResource(R.string.equalizer_import_content),
            isSingleLine = false,
            textStyle = TextStyle(fontSize = 12.sp, lineHeight = 19.sp, fontFamily = EditorialRobotoMono),
            modifier = Modifier.fillMaxWidth().height(190.dp),
        )
        Text(
            text = info,
            color = if (canImport) AudiophilePrimary else EqualizerTokens.ClipWarning,
            fontSize = EqualizerTokens.LabelSize,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EqualizerPillButton(
                text = stringResource(R.string.equalizer_cancel),
                onClick = onCancel,
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            )
            EqualizerPillButton(
                text = stringResource(R.string.equalizer_import),
                onClick = { onImport(text) },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
                isEnabled = canImport,
                fill = if (canImport) AudiophilePrimary else AudiophileSurfaceContainerHigh,
                contentColor = if (canImport) AudiophileBlack else AudiophileOnSurface,
            )
        }
    }
}

@Composable
private fun importSummary(result: EqParseResult.Success): String {
    val count = result.curve.bands.size
    val bands = pluralStringResource(R.plurals.equalizer_import_recognised, count, count)
    val preamp = result.curve.preamp as? EqPreamp.Manual ?: return bands
    val value = EqValueText.signedDb(preamp.db.toDouble(), LocalConfiguration.current.locales[0])
    return bands + " · " + stringResource(R.string.equalizer_import_preamp, value)
}
