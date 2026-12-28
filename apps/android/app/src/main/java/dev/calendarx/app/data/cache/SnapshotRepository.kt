package dev.calendarx.app.data.cache

import androidx.room.withTransaction
import dev.calendarx.app.data.api.AlarmDto
import dev.calendarx.app.data.api.ApiJson
import dev.calendarx.app.data.api.CalTimeDto
import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.domain.AgendaOccurrence
import dev.calendarx.app.domain.TaskItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** In-memory view of the Room snapshot used by the read screens. */
data class CachedSnapshot(
    val collections: List<CalendarCollectionDto>,
    val items: Map<String, List<CalendarItemDto>>,
    val occurrences: Map<String, List<OccurrenceDto>>,
    val windowStart: LocalDate?,
    val windowEnd: LocalDate?,
    val lastSyncedAt: Long?,
) {
    val isEmpty: Boolean
        get() = collections.isEmpty() && items.values.all { it.isEmpty() } &&
            occurrences.values.all { it.isEmpty() }

    val hasAnyRows: Boolean
        get() = collections.isNotEmpty() ||
            items.values.any { it.isNotEmpty() } ||
            occurrences.values.any { it.isNotEmpty() }

    fun item(calendarKey: String, uid: String): CalendarItemDto? =
        items[calendarKey]?.firstOrNull { it.uid == uid }

    fun collectionName(calendarKey: String): String =
        collections.firstOrNull { it.key == calendarKey }?.displayName?.takeIf { it.isNotBlank() }
            ?: calendarKey

    fun collectionColor(calendarKey: String): String? =
        collections.firstOrNull { it.key == calendarKey }?.color

    /** Server-expanded occurrences joined with their item summary/location. */
    fun agendaOccurrences(): List<AgendaOccurrence> {
        val out = mutableListOf<AgendaOccurrence>()
        for (collection in collections.ifEmpty {
            occurrences.keys.map { CalendarCollectionDto(it, it) }
        }) {
            val byUid = items[collection.key].orEmpty().associateBy { it.uid }
            for (occurrence in occurrences[collection.key].orEmpty()) {
                val item = byUid[occurrence.uid]
                out += AgendaOccurrence(
                    uid = occurrence.uid,
                    calendarKey = collection.key,
                    calendarName = collection.displayName.ifBlank { collection.key },
                    calendarColor = collection.color,
                    summary = item?.summary?.takeIf { it.isNotBlank() } ?: "(untitled)",
                    startUtc = occurrence.startUtc,
                    endUtc = occurrence.endUtc,
                    startLocal = occurrence.startLocal,
                    allDay = occurrence.allDay,
                    location = item?.location,
                    description = item?.description,
                )
            }
        }
        return out
    }

    /** VTODO rows, with due date/time resolved into [zone]. */
    fun tasks(zone: ZoneId): List<TaskItem> {
        val out = mutableListOf<TaskItem>()
        for (collection in collections) {
            val byUid = items[collection.key].orEmpty()
            for (entry in byUid) {
                if (entry.kind != "task") continue
                val cal = entry.due ?: entry.dtstart
                val (date, time) = cal?.let { calTimeParts(it, zone) } ?: (null to null)
                out += TaskItem(
                    uid = entry.uid,
                    calendarKey = collection.key,
                    calendarName = collection.displayName.ifBlank { collection.key },
                    calendarColor = collection.color,
                    summary = entry.summary?.takeIf { it.isNotBlank() } ?: "(untitled)",
                    status = entry.status,
                    dueDate = date,
                    dueTime = time,
                    percentComplete = entry.percentComplete,
                    description = entry.description,
                    location = entry.location,
                    completed = entry.status == "COMPLETED",
                    cancelled = entry.status == "CANCELLED",
                )
            }
        }
        return out
    }

    fun windowCovers(from: LocalDate, to: LocalDate): Boolean {
        val start = windowStart ?: return false
        val end = windowEnd ?: return false
        return !from.isBefore(start) && !to.isAfter(end)
    }

    companion object {
        fun calTimeParts(cal: CalTimeDto, zone: ZoneId): Pair<LocalDate?, String?>? {
            val date = cal.date
            val time = cal.time
            return when (cal.kind) {
                "date" -> {
                    val d = date?.let { runCatching { LocalDate.of(it.year, it.month, it.day) }.getOrNull() }
                    d to null
                }
                "utc" -> {
                    if (date == null || time == null) return null
                    val instant = runCatching {
                        Instant.parse(
                            "%04d-%02d-%02dT%02d:%02d:%02dZ".format(
                                date.year, date.month, date.day, time.hour, time.minute, time.second,
                            )
                        )
                    }.getOrNull() ?: return null
                    val local = instant.atZone(zone)
                    local.toLocalDate() to "%02d:%02d".format(local.hour, local.minute)
                }
                else -> {
                    val d = date?.let { runCatching { LocalDate.of(it.year, it.month, it.day) }.getOrNull() }
                    val t = time?.let { "%02d:%02d".format(it.hour, it.minute) }
                    d to t
                }
            }
        }

        fun alarmLabel(alarm: AlarmDto): String {
            when (alarm.proximity?.uppercase()) {
                "ARRIVE" -> return "On arrival"
                "DEPART" -> return "On departure"
            }
            val trigger = alarm.trigger ?: return "At time of event"
            return when {
                trigger == "PT0S" || trigger == "P0D" -> "At time of event"
                trigger.startsWith("-P") || trigger.startsWith("P") -> {
                    val minutes = durationMinutes(trigger)
                    when {
                        minutes == null -> trigger
                        minutes < 60 -> "$minutes minutes before"
                        minutes == 60 -> "1 hour before"
                        minutes % 1440 == 0 -> "${minutes / 1440} day before"
                        minutes % 60 == 0 -> "${minutes / 60} hours before"
                        else -> "$minutes minutes before"
                    }
                }
                else -> "At time of event"
            }
        }

        private fun durationMinutes(iso: String): Int? {
            val m = Regex("""^P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$""")
                .matchEntire(iso.trim()) ?: return null
            val days = m.groupValues[1].toIntOrNull() ?: 0
            val hours = m.groupValues[2].toIntOrNull() ?: 0
            val minutes = m.groupValues[3].toIntOrNull() ?: 0
            val seconds = m.groupValues[4].toIntOrNull() ?: 0
            val total = days * 1440 + hours * 60 + minutes + if (seconds >= 30) 1 else 0
            return total.takeIf { it >= 0 }
        }
    }
}

