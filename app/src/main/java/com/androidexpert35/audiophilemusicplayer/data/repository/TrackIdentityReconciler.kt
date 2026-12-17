package com.androidexpert35.audiophilemusicplayer.data.repository

import com.androidexpert35.audiophilemusicplayer.data.local.entity.TrackEntity
import com.androidexpert35.audiophilemusicplayer.data.scanner.MediaStoreFileKey
import com.androidexpert35.audiophilemusicplayer.data.scanner.ScannedAudioFile
import com.androidexpert35.audiophilemusicplayer.data.scanner.SyntheticTrackIds

/**
 * Keeps every track's ID stable across scans, including when its metadata source switches
 * between MediaStore and the document itself.
 *
 * Liked songs, recently played, play counts, the saved queue and the current track all reference
 * `TrackEntity.id`, so an ID that changes silently detaches the user's data. A file keeps the ID
 * on record when one of these proofs holds, tried in order:
 * 1. **Same document** — equal provider authority + document ID ([TrackEntity.documentKey]).
 *    That identity does not change when the user re-picks a parent or child folder.
 * 2. **Same playback URI** — rows written before schema 14 have no document identity; DSD rows
 *    already used the document URI, which is still the same string.
 * 3. **Same MediaStore row** — a pre-14 row whose ID and URI are the MediaStore `_ID` of the row
 *    now paired with this document.
 * 4. **Same MediaStore path** — a pre-14 MediaStore row whose stored `DATA` path is exactly the
 *    file's verified volume + relative path + name, matched only when unique on both sides.
 *    The volume is part of the comparison, so the same path on two cards stays two tracks.
 *
 * Nothing else counts: equal titles, names, sizes or 32-bit hashes never merge two files.
 * Pre-14 rows on opaque providers (never indexed as conventional audio before) and pre-14
 * MediaStore rows outside verified folders cannot be proven and receive new IDs.
 *
 * New tracks take their proposed ID (the MediaStore `_ID`, or a synthetic negative ID) unless it
 * is already used by another track of this scan or by any row of the previous index — a removed
 * track's ID may still be referenced by history, and must not be handed to a different file.
 * A taken ID moves to the next free synthetic ID; once committed, rule 1 keeps it.
 *
 * Library-relative "added" dates follow the same identity: a kept track keeps its stored date
 * across source changes. Only pre-14 document rows (DSD) keep the earlier healing rule — a stored
 * value above the file's mtime is a genuine first-seen stamp, anything else is re-stamped now.
 * New tracks use MediaStore's `DATE_ADDED` when paired, otherwise the time they were first seen.
 */
object TrackIdentityReconciler {

    private const val MEDIA_STORE_AUDIO_URI_PREFIX = "content://media/external/audio/media/"
    private const val PRIMARY_VOLUME = "external_primary"
    private val PRIMARY_STORAGE_PREFIX = Regex("^/storage/emulated/\\d+/$")

