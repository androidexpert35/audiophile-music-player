package com.androidexpert35.audiophilemusicplayer.presentation.screen.settings.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.androidexpert35.audiophilemusicplayer.R
import com.androidexpert35.audiophilemusicplayer.presentation.navigation.AppRoutes

/**
 * Enumeration of Settings hub categories, each opening its own dedicated sub-screen.
 *
 * Mirrors the placement pattern of
 * [com.androidexpert35.audiophilemusicplayer.presentation.screen.common.components.BottomNavDestination]:
 * a small enum pairing an icon, a label, and a navigation route so the hub screen can
 * render every row from a single `entries` iteration.
 *
 * @property icon Line icon drawn in the row's tile.
 * @property tint Tint of the row's icon tile.
 * @property titleRes String resource for the category title.
 * @property route Navigation route opened when the card is tapped.
 */
enum class SettingsCategory(
    val icon: ImageVector,
    val tint: SettingsTileTint,
    val titleRes: Int,
    val route: String,
) {
    /** Bit-perfect engine, Sonic Upscaling Enhancer, and Hi-Res Dynamic Remaster. */
    AUDIO_ENGINE(
        icon = SettingsLineIcons.Engine,
        tint = SettingsTileTint.TEAL,
        titleRes = R.string.settings_category_audio_engine_title,
        route = AppRoutes.SettingsAudioEngine.route,
    ),

    /** USB DAC discovery, permission, and playback readiness. */
    USB(
        icon = SettingsLineIcons.Usb,
        tint = SettingsTileTint.VIOLET,
        titleRes = R.string.settings_category_usb_title,
        route = AppRoutes.SettingsUsb.route,
    ),

    /** Folders the library scan is scoped to. */
    LIBRARY_FOLDERS(
        icon = SettingsLineIcons.Folder,
        tint = SettingsTileTint.GOLD,
        titleRes = R.string.settings_category_library_folders_title,
        route = AppRoutes.SettingsLibraryFolders.route,
    ),

    /** Visibility and display order of the library's catalogue sections. */
    LIBRARY_SECTIONS(
        icon = SettingsLineIcons.Sections,
        tint = SettingsTileTint.BLUE,
        titleRes = R.string.settings_category_library_sections_title,
        route = AppRoutes.SettingsLibrarySections.route,
    ),

    /** Playback session behavior, such as queue retention on app exit. */
    PLAYBACK_BEHAVIOR(
        icon = SettingsLineIcons.Queue,
        tint = SettingsTileTint.BLUE,
        titleRes = R.string.settings_category_playback_behavior_title,
        route = AppRoutes.SettingsPlaybackBehavior.route,
    ),

    /** Open-source attribution. */
    ABOUT(
        icon = SettingsLineIcons.Info,
        tint = SettingsTileTint.GREY,
        titleRes = R.string.settings_category_about_title,
        route = AppRoutes.SettingsAbout.route,
    ),
}
