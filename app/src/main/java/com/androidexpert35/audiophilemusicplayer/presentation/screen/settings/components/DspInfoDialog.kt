package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.annotation.StringRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*

/** Explains the engine's processing steps and when the source bypasses them. */
@Composable
internal fun DspInfoDialog(
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
    onDismiss: () -> Unit,
) {
    val text=stringResource(bodyRes)
    val blocks=remember(text){ DspInfoBodyParser.parse(text) }
    EditorialContentSheet(onDismiss,"dsp-info",fallbackFirst=EditorialMenuTokens.DspTeal,
        fallbackSecond=EditorialMenuTokens.Navy) { close ->
        DspInfoContent(stringResource(titleRes),blocks,{close {}})
    }
}

/** Draws the engine title, introduction, numbered processing stages and bypass conditions. */
@Composable
internal fun DspInfoContent(title: String, blocks: List<DspInfoBodyBlock>, onDismiss: () -> Unit) {
    val t=EditorialMenuTokens
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_dsp_how_it_works),style=editorialMenuTextStyle(13.sp,15.sp,FontWeight.SemiBold),color=AudiophilePrimary)
            Spacer(Modifier.height(2.dp))
            Text(title,style=editorialMenuTextStyle(t.SheetTitleSize,t.SheetTitleLine,FontWeight.ExtraBold,t.SheetTitleTracking),color=AudiophileOnSurface)
        }
        EditorialCircleButton(EditorialMenuIcons.Close,stringResource(R.string.action_close),onDismiss)
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top=20.dp,bottom=20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        var afterSteps=false
        blocks.forEach { block ->
            when(block) {
                is DspInfoBodyBlock.Paragraph -> {
                    if(afterSteps) {
                        Spacer(Modifier.height(10.dp))
                        EditorialSectionHeader(stringResource(R.string.editorial_dsp_when))
                        afterSteps=false
                    }
                    Text(block.text,style=editorialMenuTextStyle(14.sp,21.sp),color=AudiophileOnSurfaceVariant)
                }
                is DspInfoBodyBlock.BulletList -> {
                    Spacer(Modifier.height(10.dp))
                    EditorialSectionHeader(stringResource(R.string.editorial_dsp_what))
                    block.items.forEachIndexed { index,item ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.width(t.DspStep),horizontalAlignment=Alignment.CenterHorizontally) {
                                Box(Modifier.size(t.DspStep).border(t.Stroke,AudiophilePrimary.copy(alpha=.55f),CircleShape),contentAlignment=Alignment.Center) {
                                    Text((index+1).toString(),style=editorialMenuTextStyle(12.sp,16.sp,mono=true),color=AudiophilePrimary)
                                }
                                if(index<block.items.lastIndex) Spacer(Modifier.width(2.dp).weight(1f).background(AudiophilePrimary.copy(alpha=.35f)))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(item,style=editorialMenuTextStyle(15.sp,21.sp),color=AudiophileOnSurface)
                                if(index<block.items.lastIndex) HorizontalDivider(Modifier.padding(top=16.dp),color=t.Hairline)
                            }
                        }
                    }
                    afterSteps=true
                }
            }
        }
    }
}
