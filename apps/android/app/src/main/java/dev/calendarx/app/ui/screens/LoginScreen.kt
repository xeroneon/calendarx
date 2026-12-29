package dev.calendarx.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import dev.calendarx.app.ui.components.CxTextAction
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.theme.CxCutSmall
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.PaperHi
import dev.calendarx.app.ui.theme.PaperInk
import dev.calendarx.app.ui.theme.PaperLime
import dev.calendarx.app.ui.theme.LocalCxColors
import kotlinx.coroutines.launch

/**
 * Sign in / sign up against `POST /api/v1/auth/{login,signup}` with a device label.
 * The returned device token is handed to the caller to store encrypted; the password is
 * never persisted.
 */
@Composable
fun LoginScreen(
    origin: String,
    initialEmail: String,
    notice: String?,
    api: ApiClient,
    deviceLabel: String,
    onSignedIn: (token: String, email: String, label: String) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalCxColors.current
    var email by remember { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var signupMode by remember { mutableStateOf(false) }
    var signupAvailable by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val host = remember(origin) {
        origin.removePrefix("https://").removePrefix("http://").substringBefore("/")
    }

    val submit: () -> Unit = {
        if (!loading) {
            if (email.isBlank() || password.isEmpty()) {
                error = Copy.MISSING_FIELDS
            } else {
                loading = true
                error = null
                scope.launch {
                    val result = if (signupMode) {
                        api.signup(origin, email, password, deviceLabel)
                    } else {
                        api.login(origin, email, password, deviceLabel)
                    }
                    loading = false
                    when (result) {
                        is ApiResult.Ok -> onSignedIn(result.value.token, result.value.user.email, deviceLabel)
                        is ApiResult.Err -> {
                            if (result.code == "signup_disabled") {
                                signupAvailable = false
                                signupMode = false
                                error = "Sign-up is disabled on this server."
                            } else {
                                error = result.message
                            }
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
            title = if (signupMode) Copy.SIGN_UP else Copy.SIGN_IN,
            navigationIcon = CxIcon.ARROW_LEFT,
            navigationDescription = "Change server",
            onNavigation = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clip(CxCutSmall)
                    .background(PaperHi)
                    .border(1.dp, PaperInk, CxCutSmall)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).background(PaperLime).border(1.dp, PaperInk))
                Spacer(Modifier.width(6.dp))
                Text(host, style = CxType.mono, color = c.text)
            }
            Spacer(Modifier.height(10.dp))
            Text(Copy.SIGN_IN_LEAD, style = CxType.sm, color = c.textMuted)
            Spacer(Modifier.height(18.dp))
            CxField(
                value = email,
                onValueChange = { email = it; error = null },
                label = Copy.EMAIL,
                placeholder = "owner@example.com",
                enabled = !loading,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                onImeAction = { },
            )
            Spacer(Modifier.height(12.dp))
            CxField(
                value = password,
                onValueChange = { password = it; error = null },
                label = Copy.PASSWORD,
                placeholder = "••••••••",
                enabled = !loading,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                onImeAction = submit,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    CxIconButton(
                        CxIcon.EYE,
                        if (showPassword) "Hide password" else "Show password",
                        { showPassword = !showPassword },
                        tint = c.textMuted,
                        iconSize = 18,
                    )
                },
            )
            val message = error ?: notice
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                CxFeedbackBox(message)
            }
            Spacer(Modifier.height(24.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            CxPrimaryButton(
                label = when {
                    loading -> Copy.SIGNING_IN
                    signupMode -> Copy.SIGN_UP
                    else -> if (error != null) Copy.RETRY else Copy.SIGN_IN
                },
                onClick = submit,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
            )
            if (signupAvailable) {
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CxTextAction(
                        label = if (signupMode) Copy.SIGN_IN else Copy.SIGN_UP,
                        onClick = {
                            signupMode = !signupMode
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}