package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

/**
 * Display-ready quality and encoded format of the current file.
 *
 * @property tag Shared quality badge for Hi-Res PCM or DSD, when applicable.
 * @property formatText Source codec and format details, excluding the badge label.
 */
internal data class PlayerSignalLineSpec(
    val tag: PlayerQualityTag?,
    val formatText: String,
)
