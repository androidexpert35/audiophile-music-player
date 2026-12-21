package com.androidexpert35.audiophilemusicplayer.data.quality

import com.androidexpert35.audiophilemusicplayer.domain.model.quality.Spectrogram
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class SpectrogramFileCacheTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun spectrogram(seed: Int) = Spectrogram(
        cells = Random(seed).nextBytes(Spectrogram.COLUMNS * Spectrogram.ROWS),
        average = Random(seed + 1).nextBytes(Spectrogram.AVERAGE_POINTS),
        nyquistHz = 48_000,
        durationMs = 215_000L
    )

    private fun cache(maxBytes: Long = SpectrogramFileCache.MAX_BYTES) =
        SpectrogramFileCache(File(temp.root, "quality-spectrograms"), maxBytes)

    private fun file(id: Long) = File(temp.root, "quality-spectrograms/$id.aqs")

    @Test
    fun `production cap is 50 MB`() {
        assertEquals(50L * 1024 * 1024, SpectrogramFileCache.MAX_BYTES)
    }

    @Test
    fun `write then read gives back the same spectrogram`() {
        val cache = cache()
        val original = spectrogram(1)

        cache.write(7L, original, analyzerVersion = 1)
        val loaded = cache.read(7L, analyzerVersion = 1)

        assertNotNull(loaded)
        assertArrayEquals(original.cells, loaded!!.cells)
        assertArrayEquals(original.average, loaded.average)
        assertEquals(original.nyquistHz, loaded.nyquistHz)
        assertEquals(original.durationMs, loaded.durationMs)
        assertEquals(Spectrogram.COLUMNS, loaded.columns)
        assertEquals(Spectrogram.ROWS, loaded.rows)
    }

    @Test
    fun `missing file reads as null`() {
        assertNull(cache().read(99L, analyzerVersion = 1))
    }

    @Test
    fun `other analyzer version reads as null and drops the file`() {
        val cache = cache()
        cache.write(1L, spectrogram(1), analyzerVersion = 1)

        assertNull(cache.read(1L, analyzerVersion = 2))
        assertFalse(file(1L).exists())
    }

    @Test
    fun `truncated file reads as null and is deleted`() {
        val cache = cache()
        cache.write(1L, spectrogram(1), analyzerVersion = 1)
        val bytes = file(1L).readBytes()
        file(1L).writeBytes(bytes.copyOf(bytes.size / 2))

        assertNull(cache.read(1L, analyzerVersion = 1))
        assertFalse(file(1L).exists())
    }

    @Test
    fun `garbage file reads as null`() {
        val cache = cache()
        file(2L).parentFile!!.mkdirs()
        file(2L).writeBytes(Random(3).nextBytes(500))

        assertNull(cache.read(2L, analyzerVersion = 1))
    }

    @Test
    fun `exceeding the cap evicts the least recently used files first`() {
        // Random cells do not compress: one file is about 33 KB, so 80 KB holds two.
        val cache = cache(maxBytes = 80_000L)
        cache.write(1L, spectrogram(1), 1)
        file(1L).setLastModified(1_000L)
        cache.write(2L, spectrogram(2), 1)
        file(2L).setLastModified(2_000L)

        cache.write(3L, spectrogram(3), 1)

        assertFalse("oldest evicted", file(1L).exists())
        assertTrue(file(2L).exists())
        assertTrue(file(3L).exists())

        file(3L).setLastModified(3_000L)
        assertNotNull("reading refreshes recency", cache.read(2L, 1))
        cache.write(4L, spectrogram(4), 1)

        assertFalse("least recently used evicted", file(3L).exists())
        assertTrue(file(2L).exists())
        assertTrue(file(4L).exists())
    }

    @Test
    fun `retainOnly deletes files of unknown tracks`() {
        val cache = cache()
        cache.write(1L, spectrogram(1), 1)
        cache.write(2L, spectrogram(2), 1)

        cache.retainOnly(setOf(2L))

        assertFalse(file(1L).exists())
        assertTrue(file(2L).exists())
    }
}