/** Persists a full server snapshot into Room in one transaction. */
class SnapshotRepository(private val db: CalendarCacheDatabase) {
    private val dao = db.cacheDao()

    suspend fun read(): CachedSnapshot? = withContext(Dispatchers.Default) {
        val state = dao.syncState() ?: return@withContext null
        val collections = dao.collections().map {
            CalendarCollectionDto(it.key, it.displayName, it.color, it.description)
        }
        val items = mutableMapOf<String, MutableList<CalendarItemDto>>()
        for (row in dao.items()) {
            val dto = runCatching {
                ApiJson.decodeFromString<CalendarItemDto>(row.json)
            }.getOrNull() ?: continue
            items.getOrPut(row.calendarKey) { mutableListOf() } += dto
        }
        val occurrences = mutableMapOf<String, MutableList<OccurrenceDto>>()
        for (row in dao.occurrences()) {
            val dto = runCatching {
                ApiJson.decodeFromString<OccurrenceDto>(row.json)
            }.getOrNull() ?: continue
            occurrences.getOrPut(row.calendarKey) { mutableListOf() } += dto
        }
        if (collections.isEmpty() && items.isEmpty() && occurrences.isEmpty() && state.lastSyncedAt == null) {
            return@withContext null
        }
        CachedSnapshot(
            collections = collections,
            items = items,
            occurrences = occurrences,
            windowStart = state.windowStart?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            windowEnd = state.windowEnd?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            lastSyncedAt = state.lastSyncedAt,
        )
    }

    /**
     * Writes the optimistic visible rows for one collection, keeping a backup of the last
     * confirmed rows the first time that collection has a pending write. A process death
     * before confirmation is recovered by [recoverOptimistic], so the cache never keeps
     * an unconfirmed optimistic change as if it were server truth.
     */
    suspend fun writeOptimisticCollection(
        calendarKey: String,
        confirmedItems: List<CalendarItemDto>,
        confirmedOccurrences: List<OccurrenceDto>,
        items: List<CalendarItemDto>,
        occurrences: List<OccurrenceDto>,
        hasPending: Boolean,
        now: Long,
    ) {
        db.withTransaction {
            if (hasPending) {
                if (dao.optimisticBackup(calendarKey) == null) {
                    dao.putOptimisticBackup(
                        OptimisticBackupEntity(
                            calendarKey = calendarKey,
                            itemsJson = ApiJson.encodeToString(confirmedItems),
                            occurrencesJson = ApiJson.encodeToString(confirmedOccurrences),
                            createdAt = now,
                        )
                    )
                }
            } else {
                dao.clearOptimisticBackup(calendarKey)
            }
            dao.clearItemsFor(calendarKey)
            dao.clearOccurrencesFor(calendarKey)
            dao.insertItems(items.map { item ->
                ItemEntity(
                    calendarKey = calendarKey,
                    uid = item.uid,
                    kind = item.kind,
                    summary = item.summary,
                    json = ApiJson.encodeToString(item),
                )
            })
            dao.insertOccurrences(occurrences.map { occ ->
                OccurrenceEntity(
                    calendarKey = calendarKey,
                    uid = occ.uid,
                    startUtc = occ.startUtc,
                    endUtc = occ.endUtc,
                    startLocal = occ.startLocal,
                    allDay = occ.allDay,
                    json = ApiJson.encodeToString(occ),
                )
            })
        }
    }

