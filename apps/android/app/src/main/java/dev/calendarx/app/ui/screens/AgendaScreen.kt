package dev.calendarx.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.DayAgenda
import dev.calendarx.app.domain.DayBlock
import dev.calendarx.app.domain.DayContent
import dev.calendarx.app.domain.DayItem
import dev.calendarx.app.domain.DayReminder
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.AgendaDaySkeleton
import dev.calendarx.app.ui.components.AgendaTimeline
import dev.calendarx.app.ui.components.AllDayStrip
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxIconView
import dev.calendarx.app.ui.components.CxSecondaryButton
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.components.DayEmptyBlock
import dev.calendarx.app.ui.components.DayOutOfWindowBlock
import dev.calendarx.app.ui.components.DaySwitcher
import dev.calendarx.app.ui.components.NoTimedEvents
import dev.calendarx.app.ui.components.ReminderOverflowRow
import dev.calendarx.app.ui.components.ReminderRow
import dev.calendarx.app.ui.components.TabScaffold
import dev.calendarx.app.ui.components.TimelineRail
import dev.calendarx.app.ui.theme.CxMotion
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import kotlin.math.roundToInt
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(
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
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
    onCreate: (LocalDate) -> Unit,
    onTaskToggle: (calendarKey: String, uid: String, complete: Boolean) -> Unit,
) {
    val c = LocalCxColors.current
    val context = LocalContext.current
    val is24 = remember(context) { android.text.format.DateFormat.is24HourFormat(context) }
    val viewed = anchor
    val occurrences = remember(snapshot) { snapshot?.agendaOccurrences().orEmpty() }
    val tasks = remember(snapshot, zone) { snapshot?.tasks(zone).orEmpty() }
    val day = remember(occurrences, tasks, viewed, zone) {
        DayAgenda.build(occurrences, tasks, viewed, zone)
    }
    val hasCache = snapshot?.hasAnyRows == true
    val inWindow = snapshot?.windowCovers(viewed, viewed) ?: false
    // The status slot reports sync health only; the window decision lives in dayContentFor (§4.2).
    val slotState = syncUi.readState(
        hasCachedRows = hasCache,
        visibleInWindow = true,
        rowCount = 1,
    )
    val content = DayAgenda.dayContentFor(slotState, hasCache, inWindow, day)
    val savedRange = remember(snapshot) {
        val start = snapshot?.windowStart
        val end = snapshot?.windowEnd
        if (start != null && end != null && !end.isBefore(start)) Labels.savedRange(start, end) else null
    }
    val outOfWindowOffline = content is DayContent.OutOfWindow && content.offline
    val offlineLine1 = if (outOfWindowOffline) Copy.OUTSIDE_DAY_OFFLINE_BAR else Copy.OFFLINE_SHOWING_SAVED
    val offlineLine2 = if (outOfWindowOffline) savedRange?.let { Copy.savedOfflineRange(it) } else null
    var showDatePicker by remember { mutableStateOf(false) }

    TabScaffold(
        topBar = {
            CxTopBar(
                title = "Agenda",
                actions = {
                    CxIconButton(CxIcon.SEARCH, Copy.SEARCH_CD, onSearch, tint = c.textMuted, iconSize = 22)
                    CxIconButton(CxIcon.SETTINGS, Copy.SETTINGS_CD, onSettings, tint = c.textMuted, iconSize = 22)
                },
            )
        },
        header = {
            DaySwitcher(
                viewed = viewed,
                today = today,
                onPick = { onAnchorChange(it) },
                onPrev = { onAnchorChange(DayAgenda.previousDay(viewed)) },
                onNext = { onAnchorChange(DayAgenda.nextDay(viewed)) },
                onPickDate = { showDatePicker = true },
            )
        },
        syncUi = syncUi,
        readState = slotState,
        onRefresh = onRefresh,
        onSettings = onSettings,
        selectedTab = Tab.AGENDA,
        onSelectTab = onSelectTab,
        fabDescription = Copy.NEW_EVENT,
        onFab = { onCreate(viewed) },
        offlineLine1 = offlineLine1,
        offlineLine2 = offlineLine2,
    ) {
        when (content) {
            DayContent.Loading -> AgendaDaySkeleton()
            DayContent.FailedCold -> ColdAgendaBlock(
                message = syncUi.error?.message,
                onRetry = onRefresh,
            )
            is DayContent.OutOfWindow -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                DayOutOfWindowBlock(
                    offline = content.offline,
                    range = savedRange,
                    viewed = viewed,
                    onGoToToday = { onAnchorChange(today) },
                    onRetry = onRefresh,
                )
            }
            DayContent.Empty -> EmptyDayContent(
                collectionsMissing = snapshot != null && snapshot.collections.isNullOrEmpty(),
                onNewEvent = { onCreate(viewed) },
            )
            is DayContent.Day -> AnimatedContent(
                targetState = content.day,
                transitionSpec = {
                    fadeIn(tween(CxMotion.base, easing = CxMotion.easeOut)) togetherWith
                        fadeOut(tween(90, easing = CxMotion.easeIn))
                },
                label = "agendaDay",
            ) { animatedDay ->
                PullToRefreshBox(
                    isRefreshing = syncUi.syncing && hasCache,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DayTimelineContent(
                        day = animatedDay,
                        is24 = is24,
                        onOpenItem = { item: DayItem ->
                            onOpenDetail(item.calendarKey, item.uid, animatedDay.date)
                        },
                        onOpenBlock = { block: DayBlock ->
                            onOpenDetail(block.calendarKey, block.uid, animatedDay.date)
                        },
                        onOpenReminder = { reminder: DayReminder ->
                            onOpenDetail(reminder.calendarKey, reminder.uid, animatedDay.date)
                        },
                        onToggleReminder = { reminder: DayReminder ->
                            onTaskToggle(reminder.calendarKey, reminder.uid, !reminder.completed)
                        },
                        onReminderOverflow = { onSelectTab(Tab.TASKS) },
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        CxDatePicker(
            initial = viewed,
            title = Copy.SELECT_DATE,
            onDismiss = { showDatePicker = false },
            onPick = { picked ->
                showDatePicker = false
                onAnchorChange(picked)
            },
        )
    }
}

@Composable
private fun DayTimelineContent(
    day: DayAgenda,
    is24: Boolean,
    onOpenItem: (DayItem) -> Unit,
    onOpenBlock: (DayBlock) -> Unit,
    onOpenReminder: (DayReminder) -> Unit,
    onToggleReminder: (DayReminder) -> Unit,
    onReminderOverflow: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (day.allDay.isNotEmpty()) {
            AllDayStrip(items = day.allDay, onOpen = onOpenItem)
        }
        if (day.reminders.isNotEmpty()) {
            val visible = day.reminders.take(DayAgenda.REMINDER_MAX)
            visible.forEach { reminder ->
                ReminderRow(
                    reminder = reminder,
                    onOpen = { onOpenReminder(reminder) },
                    onToggle = { onToggleReminder(reminder) },
                )
            }
            if (day.reminderOverflow > 0) {
                ReminderOverflowRow(
                    count = day.reminderOverflow,
                    onMore = onReminderOverflow,
                )
            }
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val timelineHeight = maxHeight.value.roundToInt()
            if (day.blocks.isEmpty()) {
                Box(Modifier.fillMaxSize()) {
                    TimelineRail(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = 16.dp),
                    )
                    NoTimedEvents(Modifier.align(Alignment.Center))
                }
            } else {
                val scrollState = rememberScrollState()
                AgendaTimeline(
                    day = day,
                    viewed = day.date,
                    T = timelineHeight,
                    is24 = is24,
                    scrollState = scrollState,
                    onOpen = onOpenBlock,
                )
            }
        }
    }
}

@Composable
private fun EmptyDayContent(
    collectionsMissing: Boolean,
    onNewEvent: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(LocalCxColors.current.surface),
    ) {
        TimelineRail(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 16.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            DayEmptyBlock(
                collectionsMissing = collectionsMissing,
                onNewEvent = onNewEvent,
            )
        }
    }
}

@Composable
private fun ColdAgendaBlock(message: String?, onRetry: () -> Unit) {
    val c = LocalCxColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CxIconView(CxIcon.WIFI_OFF, tint = c.textMuted, size = 32.dp)
        Spacer(Modifier.height(12.dp))
        Text(Copy.NOTHING_LOADED_TITLE, style = CxType.lgSemi, color = c.text)
        Spacer(Modifier.height(6.dp))
        Text(
            Copy.NOTHING_LOADED_BODY,
            style = CxType.sm,
            color = c.textMuted,
            textAlign = TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(message, style = CxType.mono, color = c.mono, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(16.dp))
        CxSecondaryButton(Copy.RETRY, onRetry, modifier = Modifier.width(132.dp))
    }
}
