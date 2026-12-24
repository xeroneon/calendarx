package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Design rev 5, §12.6 swipe vectors (all values dp / dp-per-second). */
class AgendaDaySwipeTest {

    @Test
    fun swipeLockVectors() {
        assertEquals(SwipeAxis.Horizontal, swipeLock(9f, 2f, 8f))
        assertEquals(SwipeAxis.Horizontal, swipeLock(12f, 7f, 8f))
        assertEquals(SwipeAxis.None, swipeLock(10f, 7f, 8f))
        assertEquals(SwipeAxis.None, swipeLock(6f, 0f, 8f))
        assertEquals(SwipeAxis.Vertical, swipeLock(8f, 9f, 8f))
        assertEquals(SwipeAxis.Vertical, swipeLock(7f, 9f, 8f))
        assertEquals(SwipeAxis.Vertical, swipeLock(9f, 9f, 8f))
    }

    @Test
    fun swipeClampVectors() {
        assertEquals(-126f, swipeClamp(-200f, 360f), 0.01f)
        assertEquals(126f, swipeClamp(200f, 360f), 0.01f)
        assertEquals(-60f, swipeClamp(-60f, 360f), 0.01f)
        assertEquals(0f, swipeClamp(0f, 360f), 0.01f)
        assertEquals(-143.85f, swipeClamp(-400f, 411f), 0.05f)
        assertEquals(143.85f, swipeClamp(400f, 411f), 0.05f)
    }

    @Test
    fun swipeAlphaVectors() {
        assertEquals(1f, swipeAlpha(0f, 360f), 1e-3f)
        assertEquals(0.865f, swipeAlpha(-108f, 360f), 1e-3f)
        assertEquals(0.8425f, swipeAlpha(-126f, 360f), 1e-3f)
        assertEquals(0.55f, swipeAlpha(360f, 360f), 1e-3f)
        assertEquals(0.55f, swipeAlpha(-360f, 360f), 1e-3f)
    }

    @Test
    fun swipeCommitVectors() {
        assertEquals(1, swipeCommit(-108f, 0f, 360f))
        assertEquals(0, swipeCommit(-107.9f, 0f, 360f))
        assertEquals(1, swipeCommit(-107.9f, -600f, 360f))
        assertEquals(0, swipeCommit(-40f, -599f, 360f))
        assertEquals(1, swipeCommit(-40f, -600f, 360f))
        assertEquals(-1, swipeCommit(108f, 0f, 360f))
        assertEquals(-1, swipeCommit(30f, 600f, 360f))
        assertEquals(0, swipeCommit(0f, 0f, 360f))
        assertEquals(1, swipeCommit(-126f, 800f, 360f))
        assertEquals(-1, swipeCommit(126f, -800f, 360f))
    }

    @Test
    fun swipeOutMsVectors() {
        assertEquals(140, swipeOutMs(0f, 360f))
        assertEquals(124, swipeOutMs(-40f, 360f))
        assertEquals(98, swipeOutMs(-108f, 360f))
        assertEquals(91, swipeOutMs(-126f, 360f))
        assertEquals(80, swipeOutMs(-350f, 360f))
    }

    @Test
    fun slideDirectionVectors() {
        val dec22 = LocalDate.of(2026, 12, 22)
        assertEquals(1, slideDirection(dec22, LocalDate.of(2026, 12, 23)))
        assertEquals(-1, slideDirection(dec22, LocalDate.of(2026, 12, 21)))
        assertEquals(1, slideDirection(dec22, LocalDate.of(2026, 12, 28)))
        assertEquals(0, slideDirection(dec22, dec22))
    }
}
