package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AgendaDayTierTest {
    @Test
    fun tierThresholdsAtFontScaleOne() {
        assertEquals(DayBlockTier.ONE_LINE, DayAgenda.tierFor(32))
        assertEquals(DayBlockTier.ONE_LINE, DayAgenda.tierFor(43))
        assertEquals(DayBlockTier.TWO_LINE, DayAgenda.tierFor(44))
        assertEquals(DayBlockTier.TWO_LINE, DayAgenda.tierFor(59))
        assertEquals(DayBlockTier.THREE_LINE, DayAgenda.tierFor(60))
        assertEquals(DayBlockTier.THREE_LINE, DayAgenda.tierFor(66))
    }

    @Test
    fun tierThresholdsStepDownWithFontScale() {
        assertEquals(DayBlockTier.ONE_LINE, DayAgenda.tierFor(66, 2f))
        assertEquals(DayBlockTier.ONE_LINE, DayAgenda.tierFor(49, 1.5f))
        // 44 dp at 1.5× is below 44 effective → one line; 90 dp at 1.5× is 60 → three lines.
        assertEquals(DayBlockTier.ONE_LINE, DayAgenda.tierFor(44, 1.5f))
        assertEquals(DayBlockTier.THREE_LINE, DayAgenda.tierFor(90, 1.5f))
    }
}