    /** Cold-start recovery: restore confirmed rows for any collection left mid-write. */
    suspend fun recoverOptimistic() {
        db.withTransaction {
            for (backup in dao.optimisticBackups()) {
                val items = runCatching {
                    ApiJson.decodeFromString<List<CalendarItemDto>>(backup.itemsJson)
                }.getOrDefault(emptyList())
                val occurrences = runCatching {
                    ApiJson.decodeFromString<List<OccurrenceDto>>(backup.occurrencesJson)
                }.getOrDefault(emptyList())
                dao.clearItemsFor(backup.calendarKey)
                dao.clearOccurrencesFor(backup.calendarKey)
                dao.insertItems(items.map { item ->
                    ItemEntity(
                        calendarKey = backup.calendarKey,
                        uid = item.uid,
                        kind = item.kind,
                        summary = item.summary,
                        json = ApiJson.encodeToString(item),
                    )
                })
                dao.insertOccurrences(occurrences.map { occ ->
                    OccurrenceEntity(
                        calendarKey = backup.calendarKey,
                        uid = occ.uid,
                        startUtc = occ.startUtc,
                        endUtc = occ.endUtc,
                        startLocal = occ.startLocal,
                        allDay = occ.allDay,
                        json = ApiJson.encodeToString(occ),
                    )
                })
                dao.clearOptimisticBackup(backup.calendarKey)
            }
        }
    }

    suspend fun replace(
        collections: List<CalendarCollectionDto>,
        items: Map<String, List<CalendarItemDto>>,
        occurrences: Map<String, List<OccurrenceDto>>,
        windowStart: LocalDate,
        windowEnd: LocalDate,
        syncedAt: Long,
        now: Long,
    ) {
        db.withTransaction {
            dao.clearOptimisticBackups()
            dao.clearCollections()
            dao.clearItems()
            dao.clearOccurrences()
            dao.insertCollections(collections.map {
                CollectionEntity(it.key, it.displayName, it.color, it.description)
            })
            val itemRows = items.flatMap { (key, list) ->
                list.map { item ->
                    ItemEntity(
                        calendarKey = key,
                        uid = item.uid,
                        kind = item.kind,
                        summary = item.summary,
                        json = ApiJson.encodeToString(item),
                    )
                }
            }
            dao.insertItems(itemRows)
            val occRows = occurrences.flatMap { (key, list) ->
                list.map { occ ->
                    OccurrenceEntity(
                        calendarKey = key,
                        uid = occ.uid,
                        startUtc = occ.startUtc,
                        endUtc = occ.endUtc,
                        startLocal = occ.startLocal,
                        allDay = occ.allDay,
                        json = ApiJson.encodeToString(occ),
                    )
                }
            }
            dao.insertOccurrences(occRows)
            dao.putSyncState(
                SyncStateEntity(
                    id = 1,
                    lastSyncedAt = syncedAt,
                    windowStart = windowStart.toString(),
                    windowEnd = windowEnd.toString(),
                    status = "ok",
                    lastError = null,
                    updatedAt = now,
                )
            )
        }
    }

    /**
     * Replaces one collection's cached items/occurrences atomically after a mutation
     * (XER-868), leaving every other collection's rows untouched. Only called after a
     * successful server write + successful re-fetch — a failed write never lands here.
     */
    suspend fun replaceCollection(
        calendarKey: String,
        items: List<CalendarItemDto>,
        occurrences: List<OccurrenceDto>,
        syncedAt: Long,
        now: Long,
    ) {
        db.withTransaction {
            dao.clearItemsFor(calendarKey)
            dao.clearOccurrencesFor(calendarKey)
            dao.insertItems(items.map { item ->
                ItemEntity(
                    calendarKey = calendarKey,
                    uid = item.uid,
                    kind = item.kind,
                    summary = item.summary,
                    json = ApiJson.encodeToString(item),
                )
            })
            dao.insertOccurrences(occurrences.map { occ ->
                OccurrenceEntity(
                    calendarKey = calendarKey,
                    uid = occ.uid,
                    startUtc = occ.startUtc,
                    endUtc = occ.endUtc,
                    startLocal = occ.startLocal,
                    allDay = occ.allDay,
                    json = ApiJson.encodeToString(occ),
                )
            })
            val previous = dao.syncState()
            dao.putSyncState(
                (previous ?: SyncStateEntity(id = 1)).copy(
                    lastSyncedAt = syncedAt,
                    status = "ok",
                    lastError = null,
                    updatedAt = now,
                )
            )
        }
    }

    suspend fun recordFailure(message: String, offline: Boolean, now: Long) {
        db.withTransaction {
            val previous = dao.syncState()
            dao.putSyncState(
                (previous ?: SyncStateEntity(id = 1)).copy(
                    status = if (offline) "offline" else "error",
                    lastError = message,
                    updatedAt = now,
                )
            )
        }
    }

    suspend fun clear() {
        db.withTransaction {
            dao.clearOptimisticBackups()
            dao.clearCollections()
            dao.clearItems()
            dao.clearOccurrences()
            dao.clearSyncState()
        }
    }
}
