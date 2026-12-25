package com.androidexpert35.audiophilemusicplayer.domain.model.audio.eq

/**
 * A curve the listener can recall by name.
 *
 * @property id Stable identity; factory ids are the constants of [EqFactoryPresets].
 * @property name Name typed by the listener. Empty for factory presets, whose name is a UI string.
 * @property curve The stored sound.
 * @property isFactory Whether the preset ships with the app and is therefore read-only.
 */
data class EqPreset(
    val id: String,
    val name: String,
    val curve: EqCurve,
    val isFactory: Boolean,
)
