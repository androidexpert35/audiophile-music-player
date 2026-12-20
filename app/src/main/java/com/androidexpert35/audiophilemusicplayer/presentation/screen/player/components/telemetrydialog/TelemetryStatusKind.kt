package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

/** Which flag a [TelemetryStatusRow] reports; it decides the active colour. */
internal enum class TelemetryStatusKind {
    /** Direct playback: part of the signal path, teal when active. */
    DIRECT_PLAYBACK,

    /** Bit-perfect: gold when confirmed active. */
    BIT_PERFECT,
}
