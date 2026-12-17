package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Snapshot of one storage volume as the platform reports it, without serial numbers or UUIDs
 * leaving the Data layer.
 *
 * @property mediaStoreVolumeName Name MediaStore uses for the volume, or `null` when the
 *   platform does not expose one (the volume cannot be addressed through MediaStore).
 * @property description Localised user-facing description, e.g. `SD card`.
 * @property isMounted Whether the volume is mounted (read-write or read-only) right now.
 */
data class StorageVolumeInfo(
    val mediaStoreVolumeName: String?,
    val description: String,
    val isMounted: Boolean,
)
