package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.content.ContentResolver
import androidx.core.net.toUri
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tells whether MediaStore can actually serve the cover behind an album-art URI.
 *
 * Every MediaStore row with an album gets `content://media/external/audio/albumart/<id>`,
 * whether or not MediaStore found a picture for that album. For ID3v2.2 files (`PIC` frame)
 * it finds none, so the URI opens to nothing and the album shows the placeholder. The repair
 * pass of [MediaStoreScanner] asks this probe before deciding to extract the embedded cover
 * itself.
 *
 * Only used while the audio permission is held (the MediaStore query just ran).
 *
 * @property contentResolver System content resolver used to open the album-art URI.
 */
@Singleton
class MediaStoreAlbumArtProbe @Inject constructor(
    private val contentResolver: ContentResolver,
) {

    /**
     * Returns `true` when [artUri] opens to a cover, `false` when MediaStore has none for it
     * or cannot open it at all (not found, permission revoked, malformed URI).
     *
     * Opening the URI may make MediaStore build its thumbnail once, which is what the UI
     * would do on first display anyway.
     */
    fun resolves(artUri: String): Boolean = runCatching {
        contentResolver.openAssetFileDescriptor(artUri.toUri(), "r")?.use { true } ?: false
    }.getOrDefault(false)
}
