package com.androidexpert35.audiophilemusicplayer.data.scanner

import android.content.ContentResolver
import android.database.Cursor
import android.os.CancellationSignal
import android.provider.DocumentsContract
import com.androidexpert35.audiophilemusicplayer.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Walks every granted music folder **once per scan** and classifies what it finds.
 *
 * This is the single Storage Access Framework traversal shared by conventional audio, DSD and
 * playlists (it replaces the separate walks `DsdFileScanner` and `M3uFileScanner` used to run).
 * It is a Data-layer component: framework types stay inside it and its callers.
 *
 * Rules, all deliberate:
 * - **Iterative.** An explicit stack replaces recursion; a tree nested deeper than
 *   [MAX_DEPTH] is treated as a provider loop and fails the walk.
 * - **Strict listings.** Every directory is listed through
 *   [DocumentTreeQueries.queryChildren]; a missing, loading or failed listing throws
 *   [IncompleteDocumentListingException] instead of reading as empty. Each cursor is closed
 *   before the next directory is opened.
 * - **Optional columns.** Size and modification time may be absent or `NULL`. If a provider
 *   rejects the projection, the listing is retried once with the minimal columns, and that
 *   provider is listed minimally for the rest of the walk. A row without a document ID, or
 *   one that cannot be told apart from a directory, makes coverage uncertain and fails the walk.
 * - **Visited once.** Directories and files are keyed by provider authority + document ID, so a
 *   folder reachable through two overlapping grants, or a provider cycle, is visited once.
 * - **Never above the root.** Children are reached only through
 *   `buildChildDocumentsUriUsingTree` / `buildDocumentUriUsingTree` on the granted tree; no URI
 *   is concatenated and no filesystem path is touched.
 * - **Same exclusions as before.** Hidden directories and the `Android` data tree are skipped.
 *   Conventional audio additionally skips hidden files and directories below a `.nomedia`
 *   marker, which is what MediaStore — its previous only source — always excluded; DSD and
 *   playlists keep their existing behaviour, so the collection is not silently widened.
 * - **Cancellable.** Cancellation is checked per directory and per row and forwarded to the
 *   provider through a [CancellationSignal] where the platform supports it.
 *
 * @property contentResolver Resolver used for the provider queries.
 * @property ioDispatcher Dispatcher for the blocking provider calls.
 */
