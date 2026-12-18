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
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.liquidglass.InteractiveHighlight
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

/** Height of one tab slot (and of the selection droplet). */
private val TabHeight = 56.dp

/** Horizontal inset between the bar edge and the first/last slot. */
private val TabRowInset = 4.dp

/**
 * Liquid Glass bottom navigation, rendered inside the glass [ShellBottomPanel].
 *
 * The selected destination is marked by a glass **droplet** (iOS 26 style):
 * - at rest it is a soft translucent pill showing the accent-tinted icon;
 * - when pressed it swells, wobbles, and turns into a clear lens that **refracts** the
 *   screen content underneath, with chromatic dispersion at its rim;
 * - it can be **dragged** across the bar — it follows the finger with a spring, stretches
 *   with velocity, and snaps to the nearest slot on release, which navigates there;
 * - dragging past the ends rubber-bands the whole bar.
 *
 * Tapping a destination navigates immediately; the droplet then glides to it once the
 * route changes. All effects use AGSL `RuntimeShader`s, available on every device this
 * app supports (minSdk 33).
 *
 * @param backdrop The screen content captured behind the shell (sampled by the glass).
 * @param currentRoute The currently active navigation route, used to resolve the selection.
 * @param isPlayerOpen Whether the now-playing overlay is visible; keeps
 *   [BottomNavDestination.LIBRARY] selected while the player is open.
 * @param onDestinationSelected Callback emitted when the user taps or drags to a destination.
 * @param modifier Optional [Modifier] applied to the root container.
 */
@Composable
fun AppBottomNavBar(
    backdrop: Backdrop,
    currentRoute: String?,
    isPlayerOpen: Boolean,
    onDestinationSelected: (BottomNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val destinations = BottomNavDestination.entries
    val tabsCount = destinations.size
    val selectedIndex = destinations.indexOfFirst { destination ->
        destination.isSelected(currentRoute = currentRoute, isPlayerOpen = isPlayerOpen)
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant
    val glassTint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.35f)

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
        val tabWidthPx = with(density) { (maxWidthPx - 2 * TabRowInset.toPx()) / tabsCount }
        val lastIndex = (tabsCount - 1).toFloat()

        val animationScope = rememberCoroutineScope()
        val currentOnDestinationSelected by rememberUpdatedState(onDestinationSelected)
        val currentSelectedIndex by rememberUpdatedState(selectedIndex)

        // Rubber-band offset of the whole bar when the droplet is dragged past an end.
        val overscrollAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, maxWidthPx) {
            derivedStateOf {
                val fraction = (overscrollAnimation.value / maxWidthPx).fastCoerceIn(-1f, 1f)
                with(density) { 4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
            }
        }

        var restingIndex by remember { mutableIntStateOf(selectedIndex.coerceAtLeast(0)) }

        val dampedDragAnimation = remember(animationScope, tabsCount, tabWidthPx, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = restingIndex.toFloat(),
                valueRange = 0f..lastIndex,
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val target = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    restingIndex = target
                    animateToValue(target.toFloat())
                    animationScope.launch {
                        overscrollAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                    if (target != currentSelectedIndex) {
                        currentOnDestinationSelected(destinations[target])
                    }
                },
                onDrag = { _, dragAmount ->
                    val direction = if (isLtr) 1f else -1f
                    updateValue(
                        (targetValue + dragAmount.x / tabWidthPx * direction)
                            .fastCoerceIn(0f, lastIndex)
                    )
                    animationScope.launch {
                        overscrollAnimation.snapTo(overscrollAnimation.value + dragAmount.x)
                    }
                }
            )
        }

        // Route changed (tap, back press, deep link): glide the droplet to the new slot.
        LaunchedEffect(selectedIndex, dampedDragAnimation) {
            if (selectedIndex >= 0 && selectedIndex != restingIndex) {
                restingIndex = selectedIndex
                dampedDragAnimation.animateToValue(selectedIndex.toFloat())
            }
        }

        val interactiveHighlight = remember(animationScope, tabWidthPx, isLtr) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    val center = (dampedDragAnimation.value + 0.5f) * tabWidthPx
                    Offset(
                        x = (if (isLtr) center else size.width - center) + panelOffset,
                        y = size.height / 2f
                    )
                }
            )
        }

        // 1) Hidden, accent-tinted glass row → recorded into [tabsBackdrop] only.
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
                        blur(8.dp.toPx())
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

        // 3) The draggable glass droplet marking the selection.
        Box(
            modifier = Modifier
                .padding(horizontal = TabRowInset)
                .graphicsLayer {
                    val slotStart = dampedDragAnimation.value * tabWidthPx
                    translationX = if (isLtr) {
                        slotStart + panelOffset
                    } else {
                        size.width - slotStart - tabWidthPx + panelOffset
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
                        Highlight.Default.copy(alpha = dampedDragAnimation.pressProgress)
                    },
                    shadow = {
                        Shadow(alpha = dampedDragAnimation.pressProgress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 8.dp * progress, alpha = progress)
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
                        drawRect(Color.White.copy(alpha = 0.10f), alpha = 1f - progress)
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    }
                )
                .height(TabHeight)
                .fillMaxWidth(1f / tabsCount)
        )
    }
}

/**
 * Whether this destination is the active one for [currentRoute].
 *
 * LIBRARY stays selected on catalogue sub-pages (album / artist / playlist) and while the
 * player overlay is open (the player sits on top of the library).
 */
private fun BottomNavDestination.isSelected(currentRoute: String?, isPlayerOpen: Boolean): Boolean =
    when (this) {
        BottomNavDestination.LIBRARY ->
            isPlayerOpen ||
                currentRoute == route ||
                currentRoute?.startsWith(AppRoutes.AlbumOverview.routeDefinition.baseRoute) == true ||
                currentRoute?.startsWith(AppRoutes.ArtistDescription.routeDefinition.baseRoute) == true ||
                currentRoute?.startsWith(AppRoutes.PlaylistOverview.routeDefinition.baseRoute) == true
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
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

