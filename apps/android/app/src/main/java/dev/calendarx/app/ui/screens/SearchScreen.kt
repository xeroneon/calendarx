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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.components.CxErrorCard
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxIconView
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.time.ZoneId

private data class SearchHit(
    val item: CalendarItemDto,
    val calendarKey: String,
    val calendarName: String,
    val date: LocalDate?,
    val subtitle: String,
)

@Composable
fun SearchScreen(
    snapshot: CachedSnapshot?,
    syncUi: SyncUi,
    zone: ZoneId,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenResult: (calendarKey: String, uid: String, isTask: Boolean, date: LocalDate?) -> Unit,
    onGoToToday: () -> Unit,
    onNewEvent: (String?) -> Unit,
    onNewTask: () -> Unit,
) {
    val c = LocalCxColors.current
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }

    val hits = remember(snapshot, query, zone) {
        if (snapshot == null) emptyList() else searchItems(snapshot, query, zone)
    }
    val events = hits.filter { it.item.kind != "task" }.take(20)
    val tasks = hits.filter { it.item.kind == "task" }.take(20)

    Column(Modifier.fillMaxSize().background(c.surface)) {
        Column(Modifier.fillMaxWidth().background(c.surface).statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CxIconButton(CxIcon.ARROW_LEFT, Copy.BACK, onBack, tint = c.textMuted)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceHover)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CxIconView(CxIcon.SEARCH, tint = c.textMuted, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(Copy.SEARCH_PLACEHOLDER, style = CxType.md, color = c.textMuted)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = CxType.md.copy(color = c.text),
                            cursorBrush = SolidColor(c.accent),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focus)
                                .semantics { contentDescription = Copy.SEARCH_PLACEHOLDER },
                        )
                    }
                    if (query.isNotEmpty()) {
                        CxIconButton(CxIcon.CLOSE, "Clear search", { query = "" }, tint = c.textMuted, iconSize = 18)
                    }
                }
            }
        }
        val failed = syncUi.error != null && snapshot == null
        if (failed) {
            CxErrorCard(message = syncUi.error?.message ?: "Unknown error", onRetry = onRefresh, onSettings = null)
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (query.isBlank()) {
                item { SearchSectionHeader(Copy.ACTIONS, null) }
                item {
                    SearchActionRow(CxIcon.PLUS, Copy.NEW_EVENT, null, { onNewEvent(null) })
                }
                item {
                    SearchActionRow(CxIcon.PLUS, Copy.NEW_TASK, null, onNewTask)
                }
                item {
                    SearchActionRow(CxIcon.CALENDAR, Copy.GO_TO_TODAY, null, onGoToToday)
                }
            } else if (hits.isEmpty()) {
                item {
                    Text(
                        "No events or reminders match “$query”",
                        style = CxType.sm,
                        color = c.textMuted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    )
                }
                item {
                    SearchActionRow(
                        CxIcon.PLUS,
                        Copy.NEW_EVENT_WITH_TITLE,
                        "“$query”",
                        { onNewEvent(query) },
                    )
                }
            } else {
                if (events.isNotEmpty()) {
                    item { SearchSectionHeader(Copy.EVENTS, events.size) }
                    items(events.size, key = { "e-${events[it].calendarKey}-${events[it].item.uid}" }) { i ->
                        val hit = events[i]
                        SearchActionRow(
                            CxIcon.CALENDAR,
                            hit.item.summary?.takeIf { it.isNotBlank() } ?: Copy.UNTITLED_EVENT,
                            hit.subtitle,
                            onClick = { onOpenResult(hit.calendarKey, hit.item.uid, false, hit.date) },
                        )
                    }
                }
                if (tasks.isNotEmpty()) {
                    item { SearchSectionHeader(Copy.TASKS, tasks.size) }
                    items(tasks.size, key = { "t-${tasks[it].calendarKey}-${tasks[it].item.uid}" }) { i ->
                        val hit = tasks[i]
                        SearchActionRow(
                            CxIcon.CHECKBOX,
                            hit.item.summary?.takeIf { it.isNotBlank() } ?: Copy.UNTITLED_TASK,
                            hit.subtitle,
                            onClick = { onOpenResult(hit.calendarKey, hit.item.uid, true, hit.date) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String, count: Int?) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = CxType.smSemi, color = c.text, modifier = Modifier.semantics { heading() })
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text(count.toString(), style = CxType.xs, color = c.textMuted)
        }
    }
}

@Composable
private fun SearchActionRow(
    icon: CxIcon,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    val c = LocalCxColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.surfaceHover),
                contentAlignment = Alignment.Center,
            ) {
                CxIconView(icon, tint = c.textMuted, size = 18.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = CxType.mdMedium, color = c.text, maxLines = 1)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = CxType.xs, color = c.textMuted, maxLines = 1)
                }
            }
        }
        CxDivider()
    }
}

private fun searchItems(snapshot: CachedSnapshot, query: String, zone: ZoneId): List<SearchHit> {
    val q = query.trim().lowercase(java.util.Locale.US)
    if (q.isEmpty()) return emptyList()
    val events = mutableListOf<SearchHit>()
    val tasks = mutableListOf<SearchHit>()
    for (collection in snapshot.collections) {
        val occurrences = snapshot.occurrences[collection.key].orEmpty()
        for (item in snapshot.items[collection.key].orEmpty()) {
            val haystack = listOfNotNull(item.summary, item.location, item.description)
                .joinToString(" ")
                .lowercase(java.util.Locale.US)
            if (!haystack.contains(q)) continue
            val isTask = item.kind == "task"
            val occ = occurrences.firstOrNull { it.uid == item.uid }
            val date: LocalDate?
            val subtitle: String
            if (isTask) {
                val cal = item.due ?: item.dtstart
                val parts = cal?.let { CachedSnapshot.calTimeParts(it, zone) }
                date = parts?.first
                subtitle = listOfNotNull(
                    parts?.first?.let { Labels.shortDate(it) },
                    parts?.second,
                ).joinToString(" · ").ifBlank { Copy.NO_DATE }
            } else {
                date = occ?.let { item ->
                    val model = dev.calendarx.app.domain.AgendaOccurrence(
                        uid = item.uid,
                        calendarKey = collection.key,
                        calendarName = collection.displayName,
                        calendarColor = collection.color,
                        summary = "",
                        startUtc = item.startUtc,
                        endUtc = item.endUtc,
                        startLocal = item.startLocal,
                        allDay = item.allDay,
                    )
                    Agenda.occurrenceDate(model, zone)
                }
                val time = if (occ == null) null else {
                    if (occ.allDay) Copy.ALL_DAY else {
                        val start = runCatching { java.time.Instant.parse(occ.startUtc).atZone(zone) }.getOrNull()
                        val end = runCatching { java.time.Instant.parse(occ.endUtc).atZone(zone) }.getOrNull()
                        if (start == null) null else if (end == null) Labels.hm(start.toLocalDateTime())
                        else "${Labels.hm(start.toLocalDateTime())} – ${Labels.hm(end.toLocalDateTime())}"
                    }
                }
                subtitle = listOfNotNull(date?.let { Labels.shortDate(it) }, time).joinToString(" · ")
            }
            val hit = SearchHit(item, collection.key, collection.displayName, date, subtitle)
            if (isTask) tasks += hit else events += hit
        }
    }
    return (events + tasks).take(20)
}
