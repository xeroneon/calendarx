package dev.calendarx.app.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import dev.calendarx.app.data.api.GeoDto
import dev.calendarx.app.data.api.ItemWriteRequest
import dev.calendarx.app.data.api.toWriteRequest
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.EditorDraft
import dev.calendarx.app.domain.EditorRules
import dev.calendarx.app.domain.EditorSession
import dev.calendarx.app.domain.EditorTarget
import dev.calendarx.app.domain.RecurChoice
import dev.calendarx.app.domain.WriteOutcome
import dev.calendarx.app.geofence.GeofenceLocation
import dev.calendarx.app.geofence.GeofencePermissions
import dev.calendarx.app.ui.components.CxDatePicker
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.components.CxField
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxIconView
import dev.calendarx.app.ui.components.CxPrimaryButton
import dev.calendarx.app.ui.components.CxSegmented
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxCut
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.PaperHi
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.PaperLime
import dev.calendarx.app.ui.theme.LocalCxColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    target: EditorTarget,
    snapshot: CachedSnapshot?,
    zone: ZoneId,
    today: LocalDate,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onSessionExpired: () -> Unit,
    onDelete: suspend (calendarKey: String, uid: String, draft: EditorDraft) -> WriteOutcome,
    onSave: suspend (calendarKey: String, uid: String?, request: ItemWriteRequest, draft: EditorDraft) -> WriteOutcome,
) {
    val c = LocalCxColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val collections = remember(snapshot?.collections) { snapshot?.collections.orEmpty() }
    val initial = remember(target, collections) {
        target.restoredDraft ?: EditorRules.initialDraft(target, collections.map { it.key }, today, zone)
    }
    var session by remember(target, collections) {
        mutableStateOf(EditorSession(draft = initial, initialDraft = initial))
    }
    val draft = session.draft
    var showNotifications by remember { mutableStateOf(false) }
    var showRepeats by remember { mutableStateOf(false) }
    var showDuration by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var geoBusy by remember(target) { mutableStateOf(false) }
    var geoNotice by remember(target) { mutableStateOf<String?>(null) }
    val geofenceRadii = listOf(100.0, 150.0, 300.0, 500.0)

    fun update(block: (EditorDraft) -> EditorDraft) {
        session = EditorRules.draftChanged(session, block(session.draft))
    }

    fun setGeofenceFromCurrentLocation() {
        if (geoBusy) return
        geoBusy = true
        geoNotice = null
        GeofenceLocation.request(
            context = ctx,
            onResult = { lat, lon ->
                geoBusy = false
                update { current ->
                    val place = current.location.trim().ifBlank { current.title.trim() }
                    current.copy(
                        geo = GeoDto(
                            lat = lat,
                            lon = lon,
                            radius = current.geo?.radius ?: 150.0,
                            title = current.geo?.title?.takeIf { it.isNotBlank() } ?: place.takeIf { it.isNotBlank() },
                            address = current.geo?.address,
                        ),
                        arrive = if (current.arrive || current.depart) current.arrive else true,
                    )
                }
                geoNotice = if (!GeofencePermissions.hasBackgroundLocation(ctx)) {
                    "Set from your current location. Allow all-the-time location in Android Settings so alerts work when CalendarX is closed."
                } else {
                    "Set from your current location."
                }
            },
            onError = { msg ->
                geoBusy = false
                geoNotice = msg
            },
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            GeofencePermissions.hasFineLocation(ctx)
        if (granted) setGeofenceFromCurrentLocation()
        else geoNotice = "Precise location permission is needed to set a geofence."
    }
    val useCurrentLocation: () -> Unit = {
        if (!geoBusy) {
            if (GeofencePermissions.hasFineLocation(ctx)) {
                setGeofenceFromCurrentLocation()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        }
    }

    val attemptClose: () -> Unit = {
        if (session.dirty) session = session.copy(discardPrompt = true) else onClose()
    }
    BackHandler(enabled = true) {
        if (session.deleting || session.saving) Unit else attemptClose()
    }

    val doSave: () -> Unit = save@{
        val key = draft.calendarKey
        if (key.isNullOrBlank()) {
            session = EditorRules.afterSaveFailure(session, "Add a calendar collection first.", false)
            return@save
        }
        val (next, errors) = EditorRules.startSave(session)
        session = next
        if (errors.hasErrors) return@save
        val request = EditorRules.buildWriteFields(session.draft, zone).toWriteRequest()
        scope.launch {
            when (val outcome = onSave(key, session.draft.existingUid, request, session.draft)) {
                WriteOutcome.Success -> {
                    session = EditorRules.afterSaveSuccess(session)
                    onSaved()
                }
                is WriteOutcome.Failed -> {
                    session = EditorRules.afterSaveFailure(session, outcome.message, outcome.offline)
                }
                WriteOutcome.AuthExpired -> onSessionExpired()
            }
        }
    }

    val titleText = when {
        draft.isEdit && draft.isTask -> "Edit reminder"
        draft.isEdit -> "Edit event"
        draft.isTask -> "New reminder"
        else -> "New event"
    }
    val is24 = android.text.format.DateFormat.is24HourFormat(LocalContext.current)

    Column(Modifier.fillMaxSize().background(c.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(PaperInk)
                .heightIn(min = CxDims.topBar)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CxIconButton(CxIcon.CLOSE, Copy.CLOSE_CD, attemptClose, tint = c.textMuted)
            Spacer(Modifier.width(8.dp))
            Text(
                titleText.uppercase(),
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = dev.calendarx.app.ui.theme.CxFonts.sans,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    lineHeight = 23.sp,
                    letterSpacing = (-0.025).em,
                ),
                color = PaperHi,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .width(if (session.saving) 92.dp else 68.dp)
                    .clip(CxCutSmall)
                    .background(if (session.saving) c.border else PaperLime)
                    .border(1.dp, PaperInk, CxCutSmall)
                    .clickable(
                        enabled = !session.saving,
                        role = Role.Button,
                        onClick = doSave,
                    )
                    .semantics { contentDescription = if (draft.isTask) "Save reminder" else "Save event" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (session.saving) "SAVING…" else Copy.SAVE.uppercase(),
                    style = CxType.xsSemi.copy(fontSize = 9.8.sp, letterSpacing = 0.08.em),
                    color = if (session.saving) c.textMuted else PaperInk,
                    maxLines = 1,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(PaperLime))

        val failure = session.failure
        if (failure != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .background(c.bannerBg)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Box(Modifier.width(3.dp).height(52.dp).background(c.dangerFill))
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(failure.title, style = CxType.smSemi, color = c.text)
                    if (failure.body.isNotBlank()) {
                        Text(failure.body, style = CxType.xs, color = c.textSubtle)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        ) {
            val blocked = EditorRules.saveBlockedReason(draft)
            if (blocked != null && draft.calendarKey.isNullOrBlank()) {
                Text(blocked, style = CxType.xs, color = c.dangerText, modifier = Modifier.padding(bottom = 8.dp))
            }
            CxField(
                value = draft.title,
                onValueChange = { value -> update { it.copy(title = value) } },
                label = "Title",
                placeholder = "Add title",
                error = session.titleError,
            )
            Spacer(Modifier.height(4.dp))

            if (draft.isTask) {
                SwitchRow(
                    label = Copy.NO_DUE_DATE_SWITCH,
                    checked = draft.date == null,
                    onToggle = { update { it.copy(date = if (draft.date == null) today else null) } },
                )
            } else {
                SwitchRow(
                    label = Copy.ALL_DAY,
                    checked = draft.allDay,
                    onToggle = { update { it.copy(allDay = !it.allDay) } },
                )
            }
            if (draft.isTask && draft.date != null) {
                SwitchRow(
                    label = Copy.ALL_DAY,
                    checked = draft.allDay,
                    onToggle = { update { it.copy(allDay = !it.allDay) } },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1.35f)) {
                    PickerField(
                        label = if (draft.isTask) "Due date" else "Date",
                        value = if (draft.isTask && draft.date == null) Copy.NO_DUE_DATE else EditorRules.dateLabel(draft.date),
                        icon = CxIcon.CALENDAR,
                        onClick = { showDatePicker = true },
                        error = session.dateError,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!draft.allDay && (!draft.isTask || draft.date != null)) {
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        PickerField(
                            label = if (draft.isTask) "Due time" else "Start time",
                            value = EditorRules.formatTime(draft.time),
                            icon = CxIcon.CLOCK,
                            onClick = { showTimePicker = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            if (draft.isTask && draft.date == null) {
                Text(
                    Copy.EDITOR_UNDATED_HINT,
                    style = CxType.xs,
                    color = c.textMuted,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Spacer(Modifier.height(4.dp))

            if (!draft.allDay && !draft.isTask) {
                Box {
                    InlineRow(
                        label = "Duration",
                        value = EditorRules.durationSummary(draft.time, draft.durationMinutes, false),
                        onClick = { showDuration = true },
                    )
                    DropdownMenu(
                        expanded = showDuration,
                        onDismissRequest = { showDuration = false },
                        containerColor = c.surfaceRaised,
                    ) {
                        EditorRules.DURATION_OPTIONS.forEach { minutes ->
                            DropdownMenuItem(
                                text = { Text(EditorRules.durationLabel(minutes, false), style = CxType.md, color = c.text) },
                                onClick = {
                                    showDuration = false
                                    update { it.copy(durationMinutes = minutes) }
                                },
                            )
                        }
                    }
                }
            }

            if (draft.isTask) {
                SwitchRow(
                    label = "Completed",
                    checked = draft.completed,
                    onToggle = { update { it.copy(completed = !it.completed) } },
                )
            }

            if (draft.isEdit || collections.size > 1) {
                val calName = draft.calendarKey?.let { key ->
                    collections.firstOrNull { it.key == key }?.displayName ?: key
                } ?: Copy.NO_CALENDARS
                Box {
                    InlineRow(
                        label = "Calendar",
                        value = calName,
                        showChevron = !draft.isEdit && collections.size > 1,
                        onClick = { if (!draft.isEdit && collections.size > 1) showCalendar = true },
                    )
                    DropdownMenu(
                        expanded = showCalendar,
                        onDismissRequest = { showCalendar = false },
                        containerColor = c.surfaceRaised,
                    ) {
                        collections.forEach { collection ->
                            DropdownMenuItem(
                                text = { Text(collection.displayName, style = CxType.md, color = c.text) },
                                onClick = {
                                    showCalendar = false
                                    update { it.copy(calendarKey = collection.key) }
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            CxField(
                value = draft.location,
                onValueChange = { value -> update { it.copy(location = value) } },
                label = Copy.LOCATION,
                placeholder = "Room, link, or address",
            )

            if (!draft.isTask) {
                Spacer(Modifier.height(8.dp))
                Text(Copy.GEOFENCE, style = CxType.overline, color = c.textMuted)
                val geo = draft.geo
                if (geo == null) {
                    Spacer(Modifier.height(4.dp))
                    CxPrimaryButton(
                        if (geoBusy) "Locating…" else "Use current location",
                        { useCurrentLocation() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Creates a geofence here for arrival/departure reminders on this phone. For an address search, edit on the web.",
                        style = CxType.xs,
                        color = c.textMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else {
                    val placeLabel = geo.title?.takeIf { it.isNotBlank() }
                        ?: geo.address?.takeIf { it.isNotBlank() }
                        ?: "Saved place"
                    Text(placeLabel, style = CxType.mdSemi, color = c.text)
                    Text(
                        "%.4f, %.4f · %d m radius".format(geo.lat, geo.lon, (geo.radius ?: 150.0).toInt()),
                        style = CxType.xs,
                        color = c.textMuted,
                    )
                    Spacer(Modifier.height(6.dp))
                    val nearest = geofenceRadii.indices
                        .minByOrNull { kotlin.math.abs(geofenceRadii[it] - (geo.radius ?: 150.0)) } ?: 1
                    CxSegmented(
                        options = geofenceRadii.map { "${it.toInt()} m" },
                        selectedIndex = nearest,
                        onSelect = { index ->
                            update { it.copy(geo = it.geo?.copy(radius = geofenceRadii[index])) }
                        },
                    )
                    SwitchRow("Remind on arrival", draft.arrive) { update { it.copy(arrive = !it.arrive) } }
                    SwitchRow("Remind on departure", draft.depart) { update { it.copy(depart = !it.depart) } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !geoBusy, role = Role.Button, onClick = useCurrentLocation)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                if (geoBusy) "Locating…" else "Update to current location",
                                style = CxType.smSemi,
                                color = c.accent,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) {
                                    geoNotice = null
                                    update { it.copy(geo = null, arrive = false, depart = false) }
                                }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Text("Remove geofence", style = CxType.smSemi, color = c.dangerText)
                        }
                    }
                }
                val geoError = session.geoError
                if (geoError != null) {
                    Text(
                        geoError,
                        style = CxType.xs,
                        color = c.dangerText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                val notice = geoNotice
                if (notice != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            notice,
                            style = CxType.xs,
                            color = c.textMuted,
                            modifier = Modifier.weight(1f).padding(top = 4.dp),
                        )
                        if (geo != null && !GeofencePermissions.hasBackgroundLocation(ctx)) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button) { GeofencePermissions.openAppSettings(ctx) }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Settings", style = CxType.smSemi, color = c.accent)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            if (!draft.isTask) {
                CxField(
                    value = draft.attendeesText,
                    onValueChange = { value -> update { it.copy(attendeesText = value) } },
                    label = Copy.ATTENDEES,
                    placeholder = "alice@example.com, bob@…",
                )
                Spacer(Modifier.height(8.dp))
            }

            Box {
                InlineRow(
                    label = Copy.REPEATS,
                    value = draft.freq.label,
                    onClick = { showRepeats = true },
                )
                DropdownMenu(
                    expanded = showRepeats,
                    onDismissRequest = { showRepeats = false },
                    containerColor = c.surfaceRaised,
                ) {
                    RecurChoice.entries.forEach { choice ->
                        DropdownMenuItem(
                            text = { Text(choice.label, style = CxType.md, color = c.text) },
                            onClick = {
                                showRepeats = false
                                update {
                                    it.copy(
                                        freq = choice,
                                        byday = if (choice == RecurChoice.WEEKLY) it.byday else emptySet(),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            if (draft.freq != RecurChoice.NONE) {
                IntervalRow(
                    interval = draft.interval,
                    unitLabel = draft.freq.unitLabel(draft.interval),
                    onMinus = { update { it.copy(interval = (it.interval - 1).coerceIn(1, 99)) } },
                    onPlus = { update { it.copy(interval = (it.interval + 1).coerceIn(1, 99)) } },
                )
                if (draft.freq == RecurChoice.WEEKLY) {
                    WeekdayToggles(
                        selected = draft.byday,
                        onToggle = { day -> update { it.copy(byday = EditorRules.toggleByday(it.byday, day)) } },
                    )
                }
            }

            if (draft.canChooseScope) {
                Spacer(Modifier.height(8.dp))
                Text("Apply changes to", style = CxType.overline, color = c.textMuted)
                Spacer(Modifier.height(6.dp))
                CxSegmented(
                    options = listOf("All events", "Only this event"),
                    selectedIndex = if (draft.scopeThis) 1 else 0,
                    onSelect = { index -> update { it.copy(scopeThis = index == 1) } },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "“Only this event” changes this occurrence; the rest of the series stays as it is.",
                    style = CxType.xs,
                    color = c.textMuted,
                )
            }

            if (!draft.isTask && !draft.allDay) {
                val labels = draft.alarms.sorted().map { EditorRules.alarmLabelFor(it) }
                InlineRow(
                    label = Copy.NOTIFICATIONS,
                    value = if (labels.isEmpty()) "Off" else labels.joinToString(", "),
                    onClick = { showNotifications = true },
                )
            }

            Spacer(Modifier.height(4.dp))
            CxField(
                value = draft.description,
                onValueChange = { value -> update { it.copy(description = value) } },
                label = "Notes",
                placeholder = "Optional description",
                singleLine = false,
                minHeightDp = 88,
            )

            if (draft.isEdit) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !session.deleting, role = Role.Button) {
                            session = session.copy(deleteTarget = true, deleteError = null)
                        }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CxIconView(CxIcon.TRASH, tint = c.dangerText, size = 20.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (draft.isTask) "Delete reminder" else "Delete event",
                        style = CxType.mdSemi,
                        color = c.dangerText,
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        CxDatePicker(
            initial = draft.date,
            onDismiss = { showDatePicker = false },
            onPick = { picked ->
                showDatePicker = false
                update { it.copy(date = picked) }
            },
        )
    }
    if (showTimePicker) {
        CxTimePicker(
            initial = draft.time,
            is24 = is24,
            onDismiss = { showTimePicker = false },
            onPick = { picked ->
                showTimePicker = false
                update { it.copy(time = picked) }
            },
        )
    }
    if (showNotifications) {
        NotificationsSheet(
            selected = draft.alarms,
            onDismiss = { showNotifications = false },
            onDone = { picked ->
                showNotifications = false
                update { it.copy(alarms = picked) }
            },
        )
    }

    if (session.discardPrompt) {
        AlertDialog(
            onDismissRequest = { session = session.copy(discardPrompt = false) },
            containerColor = c.surfaceRaised,
            shape = CxCut,
            title = { Text("Discard changes?", style = CxType.lgSemi, color = c.text) },
            text = { Text("Your edits to this item will be lost.", style = CxType.sm, color = c.textMuted) },
            confirmButton = {
                TextButton(onClick = {
                    session = session.copy(discardPrompt = false)
                    onClose()
                }) { Text("Discard", color = c.dangerText) }
            },
            dismissButton = {
                TextButton(onClick = { session = session.copy(discardPrompt = false) }) {
                    Text("Keep editing", color = c.accent)
                }
            },
        )
    }

    if (session.deleteTarget) {
        val displayTitle = draft.title.trim().ifBlank {
            if (draft.isTask) Copy.UNTITLED_TASK else Copy.UNTITLED_EVENT
        }
        AlertDialog(
            onDismissRequest = {
                if (!session.deleting) session = session.copy(deleteTarget = false)
            },
            containerColor = c.surfaceRaised,
            shape = CxCut,
            title = {
                Text(
                    if (draft.isTask) Copy.DELETE_TASK_TITLE else Copy.DELETE_EVENT_TITLE,
                    style = CxType.lgSemi,
                    color = c.text,
                )
            },
            text = {
                Column {
                    Text(
                        "Delete “$displayTitle”? This removes it from the calendar and the reminder list.",
                        style = CxType.sm,
                        color = c.textMuted,
                    )
                    val deleteError = session.deleteError
                    if (deleteError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(deleteError, style = CxType.xs, color = c.dangerText)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !session.deleting,
                    onClick = {
                        val key = draft.calendarKey
                        val uid = draft.existingUid
                        if (key == null || uid == null) {
                            session = session.copy(deleteTarget = false)
                            return@TextButton
                        }
                        session = session.copy(deleting = true, deleteError = null)
                        scope.launch {
                            when (val outcome = onDelete(key, uid, draft)) {
                                WriteOutcome.Success -> {
                                    session = session.copy(deleting = false, deleteTarget = false)
                                    onSaved()
                                }
                                is WriteOutcome.Failed -> {
                                    session = EditorRules.afterDeleteFailure(session, outcome.message)
                                }
                                WriteOutcome.AuthExpired -> onSessionExpired()
                            }
                        }
                    },
                ) {
                    Text(
                        if (session.deleting) "Deleting…" else "Delete",
                        color = if (session.deleting) c.textFaint else c.dangerText,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !session.deleting,
                    onClick = { session = session.copy(deleteTarget = false) },
                ) { Text(Copy.CANCEL, color = c.textMuted) }
            },
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(),
            style = CxType.xsSemi.copy(fontSize = 9.5.sp, letterSpacing = 0.07.em),
            color = c.text,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (checked) "ON" else "OFF",
            style = CxType.xsSemi.copy(fontSize = 9.sp, letterSpacing = 0.06.em),
            color = c.textMuted,
            modifier = Modifier.padding(end = 7.dp),
        )
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(24.dp)
                .clip(CxCutSmall)
                .background(if (checked) PaperLime else c.surfaceRaised)
                .border(1.5.dp, if (checked) PaperInk else c.inkLine, CxCutSmall)
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(16.dp).background(if (checked) PaperInk else c.text))
        }
    }
}

@Composable
private fun PickerField(
    label: String,
    value: String,
    icon: CxIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    val c = LocalCxColors.current
    Column(modifier) {
        Text(label, style = CxType.xsMedium, color = c.textMuted)
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, if (error != null) c.dangerFill else c.inputBorder, RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value.ifBlank { "—" },
                style = CxType.md,
                color = c.text,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            CxIconView(icon, tint = c.textMuted, size = 20.dp)
        }
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CxIconView(CxIcon.ALERT, tint = c.dangerText, size = 14.dp)
                Spacer(Modifier.width(4.dp))
                Text(error, style = CxType.xs, color = c.dangerText)
            }
        }
    }
}

@Composable
private fun InlineRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    showChevron: Boolean = true,
) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = showChevron, role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = CxType.md, color = c.text)
        Spacer(Modifier.weight(1f))
        Text(
            value,
            style = CxType.sm,
            color = c.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            CxIconView(CxIcon.CHEVRON_DOWN, tint = c.textMuted, size = 16.dp)
        }
    }
}

@Composable
private fun IntervalRow(
    interval: Int,
    unitLabel: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Every", style = CxType.md, color = c.text)
        Spacer(Modifier.weight(1f))
        StepButton("−", onMinus)
        Text(
            interval.toString(),
            style = CxType.mdSemi,
            color = c.text,
            modifier = Modifier.width(48.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        StepButton("+", onPlus)
        Spacer(Modifier.width(8.dp))
        Text(unitLabel, style = CxType.sm, color = c.textMuted)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    val c = LocalCxColors.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(c.surfaceHover)
                .border(1.dp, c.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = CxType.mdSemi, color = c.text)
        }
    }
}

@Composable
private fun WeekdayToggles(selected: Set<String>, onToggle: (String) -> Unit) {
    val c = LocalCxColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        EditorRules.WEEKDAYS.forEach { day ->
            val on = day in selected
            val full = when (day) {
                "MO" -> "Monday"; "TU" -> "Tuesday"; "WE" -> "Wednesday"
                "TH" -> "Thursday"; "FR" -> "Friday"; "SA" -> "Saturday"
                else -> "Sunday"
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(day) })
                    .semantics { contentDescription = full },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (on) c.accentFill else Color.Transparent)
                        .then(if (on) Modifier else Modifier.border(1.dp, c.borderHover, CircleShape)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        day.take(1) + day.drop(1).lowercase(),
                        style = CxType.xs.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                        color = if (on) c.onAccent else c.textMuted,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsSheet(
    selected: Set<Int>,
    onDismiss: () -> Unit,
    onDone: (Set<Int>) -> Unit,
) {
    val c = LocalCxColors.current
    var picked by remember(selected) { mutableStateOf(selected) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surfaceRaised,
        contentColor = c.text,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        scrimColor = c.overlay,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text("Notifications", style = CxType.lgSemi, color = c.text)
            Text("When should CalendarX notify you?", style = CxType.xs, color = c.textMuted)
            Spacer(Modifier.height(8.dp))
            EditorRules.ALARM_PRESETS.forEach { preset ->
                val on = preset.minutes in picked
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (on) c.accentSoft else Color.Transparent)
                        .toggleable(
                            value = on,
                            role = Role.Checkbox,
                            onValueChange = {
                                picked = if (on) picked - preset.minutes else picked + preset.minutes
                            },
                        )
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(preset.label, style = CxType.md, color = c.text, modifier = Modifier.weight(1f))
                    if (on) CxIconView(CxIcon.CHECK, tint = c.accent, size = 18.dp)
                }
            }
            Spacer(Modifier.height(8.dp))
            CxPrimaryButton("Done", { onDone(picked) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CxTimePicker(
    initial: LocalTime,
    is24: Boolean,
    onDismiss: () -> Unit,
    onPick: (LocalTime) -> Unit,
) {
    val c = LocalCxColors.current
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = is24,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        title = { Text("Select time", style = CxType.lgSemi, color = c.text) },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) {
                Text("OK", color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(Copy.CANCEL, color = c.textMuted) }
        },
    )
}