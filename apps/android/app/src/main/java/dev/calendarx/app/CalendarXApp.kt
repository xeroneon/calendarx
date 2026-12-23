package dev.calendarx.app

import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import dev.calendarx.app.push.NotificationChannels
import dev.calendarx.app.push.PushDeepLinks
import dev.calendarx.app.push.PushIntents
import dev.calendarx.app.push.PushRegistrar
import dev.calendarx.app.push.PushRules
import dev.calendarx.app.push.PushTapResolution
import dev.calendarx.app.push.findActivity
import dev.calendarx.app.ui.theme.CxType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.calendarx.app.auth.AppPrefs
import dev.calendarx.app.auth.TokenStore
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.data.api.CalTimeDto
import dev.calendarx.app.data.api.ItemWriteRequest
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.data.api.taskCompletionRequest
import dev.calendarx.app.domain.toWriteOutcome
import dev.calendarx.app.data.cache.CalendarCacheDatabase
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.data.cache.SnapshotRepository
import dev.calendarx.app.data.cache.SnapshotSync
import dev.calendarx.app.data.cache.SyncOutcome
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.EditorTarget
import dev.calendarx.app.domain.WriteOutcome
import dev.calendarx.app.ui.AppScreen
import dev.calendarx.app.ui.AppState
import dev.calendarx.app.ui.ItemDetailTarget
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxDetailSheet
import dev.calendarx.app.ui.components.CxNoticeBar
import dev.calendarx.app.ui.components.CxTextAction
import dev.calendarx.app.ui.screens.AgendaScreen
import dev.calendarx.app.ui.screens.ConnectionScreen
import dev.calendarx.app.ui.screens.DayScreen
import dev.calendarx.app.ui.screens.EditorScreen
import dev.calendarx.app.ui.screens.LoginScreen
import dev.calendarx.app.ui.screens.MonthScreen
import dev.calendarx.app.ui.screens.OriginScreen
import dev.calendarx.app.ui.screens.SearchScreen
import dev.calendarx.app.ui.screens.SettingsScreen
import dev.calendarx.app.ui.screens.TasksScreen
import dev.calendarx.app.ui.screens.WeekScreen
import dev.calendarx.app.ui.components.CxDivider
import dev.calendarx.app.ui.theme.CalendarXTheme
import dev.calendarx.app.ui.theme.LocalCxColors
import dev.calendarx.app.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single-Activity Compose root: origin → login → connection (first run) → four tabs,
 * pushed Day / Search / Settings, transient item detail sheet, and the Room snapshot sync.
 */
