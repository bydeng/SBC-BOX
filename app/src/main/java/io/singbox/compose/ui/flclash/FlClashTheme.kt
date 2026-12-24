package io.singbox.compose.ui.flclash

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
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
import io.singbox.compose.data.AppPreferences
import io.singbox.compose.ui.design.AppRadii
import io.singbox.compose.ui.design.AppSpacing
import io.singbox.compose.ui.design.AppStatusPalette
import io.singbox.compose.ui.design.LocalAppStatusPalette

enum class UiStyleMode(val label: String) {
    CLASSIC("经典界面"),
    FLCLASH("FlClash"),
    AURORA("极光"),
}

class UiStyleModeStore(context: Context) {
    private val preferences = AppPreferences(context, PREFERENCES_NAME)

    fun load(): UiStyleMode = runCatching {
        UiStyleMode.valueOf(
            preferences.getString(KEY_UI_STYLE, UiStyleMode.CLASSIC.name)
                ?: UiStyleMode.CLASSIC.name,
        )
    }.getOrDefault(UiStyleMode.CLASSIC)

    fun save(mode: UiStyleMode) {
        preferences.putString(KEY_UI_STYLE, mode.name)
    }

    private companion object {
        const val PREFERENCES_NAME = "ui_style"
        const val KEY_UI_STYLE = "ui_style_mode"
    }
}

internal enum class FlClashProxyLayout(val label: String) {
    CARD("卡片"),
    LIST("列表"),
}

internal class FlClashProxyLayoutStore(context: Context) {
    private val preferences = AppPreferences(context, PROXY_LAYOUT_PREFERENCES_NAME)

    fun load(): FlClashProxyLayout = runCatching {
        FlClashProxyLayout.valueOf(
            preferences.getString(KEY_PROXY_LAYOUT, FlClashProxyLayout.CARD.name)
                ?: FlClashProxyLayout.CARD.name,
        )
    }.getOrDefault(FlClashProxyLayout.CARD)

    fun save(layout: FlClashProxyLayout) {
        preferences.putString(KEY_PROXY_LAYOUT, layout.name)
    }

    private companion object {
        const val PROXY_LAYOUT_PREFERENCES_NAME = "flclash_proxy_layout"
        const val KEY_PROXY_LAYOUT = "layout"
    }
}

object FlClashDimens {
    val ScreenPadding = AppSpacing.Screen
    val CardPadding = AppSpacing.Card
    val GridSpacing = AppSpacing.Md
    val CardCorner = AppRadii.Card
    val LargeCorner = AppRadii.CardLarge
    val PillCorner = AppRadii.Pill
    val CardBorderWidth = 1.dp
    val CardElevation = 1.dp
    val DashboardMetricCardHeight = 140.dp
    val DashboardMetricContentHeight = 66.dp
}

@Immutable
data class FlClashExtendedColors(
    val latencyLow: Color,
    val latencyMedium: Color,
    val latencyHigh: Color,
    val latencyUnavailable: Color,
    val selectedBackground: Color,
    val selectedBorder: Color,
    val floatingConnectStart: Color,
    val floatingConnectEnd: Color,
    val floatingConnectContent: Color,
)

internal val FlClashLightColors = lightColorScheme(
    primary = Color(0xFF3B608F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9FF),
    onPrimaryContainer = Color(0xFF10243D),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7E7FF),
    onSecondaryContainer = Color(0xFF0E2442),
    tertiary = Color(0xFF596786),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDE5FF),
    onTertiaryContainer = Color(0xFF17233B),
    background = Color(0xFFEFF2F6),
    onBackground = Color(0xFF17212B),
    surface = Color.White,
    onSurface = Color(0xFF17212B),
    surfaceVariant = Color(0xFFE7EDF4),
    onSurfaceVariant = Color(0xFF536273),
    outline = Color(0xFF718096),
    outlineVariant = Color(0xFFD6E0EA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE9EEF4),
    surfaceContainerHighest = Color(0xFFE1E8F0),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

