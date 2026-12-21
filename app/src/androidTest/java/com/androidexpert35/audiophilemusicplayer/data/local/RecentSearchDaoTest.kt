package com.androidexpert35.audiophilemusicplayer.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.data.local.dao.RecentSearchDao
import com.androidexpert35.audiophilemusicplayer.data.local.entity.RecentSearchEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the Search history statements on real SQLite, which JVM tests cannot do. */
@RunWith(AndroidJUnit4::class)
class RecentSearchDaoTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: AudiophileDatabase
    private lateinit var dao: RecentSearchDao

    @Before
    fun open() {
        database = Room.inMemoryDatabaseBuilder(context, AudiophileDatabase::class.java).build()
        dao = database.recentSearchDao()
    }

    @After
    fun close() = database.close()

    private fun keys() = runBlocking { dao.observeRecentSearches().first().map { it.itemKey } }

    private fun record(key: String, at: Long, kind: String = "TRACK") =
        runBlocking { dao.record(RecentSearchEntity(kind, key, at), keep = 10) }

    @Test
    fun reopenedItemIsStoredOnceAndMovesToTheTop() {
        record("a", 1)
        record("b", 2)
        record("a", 3)
        assertEquals(listOf("a", "b"), keys())
    }

    @Test
    fun sameKeyOfAnotherKindIsADifferentItem() {
        record("1", 1, kind = "ALBUM")
        record("1", 2, kind = "TRACK")
        assertEquals(listOf("1", "1"), keys())
    }

    @Test
    fun onlyTheLatestTenAreKeptEvenInTheSameMillisecond() {
        (1..12).forEach { record(it.toString(), at = 5) }
        assertEquals((12 downTo 3).map(Int::toString), keys())
    }

    @Test
    fun newestItemStaysFirstWhenTheClockMovedBack() {
        (1..10).forEach { record(it.toString(), at = 100L + it) }
        record("late", at = 50)
        assertEquals("late", keys().first())
        assertEquals(10, keys().size)
    }

    @Test
    fun clearEmptiesTheHistory() {
        record("a", 1)
        runBlocking { dao.clear() }
        assertEquals(emptyList<String>(), keys())
    }

    /**
     * Rebuilds a version 15 file from the current one, then lets Room migrate and validate it:
     * opening fails if the migrated table differs from the entity.
     */
    @Test
    fun migrationFrom15IsAcceptedByRoomAndKeepsUserRows() {
        val name = "migration_15_16_test.db"
        context.deleteDatabase(name)
        try {
            Room.databaseBuilder(context, AudiophileDatabase::class.java, name).build().apply {
                openHelper.writableDatabase.run {
                    execSQL("INSERT INTO liked_songs (trackId, likedAt) VALUES (42, 1)")
                    execSQL("DROP TABLE recent_searches")
                    execSQL("PRAGMA user_version = 15")
                }
                close()
            }
            val migrated = Room.databaseBuilder(context, AudiophileDatabase::class.java, name)
                .addMigrations(AudiophileDatabase.MIGRATION_15_16, AudiophileDatabase.MIGRATION_16_17)
                .build()
            try {
                runBlocking {
                    migrated.recentSearchDao().record(RecentSearchEntity("TRACK", "42", 1), keep = 10)
                    assertEquals(listOf(42L), migrated.likedSongDao().getLikedSongs().map { it.trackId })
                    assertEquals(1, migrated.recentSearchDao().observeRecentSearches().first().size)
                }
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
