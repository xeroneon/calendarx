package dev.calendarx.app

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import dev.calendarx.app.data.cache.CalendarCacheDatabase
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.data.cache.SnapshotRepository
import dev.calendarx.app.data.cache.SnapshotSync
import dev.calendarx.app.data.cache.SyncOutcome
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.ui.AppScreen
import dev.calendarx.app.ui.AppState
import dev.calendarx.app.ui.ItemDetailTarget
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxDetailSheet
import dev.calendarx.app.ui.components.CxNoticeBar
import dev.calendarx.app.ui.screens.AgendaScreen
import dev.calendarx.app.ui.screens.ConnectionScreen
import dev.calendarx.app.ui.screens.DayScreen
import dev.calendarx.app.ui.screens.LoginScreen
import dev.calendarx.app.ui.screens.MonthScreen
import dev.calendarx.app.ui.screens.OriginScreen
import dev.calendarx.app.ui.screens.SearchScreen
import dev.calendarx.app.ui.screens.SettingsScreen
import dev.calendarx.app.ui.screens.TasksScreen
import dev.calendarx.app.ui.screens.WeekScreen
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
) {
    val today0 = remember { LocalDate.now(zone) }
    val state = remember {
        AppState(AppState.initialScreen(prefs.origin(), tokenStore.readToken(), today0), today0)
    }
    val repository = remember(cacheDb) { SnapshotRepository(cacheDb) }
    val engine = remember(api, repository) { SnapshotSync(api, repository) }
    val scope = rememberCoroutineScope()
    val syncGate = remember { AtomicBoolean(false) }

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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) latestRefresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val revealEditor: () -> Unit = { notice = Copy.EDITOR_NOT_AVAILABLE }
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

    val signOutSuspend: suspend () -> Unit = {
        if (token.isNotBlank() && origin.isNotBlank()) {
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
    }
    val changeServerSuspend: suspend () -> Unit = {
        if (token.isNotBlank() && origin.isNotBlank()) {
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

    // Detail item disappeared from a refreshed snapshot: dismiss + grey notice.
    LaunchedEffect(state.detail, snapshot) {
        val detail = state.detail
        if (detail != null && snapshot != null && snapshot?.item(detail.calendarKey, detail.uid) == null && snapshot?.hasAnyRows == true) {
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
                        onCreate = revealEditor,
                        onTaskToggle = { notice = "Task changes arrive in the next update." },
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
                        onCreate = revealEditor,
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
                        onCreate = revealEditor,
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
                        onCreate = revealEditor,
                        onTaskToggle = { notice = "Task changes arrive in the next update." },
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
                    onCreateAt = { _, _ -> revealEditor() },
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
                    onUnavailable = revealEditor,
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
                    onBack = { state.onBack() },
                    onThemeMode = { mode ->
                        themeMode = mode
                        prefs.saveThemeMode(mode.pref)
                    },
                    onEditConnection = { state.openConnection(true) },
                    onSignOut = signOutSuspend,
                    onChangeServer = changeServerSuspend,
                    onSessionExpired = sessionExpired,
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
                    onUnavailable = revealEditor,
                )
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
