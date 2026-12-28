package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers the single position shared by the finger, Back and the settle spring. */
class OverlayMotionStateTest {

    private val clock = BroadcastFrameClock()
    private var timeNanos = 0L

    private fun TestScope.motion(open: Boolean) = OverlayMotionState(
        CoroutineScope(UnconfinedTestDispatcher(testScheduler) + clock + Job()), open
    )

    private fun frames(count: Int) = repeat(count) {
        timeNanos += 16_000_000L
        clock.sendFrame(timeNanos)
    }

    @Test
    fun `given a closed layer when settled open then it ends exactly shown`() = runTest {
        val motion = motion(open = false)
        motion.settle(open = true)
        frames(120)
        assertEquals(0f, motion.hidden, 0f)
    }

    @Test
    fun `given a dragged layer when released then it continues from the finger without a jump`() = runTest {
        val motion = motion(open = true)
        motion.dragBy(0.3f)
        motion.settle(open = false, releaseVelocity = 2f)
        frames(2)
        assertTrue("was ${motion.hidden}", motion.hidden in 0.3f..0.45f)
        frames(120)
        assertEquals(1f, motion.hidden, 0f)
    }

    @Test
    fun `given a leaving layer when reopened then it turns back from where it is`() = runTest {
        val motion = motion(open = true)
        motion.settle(open = false)
        frames(6)
        val caught = motion.hidden
        motion.settle(open = true)
        frames(1)
        assertEquals(caught, motion.hidden, 0.1f)
        frames(120)
        assertEquals(0f, motion.hidden, 0f)
    }

    @Test
    fun `given any drag when it leaves the travel then the position stays within it`() = runTest {
        val motion = motion(open = true)
        motion.dragBy(-5f)
        assertEquals(0f, motion.hidden, 0f)
        motion.dragBy(5f)
        assertEquals(1f, motion.hidden, 0f)
    }
}
