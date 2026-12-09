package com.vigo.docs.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.vigo.docs.domain.model.ThemeMode

/** Màu nhận diện VIGO (đề xuất, có thể thay khi có bộ nhận diện chính thức). */
object VigoColors {
    val Indigo = Color(0xFF3346D3)
    val IndigoLight = Color(0xFFA5B1FF)
    val Pdf = Color(0xFFE5484D)
    val Document = Color(0xFF2F6FED)
    val Sheet = Color(0xFF1F9D55)
    val Slide = Color(0xFFF2771A)
    val Image = Color(0xFF8E4EC6)
    val Other = Color(0xFF6B7280)
    val Warning = Color(0xFFB7791F)
}

private val Light = lightColorScheme(
    primary = VigoColors.Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E7FF),
    onPrimaryContainer = Color(0xFF0B1A7A),
    secondary = Color(0xFF5B6478),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8EAF2),
    onSecondaryContainer = Color(0xFF1B2030),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF151821),
    surface = Color.White,
    onSurface = Color(0xFF151821),
    surfaceVariant = Color(0xFFEEF0F6),
    onSurfaceVariant = Color(0xFF5D6474),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFD),
    surfaceContainer = Color(0xFFF2F3F8),
    surfaceContainerHigh = Color(0xFFECEEF4),
    surfaceContainerHighest = Color(0xFFE6E8EF),
    outline = Color(0xFFC9CEDA),
    outlineVariant = Color(0xFFE3E6EE),
    error = Color(0xFFD93036),
)

private val Dark = darkColorScheme(
    primary = VigoColors.IndigoLight,
    onPrimary = Color(0xFF0B1A7A),
    primaryContainer = Color(0xFF26338F),
    onPrimaryContainer = Color(0xFFE3E7FF),
    secondary = Color(0xFFBEC4D4),
    secondaryContainer = Color(0xFF2A2F3D),
    onSecondaryContainer = Color(0xFFE2E5EE),
    background = Color(0xFF0E1015),
    onBackground = Color(0xFFE8EAF0),
    surface = Color(0xFF161922),
    onSurface = Color(0xFFE8EAF0),
    surfaceVariant = Color(0xFF1F2330),
    onSurfaceVariant = Color(0xFFA3A9B8),
    surfaceContainerLowest = Color(0xFF0B0D12),
    surfaceContainerLow = Color(0xFF13161E),
    surfaceContainer = Color(0xFF1A1D27),
    surfaceContainerHigh = Color(0xFF222632),
    surfaceContainerHighest = Color(0xFF2A2E3B),
    outline = Color(0xFF3A4152),
    outlineVariant = Color(0xFF2A2F3D),
    error = Color(0xFFFF6B6F),
)

private val VigoTypography = Typography().let { t ->
    t.copy(
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val VigoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VigoTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = VigoTypography,
        shapes = VigoShapes,
        content = content,
    )
}

val CaptionStyle: TextStyle @Composable get() = MaterialTheme.typography.bodySmall
