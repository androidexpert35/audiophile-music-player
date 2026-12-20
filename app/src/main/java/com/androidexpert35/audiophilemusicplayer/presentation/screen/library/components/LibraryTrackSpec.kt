package com.androidexpert35.audiophilemusicplayer.presentation.screen.library.components

import com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.PlayerQualityTag

/**
 * Display-ready quality summary of one Library track row.
 *
 * @property tag Gold HI-RES or violet DSD tag, or `null` for lossless and lossy rows.
 * @property specText Monospace spec such as `"24/96 FLAC"`, `"2,8 MHz"` or `"MP3 320k"`;
 *   empty when nothing about the file is known.
 */
internal data class LibraryTrackSpec(
    val tag: PlayerQualityTag?,
    val specText: String,
)
