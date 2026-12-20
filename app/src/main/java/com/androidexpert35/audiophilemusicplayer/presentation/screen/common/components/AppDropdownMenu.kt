package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable

/**
 * Opens a Material menu whose items keep their parent Editorial viewport proportions.
 *
 * @param expanded Whether the menu is visible.
 * @param onDismissRequest Dismissal callback from the popup.
 * @param content Menu rows measured with the parent viewport density.
 */
@Composable
internal fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
        val menuScope = this
        RestoreViewportDensity { menuScope.content() }
    }
}
