package dev.calendarx.app.push

import android.content.Context
import dev.calendarx.app.R
import dev.calendarx.app.auth.AppPrefs
import dev.calendarx.app.auth.TokenStore
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.unifiedpush.android.connector.UnifiedPush
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Native UnifiedPush registrar (plan §4). Owns:
 *  - distributor-first registration (0 → install instructions; 1 → saveDistributor
 *    then register; several → saved/default with the connector picker),
 *  - the `/api/v1/push/subscription` sync (PUT when an endpoint is granted/known,
 *    DELETE on sign-out, reminders off or distributor loss),
 *  - persisted endpoint/distributor state ([PushStore]).
 *
 * The background [UnifiedPushService] calls the same object, so a NEW_ENDPOINT
 * arriving while the app is not foregrounded is still PUT to the signed-in account
 * (token + origin read from the same encrypted prefs / AppPrefs).
 */
object PushRegistrar {
    const val INSTANCE = PushRules.INSTANCE

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val api = ApiClient()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun addListener(listener: () -> Unit): () -> Unit {
        listeners += listener
        return { listeners.remove(listener) }
    }

    private fun notifyChanged() {
        listeners.forEach { runCatching { it() } }
    }

    /** Current persisted facts + live platform probes for the Settings row. */
    fun readState(context: Context): PushUiState {
        val app = context.applicationContext
        val local = PushStore(app).read()
        val distributors = runCatching { UnifiedPush.getDistributors(app) }.getOrDefault(emptyList())
        val saved = runCatching { UnifiedPush.getSavedDistributor(app) }.getOrNull()
        return PushUiState(
            local = local,
            distributors = distributors,
            savedDistributor = saved,
            notificationsGranted = NotificationChannels.hasNotificationPermission(app),
        )
    }

    /** Turn reminders on: persist intent and start distributor-first registration. */
    fun enable(context: Context) {
        val app = context.applicationContext
        val store = PushStore(app)
        store.setEnabled(true)
        store.setFailed(false)
        notifyChanged()
        startRegistration(app)
    }

    /** Turn reminders off: unregister from the distributor + DELETE the server copy. */
    fun disable(context: Context) {
        val app = context.applicationContext
        val store = PushStore(app)
        store.setEnabled(false)
        store.setRegistering(false)
        store.setFailed(false)
        store.setEndpoint(null)
        store.setDistributor(null)
        store.setRegisteredEndpoint(null)
        runCatching { UnifiedPush.unregister(app, INSTANCE) }
        notifyChanged()
        scope.launch { deleteServerSubscription(app) }
    }

    /**
     * Distributor-first registration mirroring `CalendarXUnifiedPushPlugin.register`:
     * - 0 distributors → stop in the "install a distributor" state;
     * - 1 distributor → saveDistributor then register (register alone broadcasts to
     *   nobody unless a distributor was saved first);
     * - several → reuse the saved distributor when it is still installed, else let
     *   the connector resolve the current/default distributor (picker).
     */
    fun startRegistration(context: Context) {
        val app = context.applicationContext
        val store = PushStore(app)
        if (!store.read().enabled) return
        val distributors = runCatching { UnifiedPush.getDistributors(app) }.getOrDefault(emptyList())
        val saved = runCatching { UnifiedPush.getSavedDistributor(app) }.getOrNull()
        val choice = PushRules.decideDistributor(distributors, saved)
        when (choice.decision) {
            DistributorDecision.NO_DISTRIBUTOR -> {
                store.setRegistering(false)
                notifyChanged()
            }
            DistributorDecision.USE_SINGLE, DistributorDecision.USE_SAVED -> {
                val distributor = choice.distributor ?: return
                UnifiedPush.saveDistributor(app, distributor)
                store.setDistributor(distributor)
                store.setRegistering(true)
                store.setFailed(false)
                notifyChanged()
                UnifiedPush.register(app, INSTANCE, appName(app), null)
            }
            DistributorDecision.TRY_DEFAULT -> {
                store.setRegistering(true)
                store.setFailed(false)
                notifyChanged()
                UnifiedPush.tryUseDefaultDistributor(app) { ok ->
                    val current = runCatching { UnifiedPush.getSavedDistributor(app) }.getOrNull()
                    val currentStore = PushStore(app)
                    if (ok) {
                        currentStore.setDistributor(current)
                        currentStore.setRegistering(true)
                        currentStore.setFailed(false)
                        UnifiedPush.register(app, INSTANCE, appName(app), null)
                    } else {
                        currentStore.setRegistering(false)
                        currentStore.setFailed(true)
                    }
                    notifyChanged()
                }
            }
        }
    }

    /** Connector callback NEW_ENDPOINT: persist + PUT the subscription to the server. */
    fun onNewEndpoint(context: Context, endpointUrl: String) {
        val app = context.applicationContext
        val url = endpointUrl.trim()
        if (url.isEmpty()) return
        val store = PushStore(app)
        if (!store.read().enabled) {
            // Raced with the user turning reminders off: drop the grant instead of
            // re-registering a disabled device on the server.
            runCatching { UnifiedPush.unregister(app, INSTANCE) }
            store.setEndpoint(null)
            store.setDistributor(null)
            store.setRegistering(false)
            store.setFailed(false)
            notifyChanged()
            return
        }
        val previous = store.read().endpoint
        store.setEndpoint(url)
        store.setDistributor(runCatching { UnifiedPush.getSavedDistributor(app) }.getOrNull())
        store.setRegistering(false)
        store.setFailed(false)
        if (PushRules.endpointChanged(previous, url)) {
            // A new endpoint replaces the old server copy on PUT; clear the old marker
            // so status shows Registering until the new PUT succeeds.
            store.setRegisteredEndpoint(null)
        }
        notifyChanged()
        scope.launch { putServerSubscription(app, url) }
    }

