package io.singbox.compose.ui.flclash

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.ui.design.AppStatusPalette
import io.singbox.compose.ui.design.LocalAppStatusPalette

/**
 * Aurora visual decorations layered on top of the shared FlClash screens.
 * Color schemes below drive Material components; this token set drives the
 * signature gradients, glass borders, hero card and floating dock.
 */
@Immutable
data class AuroraStyleColors(
    val accentStart: Color,
    val accentEnd: Color,
    val accentSoftStart: Color,
    val accentSoftEnd: Color,
    val mint: Color,
    val connectedText: Color,
    val rose: Color,
    val amber: Color,
    val background: Color,
    val glowStart: Color,
    val glowEnd: Color,
    val glowMint: Color,
    val cardBorderStart: Color,
    val cardBorderEnd: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroBorderStart: Color,
    val heroBorderEnd: Color,
    val heroText: Color,
    val heroTextSecondary: Color,
    val heroPill: Color,
    val orbCore: Color,
    val orbCoreBorder: Color,
    val orbContent: Color,
    val orbRingStart: Color,
    val orbRingMid: Color,
    val orbRingEnd: Color,
    val orbGlow: Color,
    val navActiveStart: Color,
    val navActiveEnd: Color,
)

internal val AuroraLightStyle = AuroraStyleColors(
    accentStart = Color(0xFF635BFF),
    accentEnd = Color(0xFF0EA5E9),
    accentSoftStart = Color(0x29635BFF),
    accentSoftEnd = Color(0x1A0EA5E9),
    mint = Color(0xFF0B7A5F),
    connectedText = Color(0xFF047857),
    rose = Color(0xFFD61F46),
    amber = Color(0xFFB45309),
    background = Color(0xFFF2F4FC),
    glowStart = Color(0x38635BFF),
    glowEnd = Color(0x290EA5E9),
    glowMint = Color(0x1A10B981),
    cardBorderStart = Color(0xFFD9E1F2),
    cardBorderEnd = Color(0xFFE7ECF8),
    heroStart = Color(0xFFDCD8FF),
    heroMid = Color(0xFFCFE9FF),
    heroEnd = Color(0xFFF6F8FF),
    heroBorderStart = Color(0x80635BFF),
    heroBorderEnd = Color(0x4D0EA5E9),
    heroText = Color(0xFF12172B),
    heroTextSecondary = Color(0xFF4E5A7A),
    heroPill = Color(0xB3FFFFFF),
    orbCore = Color(0xFFFFFFFF),
    orbCoreBorder = Color(0xFFE3E7F5),
    orbContent = Color(0xFF635BFF),
    orbRingStart = Color(0xFF635BFF),
    orbRingMid = Color(0xFF0EA5E9),
    orbRingEnd = Color(0xFF34D399),
    orbGlow = Color(0x4D635BFF),
    navActiveStart = Color(0x29635BFF),
    navActiveEnd = Color(0x1A0EA5E9),
)

internal val AuroraDarkStyle = AuroraStyleColors(
    accentStart = Color(0xFF8B7CFF),
    accentEnd = Color(0xFF4CC9F0),
    accentSoftStart = Color(0x428B7CFF),
    accentSoftEnd = Color(0x244CC9F0),
    mint = Color(0xFF3DDC97),
    connectedText = Color(0xFF3DDC97),
    rose = Color(0xFFFF6F91),
    amber = Color(0xFFFFB86B),
    background = Color(0xFF070A14),
    glowStart = Color(0x598B7CFF),
    glowEnd = Color(0x384CC9F0),
    glowMint = Color(0x1F3DDC97),
    cardBorderStart = Color(0x38FFFFFF),
    cardBorderEnd = Color(0x14FFFFFF),
    heroStart = Color(0xFF4A429E),
    heroMid = Color(0xFF1E4B61),
    heroEnd = Color(0xFF141F31),
    heroBorderStart = Color(0x8CA49BFF),
    heroBorderEnd = Color(0x4D4CC9F0),
    heroText = Color(0xFFF2F5FF),
    heroTextSecondary = Color(0xFFD3DAF5),
    heroPill = Color(0x29FFFFFF),
    orbCore = Color(0xFF0C1224),
    orbCoreBorder = Color(0x2EFFFFFF),
    orbContent = Color(0xFFF2F5FF),
    orbRingStart = Color(0xFF8B7CFF),
    orbRingMid = Color(0xFF4CC9F0),
    orbRingEnd = Color(0xFF3DDC97),
    orbGlow = Color(0x668B7CFF),
    navActiveStart = Color(0x4D8B7CFF),
    navActiveEnd = Color(0x264CC9F0),
)