@Composable
fun CalendarXApp(
    api: ApiClient,
    prefs: AppPrefs,
    tokenStore: TokenStore,
    cacheDb: CalendarCacheDatabase,
    zone: ZoneId = ZoneId.systemDefault(),
    pendingEventKey: String? = null,
    onPendingEventKeyConsumed: () -> Unit = {},
    pushTick: Int = 0,
) {
    val today0 = remember { LocalDate.now(zone) }
    val state = remember {
        AppState(AppState.initialScreen(prefs.origin(), tokenStore.readToken(), today0), today0)
    }
    val repository = remember(cacheDb) { SnapshotRepository(cacheDb) }
    val engine = remember(api, repository) { SnapshotSync(api, repository) }
    val scope = rememberCoroutineScope()
    val syncGate = remember { AtomicBoolean(false) }
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var themeMode by remember { mutableStateOf(ThemeMode.fromPref(prefs.themeMode())) }
    var origin by remember { mutableStateOf(prefs.origin().orEmpty()) }
    var token by remember { mutableStateOf(tokenStore.readToken().orEmpty()) }
    var snapshot by remember { mutableStateOf<CachedSnapshot?>(null) }
    var syncUi by remember { mutableStateOf(SyncUi()) }
    var loginNotice by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var cacheLoaded by remember { mutableStateOf(false) }
    var lastSyncToken by remember { mutableStateOf<String?>(null) }
    var lastSyncedMonth by remember { mutableStateOf<YearMonth?>(null) }
    var syncNonce by remember { mutableStateOf(0) }
    var lastSyncNonce by remember { mutableStateOf(-1) }
    var lastAnchor by remember { mutableStateOf(today0) }
    var writeBanner by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var deletingDetailUid by remember { mutableStateOf<String?>(null) }
    var pushRefresh by remember { mutableStateOf(0) }
    var pushUi by remember { mutableStateOf(PushRegistrar.readState(context)) }
    var tapRefreshKey by remember { mutableStateOf<String?>(null) }
    var tapBaseline by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(pushRefresh, pushTick) {
        pushUi = PushRegistrar.readState(context)
    }
    DisposableEffect(Unit) {
        val unsubscribe = PushRegistrar.addListener {
            mainHandler.post { pushRefresh += 1 }
        }
        onDispose { unsubscribe() }
    }

    val today = remember(nowMillis) { Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate() }
    val deviceLabel = remember {
        val model = runCatching { Build.MODEL }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Android"
        "Android · $model"
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(30_000)
        }
    }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(3200)
            notice = null
        }
    }

    val activeAnchor: LocalDate? = when (val s = state.screen) {
        is AppScreen.Tabs -> s.anchor
        is AppScreen.Day -> s.date
        else -> null
    }
    LaunchedEffect(activeAnchor) {
        if (activeAnchor != null) lastAnchor = activeAnchor
    }
    val syncAnchor: LocalDate = activeAnchor ?: lastAnchor ?: today

    val performSync: suspend (LocalDate) -> Unit = { anchor ->
        if (origin.isNotBlank() && token.isNotBlank() && syncGate.compareAndSet(false, true)) {
            try {
                syncUi = syncUi.copy(syncing = true)
                when (val outcome = engine.sync(origin, token, zone, anchor, System.currentTimeMillis())) {
                    SyncOutcome.Ok -> {
                        val fresh = repository.read()
                        if (fresh != null) snapshot = fresh
                        syncUi = SyncUi(
                            initialLoad = false,
                            syncing = false,
                            succeeded = true,
                            error = null,
                            lastSyncedAt = fresh?.lastSyncedAt ?: System.currentTimeMillis(),
                        )
                    }
                    SyncOutcome.AuthExpired -> {
                        tokenStore.clear()
                        token = ""
                        snapshot = null
                        syncUi = SyncUi()
                        lastSyncToken = null
                        lastSyncedMonth = null
                        loginNotice = Copy.SESSION_EXPIRED
                        state.returnToLogin()
                    }
                    is SyncOutcome.Failed -> {
                        val cached = repository.read() ?: snapshot
                        snapshot = cached
                        syncUi = syncUi.copy(
                            initialLoad = false,
                            syncing = false,
                            error = outcome.error,
                            lastSyncedAt = cached?.lastSyncedAt,
                        )
                    }
                }
            } finally {
                syncGate.set(false)
            }
        }
    }

    // Cold start (cache first, then sync), anchor/month changes, login, and forced refreshes.
    LaunchedEffect(activeAnchor, token, origin, syncNonce) {
        if (!cacheLoaded && activeAnchor != null) {
            cacheLoaded = true
            val cached = repository.read()
            if (cached != null) {
                snapshot = cached
                syncUi = SyncUi(
                    initialLoad = false,
                    syncing = false,
                    succeeded = true,
                    error = null,
                    lastSyncedAt = cached.lastSyncedAt,
                )
            }
        }
        val anchor = activeAnchor
        if (anchor != null && token.isNotBlank() && origin.isNotBlank()) {
            val month = YearMonth.from(anchor)
            if (lastSyncToken != token || lastSyncedMonth != month || lastSyncNonce != syncNonce) {
                lastSyncToken = token
                lastSyncedMonth = month
                lastSyncNonce = syncNonce
                performSync(anchor)
            }
        }
    }

    val refreshNow: () -> Unit = {
        val anchor = activeAnchor ?: today
        if (token.isNotBlank() && origin.isNotBlank()) {
            scope.launch { performSync(anchor) }
        }
    }
    val latestRefresh by rememberUpdatedState(refreshNow)

    val reconcilePush: () -> Unit = {
        pushRefresh += 1
        if (token.isNotBlank() && origin.isNotBlank()) {
            PushRegistrar.onResume(context, origin, token)
        }
    }
    val latestReconcilePush by rememberUpdatedState(reconcilePush)
    var pushStartToken by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(token, origin) {
        if (token.isNotBlank() && origin.isNotBlank() && pushStartToken != token) {
            pushStartToken = token
            PushRegistrar.onAppStart(context, origin, token)
            pushRefresh += 1
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                latestRefresh()
                latestReconcilePush()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val sessionExpired: (String) -> Unit = { message ->
        tokenStore.clear()
        token = ""
        snapshot = null
        syncUi = SyncUi()
        lastSyncToken = null
        lastSyncedMonth = null
        loginNotice = message
        state.returnToLogin()
    }

    /**
     * Runs a write, then refreshes the affected collection's Room snapshot on success.
     * A failed write returns Failure without touching the cache (no optimistic mutation).
     */
    val executeWrite: suspend (calendarKey: String, call: suspend () -> ApiResult<*>) -> WriteOutcome =
        { calendarKey, call ->
            when (val result = call()) {
                is ApiResult.Ok -> {
                    val now = System.currentTimeMillis()
                    when (val outcome = engine.syncCollection(origin, token, zone, syncAnchor, calendarKey, now)) {
                        SyncOutcome.Ok -> {
                            val fresh = repository.read()
                            if (fresh != null) snapshot = fresh
                            syncUi = SyncUi(
                                initialLoad = false,
                                syncing = false,
                                succeeded = true,
                                error = null,
                                lastSyncedAt = fresh?.lastSyncedAt ?: now,
                            )
                            WriteOutcome.Success
                        }
                        SyncOutcome.AuthExpired -> {
                            sessionExpired(Copy.SESSION_EXPIRED)
                            WriteOutcome.AuthExpired
                        }
                        is SyncOutcome.Failed -> {
                            // The write landed; only the post-write re-read failed. Keep cache.
                            syncUi = syncUi.copy(
                                initialLoad = false,
                                syncing = false,
                                error = outcome.error,
                                lastSyncedAt = snapshot?.lastSyncedAt,
                            )
                            WriteOutcome.Success
                        }
                    }
                }
                is ApiResult.Err -> result.toWriteOutcome()
            }
        }

    val openNewEditor: (String, LocalDate?, Int?, Int?, String?) -> Unit =
        { kind, date, startMinute, durationMinutes, title ->
            val key = snapshot?.collections?.firstOrNull()?.key
            state.openEditor(
                EditorTarget(
                    kind = kind,
                    calendarKey = key,
                    date = date ?: today,
                    startMinute = startMinute,
                    durationMinutes = durationMinutes,
                    prefilledTitle = title,
                )
            )
        }

    val occurrenceIdFor: (String, String, LocalDate?) -> CalTimeDto? = { key, uid, date ->
        val list = snapshot?.occurrences?.get(key).orEmpty().filter { it.uid == uid }
        val match: OccurrenceDto? = if (date == null) {
            list.minByOrNull { it.startUtc }
        } else {
            list.firstOrNull { occ ->
                val day = if (occ.allDay) {
                    Agenda.parseLocalDate(occ.startLocal)
                } else {
                    runCatching {
                        Instant.parse(occ.startUtc).atZone(zone).toLocalDate()
                    }.getOrNull()
                }
                day == date
            }
        }
        match?.recurrenceId
    }

    lateinit var toggleTask: (String, String, Boolean) -> Unit
    toggleTask = { key, uid, complete ->
        val request = taskCompletionRequest(complete)
        scope.launch {
            val outcome = executeWrite(key) {
                api.updateItem(origin, token, key, uid, request)
            }
            if (outcome is WriteOutcome.Failed) {
                val message = if (outcome.offline) {
                    "Couldn't save — You're offline. The task is unchanged."
                } else {
                    "Couldn't save — ${outcome.message}. The task is unchanged."
                }
                writeBanner = message to {
                    writeBanner = null
                    toggleTask(key, uid, complete)
                }
            } else if (outcome is WriteOutcome.Success) {
                writeBanner = null
            }
        }
    }

    val signOutSuspend: suspend () -> Unit = {
        if (token.isNotBlank() && origin.isNotBlank()) {
            runCatching { PushRegistrar.unregisterForSession(context, origin, token) }
            runCatching { api.logout(origin, token) }
        }
        tokenStore.clear()
        token = ""
        snapshot = null
        syncUi = SyncUi()
        cacheLoaded = false
        lastSyncToken = null
        lastSyncedMonth = null
        repository.clear()
        prefs.clearEmail()
        loginNotice = null
        state.returnToLogin()
        pushRefresh += 1
    }
    val changeServerSuspend: suspend () -> Unit = {
        if (token.isNotBlank() && origin.isNotBlank()) {
            runCatching { PushRegistrar.unregisterForSession(context, origin, token) }
            runCatching { api.logout(origin, token) }
        }
        tokenStore.clear()
        token = ""
        snapshot = null
        syncUi = SyncUi()
        cacheLoaded = false
        lastSyncToken = null
        lastSyncedMonth = null
        repository.clear()
        state.switchServer()
        pushRefresh += 1
    }

    val askNotificationPermissionIfNeeded: () -> Unit = {
        val activity = context.findActivity()
        if (activity != null) {
            NotificationChannels.ensureChannel(activity)
            if (!NotificationChannels.hasNotificationPermission(activity)) {
                NotificationChannels.requestNotificationPermission(activity)
            }
        }
    }
    val pushEnable: () -> Unit = {
        askNotificationPermissionIfNeeded()
        PushRegistrar.enable(context)
        pushRefresh += 1
    }
    val pushDisable: () -> Unit = {
        PushRegistrar.disable(context)
        pushRefresh += 1
    }

    // Notification tap deep link: once signed in with a snapshot, resolve the event
    // key to its collection + nearest occurrence and open the detail sheet; if the
    // item is not in the snapshot, sync once and then show the gone notice.
    LaunchedEffect(pendingEventKey, token, origin, snapshot, syncUi.lastSyncedAt, syncUi.syncing, syncUi.error, state.screen) {
        val key = pendingEventKey ?: return@LaunchedEffect
        if (token.isBlank() || origin.isBlank()) return@LaunchedEffect
        val screen = state.screen
        if (screen is AppScreen.Origin || screen is AppScreen.Login) return@LaunchedEffect
        val snap = snapshot ?: return@LaunchedEffect
        when (val resolved = PushDeepLinks.resolve(snap, key, nowMillis, zone)) {
            is PushTapResolution.Found -> {
                val tab = if (resolved.kind == "task") Tab.TASKS else Tab.AGENDA
                state.openItem(tab, resolved.date, ItemDetailTarget(resolved.calendarKey, resolved.uid, resolved.date))
                tapRefreshKey = null
                tapBaseline = null
                onPendingEventKeyConsumed()
            }
            PushTapResolution.NeedData -> Unit
            PushTapResolution.Missing -> {
                if (tapRefreshKey != key) {
                    tapRefreshKey = key
                    tapBaseline = syncUi.lastSyncedAt
                    syncNonce += 1
                } else if (!syncUi.syncing && syncUi.error == null &&
                    syncUi.lastSyncedAt != null && syncUi.lastSyncedAt != tapBaseline
                ) {
                    notice = Copy.ITEM_GONE
                    tapRefreshKey = null
                    tapBaseline = null
                    onPendingEventKeyConsumed()
                }
            }
        }
    }

    val backNeeded = state.detail != null || when (val s = state.screen) {
        AppScreen.Origin -> false
        is AppScreen.Tabs -> s.tab != Tab.AGENDA
        else -> true
    }
    BackHandler(enabled = backNeeded) {
        val current = state.screen
        if (current is AppScreen.Connection && !current.fromSettings) {
            tokenStore.clear()
            token = ""
            snapshot = null
            syncUi = SyncUi()
            scope.launch { repository.clear() }
        }
        state.onBack()
    }

    LaunchedEffect(state.detail) {
        if (state.detail == null) deletingDetailUid = null
    }

    // Detail item disappeared from a refreshed snapshot: dismiss + grey notice.
    // A delete we just ran ourselves is not "gone" — the sheet closes on success.
    LaunchedEffect(state.detail, snapshot) {
        val detail = state.detail
        if (detail != null && detail.uid != deletingDetailUid &&
            snapshot != null && snapshot?.item(detail.calendarKey, detail.uid) == null && snapshot?.hasAnyRows == true
        ) {
            notice = Copy.ITEM_GONE
            state.closeDetail()
        }
    }

    CalendarXTheme(mode = themeMode) {
        val c = LocalCxColors.current
        val dark = dev.calendarx.app.ui.theme.LocalCxDark.current
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
        Box(Modifier.fillMaxSize()) {
            when (val screen = state.screen) {
                AppScreen.Origin -> OriginScreen(
                    initialOrigin = prefs.origin().orEmpty(),
                    api = api,
                    onConnected = { newOrigin, _ ->
                        val previous = prefs.origin()
                        prefs.saveOrigin(newOrigin)
                        origin = newOrigin
                        if (previous != newOrigin) {
                            prefs.clearEmail()
                            tokenStore.clear()
                            token = ""
                            snapshot = null
                            syncUi = SyncUi()
                            cacheLoaded = false
                            lastSyncToken = null
                            lastSyncedMonth = null
                            scope.launch { repository.clear() }
                        }
                        loginNotice = null
                        state.onOriginVerified()
                    },
                )
                AppScreen.Login -> LoginScreen(
                    origin = origin,
                    initialEmail = prefs.email().orEmpty(),
                    notice = loginNotice,
                    api = api,
                    deviceLabel = deviceLabel,
                    onSignedIn = { newToken, email, label ->
                        tokenStore.saveToken(newToken)
                        prefs.saveEmail(email)
                        prefs.saveDeviceLabel(label)
                        token = newToken
                        loginNotice = null
                        scope.launch {
                            val hasConnection = when (val result = api.listConnections(origin, newToken)) {
                                is ApiResult.Ok -> result.value.isNotEmpty()
                                is ApiResult.Err -> true
                            }
                            state.onLoggedIn(hasConnection, today)
                        }
                    },
                    onBack = {
                        loginNotice = null
                        state.onBack()
                    },
                )
                is AppScreen.Connection -> ConnectionScreen(
                    origin = origin,
                    token = token,
                    api = api,
                    fromSettings = screen.fromSettings,
                    onBack = {
                        if (!screen.fromSettings) {
                            tokenStore.clear()
                            token = ""
                            snapshot = null
                            syncUi = SyncUi()
                            cacheLoaded = false
                            lastSyncToken = null
                            lastSyncedMonth = null
                            scope.launch { repository.clear() }
                        }
                        state.onBack()
                    },
                    onSaved = {
                        syncNonce += 1
                        lastSyncToken = null
                        state.onConnectionSaved(today)
                    },
                    onSessionExpired = sessionExpired,
                )
                is AppScreen.Tabs -> when (screen.tab) {
                    Tab.AGENDA -> AgendaScreen(
                        snapshot = snapshot,
                        syncUi = syncUi,
                        zone = zone,
                        today = today,
                        now = nowMillis,
                        onRefresh = refreshNow,
                        onSettings = { state.openSettings() },
                        onSearch = { state.openSearch() },
                        onSelectTab = { state.selectTab(it) },
                        onOpenDay = { state.openDay(it) },
                        onOpenDetail = { key, uid, date -> state.openDetail(ItemDetailTarget(key, uid, date)) },
                        onCreate = { openNewEditor("event", today, null, null, null) },
                        onTaskToggle = toggleTask,
                    )
                    Tab.MONTH -> MonthScreen(
                        snapshot = snapshot,
                        syncUi = syncUi,
                        anchor = screen.anchor,
                        zone = zone,
                        today = today,
                        onAnchorChange = { state.setAnchor(it) },
                        onRefresh = refreshNow,
                        onSettings = { state.openSettings() },
                        onSearch = { state.openSearch() },
                        onSelectTab = { state.selectTab(it) },
                        onOpenDay = { state.openDay(it) },
                        onOpenDetail = { key, uid, date -> state.openDetail(ItemDetailTarget(key, uid, date)) },
                        onCreate = { date -> openNewEditor("event", date, null, null, null) },
                    )
                    Tab.WEEK -> WeekScreen(
                        snapshot = snapshot,
                        syncUi = syncUi,
                        anchor = screen.anchor,
                        zone = zone,
                        today = today,
                        nowMillis = nowMillis,
                        onAnchorChange = { state.setAnchor(it) },
                        onRefresh = refreshNow,
                        onSettings = { state.openSettings() },
                        onSearch = { state.openSearch() },
                        onSelectTab = { state.selectTab(it) },
                        onOpenDay = { state.openDay(it) },
                        onCreate = { openNewEditor("event", screen.anchor, null, null, null) },
                    )
                    Tab.TASKS -> TasksScreen(
                        snapshot = snapshot,
                        syncUi = syncUi,
                        zone = zone,
                        today = today,
                        now = nowMillis,
                        onRefresh = refreshNow,
                        onSettings = { state.openSettings() },
                        onSelectTab = { state.selectTab(it) },
                        onOpenDetail = { key, uid, date -> state.openDetail(ItemDetailTarget(key, uid, date)) },
                        onCreate = { openNewEditor("task", today, null, null, null) },
                        onTaskToggle = toggleTask,
                    )
                }
                is AppScreen.Day -> DayScreen(
                    snapshot = snapshot,
                    syncUi = syncUi,
                    date = screen.date,
                    zone = zone,
                    today = today,
                    nowMillis = nowMillis,
                    onRefresh = refreshNow,
                    onSettings = { state.openSettings() },
                    onSearch = { state.openSearch() },
                    onSelectTab = { state.selectTab(it) },
                    onBack = { state.onBack() },
                    onOpenDay = { state.openDay(it) },
                    onOpenDetail = { key, uid, date -> state.openDetail(ItemDetailTarget(key, uid, date)) },
                    onCreateAt = { date, minute ->
                        openNewEditor("event", date, minute, 30, null)
                    },
                )
                is AppScreen.Editor -> EditorScreen(
                    target = screen.target,
                    snapshot = snapshot,
                    zone = zone,
                    today = today,
                    onClose = { state.closeEditor() },
                    onSaved = { state.closeEditor() },
                    onSessionExpired = { sessionExpired(Copy.SESSION_EXPIRED) },
                    onDelete = { key, uid ->
                        executeWrite(key) { api.deleteItem(origin, token, key, uid) }
                    },
                    onSave = { key, uid, request: ItemWriteRequest ->
                        val outcome = executeWrite(key) {
                            if (uid == null) {
                                api.createItem(origin, token, key, request)
                            } else {
                                api.updateItem(origin, token, key, uid, request)
                            }
                        }
                        // First reminder-capable moment: saving an event that has a
                        // reminder while reminders are enabled asks for POST_NOTIFICATIONS.
                        if (outcome is WriteOutcome.Success && !request.alarms.isNullOrEmpty() && pushUi.local.enabled) {
                            askNotificationPermissionIfNeeded()
                        }
                        outcome
                    },
                )
                AppScreen.Search -> SearchScreen(
                    snapshot = snapshot,
                    syncUi = syncUi,
                    zone = zone,
                    onBack = { state.onBack() },
                    onRefresh = refreshNow,
                    onOpenResult = { key, uid, isTask, date ->
                        val tab = if (isTask) Tab.TASKS else Tab.AGENDA
                        state.openItem(tab, date, ItemDetailTarget(key, uid, date))
                    },
                    onGoToToday = { state.goToTabs(Tab.AGENDA, today) },
                    onNewEvent = { title -> openNewEditor("event", today, null, null, title) },
                    onNewTask = { openNewEditor("task", today, null, null, null) },
                )
                AppScreen.Settings -> SettingsScreen(
                    origin = origin,
                    email = prefs.email().orEmpty(),
                    deviceLabel = prefs.deviceLabel() ?: deviceLabel,
                    themeMode = themeMode,
                    snapshot = snapshot,
                    now = nowMillis,
                    zone = zone,
                    api = api,
                    token = token,
                    pushStatus = PushRules.status(pushUi),
                    pushEnabled = pushUi.local.enabled,
                    onBack = { state.onBack() },
                    onThemeMode = { mode ->
                        themeMode = mode
                        prefs.saveThemeMode(mode.pref)
                    },
                    onEditConnection = { state.openConnection(true) },
                    onSignOut = signOutSuspend,
                    onChangeServer = changeServerSuspend,
                    onSessionExpired = { sessionExpired(Copy.SESSION_EXPIRED) },
                    onPushEnable = pushEnable,
                    onPushDisable = pushDisable,
                    onOpenNotificationSettings = { PushIntents.openNotificationSettings(context) },
                    onOpenDistributorSettings = { PushIntents.openDistributorSettings(context) },
                )
            }

            val detail = state.detail
            val snap = snapshot
            if (detail != null && snap != null) {
                CxDetailSheet(
                    snapshot = snap,
                    calendarKey = detail.calendarKey,
                    uid = detail.uid,
                    date = detail.date,
                    zone = zone,
                    onDismiss = { state.closeDetail() },
                    onEdit = {
                        val item = snap.item(detail.calendarKey, detail.uid)
                        if (item != null) {
                            val occurrenceStart = if (item.kind == "event" && item.recurrence != null) {
                                occurrenceIdFor(detail.calendarKey, detail.uid, detail.date)
                            } else null
                            state.openEditor(
                                EditorTarget(
                                    kind = item.kind,
                                    calendarKey = detail.calendarKey,
                                    item = item,
                                    date = detail.date,
                                    occurrenceStart = occurrenceStart,
                                )
                            )
                        }
                    },
                    onDelete = {
                        deletingDetailUid = detail.uid
                        val outcome = executeWrite(detail.calendarKey) {
                            api.deleteItem(origin, token, detail.calendarKey, detail.uid)
                        }
                        if (outcome !is WriteOutcome.Success) deletingDetailUid = null
                        outcome
                    },
                    onSessionExpired = { sessionExpired(Copy.SESSION_EXPIRED) },
                )
            }

            val taskBanner = writeBanner
            if (taskBanner != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, bottom = 92.dp)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .background(LocalCxColors.current.bannerBg, RoundedCornerShape(10.dp)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            taskBanner.first,
                            style = CxType.xs,
                            color = LocalCxColors.current.textSubtle,
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        CxTextAction(Copy.RETRY, taskBanner.second)
                    }
                }
            }

            val currentNotice = notice
            if (currentNotice != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
                ) {
                    CxNoticeBar(currentNotice)
                }
            }
        }
    }
}
