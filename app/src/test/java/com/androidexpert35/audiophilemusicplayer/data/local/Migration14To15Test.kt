package com.androidexpert35.audiophilemusicplayer.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.Test

class Migration14To15Test {
    @Test
    fun `migration adds bitrate and refreshes the existing index`() {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)

        AudiophileDatabase.MIGRATION_14_15.migrate(db)

        verifyOrder {
            db.execSQL("ALTER TABLE tracks ADD COLUMN bitrateKbps INTEGER")
            db.execSQL("DELETE FROM library_index_state")
        }
        verify(exactly = 2) { db.execSQL(any()) }
    }
}
