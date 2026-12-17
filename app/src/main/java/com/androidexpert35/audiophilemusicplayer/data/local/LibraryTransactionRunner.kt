package com.androidexpert35.audiophilemusicplayer.data.local

/**
 * Runs several library-cache writes as one all-or-nothing database transaction.
 *
 * The catalogue (tracks, albums, artists, index state) and the imported playlists live in
 * different DAOs; replacing them through this runner guarantees that a failure in the second
 * write rolls back the first instead of leaving a catalogue whose playlists point at a
 * different scan.
 */
interface LibraryTransactionRunner {
    /**
     * Executes [block] inside a single database transaction.
     *
     * @param block Suspending writes to commit together. Must not perform file I/O.
     * @return The block's result once the transaction has committed.
     */
    suspend fun <R> inTransaction(block: suspend () -> R): R
}
