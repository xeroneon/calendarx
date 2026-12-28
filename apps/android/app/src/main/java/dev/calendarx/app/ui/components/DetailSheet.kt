package dev.calendarx.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.AgendaOccurrence
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.Labels
import dev.calendarx.app.domain.TaskOrder
import dev.calendarx.app.domain.WriteOutcome
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CxDetailSheet(
    snapshot: CachedSnapshot,
    calendarKey: String,
    uid: String,
    date: LocalDate?,
    zone: ZoneId = ZoneId.systemDefault(),
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: suspend () -> WriteOutcome,
    onSessionExpired: () -> Unit,
) {
    val c = LocalCxColors.current
    val item = snapshot.item(calendarKey, uid)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var confirmDelete by remember(uid) { mutableStateOf(false) }
    var deleting by remember(uid) { mutableStateOf(false) }
    var deleteError by remember(uid) { mutableStateOf<String?>(null) }
    val runDelete: () -> Unit = {
        deleting = true
        deleteError = null
        scope.launch {
            when (val outcome = onDelete()) {
                WriteOutcome.Success -> {
                    deleting = false
                    confirmDelete = false
                    onDismiss()
                }
                is WriteOutcome.Failed -> {
                    deleting = false
                    confirmDelete = false
                    deleteError = "Couldn't delete — ${outcome.message}. The event is still in your calendar."
                }
                WriteOutcome.AuthExpired -> {
                    deleting = false
                    confirmDelete = false
                    onSessionExpired()
                }
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surfaceRaised,
        contentColor = c.text,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        scrimColor = c.overlay,
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.borderHover),
                )
            }
        },
    ) {
        if (item == null) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(Copy.ITEM_GONE, style = CxType.md, color = c.textMuted)
            }
            return@ModalBottomSheet
        }
        val isTask = item.kind == "task"
        val title = item.summary?.takeIf { it.isNotBlank() } ?: if (isTask) Copy.UNTITLED_TASK else Copy.UNTITLED_EVENT
        val kindLabel = if (isTask) "Reminder" else "Event"
        val calendarName = snapshot.collectionName(calendarKey)
        val dotColor = parseCxColor(snapshot.collectionColor(calendarKey)) ?: c.accent
        val occurrence = findOccurrence(snapshot, item, calendarKey, date, zone)
        val whenLabel = whenLabel(item, occurrence, date, zone)
        val repeatsLabel = item.recurrence?.let { repeatLabel(it.freq) }
        val taskRepeat = if (isTask) TaskOrder.repeatInfo(item.description) else null
        val location = item.location?.takeIf { it.isNotBlank() }
        val attendees = item.attendees.orEmpty().joinToString(", ") { it.cn?.takeIf { n -> n.isNotBlank() } ?: it.uri.removePrefix("mailto:") }
        val reminders = item.alarms.orEmpty().joinToString(", ") { CachedSnapshot.alarmLabel(it) }
        val geo = item.geo
        val geofence = geo?.let { g ->
            val name = g.title?.takeIf { it.isNotBlank() } ?: g.address?.takeIf { it.isNotBlank() }
                ?: "%.4f, %.4f".format(g.lat, g.lon)
            val radius = g.radius?.let { " · ${it.toInt()} m radius" } ?: ""
            name + radius
        }
        val notes = item.description?.takeIf { it.isNotBlank() }
        val completed = isTask && item.status == "COMPLETED"

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    title,
                    style = CxType.sheetTitle,
                    color = c.text,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                CxIconButton(CxIcon.CLOSE, Copy.CLOSE_CD, onDismiss, tint = c.textMuted)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Spacer(Modifier.width(6.dp))
                Text("$kindLabel · $calendarName", style = CxType.xs, color = c.textMuted)
            }
            if (completed) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(c.surfaceHover)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(Copy.COMPLETED, style = CxType.xs, color = c.textMuted)
                }
            }
            Spacer(Modifier.height(12.dp))
            CxDivider()
            DetailRow(if (isTask) Copy.DUE else Copy.WHEN, whenLabel)
            if (repeatsLabel != null) DetailRow(Copy.REPEATS, repeatsLabel)
            else if (taskRepeat != null) DetailRow(Copy.REPEATS, taskRepeat.detail)
            if (location != null) DetailRow(Copy.LOCATION, location)
            if (geofence != null) DetailRow(Copy.GEOFENCE, geofence)
            if (attendees.isNotBlank()) DetailRow(Copy.ATTENDEES, attendees)
            if (reminders.isNotBlank()) DetailRow(Copy.NOTIFICATIONS, reminders)
            if (notes != null) {
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(Copy.NOTES, style = CxType.overline, color = c.textMuted)
                    Spacer(Modifier.height(4.dp))
                    Text(notes, style = CxType.sm, color = c.text)
                }
            }
            val deleteFailure = deleteError
            if (deleteFailure != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.bannerBg)
                        .padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        deleteFailure,
                        style = CxType.xs,
                        color = c.textSubtle,
                        modifier = Modifier.weight(1f),
                    )
                    CxTextAction(Copy.RETRY, runDelete, enabled = !deleting)
                }
            }
            Spacer(Modifier.height(8.dp))
            CxDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CxTextAction(
                    if (deleting) Copy.DELETING else Copy.DELETE,
                    { if (!deleting) confirmDelete = true },
                    color = c.dangerText,
                    enabled = !deleting,
                )
                Spacer(Modifier.weight(1f))
                CxTextAction(Copy.CLOSE, onDismiss)
                Spacer(Modifier.width(4.dp))
                CxPrimaryButton(Copy.EDIT, onEdit, modifier = Modifier.width(88.dp))
            }
        }
    }

    if (confirmDelete) {
        val itemTitle = item?.summary?.takeIf { it.isNotBlank() }
            ?: if (item?.kind == "task") Copy.UNTITLED_TASK else Copy.UNTITLED_EVENT
        val isTask = item?.kind == "task"
        AlertDialog(
            onDismissRequest = { if (!deleting) confirmDelete = false },
            containerColor = c.surfaceRaised,
            title = {
                Text(
                    if (isTask == true) Copy.DELETE_TASK_TITLE else Copy.DELETE_EVENT_TITLE,
                    style = CxType.lgSemi,
                    color = c.text,
                )
            },
            text = {
                Text(
                    "Delete “$itemTitle”? This removes it from the calendar and the reminder list.",
                    style = CxType.sm,
                    color = c.textMuted,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = !deleting,
                    onClick = runDelete,
                ) {
                    Text(
                        if (deleting) Copy.DELETING else Copy.DELETE,
                        color = if (deleting) c.textFaint else c.dangerText,
                    )
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    enabled = !deleting,
                    onClick = { confirmDelete = false },
                ) { Text(Copy.CANCEL, color = c.textMuted) }
            },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val c = LocalCxColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(label, style = CxType.xs, color = c.textMuted, modifier = Modifier.width(84.dp))
            Text(value, style = CxType.md, color = c.text, modifier = Modifier.weight(1f))
        }
        CxDivider()
    }
}

