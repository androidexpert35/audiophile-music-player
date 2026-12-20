package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Presents a standard Material alert within the shared Editorial density.
 *
 * @param onDismissRequest Dismisses the dialog by back or outside tap.
 * @param confirmButton Primary action.
 * @param dismissButton Optional secondary action.
 * @param icon Optional centered icon.
 * @param title Dialog heading.
 * @param text Supporting body content.
 */
@Composable
internal fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    AppViewport {
        BasicAlertDialog(onDismissRequest = onDismissRequest) {
            RestoreViewportDensity {
                Surface(
                    shape = AlertDialogDefaults.shape,
                    color = AlertDialogDefaults.containerColor,
                    tonalElevation = AlertDialogDefaults.TonalElevation,
                ) {
                    Column(Modifier.padding(24.dp)) {
                        if (icon != null) {
                            Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp)) {
                                CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.iconContentColor) {
                                    icon()
                                }
                            }
                        }
                        if (title != null) {
                            Box(
                                Modifier.align(if (icon == null) Alignment.Start else Alignment.CenterHorizontally)
                                    .padding(bottom = 16.dp)
                            ) {
                                CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.titleContentColor) {
                                    ProvideTextStyle(MaterialTheme.typography.headlineSmall, title)
                                }
                            }
                        }
                        if (text != null) {
                            Box(Modifier.weight(1f, fill = false).padding(bottom = 24.dp)) {
                                CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.textContentColor) {
                                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                                }
                            }
                        }
                        val direction = LocalLayoutDirection.current
                        // Match Material: confirm at trailing edge, and first when buttons wrap.
                        CompositionLocalProvider(LocalLayoutDirection provides (if (direction == LayoutDirection.Ltr) LayoutDirection.Rtl else LayoutDirection.Ltr)) {
                            FlowRow(
                                Modifier.align(Alignment.End),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                                    confirmButton()
                                    dismissButton?.invoke()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