    /** Connector callback REGISTRATION_FAILED: surface the off state; retry on next enable/start. */
    fun onRegistrationFailed(context: Context, reason: String) {
        val store = PushStore(context.applicationContext)
        store.setRegistering(false)
        store.setFailed(true)
        notifyChanged()
    }

    /** Connector callback UNREGISTERED (distributor lost): clear endpoint + DELETE server copy. */
    fun onUnregistered(context: Context) {
        val app = context.applicationContext
        val store = PushStore(app)
        val hadEndpoint = store.read().endpoint != null || store.read().registeredEndpoint != null
        store.setEndpoint(null)
        store.setDistributor(null)
        store.setRegistering(false)
        store.setRegisteredEndpoint(null)
        notifyChanged()
        if (hadEndpoint) scope.launch { deleteServerSubscription(app) }
    }

    /**
     * Cold start / login reconcile: when reminders are enabled re-PUT a known endpoint
     * (server restarts or lost registry rows re-arm the device) or restart distributor
     * registration when no endpoint is known yet.
     */
    fun onAppStart(context: Context, origin: String, token: String) {
        val app = context.applicationContext
        val store = PushStore(app)
        val state = store.read()
        if (!state.enabled || state.failed) return
        val endpoint = state.endpoint
        if (endpoint != null && hasUsableDistributor(app)) {
            if (origin.isNotBlank() && token.isNotBlank()) {
                scope.launch { putServerSubscription(app, endpoint) }
            }
        } else {
            // Endpoint belongs to a distributor that is gone/unselected: its URL is
            // dead, so drop it and select/register again (or surface the no-distributor state).
            if (endpoint != null) {
                store.setEndpoint(null)
                store.setRegisteredEndpoint(null)
                store.setDistributor(null)
                notifyChanged()
            }
            startRegistration(app)
        }
    }

    /** Resume reconcile: retry a pending PUT and restart registration if the endpoint is missing. */
    fun onResume(context: Context, origin: String, token: String) {
        val app = context.applicationContext
        val store = PushStore(app)
        val state = store.read()
        if (!state.enabled || state.failed) return
        val endpoint = state.endpoint
        if (endpoint.isNullOrBlank()) {
            startRegistration(app)
            return
        }
        if (!hasUsableDistributor(app)) {
            store.setEndpoint(null)
            store.setRegisteredEndpoint(null)
            store.setDistributor(null)
            notifyChanged()
            startRegistration(app)
            return
        }
        if (origin.isBlank() || token.isBlank()) return
        if (PushRules.shouldRegisterOnServer(state.registeredEndpoint, endpoint)) {
            scope.launch { putServerSubscription(app, endpoint) }
        }
    }

    private fun hasUsableDistributor(context: Context): Boolean {
        val distributors = runCatching { UnifiedPush.getDistributors(context) }.getOrDefault(emptyList())
        val saved = runCatching { UnifiedPush.getSavedDistributor(context) }.getOrNull()
        return saved != null && saved in distributors
    }

    /**
     * Sign-out / change-server: delete the server's copy for the outgoing session.
     * The local endpoint is kept (the distributor still knows this device), so a
     * later login re-PUTs it on app start.
     */
    suspend fun unregisterForSession(context: Context, origin: String, token: String) {
        val app = context.applicationContext
        val store = PushStore(app)
        if (origin.isNotBlank() && token.isNotBlank()) {
            runCatching { api.deletePushSubscription(origin, token) }
        }
        store.setRegisteredEndpoint(null)
        notifyChanged()
    }

    private suspend fun putServerSubscription(context: Context, endpoint: String) {
        val app = context.applicationContext
        val token = TokenStore(app).readToken().orEmpty()
        val origin = AppPrefs(app).origin().orEmpty()
        if (token.isBlank() || origin.isBlank()) return
        when (val result = api.putPushSubscription(origin, token, endpoint)) {
            is ApiResult.Ok -> {
                val store = PushStore(app)
                store.setRegisteredEndpoint(result.value.endpoint?.trim()?.takeIf { it.isNotEmpty() } ?: endpoint)
                store.setRegistering(false)
                store.setFailed(false)
                notifyChanged()
            }
            is ApiResult.Err -> {
                // Keep registeredEndpoint untouched so status stays Registering and
                // onResume retries; 401 is handled by the main session sync.
                notifyChanged()
            }
        }
    }

    private suspend fun deleteServerSubscription(context: Context) {
        val app = context.applicationContext
        val token = TokenStore(app).readToken().orEmpty()
        val origin = AppPrefs(app).origin().orEmpty()
        if (token.isBlank() || origin.isBlank()) return
        when (api.deletePushSubscription(origin, token)) {
            is ApiResult.Ok -> {
                PushStore(app).setRegisteredEndpoint(null)
                notifyChanged()
            }
            is ApiResult.Err -> Unit // best effort; marker kept for a later retry
        }
    }

    private fun appName(context: Context): String =
        runCatching { context.getString(R.string.app_name) }.getOrNull()?.takeIf { it.isNotBlank() } ?: "CalendarX"
}
