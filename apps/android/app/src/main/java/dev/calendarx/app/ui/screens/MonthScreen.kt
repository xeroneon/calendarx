package dev.calendarx.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.AgendaOccurrence
import dev.calendarx.app.domain.AgendaRow
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.MonthCell
import dev.calendarx.app.domain.MonthGrid
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.domain.TaskItem
import dev.calendarx.app.domain.TaskOrder
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.components.CxEmptyBlock
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxIconView
import dev.calendarx.app.ui.components.CxSecondaryButton
import dev.calendarx.app.ui.components.CxShimmer
import dev.calendarx.app.ui.components.CxTextAction
import dev.calendarx.app.ui.components.CxToolRow
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.components.TabScaffold
import dev.calendarx.app.ui.components.parseCxColor
import dev.calendarx.app.ui.theme.tabular
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxCutTop
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.PaperHi
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.PaperLime
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private enum class DotKind { EVENT, TASK }

private data class MonthDot(val kind: DotKind, val color: Color?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthScreen(
    snapshot: CachedSnapshot?,
    syncUi: SyncUi,
    anchor: LocalDate,
    zone: ZoneId,
    today: LocalDate,
    onAnchorChange: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
    onCreate: (LocalDate) -> Unit,
) {
    val c = LocalCxColors.current
    val month = YearMonth.from(anchor)
    var selectedKey by remember(snapshot?.collections) {
        mutableStateOf(snapshot?.collections?.firstOrNull()?.key)
    }
    val collections = snapshot?.collections.orEmpty()
    var selectedDate by remember(month) {
        mutableStateOf(if (YearMonth.from(anchor) == month) anchor else month.atDay(1))
    }
    val weekStart = MonthGrid.weekStartsOn()
    val cells = remember(month, today, selectedDate) {
        MonthGrid.cells(month, today, selectedDate, weekStart)
    }
    val occurrences = remember(snapshot) { snapshot?.agendaOccurrences().orEmpty() }
    val tasks = remember(snapshot, zone) { snapshot?.tasks(zone).orEmpty() }
    val filteredOccurrences = remember(occurrences, selectedKey) {
        if (selectedKey == null) occurrences else occurrences.filter { it.calendarKey == selectedKey }
    }
    val filteredTasks = remember(tasks, selectedKey) {
        if (selectedKey == null) tasks else tasks.filter { it.calendarKey == selectedKey }
    }
    val eventsByDay = remember(filteredOccurrences, zone) {
        filteredOccurrences.groupBy { Agenda.occurrenceDate(it, zone) }
    }
    val tasksByDay = remember(filteredTasks) {
        filteredTasks.filter { it.dueDate != null }.groupBy { it.dueDate!! }
    }
    // Month's read state is decided over the in-month days only; the 42-cell grid's
    // leading/trailing days belong to adjacent months and draw no dots here.
    val inWindow = snapshot?.windowCovers(month.atDay(1), month.atEndOfMonth()) ?: false
    val hasRows = cells.any { it.inMonth && (eventsByDay[it.date]?.isNotEmpty() == true || tasksByDay[it.date]?.isNotEmpty() == true) }
    val state = syncUi.readState(
        hasCachedRows = snapshot?.hasAnyRows == true,
        visibleInWindow = inWindow,
        rowCount = if (hasRows) 1 else 0,
    )
    val outside = state is ReadState.Offline && !inWindow
    val cold = (state is ReadState.Failed && !state.cached) || (state is ReadState.Offline && !state.cached)
    val cachedRange = if (snapshot?.windowStart != null && snapshot.windowEnd != null) {
        Labels.savedRange(snapshot.windowStart, snapshot.windowEnd)
    } else ""

    fun moveMonth(delta: Long) {
        val next = month.plusMonths(delta)
        onAnchorChange(next.atDay(1))
    }

    fun dayDots(date: LocalDate): List<MonthDot> {
        if (!it0(cells, date)) return emptyList()
        if (state is ReadState.Loading || cold || outside) return emptyList()
        val dots = mutableListOf<MonthDot>()
        eventsByDay[date].orEmpty().take(CxDims.monthDotsMax).forEach { occ ->
            dots += MonthDot(DotKind.EVENT, parseCxColor(occ.calendarColor))
        }
        tasksByDay[date].orEmpty().forEach { task ->
            if (dots.size < CxDims.monthDotsMax) {
                dots += MonthDot(DotKind.TASK, parseCxColor(task.calendarColor))
            }
        }
        return dots
    }

    TabScaffold(
        topBar = {
            CxTopBar(
                title = Labels.monthTitle(month),
                navigationIcon = CxIcon.CHEVRON_LEFT,
                navigationDescription = "Previous month",
                onNavigation = { moveMonth(-1) },
                actions = {
                    CxIconButton(CxIcon.CHEVRON_RIGHT, "Next month", { moveMonth(1) }, tint = c.textMuted)
                    CxIconButton(CxIcon.SEARCH, Copy.SEARCH_CD, onSearch, tint = c.textMuted, iconSize = 22)
                },
            )
        },
        toolRow = {
            val selectedName = collections.firstOrNull { it.key == selectedKey }?.displayName
                ?: if (collections.isEmpty()) Copy.NO_CALENDARS else "All calendars"
            CxToolRow(
                calendarName = selectedName,
                calendarColor = collections.firstOrNull { it.key == selectedKey }?.color,
                onToday = {
                    selectedDate = today
                    onAnchorChange(today)
                },
                onCalendar = {
                    if (collections.size > 1) {
                        val index = collections.indexOfFirst { it.key == selectedKey }
                        selectedKey = if (index < 0) collections.first().key
                        else if (index == collections.lastIndex) null
                        else collections[index + 1].key
                    }
                },
                onSettings = onSettings,
                calendarClickable = collections.size > 1,
            )
        },
        syncUi = syncUi,
        readState = state,
        onRefresh = onRefresh,
        onSettings = onSettings,
        selectedTab = Tab.MONTH,
        onSelectTab = onSelectTab,
        fabDescription = Copy.NEW_EVENT,
        onFab = { onCreate(selectedDate) },
        offlineLine1 = if (outside) Copy.OFFLINE_RANGE_BAR else Copy.OFFLINE_SHOWING_SAVED,
        offlineLine2 = if (outside && cachedRange.isNotEmpty()) "Saved offline: $cachedRange" else null,
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(CxCutTop)
                    .background(c.surfaceRaised)
                    .border(1.5.dp, c.inkLine, CxCutTop),
            ) {
                WeekdayRow(weekStart)
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.inkLine))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CxDims.monthCellH * CxDims.monthRows)
                        .alpha(if (outside) 0.38f else 1f)
                        .padding(horizontal = 3.dp, vertical = 2.dp),
                ) {
                    for (row in 0 until MonthGrid.ROWS) {
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            for (col in 0 until 7) {
                                val cell = cells[row * 7 + col]
                                MonthDayCell(
                                    cell = cell,
                                    dots = dayDots(cell.date),
                                    eventCount = eventsByDay[cell.date].orEmpty().size + tasksByDay[cell.date].orEmpty().size,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (cell.inMonth) {
                                            if (cell.date == selectedDate) onOpenDay(cell.date)
                                            else selectedDate = cell.date
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            CxDivider()
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    outside -> OutsideRangeBlock(
                        title = Copy.OUTSIDE_MONTH_TITLE,
                        body = if (cachedRange.isNotEmpty()) {
                            "Events saved offline cover $cachedRange. Connect to load ${Labels.monthTitle(month)}."
                        } else Copy.NOTHING_LOADED_BODY,
                        onRetry = onRefresh,
                    )
                    cold -> ColdPanelBlock(onRetry = onRefresh)
                    else -> PullToRefreshBox(
                        isRefreshing = syncUi.syncing && snapshot != null,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        DayPanel(
                            date = selectedDate,
                            events = eventsByDay[selectedDate].orEmpty(),
                            tasks = tasksByDay[selectedDate].orEmpty(),
                            zone = zone,
                            today = today,
                            loading = state is ReadState.Loading,
                            onOpenDay = { onOpenDay(selectedDate) },
                            onOpenDetail = { calendarKey, uid ->
                                onOpenDetail(calendarKey, uid, selectedDate)
                            },
                            onCreate = { onCreate(selectedDate) },
                        )
                    }
                }
            }
        }
    }
}