@Singleton
class SafTreeWalker @Inject constructor(
    private val contentResolver: ContentResolver,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * Walks [folders] and returns every library-relevant document they contain.
     *
     * @param folders Readable granted folders. An empty list yields [SafWalkResult.EMPTY]
     *   without any provider call — there is no whole-device fallback.
     * @return Complete classified result.
     * @throws IncompleteDocumentListingException When any directory cannot be listed completely.
     * @throws SecurityException When a grant no longer covers its tree.
     */
    suspend fun walk(folders: List<MusicFolderScope>): SafWalkResult = withContext(ioDispatcher) {
        if (folders.isEmpty()) return@withContext SafWalkResult.EMPTY

        val signal = newCancellationSignal()
        val cancellationHandle = coroutineContext[Job]?.invokeOnCompletion { signal?.cancel() }
        try {
            WalkState(signal).apply { folders.forEach { folder -> walkFolder(folder) } }.toResult()
        } finally {
            cancellationHandle?.dispose()
        }
    }

    /** Mutable accumulator for one walk. */
    private inner class WalkState(private val signal: CancellationSignal?) {
        private val visitedKeys = HashSet<String>()
        private val minimalProjectionAuthorities = HashSet<String>()
        private val audio = ArrayList<SafDocument>()
        private val dsd = ArrayList<SafDocument>()
        private val playlists = ArrayList<SafDocument>()
        private var directoriesVisited = 0
        private var duplicateVisitsSkipped = 0
        private var excludedByPolicy = 0

        suspend fun walkFolder(folder: MusicFolderScope) {
            val stack = ArrayDeque<DirectoryFrame>()
            stack.addLast(DirectoryFrame(folder.treeDocumentId, emptyList(), belowNoMedia = false))

            while (stack.isNotEmpty()) {
                coroutineContext.ensureActive()
                val frame = stack.removeLast()
                if (!visitedKeys.add(SafDocument.documentKeyOf(folder.providerAuthority, frame.documentId))) {
                    duplicateVisitsSkipped++
                    continue
                }
                if (frame.segments.size > MAX_DEPTH) {
                    throw IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.TOO_DEEP)
                }
                directoriesVisited++

                val children = listDirectory(folder, frame.documentId)
                val belowNoMedia = frame.belowNoMedia ||
                    children.any { child -> !child.isDirectory && child.name == NO_MEDIA_MARKER }

                // Pushed in reverse so the stack pops directories in listing order.
                children.asReversed()
                    .filter { child -> child.isDirectory && !isExcludedDirectory(child.name) }
                    .forEach { child -> stack.addLast(DirectoryFrame(child.documentId, frame.segments + child.name, belowNoMedia)) }

                for (child in children) {
                    coroutineContext.ensureActive()
                    if (child.isDirectory) continue
                    val kind = SafDocumentClassifier.classify(child.name, child.mimeType) ?: continue
                    if (!visitedKeys.add(SafDocument.documentKeyOf(folder.providerAuthority, child.documentId))) {
                        duplicateVisitsSkipped++
                        continue
                    }
                    if (kind == SafDocumentKind.AUDIO && (child.name.startsWith(".") || belowNoMedia)) {
                        excludedByPolicy++
                        continue
                    }
                    val document = SafDocument(
                        folder = folder,
                        documentId = child.documentId,
                        documentUri = DocumentsContract.buildDocumentUriUsingTree(folder.treeUri, child.documentId).toString(),
                        displayName = child.name,
                        mimeType = child.mimeType,
                        sizeBytes = child.sizeBytes,
                        lastModifiedMs = child.lastModifiedMs,
                        parentSegments = frame.segments,
                        kind = kind,
                    )
                    when (kind) {
                        SafDocumentKind.AUDIO -> audio += document
                        SafDocumentKind.DSD -> dsd += document
                        SafDocumentKind.PLAYLIST -> playlists += document
                    }
                }
            }
        }

        /**
         * Lists one directory into plain rows and closes the cursor before returning, so at most
         * one provider cursor is open at any time.
         */
        private fun listDirectory(folder: MusicFolderScope, documentId: String): List<ChildRow> {
            val authority = folder.providerAuthority
            val cursor = if (authority in minimalProjectionAuthorities) {
                query(folder, documentId, MINIMAL_PROJECTION)
            } else {
                try {
                    query(folder, documentId, FULL_PROJECTION)
                } catch (rejected: IllegalArgumentException) {
                    // Some providers reject optional columns outright. Retry once with the
                    // columns every provider must support, and remember the provider.
                    minimalProjectionAuthorities += authority
                    query(folder, documentId, MINIMAL_PROJECTION)
                }
            }
            return cursor.use(::readRows)
        }

        private fun query(folder: MusicFolderScope, documentId: String, projection: Array<String>): Cursor = try {
            DocumentTreeQueries.queryChildren(contentResolver, folder.treeUri, documentId, projection, signal)
        } catch (rejected: IllegalArgumentException) {
            if (projection === MINIMAL_PROJECTION) {
                throw IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.MISSING_COLUMNS)
            }
            throw rejected
        }

        fun toResult(): SafWalkResult = SafWalkResult(
            audio = audio,
            dsd = dsd,
            playlists = playlists,
            directoriesVisited = directoriesVisited,
            duplicateVisitsSkipped = duplicateVisitsSkipped,
            excludedByPolicy = excludedByPolicy,
        )
    }

    /**
     * Copies a listing into [ChildRow]s, failing when a row cannot be identified or classified.
     *
     * Internal so the row rules are unit-testable with a plain cursor fake.
     */
    internal fun readRows(cursor: Cursor): List<ChildRow> {
        val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        if (idIndex < 0 || mimeIndex < 0) {
            throw IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.MISSING_COLUMNS)
        }
        val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
        val modifiedIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

        val rows = ArrayList<ChildRow>()
        while (cursor.moveToNext()) {
            val documentId = if (cursor.isNull(idIndex)) null else cursor.getString(idIndex)
            if (documentId.isNullOrEmpty()) {
                throw IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.UNIDENTIFIED_ENTRY)
            }
            val name = if (nameIndex < 0 || cursor.isNull(nameIndex)) "" else cursor.getString(nameIndex).orEmpty()
            val mimeType = if (cursor.isNull(mimeIndex)) "" else cursor.getString(mimeIndex).orEmpty()
            // Without a MIME type a row is a file only if its name says so; otherwise it might
            // be a directory the provider failed to describe, and skipping it could hide a
            // whole subtree from the catalogue.
            if (mimeType.isEmpty() && !SafDocumentClassifier.hasExtension(name)) {
                throw IncompleteDocumentListingException(IncompleteDocumentListingException.Reason.UNIDENTIFIED_ENTRY)
            }
            rows += ChildRow(
                documentId = documentId,
                name = name,
                mimeType = mimeType,
                isDirectory = mimeType == DocumentsContract.Document.MIME_TYPE_DIR,
                sizeBytes = DocumentTreeQueries.optionalLong(cursor, sizeIndex),
                lastModifiedMs = DocumentTreeQueries.optionalLong(cursor, modifiedIndex),
            )
        }
        return rows
    }

    /**
     * Creates a provider cancellation signal, or `null` where the platform class is unavailable
     * (plain JVM unit tests); cancellation is then still honoured between rows.
     */
    private fun newCancellationSignal(): CancellationSignal? = runCatching { CancellationSignal() }.getOrNull()

    private fun isExcludedDirectory(name: String): Boolean = name.startsWith(".") || name == ANDROID_DATA_DIR

    /**
     * One row of a directory listing.
     *
     * @property documentId Provider document ID.
     * @property name Display name, empty when not reported.
     * @property mimeType MIME type, empty when not reported.
     * @property isDirectory Whether the row is a directory.
     * @property sizeBytes Size, `0` when not reported.
     * @property lastModifiedMs Modification time, `0` when not reported.
     */
    internal data class ChildRow(
        val documentId: String,
        val name: String,
        val mimeType: String,
        val isDirectory: Boolean,
        val sizeBytes: Long,
        val lastModifiedMs: Long,
    )

    /** A directory still to be listed, with its path below the folder root. */
    private data class DirectoryFrame(
        val documentId: String,
        val segments: List<String>,
        val belowNoMedia: Boolean,
    )

    private companion object {
        /** Directory name of the Android app-data tree, never walked for user media. */
        const val ANDROID_DATA_DIR = "Android"

        /** Marker file that hides a directory's media from MediaStore. */
        const val NO_MEDIA_MARKER = ".nomedia"

        /** Nesting depth beyond which a tree is assumed to be a provider loop. */
        const val MAX_DEPTH = 64

        val FULL_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        val MINIMAL_PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
    }
}
