package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.data.model.FamilyWorkspaceDoc
import com.example.ui.components.tvFocusRing

@Composable
fun SwitchArchiveDialog(
    workspaces: List<FamilyWorkspaceDoc>,
    activeWorkspaceId: String?,
    currentUserId: String,
    onSwitchTo: (String) -> Unit,
    onJoinWithCode: () -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
        title = { Text("Family Archives") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                workspaces.forEach { ws ->
                    val isActive = ws.docId == activeWorkspaceId
                    val isOwner = ws.ownerUid == currentUserId
                    Surface(
                        onClick = {
                            if (!isActive) onSwitchTo(ws.docId)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(14.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ws.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${if (isOwner) "Creator" else "Member"} · ${ws.memberUids.size} member(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isActive) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Active",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.size(4.dp))
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onJoinWithCode()
                    },
                    modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(50)).testTag("archive_dialog_join_btn"),
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Join Another with Code")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCreateNew()
                    },
                    modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(50)).testTag("archive_dialog_create_btn"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Create New Archive")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing(RoundedCornerShape(50))) {
                Text("Close")
            }
        },
    )
}

@Composable
fun JoinArchiveDialog(
    isBusy: Boolean,
    errorMessage: String?,
    onJoin: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Family Archive") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter the invite code shared by your family organizer (e.g., KF7A9C2E).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' }.take(16) },
                    label = { Text("Invite code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("join_archive_code_input"),
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = !isBusy && code.replace("-", "").length >= 6,
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("join_archive_confirm_btn"),
            ) {
                Text(if (isBusy) "Joining…" else "Join")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing(RoundedCornerShape(50))) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun CreateArchiveDialog(
    isBusy: Boolean,
    errorMessage: String?,
    onCreate: (name: String, pin: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    val valid = name.trim().isNotEmpty() && pin.length == 4 && pin.all { it.isDigit() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Family Archive") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Archive name") },
                    placeholder = { Text("e.g., Singh Family") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_archive_name_input"),
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("4-digit Organizer PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("create_archive_pin_input"),
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, pin) },
                enabled = !isBusy && valid,
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("create_archive_confirm_btn"),
            ) {
                Text(if (isBusy) "Creating…" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing(RoundedCornerShape(50))) {
                Text("Cancel")
            }
        },
    )
}

private const val DELETE_CONFIRM_WORD = "NITIN"

@Composable
fun DeleteArchiveSafetyDialog(
    workspaceName: String,
    isBusy: Boolean,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    val matches = typed.trim() == DELETE_CONFIRM_WORD

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text("Delete \"$workspaceName\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "This permanently deletes this Family Archive's workspace, invite code, custom albums, and flags from Firestore. Your Google Drive photos, videos, and songs remain completely untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "For safety, type $DELETE_CONFIRM_WORD below to confirm deletion:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(16) },
                    label = { Text("Type $DELETE_CONFIRM_WORD") },
                    placeholder = { Text(DELETE_CONFIRM_WORD) },
                    singleLine = true,
                    isError = typed.isNotEmpty() && !matches,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth().testTag("delete_archive_confirm_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !isBusy && matches,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("delete_archive_confirm_btn"),
            ) {
                Text(if (isBusy) "Deleting…" else "Delete Archive")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing(RoundedCornerShape(50))) {
                Text("Cancel")
            }
        },
    )
}