private fun it0(cells: List<MonthCell>, date: LocalDate): Boolean =
    cells.any { it.inMonth && it.date == date }

@Composable
private fun WeekdayRow(weekStart: java.time.DayOfWeek) {
    val c = LocalCxColors.current
    val labels = listOf("S", "M", "T", "W", "T", "F", "S")
    val order = if (weekStart == java.time.DayOfWeek.SUNDAY) labels else labels.drop(1) + labels.take(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CxDims.monthWeekdayRow)
            .padding(horizontal = 3.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        order.forEach { letter ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(letter, style = CxType.monthWeekday.copy(fontSize = 9.sp, letterSpacing = 0.06.em), color = c.textMuted)
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    cell: MonthCell,
    dots: List<MonthDot>,
    eventCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalCxColors.current
    val selected = cell.selected
    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(1.dp)
            .then(
                if (selected) Modifier.clip(CxCutSmall).background(c.accentFill)
                else Modifier
            )
            .clickable(enabled = cell.inMonth, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = buildString {
                    append(Labels.longDate(cell.date))
                    append(", ")
                    append(eventCount)
                    append(if (eventCount == 1) " event" else " events")
                    if (cell.isToday) append(", today")
                }
                stateDescription = if (cell.selected) "Selected" else ""
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .then(
                        when {
                            selected -> Modifier
                            cell.isToday -> Modifier.background(PaperLime).border(1.dp, PaperInk)
                            else -> Modifier
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    cell.date.dayOfMonth.toString(),
                    style = CxType.monthDayNumber.copy(fontSize = 15.5.sp),
                    color = when {
                        selected -> c.onAccent
                        cell.isToday -> PaperInk
                        !cell.inMonth -> c.textSubtle
                        else -> c.text
                    },
                    fontWeight = if (cell.isToday || cell.selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.height(6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (cell.inMonth) {
                    dots.forEach { dot ->
                        val color = dot.color ?: PaperLime
                        if (dot.kind == DotKind.EVENT) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .background(color)
                                    .border(1.dp, if (selected) (if (c.dark) c.onAccent else PaperHi) else c.inkLine),
                            )
                        } else {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .border(1.5.dp, if (selected) (if (c.dark) c.onAccent else PaperHi) else color),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayPanel(
    date: LocalDate,
    events: List<AgendaOccurrence>,
    tasks: List<TaskItem>,
    zone: ZoneId,
    today: LocalDate,
    loading: Boolean,
    onOpenDay: () -> Unit,
    onOpenDetail: (calendarKey: String, uid: String) -> Unit,
    onCreate: () -> Unit,
) {
    val c = LocalCxColors.current
    val rows = remember(events, tasks, zone, today) { panelRows(events, tasks, zone, today) }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CxDims.panelHeader)
                .padding(start = 14.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "SELECTED / ${Labels.shortDate(date).uppercase()}",
                style = CxType.overline.copy(fontSize = 9.2.sp),
                color = c.text,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.width(6.dp))
            Text("· ${events.size.toString().padStart(2, '0')} EVENTS", style = CxType.xs.copy(fontSize = 9.sp), color = c.textMuted)
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable(role = Role.Button, onClick = onOpenDay)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(Copy.OPEN_DAY.uppercase(), style = CxType.xsSemi.copy(fontSize = 9.2.sp), color = c.accent)
                CxIconView(CxIcon.CHEVRON_RIGHT, tint = c.accent, size = 15.dp)
            }
        }
        when {
            loading -> Column(Modifier.fillMaxSize()) {
                repeat(3) { index ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = CxDims.panelRow).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CxShimmer(Modifier.size(8.dp), 4)
                        Spacer(Modifier.width(12.dp))
                        CxShimmer(Modifier.width(48.dp).height(10.dp))
                        Spacer(Modifier.width(16.dp))
                        CxShimmer(Modifier.width((160 - index * 30).dp).height(12.dp))
                    }
                }
            }
            rows.isEmpty() -> Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "No events on ${Labels.shortDate(date)}",
                    style = CxType.sm,
                    color = c.textMuted,
                    modifier = Modifier.weight(1f),
                )
                CxTextAction(Copy.NEW_EVENT, onCreate)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 112.dp),
            ) {
                items(rows.size, key = { rows[it].id }) { index ->
                    val row = rows[index]
                    PanelRow(row = row, onClick = { onOpenDetail(row.calendarKey, row.uid) })
                }
            }
        }
    }
}

