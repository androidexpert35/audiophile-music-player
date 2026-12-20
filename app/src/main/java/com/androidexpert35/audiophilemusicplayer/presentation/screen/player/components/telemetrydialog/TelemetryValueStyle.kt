package com.androidexpert35.audiophilemusicplayer.presentation.screen.player.components.telemetrydialog

/** How a [TelemetryValueRow] draws its value. */
internal enum class TelemetryValueStyle {
    /** 14 sp SemiBold, used by the technical details. */
    TEXT,

    /** Plain mono 12 sp, used by the DSD rows. */
    MONO,

    /** Mono 11 sp Medium inside an outline, used by the DSD rate and mode. */
    BADGE,
}
