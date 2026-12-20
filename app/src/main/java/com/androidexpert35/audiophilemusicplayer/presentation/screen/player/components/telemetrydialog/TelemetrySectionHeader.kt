package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import android.provider.Settings
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens

/** Test tag of the technical details disclosure row. */
internal const val TelemetryDisclosureTag = "telemetry_details_disclosure"

/**
 * Editorial section header of the sheet: 22 sp ExtraBold title followed by a hairline that
 * fills the 30 dp row. Local to the sheet so the Library `SectionHeader` keeps its look.
 *
 * @param title Section title.
 * @param modifier Optional [Modifier] for the row.
 */
@Composable
internal fun TelemetrySectionHeader(title: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = TelemetryEditorialTokens.SectionHeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.SectionHairlineGap),
    ) {
        SectionTitle(title, Modifier.weight(1f, fill = false).semantics { heading() })
        SectionHairline(Modifier.weight(1f))
    }
}

/**
 * Collapsible section: the header row (title, hairline, chevron) is one button that
 * toggles [content]. The expansion animates with the app's short motion token, and
 * appears at once when the user removed animations.
 *
 * @param title Section title.
 * @param modifier Optional [Modifier] for the section column.
 * @param initiallyExpanded Whether the section starts open.
 * @param content Body shown while expanded.
 */
@Composable
internal fun TelemetryDisclosure(
    title: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val reduceMotion = rememberReduceMotion()
    val stateText = stringResource(if (expanded) R.string.telemetry_details_expanded else R.string.telemetry_details_collapsed)
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TelemetryEditorialTokens.DisclosureMinHeight)
                .testTag(TelemetryDisclosureTag)
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics(mergeDescendants = true) {
                    heading()
                    stateDescription = stateText
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TelemetryEditorialTokens.SectionHairlineGap),
        ) {
            // The title only takes what is left after the chevron, so large fonts wrap it
            // instead of pushing the open/closed cue out of the row.
            SectionTitle(title, Modifier.weight(1f, fill = false))
            SectionHairline(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = AudiophileOnSurfaceVariant,
                modifier = Modifier
                    .size(TelemetryEditorialTokens.ChevronSize)
                    .rotate(if (expanded) 180f else 0f),
            )
        }
        val duration = MotionTokens.DurationShort
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduceMotion) EnterTransition.None
                else fadeIn(tween(duration)) + expandVertically(tween(duration)),
            exit = if (reduceMotion) ExitTransition.None
                else fadeOut(tween(duration)) + shrinkVertically(tween(duration)),
        ) {
            Column {
                Spacer(Modifier.height(TelemetryEditorialTokens.DetailsBodyTopGap))
                content()
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = telemetryTextStyle(
            TelemetryEditorialTokens.SectionTitleSize,
            TelemetryEditorialTokens.SectionTitleLineHeight,
            FontWeight.ExtraBold,
            TelemetryEditorialTokens.SectionTitleLetterSpacing,
        ),
        color = AudiophileOnSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun SectionHairline(modifier: Modifier = Modifier) {
    Spacer(
        modifier
            .height(TelemetryEditorialTokens.StrokeWidth)
            .background(TelemetryEditorialTokens.Hairline),
    )
}

/** Whether the user removed animations (animator duration scale 0), read once per composition. */
@Composable
private fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    return remember(context, isInspection) {
        !isInspection && Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}
