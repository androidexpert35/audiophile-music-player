package com.androidexpert35.audiophilemusicplayer.data.repository

import android.content.ContentResolver
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.net.toUri
import com.androidexpert35.audiophilemusicplayer.data.scanner.FolderStorageState
import com.androidexpert35.audiophilemusicplayer.data.scanner.LibraryStorageEnvironment
import com.androidexpert35.audiophilemusicplayer.data.scanner.MusicFolderScope
import com.androidexpert35.audiophilemusicplayer.data.scanner.MusicFolderScopeResolver
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.tony.coreui.domain.resource.Resource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for the folders the library scan is allowed to read.
 *
 * Owns both halves of a grant that must never drift apart: the persisted document-tree
 * URI in [SharedPreferences] and the matching long-lived read permission held by the
 * system. Every change to the selection, and the final validation of a scan before it is
 * committed, run under one short critical section ([selectionMutex]) and bump an in-process
 * generation counter, so a scan built from an older selection can never be committed under a
 * newer one.
 *
 * Lives in the Data layer and speaks [MusicFolderScope] so the scan passes can consume
 * it directly; [MusicFolderRepositoryImpl] adapts the same state to the Domain contract.
 *
 * @property prefs Dedicated settings storage shared with the rest of the app.
 * @property contentResolver Resolver used to take, release, and verify read grants.
 * @property scopeResolver Translates tree URIs into scan scopes.
 * @property environment Platform view used to probe a tree before it is saved.
 * @property ioDispatcher Dispatcher for the blocking preference commits and provider calls.
 */
