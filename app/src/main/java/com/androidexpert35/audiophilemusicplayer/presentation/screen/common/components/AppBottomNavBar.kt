/*
 * The three-layer droplet tab bar below is adapted from Kyant0/AndroidLiquidGlass
 * (catalog/components/LiquidBottomTabs.kt). Copyright Kyant. Licensed under the
 * Apache License, Version 2.0: http://www.apache.org/licenses/LICENSE-2.0
 */
package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.DampedDragAnimation
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.DragOutcome
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.InteractiveHighlight
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.LiquidGlassTokens
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.capsuleSheen
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

// Sizes are tuned for OEM skins (ColorOS, One UI) that ship a larger default display
// size than Pixels: a compact, iOS-like bar instead of slot-filling pills.

/** Height of one tab slot. */
private val TabHeight = 52.dp

/** Horizontal inset between the bar edge and the first/last slot. */
private val TabRowInset = 4.dp

/** Tab icon size. */
private val TabIconSize = 24.dp

/** Resting height of the selection droplet. */
private val DropletHeight = 46.dp

/** Widest the droplet gets; narrower slots use the slot width minus [DropletSlotInset]. */
private val DropletMaxWidth = 88.dp

/** Gap kept between the droplet and its slot edges on narrow bars. */
private val DropletSlotInset = 6.dp

/** Droplet size when pressed, relative to its resting size: a gentle swell, not a balloon. */
private const val DropletPressedScale = 1.28f

/** Maximum rubber-band offset of the bar while the droplet is dragged. */
private val MaxRubberBand = 4.dp

/**
 * Liquid Glass bottom navigation, rendered inside the glass [ShellBottomPanel].
 *
 * The selected destination is marked by a glass **droplet** (iOS 26 style):
 * - at rest it is a soft translucent pill showing the accent-tinted icon;
 * - when pressed it swells out of the bar, wobbles, and turns into a clear lens that
 *   **refracts** the screen content underneath, with chromatic dispersion at its rim;
 * - it can be **dragged** across the bar — it follows the finger with a spring,
 *   stretches with velocity, and snaps to the nearest slot on release, which navigates
 *   there. While dragging, the bar itself leans a few dp toward the finger.
 *
 * Tapping any destination (including the active one, from one of its sub-pages)
 * navigates; the droplet then glides to the new slot once the route changes. A drag the
 * system cancels never navigates. All effects use AGSL `RuntimeShader`s, available on
 * every device this app supports (minSdk 33).
 *
 * The droplet ignores the now-playing overlay: the player covers the bar, and keeping
 * the droplet on the real route avoids a visible glide when the player is dismissed.
 *
 * @param backdrop The screen content captured behind the shell (sampled by the glass).
 * @param currentRoute The currently active navigation route, used to resolve the selection.
 * @param onDestinationSelected Callback emitted when the user taps or drags to a destination.
 * @param modifier Optional [Modifier] applied to the root container.
 */
