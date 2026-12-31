package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.SetizenConfig
import com.example.ui.components.tvFocusRing
import com.example.ui.theme.SetizenCyan
import com.example.ui.theme.SetizenMagenta
import com.example.ui.theme.SetizenWallpaperHost
import com.example.ui.theme.SetizenWallpaperPresets
import com.example.ui.theme.setizenGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Setizen Cyberpunk Theme Studio:
 * - Choose from 3 built-in cyberpunk wallpapers or pick a custom photo via zero-permission Android Photo Picker.
 * - Tune wallpaper dim/contrast opacity, real frosted glass blur radius, and ambient motion glow.
 */
@Composable
fun SetizenStudioDialog(
    config: SetizenConfig,
    onUpdateConfig: (SetizenConfig) -> Unit,
    onApplySetizenTheme: () -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copyingCustom by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            copyingCustom = true
            val savedPath = withContext(Dispatchers.IO) {
                try {
                    val dest = File(context.filesDir, "setizen_wallpaper.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
                } catch (_: Exception) {
                    null
                }
            }
            copyingCustom = false
            if (savedPath != null) {
                onUpdateConfig(config.copy(wallpaperPresetId = "custom", customWallpaperPath = savedPath))
                onNotify("Custom Setizen wallpaper applied.")
            } else {
                onNotify("Could not read selected image.")
            }
        }
    }

    val customPreviewBitmap = remember(config.customWallpaperPath) {
        config.customWallpaperPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                try {
                    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
                    android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            } else null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0A0F1F),
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(listOf(SetizenCyan.copy(alpha = 0.65f), SetizenMagenta.copy(alpha = 0.45f))),
            ),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(0.94f)
                .padding(vertical = 20.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(SetizenCyan, SetizenMagenta))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF050812))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Setizen Studio",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFF0F6FF),
                        )
                        Text(
                            "Cyberpunk wallpapers & real frosted glassmorphism",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3C4),
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.tvFocusRing().testTag("setizen_studio_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFFF0F6FF))
                    }
                }

                // Live Glass Preview Window
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(18.dp)),
                ) {
                    SetizenWallpaperHost(enabled = true, config = config) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .setizenGlass(
                                        shape = RoundedCornerShape(18.dp),
                                        tintAlpha = 0.44f,
                                        forceEnable = true,
                                    )
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Wallpaper,
                                        contentDescription = null,
                                        tint = SetizenCyan,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            "Real Frosted Glass Preview",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color(0xFFF0F6FF),
                                        )
                                        Text(
                                            "Blur ${config.blurRadiusDp.roundToInt()}dp · Dim ${(config.dimOpacity * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SetizenCyan,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Built-in wallpaper presets grid
                Text(
                    "Wallpaper Backdrop",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFF0F6FF),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SetizenWallpaperPresets.forEach { preset ->
                        val selected = config.wallpaperPresetId == preset.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .tvFocusRing(RoundedCornerShape(14.dp))
                                .clickable {
                                    onUpdateConfig(config.copy(wallpaperPresetId = preset.id))
                                }
                                .padding(4.dp)
                                .testTag("setizen_preset_${preset.id}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.4f)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                Image(
                                    painter = painterResource(preset.drawableRes),
                                    contentDescription = preset.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(SetizenCyan.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.TopEnd,
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = SetizenCyan,
                                            modifier = Modifier.padding(6.dp).size(20.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                preset.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) SetizenCyan else Color(0xFF94A3C4),
                            )
                        }
                    }
                }

                // Custom device wallpaper picker (zero storage permission)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (customPreviewBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onUpdateConfig(config.copy(wallpaperPresetId = "custom"))
                                },
                        ) {
                            Image(
                                bitmap = customPreviewBitmap,
                                contentDescription = "Custom wallpaper",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (config.wallpaperPresetId == "custom") {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Active",
                                    tint = SetizenCyan,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(16.dp),
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !copyingCustom,
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusRing(RoundedCornerShape(50))
                            .testTag("setizen_pick_custom_wallpaper"),
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (copyingCustom) "Saving…" else "Choose Custom Wallpaper")
                    }
                }

                // Contrast Dim Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Backdrop Dim / Contrast", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF0F6FF))
                        Text("${(config.dimOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = SetizenCyan)
                    }
                    Slider(
                        value = config.dimOpacity,
                        onValueChange = { onUpdateConfig(config.copy(dimOpacity = it)) },
                        valueRange = 0.25f..0.82f,
                        modifier = Modifier.testTag("setizen_dim_slider"),
                    )
                }

                // Real Glass Blur Intensity Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Frosted Glass Blur", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF0F6FF))
                        Text("${config.blurRadiusDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall, color = SetizenCyan)
                    }
                    Slider(
                        value = config.blurRadiusDp,
                        onValueChange = { onUpdateConfig(config.copy(blurRadiusDp = it)) },
                        valueRange = 6f..30f,
                        modifier = Modifier.testTag("setizen_blur_slider"),
                    )
                }

                // Ambient motion glow toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ambient Motion Glow", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF0F6FF))
                        Text(
                            "Soft animated cyan & magenta light sweep",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3C4),
                        )
                    }
                    Switch(
                        checked = config.ambientMotionEnabled,
                        onCheckedChange = { onUpdateConfig(config.copy(ambientMotionEnabled = it)) },
                        modifier = Modifier.testTag("setizen_motion_switch"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            onApplySetizenTheme()
                            onDismiss()
                        },
                        modifier = Modifier
                            .tvFocusRing(RoundedCornerShape(50))
                            .testTag("setizen_apply_button"),
                    ) {
                        Text("Apply Setizen")
                    }
                }
            }
        }
    }
}
