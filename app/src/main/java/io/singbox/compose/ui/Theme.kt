package io.singbox.compose.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.singbox.compose.data.ThemeMode

object MorandiPalette {
    val Sage = Color(0xFF8FA99A)
    val Rose = Color(0xFFB79B97)
    val Blue = Color(0xFF8FA5B5)
    val Sand = Color(0xFFC3A77E)
    val WarmGray = Color(0xFFA89A8B)
}

data class SemanticColors(
    val sage: Color,
    val sageSoft: Color,
    val rose: Color,
    val roseSoft: Color,
    val blue: Color,
    val blueSoft: Color,
    val sand: Color,
    val sandSoft: Color,
    val warmGray: Color,
    val line: Color,
    val muted: Color,
    val subtle: Color,
    val heroStart: Color,
    val heroEnd: Color,
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        sage = MorandiPalette.Sage,
        sageSoft = Color(0xFFDCE7DF),
        rose = MorandiPalette.Rose,
        roseSoft = Color(0xFFE9DCDA),
        blue = MorandiPalette.Blue,
        blueSoft = Color(0xFFDCE4E9),
        sand = MorandiPalette.Sand,
        sandSoft = Color(0xFFEEE3D2),
        warmGray = MorandiPalette.WarmGray,
        line = Color(0xFFD1C9BE),
        muted = Color(0xFF6D736E),
        subtle = Color(0xFF969A94),
        heroStart = Color(0xFFE2EBE4),
        heroEnd = Color(0xFFD5E2D9),
    )
}

val LocalIsDarkTheme = staticCompositionLocalOf { false }

val AppSemanticColors: SemanticColors
    @Composable get() = LocalSemanticColors.current

private val LightColors = lightColorScheme(
    primary = MorandiPalette.Sage,
    onPrimary = Color(0xFFF8FBF8),
    primaryContainer = Color(0xFFDCE7DF),
    onPrimaryContainer = Color(0xFF29352E),
    secondary = MorandiPalette.Blue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE4E9),
    tertiary = MorandiPalette.Rose,
    background = Color(0xFFEBE6DE),
    onBackground = Color(0xFF373C38),
    surface = Color(0xFFF8F5F0),
    onSurface = Color(0xFF373C38),
    surfaceVariant = Color(0xFFEEE9E1),
    onSurfaceVariant = Color(0xFF6D736E),
    outline = Color(0xFFD1C9BE),
    error = MorandiPalette.Rose,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9BDD2),
    onPrimary = Color(0xFF18232E),
    primaryContainer = Color(0xFF293847),
    onPrimaryContainer = Color(0xFFDDE8F3),
    secondary = Color(0xFF91A8BD),
    onSecondary = Color(0xFF17232E),
    secondaryContainer = Color(0xFF2A3948),
    onSecondaryContainer = Color(0xFFD7E3EE),
    tertiary = Color(0xFFBFA4AA),
    background = Color(0xFF171C24),
    onBackground = Color(0xFFE3E8ED),
    surface = Color(0xFF202731),
    onSurface = Color(0xFFE3E8ED),
    surfaceVariant = Color(0xFF29323D),
    onSurfaceVariant = Color(0xFFAAB5C2),
    outline = Color(0xFF3D4956),
    error = Color(0xFFC7A4AA),
    errorContainer = Color(0xFF4A3137),
    onError = Color(0xFF2D2023),
    onErrorContainer = Color(0xFFF1D5D8),
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 39.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.7).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)

@Composable
fun MorandiTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val semantic = if (dark) {
        SemanticColors(
            sage = Color(0xFFA9BDD2),
            sageSoft = Color(0xFF2A3947),
            rose = Color(0xFFBFA4AA),
            roseSoft = Color(0xFF3B2F34),
            blue = Color(0xFFA8C4DB),
            blueSoft = Color(0xFF293B4C),
            sand = Color(0xFFC9B69B),
            sandSoft = Color(0xFF3D372F),
            warmGray = Color(0xFFB6B4B3),
            line = Color(0xFF35404C),
            muted = Color(0xFFA5B0BC),
            subtle = Color(0xFF778595),
            heroStart = Color(0xFF263747),
            heroEnd = Color(0xFF1D2834),
        )
    } else {
        LocalSemanticColors.current
    }

    CompositionLocalProvider(
        LocalSemanticColors provides semantic,
        LocalIsDarkTheme provides dark,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
        ) {
            ConfigureSystemBars(dark)
            content()
        }
    }
}

@Composable
private fun ConfigureSystemBars(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
