package com.androidexpert35.audiophilemusicplayer.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertTrue
import org.junit.Test

class Migration15To16Test {
    @Test
    fun `migration only adds the recent searches table`() {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)
        val sql = slot<String>()

        AudiophileDatabase.MIGRATION_15_16.migrate(db)

        verify(exactly = 1) { db.execSQL(capture(sql)) }
        assertTrue(sql.captured.startsWith("CREATE TABLE IF NOT EXISTS `recent_searches`"))
        assertTrue(sql.captured.contains("PRIMARY KEY(`kind`, `itemKey`)"))
    }
}
