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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.OriginRules
import dev.calendarx.app.ui.components.CxFeedbackBox
import dev.calendarx.app.ui.components.CxField
import dev.calendarx.app.ui.components.CxPrimaryButton
import dev.calendarx.app.ui.components.CxTopBar
import dev.calendarx.app.ui.components.CxWarningBanner
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors
import kotlinx.coroutines.launch

/**
 * First-run server origin: blank input (self-host neutral), probes
 * `GET <origin>/api/health` expecting `name:"calendarx"`, then saves the normalized origin.
 */
@Composable
fun OriginScreen(
    initialOrigin: String,
    api: ApiClient,
    onConnected: (origin: String, serverVersion: String?) -> Unit,
) {
    val c = LocalCxColors.current
    var input by remember { mutableStateOf(initialOrigin) }
    var loading by remember { mutableStateOf(false) }
    var fieldError by remember { mutableStateOf<String?>(null) }
    var probeError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val normalizedInput = OriginRules.normalize(input)
    val cleartext = normalizedInput != null && OriginRules.isCleartext(normalizedInput)

    val submit: () -> Unit = {
        val normalized = OriginRules.normalize(input)
        if (normalized == null) {
            fieldError = "Enter a valid server URL, for example https://calendar.example.com."
            probeError = null
        } else if (!loading) {
            loading = true
            fieldError = null
            probeError = null
            scope.launch {
                when (val result = api.probeHealth(normalized)) {
                    is ApiResult.Ok -> {
                        loading = false
                        onConnected(normalized, result.value.version)
                    }
                    is ApiResult.Err -> {
                        loading = false
                        probeError = Copy.ORIGIN_PROBE_ERROR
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
        CxTopBar(title = "CalendarX")
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(14.dp))
            Text(Copy.ORIGIN_H1, style = CxType.xl, color = c.text)
            Spacer(Modifier.height(6.dp))
            Text(Copy.ORIGIN_LEAD, style = CxType.sm, color = c.textMuted)
            Spacer(Modifier.height(20.dp))
            CxField(
                value = input,
                onValueChange = {
                    input = it
                    fieldError = null
                    probeError = null
                },
                label = Copy.SERVER_URL,
                placeholder = "https://calendar.example.com",
                error = fieldError,
                enabled = !loading,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
                onImeAction = submit,
                mono = true,
            )
            if (cleartext) {
                Spacer(Modifier.height(10.dp))
                CxWarningBanner(Copy.ORIGIN_CLEARTEXT_WARNING)
            }
            if (probeError != null) {
                Spacer(Modifier.height(10.dp))
                CxFeedbackBox(probeError ?: "")
            }
            Spacer(Modifier.height(12.dp))
            Text(Copy.ORIGIN_FOOTNOTE, style = CxType.xs, color = c.textMuted)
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
                    loading -> Copy.ORIGIN_CHECKING
                    probeError != null -> Copy.RETRY
                    else -> Copy.ORIGIN_CONNECT
                },
                onClick = submit,
                enabled = !loading && input.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
