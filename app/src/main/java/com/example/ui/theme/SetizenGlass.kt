package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SetizenConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class SetizenWallpaperPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val drawableRes: Int,
)

val SetizenWallpaperPresets = listOf(
    SetizenWallpaperPreset(
        id = "neon_city",
        title = "Neon Skyline",
        subtitle = "Electric cyan & rain reflections",
        drawableRes = R.drawable.img_setizen_neon_city,
    ),
    SetizenWallpaperPreset(
        id = "synth_horizon",
        title = "Synth Horizon",
        subtitle = "Magenta twilight over obsidian dunes",
        drawableRes = R.drawable.img_setizen_synth_horizon,
    ),
    SetizenWallpaperPreset(
        id = "holo_grid",
        title = "Holo Grid",
        subtitle = "Prismatic lattice in deep void",
        drawableRes = R.drawable.img_setizen_holo_grid,
    ),
)

@Immutable
data class SetizenBackdropState(
    val sharpBitmap: ImageBitmap? = null,
    val blurredBitmap: ImageBitmap? = null,
    val rootSize: IntSize = IntSize.Zero,
    val dimOpacity: Float = 0.56f,
    val ambientMotionEnabled: Boolean = true,
)

val LocalSetizenBackdrop = compositionLocalOf { SetizenBackdropState() }

suspend fun loadSetizenWallpaperBitmap(
    context: Context,
    config: SetizenConfig,
    maxEdgePx: Int = 1440,
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        val customFile = config.customWallpaperPath?.let { File(it) }
        val useCustom = config.wallpaperPresetId == "custom" && customFile != null && customFile.exists()
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (useCustom) {
            BitmapFactory.decodeFile(customFile!!.absolutePath, boundsOpts)
        } else {
            val preset = SetizenWallpaperPresets.firstOrNull { it.id == config.wallpaperPresetId }
                ?: SetizenWallpaperPresets.first()
            BitmapFactory.decodeResource(context.resources, preset.drawableRes, boundsOpts)
        }

        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > maxEdgePx) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        if (useCustom) {
            BitmapFactory.decodeFile(customFile!!.absolutePath, decodeOpts)
        } else {
            val preset = SetizenWallpaperPresets.firstOrNull { it.id == config.wallpaperPresetId }
                ?: SetizenWallpaperPresets.first()
            BitmapFactory.decodeResource(context.resources, preset.drawableRes, decodeOpts)
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Fast real multi-pass box blur on a downsampled bitmap so frosted glass panels
 * sample actual blurred wallpaper pixels on EVERY Android version (API 24-36+).
 */
suspend fun buildBlurredBackdropBitmap(
    source: Bitmap,
    blurRadiusDp: Float,
): Bitmap = withContext(Dispatchers.Default) {
    val targetW = (source.width / 4).coerceIn(120, 360)
    val targetH = ((source.height.toFloat() / source.width.coerceAtLeast(1)) * targetW)
        .roundToInt()
        .coerceIn(120, 480)
    val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        .copy(Bitmap.Config.ARGB_8888, true)

    val radius = (blurRadiusDp / 2.2f).roundToInt().coerceIn(2, 16)
    val pixels = IntArray(targetW * targetH)
    val temp = IntArray(targetW * targetH)
    scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)

    repeat(3) {
        boxBlurHorizontal(pixels, temp, targetW, targetH, radius)
        boxBlurVertical(temp, pixels, targetW, targetH, radius)
    }

    scaled.setPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
    scaled
}

private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val div = r * 2 + 1
    for (y in 0 until h) {
        val row = y * w
        var rs = 0
        var gs = 0
        var bs = 0
        for (i in -r..r) {
            val px = src[row + i.coerceIn(0, w - 1)]
            rs += (px shr 16) and 0xFF
            gs += (px shr 8) and 0xFF
            bs += px and 0xFF
        }
        for (x in 0 until w) {
            dst[row + x] = (0xFF shl 24) or ((rs / div) shl 16) or ((gs / div) shl 8) or (bs / div)
            val addPx = src[row + (x + r + 1).coerceIn(0, w - 1)]
            val remPx = src[row + (x - r).coerceIn(0, w - 1)]
            rs += ((addPx shr 16) and 0xFF) - ((remPx shr 16) and 0xFF)
            gs += ((addPx shr 8) and 0xFF) - ((remPx shr 8) and 0xFF)
            bs += (addPx and 0xFF) - (remPx and 0xFF)
        }
    }
}

