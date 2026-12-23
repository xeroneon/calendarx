package dev.calendarx.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.domain.OriginRules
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
    var input by remember { mutableStateOf(initialOrigin) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val normalizedInput = OriginRules.normalize(input)
    val cleartext = normalizedInput != null && OriginRules.isCleartext(normalizedInput)

    val submit: () -> Unit = {
        val normalized = OriginRules.normalize(input)
        if (normalized == null) {
            error = "Enter a valid server URL, for example https://calendar.example.com."
        } else if (!loading) {
            loading = true
            error = null
            scope.launch {
                when (val result = api.probeHealth(normalized)) {
                    is ApiResult.Ok -> {
                        loading = false
                        onConnected(normalized, result.value.version)
                    }
                    is ApiResult.Err -> {
                        loading = false
                        error = result.message
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("CalendarX", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Connect to your CalendarX server",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                error = null
            },
            label = { Text("Server URL") },
            placeholder = { Text("https://calendar.example.com") },
            singleLine = true,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        )
        if (cleartext) {
            Spacer(Modifier.height(8.dp))
            Text(
                "This server uses unencrypted HTTP. Use HTTPS unless it is your own trusted network.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        val currentError = error
        if (currentError != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = currentError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = submit,
            enabled = !loading && input.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(10.dp))
                Text("Checking server…")
            } else {
                Text(if (currentError == null) "Connect" else "Retry")
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "The app checks GET /api/health and stores only the server address on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