private fun findOccurrence(
    snapshot: CachedSnapshot,
    item: CalendarItemDto,
    calendarKey: String,
    date: LocalDate?,
    zone: ZoneId,
): AgendaOccurrence? {
    val occurrences = snapshot.occurrences[calendarKey].orEmpty().filter { it.uid == item.uid }
    if (occurrences.isEmpty()) return null
    val models = occurrences.map { occ ->
        AgendaOccurrence(
            uid = occ.uid,
            calendarKey = calendarKey,
            calendarName = snapshot.collectionName(calendarKey),
            calendarColor = snapshot.collectionColor(calendarKey),
            summary = item.summary.orEmpty(),
            startUtc = occ.startUtc,
            endUtc = occ.endUtc,
            startLocal = occ.startLocal,
            allDay = occ.allDay,
            location = item.location,
            description = item.description,
        )
    }
    if (date != null) {
        models.firstOrNull { Agenda.occurrenceDate(it, zone) == date }?.let { return it }
    }
    return models.minByOrNull { it.startUtc }
}

private fun whenLabel(
    item: CalendarItemDto,
    occurrence: AgendaOccurrence?,
    date: LocalDate?,
    zone: ZoneId,
): String {
    if (occurrence != null) {
        val day = Agenda.occurrenceDate(occurrence, zone)
        val time = Agenda.timeLabel(occurrence, zone)
        return "${Labels.shortDate(day)} · $time"
    }
    val cal = if (item.kind == "task") item.due ?: item.dtstart else item.dtstart
    val parts = cal?.let { CachedSnapshot.calTimeParts(it, zone) }
    val day = parts?.first ?: date
    val time = parts?.second
    if (item.kind == "task" && cal == null) return Copy.NO_DUE_DATE
    return listOfNotNull(day?.let { Labels.shortDate(it) }, time).joinToString(" · ")
}

private fun repeatLabel(freq: String): String = when (freq.uppercase()) {
    "DAILY" -> "Daily"
    "WEEKLY" -> "Weekly"
    "MONTHLY" -> "Monthly"
    "YEARLY" -> "Yearly"
    "HOURLY" -> "Hourly"
    else -> freq
}
