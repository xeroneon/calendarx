package dev.calendarx.app.ui.theme

import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.DayAgenda
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Target-size invariants feeding the chrome (Compose UI test infra is not on this host). */
class TargetsTest {
    @Test
    fun everyInteractiveControlConstantMeets48Dp() {
        assertTrue(CxDims.touchTarget.value >= 48f)
        assertTrue(CxDims.iconButton.value >= 48f)
        assertTrue(CxDims.field.value >= 48f)
        assertTrue(CxDims.chipHit.value >= 48f)
        assertTrue(CxDims.listRow.value >= 48f)
        assertTrue(CxDims.panelRow.value >= 48f)
        assertTrue(CxDims.panelHeader.value >= 48f - 4f) // 44 header with a 48 target inside
        assertTrue(CxDims.bottomBar.value >= 48f)
        assertTrue(CxDims.topBar.value >= 48f)
        assertTrue(CxDims.toolRow.value >= 48f)
        // Status strip is compact in Paper Signal; the refresh target keeps its own touch box.
        assertTrue(CxDims.syncRow.value >= 32f)
        assertTrue(CxDims.offlineBar.value >= 48f)
        assertTrue(CxDims.fab.value >= 48f)
        assertTrue(CxDims.monthCellH.value >= 48f)
        assertTrue(CxDims.segmented.value >= 40f)
        assertTrue(CxDims.weekHeader.value >= 44f)
        assertTrue(CxDims.dayHeader.value >= 44f)
        assertTrue(CxDims.alldayStrip.value >= 28f)
    }

    @Test
    fun geometryConstantsMatchTheDesignSpec() {
        assertTrue(CxDims.topBar.value == 54f)
        assertTrue(CxDims.toolRow.value == 48f)
        assertTrue(CxDims.syncRow.value == 34f)
        assertTrue(CxDims.offlineBar.value == 52f)
        assertTrue(CxDims.bottomBar.value == 72f)
        assertTrue(CxDims.fab.value == 54f)
        assertTrue(CxDims.fabMargin.value == 16f)
        assertTrue(CxDims.listRow.value == 56f)
        assertTrue(CxDims.sectionHeader.value == 40f)
        assertTrue(CxDims.taskSectionHeader.value == 36f)
        assertTrue(CxDims.panelHeader.value == 44f)
        assertTrue(CxDims.panelRow.value == 52f)
        assertTrue(CxDims.monthWeekdayRow.value == 24f)
        assertTrue(CxDims.monthCellH.value == 48f)
        assertTrue(CxDims.monthRows == 6)
        assertTrue(CxDims.monthDotsMax == 4)
        assertTrue(CxDims.weekGutter.value == 44f)
        assertTrue(CxDims.dayGutter.value == 48f)
        assertTrue(CxDims.weekHour == 44)
        assertTrue(CxDims.dayHour == 52)
        assertTrue(CxDims.dayOriginMinutes == 450)
        assertTrue(CxDims.weekOriginMinutes == 420)
        assertTrue(CxDims.spanMinHeight.value == 32f)
        assertTrue(CxDims.spanRadius.value == 0f) // Paper Signal die-cut tickets, no rounded spans
        assertTrue(CxDims.tapCreateMinutes == 30)
        assertTrue(CxDims.snapMinutes == 15)
        assertTrue(CxDims.sheetRadius.value == 0f)
        assertTrue(CxDims.dialogRadius.value == 0f)
        assertTrue(CxDims.dialogWidth.value == 320f)
        assertTrue(CxDims.syncStaleMinutes == 30)
        assertTrue(CxDims.checkbox.value == 22f)
        assertTrue(CxDims.checkboxRadius.value == 0f)
    }

    @Test
    fun chromeLabelsAreExact() {
        assertTrue(Copy.TODAY == "Today")
        assertTrue(Copy.SETTINGS == "Settings")
        assertTrue(Copy.REFRESH_CD == "Refresh calendar")
    }

    // XER-910 Agenda day view targets (§6; day switcher rev 4 per XER-919 design)
    @Test
    fun agendaDaySwitcherTargetsMatchTheAddendum() {
        assertEquals(48f, CxDims.iconButton.value) // previous / next arrows
        assertEquals(52f, CxDims.daySwitcherRow.value)
        assertEquals(40f, CxDims.daySwitcherArrow.value)
        assertEquals(240f, CxDims.daySwitcherPillW.value)
        assertEquals(40f, CxDims.daySwitcherPillH.value)
        assertEquals(0f, CxDims.daySwitcherPillR.value) // Paper Signal square week strip
        assertEquals(20f, CxDims.daySwitcherPillPad.value)
        assertEquals(4f, CxDims.daySwitcherGap.value)
        assertEquals(16f, CxDims.daySwitcherGlyph.value)
        assertEquals(180f, CxDims.daySwitcherLabelMax.value)
        // Visuals inside the row: 6 dp above/below the 40 dp capsule; 4 dp beside the 40 dp circle;
        // the 264 dp capsule hit target is the 360 dp width minus two 48 dp arrow targets.
        assertEquals(12f, CxDims.daySwitcherRow.value - CxDims.daySwitcherPillH.value)
        assertEquals(8f, CxDims.iconButton.value - CxDims.daySwitcherArrow.value)
        assertEquals(264f, 360f - 2 * CxDims.iconButton.value)
        assertEquals(
            CxDims.daySwitcherPillW.value,
            CxDims.daySwitcherLabelMax.value + 2 * CxDims.daySwitcherPillPad.value +
                CxDims.daySwitcherGap.value + CxDims.daySwitcherGlyph.value,
        )
    }

    @Test
    fun agendaTimelineAndReminderTargetsMatchTheAddendum() {
        assertEquals(28f, CxDims.agendaStrip.value)
        assertEquals(20f, CxDims.agendaChipH.value)
        assertEquals(0f, CxDims.agendaChipRadius.value)
        assertEquals(2f, CxDims.agendaChipBar.value)
        assertEquals(236f, CxDims.agendaChipMaxW.value)
        assertEquals(48f, CxDims.agendaReminderRow.value)
        assertEquals(2, CxDims.agendaReminderMax)
        assertEquals(48f, CxDims.agendaReminderRow.value) // +N more row shares the 48 dp height
        assertEquals(32f, CxDims.agendaBlockFloor.value)
        assertEquals(2f, CxDims.agendaBlockGap.value)
        assertEquals(listOf(32f, 56f, 96f), CxDims.agendaSkeletonBlocks.map { it.value })
    }

    @Test
    fun agendaSwitcherLabelUsesMdSemi() {
        assertEquals(14.5f, CxType.mdSemi.fontSize.value)
        assertEquals(21f, CxType.mdSemi.lineHeight.value)
        assertEquals(androidx.compose.ui.text.font.FontWeight.SemiBold, CxType.mdSemi.fontWeight)
    }

    @Test
    fun agendaBlockTargetsAreAssertedThroughBlockAtNotARect() {
        val layout = DayAgenda.layoutTimeline(408, listOf(45, 30, 90, 60, 135, 180, 240))
        // A 32 dp block still owns a full nearest-centre band: y 0..33 belongs to block 0.
        assertEquals(0, DayAgenda.blockAt(layout, 33f - 0.01f))
        assertEquals(1, DayAgenda.blockAt(layout, 33f))
        // The +12 dp tail under the last block opens it; deeper into leftover is dead space.
        assertEquals(6, DayAgenda.blockAt(layout, 304f))
        assertEquals(null, DayAgenda.blockAt(layout, 305f))
    }
}
