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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CxDetailSheet(
    snapshot: CachedSnapshot,
    calendarKey: String,
    uid: String,
    date: LocalDate?,
    zone: ZoneId = ZoneId.systemDefault(),
    onDismiss: () -> Unit,
    onUnavailable: () -> Unit,
) {
    val c = LocalCxColors.current
    val item = snapshot.item(calendarKey, uid)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
        val kindLabel = if (isTask) "Task" else "Event"
        val calendarName = snapshot.collectionName(calendarKey)
        val dotColor = parseCxColor(snapshot.collectionColor(calendarKey)) ?: c.accent
        val occurrence = findOccurrence(snapshot, item, calendarKey, date, zone)
        val whenLabel = whenLabel(item, occurrence, date, zone)
        val repeatsLabel = item.recurrence?.let { repeatLabel(it.freq) }
        val location = item.location?.takeIf { it.isNotBlank() }
        val attendees = item.attendees.orEmpty().joinToString(", ") { it.cn?.takeIf { n -> n.isNotBlank() } ?: it.uri.removePrefix("mailto:") }
        val reminders = item.alarms.orEmpty().joinToString(", ") { CachedSnapshot.alarmLabel(it) }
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
            if (location != null) DetailRow(Copy.LOCATION, location)
            if (attendees.isNotBlank()) DetailRow(Copy.ATTENDEES, attendees)
            if (reminders.isNotBlank()) DetailRow(Copy.REMINDERS, reminders)
            if (notes != null) {
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Text(Copy.NOTES, style = CxType.overline, color = c.textMuted)
                    Spacer(Modifier.height(4.dp))
                    Text(notes, style = CxType.sm, color = c.text)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Editing and deleting arrive in the next update.",
                style = CxType.xs,
                color = c.textMuted,
            )
            Spacer(Modifier.height(8.dp))
            CxDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CxTextAction(Copy.DELETE, onUnavailable, color = c.dangerText)
                Spacer(Modifier.weight(1f))
                CxTextAction(Copy.CLOSE, onDismiss)
                Spacer(Modifier.width(4.dp))
                CxPrimaryButton(Copy.EDIT, onUnavailable, modifier = Modifier.width(88.dp))
            }
        }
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
