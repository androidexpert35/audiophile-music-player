package com.androidexpert35.audiophilemusicplayer.data.local

import androidx.room.withTransaction
import javax.inject.Inject

/**
 * [LibraryTransactionRunner] backed by the app's single [AudiophileDatabase] instance.
 *
 * DAO methods annotated with `@Transaction` join the outer transaction, so nested catalogue and
 * playlist replacements commit or roll back together.
 *
 * @property database The same database instance every DAO is obtained from.
 */
class RoomLibraryTransactionRunner @Inject constructor(
    private val database: AudiophileDatabase,
) : LibraryTransactionRunner {

    override suspend fun <R> inTransaction(block: suspend () -> R): R = database.withTransaction(block)
}