@Composable
fun AppBottomNavBar(
    backdrop: Backdrop,
    currentRoute: String?,
    onDestinationSelected: (BottomNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val destinations = BottomNavDestination.entries
    val tabsCount = destinations.size
    val selectedIndex = destinations.indexOfFirst { it.isSelected(currentRoute) }

    val accentColor = MaterialTheme.colorScheme.primary
    val selectionSheen = remember(accentColor) { capsuleSheen(accentColor) }
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant
    val glassTint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = LiquidGlassTokens.TintAlpha)

    // Accent-tinted copy of the tab row, exported as a backdrop so the droplet "sees"
    // highlighted icons through its lens.
    val tabsBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(TabHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val maxWidthPx = constraints.maxWidth.toFloat()
        val insetPx = with(density) { TabRowInset.toPx() }
        val tabWidthPx = (maxWidthPx - 2 * insetPx) / tabsCount
        val dropletWidthPx = with(density) {
            minOf(DropletMaxWidth.toPx(), tabWidthPx - 2 * DropletSlotInset.toPx())
                .coerceAtLeast(DropletHeight.toPx())
        }
        val dropletWidth = with(density) { dropletWidthPx.toDp() }
        val lastIndex = (tabsCount - 1).toFloat()

        val animationScope = rememberCoroutineScope()
        val currentOnDestinationSelected by rememberUpdatedState(onDestinationSelected)
        val currentSelectedIndex by rememberUpdatedState(selectedIndex)
        val latestRoute by rememberUpdatedState(currentRoute)
        val latestTabWidthPx by rememberUpdatedState(tabWidthPx)
        val latestIsLtr by rememberUpdatedState(isLtr)

        // Rubber-band offset of the whole bar while the droplet is dragged.
        val overscrollAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, maxWidthPx) {
            derivedStateOf {
                val fraction = (overscrollAnimation.value / maxWidthPx).fastCoerceIn(-1f, 1f)
                with(density) { MaxRubberBand.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
            }
        }

        var restingIndex by remember { mutableIntStateOf(selectedIndex.coerceAtLeast(0)) }
        var hasResolvedSelection by remember { mutableStateOf(selectedIndex >= 0) }

        // One instance for the bar's lifetime; size/direction are read through updated state.
        val dampedDragAnimation = remember(animationScope, tabsCount) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = restingIndex.toFloat(),
                valueRange = 0f..lastIndex,
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = DropletPressedScale,
                onDragStarted = {},
                onDragStopped = { outcome ->
                    animationScope.launch {
                        overscrollAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                    if (outcome == DragOutcome.Cancel) {
                        animateToValue(restingIndex.toFloat())
                        return@DampedDragAnimation
                    }
                    val target = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    restingIndex = target
                    animateToValue(target.toFloat())
                    val destination = destinations[target]
                    val switchesTab = target != currentSelectedIndex
                    val returnsToTabRoot = outcome == DragOutcome.Tap && latestRoute != destination.route
                    if (switchesTab || returnsToTabRoot) {
                        currentOnDestinationSelected(destination)
                    }
                },
                onDrag = { _, dragAmount ->
                    val direction = if (latestIsLtr) 1f else -1f
                    updateValue(
                        (targetValue + dragAmount.x / latestTabWidthPx * direction)
                            .fastCoerceIn(0f, lastIndex)
                    )
                    animationScope.launch {
                        overscrollAnimation.snapTo(overscrollAnimation.value + dragAmount.x)
                    }
                }
            )
        }

        // Route changed (tap, back press, deep link): glide the droplet to the new slot.
        // The very first resolved selection snaps, so launch/restore never animates.
        LaunchedEffect(selectedIndex, dampedDragAnimation) {
            if (selectedIndex < 0 || selectedIndex == restingIndex && hasResolvedSelection) return@LaunchedEffect
            restingIndex = selectedIndex
            if (hasResolvedSelection) {
                dampedDragAnimation.animateToValue(selectedIndex.toFloat())
            } else {
                hasResolvedSelection = true
                dampedDragAnimation.snapToValue(selectedIndex.toFloat())
            }
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    val center = insetPx + (dampedDragAnimation.value + 0.5f) * latestTabWidthPx
                    Offset(
                        x = (if (latestIsLtr) center else size.width - center) + panelOffset,
                        y = size.height / 2f
                    )
                }
            )
        }

        // 1) Hidden, accent-tinted glass row → recorded into [tabsBackdrop] only.
        //    Same material as the panel so the droplet shows no seam at rest.
        Row(
            modifier = Modifier
                .clearAndSetSemantics {}
                .alpha(0f)
                .layerBackdrop(tabsBackdrop)
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        vibrancy()
                        blur(LiquidGlassTokens.PanelBlur.toPx())
                        lens(24.dp.toPx() * progress, 24.dp.toPx() * progress)
                    },
                    highlight = {
                        Highlight.Default.copy(alpha = dampedDragAnimation.pressProgress)
                    },
                    shadow = null,
                    onDrawSurface = { drawRect(glassTint) }
                )
                .then(interactiveHighlight.modifier)
                .fillMaxWidth()
                .height(TabHeight)
                .padding(horizontal = TabRowInset)
                .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabIcons(
                destinations = destinations,
                tint = accentColor,
                scale = { lerp(1f, 1.2f, dampedDragAnimation.pressProgress) },
                onClick = null
            )
        }

        // 2) Visible, clickable row of icons sitting on the panel glass.
        Row(
            modifier = Modifier
                .graphicsLayer { translationX = panelOffset }
                .fillMaxWidth()
                .height(TabHeight)
                .padding(horizontal = TabRowInset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabIcons(
                destinations = destinations,
                tint = iconColor,
                scale = { 1f },
                selectedIndex = selectedIndex,
                onClick = { index -> currentOnDestinationSelected(destinations[index]) }
            )
        }

        // 3) The draggable glass droplet marking the selection: a compact capsule centred
        //    in its slot (not filling it), like the iOS 26 tab bar.
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val slotStart = dampedDragAnimation.value * tabWidthPx
                    val centeredStart = insetPx + slotStart + (tabWidthPx - dropletWidthPx) / 2f
                    translationX = if (isLtr) {
                        centeredStart + panelOffset
                    } else {
                        maxWidthPx - centeredStart - dropletWidthPx + panelOffset
                    }
                }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            refractionHeight = 10.dp.toPx() * progress,
                            refractionAmount = 14.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        Highlight.Default.copy(alpha = lerp(0.52f, 1f, dampedDragAnimation.pressProgress))
                    },
                    shadow = {
                        Shadow(alpha = dampedDragAnimation.pressProgress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 6.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        // Stretch along the drag direction, squash across it.
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        // Fade the resting sheen into the existing moving lens.
                        drawRect(selectionSheen, alpha = 1f - progress)
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    }
                )
                .size(width = dropletWidth, height = DropletHeight)
        )
    }
}