    /**
     * Assigns final IDs and "added" dates.
     *
     * @param files Tracks found by this scan (conventional and DSD).
     * @param previous Current index before this scan is committed.
     * @param nowEpochSeconds Timestamp used for tracks seen for the first time.
     * @return Reconciled tracks and counters for diagnostics.
     */
    fun reconcile(
        files: List<ScannedAudioFile>,
        previous: List<TrackEntity>,
        nowEpochSeconds: Long,
    ): ReconciledTracks {
        val previousIds = previous.mapTo(HashSet()) { it.id }
        val byDocumentKey = previous.filter { it.documentKey != null }.uniqueBy { it.documentKey }
        val byUri = previous.uniqueBy { it.contentUri }
        val legacyById = previous.filter { it.documentKey == null }.associateBy { it.id }

        val claimed = HashSet<Long>()
        val used = HashSet<Long>()
        val matches = arrayOfNulls<TrackEntity>(files.size)

        // Pass 1: exact identity.
        files.forEachIndexed { index, file ->
            val match = file.documentKey?.let(byDocumentKey::get)
                ?: byUri[file.contentUri]
                ?: file.mediaStoreId?.let(legacyById::get)
                    ?.takeIf { it.contentUri == MEDIA_STORE_AUDIO_URI_PREFIX + it.id }
            if (match != null && claimed.add(match.id)) {
                matches[index] = match
                used += match.id
            }
        }

        // Pass 2: pre-14 MediaStore rows proven by their full DATA path on a verified volume.
        var legacyPathMatches = 0
        val legacyByPath = previous
            .filter { it.documentKey == null && it.id !in claimed && it.filePath.startsWith("/") }
        if (legacyByPath.isNotEmpty()) {
            val candidatesByFile = files.indices
                .filter { matches[it] == null && files[it].mediaStoreKey != null }
                .associateWith { index ->
                    val key = files[index].mediaStoreKey ?: return@associateWith emptyList()
                    legacyByPath.filter { row -> row.filePath.isPathOf(key) }
                }
            val filesPerRow = candidatesByFile.values.flatten().groupingBy { it.id }.eachCount()
            candidatesByFile.forEach { (index, candidates) ->
                val row = candidates.singleOrNull() ?: return@forEach
                if (filesPerRow[row.id] == 1 && claimed.add(row.id)) {
                    matches[index] = row
                    used += row.id
                    legacyPathMatches++
                }
            }
        }

        // Pass 3: new IDs, never reusing one already on record.
        var collisions = 0
        val result = files.mapIndexed { index, file ->
            val match = matches[index]
            if (match != null) {
                return@mapIndexed file.copy(id = match.id, dateAdded = keptDateAdded(file, match, nowEpochSeconds))
            }
            val proposed = file.mediaStoreId ?: file.id
            val id = if (proposed != 0L && proposed !in used && proposed !in previousIds) {
                proposed
            } else {
                collisions++
                var candidate = SyntheticTrackIds.forDocumentKey(file.documentKey ?: file.contentUri)
                while (candidate in used || candidate in previousIds) {
                    candidate = if (candidate == Long.MIN_VALUE) -1L else candidate - 1L
                }
                candidate
            }
            used += id
            val dateAdded = if (file.mediaStoreId != null && file.dateAdded > 0L) file.dateAdded else nowEpochSeconds
            file.copy(id = id, dateAdded = dateAdded)
        }

        val kept = matches.count { it != null }
        return ReconciledTracks(
            files = result,
            keptIds = kept,
            legacyPathMatches = legacyPathMatches,
            newIds = files.size - kept,
            collisionsResolved = collisions,
        )
    }

    private fun keptDateAdded(file: ScannedAudioFile, stored: TrackEntity, nowEpochSeconds: Long): Long {
        val isLegacyDocumentRow = stored.documentKey == null && !stored.contentUri.startsWith(MEDIA_STORE_AUDIO_URI_PREFIX)
        if (!isLegacyDocumentRow) return stored.dateAdded
        // Earlier builds stored a DSD file's raw mtime; a value above it can only be a stamp
        // this repository wrote and is preserved, anything else is healed once.
        return stored.dateAdded.takeIf { it > file.dateAdded } ?: nowEpochSeconds
    }

    /**
     * Whether this stored MediaStore `DATA` path is exactly the file at [key]: the volume's
     * storage root followed by the relative path and name, with the volume checked explicitly.
     */
    private fun String.isPathOf(key: MediaStoreFileKey): Boolean {
        val tail = key.relativePath + key.displayName
        if (!endsWith("/$tail")) return false
        val root = removeSuffix(tail)
        return if (key.volumeName == PRIMARY_VOLUME) {
            PRIMARY_STORAGE_PREFIX.matches(root)
        } else {
            root.equals("/storage/${key.volumeName}/", ignoreCase = true)
        }
    }

    private fun <K> List<TrackEntity>.uniqueBy(selector: (TrackEntity) -> K): Map<K, TrackEntity> =
        groupBy(selector).filterValues { it.size == 1 }.mapValues { (_, rows) -> rows.first() }
}
