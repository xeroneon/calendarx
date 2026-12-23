package dev.calendarx.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.TodayAgenda
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.data.loadTodayAgenda
import dev.calendarx.app.domain.AgendaDay
import java.time.ZoneId

/** Honest agenda states: loading, failure + retry, or real data (empty only after success). */
private sealed interface AgendaUiState {
    data object Loading : AgendaUiState
    data class Error(val message: String) : AgendaUiState
    data class Loaded(val agenda: TodayAgenda) : AgendaUiState
}

/**
 * Agenda home: the account's calendar list plus today's real server-expanded occurrences.
 * A failed fetch renders an error card with Retry — never an empty calendar.
 */
@Composable
fun AgendaScreen(
    origin: String,
    token: String,
    api: ApiClient,
    zone: ZoneId,
    onSessionExpired: (String) -> Unit,
    onSignedOut: () -> Unit,
) {
    var ui by remember { mutableStateOf<AgendaUiState>(AgendaUiState.Loading) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        ui = AgendaUiState.Loading
        when (val result = loadTodayAgenda(api, origin, token, zone)) {
            is ApiResult.Ok -> ui = AgendaUiState.Loaded(result.value)
            is ApiResult.Err -> {
                if (result.httpStatus == 401 || result.code == "auth_required") {
                    onSessionExpired(result.message)
                }
                ui = AgendaUiState.Error(result.message)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "CalendarX",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    origin.removePrefix("https://").removePrefix("http://"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = { reloadKey += 1 },
                enabled = ui !is AgendaUiState.Loading,
            ) { Text("Refresh") }
            TextButton(onClick = onSignedOut) { Text("Sign out") }
        }
        Spacer(Modifier.height(8.dp))
        val current = ui
        when (current) {
            AgendaUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Loading calendars and today's events…",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is AgendaUiState.Error -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Couldn't load your calendar",
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            current.message,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { reloadKey += 1 }) { Text("Retry") }
                    }
                }
            }
            is AgendaUiState.Loaded -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "calendars") { CalendarsCard(current.agenda.calendars) }
                if (current.agenda.days.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "Nothing scheduled today (${current.agenda.todayKey}).",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    items(current.agenda.days, key = { it.date }) { day ->
                        DayCard(day)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarsCard(calendars: List<CalendarCollectionDto>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Text(
                "Calendars (${calendars.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (calendars.isEmpty()) {
                Text(
                    "This account has no calendars yet. Configure a CalDAV connection on the web app.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                for (calendar in calendars) {
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    parseColor(calendar.color)
                                        ?: MaterialTheme.colorScheme.primary
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            calendar.displayName.ifBlank { calendar.key },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCard(day: AgendaDay) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    day.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    day.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            for (row in day.rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        row.timeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(104.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            row.summary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            row.calendarName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun parseColor(hex: String?): Color? {
    val raw = hex?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return try {
        val value = android.graphics.Color.parseColor(
            if (raw.startsWith("#")) raw else "#$raw"
        )
        Color(value)
    } catch (_: Exception) {
        null
    }
}
