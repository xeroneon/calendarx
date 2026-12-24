package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AgendaDayHitTest {
    private val frameOneLayout =
        DayAgenda.layoutTimeline(408, listOf(45, 30, 90, 60, 135, 180, 240))

    @Test
    fun blockAtVectorFromTheDesign() {
        assertEquals(0, DayAgenda.blockAt(frameOneLayout, 0f))
        assertEquals(0, DayAgenda.blockAt(frameOneLayout, 32.9f))
        assertEquals(1, DayAgenda.blockAt(frameOneLayout, 33f))
        assertEquals(6, DayAgenda.blockAt(frameOneLayout, 292f))
        assertEquals(6, DayAgenda.blockAt(frameOneLayout, 304f))
        assertNull(DayAgenda.blockAt(frameOneLayout, 305f))
    }

    @Test
    fun blockAtRejectsNegativeAndFarTaps() {
        assertNull(DayAgenda.blockAt(frameOneLayout, -0.1f))
        assertNull(DayAgenda.blockAt(frameOneLayout, 10_000f))
        assertNull(DayAgenda.blockAt(DayAgenda.layoutTimeline(532, emptyList()), 10f))
    }

    @Test
    fun shortBlockGetsAReadableBandThroughTheMidpointSplit() {
        val layout = DayAgenda.layoutTimeline(532, listOf(60, 90))
        // Centres 16 and 50.5 split at 33.25; a 32 dp block still owns a 33.25 dp band.
        assertEquals(0, DayAgenda.blockAt(layout, 33.2f))
        assertEquals(1, DayAgenda.blockAt(layout, 33.3f))
        assertEquals(1, DayAgenda.blockAt(layout, 78.9f))
    }

    @Test
    fun everyTouchInAScrollingStackHitsABlock() {
        val layout = DayAgenda.layoutTimeline(532, List(18) { 30 })
        var y = 0f
        while (y < layout.contentHeight) {
            assertNotNull("y=$y should hit a block", DayAgenda.blockAt(layout, y))
            y += 0.5f
        }
    }

    @Test
    fun thePlusTwelveTailOpensTheLastBlockThenDies() {
        val layout = DayAgenda.layoutTimeline(532, listOf(60, 90))
        val lastBottom = layout.tops[1] + layout.heights[1] // 34 + 33 = 67
        assertEquals(1, DayAgenda.blockAt(layout, lastBottom + 11.9f))
        assertEquals(1, DayAgenda.blockAt(layout, lastBottom + 12f))
        assertNull(DayAgenda.blockAt(layout, lastBottom + 12.1f))
    }
}
