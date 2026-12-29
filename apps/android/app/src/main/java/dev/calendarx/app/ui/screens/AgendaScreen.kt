package dev.calendarx.app.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.DayAgenda
import dev.calendarx.app.domain.DayBlock
import dev.calendarx.app.domain.DayContent
import dev.calendarx.app.domain.DayItem
import dev.calendarx.app.domain.DayReminder
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.SwipeAxis
import dev.calendarx.app.domain.slideDirection
import dev.calendarx.app.domain.swipeAlpha
import dev.calendarx.app.domain.swipeClamp
import dev.calendarx.app.domain.swipeCommit
import dev.calendarx.app.domain.swipeLock
import dev.calendarx.app.domain.swipeOutMs
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.AgendaDaySkeleton
import dev.calendarx.app.ui.components.AgendaTimeline
import dev.calendarx.app.ui.components.AllDayStrip
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxDatePicker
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
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.time.LocalDate
import java.time.ZoneId

/** Day-change host phases (design rev 5, §12.2). */
private enum class SwipePhase { Idle, Dragging, Out, In }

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
    val dpConverter = LocalDensity.current
    val is24 = remember(context) { android.text.format.DateFormat.is24HourFormat(context) }
    val viewed = anchor
    val occurrences = remember(snapshot) { snapshot?.agendaOccurrences().orEmpty() }
    val tasks = remember(snapshot, zone) { snapshot?.tasks(zone).orEmpty() }
    val day = remember(occurrences, tasks, viewed, zone) {
        DayAgenda.build(occurrences, tasks, viewed, zone)
    }
    val eventDates = remember(occurrences, zone) { occurrences.map { Agenda.occurrenceDate(it, zone) }.toSet() }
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

    // Day-change host (rev 5 §12.2): one Animatable tx + phase shared by swipe, arrows,
    // the date picker and "Go to today". Reduced motion hides the manual drag visuals only;
    // the lock/commit logic (and the instant anchor swap) keeps running.
    val motionEnabled = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) != 0f
    val scope = rememberCoroutineScope()
    val tx = remember { Animatable(0f) }
    var phase by remember { mutableStateOf(SwipePhase.Idle) }
    var contentWidthDp by remember { mutableStateOf(0f) }

    val goTo: (LocalDate) -> Unit = { next ->
        if (next != viewed && phase == SwipePhase.Idle) {
            val d = slideDirection(viewed, next)
            phase = SwipePhase.Out
            scope.launch {
                val w = if (contentWidthDp > 0f) contentWidthDp else 360f
                tx.animateTo(-d * w, tween(swipeOutMs(0f, w), easing = CxMotion.easeIn))
                onAnchorChange(next)
                tx.snapTo(d * w)
                phase = SwipePhase.In
                tx.animateTo(0f, tween(CxMotion.swipeIn, easing = CxMotion.easeOut))
                phase = SwipePhase.Idle
            }
        }
    }

    val dragTo: (Float) -> Unit = { value ->
        scope.launch(start = CoroutineStart.UNDISPATCHED) { tx.snapTo(value) }
    }
    val snapBack: () -> Unit = {
        if (phase == SwipePhase.Dragging) {
            scope.launch {
                tx.animateTo(0f, tween(CxMotion.swipeSnap, easing = CxMotion.easeOut))
                phase = SwipePhase.Idle
            }
        }
    }
    val commitSwipe: (Int) -> Unit = { dir ->
        if (phase == SwipePhase.Dragging && dir != 0) {
            phase = SwipePhase.Out
            scope.launch {
                val w = if (contentWidthDp > 0f) contentWidthDp else 360f
                val start = tx.value
                tx.animateTo(-dir * w, tween(swipeOutMs(start, w), easing = CxMotion.easeIn))
                onAnchorChange(viewed.plusDays(dir.toLong()))
                tx.snapTo(dir * w)
                phase = SwipePhase.In
                tx.animateTo(0f, tween(CxMotion.swipeIn, easing = CxMotion.easeOut))
                phase = SwipePhase.Idle
            }
        } else {
            snapBack()
        }
    }

    TabScaffold(
        topBar = {
            CxTopBar(
                title = "CalendarX",
                subtitle = "Day Ledger",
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
                onPrev = { goTo(DayAgenda.previousDay(viewed)) },
                onNext = { goTo(DayAgenda.nextDay(viewed)) },
                onPickDate = { if (phase == SwipePhase.Idle) showDatePicker = true },
                onSelectDate = { next -> goTo(next) },
                eventDates = eventDates,
                eventCount = day.blocks.size + day.allDay.size,
                reminderCount = day.reminders.size + day.reminderOverflow,
            )
        },
        syncUi = syncUi,
        readState = slotState,
        onRefresh = onRefresh,
        onSettings = onSettings,
        selectedTab = Tab.AGENDA,
        onSelectTab = onSelectTab,
        reserveBottomBarSpace = true,
        fabDescription = Copy.NEW_EVENT,
        onFab = { onCreate(viewed) },
        offlineLine1 = offlineLine1,
        offlineLine2 = offlineLine2,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.surface)
                .onSizeChanged { contentWidthDp = (it.width / dpConverter.density).coerceAtLeast(1f) }
                .pointerInput(viewed) {
                    val densityPx = this.density
                    val slopDp = viewConfiguration.touchSlop / densityPx
                    awaitEachGesture {
                        // Wait for a real down before gating on phase: returning from the
                        // block without suspending busy-spins awaitEachGesture (awaitAllPointersUp
                        // returns immediately with no pointer down), starving the slide frames.
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (phase != SwipePhase.Idle) {
                            // A slide is running: drop this press instead of queuing it (§12.2).
                            // Consume the rest of the stream on the Initial pass so child tap
                            // detectors never see an unconsumed up, then wait for pointer-up.
                            val blockedId = down.id
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == blockedId } ?: break
                                change.consume()
                                if (!change.pressed) break
                            }
                            return@awaitEachGesture
                        }
                        val pointerId = down.id
                        val startX = down.position.x
                        val startY = down.position.y
                        var locked = SwipeAxis.None
                        var dragDp = 0f
                        var lastMoveUptime = down.uptimeMillis
                        var releaseVelocityDp = 0f
                        var released = false
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                if (locked == SwipeAxis.Horizontal) {
                                    change.consume()
                                    val restedMs = change.uptimeMillis - lastMoveUptime
                                    if (restedMs <= 120L) {
                                        releaseVelocityDp = tracker.calculateVelocity().x / densityPx
                                    }
                                    released = true
                                }
                                break
                            }
                            tracker.addPosition(change.uptimeMillis, change.position)
                            lastMoveUptime = change.uptimeMillis
                            val dxDp = (change.position.x - startX) / densityPx
                            val dyDp = (change.position.y - startY) / densityPx
                            if (locked == SwipeAxis.None) {
                                // A nested scrollable (timeline, pull-to-refresh, all-day strip) consumed
                                // first: it keeps the pointer, the day does not change.
                                if (change.isConsumed) break
                                when (swipeLock(dxDp, dyDp, slopDp)) {
                                    SwipeAxis.Horizontal -> {
                                        if (phase != SwipePhase.Idle) break
                                        locked = SwipeAxis.Horizontal
                                        phase = SwipePhase.Dragging
                                        dragDp = swipeClamp(dxDp, contentWidthDp)
                                        dragTo(dragDp)
                                        change.consume()
                                    }
                                    SwipeAxis.Vertical -> break
                                    SwipeAxis.None -> Unit
                                }
                            } else if (locked == SwipeAxis.Horizontal) {
                                dragDp = swipeClamp(dxDp, contentWidthDp)
                                dragTo(dragDp)
                                change.consume()
                            }
                        }
                        if (locked == SwipeAxis.Horizontal) {
                            if (released) commitSwipe(swipeCommit(dragDp, releaseVelocityDp, contentWidthDp))
                            else snapBack()
                        }
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (motionEnabled) {
                            translationX = tx.value * this.density
                            alpha = swipeAlpha(tx.value, contentWidthDp)
                        }
                    },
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
                            onGoToToday = { goTo(today) },
                            onRetry = onRefresh,
                        )
                    }
                    DayContent.Empty -> EmptyDayContent(
                        collectionsMissing = snapshot != null && snapshot.collections.isNullOrEmpty(),
                        onNewEvent = { onCreate(viewed) },
                    )
                    is DayContent.Day -> {
                        val shownDay = content.day
                        PullToRefreshBox(
                            isRefreshing = syncUi.syncing && hasCache,
                            onRefresh = onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            DayTimelineContent(
                                day = shownDay,
                                is24 = is24,
                                onOpenItem = { item: DayItem ->
                                    onOpenDetail(item.calendarKey, item.uid, shownDay.date)
                                },
                                onOpenBlock = { block: DayBlock ->
                                    onOpenDetail(block.calendarKey, block.uid, shownDay.date)
                                },
                                onOpenReminder = { reminder: DayReminder ->
                                    onOpenDetail(reminder.calendarKey, reminder.uid, shownDay.date)
                                },
                                onToggleReminder = { reminder: DayReminder ->
                                    onTaskToggle(reminder.calendarKey, reminder.uid, !reminder.completed)
                                },
                                onReminderOverflow = { onSelectTab(Tab.TASKS) },
                                onPrevDay = { goTo(DayAgenda.previousDay(viewed)) },
                                onNextDay = { goTo(DayAgenda.nextDay(viewed)) },
                            )
                        }
                    }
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
                goTo(picked)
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
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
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
                // New day starts scrolled to top (§12.3): a fresh ScrollState per date.
                val scrollState = remember(day.date) { ScrollState(0) }
                AgendaTimeline(
                    day = day,
                    viewed = day.date,
                    T = timelineHeight,
                    is24 = is24,
                    scrollState = scrollState,
                    onOpen = onOpenBlock,
                    onPrevDay = onPrevDay,
                    onNextDay = onNextDay,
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