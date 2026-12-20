package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.settings

/**
 * User intents emitted from the Library Folders settings sub-screen.
 */
sealed interface LibraryFoldersSettingsUiEvent {
    /** Ask the UI to open the system folder chooser so another music folder can be added. */
    data object AddMusicFolderTapped : LibraryFoldersSettingsUiEvent

    /**
     * Delivers the result of the system folder chooser.
     *
     * @property folderId Identifier of the chosen folder, or `null` when the chooser was
     *   dismissed without a selection.
     */
    data class MusicFolderPicked(val folderId: String?) : LibraryFoldersSettingsUiEvent

    /** Reports that the system folder chooser is missing or refused to open. */
    data object MusicFolderPickerUnavailable : LibraryFoldersSettingsUiEvent

    /**
     * Drop a folder from the library scan scope.
     *
     * @property folderId Identifier of the folder to stop scanning.
     */
    data class RemoveMusicFolder(val folderId: String) : LibraryFoldersSettingsUiEvent

    /**
     * Rescan the library after a folder on unmounted storage should be reachable again.
     *
     * @property folderId Identifier of the folder the user asked to retry.
     */
    data class RetryMusicFolder(val folderId: String) : LibraryFoldersSettingsUiEvent

    /**
     * Re-pick a folder whose access grant was lost. Choosing the same folder again replaces
     * the stale entry instead of adding a duplicate.
     *
     * @property folderId Identifier of the folder that needs a new grant.
     */
    data class SelectMusicFolderAgain(val folderId: String) : LibraryFoldersSettingsUiEvent

    /** Returns to the Settings root from the page's Back button. */
    data object NavigateBack : LibraryFoldersSettingsUiEvent
}
