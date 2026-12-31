package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.logic.GalleryLogic
import com.example.data.update.AppUpdateState
import com.example.data.update.ReleaseInfo
import com.example.data.update.UpdateSettings
import com.example.ui.components.tvFocusRing
import com.example.ui.theme.LocalIsSetizen
import com.example.ui.theme.setizenGlass

@Composable
fun AppUpdateDialog(
    currentVersion: String,
    factoryRepoSlug: String,
    settings: UpdateSettings,
    updateState: AppUpdateState,
    onUpdateSettings: (UpdateSettings) -> Unit,
    onCheckNow: () -> Unit,
    onStartDownload: (ReleaseInfo) -> Unit,
    onCancelDownload: (ReleaseInfo?) -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallReady: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isSetizen = LocalIsSetizen.current
    var showSourceEditor by remember { mutableStateOf(settings.useCustomRepo) }
    var customRepoDraft by remember(settings.customRepoSlug) { mutableStateOf(settings.customRepoSlug) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surface,
            tonalElevation = if (isSetizen) 0.dp else 6.dp,
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(0.92f)
                .setizenGlass(shape = RoundedCornerShape(24.dp), tintAlpha = 0.68f),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Updates", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Installed: v$currentVersion · Source: ${if (settings.isUsingFactory) "Factory" else "Manual"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.tvFocusRing().testTag("update_dialog_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                // Active Status Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (isSetizen) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .setizenGlass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.42f),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (updateState) {
                            is AppUpdateState.Idle -> {
                                Text(
                                    "Tap \"Check for Updates\" to compare against the latest GitHub Release in ${settings.activeRepoSlug}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            is AppUpdateState.Checking -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                    Text("Checking ${settings.activeRepoSlug}…", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            is AppUpdateState.UpToDate -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("You're up to date!", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            updateState.checkedTag?.let { "Latest release: $it · ${updateState.repoSlug}" }
                                                ?: "No newer release published yet in ${updateState.repoSlug}.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            is AppUpdateState.UpdateAvailable -> {
                                val rel = updateState.release
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("Update Available: ${rel.tagName}", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            buildString {
                                                append(rel.apkName)
                                                if (rel.apkSizeBytes > 0L) append(" · ${GalleryLogic.formatFileSize(rel.apkSizeBytes)}")
                                                if (rel.publishedAt.isNotBlank()) append(" · ${rel.publishedAt}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    rel.body.take(700),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (rel.expectedSha256 != null || rel.sha256AssetUrl != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text("SHA-256 verification enabled", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Button(
                                    onClick = { onStartDownload(rel) },
                                    modifier = Modifier.fillMaxWidth().tvFocusRing().testTag("update_now_button"),
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Update Now")
                                }
                            }
                            is AppUpdateState.Downloading -> {
                                Text(updateState.statusLabel, style = MaterialTheme.typography.titleSmall)
                                val frac = updateState.progress
                                if (frac != null) {
                                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                                    Text(
                                        "${(frac * 100).toInt()}% · ${GalleryLogic.formatFileSize(updateState.downloadedBytes)} / ${GalleryLogic.formatFileSize(updateState.totalBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Text(
                                        GalleryLogic.formatFileSize(updateState.downloadedBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = { onCancelDownload(updateState.release) },
                                    modifier = Modifier.tvFocusRing().testTag("update_cancel_button"),
                                ) {
                                    Text("Cancel download")
                                }
                            }
                            is AppUpdateState.PermissionRequired -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("Allow Install Unknown Apps", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Enable this one-time Android setting for Signage, then return to install ${updateState.release.tagName}.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onOpenInstallPermission,
                                        modifier = Modifier.weight(1f).tvFocusRing().testTag("update_open_permission_btn"),
                                    ) {
                                        Text("Open Settings")
                                    }
                                    OutlinedButton(
                                        onClick = onInstallReady,
                                        modifier = Modifier.weight(1f).tvFocusRing().testTag("update_retry_install_btn"),
                                    ) {
                                        Text("Install Now")
                                    }
                                }
                            }
                            is AppUpdateState.ReadyToInstall -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        "${updateState.release.tagName} is downloaded and verified. Your account, theme & Drive setup stay intact.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Button(
                                    onClick = onInstallReady,
                                    modifier = Modifier.fillMaxWidth().tvFocusRing().testTag("update_install_ready_btn"),
                                ) {
                                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Launch Installer")
                                }
                            }
                            is AppUpdateState.Error -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(updateState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // Update Source Switch: Factory Default vs Manual Custom Repo
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Update Source", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !settings.useCustomRepo,
                                onClick = {
                                    showSourceEditor = false
                                    onUpdateSettings(settings.copy(useCustomRepo = false))
                                },
                                label = { Text("Factory") },
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("update_source_factory"),
                            )
                            FilterChip(
                                selected = settings.useCustomRepo,
                                onClick = {
                                    showSourceEditor = true
                                    onUpdateSettings(settings.copy(useCustomRepo = true))
                                },
                                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Manual") },
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("update_source_manual"),
                            )
                        }
                    }

                    if (!showSourceEditor && !settings.useCustomRepo) {
                        Text(
                            "Built-in repository: $factoryRepoSlug",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        OutlinedTextField(
                            value = customRepoDraft,
                            onValueChange = { customRepoDraft = it },
                            label = { Text("Custom GitHub repo (owner/repo)") },
                            placeholder = { Text("1712Nitin/Signages") },
                            singleLine = true,
                            isError = customRepoDraft.isNotBlank() && !UpdateSettings.isValidRepoSlug(customRepoDraft),
                            modifier = Modifier.fillMaxWidth().testTag("update_custom_repo_input"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val normalized = UpdateSettings.normalizeRepoSlug(customRepoDraft)
                                    onUpdateSettings(settings.copy(useCustomRepo = true, customRepoSlug = normalized))
                                },
                                enabled = UpdateSettings.isValidRepoSlug(customRepoDraft),
                                modifier = Modifier.tvFocusRing().testTag("update_save_custom_repo"),
                            ) {
                                Text("Save Repo")
                            }
                            TextButton(
                                onClick = {
                                    customRepoDraft = ""
                                    showSourceEditor = false
                                    onUpdateSettings(settings.copy(useCustomRepo = false, customRepoSlug = ""))
                                },
                                modifier = Modifier.tvFocusRing().testTag("update_reset_factory"),
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset to Factory")
                            }
                        }
                    }
                }

                // Auto-check toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Check automatically once a day", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Shows a subtle badge on Library when a newer release exists",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.autoCheckUpdates,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoCheckUpdates = it)) },
                        modifier = Modifier.testTag("update_auto_check_switch"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer action button
                val busy = updateState is AppUpdateState.Checking || updateState is AppUpdateState.Downloading
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) {
                        Text("Close")
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onCheckNow,
                        enabled = !busy,
                        modifier = Modifier.tvFocusRing().testTag("check_updates_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check for Updates")
                    }
                }
            }
        }
    }
}
