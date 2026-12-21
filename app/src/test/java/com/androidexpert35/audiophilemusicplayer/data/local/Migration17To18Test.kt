package com.androidexpert35.audiophilemusicplayer.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertTrue
import org.junit.Test

class Migration17To18Test {
    @Test
    fun `migration only adds the quality reports table`() {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)
        val sql = slot<String>()

        AudiophileDatabase.MIGRATION_17_18.migrate(db)

        verify(exactly = 1) { db.execSQL(capture(sql)) }
        assertTrue(sql.captured.startsWith("CREATE TABLE IF NOT EXISTS `quality_reports`"))
        assertTrue(sql.captured.contains("`sourceGuess` TEXT,"))
        assertTrue(sql.captured.contains("`dynamicRange` INTEGER,"))
        assertTrue(sql.captured.contains("`evidence` TEXT NOT NULL"))
        assertTrue(sql.captured.contains("PRIMARY KEY(`trackId`)"))
        assertTrue(!sql.captured.contains("FOREIGN KEY"))
    }
}
