package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaDayLayoutTest {

    @Test
    fun fullDayVectorT408() {
        val l = DayAgenda.layoutTimeline(408, listOf(45, 30, 90, 60, 135, 180, 240))
        assertEquals(listOf(32, 32, 32, 32, 37, 49, 66), l.heights)
        assertEquals(listOf(0, 34, 68, 102, 136, 175, 226), l.tops)
        assertEquals(116, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(408, l.contentHeight)
    }

    @Test
    fun sparseDayVectorT532() {
        val l = DayAgenda.layoutTimeline(532, listOf(60, 90))
        assertEquals(listOf(32, 33), l.heights)
        assertEquals(listOf(0, 34), l.tops)
        assertEquals(465, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(532, l.contentHeight)
    }

    @Test
    fun vectorT532_120_60_180() {
        val l = DayAgenda.layoutTimeline(532, listOf(120, 60, 180))
        assertEquals(listOf(44, 32, 66), l.heights)
        assertEquals(listOf(0, 46, 80), l.tops)
        assertEquals(386, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(532, l.contentHeight)
    }

    @Test
    fun vectorT532_90_60_150() {
        val l = DayAgenda.layoutTimeline(532, listOf(90, 60, 150))
        assertEquals(listOf(33, 32, 55), l.heights)
        assertEquals(listOf(0, 35, 69), l.tops)
        assertEquals(408, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(532, l.contentHeight)
    }

    @Test
    fun vectorT319_90_60_180() {
        val l = DayAgenda.layoutTimeline(319, listOf(90, 60, 180))
        assertEquals(listOf(32, 32, 39), l.heights)
        assertEquals(listOf(0, 34, 68), l.tops)
        assertEquals(212, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(319, l.contentHeight)
    }

    @Test
    fun vectorT504_30_420_60_240() {
        val l = DayAgenda.layoutTimeline(504, listOf(30, 420, 60, 240))
        assertEquals(listOf(32, 145, 32, 83), l.heights)
        assertEquals(listOf(0, 34, 181, 215), l.tops)
        assertEquals(206, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(504, l.contentHeight)
    }

    @Test
    fun overflowVectorT532_18x30Scrolls() {
        val l = DayAgenda.layoutTimeline(532, List(18) { 30 })
        assertEquals(List(18) { 32 }, l.heights)
        assertEquals(List(18) { it * 34 }, l.tops)
        assertEquals(0, l.leftover)
        assertTrue(l.scrolls)
        assertEquals(610, l.contentHeight)
    }

    @Test
    fun emptyDayHasNoBlocksAndFullLeftover() {
        val l = DayAgenda.layoutTimeline(532, emptyList())
        assertTrue(l.heights.isEmpty())
        assertTrue(l.tops.isEmpty())
        assertEquals(532, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(532, l.contentHeight)
    }

    @Test
    fun oneWholeDayEventScalesToT() {
        val l = DayAgenda.layoutTimeline(100, listOf(1440))
        assertEquals(listOf(100), l.heights)
        assertEquals(listOf(0), l.tops)
        assertEquals(0, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(100, l.contentHeight)
    }

    @Test
    fun oneMinuteEventHitsTheFloor() {
        val l = DayAgenda.layoutTimeline(100, listOf(1))
        assertEquals(listOf(32), l.heights)
        assertEquals(68, l.leftover)
        assertFalse(l.scrolls)
        assertEquals(100, l.contentHeight)
    }

    @Test
    fun unscheduledMinutesCountsOverlapsOnce() {
        assertEquals(
            750,
            DayAgenda.unscheduledMinutes(
                listOf(540 to 570, 600 to 1020, 780 to 840, 1200 to 1440),
            ),
        )
        assertEquals(
            1320,
            DayAgenda.unscheduledMinutes(listOf(540 to 600, 570 to 660)),
        )
        assertEquals(1440, DayAgenda.unscheduledMinutes(emptyList()))
        assertEquals("13 h unscheduled", Copy.agendaUnscheduledCaption(750))
        assertEquals("22 h unscheduled", Copy.agendaUnscheduledCaption(1320))
    }
}
