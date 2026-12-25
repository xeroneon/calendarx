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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.AgendaOccurrence
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.DaySpan
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.domain.SpanModel
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.components.CxEmptyBlock
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxSecondaryButton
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DayScreen(
    snapshot: CachedSnapshot?,
    syncUi: SyncUi,
    date: LocalDate,
    zone: ZoneId,
    today: LocalDate,
    nowMillis: Long,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
    onCreateAt: (LocalDate, Int) -> Unit,
) {
    val c = LocalCxColors.current
    val dark = LocalCxDark.current
    val occurrences = remember(snapshot, date, zone) {
        snapshot?.agendaOccurrences().orEmpty().filter { Agenda.occurrenceDate(it, zone) == date }
    }
    val allDay = remember(occurrences) { occurrences.filter { it.allDay } }
    val timed = remember(occurrences) { occurrences.filter { !it.allDay } }
    val spans = remember(occurrences, date, zone) { SpanModel.daySpans(occurrences, date, zone) }
    val inWindow = snapshot?.windowCovers(date, date) ?: false
    val state = syncUi.readState(
        hasCachedRows = snapshot?.hasAnyRows == true,
        visibleInWindow = inWindow,
        rowCount = if (occurrences.isNotEmpty()) 1 else 0,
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
                title = Labels.shortDate(date),
                navigationIcon = CxIcon.ARROW_LEFT,
                navigationDescription = Copy.BACK,
                onNavigation = onBack,
                actions = {
                    CxIconButton(CxIcon.CHEVRON_LEFT, "Previous day", { onOpenDay(date.minusDays(1)) }, tint = c.textMuted)
                    CxIconButton(CxIcon.CHEVRON_RIGHT, "Next day", { onOpenDay(date.plusDays(1)) }, tint = c.textMuted)
                },
            )
        },
        toolRow = {
            CxToolRow(
                calendarName = collections.firstOrNull()?.displayName ?: Copy.NO_CALENDARS,
                calendarColor = collections.firstOrNull()?.color,
                onToday = { onOpenDay(today) },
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
        onFab = { onCreateAt(date, 9 * 60) },
        offlineLine1 = if (outside) "Offline — this day isn't saved" else Copy.OFFLINE_SHOWING_SAVED,
        offlineLine2 = if (outside && cachedRange.isNotEmpty()) "Saved offline: $cachedRange" else null,
    ) {
        Column(Modifier.fillMaxSize()) {
            DayHeader(date, occurrences.size)
            if (allDay.isNotEmpty()) {
                AllDayStrip(allDay, onOpenDetail = { occ -> onOpenDetail(occ.calendarKey, occ.uid, date) })
            }
            CxDivider()
            when {
                cold -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CxEmptyBlock(title = Copy.NOTHING_LOADED_TITLE, body = Copy.NOTHING_LOADED_BODY)
                    CxSecondaryButton(Copy.RETRY, onRefresh, modifier = Modifier.width(132.dp))
                }
                outside -> OutsideRangeBlock(
                    title = Copy.OUTSIDE_DAY_TITLE,
                    body = if (cachedRange.isNotEmpty()) {
                        "Events saved offline cover $cachedRange. Connect to load ${Labels.shortDate(date)}."
                    } else Copy.NOTHING_LOADED_BODY,
                    onRetry = onRefresh,
                )
                else -> Column(Modifier.fillMaxSize()) {
                    if (occurrences.isEmpty() && syncUi.succeeded && syncUi.error == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .background(c.surfaceHover),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Nothing scheduled — tap a time to add",
                                style = CxType.sm,
                                color = c.textMuted,
                            )
                        }
                    }
                    DayTimeGrid(
                        date = date,
                        spans = spans,
                        today = today,
                        nowMinute = nowMinute,
                        dark = dark,
                        onOpenSpan = { span -> onOpenDetail(span.calendarKey, span.uid, date) },
                        onCreateAt = { minute -> onCreateAt(date, minute) },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, count: Int) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.dayHeader)
            .background(c.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(CxDims.dayGutter))
        Text(
            Labels.longDate(date),
            style = CxType.smSemi,
            color = c.text,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.width(6.dp))
        Text("· $count events", style = CxType.xs, color = c.textMuted)
    }
}