internal val FlClashDarkColors = darkColorScheme(
    primary = Color(0xFFA4C9FE),
    onPrimary = Color(0xFF0B2B4C),
    primaryContainer = Color(0xFF1D3A5F),
    onPrimaryContainer = Color(0xFFD7E8FF),
    secondary = Color(0xFF8CB4E8),
    onSecondary = Color(0xFF11304D),
    secondaryContainer = Color(0xFF22415F),
    onSecondaryContainer = Color(0xFFD6E8FF),
    tertiary = Color(0xFFB8C4FF),
    onTertiary = Color(0xFF23305A),
    tertiaryContainer = Color(0xFF3A4875),
    onTertiaryContainer = Color(0xFFDDE5FF),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFE6EDF5),
    surface = Color(0xFF161C24),
    onSurface = Color(0xFFE6EDF5),
    surfaceVariant = Color(0xFF202832),
    onSurfaceVariant = Color(0xFFAAB8C8),
    outline = Color(0xFF7C8EA3),
    outlineVariant = Color(0xFF3A4756),
    surfaceContainerLowest = Color(0xFF080C10),
    surfaceContainerLow = Color(0xFF121820),
    surfaceContainer = Color(0xFF161C24),
    surfaceContainerHigh = Color(0xFF202832),
    surfaceContainerHighest = Color(0xFF293440),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

internal val FlClashLightExtended = FlClashExtendedColors(
    latencyLow = Color(0xFF047857),
    latencyMedium = Color(0xFFB45309),
    latencyHigh = Color(0xFFB91C1C),
    latencyUnavailable = Color(0xFF64748B),
    selectedBackground = Color(0xFFDCE9FF),
    selectedBorder = Color(0xFF3B608F),
    floatingConnectStart = Color(0xFF3B608F),
    floatingConnectEnd = Color(0xFF2563EB),
    floatingConnectContent = Color.White,
)

internal val FlClashDarkExtended = FlClashExtendedColors(
    latencyLow = Color(0xFF34D399),
    latencyMedium = Color(0xFFFBBF24),
    latencyHigh = Color(0xFFF87171),
    latencyUnavailable = Color(0xFF94A3B8),
    selectedBackground = Color(0xFF1D3A5F),
    selectedBorder = Color(0xFFA4C9FE),
    floatingConnectStart = Color(0xFFA4C9FE),
    floatingConnectEnd = Color(0xFF3B82F6),
    floatingConnectContent = Color(0xFF0B1F33),
)

val LocalFlClashExtendedColors = staticCompositionLocalOf { FlClashLightExtended }
val LocalFlClashDark = staticCompositionLocalOf { false }

val FlClashColors: FlClashExtendedColors
    @Composable get() = LocalFlClashExtendedColors.current

internal val FlClashShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

internal val FlClashTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    ),
)

@Composable
fun FlClashTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val extended = if (dark) FlClashDarkExtended else FlClashLightExtended
    val colorScheme = if (dark) FlClashDarkColors else FlClashLightColors
    val statusPalette = AppStatusPalette(
        connected = extended.selectedBorder,
        connecting = colorScheme.secondary,
        disconnected = extended.latencyUnavailable,
        latencyLow = extended.latencyLow,
        latencyMedium = extended.latencyMedium,
        latencyHigh = extended.latencyHigh,
        latencyUnavailable = extended.latencyUnavailable,
        success = extended.latencyLow,
        warning = extended.latencyMedium,
        error = extended.latencyHigh,
    )
    CompositionLocalProvider(
        LocalFlClashExtendedColors provides extended,
        LocalFlClashDark provides dark,
        LocalAuroraStyle provides null,
        LocalAppStatusPalette provides statusPalette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FlClashTypography,
            shapes = FlClashShapes,
        ) {
            ConfigureFlClashSystemBars(dark)
            content()
        }
    }
}

@Composable
internal fun ConfigureFlClashSystemBars(dark: Boolean) {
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
