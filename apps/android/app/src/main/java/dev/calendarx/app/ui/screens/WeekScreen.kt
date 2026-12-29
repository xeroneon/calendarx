package dev.calendarx.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.AgendaOccurrence
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.MonthGrid
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.domain.SpanModel
import dev.calendarx.app.domain.WeekTapBox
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
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxInkBoard
import dev.calendarx.app.ui.theme.inkBoardWithAccent
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.PaperAlert
import dev.calendarx.app.ui.theme.PaperHi
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.PaperLime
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
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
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
        CompositionLocalProvider(LocalCxColors provides inkBoardWithAccent(CxInkBoard, PaperLime), LocalCxDark provides true) {
        Column(Modifier.fillMaxSize().background(PaperInk)) {
            WeekDayHeaders(days, byDay, allDayByDay, today, zone, onOpenDay)
            WeekAllDayStrip(
                days,
                allDayByDay,
                onOpenDetail = onOpenDetail,
                visible = !cold && !outside,
                dark = dark,
            )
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
                        zone = zone,
                        today = today,
                        nowMinute = nowMinute,
                        dark = dark,
                        onOpenDetail = onOpenDetail,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        }
        }
    }
}

/** "7:00 AM" -> "7a", "12:30 PM" -> "12:30p": compact gutter for narrow week lanes. */
private fun compactWeekTime(label: String): String =
    label.substringBefore(" – ")
        .replace(":00", "")
        .replace(" AM", "a")
        .replace(" PM", "p")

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
                Text(label, style = CxType.monthWeekday.copy(fontSize = 9.5.sp), color = c.textSubtle, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .then(
                            if (isToday) Modifier.clip(CxCutSmall).background(PaperLime)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        date.dayOfMonth.toString(),
                        style = CxType.monthDayNumber.tabular,
                        color = if (isToday) PaperInk else c.text,
                        fontWeight = if (isToday) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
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
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
    visible: Boolean,
    dark: Boolean,
) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CxDims.alldayStrip)
            .background(c.surfaceHover),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(CxDims.weekGutter)
                .fillMaxHeight()
                .padding(end = 5.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (visible) {
                Text(
                    "ALL DAY",
                    style = CxType.xsSemi.copy(fontSize = 7.4.sp, letterSpacing = 0.04.em),
                    color = c.textMuted,
                    maxLines = 1,
                )
            }
        }
        days.forEach { date ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (visible) {
                    allDayByDay[date].orEmpty().take(2).forEach { occ ->
                        val color = parseCxColor(occ.calendarColor) ?: c.accent
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(11.dp)
                                .clip(CxCutSmall)
                                .background(color)
                                .clickable(role = Role.Button) { onOpenDetail(occ.calendarKey, occ.uid, date) }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Open ${occ.summary.ifBlank { "(untitled)" }}"
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(color),
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                occ.summary.ifBlank { "(untitled)" },
                                style = CxType.inSpanTitle.copy(fontSize = 9.sp, lineHeight = 11.sp),
                                color = PaperInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 1.dp),
                            )
                        }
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
    zone: ZoneId,
    today: LocalDate,
    nowMinute: Int,
    dark: Boolean,
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val density = LocalDensity.current
    val currentOnOpenDetail by rememberUpdatedState(onOpenDetail)
    val originOffset = SpanModel.originOffsetFor(SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP)
    val scroll = rememberScrollState(
        initial = with(density) { originOffset.dp.roundToPx() },
    )
    BoxWithConstraints(
        modifier = modifier
            .verticalScroll(scroll)
            .padding(bottom = CxDims.bottomBar + CxDims.bottomBarLift + 64.dp),
    ) {
        val gutter = CxDims.weekGutter
        val fullWidth = maxWidth
        val columnWidth = (fullWidth - gutter) / 7
        val totalHeight = (24 * SpanModel.WEEK_HOUR_DP).dp
        val tapTargets = remember(days, byDay, zone, columnWidth) {
            val gutterValue = gutter.value
            val columnWidthValue = columnWidth.value
            val targets = mutableListOf<WeekTapTarget>()
            days.forEachIndexed { dayIndex, date ->
                val colX = gutterValue + columnWidthValue * dayIndex
                SpanModel.weekSpans(byDay[date].orEmpty(), zone).forEach { span ->
                    val top = SpanModel.contentTopFor(
                        span.startMinute, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP,
                    )
                    val height = SpanModel.weekDrawnHeightFor(span.endMinute - span.startMinute)
                    // Narrow phone columns: overlapping events stack on one full-width ticket
                    // (lane 0 carries the "+N" badge) instead of splitting into unreadable slivers.
                    if (span.lanes > 1 && span.lane > 0) return@forEach
                    val x = colX + 1.5f
                    val width = columnWidthValue - 3f
                    targets += WeekTapTarget(
                        box = WeekTapBox(x, top, width, height),
                        calendarKey = span.occurrence.calendarKey,
                        uid = span.occurrence.uid,
                        date = date,
                    )
                }
            }
            targets
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .pointerInput(tapTargets) {
                    detectTapGestures { offset ->
                        val xDp = offset.x / density.density
                        val yDp = offset.y / density.density
                        val index = SpanModel.weekTapTarget(tapTargets.map { it.box }, xDp, yDp)
                        if (index != null) {
                            val target = tapTargets[index]
                            currentOnOpenDetail(target.calendarKey, target.uid, target.date)
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val gx = gutter.toPx()
                val colW = (size.width - gx) / 7f
                for (hour in 0..24) {
                    val y = SpanModel.gridLineTopFor(
                        hour, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP,
                    ) * density.density
                    drawLine(c.border, Offset(gx, y), Offset(size.width, y), strokeWidth = density.density)
                }
                for (i in 0..7) {
                    val x = gx + colW * i
                    drawLine(c.border, Offset(x, 0f), Offset(x, size.height), strokeWidth = density.density)
                }
            }
            Box(Modifier.width(gutter).height(totalHeight)) {
                for (hour in 0..23) {
                    val y = SpanModel.gridLineTopFor(
                        hour, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP,
                    )
                    Box(
                        Modifier
                            .offset(y = y.dp)
                            .width(gutter)
                            .height(SpanModel.WEEK_HOUR_DP.dp)
                            .padding(end = 6.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        Text(
                            "%02d:00".format(hour),
                            style = CxType.hourLabel.tabular.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                            color = c.textSubtle,
                        )
                    }
                }
            }
            days.forEachIndexed { index, date ->
                val colX = gutter.value + columnWidth.value * index
                val spans = remember(byDay[date], zone) {
                    SpanModel.weekSpans(byDay[date].orEmpty(), zone)
                }
                spans.forEach { span ->
                    val occ = span.occurrence
                    val top = SpanModel.contentTopFor(
                        span.startMinute, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP,
                    )
                    val height = SpanModel.weekDrawnHeightFor(span.endMinute - span.startMinute)
                    val color = parseCxColor(occ.calendarColor) ?: c.accent
                    if (span.lanes > 1 && span.lane > 0) return@forEach
                    val x = colX + 1.5f
                    val width = columnWidth.value - 3f
                    val extraCount = (span.lanes - 1).coerceAtLeast(0)
                    Box(
                        modifier = Modifier
                            .offset(x = x.dp, y = top.dp)
                            .width(width.dp)
                            .height(height.dp)
                            .clip(CxCutSmall)
                            .background(
                                when (color) {
                                    PaperLime -> PaperLime
                                    PaperAlert -> PaperAlert
                                    else -> PaperHi
                                }
                            )
                            .border(1.dp, PaperInk, CxCutSmall)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                contentDescription = "Open ${occ.summary.ifBlank { "(untitled)" }}"
                                onClick {
                                    currentOnOpenDetail(occ.calendarKey, occ.uid, date)
                                    true
                                }
                            },
                    ) {
                        Box(
                            Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(PaperInk.copy(alpha = 0.35f)),
                        )
                        // Narrow day columns: scale the label to the lane and wrap words when the block has room.
                        // Overlapping lanes get a smaller single-line ellipsis so a word never splits mid-letter.
                        val showTime = height >= 28f
                        val ultraShort = height < 21f
                        val titleLines = when {
                            showTime -> if (height >= 32f) 2 else 1
                            else -> 2
                        }
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(start = 3.dp, end = 2.dp, top = if (ultraShort) 0.dp else 1.dp),
                        ) {
                            if (showTime) {
                                Text(
                                    compactWeekTime(Agenda.timeLabel(occ, zone)),
                                    style = CxType.inSpanTime.tabular.copy(fontSize = 8.sp, lineHeight = 9.5.sp),
                                    color = PaperInk,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (height >= SpanModel.WEEK_TITLE_MIN_HEIGHT_DP) {
                                Text(
                                    occ.summary.ifBlank { "(untitled)" },
                                    style = CxType.inSpanTitle.copy(
                                        fontSize = if (ultraShort) 6.8.sp else 9.sp,
                                        lineHeight = if (ultraShort) 6.9.sp else 10.5.sp,
                                    ),
                                    color = PaperInk,
                                    maxLines = titleLines,
                                    softWrap = true,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (extraCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(bottom = 1.dp, end = 1.dp)
                                    .background(PaperInk)
                                    .padding(horizontal = 3.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    "+$extraCount",
                                    style = CxType.xsSemi.copy(fontSize = 6.8.sp, lineHeight = 8.sp),
                                    color = PaperLime,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            // Draw the now-line after every day's spans so it stays on top of lime tickets too.
            val todayIndex = days.indexOf(today)
            if (todayIndex >= 0) {
                val y = SpanModel.contentTopFor(
                    nowMinute, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP,
                )
                Box(
                    Modifier
                        .offset(x = gutter, y = y.dp)
                        .width(fullWidth - gutter)
                        .height(3.5.dp)
                        .background(PaperInk),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(PaperLime))
                }
                Box(
                    Modifier
                        .offset(x = (gutter + columnWidth * todayIndex + columnWidth / 2 - 4.dp), y = y.dp - 3.dp)
                        .size(8.dp)
                        .background(PaperLime)
                        .border(1.dp, PaperInk),
                )
            }
        }
    }
}

private data class WeekTapTarget(
    val box: WeekTapBox,
    val calendarKey: String,
    val uid: String,
    val date: LocalDate,
)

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