package com.androidexpert35.audiophilemusicplayer.data.scanner

/** How a scan used the optional MediaStore accelerator, recorded in scan diagnostics. */
enum class MediaStoreScanMode {
    /** No conventional audio was found by the walk, so nothing needed tags. */
    NOT_NEEDED,

    /** The audio permission is not held; every file was read from its document. */
    SKIPPED_NO_PERMISSION,

    /** No readable folder has verified MediaStore coordinates (opaque or unmapped providers). */
    SKIPPED_UNMAPPED,

    /** MediaStore answered and its rows were paired with documents. */
    USED,

    /** MediaStore failed (no cursor, denied, incompatible projection); the scan recovered in SAF mode. */
    FAILED_SAF_FALLBACK,
}
