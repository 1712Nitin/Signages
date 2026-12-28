package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.copyToClipboard
import com.example.ui.components.tvFocusRing
import com.example.ui.theme.MonoFontFamily

@Composable
fun SetupGuideDialog(
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }

    val treeText = when (tab) {
        0 -> """
            Ananya's Drive (15 GB free)
            └── Shared Folder: "Ananya's Photos"
                ├── Goa Trip 2025/
                └── Birthday Dinner/

            Rohan's Drive (15 GB free)
            └── Shared Folder: "Rohan's Media"
                └── Diwali 2025/
        """.trimIndent()
        1 -> """
            Family Archive/
            ├── Dad/
            │   ├── Old Scans/
            │   └── Mountain Hike/
            └── Mom/
                └── Recipes & Notes/
        """.trimIndent()
        else -> """
            Family Trips/
            ├── Summer 2024/
            └── Wedding Highlights/
        """.trimIndent()
    }

    val steps = when (tab) {
        0 -> listOf(
            "Each family member keeps photos & videos in their own Google Drive (free 15 GB each).",
            "Share each folder as Viewer with the other family members' Gmail accounts.",
            "Enter the 4-digit Organizer PIN in Kinsfolk and connect each folder link once.",
            "Everyone in your family joins with the invite code and sees every photo together.",
        )
        1 -> listOf(
            "Create one root Family Archive folder in Google Drive.",
            "Add one subfolder per family member, then album subfolders inside each.",
            "Kinsfolk automatically detects the member name and album name from the folder structure.",
        )
        else -> listOf(
            "Create one folder per album or trip (for example, Wedding Highlights).",
            "Connect the folder in Kinsfolk—file owner names become the contributor labels.",
        )
    }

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
                .fillMaxWidth(0.92f)
                .padding(vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Family Setup Guide", style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onDismiss, modifier = Modifier.tvFocusRing().testTag("setup_guide_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }
                Text(
                    "Kinsfolk never stores photos or videos in Firebase. Everything stays permanently inside your family's Google Drive accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text("Own Drives") },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        label = { Text("Member → Album") },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                    )
                    FilterChip(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        label = { Text("Album Only") },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Text(
                        text = treeText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            context.copyToClipboard("Folder structure", treeText)
                            onNotify("Copied folder structure")
                        },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("setup_guide_copy_tree"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Structure")
                    }
                }

                Spacer(Modifier.height(16.dp))
                steps.forEachIndexed { idx, step ->
                    Row(modifier = Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(step, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