@Singleton
class MusicFolderRegistry @Inject constructor(
    private val prefs: SharedPreferences,
    private val contentResolver: ContentResolver,
    private val scopeResolver: MusicFolderScopeResolver,
    private val environment: LibraryStorageEnvironment,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /** Serialises selection mutations with the scan's final validate-and-commit step. */
    private val selectionMutex = Mutex()

    /** Incremented after every durable change to the stored selection. */
    @Volatile
    private var generation: Long = 0L

    /**
     * Live stream of the granted folders, emitting the current collection immediately
     * and again on every addition or removal.
     *
     * Wraps [SharedPreferences.OnSharedPreferenceChangeListener] in a `callbackFlow` so
     * the listener is detached automatically when the collector's scope cancels.
     */
    fun observeScopes(): Flow<List<MusicFolderScope>> = callbackFlow {
        // Emit the stored value synchronously so the first collector has a real
        // reading before any change event arrives.
        trySend(readGrantedScopes())

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SettingsPreferences.KEY_MUSIC_FOLDER_URIS) {
                trySend(readGrantedScopes())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.flowOn(ioDispatcher)

    /**
     * Live stream of **every** stored folder with its current status, including folders whose
     * grant was lost or whose storage is unmounted, so Settings can offer the matching recovery.
     *
     * Emits immediately, then on every selection change and on every storage-volume state change
     * (a card inserted or removed changes [MusicFolderEntryStatus.STORAGE_UNAVAILABLE]). Both
     * callbacks are removed when the collector's scope cancels. An unreadable selection emits an
     * empty list: there is nothing actionable to show, and scans treat it as an error separately.
     */
    fun observeEntries(): Flow<List<MusicFolderEntry>> = merge(
        callbackFlow {
            trySend(Unit)
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == SettingsPreferences.KEY_MUSIC_FOLDER_URIS) trySend(Unit)
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        },
        environment.observeMountedVolumes().drop(1).map { },
    ).map { readEntries() }.flowOn(ioDispatcher)

    /**
     * Reads the folders whose read grant is still held, whether or not their storage is
     * mounted right now.
     *
     * @return Granted scopes ordered by storage label then path, or an empty list when the
     *   user has not authorised any folder yet or the selection cannot be read.
     */
    suspend fun getScopes(): List<MusicFolderScope> = withContext(ioDispatcher) { readGrantedScopes() }

    /**
     * Takes one consistent snapshot of every stored folder and its scan readiness.
     *
     * A failed settings read is an error, never an empty selection: treating it as "no folders"
     * would let the next scan wipe a valid catalogue.
     *
     * @return The snapshot, or [LibraryResourceError.SCAN_FAILED] when settings cannot be read.
     */
    suspend fun readSelection(): Resource<MusicFolderSelection> = withContext(ioDispatcher) {
        selectionMutex.withLock { readSelectionLocked() }
    }

    /**
     * Reports whether the user has any folder on record, regardless of whether its grant
     * currently resolves.
     *
     * An unreadable selection counts as "on record" so callers stay on the safe side and never
     * treat a settings failure as an intentional removal.
     *
     * @return `true` when at least one folder URI is stored or the selection is unreadable.
     */
    suspend fun hasStoredFolders(): Boolean = withContext(ioDispatcher) {
        storedUriStringsOrNull()?.isNotEmpty() ?: true
    }

    /**
     * Builds a stable fingerprint of the current scan scope.
     *
     * Persisted alongside the index so a catalogue built from a different set of folders can
     * be recognised as stale. See [signatureOf] for the format.
     *
     * @return Deterministic signature, empty when no folder grant is held or the selection
     *   cannot be read.
     */
    suspend fun folderSignature(): String = when (val selection = readSelection()) {
        is Resource.Success -> selection.data.signature
        else -> ""
    }

    /**
     * Runs [block] only if the selection is still exactly the one [snapshot] described and every
     * folder in it still has the status it had then.
     *
     * This is the short critical section shared with [add] and [remove]: the scan enumerates
     * files without holding it, then validates and commits inside it, so a folder added or
     * removed mid-scan either lands before the commit (and the result is discarded) or after it.
     *
     * @param snapshot Selection the scan was built from.
     * @param block Commit to run while the selection is held stable.
     * @return The block's result, or `null` when the selection changed or lost a grant.
     */
    suspend fun <T> runIfSelectionUnchanged(
        snapshot: MusicFolderSelection,
        block: suspend () -> T,
    ): T? = withContext(ioDispatcher) {
        selectionMutex.withLock {
            val current = (readSelectionLocked() as? Resource.Success)?.data ?: return@withLock null
            val unchanged = current.generation == snapshot.generation &&
                current.signature == snapshot.signature &&
                current.entries.map { it.storedUri to it.status } ==
                snapshot.entries.map { it.storedUri to it.status }
            if (unchanged) block() else null
        }
    }

    /**
     * Takes a durable read grant on [treeUri], verifies the folder can actually be listed, and
     * adds it to the scan scope.
     *
     * Sequence: resolve → take grant (unless already held) → confirm it is really persisted →
     * probe the tree root off the main thread → save. A grant taken by this call is released
     * again on any failure; a grant that existed before is never released here. Overlapping
     * grants are collapsed only when containment is provable (see [MusicFolderScope.covers]).
     *
     * @param treeUri Document-tree URI returned by the system folder chooser.
     * @return Success when saved, or a stable failure distinguishing location, grant,
     *   storage, and settings-write problems for user support.
     */
    suspend fun add(treeUri: Uri): Resource<Unit> = withContext(ioDispatcher) {
        addVerified(treeUri)
    }.also { result ->
        (result as? Resource.Error)?.data?.let { error ->
            if (error is LibraryResourceError) LibraryDiagnostics.record(error)
        }
    }

    /**
     * Removes a folder from the scan scope and releases its read grant.
     *
     * The new selection is made durable first; the grant is released only afterwards, so a
     * failed write leaves both the stored folder and its access intact and the call can simply
     * be repeated.
     *
     * @param folderId Stored document-tree URI string.
     * @return `true` when the folder is no longer part of the scan scope.
     */
    suspend fun remove(folderId: String): Boolean = withContext(ioDispatcher) {
        selectionMutex.withLock {
            val storedUris = storedUriStringsOrNull() ?: return@withLock false
            if (folderId !in storedUris) return@withLock true

            if (!writeUriStrings(storedUris - folderId, previous = storedUris)) {
                LibraryDiagnostics.record(LibraryResourceError.FOLDER_SAVE_FAILED)
                return@withLock false
            }
            generation++
            runCatching { folderId.toUri() }.getOrNull()?.let(::releaseGrant)
            true
        }
    }

    private suspend fun addVerified(treeUri: Uri): Resource<Unit> {
        val addedScope = scopeResolver.resolve(treeUri)
            ?: return Resource.Error(LibraryResourceError.UNSUPPORTED_FOLDER)

        val hadGrant = hasPersistedReadGrant(treeUri)
        if (!hadGrant) {
            val taken = runCatching {
                contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.onFailure { failure ->
                LibraryDiagnostics.record(LibraryResourceError.FOLDER_PERMISSION_DENIED, failure)
            }.isSuccess
            // A temporary picker grant is not enough: only a grant that is really listed as
            // persisted survives the next process start.
            if (!taken || !hasPersistedReadGrant(treeUri)) {
                if (taken) releaseGrant(treeUri)
                return Resource.Error(LibraryResourceError.FOLDER_PERMISSION_DENIED)
            }
        }

        probeFailure(treeUri)?.let { failure ->
            if (!hadGrant) releaseGrant(treeUri)
            return Resource.Error(failure)
        }

        return selectionMutex.withLock {
            val storedUris = storedUriStringsOrNull() ?: run {
                if (!hadGrant) releaseGrant(treeUri)
                return@withLock Resource.Error(LibraryResourceError.FOLDER_SAVE_FAILED)
            }
            val uriString = treeUri.toString()
            val storedScopes = storedUris.mapNotNull { stored -> resolveGranted(stored) }

            // Already covered by an existing grant — nothing new to store. A failed commit may
            // still have changed the in-memory view, so the current set is recommitted to make
            // a retry converge on durable state.
            if (storedScopes.any { stored -> stored.covers(addedScope) }) {
                if (uriString !in storedUris && !hadGrant) releaseGrant(treeUri)
                return@withLock if (writeUriStrings(storedUris, previous = storedUris)) {
                    Resource.Success(Unit)
                } else {
                    Resource.Error(LibraryResourceError.FOLDER_SAVE_FAILED)
                }
            }

            // Replace any stored sub-folder of the new grant; its permission is released only
            // once the new selection is durable. A folder selected again after its grant was
            // lost keeps its identity: an older entry for the same provider + tree document
            // (whose URI string may differ) is replaced instead of lingering as a
            // second entry that still asks for access.
            val sameIdentityUris = storedUris.filter { stored ->
                stored != uriString && runCatching { scopeResolver.resolve(stored.toUri()) }.getOrNull()
                    ?.let { it.providerAuthority == addedScope.providerAuthority && it.treeDocumentId == addedScope.treeDocumentId } == true
            }
            val supersededUris = storedScopes
                .filter { stored -> addedScope.covers(stored) }
                .map { it.treeUri.toString() }
                .toSet() + sameIdentityUris
            val updatedUris = storedUris - supersededUris + uriString
            if (writeUriStrings(updatedUris, previous = storedUris)) {
                generation++
                supersededUris.forEach { superseded ->
                    runCatching { superseded.toUri() }.getOrNull()?.let(::releaseGrant)
                }
                Resource.Success(Unit)
            } else {
                if (!hadGrant) releaseGrant(treeUri)
                Resource.Error(LibraryResourceError.FOLDER_SAVE_FAILED)
            }
        }
    }

    /**
     * Lists the root of the new tree once and classifies a failure, or returns `null` when
     * the folder is readable. An empty but valid listing is readable.
     */
    private fun probeFailure(treeUri: Uri): LibraryResourceError? = try {
        environment.probeTreeRoot(treeUri)
        null
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        when (failure) {
            is SecurityException -> LibraryResourceError.FOLDER_PERMISSION_DENIED
            is IllegalArgumentException, is UnsupportedOperationException -> LibraryResourceError.UNSUPPORTED_FOLDER
            is IOException -> LibraryResourceError.STORAGE_UNAVAILABLE
            else -> LibraryResourceError.FOLDER_FAILED
        }.also { error -> LibraryDiagnostics.record(error, failure) }
    }

    private fun readSelectionLocked(): Resource<MusicFolderSelection> {
        val storedUris = storedUriStringsOrNull() ?: run {
            LibraryDiagnostics.record(LibraryResourceError.SCAN_FAILED)
            return Resource.Error(LibraryResourceError.SCAN_FAILED)
        }
        val grantedUris = persistedReadUris()
        val entries = storedUris.sorted().map { stored -> classify(stored, grantedUris) }
        return Resource.Success(
            MusicFolderSelection(
                generation = generation,
                entries = entries,
                signature = signatureOf(entries),
            )
        )
    }

    private fun classify(storedUri: String, grantedUris: Set<Uri>): MusicFolderEntry {
        val uri = runCatching { storedUri.toUri() }.getOrNull()
        val scope = uri?.let { runCatching { scopeResolver.resolve(it) }.getOrNull() }
        val status = when {
            uri == null || scope == null -> MusicFolderEntryStatus.UNRESOLVABLE
            uri !in grantedUris -> MusicFolderEntryStatus.GRANT_LOST
            scope.storageState == FolderStorageState.UNAVAILABLE -> MusicFolderEntryStatus.STORAGE_UNAVAILABLE
            else -> MusicFolderEntryStatus.AVAILABLE
        }
        return MusicFolderEntry(storedUri = storedUri, scope = scope, status = status)
    }

    /** Every stored folder with its status, sorted for display; empty when unreadable. */
    private fun readEntries(): List<MusicFolderEntry> {
        val storedUris = storedUriStringsOrNull() ?: return emptyList()
        val grantedUris = persistedReadUris()
        return storedUris.map { stored -> classify(stored, grantedUris) }
            .sortedWith(compareBy({ it.scope?.storageLabel.orEmpty() }, { it.scope?.displayPath ?: it.storedUri }))
    }

    /**
     * Folders whose grant is still held. Entries that lost their permission are filtered out
     * instead of being surfaced as usable folders.
     */
    private fun readGrantedScopes(): List<MusicFolderScope> {
        val storedUris = storedUriStringsOrNull() ?: return emptyList()
        val grantedUris = persistedReadUris()
        return storedUris
            .map { stored -> classify(stored, grantedUris) }
            .filter { it.status == MusicFolderEntryStatus.AVAILABLE || it.status == MusicFolderEntryStatus.STORAGE_UNAVAILABLE }
            .mapNotNull { it.scope }
            .sortedWith(compareBy({ it.storageLabel }, { it.displayPath }))
    }

    /** Resolves a stored URI string, returning `null` when its read grant is gone. */
    private fun resolveGranted(uriString: String): MusicFolderScope? {
        val uri = runCatching { uriString.toUri() }.getOrNull() ?: return null
        return if (hasPersistedReadGrant(uri)) scopeResolver.resolve(uri) else null
    }

    private fun persistedReadUris(): Set<Uri> = runCatching {
        contentResolver.persistedUriPermissions
            .filter { permission -> permission.isReadPermission }
            .map { permission -> permission.uri }
            .toSet()
    }.getOrDefault(emptySet())

    private fun hasPersistedReadGrant(uri: Uri): Boolean = uri in persistedReadUris()

    /**
     * Reads the stored folder URIs, or `null` when settings cannot be read or the one-time
     * selection upgrade could not be persisted. `null` is never the same as "no folders".
     */
    private fun storedUriStringsOrNull(): Set<String>? = runCatching {
        if (!ensureCurrentFolderSelectionVersion()) return@runCatching null
        prefs.getStringSet(SettingsPreferences.KEY_MUSIC_FOLDER_URIS, emptySet()).orEmpty().toSet()
    }.getOrNull()

    /**
     * Retires folder grants saved before the mandatory folder-scoped onboarding contract.
     *
     * This one-time upgrade gate runs before every registry read, including onboarding's
     * initial [hasStoredFolders] check. Consequently an upgraded installation cannot reuse
     * an old selection and skip the folder picker. Fresh installations take the same path
     * harmlessly with an empty legacy set. Selections saved under the current version are
     * never retired again.
     *
     * @return `true` when the current selection version is persisted successfully.
     */
    private fun ensureCurrentFolderSelectionVersion(): Boolean {
        val currentVersion = prefs.getInt(
            SettingsPreferences.KEY_MUSIC_FOLDER_SELECTION_VERSION,
            LEGACY_FOLDER_SELECTION_VERSION,
        )
        if (currentVersion >= SettingsPreferences.CURRENT_MUSIC_FOLDER_SELECTION_VERSION) {
            return true
        }

        val legacyUris = prefs
            .getStringSet(SettingsPreferences.KEY_MUSIC_FOLDER_URIS, emptySet())
            .orEmpty()
            .toSet()
        legacyUris.forEach { uriString ->
            runCatching { uriString.toUri() }.getOrNull()?.let(::releaseGrant)
        }

        return prefs.edit()
            .remove(SettingsPreferences.KEY_MUSIC_FOLDER_URIS)
            .putInt(
                SettingsPreferences.KEY_MUSIC_FOLDER_SELECTION_VERSION,
                SettingsPreferences.CURRENT_MUSIC_FOLDER_SELECTION_VERSION,
            )
            .commit()
    }

    /**
     * Commits [uris] durably. `commit() == false` may already have changed the in-memory view,
     * so on failure the [previous] set is restored in memory to keep reads consistent with disk.
     */
    private fun writeUriStrings(uris: Set<String>, previous: Set<String>): Boolean {
        val committed = prefs.edit()
            // Defensive copy: the set handed to SharedPreferences must not be one we mutate.
            .putStringSet(SettingsPreferences.KEY_MUSIC_FOLDER_URIS, LinkedHashSet(uris))
            .commit()
        if (!committed) {
            runCatching {
                prefs.edit()
                    .putStringSet(SettingsPreferences.KEY_MUSIC_FOLDER_URIS, LinkedHashSet(previous))
                    .apply()
            }
        }
        return committed
    }

    private fun releaseGrant(treeUri: Uri) {
        runCatching {
            contentResolver.releasePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    /** Builds selection signatures from persistent folder identities. */
    companion object {
        private const val LEGACY_FOLDER_SELECTION_VERSION: Int = 0

        /** Prefix that distinguishes identity-based signatures from the legacy path format. */
        internal const val SIGNATURE_PREFIX: String = "v2"

        /**
         * Builds the deterministic fingerprint of the folders whose grant is held.
         *
         * Each folder contributes its persistent identity (provider authority + tree document
         * ID), which does not depend on locale, mount state, MediaStore availability, or the
         * order folders were added. Identities are sorted and length-prefixed, so no
         * combination of IDs can serialise ambiguously. Legacy `volume:path` signatures never
         * match this format, which triggers one safe rebuild without asking the user to pick
         * folders again.
         *
         * @param entries Stored folders with their status.
         * @return Signature, or an empty string when no grant is held.
         */
        internal fun signatureOf(entries: List<MusicFolderEntry>): String {
            val identities = entries
                .filter { it.status == MusicFolderEntryStatus.AVAILABLE || it.status == MusicFolderEntryStatus.STORAGE_UNAVAILABLE }
                .mapNotNull { entry -> entry.scope?.let { "${it.providerAuthority}\u0000${it.treeDocumentId}" } }
                .distinct()
                .sorted()
            if (identities.isEmpty()) return ""
            return buildString {
                append(SIGNATURE_PREFIX)
                identities.forEach { identity -> append(';').append(identity.length).append(':').append(identity) }
            }
        }
    }
}
