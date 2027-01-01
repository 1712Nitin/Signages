package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.auth.TvCompanionAuth
import com.example.ui.components.tvFocusRing

@Composable
fun TvDrivePairingDialog(
    initialErrorHint: String? = null,
    onTokenReceived: (String) -> Unit,
    onTryDirectGooglePrompt: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val server = remember(context) { TvCompanionAuth.TvPairingServer(context.applicationContext) }

    var pin by remember { mutableStateOf("------") }
    var hostAddresses by remember { mutableStateOf<List<String>>(emptyList()) }
    var port by remember { mutableIntStateOf(0) }
    var statusMessage by remember(initialErrorHint) {
        mutableStateOf(initialErrorHint ?: "Waiting for Signage on your phone (same Wi-Fi)…")
    }
    var serverError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(server) {
        server.start(
            scope = scope,
            onReady = { hosts, boundPort, generatedPin ->
                hostAddresses = hosts
                port = boundPort
                pin = generatedPin
                serverError = null
            },
            onPinRegenerated = { newPin ->
                pin = newPin
            },
            onStatusMessage = { msg ->
                statusMessage = msg
            },
            onTokenReceived = { token ->
                onTokenReceived(token)
            },
            onError = { err ->
                serverError = err
            },
        )
        onDispose {
            server.stop()
        }
    }

    val spacedPin = remember(pin) {
        if (pin.length == 6) "${pin.substring(0, 3)} ${pin.substring(3, 6)}" else pin
    }
    val addressText = remember(hostAddresses, port) {
        val primaryIp = hostAddresses.firstOrNull()
        when {
            primaryIp != null && port > 0 -> "$primaryIp:$port"
            port > 0 -> "Port $port (connect TV to Wi-Fi/LAN)"
            else -> "Starting local listener…"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Rounded.CastConnected, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = {
            Text("Connect Google Drive via Phone")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Android TV blocks the Google Drive permission screen directly on TVs. Approve Drive access once from Signage on your phone over Wi-Fi:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "PAIRING PIN",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                        Text(
                            spacedPin,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("tv_pairing_pin_text"),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Wifi,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                addressText,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "1. Open Signage on your phone (on the same Wi-Fi).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "2. Open Library → Link TV Drive.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "3. Pick this TV (or type $addressText), enter the PIN, and tap Approve & Send.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (serverError == null) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                    Text(
                        text = serverError ?: statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (serverError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedButton(
                    onClick = onTryDirectGooglePrompt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusRing(RoundedCornerShape(50))
                        .testTag("tv_pairing_try_direct_btn"),
                ) {
                    Text("Try Google TV Prompt Directly")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .tvFocusRing(RoundedCornerShape(50))
                    .testTag("tv_pairing_cancel_btn"),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun PhoneLinkTvDialog(
    isBusy: Boolean,
    statusError: String?,
    didSucceed: Boolean,
    onSendToTv: (host: String, port: Int, pin: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val discoveredFlow = remember(context) { TvCompanionAuth.discoverTvDevices(context.applicationContext) }
    val discovered by discoveredFlow.collectAsState(initial = emptyList())

    var host by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }

    LaunchedEffect(discovered) {
        if (host.isBlank() && portText.isBlank() && discovered.size == 1) {
            host = discovered.first().host
            portText = discovered.first().port.toString()
        }
    }

    val parsedPort = portText.trim().toIntOrNull() ?: 0
    val cleanPin = pin.trim().filter { it.isDigit() }
    val canSubmit = !isBusy && host.isNotBlank() && parsedPort in 1..65535 && cleanPin.length == 6

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                if (didSucceed) Icons.Rounded.CheckCircle else Icons.Rounded.PhonelinkSetup,
                contentDescription = null,
                tint = if (didSucceed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Link TV Drive") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Send temporary read-only Drive access to Signage on your Android TV over your local Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (discovered.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                "Searching Wi-Fi for Signage TV… (or type TV IP & port below)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text("Nearby TVs", style = MaterialTheme.typography.labelLarge)
                    discovered.forEach { tv ->
                        val selected = host == tv.host && portText == tv.port.toString()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusRing(RoundedCornerShape(12.dp))
                                .clickable {
                                    host = tv.host
                                    portText = tv.port.toString()
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.Tv, contentDescription = null, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tv.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${tv.host}:${tv.port}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("TV IP") },
                        placeholder = { Text("192.168.1.42") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("phone_link_tv_host_input"),
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { input -> portText = input.filter { it.isDigit() }.take(5) },
                        label = { Text("Port") },
                        placeholder = { Text("54321") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phone_link_tv_port_input"),
                    )
                }

                OutlinedTextField(
                    value = pin,
                    onValueChange = { input -> pin = input.filter { it.isDigit() }.take(6) },
                    label = { Text("6-Digit PIN on TV") },
                    placeholder = { Text("123456") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_link_tv_pin_input"),
                )

                if (!statusError.isNullOrBlank()) {
                    Text(
                        text = statusError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (didSucceed) {
                    Text(
                        text = "TV authorized! Photos are syncing on your TV now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendToTv(host, parsedPort, cleanPin) },
                enabled = canSubmit,
                modifier = Modifier
                    .tvFocusRing(RoundedCornerShape(50))
                    .testTag("phone_link_tv_send_btn"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (didSucceed) "Send Again" else "Approve & Send")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
            ) {
                Text(if (didSucceed) "Done" else "Cancel")
            }
        },
    )
}
