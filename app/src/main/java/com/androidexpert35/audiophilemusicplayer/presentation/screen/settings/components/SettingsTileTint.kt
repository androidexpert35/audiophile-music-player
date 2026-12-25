package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.ui.graphics.Color
import com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.EditorialMenuTokens
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileOnSurfaceVariant
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophilePrimary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileSecondary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.AudiophileTertiary
import com.androidexpert35.audiophilemusicplayer.presentation.theme.HiResGold

/**
 * Tint of a [SettingsRow] icon tile: a 14 % wash of the accent behind the accent-coloured icon
 * (12 % for grey), as in the Settings Editorial mockup.
 *
 * @property foreground Icon colour.
 * @property background Tile fill.
 */
enum class SettingsTileTint(val foreground: Color, val background: Color) {
    /** Audio engine. */
    TEAL(AudiophilePrimary, AudiophilePrimary.copy(alpha = 0.14f)),

    /** Library folders and donation. */
    GOLD(HiResGold, HiResGold.copy(alpha = 0.14f)),

    /** USB and DAC. */
    VIOLET(AudiophileTertiary, AudiophileTertiary.copy(alpha = 0.14f)),

    /** Library sections and playback behaviour. */
    BLUE(AudiophileSecondary, AudiophileSecondary.copy(alpha = 0.14f)),

    /** App information and links. */
    GREY(AudiophileOnSurfaceVariant, AudiophileOnSurfaceVariant.copy(alpha = 0.12f)),

    /** A folder that cannot be read right now. */
    CORAL(EditorialMenuTokens.DangerFill, EditorialMenuTokens.DangerFill.copy(alpha = 0.14f)),
}
