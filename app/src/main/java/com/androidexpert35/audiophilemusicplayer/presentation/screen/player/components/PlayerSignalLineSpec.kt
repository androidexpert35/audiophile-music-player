package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components

/**
 * Display-ready content of the player's one-line signal summary.
 *
 * @property tag Leading quality tag, or `null` for lossy sources.
 * @property formatText Codec and format summary, e.g. `"FLAC · 24-bit / 96 kHz"`.
 *   Empty when nothing about the source is known.
 * @property pathStatus Verified playback path status shown after the format text.
 */
internal data class PlayerSignalLineSpec(
    val tag: PlayerQualityTag?,
    val formatText: String,
    val pathStatus: PlayerPathStatus,
)
