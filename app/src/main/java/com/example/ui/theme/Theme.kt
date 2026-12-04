package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val HindSiliguriFamily = FontFamily(
    Font(R.font.hind_siliguri, FontWeight.Normal)
)

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val StudioTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = HindSiliguriFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = HindSiliguriFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = HindSiliguriFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = HindSiliguriFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = HindSiliguriFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = HindSiliguriFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = HindSiliguriFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

fun buildStudioColorScheme(darkTheme: Boolean, accentHue: Float): ColorScheme {
    val primary = if (accentHue >= 0f) {
        Color.hsl(accentHue % 360f, 0.72f, if (darkTheme) 0.65f else 0.52f)
    } else {
        if (darkTheme) Color(0xFF6366F1) else Color(0xFF4F46E5)
    }
    val secondary = if (accentHue >= 0f) {
        Color.hsl((accentHue + 45f) % 360f, 0.76f, if (darkTheme) 0.68f else 0.54f)
    } else {
        if (darkTheme) Color(0xFF8B5CF6) else Color(0xFF7C3AED)
    }
    val tertiary = Color(0xFF06B6D4)

    return if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFEEF0F6),
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.22f),
            onSecondaryContainer = Color(0xFFEEF0F6),
            tertiary = tertiary,
            background = Color(0xFF0D0F16),
            onBackground = Color(0xFFEEF0F6),
            surface = Color(0xFF161923),
            onSurface = Color(0xFFEEF0F6),
            surfaceVariant = Color(0xFF1C2030),
            onSurfaceVariant = Color(0xFF8B93A7),
            outline = Color(0xFF262B3A),
            error = Color(0xFFE5484D)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF14161F),
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.14f),
            onSecondaryContainer = Color(0xFF14161F),
            tertiary = tertiary,
            background = Color(0xFFF5F6FA),
            onBackground = Color(0xFF14161F),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF14161F),
            surfaceVariant = Color(0xFFF9FAFC),
            onSurfaceVariant = Color(0xFF6B7285),
            outline = Color(0xFFE3E6EE),
            error = Color(0xFFE5484D)
        )
    }
}

@Composable
fun VideoStudioTheme(
    darkTheme: Boolean,
    accentHue: Float = -1f,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = buildStudioColorScheme(darkTheme, accentHue),
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