private fun panelRows(
    events: List<AgendaOccurrence>,
    tasks: List<TaskItem>,
    zone: ZoneId,
    today: LocalDate,
): List<AgendaRow> {
    val eventRows = events.map { occ ->
        AgendaRow(
            id = "${occ.calendarKey}|${occ.uid}|${occ.startLocal}|${occ.startUtc}",
            summary = occ.summary.ifBlank { "(untitled)" },
            timeLabel = Agenda.timeLabel(occ, zone),
            allDay = occ.allDay,
            calendarName = occ.calendarName,
            calendarColor = occ.calendarColor,
            startUtc = occ.startUtc,
            kind = "event",
            uid = occ.uid,
            calendarKey = occ.calendarKey,
            location = occ.location,
            description = occ.description,
        )
    }
    val taskRows = TaskOrder.sortTasks(tasks).map { task ->
        AgendaRow(
            id = "task|${task.calendarKey}|${task.uid}",
            summary = task.summary.ifBlank { "(untitled)" },
            timeLabel = when {
                task.dueDate == null -> Copy.NO_DATE
                task.dueTime != null -> task.dueTime
                else -> Copy.ALL_DAY
            },
            allDay = false,
            calendarName = task.calendarName,
            calendarColor = task.calendarColor,
            startUtc = "",
            kind = "task",
            completed = task.completed,
            percent = task.percentComplete,
            uid = task.uid,
            calendarKey = task.calendarKey,
            overdue = Agenda.isTaskOverdue(task, today),
            location = task.location,
            description = task.description,
        )
    }
    return (eventRows + taskRows).sortedWith(Agenda.compareAgendaRows)
}

