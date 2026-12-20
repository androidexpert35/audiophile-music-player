package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurface
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.MotionTokens

/**
 * Icon-only shell navigation with a moving translucent selection indicator.
 *
 * @param currentRoute Active navigation route.
 * @param isPlayerOpen Whether the now-playing overlay is visible.
 * @param onDestinationSelected Callback when the user selects a destination.
 * @param modifier Modifier for the row.
 */
@Composable
fun AppBottomNavBar(
    currentRoute: String?,
    isPlayerOpen: Boolean,
    onDestinationSelected: (BottomNavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = ShellEditorialTokens
    val selected = when {
        isPlayerOpen || currentRoute == BottomNavDestination.LIBRARY.route ||
            currentRoute?.startsWith(AppRoutes.AlbumOverview.routeDefinition.baseRoute) == true ||
            currentRoute?.startsWith(AppRoutes.ArtistDescription.routeDefinition.baseRoute) == true ||
            currentRoute?.startsWith(AppRoutes.PlaylistOverview.routeDefinition.baseRoute) == true ->
            BottomNavDestination.LIBRARY
        currentRoute in AppRoutes.settingsRoutes -> BottomNavDestination.SETTINGS
        else -> BottomNavDestination.entries.firstOrNull { it.route == currentRoute }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(tokens.TabHeight)) {
        val columnWidth = maxWidth / BottomNavDestination.entries.size
        val targetOffset = columnWidth * ((selected?.ordinal ?: 0) + 0.5f) - tokens.DropletWidth / 2
        if (selected != null) {
            val offset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = tween(MotionTokens.DurationMedium, easing = MotionTokens.EasingStandard),
                label = "tab droplet",
            )
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = offset)
                    .size(tokens.DropletWidth, tokens.DropletHeight)
                    .drawWithCache {
                        val radius = CornerRadius(tokens.DropletCorner.toPx())
                        val outer = Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), radius)) }
                        val shifted = Path().apply {
                            addRoundRect(
                                RoundRect(Rect(0f, tokens.DropletHighlight.toPx(), size.width, size.height + tokens.DropletHighlight.toPx()), radius)
                            )
                        }
                        val highlight = Path.combine(PathOperation.Difference, outer, shifted)
                        onDrawBehind {
                            drawPath(outer, AudiophileOnSurface.copy(alpha = tokens.DropletAlpha))
                            drawPath(highlight, Color.White.copy(alpha = tokens.DropletHighlightAlpha))
                        }
                    }
            )
        }

        Row(Modifier.fillMaxWidth().fillMaxHeight().selectableGroup()) {
            BottomNavDestination.entries.forEach { destination ->
                val isSelected = destination == selected
                val tint by animateColorAsState(
                    if (isSelected) AudiophilePrimary else AudiophileOnSurfaceVariant,
                    animationSpec = tween(MotionTokens.DurationShort),
                    label = "tab tint",
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight().selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onDestinationSelected(destination) },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(destination.iconRes),
                        contentDescription = stringResource(destination.labelRes),
                        tint = tint,
                        modifier = Modifier.size(tokens.TabIcon),
                    )
                }
            }
        }
    }
}
