package app.campusdesk.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.compose.foundation.shape.RoundedCornerShape

data class DeskColors(
    val bar: Color,
    val onBar: Color,
    val brass: Color,
    val pine: Color,
    val danger: Color,
)

val LocalDesk = staticCompositionLocalOf {
    DeskColors(
        bar = Color(0xFF1C1915),
        onBar = Color(0xFFF6F1E7),
        brass = Color(0xFF8A6A2F),
        pine = Color(0xFF1F6B4A),
        danger = Color(0xFF8C2F1B),
    )
}

private val LightScheme = lightColorScheme(
    primary = Color(0xFFC4552A),
    onPrimary = Color(0xFFFFFBF4),
    secondary = Color(0xFF1F6B4A),
    onSecondary = Color(0xFFFFFBF4),
    background = Color(0xFFF6F1E7),
    onBackground = Color(0xFF1C1915),
    surface = Color(0xFFFFFBF4),
    onSurface = Color(0xFF1C1915),
    surfaceVariant = Color(0xFFE7E0D2),
    onSurfaceVariant = Color(0xFF6E675C),
    outline = Color(0xFFD3CBBA),
    error = Color(0xFF8C2F1B),
    onError = Color.White,
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFE08A62),
    onPrimary = Color(0xFF2A1208),
    secondary = Color(0xFF8FCBAA),
    onSecondary = Color(0xFF06281A),
    background = Color(0xFF16130F),
    onBackground = Color(0xFFF3EBDD),
    surface = Color(0xFF221E18),
    onSurface = Color(0xFFF3EBDD),
    surfaceVariant = Color(0xFF3A332A),
    onSurfaceVariant = Color(0xFFC9C0B2),
    outline = Color(0xFF4A4338),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF690100),
)

private val DeskType = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 34.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 22.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
)

private val DeskShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun CampusDeskTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val desk = if (dark) {
        DeskColors(
            bar = Color(0xFF100E0C),
            onBar = Color(0xFFF3EBDD),
            brass = Color(0xFFE0C27A),
            pine = Color(0xFF8FCBAA),
            danger = Color(0xFFFFB4A8),
        )
    } else {
        DeskColors(
            bar = Color(0xFF1C1915),
            onBar = Color(0xFFF6F1E7),
            brass = Color(0xFF8A6A2F),
            pine = Color(0xFF1F6B4A),
            danger = Color(0xFF8C2F1B),
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalDesk provides desk) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = DeskType,
            shapes = DeskShapes,
            content = content,
        )
    }
}

fun parseHex(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrElse { Color(0xFF1F6B4A) }
