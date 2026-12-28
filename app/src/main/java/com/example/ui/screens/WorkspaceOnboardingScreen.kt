package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.tvFocusRing

@Composable
fun WorkspaceOnboardingScreen(
    userEmail: String,
    isBusy: Boolean,
    errorMessage: String?,
    onCreateWorkspace: (name: String, pin: String) -> Unit,
    onJoinWorkspace: (inviteCode: String) -> Unit,
    onClearError: () -> Unit,
    onSignOut: () -> Unit,
) {
    var createMode by remember { mutableStateOf(true) }
    var familyName by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val shownError = localError ?: errorMessage

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Set up your Family Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Signed in as $userEmail",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = createMode,
                        onClick = { createMode = true; localError = null; onClearError() },
                        label = { Text("Create Family") },
                        leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(10.dp)).testTag("onboarding_create_tab"),
                    )
                    FilterChip(
                        selected = !createMode,
                        onClick = { createMode = false; localError = null; onClearError() },
                        label = { Text("Join with Code") },
                        leadingIcon = { Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(10.dp)).testTag("onboarding_join_tab"),
                    )
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (createMode) {
                            Text(
                                text = "Creates a lightweight metadata-only library to sync album names, favorites, and folder links. Photos stay in Google Drive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = familyName,
                                onValueChange = { familyName = it; localError = null },
                                label = { Text("Family library name") },
                                placeholder = { Text("e.g., The Sharma Family") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("workspace_name_input"),
                            )
                            OutlinedTextField(
                                value = pin,
                                onValueChange = { raw ->
                                    if (raw.length <= 4 && raw.all { it.isDigit() }) {
                                        pin = raw; localError = null
                                    }
                                },
                                label = { Text("4-digit Organizer PIN") },
                                supportingText = { Text("Required before editing albums, folders, or hiding items.") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("workspace_pin_input"),
                            )
                            OutlinedTextField(
                                value = confirmPin,
                                onValueChange = { raw ->
                                    if (raw.length <= 4 && raw.all { it.isDigit() }) {
                                        confirmPin = raw; localError = null
                                    }
                                },
                                label = { Text("Confirm 4-digit PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("workspace_pin_confirm_input"),
                            )

                            if (!shownError.isNullOrBlank()) {
                                Text(shownError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }

                            Button(
                                onClick = {
                                    when {
                                        familyName.trim().isEmpty() -> localError = "Enter a family library name."
                                        pin.length != 4 -> localError = "Enter a 4-digit Organizer PIN."
                                        pin != confirmPin -> localError = "Both PIN entries must match."
                                        else -> onCreateWorkspace(familyName.trim(), pin)
                                    }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.fillMaxWidth().height(50.dp).tvFocusRing(RoundedCornerShape(50)).testTag("create_workspace_button"),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Create Family Library")
                            }
                        } else {
                            Text(
                                text = "Ask your family organizer for the invite code (for example, KF7A9C2E) to connect to the shared library.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = inviteCode,
                                onValueChange = { inviteCode = it.uppercase().take(16); localError = null },
                                label = { Text("Invite code") },
                                placeholder = { Text("KF7A9C2E") },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("join_invite_code_input"),
                            )

                            if (!shownError.isNullOrBlank()) {
                                Text(shownError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }

                            Button(
                                onClick = {
                                    if (inviteCode.trim().length < 6) localError = "Enter the family invite code."
                                    else onJoinWorkspace(inviteCode.trim())
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.fillMaxWidth().height(50.dp).tvFocusRing(RoundedCornerShape(50)).testTag("join_workspace_button"),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Join Family Library")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.tvFocusRing().testTag("onboarding_sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign out")
                }
            }
        }
    }
}
