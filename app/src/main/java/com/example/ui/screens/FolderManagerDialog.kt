package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ConnectedFolder
import com.example.data.model.FolderDiagnostic
import com.example.data.model.FolderRole
import com.example.data.model.SharedFolderCandidate
import com.example.ui.components.copyToClipboard
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.components.sharePlainText
import com.example.ui.components.tvFocusRing

@Composable
fun FolderManagerDialog(
    connectedFolders: List<ConnectedFolder>,
    diagnostics: List<FolderDiagnostic>,
    candidates: List<SharedFolderCandidate>,
    sharedTab: Boolean,
    isLoadingCandidates: Boolean,
    candidateError: String?,
    inviteCode: String?,
    workspaceName: String,
    initialFolderRole: FolderRole = FolderRole.MEDIA,
    onConnectInput: (String, FolderRole) -> Unit,
    onConnectCandidate: (SharedFolderCandidate, FolderRole) -> Unit,
    onDisconnectFolder: (String) -> Unit,
    onSwitchCandidateTab: (sharedOnly: Boolean) -> Unit,
    onRefreshSync: () -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var linkInput by remember { mutableStateOf("") }
    var selectedRole by remember(initialFolderRole) { mutableStateOf(initialFolderRole) }
    val diagMap = remember(diagnostics) { diagnostics.associateBy { it.id } }
    val connectedIds = remember(connectedFolders) { connectedFolders.map { it.id }.toSet() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(0.94f)
                .padding(vertical = 24.dp),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Drive Folders", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Organizer PIN required to add or remove folders",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.tvFocusRing().testTag("folder_manager_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Paste link or folder ID
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Connect by link or ID", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = selectedRole == FolderRole.MEDIA,
                                        onClick = { selectedRole = FolderRole.MEDIA },
                                        leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Photos & Videos") },
                                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("folder_role_media"),
                                    )
                                    FilterChip(
                                        selected = selectedRole == FolderRole.MUSIC,
                                        onClick = { selectedRole = FolderRole.MUSIC },
                                        leadingIcon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Music Only") },
                                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("folder_role_music"),
                                    )
                                }
                                OutlinedTextField(
                                    value = linkInput,
                                    onValueChange = { linkInput = it },
                                    placeholder = { Text("Paste Google Drive folder link…") },
                                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("folder_link_input"),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (linkInput.isNotBlank()) {
                                                onConnectInput(linkInput, selectedRole)
                                                linkInput = ""
                                            }
                                        },
                                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("connect_folder_button"),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (selectedRole == FolderRole.MUSIC) "Add Music" else "Connect")
                                    }
                                    OutlinedButton(
                                        onClick = onRefreshSync,
                                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("resync_drive_button"),
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Rescan")
                                    }
                                }
                            }
                        }
                    }

                    // 2. Family invite code box
                    if (!inviteCode.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Family Invite Code", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                        Text(inviteCode, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                    }
                                    IconButton(
                                        onClick = {
                                            context.copyToClipboard("Kinsfolk invite code", inviteCode)
                                            onNotify("Copied invite code $inviteCode")
                                        },
                                        modifier = Modifier.tvFocusRing().testTag("copy_invite_code_btn"),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy invite code")
                                    }
                                    IconButton(
                                        onClick = {
                                            context.sharePlainText(
                                                "Join $workspaceName on Kinsfolk",
                                                "Join our family gallery \"$workspaceName\" in Kinsfolk using invite code: $inviteCode"
                                            )
                                        },
                                        modifier = Modifier.tvFocusRing().testTag("share_invite_code_btn"),
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share invite code")
                                    }
                                }
                            }
                        }
                    }

                    // 3. Connected folders with diagnostics
                    item {
                        Text(
                            "Connected Folders (${connectedFolders.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (connectedFolders.isEmpty()) {
                        item {
                            Text(
                                "No folders connected yet. Paste a folder link above or browse Shared with me below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(connectedFolders.distinctBy { it.id }, key = { "connected_${it.id}" }) { folder ->
                            val diag = diagMap[folder.id]
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (diag?.error != null) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = when {
                                            diag?.error != null -> Icons.Rounded.WarningAmber
                                            folder.folderRole == FolderRole.MUSIC -> Icons.Rounded.LibraryMusic
                                            else -> Icons.Rounded.Folder
                                        },
                                        contentDescription = null,
                                        tint = if (diag?.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val roleLabel = if (folder.folderRole == FolderRole.MUSIC) "Music only · " else ""
                                        if (diag?.error != null) {
                                            Text(diag.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                        } else if (diag != null) {
                                            Text(
                                                "${roleLabel}${diag.fileCount} files · ${diag.subfolderCount} subfolders",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        } else if (folder.folderRole == FolderRole.MUSIC) {
                                            Text(
                                                "Music only",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            context.openSafeHttpsUrl("https://drive.google.com/drive/folders/${folder.id}")
                                        },
                                        modifier = Modifier.tvFocusRing(),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open in Google Drive")
                                    }
                                    IconButton(
                                        onClick = { onDisconnectFolder(folder.id) },
                                        modifier = Modifier.tvFocusRing().testTag("disconnect_folder_${folder.id}"),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Disconnect folder", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    // 4. Browse Drive candidates
                    item {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = sharedTab,
                                onClick = { onSwitchCandidateTab(true) },
                                label = { Text("Shared with me") },
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                            )
                            FilterChip(
                                selected = !sharedTab,
                                onClick = { onSwitchCandidateTab(false) },
                                label = { Text("My Drive") },
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                            )
                        }
                    }

                    if (isLoadingCandidates) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        }
                    } else if (!candidateError.isNullOrBlank()) {
                        item {
                            Text(candidateError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    } else if (candidates.isEmpty()) {
                        item {
                            Text(
                                if (sharedTab) "No shared folders found in your Google Drive yet."
                                else "No folders found in My Drive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(candidates.distinctBy { it.id }, key = { "candidate_${it.id}" }) { cand ->
                            val already = cand.id in connectedIds
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cand.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(cand.ownerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (already) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Connected",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.padding(end = 8.dp),
                                        )
                                    } else {
                                        OutlinedButton(
                                            onClick = { onConnectCandidate(cand, selectedRole) },
                                            modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
                                        ) {
                                            Text(if (selectedRole == FolderRole.MUSIC) "Add Music" else "Add")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
