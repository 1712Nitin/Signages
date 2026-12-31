package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SetizenConfig

enum class ThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    SETIZEN("Setizen");

    companion object {
        fun fromStored(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

val LocalIsSetizen = compositionLocalOf { false }
val LocalSetizenConfig = compositionLocalOf { SetizenConfig() }

// Pure Google Photos Light Mode tokens
val GoogleBlueLight = Color(0xFF1A73E8)
val GoogleBlueContainerLight = Color(0xFFD2E3FC)
val OnGoogleBlueContainerLight = Color(0xFF041E49)
val LightCanvas = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF8F9FA)
val LightSurfaceVariant = Color(0xFFF1F3F4)
val LightInk = Color(0xFF1F1F1F)
val LightInkMuted = Color(0xFF5F6368)
val LightOutline = Color(0xFFDADCE0)
val LightOutlineSubtle = Color(0xFFE0E3E7)

// Pure Google Photos Dark Mode tokens
val GoogleBlueDark = Color(0xFF8AB4F8)
val GoogleBlueContainerDark = Color(0xFF004A77)
val OnGoogleBlueContainerDark = Color(0xFFC2E7FF)
val DarkCanvas = Color(0xFF131314)
val DarkSurface = Color(0xFF1E1F20)
val DarkSurfaceVariant = Color(0xFF282A2C)
val DarkInk = Color(0xFFE3E3E3)
val DarkInkMuted = Color(0xFF9AA0A6)
val DarkOutline = Color(0xFF3C4043)
val DarkOutlineSubtle = Color(0xFF2F3133)

// Setizen Cyberpunk Dark Mode tokens
val SetizenVoid = Color(0xFF06070D)
val SetizenGlassTint = Color(0xFF0B1021)
val SetizenCyan = Color(0xFF00F0FF)
val SetizenMagenta = Color(0xFFFF2E97)
val SetizenViolet = Color(0xFF9D4EDD)
val SetizenIce = Color(0xFFF0F6FF)
val SetizenSlate = Color(0xFF94A3C4)

private val LightColorScheme = lightColorScheme(
    primary = GoogleBlueLight,
    onPrimary = Color.White,
    primaryContainer = GoogleBlueContainerLight,
    onPrimaryContainer = OnGoogleBlueContainerLight,
    secondary = Color(0xFF4285F4),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F0FE),
    onSecondaryContainer = Color(0xFF174EA6),
    tertiary = Color(0xFF188038),
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightCanvas,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE8EAED),
    surfaceContainerHighest = Color(0xFFDDE1E6),
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = Color(0xFFD93025),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFFA50E0E),
)

private val DarkColorScheme = darkColorScheme(
    primary = GoogleBlueDark,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = GoogleBlueContainerDark,
    onPrimaryContainer = OnGoogleBlueContainerDark,
    secondary = Color(0xFF669DF6),
    onSecondary = Color(0xFF062E6F),
    secondaryContainer = Color(0xFF1F3659),
    onSecondaryContainer = Color(0xFFD2E3FC),
    tertiary = Color(0xFF81C995),
    onTertiary = Color(0xFF0D4420),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkCanvas,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = Color(0xFF0E0E0F),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF333537),
    surfaceContainerHighest = Color(0xFF3E4042),
    outline = DarkOutline,
    outlineVariant = DarkOutlineSubtle,
    error = Color(0xFFF28B82),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF5C1D1A),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val SetizenColorScheme = darkColorScheme(
    primary = SetizenCyan,
    onPrimary = Color(0xFF04141D),
    primaryContainer = Color(0xFF083247),
    onPrimaryContainer = Color(0xFFB8FBFF),
    secondary = SetizenMagenta,
    onSecondary = Color(0xFF280015),
    secondaryContainer = Color(0xFF420E2E),
    onSecondaryContainer = Color(0xFFFFC8E4),
    tertiary = SetizenViolet,
    onTertiary = Color(0xFF1A072E),
    tertiaryContainer = Color(0xFF2D144B),
    onTertiaryContainer = Color(0xFFEBD4FF),
    background = SetizenVoid,
    onBackground = SetizenIce,
    surface = Color(0xFF0B1021),
    onSurface = SetizenIce,
    surfaceVariant = Color(0xFF141C33),
    onSurfaceVariant = SetizenSlate,
    surfaceContainerLowest = Color(0xFF05070C),
    surfaceContainerLow = Color(0xB80B1021),
    surfaceContainer = Color(0xCC111930),
    surfaceContainerHigh = Color(0xDD182240),
    surfaceContainerHighest = Color(0xEE1F2B4E),
    outline = Color(0x5500F0FF),
    outlineVariant = Color(0x337CEBFF),
    error = Color(0xFFFF5C8A),
    onError = Color(0xFF2D000F),
    errorContainer = Color(0xFF4B0D24),
    onErrorContainer = Color(0xFFFFD6E3),
)

val DisplayFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val BodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
)

val MonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
)

val KinsfolkTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

val SetizenTypography = KinsfolkTypography.copy(
    displayLarge = KinsfolkTypography.displayLarge.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold),
    headlineLarge = KinsfolkTypography.headlineLarge.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
    headlineMedium = KinsfolkTypography.headlineMedium.copy(letterSpacing = 0.9.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = KinsfolkTypography.headlineSmall.copy(letterSpacing = 0.7.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = KinsfolkTypography.titleLarge.copy(letterSpacing = 0.6.sp, fontWeight = FontWeight.Bold),
    labelSmall = KinsfolkTypography.labelSmall.copy(letterSpacing = 0.7.sp),
)

val KinsfolkShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KinsfolkTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    setizenConfig: SetizenConfig = SetizenConfig(),
    content: @Composable () -> Unit,
) {
    val isSetizen = themeMode == ThemeMode.SETIZEN
    val colorScheme = when (themeMode) {
        ThemeMode.SETIZEN -> SetizenColorScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkColorScheme else LightColorScheme
    }

    CompositionLocalProvider(
        LocalIsSetizen provides isSetizen,
        LocalSetizenConfig provides setizenConfig,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = if (isSetizen) SetizenTypography else KinsfolkTypography,
            shapes = KinsfolkShapes,
            content = content,
        )
    }
}
