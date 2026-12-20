package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.Density
import com.kyant.backdrop.Backdrop

/** Surfaces that Editorial menus can frost, or `null` in previews and isolated frames. */
internal val LocalEditorialBackdrop = staticCompositionLocalOf<EditorialBackdrop?> { null }

/**
 * Everything visible behind an Editorial menu window, bottom to top.
 *
 * Menus live in their own window, so the position of each captured surface is resolved in
 * screen space. Surfaces are only recorded while a menu is sampling them ([readers]).
 */
@Stable
internal class EditorialBackdrop : Backdrop {
    /** Captured surfaces, in the order they were opened. */
    val surfaces = mutableStateListOf<EditorialBackdropSurface>()

    /** Number of menus currently sampling the surfaces. */
    var readers by mutableIntStateOf(0)

    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        if (coordinates == null || !coordinates.isAttached) return
        val origin = coordinates.positionOnScreen()
        surfaces.forEach { surface ->
            // Observed so the menu redraws when the app window records after it.
            surface.revision
            val position = surface.position ?: return@forEach
            translate(position.x - origin.x, position.y - origin.y) { drawLayer(surface.layer) }
        }
    }
}

/**
 * One captured surface.
 *
 * @property layer Recording of the surface's content.
 */
@Stable
internal class EditorialBackdropSurface(val layer: GraphicsLayer) {
    /** Screen-space origin, or `null` before the first layout. */
    var position by mutableStateOf<Offset?>(null)

    /** Bumped after every recording of [layer]. */
    var revision by mutableIntStateOf(0)
}

/**
 * Registers this surface behind the menus opened above it.
 *
 * @param backdrop Shared backdrop, or `null` to leave the surface untouched.
 * @return The modifier recording this surface while a menu samples it.
 */
@Composable
internal fun Modifier.editorialBackdropSource(backdrop: EditorialBackdrop?): Modifier {
    if (backdrop == null) return this
    val layer = rememberGraphicsLayer()
    val surface = remember(layer) { EditorialBackdropSurface(layer) }
    DisposableEffect(backdrop, surface) {
        backdrop.surfaces += surface
        onDispose { backdrop.surfaces -= surface }
    }
    return onGloballyPositioned { surface.position = it.positionOnScreen() }
        .drawWithContent {
            if (backdrop.readers == 0) {
                drawContent()
            } else {
                layer.record { this@drawWithContent.drawContent() }
                Snapshot.withoutReadObservation { surface.revision++ }
                drawLayer(layer)
            }
        }
}
