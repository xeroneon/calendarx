package dev.calendarx.app.ui.screens

import android.Manifest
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.calendarx.app.BuildConfig
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.data.api.ConnectionDto
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.SyncLabels
import dev.calendarx.app.geofence.GeofencePermissions
import dev.calendarx.app.push.ReminderActionKind
import dev.calendarx.app.push.ReminderStatus
import dev.calendarx.app.push.copy
import dev.calendarx.app.ui.components.CxCheckbox
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconView
import dev.calendarx.app.ui.components.CxSegmented
import dev.calendarx.app.ui.components.CxTextAction
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxCutTop
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.PaperLime
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.LocalCxColors
import dev.calendarx.app.ui.theme.ThemeMode
import kotlinx.coroutines.launch
import android.os.Build
import java.time.ZoneId

@Composable
fun SettingsScreen(
    origin: String,
    email: String,
    deviceLabel: String,
    themeMode: ThemeMode,
    dynamicAccent: Boolean,
    snapshot: CachedSnapshot?,
    now: Long,
    zone: ZoneId,
    api: ApiClient,
    token: String,
    pushStatus: ReminderStatus,
    pushEnabled: Boolean,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamicAccent: (Boolean) -> Unit,
    onEditConnection: () -> Unit,
    onSignOut: suspend () -> Unit,
    onChangeServer: suspend () -> Unit,
    onSessionExpired: (String) -> Unit,
    onPushEnable: () -> Unit,
    onPushDisable: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenDistributorSettings: () -> Unit,
) {
    val c = LocalCxColors.current
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var permTick by remember { mutableStateOf(0) }
    var connections by remember { mutableStateOf<List<ConnectionDto>?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmChangeServer by remember { mutableStateOf(false) }
    var signingOut by remember { mutableStateOf(false) }
    var changingServer by remember { mutableStateOf(false) }

    LaunchedEffect(origin, token) {
        if (token.isNotBlank()) {
            when (val result = api.listConnections(origin, token)) {
                is ApiResult.Ok -> connections = result.value
                is ApiResult.Err -> {
                    if (result.httpStatus == 401 || result.code == "auth_required") {
                        onSessionExpired(Copy.SESSION_EXPIRED)
                    } else {
                        connections = emptyList()
                    }
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permTick++ }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val fineLocationGranted = remember(permTick) { GeofencePermissions.hasFineLocation(ctx) }
    val backgroundLocationGranted = remember(permTick) { GeofencePermissions.hasBackgroundLocation(ctx) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surface),
    ) {
        CxTopBar(
            title = Copy.SETTINGS_TITLE,
            navigationIcon = CxIcon.ARROW_LEFT,
            navigationDescription = Copy.BACK,
            onNavigation = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            SectionTitle(Copy.ACCOUNT)
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(email.ifBlank { "Signed in" }, style = CxType.mdMedium, color = c.text)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Signed in · $deviceLabel",
                            style = CxType.xs,
                            color = c.textMuted,
                        )
                    }
                }
                CxDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        Copy.SIGN_OUT_ROW,
                        style = CxType.md,
                        color = c.dangerText,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { confirmSignOut = true }
                            .semantics { contentDescription = Copy.SIGN_OUT_ROW }
                            .padding(vertical = 12.dp),
                    )
                }
            }

            SectionTitle(Copy.CONNECTION)
            SettingsCard {
                val connection = connections?.firstOrNull()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                connection?.name ?: Copy.HOME_CALENDAR,
                                style = CxType.mdMedium,
                                color = c.text,
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(c.accentSoft)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(Copy.ACTIVE, style = CxType.xsSemi, color = c.accentOnSoft)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            connection?.principalUrl ?: origin,
                            style = CxType.mono,
                            color = c.textMuted,
                            maxLines = 1,
                        )
                    }
                    CxTextAction(Copy.EDIT, onEditConnection)
                }
                CxDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(Copy.SERVER, style = CxType.mdMedium, color = c.text)
                        Text(origin, style = CxType.mono.copy(fontSize = 11.5.sp, lineHeight = 16.sp), color = c.textMuted, maxLines = 1)
                    }
                    CxTextAction(Copy.CHANGE, { confirmChangeServer = true })
                }
            }

            SectionTitle("Appearance")
            SettingsCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 10.dp),
                ) {
                    Text("Theme", style = CxType.mdMedium, color = c.text)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "System follows your device. Paper is the warm light theme; Carbon is the dark carbon-paper theme with the same lime signal.",
                        style = CxType.xs.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                        color = c.textMuted,
                    )
                    Spacer(Modifier.height(8.dp))
                    CxSegmented(
                        options = listOf("System", "Paper", "Carbon"),
                        selectedIndex = when (themeMode) {
                            ThemeMode.SYSTEM -> 0
                            ThemeMode.LIGHT -> 1
                            ThemeMode.DARK -> 2
                        },
                        onSelect = { index ->
                            onThemeMode(
                                when (index) {
                                    0 -> ThemeMode.SYSTEM
                                    1 -> ThemeMode.LIGHT
                                    else -> ThemeMode.DARK
                                },
                            )
                        },
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Material You accent", style = CxType.mdMedium, color = c.text)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Use your wallpaper colour for the signal accent. Paper, ink, type and layout stay Paper Signal.",
                                    style = CxType.xs.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                    color = c.textMuted,
                                )
                            }
                            CxCheckbox(
                                checked = dynamicAccent,
                                onToggle = { onDynamicAccent(!dynamicAccent) },
                                contentDescription = "Material You accent",
                            )
                        }
                    }
                }
            }

            SectionTitle(Copy.NOTIFICATIONS)
            val notificationRow = pushStatus.copy(pushEnabled)
            SettingsCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(Copy.PUSH_NOTIFICATIONS, style = CxType.mdMedium, color = c.text)
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(CxCutSmall)
                                .background(if (notificationRow.success) PaperLime else c.surfaceHover)
                                .border(1.dp, if (notificationRow.success) PaperInk else c.borderStrong, CxCutSmall)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .semantics { stateDescription = notificationRow.badge },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (notificationRow.success) {
                                CxIconView(CxIcon.CHECK, size = 13.dp, tint = PaperInk)
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                notificationRow.badge.uppercase(),
                                style = CxType.xsSemi.copy(fontSize = 8.8.sp),
                                color = if (notificationRow.success) PaperInk else c.text,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(notificationRow.sub, style = CxType.xs.copy(fontSize = 11.5.sp, lineHeight = 16.sp), color = c.textMuted)
                    if (notificationRow.actions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            notificationRow.actions.forEach { action ->
                                val onClick = when (action.kind) {
                                    ReminderActionKind.TURN_ON -> onPushEnable
                                    ReminderActionKind.TURN_OFF -> onPushDisable
                                    ReminderActionKind.OPEN_NOTIFICATION_SETTINGS -> onOpenNotificationSettings
                                    ReminderActionKind.OPEN_DISTRIBUTOR_SETTINGS -> onOpenDistributorSettings
                                }
                                CxTextAction(action.label, onClick)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            SettingsCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Location reminders", style = CxType.mdMedium, color = c.text)
                        Spacer(Modifier.width(8.dp))
                        val locationBadge = when {
                            !fineLocationGranted -> "Permission needed"
                            !backgroundLocationGranted -> "Background off"
                            else -> "On"
                        }
                        val locationOk = fineLocationGranted && backgroundLocationGranted
                        Row(
                            modifier = Modifier
                                .clip(CxCutSmall)
                                .background(if (locationOk) PaperLime else c.surfaceHover)
                                .border(1.dp, if (locationOk) PaperInk else c.borderStrong, CxCutSmall)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .semantics { stateDescription = locationBadge },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (locationOk) {
                                CxIconView(CxIcon.CHECK, size = 13.dp, tint = PaperInk)
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                locationBadge.uppercase(),
                                style = CxType.xsSemi.copy(fontSize = 8.8.sp),
                                color = if (locationOk) PaperInk else c.text,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Arrive/departure geofence alerts use this phone's location and work without Google Play Services.",
                        style = CxType.xs.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                        color = c.textMuted,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (!fineLocationGranted) {
                            CxTextAction("Allow location", {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            })
                        } else if (!backgroundLocationGranted) {
                            CxTextAction("Allow all the time", { GeofencePermissions.openAppSettings(ctx) })
                        }
                        if (fineLocationGranted) {
                            CxTextAction(Copy.SETTINGS, { GeofencePermissions.openAppSettings(ctx) })
                        }
                    }
                }
            }

            SectionTitle(Copy.ABOUT)
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(Copy.APP_NAME, style = CxType.mdMedium, color = c.text)
                        Spacer(Modifier.height(2.dp))
                        val sync = SyncLabels.label(snapshot?.lastSyncedAt, now, zone)
                        Text(
                            "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · $sync",
                            style = CxType.xs,
                            color = c.textMuted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { if (!signingOut) confirmSignOut = false },
            containerColor = c.surfaceRaised,
            titleContentColor = c.text,
            textContentColor = c.textMuted,
            title = { Text(Copy.SIGN_OUT_TITLE, style = CxType.lgSemi, color = c.text) },
            text = { Text(Copy.SIGN_OUT_BODY, style = CxType.sm, color = c.textMuted) },
            confirmButton = {
                CxDangerButton(
                    label = if (signingOut) Copy.SIGNING_OUT else Copy.SIGN_OUT,
                    enabled = !signingOut,
                    onClick = {
                        signingOut = true
                        scope.launch {
                            onSignOut()
                            signingOut = false
                            confirmSignOut = false
                        }
                    },
                )
            },
            dismissButton = {
                CxTextAction(Copy.CANCEL, { confirmSignOut = false }, enabled = !signingOut, color = c.text)
            },
        )
    }
    if (confirmChangeServer) {
        AlertDialog(
            onDismissRequest = { if (!changingServer) confirmChangeServer = false },
            containerColor = c.surfaceRaised,
            title = { Text(Copy.CHANGE_SERVER_TITLE, style = CxType.lgSemi, color = c.text) },
            text = { Text(Copy.CHANGE_SERVER_BODY, style = CxType.sm, color = c.textMuted) },
            confirmButton = {
                CxDangerButton(
                    label = if (changingServer) Copy.SIGNING_OUT else Copy.CHANGE,
                    enabled = !changingServer,
                    onClick = {
                        changingServer = true
                        scope.launch {
                            onChangeServer()
                            changingServer = false
                            confirmChangeServer = false
                        }
                    },
                )
            },
            dismissButton = {
                CxTextAction(Copy.CANCEL, { confirmChangeServer = false }, enabled = !changingServer, color = c.text)
            },
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    val c = LocalCxColors.current
    Text(
        title.uppercase(),
        style = CxType.overline,
        color = c.text,
        modifier = Modifier
            .padding(top = 18.dp, bottom = 6.dp)
            .semantics { heading() },
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val c = LocalCxColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CxCutTop)
            .background(c.surfaceRaised)
            .border(1.5.dp, c.inkLine, CxCutTop)
            .padding(horizontal = 16.dp),
    ) {
        content()
    }
}

@Composable
private fun CxDangerButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalCxColors.current
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CxCutSmall)
            .background(if (enabled) c.dangerFill else c.surfaceActive)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label.uppercase(), style = CxType.button, color = if (enabled) c.textInverse else c.textMuted, textAlign = TextAlign.Center)
    }
}