package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.*
import com.androidexpert35.audiophilemusicplayer.presentation.theme.*
import com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.library.LibrarySortOrder

/** Opens the sort and view controls while keeping the toolbar label stable. */
@Composable
internal fun LibrarySortMenuLabel(
    sortOrder: LibrarySortOrder,
    isGridView: Boolean,
    onSetSortOrder: (LibrarySortOrder) -> Unit,
    onToggleViewMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val description = stringResource(R.string.cd_library_sort, sortOrder.toShortLabel())
    BoxWithConstraints(modifier,contentAlignment=Alignment.CenterEnd) {
        val t = EditorialMenuTokens
        val label = stringResource(R.string.editorial_sort)
        val labelStyle = editorialMenuTextStyle(14.sp,20.sp,FontWeight.SemiBold)
        val measured = rememberTextMeasurer().measure(label,style=labelStyle,maxLines=1)
        val required = with(LocalDensity.current) { measured.size.width.toDp() } + t.SortPadding + t.SortLeadingPadding + t.SortGap + t.SortIcon
        val compact = maxWidth < maxOf(required,t.SortMinWidth)
        SortPill(progress.value, compact, description, { expanded = true },
            Modifier.onGloballyPositioned { coordinates ->
                val origin = coordinates.localToScreen(androidx.compose.ui.geometry.Offset.Zero)
                anchor = Rect(origin.x, origin.y, origin.x + coordinates.size.width, origin.y + coordinates.size.height)
            })
        if (expanded) {
            EditorialPopover(anchor, progress, EditorialMenuTokens.SortWidth, { expanded = false }, "sort-open",
                trigger = { SortPill(progress.value, compact, description, {}) }) { close ->
                SortMenuContent(sortOrder,isGridView,{ close { onSetSortOrder(it) } },
                    { grid -> close { if (grid != isGridView) onToggleViewMode() } })
            }
        }
    }
}

/** Draws the toolbar's sort trigger; [open] runs from 0 (closed) to 1 (opened, arrow up). */
@Composable
internal fun SortPill(open: Float, compact: Boolean, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = EditorialMenuTokens
    val shape = RoundedCornerShape(t.SortHeight / 2)
    val color = lerp(AudiophileOnSurface, AudiophilePrimary, open)
    Row(modifier.testTag("editorial-sort").height(t.SortHeight).then(if (compact) Modifier.width(t.SortHeight) else Modifier.widthIn(min=t.SortMinWidth))
        .clip(shape).background(t.SortOpenFill.copy(alpha = open))
        .border(t.Stroke, lerp(t.PillOutline, AudiophilePrimary.copy(alpha = .55f), open),shape)
        .clickable(role = Role.DropdownList,onClick=onClick).semantics { contentDescription = description }
        .padding(start=if(compact) 0.dp else t.SortLeadingPadding,end=if(compact) 0.dp else t.SortPadding),
        horizontalArrangement=Arrangement.spacedBy(t.SortGap, Alignment.CenterHorizontally),
        verticalAlignment=Alignment.CenterVertically) {
        if (!compact) Text(stringResource(R.string.editorial_sort),style=editorialMenuTextStyle(14.sp,20.sp,FontWeight.SemiBold),color=color,maxLines=1)
        Icon(EditorialMenuIcons.Down,null,Modifier.size(t.SortIcon).graphicsLayer { rotationZ = 180f * open },tint=color)
    }
}

/** Draws sorting choices and the two mutually exclusive layout choices. */
@Composable
internal fun SortMenuContent(sortOrder: LibrarySortOrder,isGridView: Boolean,onSort:(LibrarySortOrder)->Unit,onView:(Boolean)->Unit) {
    val t=EditorialMenuTokens
    Text(stringResource(R.string.editorial_sort_by),Modifier.padding(start=t.SortInset,top=8.dp,bottom=6.dp),color=AudiophileOnSurfaceVariant,style=editorialMenuTextStyle(12.sp,14.sp,FontWeight.Medium))
    listOf(LibrarySortOrder.ALPHABETICAL,LibrarySortOrder.RECENTLY_ADDED,LibrarySortOrder.RECENTLY_PLAYED).forEach { order ->
        val selected=order==sortOrder
        Row(Modifier.fillMaxWidth().heightIn(min=t.ButtonHeight).clip(RoundedCornerShape(t.SortRadius))
            .background(if(selected) AudiophilePrimary.copy(alpha=.08f) else androidx.compose.ui.graphics.Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = { onSort(order) }).padding(horizontal=t.SortInset),
            verticalAlignment=Alignment.CenterVertically) {
            Text(order.toShortLabel(),Modifier.weight(1f),style=editorialMenuTextStyle(15.sp,18.sp,if(selected) FontWeight.Bold else FontWeight.Medium),color=if(selected) AudiophilePrimary else AudiophileOnSurface)
            if(selected) Icon(EditorialMenuIcons.Check,null,Modifier.size(18.dp),tint=AudiophilePrimary)
        }
    }
    HorizontalDivider(Modifier.padding(vertical=8.dp,horizontal=8.dp),color=t.Hairline)
    Text(stringResource(R.string.editorial_view),Modifier.padding(start=t.SortInset,bottom=10.dp),style=editorialMenuTextStyle(12.sp,14.sp,FontWeight.Medium),color=AudiophileOnSurfaceVariant)
    Row(Modifier.selectableGroup().padding(horizontal=4.dp).padding(bottom=2.dp).clip(RoundedCornerShape(24.dp)).background(AudiophileBlack.copy(alpha=.45f)).padding(4.dp), horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        listOf(false,true).forEach { grid ->
            val selected=grid==isGridView
            val color=if(selected) AudiophileBlack else AudiophileOnSurfaceVariant
            Row(Modifier.weight(1f).heightIn(min=40.dp).clip(RoundedCornerShape(20.dp))
                .background(if(selected) AudiophileOnSurface else androidx.compose.ui.graphics.Color.Transparent)
                .selectable(selected = selected, role = Role.RadioButton, onClick = { onView(grid) }),horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically) {
                Icon(if(grid) EditorialMenuIcons.Grid else EditorialMenuIcons.List,null,Modifier.size(17.dp),tint=color)
                Text(stringResource(if(grid) R.string.editorial_grid else R.string.editorial_list),style=editorialMenuTextStyle(13.sp,15.sp,FontWeight.SemiBold),color=color)
            }
        }
    }
}

/** Sort label as the Editorial design words it ("Titolo A–Z" for the alphabetical order). */
@Composable
private fun LibrarySortOrder.toShortLabel(): String = when (this) {
    LibrarySortOrder.ALPHABETICAL -> stringResource(R.string.library_sort_title_a_z)
    LibrarySortOrder.RECENTLY_ADDED -> stringResource(R.string.library_sort_recently_added)
    LibrarySortOrder.RECENTLY_PLAYED -> stringResource(R.string.library_sort_recently_played)
}

@Preview(showBackground = true, backgroundColor = 0xFF090B10, name = "LibrarySortMenuLabel – list")
@Composable
private fun LibrarySortMenuLabelPreview() {
    AudiophileMusicPlayerTheme {
        LibrarySortMenuLabel(
            sortOrder = LibrarySortOrder.ALPHABETICAL,
            isGridView = false,
            onSetSortOrder = {},
            onToggleViewMode = {},
        )
    }
}