private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val div = r * 2 + 1
    for (x in 0 until w) {
        var rs = 0
        var gs = 0
        var bs = 0
        for (i in -r..r) {
            val px = src[i.coerceIn(0, h - 1) * w + x]
            rs += (px shr 16) and 0xFF
            gs += (px shr 8) and 0xFF
            bs += px and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = (0xFF shl 24) or ((rs / div) shl 16) or ((gs / div) shl 8) or (bs / div)
            val addPx = src[(y + r + 1).coerceIn(0, h - 1) * w + x]
            val remPx = src[(y - r).coerceIn(0, h - 1) * w + x]
            rs += ((addPx shr 16) and 0xFF) - ((remPx shr 16) and 0xFF)
            gs += ((addPx shr 8) and 0xFF) - ((remPx shr 8) and 0xFF)
            bs += (addPx and 0xFF) - (remPx and 0xFF)
        }
    }
}

@Composable
fun SetizenWallpaperHost(
    enabled: Boolean,
    config: SetizenConfig,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!enabled) {
        Box(modifier = modifier.fillMaxSize(), content = content)
        return
    }

    val context = LocalContext.current
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    val bitmaps by produceState<Pair<ImageBitmap?, ImageBitmap?>>(
        initialValue = null to null,
        key1 = config.wallpaperPresetId,
        key2 = config.customWallpaperPath,
        key3 = config.blurRadiusDp,
    ) {
        val sharp = loadSetizenWallpaperBitmap(context, config)
        val blurred = sharp?.let { buildBlurredBackdropBitmap(it, config.blurRadiusDp) }
        value = sharp?.asImageBitmap() to blurred?.asImageBitmap()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "setizen_ambient")
    val sheenProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sheen",
    )

    val backdropState = remember(bitmaps, rootSize, config.dimOpacity, config.ambientMotionEnabled) {
        SetizenBackdropState(
            sharpBitmap = bitmaps.first,
            blurredBitmap = bitmaps.second,
            rootSize = rootSize,
            dimOpacity = config.dimOpacity,
            ambientMotionEnabled = config.ambientMotionEnabled,
        )
    }

    CompositionLocalProvider(LocalSetizenBackdrop provides backdropState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(SetizenVoid)
                .onGloballyPositioned { rootSize = it.size },
        ) {
            val sharp = bitmaps.first
            if (sharp != null) {
                Image(
                    bitmap = sharp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurRadiusDp > 20f) {
                                // Subtle ambient depth soften when extreme blur requested on API 31+
                                Modifier.graphicsLayer {
                                    val r = (config.blurRadiusDp - 18f) * 0.35f
                                    renderEffect = RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP)
                                        .asComposeRenderEffect()
                                }
                            } else Modifier
                        ),
                )
            }

            // Configurable obsidian contrast dim scrim + subtle neon atmospheric tint
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF040711).copy(alpha = (config.dimOpacity + 0.10f).coerceIn(0f, 0.92f)),
                                Color(0xFF070914).copy(alpha = config.dimOpacity.coerceIn(0f, 0.88f)),
                                Color(0xFF090514).copy(alpha = (config.dimOpacity + 0.14f).coerceIn(0f, 0.94f)),
                            )
                        )
                    )
            )

            // Subtle animated cyberpunk ambient sheen & edge glow
            if (config.ambientMotionEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val glowX = size.width * (0.15f + sheenProgress * 0.7f)
                    val glowY = size.height * (0.20f + (1f - sheenProgress) * 0.2f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                SetizenCyan.copy(alpha = 0.09f),
                                Color.Transparent,
                            ),
                            center = Offset(glowX, glowY),
                            radius = size.maxDimension * 0.45f,
                        ),
                        radius = size.maxDimension * 0.45f,
                        center = Offset(glowX, glowY),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                SetizenMagenta.copy(alpha = 0.07f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width - glowX * 0.8f, size.height * 0.82f),
                            radius = size.maxDimension * 0.42f,
                        ),
                        radius = size.maxDimension * 0.42f,
                        center = Offset(size.width - glowX * 0.8f, size.height * 0.82f),
                    )
                }
            }

            content()
        }
    }
}

