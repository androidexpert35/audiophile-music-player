package com.androidexpert35.audiophilemusicplayer.data.scanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** Tag reads run a few at a time but must come back in walk order, never more than the bound at once. */
class BoundedParallelMapTest {

    @Test
    fun `results keep input order even when later elements finish first`() = runBlocking {
        val input = (1..50).toList()

        val output = withContext(Dispatchers.Default) {
            input.mapBounded(parallelism = 4) { value ->
                delay((50 - value).toLong() % 7)
                value * 10
            }
        }

        assertEquals(input.map { it * 10 }, output)
    }

    @Test
    fun `never runs more transforms at once than the bound`() = runBlocking {
        val running = AtomicInteger(0)
        val peak = AtomicInteger(0)

        withContext(Dispatchers.Default) {
            (1..40).toList().mapBounded(parallelism = 3) {
                val now = running.incrementAndGet()
                peak.accumulateAndGet(now, ::maxOf)
                delay(5)
                running.decrementAndGet()
            }
        }

        assertTrue("peak was ${peak.get()}", peak.get() in 1..3)
    }

    @Test
    fun `an empty list returns without starting workers`() = runBlocking {
        assertEquals(emptyList<Int>(), emptyList<Int>().mapBounded { error("must not run") })
    }

    @Test(expected = IllegalStateException::class)
    fun `a failing transform fails the whole map`(): Unit = runBlocking {
        (1..10).toList().mapBounded(parallelism = 2) { if (it == 5) error("boom") else it }
    }
}
