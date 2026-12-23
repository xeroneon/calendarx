package dev.calendarx.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.AgendaOccurrence
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.MonthGrid
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.domain.SpanModel
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.components.CxEmptyBlock
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxSecondaryButton
import dev.calendarx.app.ui.components.CxShimmer
import dev.calendarx.app.ui.components.CxToolRow
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.components.TabScaffold
import dev.calendarx.app.ui.components.parseCxColor
import dev.calendarx.app.ui.components.softFill
import dev.calendarx.app.ui.theme.tabular
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import dev.calendarx.app.ui.theme.LocalCxDark
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

@Composable
fun WeekScreen(
    snapshot: CachedSnapshot?,
    syncUi: SyncUi,
    anchor: LocalDate,
    zone: ZoneId,
    today: LocalDate,
    nowMillis: Long,
    onAnchorChange: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onCreate: () -> Unit,
) {
    val c = LocalCxColors.current
    val dark = LocalCxDark.current
    val weekStart = MonthGrid.weekStartsOn()
    val days = remember(anchor, weekStart) { MonthGrid.weekDays(anchor, weekStart) }
    val startDate = days.first()
    val endDate = days.last()
    val occurrences = remember(snapshot) { snapshot?.agendaOccurrences().orEmpty() }
    val weekOccurrences = remember(occurrences, days) {
        occurrences.filter { Agenda.occurrenceDate(it, zone) in days }
    }
    val byDay = remember(weekOccurrences, zone) {
        weekOccurrences.filter { !it.allDay }.groupBy { Agenda.occurrenceDate(it, zone) }
    }
    val allDayByDay = remember(weekOccurrences, zone) {
        weekOccurrences.filter { it.allDay }.groupBy { Agenda.occurrenceDate(it, zone) }
    }
    val inWindow = snapshot?.windowCovers(startDate, endDate) ?: false
    val state = syncUi.readState(
        hasCachedRows = snapshot?.hasAnyRows == true,
        visibleInWindow = inWindow,
        rowCount = if (weekOccurrences.isNotEmpty()) 1 else 0,
    )
    val outside = state is ReadState.Offline && !inWindow
    val cold = (state is ReadState.Failed && !state.cached) || (state is ReadState.Offline && !state.cached)
    val cachedRange = if (snapshot?.windowStart != null && snapshot.windowEnd != null) {
        Labels.savedRange(snapshot.windowStart, snapshot.windowEnd)
    } else ""
    val nowMinute = remember(nowMillis, zone) {
        val t = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalTime()
        t.hour * 60 + t.minute
    }
    val collections = snapshot?.collections.orEmpty()

    TabScaffold(
        topBar = {
            CxTopBar(
                title = Labels.weekRange(startDate),
                navigationIcon = CxIcon.CHEVRON_LEFT,
                navigationDescription = "Previous week",
                onNavigation = { onAnchorChange(startDate.minusWeeks(1)) },
                actions = {
                    CxIconButton(CxIcon.CHEVRON_RIGHT, "Next week", { onAnchorChange(startDate.plusWeeks(1)) }, tint = c.textMuted)
                    CxIconButton(CxIcon.SEARCH, Copy.SEARCH_CD, onSearch, tint = c.textMuted, iconSize = 22)
                },
            )
        },
        toolRow = {
            CxToolRow(
                calendarName = collections.firstOrNull()?.displayName ?: Copy.NO_CALENDARS,
                calendarColor = collections.firstOrNull()?.color,
                onToday = { onAnchorChange(today) },
                onCalendar = {},
                onSettings = onSettings,
                calendarClickable = false,
            )
        },
        syncUi = syncUi,
        readState = state,
        onRefresh = onRefresh,
        onSettings = onSettings,
        selectedTab = Tab.WEEK,
        onSelectTab = onSelectTab,
        fabDescription = Copy.NEW_EVENT,
        onFab = onCreate,
        offlineLine1 = if (outside) "Offline — this week isn't saved" else Copy.OFFLINE_SHOWING_SAVED,
        offlineLine2 = if (outside && cachedRange.isNotEmpty()) "Saved offline: $cachedRange" else null,
    ) {
        Column(Modifier.fillMaxSize()) {
            WeekDayHeaders(days, byDay, allDayByDay, today, zone, onOpenDay)
            WeekAllDayStrip(days, allDayByDay, visible = !cold && !outside)
            CxDivider()
            when {
                state is ReadState.Loading -> WeekSkeleton()
                cold -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CxEmptyBlock(
                        title = Copy.NOTHING_LOADED_TITLE,
                        body = Copy.NOTHING_LOADED_BODY,
                    )
                    CxSecondaryButton(Copy.RETRY, onRefresh, modifier = Modifier.width(132.dp))
                }
                outside -> OutsideRangeBlock(
                    title = Copy.OUTSIDE_WEEK_TITLE,
                    body = if (cachedRange.isNotEmpty()) {
                        "Events saved offline cover $cachedRange. Connect to load ${Labels.monthTitle(java.time.YearMonth.from(startDate))}."
                    } else Copy.NOTHING_LOADED_BODY,
                    onRetry = onRefresh,
                )
                else -> Column(Modifier.fillMaxSize()) {
                    if (weekOccurrences.isEmpty() && syncUi.succeeded && syncUi.error == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .background(c.surfaceHover),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Nothing scheduled this week", style = CxType.sm, color = c.textMuted)
                        }
                    }
                    WeekTimeGrid(
                        days = days,
                        byDay = byDay,
                        today = today,
                        nowMinute = nowMinute,
                        dark = dark,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekDayHeaders(
    days: List<LocalDate>,
    byDay: Map<LocalDate, List<AgendaOccurrence>>,
    allDayByDay: Map<LocalDate, List<AgendaOccurrence>>,
    today: LocalDate,
    zone: ZoneId,
    onOpenDay: (LocalDate) -> Unit,
) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.touchTarget)
            .background(c.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(CxDims.weekGutter))
        days.forEach { date ->
            val count = byDay[date].orEmpty().size + allDayByDay[date].orEmpty().size
            val label = date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.US).uppercase(Locale.US)
            val isToday = date == today
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = CxDims.touchTarget)
                    .clickable(role = Role.Button) { onOpenDay(date) }
                    .semantics {
                        contentDescription = "${Labels.longDate(date)}, $count events${if (isToday) ", today" else ""}. Open day"
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(label, style = CxType.monthWeekday, color = c.textMuted, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isToday) c.accentFill else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        date.dayOfMonth.toString(),
                        style = CxType.monthDayNumber,
                        color = if (isToday) c.onAccent else c.text,
                        fontWeight = if (isToday) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekAllDayStrip(
    days: List<LocalDate>,
    allDayByDay: Map<LocalDate, List<AgendaOccurrence>>,
    visible: Boolean,
) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CxDims.alldayStrip)
            .background(c.surfaceHover),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(CxDims.weekGutter))
        days.forEach { date ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 3.dp, vertical = 3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (visible) {
                    allDayByDay[date].orEmpty().take(2).forEach { occ ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(parseCxColor(occ.calendarColor) ?: c.accent),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekTimeGrid(
    days: List<LocalDate>,
    byDay: Map<LocalDate, List<AgendaOccurrence>>,
    today: LocalDate,
    nowMinute: Int,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val density = LocalDensity.current
    val scroll = rememberScrollState(
        initial = with(density) { (SpanModel.WEEK_ORIGIN_MINUTES / 60f * SpanModel.WEEK_HOUR_DP).dp.roundToPx() },
    )
    BoxWithConstraints(modifier = modifier.verticalScroll(scroll)) {
        val gutter = CxDims.weekGutter
        val fullWidth = maxWidth
        val columnWidth = (fullWidth - gutter) / 7
        val totalHeight = (24 * SpanModel.WEEK_HOUR_DP).dp
        Box(Modifier.fillMaxWidth().height(totalHeight)) {
            Canvas(Modifier.fillMaxSize()) {
                val gx = gutter.toPx()
                val colW = (size.width - gx) / 7f
                for (hour in 0..24) {
                    val y = hour * SpanModel.WEEK_HOUR_DP * density.density
                    drawLine(c.border, Offset(gx, y), Offset(size.width, y), strokeWidth = density.density)
                }
                for (i in 0..7) {
                    val x = gx + colW * i
                    drawLine(c.border, Offset(x, 0f), Offset(x, size.height), strokeWidth = density.density)
                }
            }
            Column(Modifier.width(gutter)) {
                for (hour in 0..23) {
                    Box(
                        Modifier.fillMaxWidth().height(SpanModel.WEEK_HOUR_DP.dp).padding(end = 6.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        Text(
                            "%02d:00".format(hour),
                            style = CxType.hourLabel.tabular,
                            color = c.textMuted,
                        )
                    }
                }
            }
            days.forEachIndexed { index, date ->
                val colX = gutter + columnWidth * index
                val spans = remember(byDay[date]) {
                    byDay[date].orEmpty().mapNotNull { occ ->
                        val start = SpanModel.localStartMinute(occ, java.time.ZoneId.systemDefault()) ?: return@mapNotNull null
                        val duration = SpanModel.durationMinutes(occ)
                        Triple(occ, start, duration)
                    }
                }
                spans.forEach { (occ, start, duration) ->
                    val top = SpanModel.topFor(start, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP)
                    val height = SpanModel.weekDrawnHeightFor(duration).coerceAtLeast(8f)
                    val color = parseCxColor(occ.calendarColor) ?: c.accent
                    Box(
                        modifier = Modifier
                            .offset(x = colX + 1.5.dp, y = top.dp)
                            .width(columnWidth - 3.dp)
                            .height(height.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(softFill(color, c.surface, if (dark) 0.18f else 0.14f)),
                    ) {
                        Box(
                            Modifier
                                .width(2.dp)
                                .height(height.dp)
                                .background(color),
                        )
                    }
                }
                if (date == today) {
                    val y = SpanModel.topFor(nowMinute, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP)
                    Box(
                        Modifier
                            .offset(x = gutter, y = y.dp)
                            .width(fullWidth - gutter)
                            .height(2.dp)
                            .background(c.dangerFill),
                    )
                    Box(
                        Modifier
                            .offset(x = colX + columnWidth / 2 - 4.dp, y = y.dp - 3.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(c.dangerFill),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekSkeleton() {
    val c = LocalCxColors.current
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            CxShimmer(Modifier.width(120.dp).height(12.dp))
            Spacer(Modifier.width(12.dp))
            CxShimmer(Modifier.width(60.dp).height(12.dp))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(CxDims.weekGutter))
            repeat(7) { index ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    CxShimmer(Modifier.width((28 + index % 3 * 4).dp).height(12.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.padding(start = CxDims.weekGutter).fillMaxWidth()) {
            CxShimmer(Modifier.fillMaxWidth().height(120.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text("Syncing…", style = CxType.xs, color = c.textMuted, modifier = Modifier.padding(start = 16.dp))
    }
}
