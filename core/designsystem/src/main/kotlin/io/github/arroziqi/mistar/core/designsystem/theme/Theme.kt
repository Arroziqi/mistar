package io.github.arroziqi.mistar.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val colorScheme = darkColorScheme(
    primary = MistarColors.Volt,
    onPrimary = MistarColors.Ink,
    secondary = MistarColors.Aqua,
    onSecondary = MistarColors.Ink,
    tertiary = MistarColors.Amber,
    error = MistarColors.Coral,
    background = MistarColors.Ink,
    onBackground = MistarColors.Paper,
    surface = MistarColors.Graphite,
    onSurface = MistarColors.Paper,
    surfaceVariant = MistarColors.Slate,
    onSurfaceVariant = MistarColors.Mist,
    outline = MistarColors.GlassStroke,
)

private val typography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

/** Monospaced digits so live numbers do not jitter as they change. */
val ReadoutTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 30.sp,
    letterSpacing = (-0.5).sp,
)

@Composable
fun MistarTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
}
