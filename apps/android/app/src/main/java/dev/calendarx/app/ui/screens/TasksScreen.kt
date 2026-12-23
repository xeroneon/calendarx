package dev.calendarx.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.ReadState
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
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.time.ZoneId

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
    val tasks = remember(snapshot, zone) { snapshot?.tasks(zone).orEmpty() }
    val sorted = remember(tasks, query) { TaskOrder.filterTasks(TaskOrder.sortTasks(tasks), query) }
    val open = sorted.filter { !it.completed && !it.cancelled }
    val completed = sorted.filter { it.completed }
    val inWindow = snapshot?.windowCovers(today, today) ?: false
    val state = syncUi.readState(
        hasCachedRows = snapshot?.hasAnyRows == true,
        visibleInWindow = inWindow,
        rowCount = if (tasks.isNotEmpty()) 1 else 0,
    )
    val cold = (state is ReadState.Failed && !state.cached) || (state is ReadState.Offline && !state.cached)

    TabScaffold(
        topBar = {
            CxTopBar(
                title = Copy.TASKS,
                subtitle = "${tasks.size} reminders",
                actions = {
                    CxIconButton(CxIcon.SETTINGS, Copy.SETTINGS_CD, onSettings, tint = c.textMuted, iconSize = 22)
                },
            )
        },
        toolRow = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = CxDims.toolRow)
                    .background(c.surface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceHover)
                        .padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CxIconView(CxIcon.SEARCH, tint = c.textMuted, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(Copy.FILTER_TASKS, style = CxType.md, color = c.textMuted)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = CxType.md.copy(color = c.text),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = Copy.FILTER_TASKS },
                        )
                    }
                    if (query.isNotEmpty()) {
                        CxIconButton(
                            CxIcon.CLOSE, "Clear filter", { query = "" },
                            tint = c.textMuted, iconSize = 18,
                        )
                    }
                }
            }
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
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CxEmptyBlock(title = Copy.NOTHING_LOADED_TITLE, body = Copy.NOTHING_LOADED_BODY)
                CxSecondaryButton(Copy.RETRY, onRefresh, modifier = Modifier.width(132.dp))
            }
            state is ReadState.Empty -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (snapshot?.collections.isNullOrEmpty() && snapshot != null) {
                        CxEmptyBlock(title = Copy.TASKS_EMPTY_TITLE, body = Copy.ZERO_COLLECTIONS_BODY)
                    } else if (query.isEmpty()) {
                        CxEmptyBlock(
                            title = Copy.TASKS_EMPTY_TITLE,
                            body = Copy.TASKS_EMPTY_BODY,
                            ctaLabel = Copy.NEW_TASK,
                            onCta = onCreate,
                        )
                    } else {
                        NoMatchLine(query = query, onClear = { query = "" })
                    }
                }
            }
            tasks.isEmpty() && state !is ReadState.Loaded -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CxEmptyBlock(title = Copy.NOTHING_LOADED_TITLE, body = Copy.NOTHING_LOADED_BODY)
                CxSecondaryButton(Copy.RETRY, onRefresh, modifier = Modifier.width(132.dp))
            }
            else -> PullToRefreshBox(
                isRefreshing = syncUi.syncing && snapshot != null,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    if (open.isNotEmpty()) {
                        item(key = "h-open") { TaskSectionHeader(Copy.OPEN, open.size) }
                        items(open.size, key = { "o-${open[it].uid}" }) { index ->
                            val task = open[index]
                            TaskListRow(
                                task = task,
                                today = today,
                                onClick = { onOpenDetail(task.calendarKey, task.uid, task.dueDate) },
                                onToggle = { onTaskToggle(task.calendarKey, task.uid, !task.completed) },
                            )
                        }
                    }
                    if (completed.isNotEmpty()) {
                        item(key = "h-completed") { TaskSectionHeader(Copy.COMPLETED_GROUP, completed.size) }
                        items(completed.size, key = { "c-${completed[it].uid}" }) { index ->
                            val task = completed[index]
                            TaskListRow(
                                task = task,
                                today = today,
                                onClick = { onOpenDetail(task.calendarKey, task.uid, task.dueDate) },
                                onToggle = { onTaskToggle(task.calendarKey, task.uid, !task.completed) },
                            )
                        }
                    }
                    if (open.isEmpty() && completed.isEmpty() && query.isNotEmpty()) {
                        item(key = "no-match") {
                            NoMatchLine(query = query, onClear = { query = "" })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskSectionHeader(label: String, count: Int) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CxDims.taskSectionHeader)
            .background(c.surface)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = CxType.smSemi,
            color = c.text,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.width(6.dp))
        Text(count.toString(), style = CxType.xs, color = c.textMuted)
    }
}

@Composable
private fun NoMatchLine(query: String, onClear: () -> Unit) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "No reminders match “$query”",
            style = CxType.sm,
            color = c.textMuted,
            modifier = Modifier.weight(1f),
        )
        CxTextAction(Copy.CLEAR_FILTER, onClear)
    }
}

@Composable
private fun TaskListRow(
    task: TaskItem,
    today: LocalDate,
    onClick: () -> Unit,
    onToggle: () -> Unit,
) {
    val c = LocalCxColors.current
    val overdue = Agenda.isTaskOverdue(task, today)
    val dueLabel = Agenda.taskDueLabel(task, today)
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(end = 16.dp),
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
            Text(
                task.summary,
                style = CxType.md,
                color = if (task.completed) c.textMuted else c.text,
                textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (task.percentComplete != null && !task.completed) {
                Spacer(Modifier.width(8.dp))
                Text("${task.percentComplete}%", style = CxType.xs.tabular, color = c.textMuted)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                dueLabel,
                style = if (overdue) CxType.xsSemi else CxType.xs,
                color = when {
                    task.completed -> c.textMuted
                    overdue -> c.dangerText
                    else -> c.textMuted
                },
                maxLines = 1,
            )
        }
        CxDivider()
    }
}

@Composable
private fun TasksSkeleton() {
    val c = LocalCxColors.current
    Column(Modifier.fillMaxSize().background(c.surface).padding(top = 8.dp)) {
        repeat(6) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CxShimmer(Modifier.size(22.dp), corner = 7)
                Spacer(Modifier.width(14.dp))
                CxShimmer(Modifier.width((120 + index % 3 * 30).dp).height(12.dp))
            }
        }
    }
}
