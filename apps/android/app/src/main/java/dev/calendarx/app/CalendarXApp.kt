package dev.calendarx.app

import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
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
import dev.calendarx.app.data.api.DeleteItemDto
import dev.calendarx.app.data.api.ItemMutationDto
import dev.calendarx.app.data.api.ItemWriteRequest
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.data.api.taskCompletionRequest
import dev.calendarx.app.data.api.toWriteRequest
import dev.calendarx.app.domain.toWriteOutcome
import dev.calendarx.app.data.cache.CalendarCacheDatabase
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.data.cache.CollectionSyncOutcome
import dev.calendarx.app.data.cache.SnapshotRepository
import dev.calendarx.app.data.cache.SnapshotSync
import dev.calendarx.app.data.cache.SyncOutcome
import dev.calendarx.app.geofence.GeofenceManager
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.EditorDraft
import dev.calendarx.app.domain.EditorRules
import dev.calendarx.app.domain.EditorTarget
import dev.calendarx.app.domain.OptimisticWriteMachine
import dev.calendarx.app.domain.ServerWriteResult
import dev.calendarx.app.domain.WriteAction
import dev.calendarx.app.domain.WriteOutcome
import dev.calendarx.app.ui.AppScreen
import dev.calendarx.app.ui.AppState
import dev.calendarx.app.ui.ItemDetailTarget
import dev.calendarx.app.ui.SyncUi
import dev.calendarx.app.ui.Tab
import dev.calendarx.app.ui.components.CxDetailSheet
import dev.calendarx.app.ui.components.LocalTabIndicator
import dev.calendarx.app.ui.components.TabIndicatorState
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
import dev.calendarx.app.ui.theme.CxMotion
import dev.calendarx.app.ui.theme.LocalCxColors
import dev.calendarx.app.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

