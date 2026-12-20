package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp

/**
 * Background-less icon button used across the now-playing screen.
 *
 * The design draws these buttons without a container, so the only feedback is an
 * unbounded ripple sized to the [visualSize] circle. The layout box is [touchSize]
 * (48 dp by default) so the touch target meets the accessibility minimum while the
 * glyph stays where the design puts it.
 *
 * @param onClick Callback invoked on tap.
 * @param contentDescription Localized description announced for the button.
 * @param modifier Optional [Modifier] for the touch box.
 * @param enabled Whether the button reacts to taps; a disabled button is drawn at
 *   [PlayerLayoutTokens.DisabledAlpha].
 * @param stateDescription Optional localized state (e.g. "On") for toggle buttons.
 * @param visualSize Diameter of the design's button circle, used for the ripple.
 * @param touchSize Size of the layout box and touch target.
 * @param content Icon content, centred in the touch box.
 */
@Composable
internal fun PlayerIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateDescription: String? = null,
    visualSize: Dp = PlayerLayoutTokens.IconButtonVisual,
    touchSize: Dp = PlayerLayoutTokens.IconButtonTouch,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .size(touchSize)
            .alpha(if (enabled) 1f else PlayerLayoutTokens.DisabledAlpha)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = null,
                indication = ripple(bounded = false, radius = visualSize / 2),
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = contentDescription
                stateDescription?.let { this.stateDescription = it }
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}
