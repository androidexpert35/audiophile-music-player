package com.androidexpert35.audiophilemusicplayer.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertTrue
import org.junit.Test

class Migration16To17Test {
    @Test
    fun `migration only adds the artist image cache table`() {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)
        val sql = slot<String>()

        AudiophileDatabase.MIGRATION_16_17.migrate(db)

        verify(exactly = 1) { db.execSQL(capture(sql)) }
        assertTrue(sql.captured.startsWith("CREATE TABLE IF NOT EXISTS `artist_image_cache`"))
        assertTrue(sql.captured.contains("`imageUrl` TEXT,"))
        assertTrue(sql.captured.contains("PRIMARY KEY(`nameKey`)"))
    }
}
