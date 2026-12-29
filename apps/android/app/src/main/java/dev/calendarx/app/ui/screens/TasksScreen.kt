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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.domain.ReminderGroups
import dev.calendarx.app.domain.TaskItem
import dev.calendarx.app.domain.TaskOrder
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxCheckbox
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.components.CxEmptyBlock
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxIconView
import dev.calendarx.app.ui.components.CxSecondaryButton
import dev.calendarx.app.ui.components.CxShimmer
import dev.calendarx.app.ui.components.CxTextAction
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.components.TabScaffold
import dev.calendarx.app.ui.theme.tabular
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxCutTop
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.PaperDim
import dev.calendarx.app.ui.theme.PaperHi
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.PaperLime
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    snapshot: CachedSnapshot?,
    syncUi: SyncUi,
    zone: ZoneId,
    today: LocalDate,
    now: Long,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
    onCreate: () -> Unit,
    onTaskToggle: (calendarKey: String, uid: String, complete: Boolean) -> Unit,
) {
    val c = LocalCxColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var showCompleted by rememberSaveable { mutableStateOf(false) }
    val tasks = remember(snapshot, zone) { snapshot?.tasks(zone).orEmpty() }
    val all = remember(tasks) { TaskOrder.groupReminders(tasks) }
    val shown = remember(all, query) { TaskOrder.filterGroups(all, query) }
    // Reminders are stored collection-wide in the snapshot (not date-windowed), so
    // browsing Month/Week to another month must never render this list as offline.
    val inWindow = snapshot?.windowCovers(today, today) ?: false
    val state = syncUi.readState(
        hasCachedRows = snapshot?.hasAnyRows == true,
        visibleInWindow = inWindow,
        rowCount = if (tasks.isNotEmpty()) 1 else 0,
        windowScoped = false,
    )
    val cold = (state is ReadState.Failed && !state.cached) || (state is ReadState.Offline && !state.cached)

    TabScaffold(
        topBar = {
            CxTopBar(
                title = Copy.TASKS,
                subtitle = Copy.remindersSubtitle(all.openCount, all.completed.size),
                actions = {
                    CxIconButton(CxIcon.SETTINGS, Copy.SETTINGS_CD, onSettings, tint = c.textMuted, iconSize = 22)
                },
            )
        },
        toolRow = {
            ReminderSearchRow(
                query = query,
                onQueryChange = { query = it },
                onClear = { query = "" },
            )
        },
        syncUi = syncUi,
        readState = state,
        onRefresh = onRefresh,
        onSettings = onSettings,
        selectedTab = Tab.TASKS,
        onSelectTab = onSelectTab,
        fabDescription = Copy.NEW_TASK,
        onFab = onCreate,
    ) {
        when {
            state is ReadState.Loading -> TasksSkeleton()
            cold -> Column(
                Modifier.fillMaxSize().background(c.bg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CxEmptyBlock(title = Copy.NOTHING_LOADED_TITLE, body = Copy.NOTHING_LOADED_BODY, icon = CxIcon.WIFI_OFF)
                CxSecondaryButton(Copy.RETRY, onRefresh, modifier = Modifier.width(132.dp))
            }
            state is ReadState.Empty -> {
                Box(Modifier.fillMaxSize().background(c.bg), contentAlignment = Alignment.Center) {
                    if (snapshot?.collections.isNullOrEmpty() && snapshot != null) {
                        CxEmptyBlock(title = Copy.TASKS_EMPTY_TITLE, body = Copy.ZERO_COLLECTIONS_BODY, icon = CxIcon.CHECKBOX)
                    } else if (query.isEmpty()) {
                        CxEmptyBlock(
                            title = Copy.TASKS_EMPTY_TITLE,
                            body = Copy.TASKS_EMPTY_BODY,
                            ctaLabel = Copy.NEW_TASK,
                            onCta = onCreate,
                            icon = CxIcon.CHECKBOX,
                        )
                    } else {
                        NoMatchBlock(query = query, onClear = { query = "" })
                    }
                }
            }
            tasks.isEmpty() && state !is ReadState.Loaded -> Column(
                Modifier.fillMaxSize().background(c.bg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CxEmptyBlock(title = Copy.NOTHING_LOADED_TITLE, body = Copy.NOTHING_LOADED_BODY, icon = CxIcon.WIFI_OFF)
                CxSecondaryButton(Copy.RETRY, onRefresh, modifier = Modifier.width(132.dp))
            }
            else -> PullToRefreshBox(
                isRefreshing = syncUi.syncing && snapshot != null,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize().background(c.bg),
            ) {
                if (all.isEmpty) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CxEmptyBlock(
                            title = Copy.TASKS_EMPTY_TITLE,
                            body = Copy.TASKS_EMPTY_BODY,
                            ctaLabel = Copy.NEW_TASK,
                            onCta = onCreate,
                            icon = CxIcon.CHECKBOX,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
                    ) {
                        if (shown.isEmpty) {
                            item(key = "no-match") {
                                NoMatchBlock(query = query, onClear = { query = "" })
                            }
                        }
                        if (shown.scheduled.isNotEmpty()) {
                            item(key = "h-scheduled") {
                                ReminderSectionHeader(
                                    label = Copy.SCHEDULED_GROUP,
                                    count = shown.scheduled.size,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                                )
                            }
                            item(key = "l-scheduled") {
                                ReminderCard {
                                    shown.scheduled.forEachIndexed { index, task ->
                                        TaskCardRow(
                                            task = task,
                                            today = today,
                                            showDivider = index < shown.scheduled.lastIndex,
                                            onClick = { onOpenDetail(task.calendarKey, task.uid, task.dueDate) },
                                            onToggle = { onTaskToggle(task.calendarKey, task.uid, !task.completed) },
                                        )
                                    }
                                }
                            }
                        }
                        if (shown.undated.isNotEmpty()) {
                            item(key = "h-undated") {
                                ReminderSectionHeader(
                                    label = Copy.UNDATED_GROUP,
                                    count = shown.undated.size,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                                )
                            }
                            item(key = "l-undated") {
                                ReminderCard {
                                    shown.undated.forEachIndexed { index, task ->
                                        TaskCardRow(
                                            task = task,
                                            today = today,
                                            showDivider = index < shown.undated.lastIndex,
                                            showDueBadge = false,
                                            onClick = { onOpenDetail(task.calendarKey, task.uid, task.dueDate) },
                                            onToggle = { onTaskToggle(task.calendarKey, task.uid, !task.completed) },
                                        )
                                    }
                                }
                            }
                        }
                        if (shown.completed.isNotEmpty()) {
                            val expanded = query.isNotBlank() || showCompleted
                            item(key = "h-completed") {
                                CompletedSectionHeader(
                                    count = shown.completed.size,
                                    expanded = expanded,
                                    canToggle = query.isBlank(),
                                    onToggle = { showCompleted = !showCompleted },
                                    modifier = Modifier.padding(top = 16.dp, bottom = if (expanded) 6.dp else 0.dp),
                                )
                            }
                            if (expanded) {
                                item(key = "l-completed") {
                                    ReminderCard {
                                        shown.completed.forEachIndexed { index, task ->
                                            TaskCardRow(
                                                task = task,
                                                today = today,
                                                showDivider = index < shown.completed.lastIndex,
                                                onClick = { onOpenDetail(task.calendarKey, task.uid, task.dueDate) },
                                                onToggle = { onTaskToggle(task.calendarKey, task.uid, !task.completed) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (shown.cancelled.isNotEmpty()) {
                            item(key = "h-cancelled") {
                                ReminderSectionHeader(
                                    label = Copy.CANCELLED_GROUP,
                                    count = shown.cancelled.size,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                                )
                            }
                            item(key = "l-cancelled") {
                                ReminderCard {
                                    shown.cancelled.forEachIndexed { index, task ->
                                        TaskCardRow(
                                            task = task,
                                            today = today,
                                            showDivider = index < shown.cancelled.lastIndex,
                                            onClick = { onOpenDetail(task.calendarKey, task.uid, task.dueDate) },
                                            onToggle = { onTaskToggle(task.calendarKey, task.uid, !task.completed) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surface)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(CxCutSmall)
                .background(PaperHi)
                .border(1.dp, PaperInk, CxCutSmall)
                .padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CxIconView(CxIcon.SEARCH, tint = PaperInk, size = 16.dp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        Copy.FILTER_TASKS.uppercase(Locale.US),
                        style = CxType.xs.copy(fontSize = 9.8.sp, letterSpacing = 0.06.em),
                        color = c.textSubtle,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = CxType.xs.copy(color = PaperInk, fontSize = 11.sp, letterSpacing = 0.04.em),
                    cursorBrush = SolidColor(PaperInk),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = Copy.FILTER_TASKS },
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(role = Role.Button, onClick = onClear)
                        .semantics { contentDescription = Copy.CLEAR_FILTER },
                    contentAlignment = Alignment.Center,
                ) {
                    CxIconView(CxIcon.CLOSE, tint = PaperInk, size = 16.dp)
                }
            }
        }
    }
}

@Composable
private fun ReminderSectionHeader(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(Locale.US),
            style = CxType.overline.copy(fontSize = 9.8.sp, letterSpacing = 0.09.em),
            color = PaperInk,
        )
        Spacer(Modifier.width(6.dp))
        SectionCount(count)
    }
}

@Composable
private fun CompletedSectionHeader(
    count: Int,
    expanded: Boolean,
    canToggle: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .heightIn(min = 44.dp)
            .clip(CxCutSmall)
            .background(PaperHi)
            .border(1.dp, PaperInk, CxCutSmall)
            .clickable(enabled = canToggle, role = Role.Button, onClick = onToggle)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Copy.COMPLETED_GROUP.uppercase(Locale.US),
            style = CxType.overline.copy(fontSize = 9.8.sp, letterSpacing = 0.08.em),
            color = PaperInk,
        )
        Spacer(Modifier.width(8.dp))
        SectionCount(count)
        Spacer(Modifier.weight(1f))
        CxIconView(
            if (expanded) CxIcon.CHEVRON_DOWN else CxIcon.CHEVRON_RIGHT,
            tint = PaperInk,
            size = 18.dp,
        )
    }
}

@Composable
private fun SectionCount(count: Int) {
    val c = LocalCxColors.current
    Box(
        modifier = Modifier
            .clip(CxCutSmall)
            .background(PaperLime)
            .border(1.dp, PaperInk, CxCutSmall)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(count.toString().padStart(2, '0'), style = CxType.xsSemi.tabular.copy(fontSize = 9.sp), color = PaperInk)
    }
}

@Composable
private fun ReminderCard(content: @Composable () -> Unit) {
    val c = LocalCxColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(CxCutTop)
            .background(PaperHi)
            .border(1.5.dp, PaperInk, CxCutTop),
    ) {
        content()
    }
}

@Composable
private fun TaskCardRow(
    task: TaskItem,
    today: LocalDate,
    showDivider: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    showDueBadge: Boolean = true,
) {
    val c = LocalCxColors.current
    val done = task.completed || task.cancelled
    val overdue = Agenda.isTaskOverdue(task, today)
    val dueLabel = Agenda.taskDueLabel(task, today)
    val repeat = if (done) null else TaskOrder.repeatInfo(task.description)
    val note = if (done || repeat != null) null else TaskOrder.notePreview(task.description)
    val dueBg = when {
        done -> PaperDim
        overdue -> c.dangerSoft
        task.dueDate == null -> PaperDim
        task.dueDate == today -> PaperLime
        else -> PaperHi
    }
    val dueFg = when {
        done -> c.textMuted
        overdue -> c.dangerText
        task.dueDate == null -> PaperInk
        task.dueDate == today -> PaperInk
        else -> c.textMuted
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CxCheckbox(
                checked = task.completed,
                onToggle = onToggle,
                contentDescription = if (task.completed) {
                    "Mark ${task.summary} not complete"
                } else {
                    "Mark ${task.summary} complete"
                },
            )
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    task.summary.ifBlank { Copy.UNTITLED_TASK },
                    style = CxType.mdSemi,
                    color = if (done) c.textMuted else c.text,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        note.uppercase(Locale.US),
                        style = CxType.xs.copy(fontSize = 9.2.sp, lineHeight = 13.sp, letterSpacing = 0.04.em),
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (repeat != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .clip(CxCutSmall)
                            .background(PaperLime)
                            .border(1.dp, PaperInk, CxCutSmall)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CxIconView(CxIcon.REPEAT, tint = PaperInk, size = 12.dp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            repeat.chip.uppercase(Locale.US),
                            style = CxType.xsSemi.copy(fontSize = 8.sp, letterSpacing = 0.04.em),
                            color = PaperInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (task.percentComplete != null && task.percentComplete in 1..99 && !done) {
                Spacer(Modifier.width(6.dp))
                Text("${task.percentComplete}%", style = CxType.xsMedium.tabular, color = c.textMuted)
            }
            if (showDueBadge) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CxCutSmall)
                        .background(dueBg)
                        .then(
                            if (!done && task.dueDate != null) Modifier.border(1.dp, if (task.dueDate == today) PaperInk else c.borderStrong, CxCutSmall)
                            else Modifier
                        )
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                ) {
                    Text(
                        dueLabel.uppercase(Locale.US),
                        style = CxType.xsSemi.copy(fontSize = 8.8.sp, letterSpacing = 0.03.em),
                        color = dueFg,
                        maxLines = 1,
                    )
                }
            }
        }
        if (showDivider) {
            Box(
                Modifier
                    .padding(start = 48.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.border),
            )
        }
    }
}

@Composable
private fun NoMatchBlock(
    query: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCxColors.current
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "No reminders match “$query”",
            style = CxType.sm,
            color = c.textMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        CxTextAction(Copy.CLEAR_FILTER, onClear)
    }
}

@Composable
private fun TasksSkeleton() {
    val c = LocalCxColors.current
    Column(Modifier.fillMaxSize().background(c.bg).padding(horizontal = 16.dp, vertical = 12.dp)) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(CxDims.cardRadius))
                    .background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(CxDims.cardRadius)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CxShimmer(Modifier.size(22.dp), corner = 7)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        CxShimmer(Modifier.width((120 + index % 3 * 34).dp).height(12.dp))
                        Spacer(Modifier.height(8.dp))
                        CxShimmer(Modifier.width((76 + index % 2 * 22).dp).height(9.dp))
                    }
                    CxShimmer(Modifier.width(58.dp).height(22.dp), corner = 8)
                }
            }
        }
    }
}