private data class WriteBanner(
    val id: Long,
    val message: String,
    val retry: () -> Unit,
)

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
    val machine = remember(zone) { OptimisticWriteMachine(zone) }
    val scope = rememberCoroutineScope()
    val syncGate = remember { AtomicBoolean(false) }
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var themeMode by remember { mutableStateOf(ThemeMode.fromPref(prefs.themeMode())) }
    var dynamicAccent by remember { mutableStateOf(prefs.dynamicAccent()) }
    var origin by remember { mutableStateOf(prefs.origin().orEmpty()) }
    var token by remember { mutableStateOf(tokenStore.readToken().orEmpty()) }
    var optimistic by remember { mutableStateOf(machine.start(null)) }
    val snapshot = optimistic.visible
    // Keep the platform geofence plan in step with the synced snapshot (events
    // with geo + ARRIVE/DEPART alarms). Runs off-main (SharedPreferences + LM).
    LaunchedEffect(snapshot) {
        val snap = snapshot ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { GeofenceManager.sync(context, snap) }
    }
    val persistQueue = remember { Channel<String>(Channel.UNLIMITED) }
    val persistKey: (String) -> Unit = remember(persistQueue) { { key -> persistQueue.trySend(key) } }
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
    var writeBanner by remember { mutableStateOf<WriteBanner?>(null) }
    var nextWriteBannerId by remember { mutableStateOf(1L) }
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
    LaunchedEffect(writeBanner?.id) {
        val id = writeBanner?.id ?: return@LaunchedEffect
        delay(9000)
        if (writeBanner?.id == id) writeBanner = null
    }

    // Writes Room rows in transition order from the latest visible snapshot. Optimistic
    // rows carry a backup of confirmed rows until their action confirms or rolls back.
    LaunchedEffect(Unit) {
        for (key in persistQueue) {
            val state = optimistic
            val visible = state.visible ?: continue
            val confirmed = state.confirmed
            val hasPending = state.pending.any { it.action.calendarKey == key }
            repository.writeOptimisticCollection(
                calendarKey = key,
                confirmedItems = confirmed?.items?.get(key).orEmpty(),
                confirmedOccurrences = confirmed?.occurrences?.get(key).orEmpty(),
                items = visible.items?.get(key).orEmpty(),
                occurrences = visible.occurrences?.get(key).orEmpty(),
                hasPending = hasPending,
                now = System.currentTimeMillis(),
            )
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
                val startedSeq = optimistic.seq
                syncUi = syncUi.copy(syncing = true)
                when (val outcome = engine.sync(origin, token, zone, anchor, System.currentTimeMillis())) {
                    SyncOutcome.Ok -> {
                        val fresh = repository.read()
                        if (fresh != null) {
                            optimistic = machine.applyPull(optimistic, fresh, startedSeq)
                            val preserved = optimistic.collectionSeq.filterValues { it > startedSeq }.keys
                            (preserved + machine.pendingCollections(optimistic)).forEach { persistKey(it) }
                        }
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
                        optimistic = machine.start(null)
                        syncUi = SyncUi()
                        lastSyncToken = null
                        lastSyncedMonth = null
                        loginNotice = Copy.SESSION_EXPIRED
                        state.returnToLogin()
                    }
                    is SyncOutcome.Failed -> {
                        if (optimistic.confirmed == null) {
                            val cached = repository.read()
                            if (cached != null) optimistic = machine.adopt(optimistic, cached)
                        }
                        syncUi = syncUi.copy(
                            initialLoad = false,
                            syncing = false,
                            error = outcome.error,
                            lastSyncedAt = optimistic.confirmed?.lastSyncedAt,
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
            repository.recoverOptimistic()
            val cached = repository.read()
            if (cached != null) {
                optimistic = machine.adopt(optimistic, cached)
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
    val latestSnapshot by rememberUpdatedState(snapshot)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                latestRefresh()
                latestReconcilePush()
                latestSnapshot?.let { snap -> scope.launch(Dispatchers.IO) { GeofenceManager.sync(context, snap) } }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val sessionExpired: (String) -> Unit = { message ->
        tokenStore.clear()
        token = ""
        optimistic = machine.start(null)
        syncUi = SyncUi()
        lastSyncToken = null
        lastSyncedMonth = null
        loginNotice = message
        state.returnToLogin()
    }

    fun refreshCollection(calendarKey: String) {
        if (origin.isBlank() || token.isBlank()) return
        val startedSeq = optimistic.seq
        val anchor = syncAnchor
        scope.launch {
            when (val outcome = engine.syncCollection(origin, token, zone, anchor, calendarKey, System.currentTimeMillis())) {
                is CollectionSyncOutcome.Ok -> {
                    optimistic = machine.applyCollection(
                        state = optimistic,
                        calendarKey = calendarKey,
                        startedSeq = startedSeq,
                        items = outcome.items,
                        occurrences = outcome.occurrences,
                        syncedAt = outcome.syncedAt,
                    )
                    persistKey(calendarKey)
                    syncUi = syncUi.copy(
                        initialLoad = false,
                        succeeded = true,
                        error = null,
                        lastSyncedAt = outcome.syncedAt,
                    )
                }
                CollectionSyncOutcome.AuthExpired -> sessionExpired(Copy.SESSION_EXPIRED)
                is CollectionSyncOutcome.Failed -> {
                    syncUi = syncUi.copy(
                        initialLoad = false,
                        error = outcome.error,
                        lastSyncedAt = optimistic.visible?.lastSyncedAt,
                    )
                }
            }
        }
    }

    /**
     * Optimistic write entry point: applies the action to the visible Room-backed snapshot
     * synchronously, persists it, then runs the API call in the background. Success
     * reconciles the returned server item; failure rolls the action back and shows a
     * Retry banner (reopening the editor with its draft for editor saves/deletes).
     */
    fun submitWrite(
        action: WriteAction,
        restoreTarget: EditorTarget? = null,
        restoreDraft: EditorDraft? = null,
    ) {
        val now = System.currentTimeMillis()
        val begin = machine.begin(optimistic, action, now)
        optimistic = begin.state
        val id = begin.id
        val calendarKey = action.calendarKey
        persistKey(calendarKey)
        scope.launch {
            val result: ApiResult<*> = when (action) {
                is WriteAction.Create -> api.createItem(
                    origin,
                    token,
                    calendarKey,
                    EditorRules.buildWriteFields(action.draft, zone).toWriteRequest(),
                )
                is WriteAction.Edit -> api.updateItem(
                    origin,
                    token,
                    calendarKey,
                    action.uid,
                    EditorRules.buildWriteFields(action.draft, zone).toWriteRequest(),
                )
                is WriteAction.Delete -> api.deleteItem(origin, token, calendarKey, action.uid)
                is WriteAction.ToggleTask -> api.updateItem(
                    origin,
                    token,
                    calendarKey,
                    action.uid,
                    taskCompletionRequest(action.complete),
                )
            }
            when (result) {
                is ApiResult.Ok -> {
                    val confirmed = when (action) {
                        is WriteAction.Delete -> {
                            val deleted = (result.value as? DeleteItemDto)?.deleted ?: action.uid
                            ServerWriteResult.Deleted(deleted)
                        }
                        else -> {
                            val mutated = result.value as ItemMutationDto
                            ServerWriteResult.Upsert(
                                item = mutated.item,
                                etag = mutated.etag,
                                scope = mutated.scope,
                                replacedOccurrence = mutated.replacedOccurrence,
                            )
                        }
                    }
                    optimistic = machine.confirm(optimistic, id, confirmed)
                    persistKey(calendarKey)
                    refreshCollection(calendarKey)
                }
                is ApiResult.Err -> when (val outcome = result.toWriteOutcome()) {
                    WriteOutcome.AuthExpired -> {
                        optimistic = machine.rollback(optimistic, id)
                        persistKey(calendarKey)
                        sessionExpired(Copy.SESSION_EXPIRED)
                    }
                    is WriteOutcome.Failed -> {
                        optimistic = machine.rollback(optimistic, id)
                        persistKey(calendarKey)
                        val verb = if (action is WriteAction.Delete) "delete" else "save"
                        val unchanged = when (action) {
                            is WriteAction.ToggleTask -> Copy.TASK_UNCHANGED
                            is WriteAction.Delete -> Copy.ITEM_RESTORED
                            else -> Copy.CHANGE_UNDONE
                        }
                        val bannerId = nextWriteBannerId++
                        writeBanner = WriteBanner(
                            id = bannerId,
                            message = Copy.writeFailureBanner(verb, outcome.message, outcome.offline, unchanged),
                            retry = {
                                if (writeBanner?.id == bannerId) writeBanner = null
                                if (state.screen is AppScreen.Editor) state.closeEditor()
                                submitWrite(action, restoreTarget, restoreDraft)
                            },
                        )
                        if (restoreTarget != null && restoreDraft != null) {
                            state.openEditor(restoreTarget.copy(restoredDraft = restoreDraft))
                        }
                    }
                    WriteOutcome.Success -> Unit
                }
            }
        }
    }

    val openNewEditor: (String, LocalDate?, Int?, Int?, String?) -> Unit =
        { kind, date, startMinute, durationMinutes, title ->
            val key = snapshot?.collections?.firstOrNull()?.key
            state.openEditor(
                EditorTarget(
                    kind = kind,
                    calendarKey = key,
                    date = if (kind == "task") null else (date ?: today),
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

    val toggleTask: (String, String, Boolean) -> Unit = { key, uid, complete ->
        submitWrite(WriteAction.ToggleTask(key, uid, complete))
    }

    val signOutSuspend: suspend () -> Unit = {
        if (token.isNotBlank() && origin.isNotBlank()) {
            runCatching { PushRegistrar.unregisterForSession(context, origin, token) }
            runCatching { api.logout(origin, token) }
        }
        tokenStore.clear()
        token = ""
        optimistic = machine.start(null)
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
        optimistic = machine.start(null)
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
            optimistic = machine.start(null)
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

    val tabIndicator = remember { TabIndicatorState() }

    CalendarXTheme(mode = themeMode, dynamicAccent = dynamicAccent) {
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
        val screen = state.screen
        val editor = screen as? AppScreen.Editor
        val base = if (editor != null) (state.screenBehind ?: AppScreen.Tabs(Tab.AGENDA, today)) else screen
        var lastEditor by remember { mutableStateOf<EditorTarget?>(null) }
        if (editor != null) lastEditor = editor.target
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalTabIndicator provides tabIndicator) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (editor != null) Modifier.semantics { invisibleToUser() } else Modifier),
            ) {
            when (val baseScreen = base) {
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
                            optimistic = machine.start(null)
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
                    fromSettings = baseScreen.fromSettings,
                    onBack = {
                        if (!baseScreen.fromSettings) {
                            tokenStore.clear()
                            token = ""
                            optimistic = machine.start(null)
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
                is AppScreen.Tabs -> when (baseScreen.tab) {
                    Tab.AGENDA -> AgendaScreen(
                        snapshot = snapshot,
                        syncUi = syncUi,
                        anchor = baseScreen.anchor,
                        zone = zone,
                        today = today,
                        onAnchorChange = { state.setAnchor(it) },
                        onRefresh = refreshNow,
                        onSettings = { state.openSettings() },
                        onSearch = { state.openSearch() },
                        onSelectTab = { state.selectTab(it) },
                        onOpenDetail = { key, uid, date -> state.openDetail(ItemDetailTarget(key, uid, date)) },
                        onCreate = { date -> openNewEditor("event", date, null, null, null) },
                        onTaskToggle = toggleTask,
                    )
                    Tab.MONTH -> MonthScreen(
                        snapshot = snapshot,
                        syncUi = syncUi,
                        anchor = baseScreen.anchor,
                        zone = zone,
                        today = today,
                        onAnchorChange = { state.setAnchor(it) },
                        onRefresh = refreshNow,
                        onSettings = { state.openSettings() },
                        onSearch = { state.openSearch() },
                        onSelectTab = { state.selectTab(it) },
                        onOpenDay = { state.openAgendaDay(it) },
                        onOpenDetail = { key, uid, date -> state.openDetail(ItemDetailTarget(key, uid, date)) },
                        onCreate = { date -> openNewEditor("event", date, null, null, null) },
                    )
                    Tab.WEEK -> WeekScreen(
                        snapshot = snapshot,
                        syncUi = syncUi,
                        anchor = baseScreen.anchor,
                        zone = zone,
                        today = today,
                        nowMillis = nowMillis,
                        onAnchorChange = { state.setAnchor(it) },
                        onRefresh = refreshNow,
                        onSettings = { state.openSettings() },
                        onSearch = { state.openSearch() },
                        onSelectTab = { state.selectTab(it) },
                        onOpenDay = { state.openDay(it) },
                        onOpenDetail = { key, uid, date -> state.openDetail(ItemDetailTarget(key, uid, date)) },
                        onCreate = { openNewEditor("event", baseScreen.anchor, null, null, null) },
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
                        onCreate = { openNewEditor("task", null, null, null, null) },
                        onTaskToggle = toggleTask,
                    )
                }
                is AppScreen.Day -> DayScreen(
                    snapshot = snapshot,
                    syncUi = syncUi,
                    date = baseScreen.date,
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
                    dynamicAccent = dynamicAccent,
                    onDynamicAccent = { enabled ->
                        dynamicAccent = enabled
                        prefs.saveDynamicAccent(enabled)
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
                is AppScreen.Editor -> Unit // base never renders the editor (host stays underneath, §13.1)
            }
            }
            }

            // 1) scrim over the base, under the editor (rev 5 §13.1).
            val scrimAlpha by animateFloatAsState(
                targetValue = if (editor != null) 1f else 0f,
                animationSpec = tween(
                    if (editor != null) CxMotion.scrimIn else CxMotion.scrimOut,
                    easing = if (editor != null) CxMotion.easeOut else CxMotion.easeIn,
                ),
                label = "editorScrim",
            )
            if (scrimAlpha > 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(c.overlay.copy(alpha = c.overlay.alpha * scrimAlpha))
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent().changes.forEach { it.consume() }
                                }
                            }
                        },
                )
            }

            // 2) editor layer, kept composed through the exit.
            AnimatedVisibility(
                visible = editor != null,
                enter = slideInVertically(tween(CxMotion.editorIn, easing = CxMotion.easeOut)) { it },
                exit = slideOutVertically(tween(CxMotion.editorOut, easing = CxMotion.easeIn)) { it },
            ) {
                val target = editor?.target ?: lastEditor ?: return@AnimatedVisibility
                EditorScreen(
                    target = target,
                    snapshot = snapshot,
                    zone = zone,
                    today = today,
                    onClose = { if (state.screen is AppScreen.Editor) state.closeEditor() },
                    onSaved = { if (state.screen is AppScreen.Editor) state.closeEditor() },
                    onSessionExpired = { sessionExpired(Copy.SESSION_EXPIRED) },
                    onDelete = { key, uid, draft ->
                        submitWrite(
                            WriteAction.Delete(key, uid),
                            restoreTarget = (state.screen as? AppScreen.Editor)?.target,
                            restoreDraft = draft,
                        )
                        WriteOutcome.Success
                    },
                    onSave = { key, uid, request: ItemWriteRequest, draft: EditorDraft ->
                        val currentTarget = (state.screen as? AppScreen.Editor)?.target
                        val action = if (uid == null) {
                            WriteAction.Create(key, draft)
                        } else {
                            WriteAction.Edit(key, uid, draft)
                        }
                        submitWrite(action, restoreTarget = currentTarget, restoreDraft = draft)
                        // First reminder-capable moment: saving an event that has a
                        // reminder while reminders are enabled asks for POST_NOTIFICATIONS.
                        if (!request.alarms.isNullOrEmpty() && pushUi.local.enabled) {
                            askNotificationPermissionIfNeeded()
                        }
                        WriteOutcome.Success
                    },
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
                        submitWrite(WriteAction.Delete(detail.calendarKey, detail.uid))
                        WriteOutcome.Success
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
                            taskBanner.message,
                            style = CxType.xs,
                            color = LocalCxColors.current.textSubtle,
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        CxTextAction(Copy.RETRY, taskBanner.retry)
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
