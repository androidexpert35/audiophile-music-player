package com.androidexpert35.audiophilemusicplayer.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.mockk
import io.mockk.verifyOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The 13 → 14 migration only adds columns and clears the completion row: no user table is
 * dropped or rewritten, so likes, history, the queue and playlists survive the upgrade.
 */
class Migration13To14Test {

    @Test
    fun `given version 13 then identity columns are added and only the index state is cleared`() {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)

        AudiophileDatabase.MIGRATION_13_14.migrate(db)

        assertEquals(13, AudiophileDatabase.MIGRATION_13_14.startVersion)
        assertEquals(14, AudiophileDatabase.MIGRATION_13_14.endVersion)
        verifyOrder {
            db.execSQL("ALTER TABLE tracks ADD COLUMN documentKey TEXT")
            db.execSQL("ALTER TABLE tracks ADD COLUMN sourceLastModifiedMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE library_index_state ADD COLUMN audioPermissionGranted INTEGER NOT NULL DEFAULT 0")
            db.execSQL("DELETE FROM library_index_state")
        }
        io.mockk.verify(exactly = 4) { db.execSQL(any()) }
    }
}