@Composable
private fun AllDayStrip(
    allDay: List<AgendaOccurrence>,
    onOpenDetail: (AgendaOccurrence) -> Unit,
) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.alldayStrip)
            .background(c.surfaceHover),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(CxDims.dayGutter).height(28.dp), contentAlignment = Alignment.Center) {
            Text("All day", style = CxType.xs.copy(fontSize = 11.sp), color = c.textMuted)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            allDay.forEach { occ ->
                val color = parseCxColor(occ.calendarColor) ?: c.accent
                Box(
                    modifier = Modifier
                        .heightIn(min = 20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(c.accentSoft)
                        .clickable(role = Role.Button) { onOpenDetail(occ) }
                        .padding(start = 6.dp, end = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(2.dp).height(16.dp).background(color))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            occ.summary,
                            style = CxType.xs.copy(fontSize = 11.5.sp),
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(240.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayTimeGrid(
    date: LocalDate,
    spans: List<DaySpan>,
    today: LocalDate,
    nowMinute: Int,
    dark: Boolean,
    onOpenSpan: (DaySpan) -> Unit,
    onCreateAt: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    val density = LocalDensity.current
    val scroll = rememberScrollState(
        initial = with(density) {
            SpanModel.originOffsetFor(SpanModel.DAY_ORIGIN_MINUTES, SpanModel.DAY_HOUR_DP).dp.roundToPx()
        },
    )
    var previewStart by remember(date) { mutableStateOf<Int?>(null) }
    var previewRangeEnd by remember(date) { mutableStateOf<Int?>(null) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier) {
        val gutter = CxDims.dayGutter
        val fullWidth = maxWidth
        val columnLeft = 52.dp
        val columnRight = 12.dp
        val columnWidth = fullWidth - columnLeft - columnRight
        val totalHeight = (24 * SpanModel.DAY_HOUR_DP).dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(bottom = CxDims.bottomBar + CxDims.bottomBarLift + 24.dp)
                .height(totalHeight)
                .pointerInput(date, spans, maxWidth) {
                    detectTapGestures(
                        onPress = { offset ->
                            val xDp = offset.x / density.density
                            val yDp = offset.y / density.density
                            val hit = spans.any { span ->
                                val top = SpanModel.contentTopFor(
                                    span.startMinute, SpanModel.DAY_ORIGIN_MINUTES, SpanModel.DAY_HOUR_DP,
                                )
                                val h = maxOf(
                                    SpanModel.heightFor(span.endMinute - span.startMinute, SpanModel.DAY_HOUR_DP),
                                    CxDims.spanMinHeight.value,
                                )
                                val laneWidth = columnWidth.value / span.lanes
                                val left = columnLeft.value + laneWidth * span.lane
                                xDp in left..(left + laneWidth) && yDp in top..(top + h)
                            }
                            if (!hit) {
                                val minute = ((yDp / SpanModel.DAY_HOUR_DP) * 60).toInt()
                                val range = SpanModel.tapCreateRange(minute)
                                val job = scope.launch {
                                    delay(120)
                                    previewStart = range.startMinute
                                    previewRangeEnd = range.endMinute
                                }
                                val released = tryAwaitRelease()
                                job.cancel()
                                val start = previewStart ?: range.startMinute
                                previewStart = null
                                previewRangeEnd = null
                                if (released) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onCreateAt(start)
                                }
                            }
                        },
                    )
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val gx = gutter.toPx()
                for (hour in 0..24) {
                    val y = SpanModel.gridLineTopFor(
                        hour, SpanModel.DAY_ORIGIN_MINUTES, SpanModel.DAY_HOUR_DP,
                    ) * density.density
                    drawLine(c.border, Offset(gx, y), Offset(size.width, y), strokeWidth = density.density)
                }
                drawLine(c.border, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = density.density)
            }
            Column(Modifier.width(gutter)) {
                for (hour in 0..23) {
                    Box(
                        Modifier.fillMaxWidth().height(SpanModel.DAY_HOUR_DP.dp).padding(end = 4.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        Text("%02d:00".format(hour), style = CxType.hourLabel.tabular, color = c.textMuted)
                    }
                }
            }
            spans.forEach { span ->
                val top = SpanModel.contentTopFor(
                    span.startMinute, SpanModel.DAY_ORIGIN_MINUTES, SpanModel.DAY_HOUR_DP,
                )
                val actual = SpanModel.heightFor(span.endMinute - span.startMinute, SpanModel.DAY_HOUR_DP)
                val drawn = maxOf(actual, CxDims.spanMinHeight.value)
                val laneWidth = columnWidth.value / span.lanes
                val left = columnLeft.value + laneWidth * span.lane + 1f
                val width = (laneWidth - 2f).coerceAtLeast(20f)
                val baseColor = parseCxColor(span.color) ?: c.accent
                val fraction = when {
                    span.startsBeforeDay -> if (dark) 0.24f else 0.20f
                    else -> if (dark) 0.18f else 0.14f
                }
                val fill = softFill(baseColor, c.surface, fraction)
                val shape = RoundedCornerShape(
                    topStart = if (span.startsBeforeDay) 0.dp else 7.dp,
                    topEnd = if (span.startsBeforeDay) 0.dp else 7.dp,
                    bottomStart = if (span.continuesAfterDay) 0.dp else 7.dp,
                    bottomEnd = if (span.continuesAfterDay) 0.dp else 7.dp,
                )
                Box(
                    modifier = Modifier
                        .offset(x = left.dp, y = top.dp)
                        .width(width.dp)
                        .height(drawn.dp)
                        .clip(shape)
                        .background(fill)
                        .clickable(role = Role.Button) { onOpenSpan(span) }
                        .semantics(mergeDescendants = true) {
                            contentDescription = "${span.summary}, ${minuteLabel(span.startMinute)} to ${minuteLabel(span.endMinute)}" +
                                (span.location?.let { ", $it" } ?: "") + ". Event"
                        },
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(drawn.dp)
                            .background(baseColor),
                    )
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
                    ) {
                        if (drawn >= 24f) {
                            Text(
                                "${minuteLabel(span.startMinute)} – ${minuteLabel(span.endMinute)}",
                                style = CxType.inSpanTime.tabular,
                                color = c.accentOnSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (drawn >= 32f) {
                            Text(
                                span.summary,
                                style = CxType.inSpanTitle,
                                color = c.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (drawn >= 48f && !span.location.isNullOrBlank()) {
                            Text(
                                span.location,
                                style = CxType.inSpanLocation,
                                color = c.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (date == today) {
                val y = SpanModel.contentTopFor(
                    nowMinute, SpanModel.DAY_ORIGIN_MINUTES, SpanModel.DAY_HOUR_DP,
                )
                Box(
                    Modifier
                        .offset(x = gutter, y = y.dp)
                        .width(fullWidth - gutter)
                        .height(2.dp)
                        .background(c.dangerFill),
                )
                Box(
                    Modifier
                        .offset(x = gutter - 4.dp, y = y.dp - 3.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(c.dangerFill),
                )
            }
            val preview = previewStart
            if (preview != null) {
                val end = previewRangeEnd ?: (preview + SpanModel.TAP_CREATE_MINUTES)
                val top = SpanModel.contentTopFor(
                    preview, SpanModel.DAY_ORIGIN_MINUTES, SpanModel.DAY_HOUR_DP,
                )
                val height = SpanModel.heightFor(end - preview, SpanModel.DAY_HOUR_DP)
                Box(
                    modifier = Modifier
                        .offset(x = columnLeft, y = top.dp)
                        .width(columnWidth)
                        .height(height.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(c.accentSoftStrong)
                        .border(1.5.dp, c.accent, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${minuteLabel(preview)} – ${minuteLabel(end)}",
                        style = CxType.xsMedium.tabular,
                        color = c.accentOnSoft,
                    )
                }
                val pillTop = (top - 28f).coerceAtLeast(0f)
                Box(
                    modifier = Modifier
                        .offset(x = columnLeft + 4.dp, y = pillTop.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.accentFill)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "New event · ${minuteLabel(preview)} – ${minuteLabel(end)}",
                        style = CxType.xsSemi.copy(fontSize = 11.5.sp),
                        color = c.onAccent,
                    )
                }
            }
        }
    }
}

private fun minuteLabel(minutes: Int): String {
    val clamped = minutes.coerceIn(0, 1440)
    return "%02d:%02d".format(clamped / 60, clamped % 60)
}
