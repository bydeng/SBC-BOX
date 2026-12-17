package io.singbox.compose.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AppSpacing {
    val None = 0.dp
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Screen = 16.dp
    val Card = 14.dp
}

object AppRadii {
    val Badge = 10.dp
    val Chip = 14.dp
    val Card = 16.dp
    val CardLarge = 20.dp
    val Sheet = 24.dp
    val Pill = 999.dp
}

object AppTextTokens {
    val Caption = 12.sp
    val Label = 13.sp
    val Body = 14.sp
    val Title = 16.sp
    val PageTitle = 24.sp
}

object AppTouchTargets {
    val Minimum = 48.dp
    val Compact = 40.dp
}

object AppMotionTokens {
    const val FastMs = 140
    const val StandardMs = 220
    const val SlowMs = 280
}

@Immutable
data class AppStatusPalette(
    val connected: Color,
    val connecting: Color,
    val disconnected: Color,
    val latencyLow: Color,
    val latencyMedium: Color,
    val latencyHigh: Color,
    val latencyUnavailable: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
)

val LocalAppStatusPalette = staticCompositionLocalOf {
    AppStatusPalette(
        connected = Color(0xFF315443),
        connecting = Color(0xFF365E79),
        disconnected = Color(0xFF56615B),
        latencyLow = Color(0xFF047857),
        latencyMedium = Color(0xFFB45309),
        latencyHigh = Color(0xFFB91C1C),
        latencyUnavailable = Color(0xFF64748B),
        success = Color(0xFF047857),
        warning = Color(0xFFB45309),
        error = Color(0xFFB91C1C),
    )
}

val AppStatus: AppStatusPalette
    @Composable get() = LocalAppStatusPalette.current
