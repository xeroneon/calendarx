package dev.calendarx.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.AgendaDay
import dev.calendarx.app.domain.AgendaRow
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxEmptyBlock
import dev.calendarx.app.ui.components.CxErrorCard
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxIconView
import dev.calendarx.app.ui.components.CxPrimaryButton
import dev.calendarx.app.ui.components.CxSecondaryButton
import dev.calendarx.app.ui.components.CxShimmer
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.components.TabScaffold
import dev.calendarx.app.ui.components.parseCxColor
import dev.calendarx.app.ui.theme.tabular
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(
    snapshot: CachedSnapshot?,
    syncUi: SyncUi,
    zone: ZoneId,
    today: LocalDate,
    now: Long,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onSelectTab: (Tab) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenDetail: (calendarKey: String, uid: String, date: LocalDate?) -> Unit,
    onCreate: () -> Unit,
    onTaskToggle: (calendarKey: String, uid: String, complete: Boolean) -> Unit,
) {
    val c = LocalCxColors.current
    val occurrences = remember(snapshot) { snapshot?.agendaOccurrences().orEmpty() }
    val tasks = remember(snapshot, zone) { snapshot?.tasks(zone).orEmpty() }
    val agenda = remember(occurrences, tasks, today, zone) {
        Agenda.buildAgenda(occurrences, tasks, zone, today)
    }
    val hasRows = agenda.total > 0 || agenda.undated.isNotEmpty()
    val hasCache = snapshot?.hasAnyRows == true
    val inWindow = snapshot?.windowCovers(today, today.plusDays(13)) ?: false
    val state = syncUi.readState(hasCachedRows = hasCache, visibleInWindow = inWindow, rowCount = if (hasRows) 1 else 0)
    val offlineBarLine1 = if (hasCache && inWindow) Copy.OFFLINE_SHOWING_SAVED else Copy.OFFLINE_SHOWING_SAVED

    TabScaffold(
        topBar = {
            CxTopBar(
                title = "Agenda",
                subtitle = "Next 14 days",
                actions = {
                    CxIconButton(CxIcon.SEARCH, Copy.SEARCH_CD, onSearch, tint = c.textMuted, iconSize = 22)
                    CxIconButton(CxIcon.SETTINGS, Copy.SETTINGS_CD, onSettings, tint = c.textMuted, iconSize = 22)
                },
            )
        },
        syncUi = syncUi,
        readState = state,
        onRefresh = onRefresh,
        onSettings = onSettings,
        selectedTab = Tab.AGENDA,
        onSelectTab = onSelectTab,
        fabDescription = Copy.NEW_EVENT,
        onFab = onCreate,
        offlineLine1 = offlineBarLine1,
    ) {
        val showCold = !hasCache || (state is ReadState.Offline && !inWindow) ||
            (state is ReadState.Failed && !hasRows) || (state is ReadState.Offline && !hasRows)
        when {
            state is ReadState.Loading -> AgendaSkeleton()
            showCold && (state is ReadState.Failed || state is ReadState.Offline) -> ColdAgendaBlock(
                message = syncUi.error?.message,
                onRetry = onRefresh,
            )
            state is ReadState.Empty -> {
                if (snapshot?.collections.isNullOrEmpty() && snapshot != null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CxEmptyBlock(title = Copy.AGENDA_EMPTY_TITLE, body = Copy.ZERO_COLLECTIONS_BODY)
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CxEmptyBlock(
                            title = Copy.AGENDA_EMPTY_TITLE,
                            body = Copy.AGENDA_EMPTY_BODY,
                            ctaLabel = Copy.NEW_EVENT,
                            onCta = onCreate,
                        )
                    }
                }
            }
            else -> PullToRefreshBox(
                isRefreshing = syncUi.syncing && hasCache,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    agenda.sections.forEach { section ->
                        item(key = "h-${section.date}") {
                            AgendaDayHeader(section) {
                                runCatching { LocalDate.parse(section.date) }.getOrNull()?.let(onOpenDay)
                            }
                        }
                        items(section.rows.size, key = { "r-${section.rows[it].id}" }) { index ->
                            val row = section.rows[index]
                            AgendaListRow(
                                row = row,
                                date = LocalDate.parse(section.date),
                                onOpen = { onOpenDetail(row.calendarKey, row.uid, LocalDate.parse(section.date)) },
                                onToggleTask = { onTaskToggle(row.calendarKey, row.uid, !row.completed) },
                            )
                        }
                    }
                    if (agenda.undated.isNotEmpty()) {
                        item(key = "h-undated") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                                    .background(c.surface)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "No date · ${agenda.undated.size} reminders",
                                    style = CxType.smSemi,
                                    color = c.text,
                                    modifier = Modifier.semantics { heading() },
                                )
                            }
                        }
                        items(agenda.undated.size, key = { "u-${agenda.undated[it].id}" }) { index ->
                            val row = agenda.undated[index]
                            AgendaListRow(
                                row = row,
                                date = null,
                                onOpen = { onOpenDetail(row.calendarKey, row.uid, null) },
                                onToggleTask = { onTaskToggle(row.calendarKey, row.uid, !row.completed) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaDayHeader(section: AgendaDay, onClick: () -> Unit) {
    val c = LocalCxColors.current
    val date = runCatching { LocalDate.parse(section.date) }.getOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.surface)
            .padding(top = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                section.label,
                style = CxType.smSemi,
                color = c.text,
                modifier = Modifier.semantics { heading() },
            )
            if (date != null) {
                Spacer(Modifier.width(8.dp))
                Text(Labels.shortDate(date), style = CxType.xs, color = c.textMuted)
            }
        }
        Spacer(Modifier.height(6.dp))
        dev.calendarx.app.ui.components.CxDivider()
    }
}

@Composable
fun AgendaListRow(
    row: AgendaRow,
    date: LocalDate?,
    onOpen: () -> Unit,
    onToggleTask: () -> Unit,
) {
    val c = LocalCxColors.current
    val isTask = row.kind == "task"
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics(mergeDescendants = true) {
                    contentDescription = buildString {
                        append(row.timeLabel)
                        append(", ")
                        append(row.summary)
                        if (isTask) append(", reminder") else append(", Event")
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .heightIn(min = 56.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isTask) {
                    dev.calendarx.app.ui.components.CxCheckbox(
                        checked = row.completed,
                        onToggle = onToggleTask,
                        contentDescription = if (row.completed) {
                            "Mark ${row.summary} not complete"
                        } else {
                            "Mark ${row.summary} complete"
                        },
                    )
                } else {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(parseCxColor(row.calendarColor) ?: c.accent),
                    )
                }
            }
            Box(Modifier.width(62.dp)) {
                Text(
                    row.timeLabel,
                    style = CxType.xs.tabular,
                    color = if (isTask) {
                        when {
                            row.overdue -> c.dangerText
                            row.completed -> c.textMuted
                            else -> c.textMuted
                        }
                    } else if (row.allDay) {
                        c.text
                    } else {
                        c.textMuted
                    },
                    fontWeight = when {
                        isTask && row.overdue -> androidx.compose.ui.text.font.FontWeight.SemiBold
                        !isTask && row.allDay -> androidx.compose.ui.text.font.FontWeight.Medium
                        else -> null
                    },
                    maxLines = 2,
                )
            }
            Text(
                row.summary,
                style = CxType.md,
                color = if (isTask && row.completed) c.textMuted else c.text,
                textDecoration = if (isTask && row.completed) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (row.percent != null && isTask && !row.completed) {
                Spacer(Modifier.width(8.dp))
                Text("${row.percent}%", style = CxType.xs.tabular, color = c.textMuted)
            }
            if (isTask) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "REMINDER",
                    style = CxType.taskTag,
                    color = if (row.completed) c.textMuted else c.accent,
                )
            }
            Spacer(Modifier.width(16.dp))
        }
        Box(Modifier.padding(start = 16.dp)) {
            dev.calendarx.app.ui.components.CxDivider()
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
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        CxIconView(CxIcon.WIFI_OFF, tint = c.textMuted, size = 32.dp)
        Spacer(Modifier.height(12.dp))
        Text(Copy.NOTHING_LOADED_TITLE, style = CxType.lgSemi, color = c.text)
        Spacer(Modifier.height(6.dp))
        Text(
            Copy.NOTHING_LOADED_BODY,
            style = CxType.sm,
            color = c.textMuted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (!message.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(message, style = CxType.mono, color = c.mono, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Spacer(Modifier.height(16.dp))
        CxSecondaryButton(Copy.RETRY, onRetry, modifier = Modifier.width(132.dp))
    }
}

@Composable
private fun AgendaSkeleton() {
    val c = LocalCxColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surface)
            .padding(top = 12.dp),
    ) {
        repeat(2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CxShimmer(Modifier.width(72.dp).height(12.dp))
                Spacer(Modifier.width(8.dp))
                CxShimmer(Modifier.width(52.dp).height(12.dp))
            }
            repeat(3) { index ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CxShimmer(Modifier.size(16.dp), corner = 8)
                    Spacer(Modifier.width(20.dp))
                    CxShimmer(Modifier.width(52.dp).height(10.dp))
                    Spacer(Modifier.width(20.dp))
                    CxShimmer(Modifier.width((150 - index * 26).dp).height(12.dp))
                }
            }
        }
    }
}