@Composable
private fun PanelRow(row: AgendaRow, onClick: () -> Unit) {
    val c = LocalCxColors.current
    val isTask = row.kind == "task"
    Column(Modifier.background(c.surfaceRaised)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CxDims.panelRow)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 18.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isTask) {
                Box(Modifier.size(8.dp).border(1.5.dp, c.accent))
            } else {
                Box(
                    Modifier.size(8.dp)
                        .background(parseCxColor(row.calendarColor) ?: PaperLime)
                        .border(1.dp, c.inkLine),
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.width(58.dp)) {
                Text(row.timeLabel, style = CxType.xs.tabular.copy(fontSize = 9.8.sp), color = if (row.overdue) c.dangerText else c.textMuted, maxLines = 1)
            }
            Text(
                row.summary,
                style = CxType.mdSemi,
                color = if (isTask && row.completed) c.textMuted else c.text,
                textDecoration = if (isTask && row.completed) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isTask) {
                Spacer(Modifier.width(6.dp))
                Text("REMINDER", style = CxType.taskTag, color = c.textMuted)
            }
        }
        CxDivider()
    }
}

@Composable
private fun ColdPanelBlock(onRetry: () -> Unit) {
    val c = LocalCxColors.current
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CxIconView(CxIcon.WIFI_OFF, tint = c.textMuted, size = 28.dp)
        Spacer(Modifier.height(10.dp))
        Text(Copy.NOTHING_LOADED_TITLE, style = CxType.lgSemi, color = c.text)
        Spacer(Modifier.height(6.dp))
        Text(Copy.NOTHING_LOADED_BODY, style = CxType.sm, color = c.textMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        CxSecondaryButton(Copy.RETRY, onRetry, modifier = Modifier.width(132.dp))
    }
}

@Composable
fun OutsideRangeBlock(
    title: String,
    body: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CxIconView(CxIcon.WIFI_OFF, tint = c.textMuted, size = 28.dp)
        Spacer(Modifier.height(10.dp))
        Text(title, style = CxType.lgSemi, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = CxType.sm, color = c.textMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        CxSecondaryButton(Copy.RETRY, onRetry, modifier = Modifier.width(132.dp))
    }
}