/**
 * True frosted glassmorphism modifier for Setizen mode.
 * Draws the exact screen-aligned slice of the real blurred wallpaper behind the surface,
 * layered with dark translucent obsidian glass tint, specular cyan->violet edge stroke,
 * and subtle top sheen highlight. Falls back cleanly (no-op) outside Setizen mode.
 */
fun Modifier.setizenGlass(
    shape: Shape = RoundedCornerShape(18.dp),
    tintAlpha: Float = 0.46f,
    highlightAccent: Color = SetizenCyan,
    secondaryAccent: Color = SetizenViolet,
    borderAlpha: Float = 0.48f,
    forceEnable: Boolean = false,
): Modifier = composed {
    val isSetizen = LocalIsSetizen.current || forceEnable
    if (!isSetizen) return@composed this

    val backdrop = LocalSetizenBackdrop.current
    var positionInRoot by remember { mutableStateOf(Offset.Zero) }

    this
        .clip(shape)
        .onGloballyPositioned { coords ->
            positionInRoot = coords.positionInRoot()
        }
        .drawWithContent {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clipPath = Path().apply { addOutline(outline) }

            clipPath(clipPath) {
                // 1. Sample real blurred wallpaper aligned to this panel's root coordinates
                val blurred = backdrop.blurredBitmap
                val rootW = backdrop.rootSize.width
                val rootH = backdrop.rootSize.height
                if (blurred != null && rootW > 0 && rootH > 0) {
                    val bmpAspect = blurred.width.toFloat() / blurred.height.coerceAtLeast(1)
                    val rootAspect = rootW.toFloat() / rootH.coerceAtLeast(1)
                    val drawW: Float
                    val drawH: Float
                    if (bmpAspect > rootAspect) {
                        drawH = rootH.toFloat()
                        drawW = drawH * bmpAspect
                    } else {
                        drawW = rootW.toFloat()
                        drawH = drawW / bmpAspect
                    }
                    val cropOffsetX = (rootW - drawW) / 2f
                    val cropOffsetY = (rootH - drawH) / 2f
                    drawImage(
                        image = blurred,
                        dstOffset = IntOffset(
                            (cropOffsetX - positionInRoot.x).roundToInt(),
                            (cropOffsetY - positionInRoot.y).roundToInt(),
                        ),
                        dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                    )
                }

                // 2. Dark obsidian translucent glass tint (NOT a fake milky white tile)
                drawRect(
                    color = SetizenGlassTint.copy(alpha = tintAlpha.coerceIn(0.24f, 0.85f))
                )

                // 3. Subtle diagonal specular glass sheen
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent,
                            highlightAccent.copy(alpha = 0.05f),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    )
                )
            }

            // 4. Foreground content
            drawContent()

            // 5. Crisp directional specular neon rim border matching exact shape outline
            drawOutline(
                outline = outline,
                brush = Brush.linearGradient(
                    colors = listOf(
                        highlightAccent.copy(alpha = borderAlpha),
                        Color.White.copy(alpha = borderAlpha * 0.45f),
                        secondaryAccent.copy(alpha = borderAlpha * 0.8f),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    tint: Color = SetizenCyan,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val b1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val b2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(560, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val b3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3",
    )
    val b4 by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "b4",
    )

    val heights = if (isPlaying) listOf(b1, b2, b3, b4) else listOf(0.28f, 0.42f, 0.3f, 0.22f)
    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16f * frac).dp.coerceAtLeast(3.dp))
                    .clip(RoundedCornerShape(2.dp))
                    .background(tint)
            )
        }
    }
}