/**
 * Whether this destination is the active one for [currentRoute].
 *
 * LIBRARY stays selected on catalogue sub-pages (album / artist / playlist / facet tracks).
 */
private fun BottomNavDestination.isSelected(currentRoute: String?): Boolean =
    when (this) {
        BottomNavDestination.LIBRARY ->
            currentRoute == route || listOf(
                AppRoutes.AlbumOverview,
                AppRoutes.ArtistDescription,
                AppRoutes.PlaylistOverview,
                AppRoutes.LibraryFacetTracks
            ).any { currentRoute?.startsWith(it.routeDefinition.baseRoute) == true }
        BottomNavDestination.SETTINGS -> currentRoute in AppRoutes.settingsRoutes
        else -> currentRoute == route
    }

/**
 * One equally weighted icon slot per destination.
 *
 * @param scale Read in the draw phase so the press swell never recomposes.
 * @param selectedIndex Index of the active destination, exposed to accessibility.
 * @param onClick Null for the hidden decorative row (no touch handling, no semantics).
 */
@Composable
private fun RowScope.TabIcons(
    destinations: List<BottomNavDestination>,
    tint: Color,
    scale: () -> Float,
    onClick: ((index: Int) -> Unit)?,
    selectedIndex: Int = -1
) {
    destinations.forEachIndexed { index, destination ->
        val label = stringResource(destination.labelRes)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(Capsule())
                .then(
                    if (onClick != null) {
                        Modifier
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                role = Role.Tab,
                                onClickLabel = label,
                                onClick = { onClick(index) }
                            )
                            .semantics { selected = index == selectedIndex }
                    } else {
                        Modifier
                    }
                )
                .graphicsLayer {
                    val s = scale()
                    scaleX = s
                    scaleY = s
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = if (onClick != null) label else null,
                tint = tint,
                modifier = Modifier.size(TabIconSize)
            )
        }
    }
}
