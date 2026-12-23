package dev.calendarx.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.ui.components.CxFeedbackBox
import dev.calendarx.app.ui.components.CxField
import dev.calendarx.app.ui.components.CxIcon
import dev.calendarx.app.ui.components.CxIconButton
import dev.calendarx.app.ui.components.CxPrimaryButton
import dev.calendarx.app.ui.components.CxSecondaryButton
import dev.calendarx.app.ui.components.CxSegmented
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import kotlinx.coroutines.launch

private data class AuthModeOption(val value: String, val short: String, val hint: String, val needsUser: Boolean, val secretLabel: String)

private val authModes = listOf(
    AuthModeOption("basic", "Basic", "Standard HTTP basic auth for Radicale / CalDAV servers.", true, "Password"),
    AuthModeOption("app-password", "App password", "A dedicated app/token password (Nextcloud, iCloud, Fastmail).", true, "App password"),
    AuthModeOption("oauth", "OAuth", "Use a personal/bearer access token instead of a password.", false, "OAuth token"),
)

/** CalDAV connection onboarding + Settings → Edit (design §4.9 C). */
@Composable
fun ConnectionScreen(
    origin: String,
    token: String,
    api: ApiClient,
    fromSettings: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onSessionExpired: (String) -> Unit,
) {
    val c = LocalCxColors.current
    var name by remember { mutableStateOf(Copy.HOME_CALENDAR) }
    var url by remember { mutableStateOf("") }
    var authIndex by remember { mutableStateOf(0) }
    var username by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var testedOk by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackSuccess by remember { mutableStateOf(false) }
    var urlError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val mode = authModes[authIndex]

    LaunchedEffect(origin, token) {
        if (fromSettings && token.isNotBlank()) {
            when (val result = api.listConnections(origin, token)) {
                is ApiResult.Ok -> result.value.firstOrNull()?.let { conn ->
                    if (url.isBlank()) {
                        name = conn.name
                        url = conn.principalUrl
                    }
                }
                is ApiResult.Err -> if (result.httpStatus == 401 || result.code == "auth_required") {
                    onSessionExpired(Copy.SESSION_EXPIRED)
                }
            }
        }
    }

    val runTest: () -> Unit = {
        if (!testing) {
            val principal = normalizeCalDavUrl(url)
            if (principal == null) {
                urlError = "Enter a valid server URL, e.g. https://server.example/remote.php/dav"
                testedOk = false
            } else {
                urlError = null
                testing = true
                feedback = null
                testedOk = false
                scope.launch {
                    val result = api.testConnection(
                        origin = origin,
                        token = token,
                        url = principal,
                        auth = mode.value,
                        username = if (mode.needsUser) username.trim() else null,
                        password = secret.ifBlank { null },
                    )
                    testing = false
                    when (result) {
                        is ApiResult.Ok -> {
                            val value = result.value
                            if (value.ok) {
                                testedOk = true
                                feedbackSuccess = true
                                val names = value.calendars.orEmpty()
                                feedback = if (names.isEmpty()) {
                                    "Connected — found the server, but no calendar collections were listed."
                                } else {
                                    "Connected — found ${names.size} calendars: ${names.joinToString(", ")}"
                                }
                            } else {
                                feedbackSuccess = false
                                feedback = "Couldn't connect: the server did not answer CalDAV at that URL."
                            }
                        }
                        is ApiResult.Err -> {
                            if (result.httpStatus == 401 || result.code == "auth_required") {
                                onSessionExpired(Copy.SESSION_EXPIRED)
                            } else {
                                feedbackSuccess = false
                                feedback = "Couldn't connect: ${result.message}"
                            }
                        }
                    }
                }
            }
        }
    }

    val save: () -> Unit = {
        val principal = normalizeCalDavUrl(url)
        if (principal == null) {
            urlError = "Enter a valid server URL, e.g. https://server.example/remote.php/dav"
            testedOk = false
        } else if (!saving && testedOk) {
            saving = true
            feedback = null
            scope.launch {
                val result = api.saveConnection(
                    origin = origin,
                    token = token,
                    name = name.ifBlank { Copy.HOME_CALENDAR },
                    principalUrl = principal,
                    auth = mode.value,
                    username = if (mode.needsUser) username.trim() else null,
                    password = secret.ifBlank { null },
                )
                saving = false
                when (result) {
                    is ApiResult.Ok -> onSaved()
                    is ApiResult.Err -> {
                        if (result.httpStatus == 401 || result.code == "auth_required") {
                            onSessionExpired(Copy.SESSION_EXPIRED)
                        } else {
                            feedbackSuccess = false
                            feedback = "Couldn't save: ${result.message}"
                            testedOk = false
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.surface),
    ) {
        CxTopBar(
            title = if (fromSettings) Copy.CONNECTION else "CalendarX",
            navigationIcon = CxIcon.ARROW_LEFT,
            navigationDescription = Copy.BACK,
            onNavigation = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            Text(Copy.CONNECTION_H1, style = CxType.xl, color = c.text)
            Spacer(Modifier.height(6.dp))
            Text(Copy.CONNECTION_LEAD, style = CxType.sm, color = c.textMuted)
            Spacer(Modifier.height(18.dp))
            CxField(
                value = name,
                onValueChange = { name = it },
                label = "Server name (optional)",
                placeholder = Copy.HOME_CALENDAR,
                enabled = !saving,
            )
            Spacer(Modifier.height(12.dp))
            CxField(
                value = url,
                onValueChange = {
                    url = it
                    urlError = null
                    testedOk = false
                },
                label = Copy.SERVER_URL,
                placeholder = "https://cloud.example/remote.php/dav",
                error = urlError,
                enabled = !saving,
                keyboardType = KeyboardType.Uri,
                mono = true,
            )
            Spacer(Modifier.height(12.dp))
            Text("Auth mode", style = CxType.xsMedium, color = c.textMuted)
            Spacer(Modifier.height(5.dp))
            CxSegmented(
                options = authModes.map { it.short },
                selectedIndex = authIndex,
                onSelect = {
                    authIndex = it
                    testedOk = false
                    feedback = null
                },
            )
            Spacer(Modifier.height(4.dp))
            Text(mode.hint, style = CxType.xs, color = c.textMuted)
            if (mode.needsUser) {
                Spacer(Modifier.height(12.dp))
                CxField(
                    value = username,
                    onValueChange = { username = it; testedOk = false },
                    label = "Username",
                    placeholder = "username",
                    enabled = !saving,
                    keyboardType = KeyboardType.Email,
                )
            }
            Spacer(Modifier.height(12.dp))
            CxField(
                value = secret,
                onValueChange = { secret = it; testedOk = false },
                label = mode.secretLabel,
                enabled = !saving,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                onImeAction = runTest,
                visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    CxIconButton(
                        CxIcon.EYE,
                        if (showSecret) "Hide password" else "Show password",
                        { showSecret = !showSecret },
                        tint = c.textMuted,
                        iconSize = 18,
                    )
                },
            )
            if (!feedback.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                CxFeedbackBox(feedback ?: "", success = feedbackSuccess)
            }
            Spacer(Modifier.height(24.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            CxSecondaryButton(
                label = if (testing) Copy.CONNECTION_TESTING else Copy.CONNECTION_TEST,
                onClick = runTest,
                enabled = !testing && !saving && url.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            CxPrimaryButton(
                label = Copy.CONNECTION_SAVE,
                onClick = save,
                enabled = testedOk && !saving,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun normalizeCalDavUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(trimmed)
    if (hasScheme && !Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) return null
    val withScheme = if (hasScheme) trimmed else "https://$trimmed"
    return try {
        val uri = java.net.URI(withScheme)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        val origin = "${uri.scheme}://${uri.authority}"
        val path = uri.rawPath.orEmpty().trimEnd('/')
        origin + path
    } catch (_: Exception) {
        null
    }
}
