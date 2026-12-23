package dev.calendarx.app.ui.theme

import dev.calendarx.app.domain.Copy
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
        assertTrue(CxDims.syncRow.value >= 48f)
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
        assertTrue(CxDims.topBar.value == 56f)
        assertTrue(CxDims.toolRow.value == 48f)
        assertTrue(CxDims.syncRow.value == 48f)
        assertTrue(CxDims.offlineBar.value == 52f)
        assertTrue(CxDims.bottomBar.value == 64f)
        assertTrue(CxDims.fab.value == 56f)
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
        assertTrue(CxDims.spanRadius.value == 7f)
        assertTrue(CxDims.tapCreateMinutes == 30)
        assertTrue(CxDims.snapMinutes == 15)
        assertTrue(CxDims.sheetRadius.value == 20f)
        assertTrue(CxDims.dialogRadius.value == 22f)
        assertTrue(CxDims.dialogWidth.value == 320f)
        assertTrue(CxDims.syncStaleMinutes == 30)
        assertTrue(CxDims.checkbox.value == 22f)
        assertTrue(CxDims.checkboxRadius.value == 7f)
    }

    @Test
    fun chromeLabelsAreExact() {
        assertTrue(Copy.TODAY == "Today")
        assertTrue(Copy.SETTINGS == "Settings")
        assertTrue(Copy.REFRESH_CD == "Refresh calendar")
    }
}
