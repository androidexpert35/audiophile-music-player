package com.androidexpert35.audiophilemusicplayer.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.androidexpert35.audiophilemusicplayer.data.local.entity.ArtistImageCacheEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Lets Room validate the 16 → 17 table on real SQLite, which the JVM SQL-string test cannot do. */
@RunWith(AndroidJUnit4::class)
class ArtistImageCacheMigrationTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun migrationFrom16IsAcceptedByRoomAndKeepsUserRows() {
        val name = "migration_16_17_test.db"
        context.deleteDatabase(name)
        try {
            Room.databaseBuilder(context, AudiophileDatabase::class.java, name).build().apply {
                openHelper.writableDatabase.run {
                    execSQL("INSERT INTO liked_songs (trackId, likedAt) VALUES (42, 1)")
                    execSQL("DROP TABLE artist_image_cache")
                    execSQL("PRAGMA user_version = 16")
                }
                close()
            }
            val migrated = Room.databaseBuilder(context, AudiophileDatabase::class.java, name)
                .addMigrations(AudiophileDatabase.MIGRATION_16_17)
                .build()
            try {
                runBlocking {
                    val dao = migrated.artistImageCacheDao()
                    dao.upsert(ArtistImageCacheEntity("tomas rehn", null, 1L))
                    dao.upsert(ArtistImageCacheEntity("aria lenz", "https://cdn.example/a.jpg", 2L))
                    assertEquals(null, dao.getByKey("tomas rehn")?.imageUrl)
                    assertEquals(listOf("aria lenz"), migrated.libraryIndexDao().getFoundArtistImages().map { it.nameKey })
                    assertEquals(listOf(42L), migrated.likedSongDao().getLikedSongs().map { it.trackId })
                }
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