internal val AuroraLightColors = lightColorScheme(
    primary = Color(0xFF5446DD),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7E3FF),
    onPrimaryContainer = Color(0xFF241A75),
    secondary = Color(0xFF0369A1),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6EEFF),
    onSecondaryContainer = Color(0xFF0B3A52),
    tertiary = Color(0xFF0B7A5F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD2F4E9),
    onTertiaryContainer = Color(0xFF063627),
    background = Color(0xFFF2F4FC),
    onBackground = Color(0xFF12172B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12172B),
    surfaceVariant = Color(0xFFEAEEF8),
    onSurfaceVariant = Color(0xFF56617E),
    outline = Color(0xFF6E7A98),
    outlineVariant = Color(0xFFDCE3F1),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE8EDF8),
    surfaceContainerHighest = Color(0xFFDFE6F4),
    error = Color(0xFFE11D48),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE0E6),
    onErrorContainer = Color(0xFF5C0A1E),
)

internal val AuroraDarkColors = darkColorScheme(
    primary = Color(0xFF8B7CFF),
    onPrimary = Color(0xFF0B0A1F),
    primaryContainer = Color(0xFF2A2358),
    onPrimaryContainer = Color(0xFFE6E1FF),
    secondary = Color(0xFF4CC9F0),
    onSecondary = Color(0xFF05202D),
    secondaryContainer = Color(0xFF12384A),
    onSecondaryContainer = Color(0xFFCFF3FF),
    tertiary = Color(0xFF3DDC97),
    onTertiary = Color(0xFF04241A),
    tertiaryContainer = Color(0xFF14402F),
    onTertiaryContainer = Color(0xFFCFFBE8),
    background = Color(0xFF070A14),
    onBackground = Color(0xFFF2F5FF),
    surface = Color(0xFF111726),
    onSurface = Color(0xFFF2F5FF),
    surfaceVariant = Color(0xFF1B2338),
    onSurfaceVariant = Color(0xFF9AA7C7),
    outline = Color(0xFF7482A6),
    outlineVariant = Color(0xFF2B3650),
    surfaceContainerLowest = Color(0xFF05070E),
    surfaceContainerLow = Color(0xFF0C111E),
    surfaceContainer = Color(0xFF111726),
    surfaceContainerHigh = Color(0xFF1A2236),
    surfaceContainerHighest = Color(0xFF222C45),
    error = Color(0xFFFF6F91),
    onError = Color(0xFF2D0713),
    errorContainer = Color(0xFF4D1F2B),
    onErrorContainer = Color(0xFFFFD9E1),
)

internal val AuroraLightExtended = FlClashExtendedColors(
    latencyLow = Color(0xFF047857),
    latencyMedium = Color(0xFFB45309),
    latencyHigh = Color(0xFFB91C1C),
    latencyUnavailable = Color(0xFF64748B),
    selectedBackground = Color(0xFFECE9FF),
    selectedBorder = Color(0xFF635BFF),
    floatingConnectStart = Color(0xFF635BFF),
    floatingConnectEnd = Color(0xFF0EA5E9),
    floatingConnectContent = Color.White,
)

internal val AuroraDarkExtended = FlClashExtendedColors(
    latencyLow = Color(0xFF34D399),
    latencyMedium = Color(0xFFFBBF24),
    latencyHigh = Color(0xFFF87171),
    latencyUnavailable = Color(0xFF94A3B8),
    selectedBackground = Color(0xFF24214F),
    selectedBorder = Color(0xFF8B7CFF),
    floatingConnectStart = Color(0xFF8B7CFF),
    floatingConnectEnd = Color(0xFF4CC9F0),
    floatingConnectContent = Color(0xFF0B0A1F),
)

val LocalAuroraStyle = staticCompositionLocalOf<AuroraStyleColors?> { null }

internal fun Modifier.auroraBackground(style: AuroraStyleColors?): Modifier {
    if (style == null) return this
    return drawBehind {
        drawRect(style.background)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(style.glowStart, Color.Transparent),
                center = Offset(size.width * 0.12f, 0f),
                radius = size.width * 0.95f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(style.glowEnd, Color.Transparent),
                center = Offset(size.width * 0.96f, size.height * 0.08f),
                radius = size.width * 0.8f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(style.glowMint, Color.Transparent),
                center = Offset(size.width * 0.55f, size.height),
                radius = size.width * 0.85f,
            ),
        )
    }
}

@Composable
fun AuroraTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val extended = if (dark) AuroraDarkExtended else AuroraLightExtended
    val colorScheme = if (dark) AuroraDarkColors else AuroraLightColors
    val style = if (dark) AuroraDarkStyle else AuroraLightStyle
    val statusPalette = AppStatusPalette(
        connected = style.connectedText,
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
        LocalAuroraStyle provides style,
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
