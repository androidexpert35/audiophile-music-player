package com.androidexpert35.audiophilemusicplayer.data.scanner

/**
 * Raw metadata snapshot for a single audio file discovered during a library scan, whether its
 * tags came from a MediaStore row or were read from the document itself.
 *
 * This model stays in the data layer because it still reflects framework-derived indexing data
 * that will later be transformed into Room entities and domain models.
 *
 * @property id Track identifier proposed by the source: the MediaStore `_ID` for a row-backed
 *   file, a negative synthetic ID for a document-only file. [com.androidexpert35.audiophilemusicplayer.data.repository.TrackIdentityReconciler]
 *   replaces it with the identity already on record for the same document.
 * @property title Display track title.
 * @property artistId Stable MediaStore artist identifier, or a generated fallback when absent.
 * @property artistName Artist display name.
 * @property albumId Stable MediaStore album identifier.
 * @property albumTitle Album display name.
 * @property durationMs Track duration in milliseconds.
 * @property contentUri Content URI used for playback. For every file inside a granted folder this
 *   is the document URI built from the folder grant, so playback never depends on the optional
 *   audio permission.
 * @property filePath Best-effort path-like string used for indexing feedback.
 * @property trackNumber Position inside the album.
 * @property discNumber Disc number for multi-disc albums.
 * @property mimeType Source MIME type reported by MediaStore.
 * @property fileSizeBytes File size in bytes.
 * @property dateAdded Epoch seconds when the file was added to storage.
 * @property year Best-effort release year for album aggregation.
 * @property genre Best-effort genre tag, or `null` when the source does not provide one.
 * @property composer Best-effort composer tag, or `null` when the source does not provide one.
 * @property artUri Content URI for album artwork, when derivable.
 * @property sampleRateHz Sample rate in Hertz read from MediaStore (API 31+), or `0` when unavailable.
 * @property bitDepth Bits per sample read from MediaStore (API 31+), or `0` when unavailable.
 * @property documentKey Persistent document identity (provider authority + document ID), or `null`
 *   for a raw MediaStore row not yet paired with a document.
 * @property mediaStoreId MediaStore `_ID` when the metadata came from a matched MediaStore row,
 *   `null` when it was read from the document.
 * @property mediaStoreKey MediaStore coordinates of the file, when its folder has verified ones.
 * @property sourceLastModifiedMs Provider modification time in epoch milliseconds, `0` when
 *   unknown; with the size it lets an unchanged document reuse its stored tags.
 * @property rootKey Identity of the granted folder holding the file, `null` when unknown.
 * @property bitrateKbps Encoded bitrate in kilobits per second; null before probing, 0 when unknown.
 */
data class ScannedAudioFile(
    val id: Long,
    val title: String,
    val artistId: Long,
    val artistName: String,
    val albumId: Long,
    val albumTitle: String,
    val durationMs: Long,
    val contentUri: String,
    val filePath: String,
    val trackNumber: Int,
    val discNumber: Int,
    val mimeType: String,
    val fileSizeBytes: Long,
    val dateAdded: Long,
    val year: Int,
    val artUri: String?,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val genre: String? = null,
    val composer: String? = null,
    val documentKey: String? = null,
    val mediaStoreId: Long? = null,
    val mediaStoreKey: MediaStoreFileKey? = null,
    val sourceLastModifiedMs: Long = 0L,
    val rootKey: String? = null,
    val bitrateKbps: Int? = null,
)

