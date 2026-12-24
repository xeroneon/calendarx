package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeekTapTargetTest {
    private fun box(left: Float, top: Float, width: Float, height: Float) =
        WeekTapBox(left, top, width, height)

    @Test
    fun exactBodyHitWinsOverNeighbouringTouchSlop() {
        // A 16 dp block at 09:00 and a 60 dp block directly below it; A's centre sits inside B's slop.
        val a = box(left = 50f, top = 396f, width = 45f, height = 16f)
        val b = box(left = 50f, top = 413f, width = 45f, height = 44f)
        assertEquals(0, SpanModel.weekTapTarget(listOf(a, b), 60f, 404f))
        assertEquals(1, SpanModel.weekTapTarget(listOf(a, b), 60f, 430f))
    }

    @Test
    fun smallSpanIsTappableAcrossItsComfortableHitArea() {
        val short = box(left = 10f, top = 400f, width = 40f, height = 16f)
        // Centre and up to 16 dp above/below (48 dp total slop) still resolve to the block.
        assertEquals(0, SpanModel.weekTapTarget(listOf(short), 20f, 408f))
        assertEquals(0, SpanModel.weekTapTarget(listOf(short), 20f, 386f))
        assertEquals(0, SpanModel.weekTapTarget(listOf(short), 20f, 431f))
        assertNull(SpanModel.weekTapTarget(listOf(short), 20f, 380f))
    }

    @Test
    fun touchSlopPicksNearestSpanInGap() {
        val a = box(left = 0f, top = 400f, width = 40f, height = 16f) // centre 408
        val b = box(left = 0f, top = 420f, width = 40f, height = 16f) // centre 428
        assertEquals(0, SpanModel.weekTapTarget(listOf(a, b), 10f, 417f))
        assertEquals(1, SpanModel.weekTapTarget(listOf(a, b), 10f, 419f))
    }

    @Test
    fun slopNeverExpandsHorizontallyIntoNeighbouringLane() {
        val lane0 = box(left = 0f, top = 400f, width = 20f, height = 16f)
        val lane1 = box(left = 21f, top = 400f, width = 20f, height = 16f)
        assertEquals(0, SpanModel.weekTapTarget(listOf(lane0, lane1), 5f, 408f))
        assertEquals(1, SpanModel.weekTapTarget(listOf(lane0, lane1), 30f, 408f))
        // x=20.5 is inside neither lane's horizontal range: no bleed across the 1 dp lane gutter.
        assertNull(SpanModel.weekTapTarget(listOf(lane0, lane1), 20.5f, 408f))
    }

    @Test
    fun emptyListAndFarTapReturnNull() {
        assertNull(SpanModel.weekTapTarget(emptyList(), 0f, 0f))
        val span = box(left = 10f, top = 400f, width = 40f, height = 16f)
        assertNull(SpanModel.weekTapTarget(listOf(span), 80f, 408f))
        assertNull(SpanModel.weekTapTarget(listOf(span), 20f, 800f))
    }
}
