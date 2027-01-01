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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.ui.design.AppRadii
import io.singbox.compose.ui.design.AppSpacing
import io.singbox.compose.ui.design.AppStatusPalette
import io.singbox.compose.ui.design.LocalAppStatusPalette
import io.singbox.compose.ui.transit.TransitFontFamily

object MorandiPalette {
    val Sage = Color(0xFF4F6B5C)
    val Rose = Color(0xFF80545A)
    val Blue = Color(0xFF49667F)
    val Sand = Color(0xFF7B6038)
    val WarmGray = Color(0xFF695E52)
}

object SeaGlassPalette {
    val Ink = Color(0xFF0F2438)
    val InkDark = Color(0xFFEAF4FD)
    val Blue = Color(0xFF1B72C4)
    val BlueStart = Color(0xFF2176C6)
    val Sky = Color(0xFF2F8FE0)
    val SkyInk = Color(0xFF175B9B)
    val Ok = Color(0xFF176E59)
    val Coral = Color(0xFFE2673F)
    val Sand = Color(0xFFA87526)
    val Rose = Color(0xFFB8475A)
    val DarkBlue = Color(0xFF6EC1FF)
    val DarkBlueStart = Color(0xFF86CEFF)
    val DarkInk = Color(0xFF06243D)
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
    val accentStrong: Color,
    val onAccentStrong: Color,
    val trackOff: Color,
    val statusConnected: Color,
    val powerIdleStart: Color,
    val powerIdleEnd: Color,
    val powerConnectingStart: Color,
    val powerConnectingEnd: Color,
    val powerConnectedStart: Color,
    val powerConnectedEnd: Color,
    // Sea Glass shared tokens (Morandi palettes map them to their own tones).
    val accentStart: Color,
    val accentEnd: Color,
    val onAccent: Color,
    val onAccentSoft: Color,
    val accentLine: Color,
    val ok: Color,
    val okSoft: Color,
    val coral: Color,
    val coralSoft: Color,
    val coralInk: Color,
    val sky: Color,
    val skyInk: Color,
    val skySoft: Color,
    val skyLine: Color,
    val sandInk: Color,
    val roseInk: Color,
    val roseLine: Color,
    val orange: Color,
    val orangeSoft: Color,
    val orangeInk: Color,
    val heroBorder: Color,
    val heroText: Color,
    val heroMuted: Color,
    val heroPrimaryInk: Color,
    val heroActionStart: Color,
    val heroActionEnd: Color,
    val heroActionInk: Color,
    val heroChipBg: Color,
    val heroNodeBg: Color,
    val heroNodeBorder: Color,
    val toggleOn: Color,
    val toggleKnob: Color,
    val navActiveStart: Color,
    val navActiveEnd: Color,
    val navActiveInk: Color,
    val navBorder: Color,
    val cardBorderStrong: Color,
    val wash: Color,
    val link: Color,
    val star: Color,
    val iconMuted: Color,
    val surface2: Color,
    val surface3: Color,
    val ink: Color,
    val ink2: Color,
    val lineSoft: Color,
)

internal val LightSemanticColors = SemanticColors(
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
    muted = Color(0xFF56615B),
    subtle = Color(0xFF5F6862),
    heroStart = Color(0xFFE2EBE4),
    heroEnd = Color(0xFFD5E2D9),
    accentStrong = Color(0xFF416B58),
    onAccentStrong = Color.White,
    trackOff = Color(0xFFEEE9E1),
    statusConnected = Color(0xFF315443),
    powerIdleStart = Color(0xFF695E52),
    powerIdleEnd = Color(0xFF56615B),
    powerConnectingStart = Color(0xFF6288A3),
    powerConnectingEnd = Color(0xFF365E79),
    powerConnectedStart = Color(0xFF628D78),
    powerConnectedEnd = Color(0xFF345F4E),
    accentStart = Color(0xFF416B58),
    accentEnd = Color(0xFF4F6B5C),
    onAccent = Color.White,
    onAccentSoft = Color(0xFF29352E),
    accentLine = Color(0x594F6B5C),
    ok = Color(0xFF315443),
    okSoft = Color(0xFFDCE7DF),
    coral = Color(0xFFA8663E),
    coralSoft = Color(0xFFF1E1D3),
    coralInk = Color(0xFF7A4522),
    sky = MorandiPalette.Blue,
    skyInk = Color(0xFF36536A),
    skySoft = Color(0xFFDCE4E9),
    skyLine = Color(0xFFB9C9D6),
    sandInk = Color(0xFF5E4826),
    roseInk = Color(0xFF5F3A40),
    roseLine = Color(0x3D80545A),
    orange = Color(0xFFA65D32),
    orangeSoft = Color(0xFFF1E1D3),
    orangeInk = Color(0xFF7A4522),
    heroBorder = Color(0xFFC4D2C8),
    heroText = Color(0xFF29352E),
    heroMuted = Color(0xFF4E5F56),
    heroPrimaryInk = Color(0xFF36536A),
    heroActionStart = Color(0xFF416B58),
    heroActionEnd = Color(0xFF4F6B5C),
    heroActionInk = Color.White,
    heroChipBg = Color(0xBDFFFFFF),
    heroNodeBg = Color(0xFFF8F5F0),
    heroNodeBorder = Color(0xFFC4D2C8),
    toggleOn = MorandiPalette.Sage,
    toggleKnob = Color.White,
    navActiveStart = Color(0xFF416B58),
    navActiveEnd = Color(0xFF4F6B5C),
    navActiveInk = Color.White,
    navBorder = Color(0xFFD1C9BE),
    cardBorderStrong = Color(0xFFD1C9BE),
    wash = Color(0xFFE2EBE4),
    link = MorandiPalette.Blue,
    star = MorandiPalette.Sand,
    iconMuted = Color(0xFF7F8A83),
    surface2 = Color(0xFFEEE9E1),
    surface3 = Color(0xFFE0DAD0),
    ink = Color(0xFF373C38),
    ink2 = Color(0xFF4C564F),
    lineSoft = Color(0xFFE3DCD2),
)

internal val DarkSemanticColors = SemanticColors(
    sage = Color(0xFFA7C1D7),
    sageSoft = Color(0xFF294357),
    rose = Color(0xFFD0A9B0),
    roseSoft = Color(0xFF3F3037),
    blue = Color(0xFF9FC4E2),
    blueSoft = Color(0xFF273F54),
    sand = Color(0xFFD2BD9F),
    sandSoft = Color(0xFF42392E),
    warmGray = Color(0xFFB9C1CA),
    line = Color(0xFF3B4D5F),
    muted = Color(0xFFABB9C8),
    subtle = Color(0xFF8B9CAE),
    heroStart = Color(0xFF21394D),
    heroEnd = Color(0xFF172735),
    accentStrong = Color(0xFF9DBBD3),
    onAccentStrong = Color(0xFF132331),
    trackOff = Color(0xFF2A3A49),
    statusConnected = Color(0xFFA7C1D7),
    powerIdleStart = Color(0xFF667788),
    powerIdleEnd = Color(0xFF4B5E73),
    powerConnectingStart = Color(0xFF6AA0C9),
    powerConnectingEnd = Color(0xFF3C668C),
    powerConnectedStart = Color(0xFF6288A3),
    powerConnectedEnd = Color(0xFF365E79),
    accentStart = Color(0xFF9DBBD3),
    accentEnd = Color(0xFFA7C1D7),
    onAccent = Color(0xFF132331),
    onAccentSoft = Color(0xFFDCEBF6),
    accentLine = Color(0x669DBBD3),
    ok = Color(0xFFA7C1D7),
    okSoft = Color(0xFF294357),
    coral = Color(0xFFD9A78B),
    coralSoft = Color(0xFF45332A),
    coralInk = Color(0xFFF0C6AE),
    sky = Color(0xFF9FC4E2),
    skyInk = Color(0xFFB7D6EF),
    skySoft = Color(0xFF273F54),
    skyLine = Color(0xFF3E5C75),
    sandInk = Color(0xFFE4D2B6),
    roseInk = Color(0xFFE7C3C9),
    roseLine = Color(0x4DD0A9B0),
    orange = Color(0xFFD9A78B),
    orangeSoft = Color(0xFF45332A),
    orangeInk = Color(0xFFF0C6AE),
    heroBorder = Color(0xFF3B4D5F),
    heroText = Color(0xFFE7EDF3),
    heroMuted = Color(0xFFABB9C8),
    heroPrimaryInk = Color(0xFFB7D6EF),
    heroActionStart = Color(0xFF9DBBD3),
    heroActionEnd = Color(0xFFA7C1D7),
    heroActionInk = Color(0xFF132331),
    heroChipBg = Color(0x1AFFFFFF),
    heroNodeBg = Color(0xFF1A2430),
    heroNodeBorder = Color(0xFF3B4D5F),
    toggleOn = Color(0xFF9DBBD3),
    toggleKnob = Color(0xFF132331),
    navActiveStart = Color(0xFF9DBBD3),
    navActiveEnd = Color(0xFFA7C1D7),
    navActiveInk = Color(0xFF132331),
    navBorder = Color(0xFF3B4D5F),
    cardBorderStrong = Color(0xFF3B4D5F),
    wash = Color(0xFF21394D),
    link = Color(0xFF9FC4E2),
    star = Color(0xFFD2BD9F),
    iconMuted = Color(0xFF8B9CAE),
    surface2 = Color(0xFF263442),
    surface3 = Color(0xFF304152),
    ink = Color(0xFFE7EDF3),
    ink2 = Color(0xFFBDCBD8),
    lineSoft = Color(0xFF2C3B4A),
)

internal val SeaGlassLightSemanticColors = SemanticColors(
    sage = SeaGlassPalette.Blue,
    sageSoft = Color(0xFFD9ECFB),
    rose = SeaGlassPalette.Rose,
    roseSoft = Color(0xFFF9DFE4),
    blue = SeaGlassPalette.SkyInk,
    blueSoft = Color(0xFFD9ECFB),
    sand = Color(0xFF8A5F1F),
    sandSoft = Color(0xFFF5E9D3),
    warmGray = Color(0xFF526C82),
    line = Color(0xFFC4D8E8),
    muted = Color(0xFF526C82),
    subtle = Color(0xFF4F6A80),
    heroStart = Color(0xFFE9F6FF),
    heroEnd = Color(0xFFC9E6FA),
    accentStrong = SeaGlassPalette.Blue,
    onAccentStrong = Color.White,
    trackOff = Color(0xFFD2E2EF),
    statusConnected = SeaGlassPalette.Ok,
    powerIdleStart = Color(0xFF5E7890),
    powerIdleEnd = Color(0xFF526C82),
    powerConnectingStart = Color(0xFF2F8FE0),
    powerConnectingEnd = SeaGlassPalette.Blue,
    powerConnectedStart = Color(0xFF2176C6),
    powerConnectedEnd = SeaGlassPalette.Blue,
    accentStart = SeaGlassPalette.BlueStart,
    accentEnd = SeaGlassPalette.Blue,
    onAccent = Color.White,
    onAccentSoft = Color(0xFF144E86),
    accentLine = Color(0xFFA9D3F2),
    ok = SeaGlassPalette.Ok,
    okSoft = Color(0xFFE0F3EE),
    coral = SeaGlassPalette.Coral,
    coralSoft = Color(0xFFFDE4DA),
    coralInk = Color(0xFF9C3A1B),
    sky = SeaGlassPalette.Sky,
    skyInk = SeaGlassPalette.SkyInk,
    skySoft = Color(0xFFD9ECFB),
    skyLine = Color(0xFFA9D3F2),
    sandInk = Color(0xFF644611),
    roseInk = Color(0xFF7F2A3A),
    roseLine = Color(0x3DB8475A),
    orange = Color(0xFFC25A2C),
    orangeSoft = Color(0xFFFDE4DA),
    orangeInk = Color(0xFF9C3A1B),
    heroBorder = Color(0xFFB9DBF4),
    heroText = SeaGlassPalette.Ink,
    heroMuted = Color(0xFF3E5C76),
    heroPrimaryInk = Color(0xFF144E86),
    heroActionStart = SeaGlassPalette.BlueStart,
    heroActionEnd = SeaGlassPalette.Blue,
    heroActionInk = Color.White,
    heroChipBg = Color(0xBDFFFFFF),
    heroNodeBg = Color.White,
    heroNodeBorder = Color(0xFFC6E0F4),
    toggleOn = SeaGlassPalette.Blue,
    toggleKnob = Color.White,
    navActiveStart = SeaGlassPalette.BlueStart,
    navActiveEnd = SeaGlassPalette.Blue,
    navActiveInk = Color.White,
    navBorder = Color(0xFFCFE2F1),
    cardBorderStrong = Color(0xFFD2E4F2),
    wash = Color(0xFFDCEEFC),
    link = SeaGlassPalette.SkyInk,
    star = Color(0xFFD9662E),
    iconMuted = Color(0xFF7C96AA),
    surface2 = Color(0xFFE2EEF8),
    surface3 = Color(0xFFD2E2EF),
    ink = SeaGlassPalette.Ink,
    ink2 = Color(0xFF334C62),
    lineSoft = Color(0xFFDCEAF4),
)

internal val SeaGlassDarkSemanticColors = SemanticColors(
    sage = SeaGlassPalette.DarkBlue,
    sageSoft = Color(0x266EC1FF),
    rose = Color(0xFFF08CA0),
    roseSoft = Color(0x26F08CA0),
    blue = Color(0xFF8FD0FF),
    blueSoft = Color(0x266EC1FF),
    sand = Color(0xFFE0B878),
    sandSoft = Color(0x26E0B878),
    warmGray = Color(0xFF93ADC2),
    line = Color(0xFF2A455E),
    muted = Color(0xFF93ADC2),
    subtle = Color(0xFF93ADC2),
    heroStart = Color(0xFF1A4369),
    heroEnd = Color(0xFF12314E),
    accentStrong = SeaGlassPalette.DarkBlue,
    onAccentStrong = SeaGlassPalette.DarkInk,
    trackOff = Color(0xFF223D55),
    statusConnected = Color(0xFF6FD6B8),
    powerIdleStart = Color(0xFF5E7890),
    powerIdleEnd = Color(0xFF4A6078),
    powerConnectingStart = SeaGlassPalette.DarkBlueStart,
    powerConnectingEnd = SeaGlassPalette.DarkBlue,
    powerConnectedStart = SeaGlassPalette.DarkBlueStart,
    powerConnectedEnd = SeaGlassPalette.DarkBlue,
    accentStart = SeaGlassPalette.DarkBlueStart,
    accentEnd = SeaGlassPalette.DarkBlue,
    onAccent = SeaGlassPalette.DarkInk,
    onAccentSoft = Color(0xFF8FD0FF),
    accentLine = Color(0x616EC1FF),
    ok = Color(0xFF6FD6B8),
    okSoft = Color(0x246FD6B8),
    coral = Color(0xFFFF9A78),
    coralSoft = Color(0x26FF9A78),
    coralInk = Color(0xFFFFB9A0),
    sky = SeaGlassPalette.DarkBlue,
    skyInk = Color(0xFF8FD0FF),
    skySoft = Color(0x266EC1FF),
    skyLine = Color(0x576EC1FF),
    sandInk = Color(0xFFEDD0A0),
    roseInk = Color(0xFFF6B2BE),
    roseLine = Color(0x4DF08CA0),
    orange = Color(0xFFFF9A78),
    orangeSoft = Color(0x26FF9A78),
    orangeInk = Color(0xFFFFB9A0),
    heroBorder = Color(0xFF2A587F),
    heroText = SeaGlassPalette.InkDark,
    heroMuted = Color(0xFFA9C4DA),
    heroPrimaryInk = Color(0xFF8FD0FF),
    heroActionStart = SeaGlassPalette.DarkBlueStart,
    heroActionEnd = SeaGlassPalette.DarkBlue,
    heroActionInk = SeaGlassPalette.DarkInk,
    heroChipBg = Color(0x1AFFFFFF),
    heroNodeBg = Color(0xFF122435),
    heroNodeBorder = Color(0xFF2A587F),
    toggleOn = SeaGlassPalette.DarkBlue,
    toggleKnob = Color(0xFF082338),
    navActiveStart = SeaGlassPalette.DarkBlueStart,
    navActiveEnd = SeaGlassPalette.DarkBlue,
    navActiveInk = SeaGlassPalette.DarkInk,
    navBorder = Color(0xFF1D3549),
    cardBorderStrong = Color(0xFF1D3549),
    wash = Color(0xFF12314E),
    link = Color(0xFF8FD0FF),
    star = Color(0xFFF0A25A),
    iconMuted = Color(0xFF7692A8),
    surface2 = Color(0xFF193046),
    surface3 = Color(0xFF223D55),
    ink = SeaGlassPalette.InkDark,
    ink2 = Color(0xFFC4D8E8),
    lineSoft = Color(0xFF1D3549),
)

// 手作主题（浅色「温暖手作」/ 深色「智控哑光夜」）：纸墨暖影、石墨琥珀、同一信息层级。
// 取值来自 docs/theme-redesign/tokens.css，现有 Morandi / Sea Glass 不受影响。
internal val HandmadeLightSemanticColors = SemanticColors(
    sage = Color(0xFF46612F),
    sageSoft = Color(0xFFE6EBDD),
    rose = Color(0xFF9E3B2B),
    roseSoft = Color(0xFFF5DCD3),
    blue = Color(0xFF46612F),
    blueSoft = Color(0xFFE6EBDD),
    sand = Color(0xFF8A5A16),
    sandSoft = Color(0xFFF4E4C9),
    warmGray = Color(0xFF6E5A4B),
    line = Color(0xFFE7D9C8),
    muted = Color(0xFF6E5A4B),
    subtle = Color(0xFF766353),
    heroStart = Color(0xFFFFF9F2),
    heroEnd = Color(0xFFFBF3E8),
    accentStrong = Color(0xFF8A3F1F),
    onAccentStrong = Color.White,
    trackOff = Color(0xFFEADFCE),
    statusConnected = Color(0xFF46612F),
    powerIdleStart = Color(0xFF8A7765),
    powerIdleEnd = Color(0xFF6E5A4B),
    powerConnectingStart = Color(0xFF6B8457),
    powerConnectingEnd = Color(0xFF4F6A3C),
    powerConnectedStart = Color(0xFFB06238),
    powerConnectedEnd = Color(0xFFA9542A),
    accentStart = Color(0xFFA9542A),
    accentEnd = Color(0xFFA9542A),
    onAccent = Color.White,
    onAccentSoft = Color(0xFF8A3F1F),
    accentLine = Color(0x66A9542A),
    ok = Color(0xFF52703F),
    okSoft = Color(0xFFE6EBDD),
    coral = Color(0xFFA9542A),
    coralSoft = Color(0xFFF3E1D3),
    coralInk = Color(0xFF8A3F1F),
    sky = Color(0xFF46612F),
    skyInk = Color(0xFF46612F),
    skySoft = Color(0xFFE6EBDD),
    skyLine = Color(0xFFC9D6BC),
    sandInk = Color(0xFF8A5A16),
    roseInk = Color(0xFF9E3B2B),
    roseLine = Color(0x4D9E3B2B),
    orange = Color(0xFFA9542A),
    orangeSoft = Color(0xFFF3E1D3),
    orangeInk = Color(0xFF8A3F1F),
    heroBorder = Color(0xFFE7D9C8),
    heroText = Color(0xFF2B1D14),
    heroMuted = Color(0xFF6E5A4B),
    heroPrimaryInk = Color(0xFF46612F),
    heroActionStart = Color(0xFFA9542A),
    heroActionEnd = Color(0xFFA9542A),
    heroActionInk = Color.White,
    heroChipBg = Color(0xFFF1E7DA),
    heroNodeBg = Color(0xFFFFF9F2),
    heroNodeBorder = Color(0xFFE7D9C8),
    toggleOn = Color(0xFFA9542A),
    toggleKnob = Color.White,
    navActiveStart = Color(0xFFA9542A),
    navActiveEnd = Color(0xFFA9542A),
    navActiveInk = Color.White,
    navBorder = Color(0xFFE7D9C8),
    cardBorderStrong = Color(0xFFE7D9C8),
    wash = Color(0xFFF6EFE6),
    link = Color(0xFF52703F),
    star = Color(0xFFA9742B),
    iconMuted = Color(0xFF8A7765),
    surface2 = Color(0xFFF1E7DA),
    surface3 = Color(0xFFEADCC9),
    ink = Color(0xFF2B1D14),
    ink2 = Color(0xFF6E5A4B),
    lineSoft = Color(0xFFF0E4D4),
)

internal val HandmadeDarkSemanticColors = SemanticColors(
    sage = Color(0xFF7EC4D6),
    sageSoft = Color(0xFF1B2A2F),
    rose = Color(0xFFE3907E),
    roseSoft = Color(0xFF35211F),
    blue = Color(0xFF7EC4D6),
    blueSoft = Color(0xFF1B2A2F),
    sand = Color(0xFFF0C27A),
    sandSoft = Color(0xFF33291B),
    warmGray = Color(0xFFB9B2A8),
    line = Color(0xFF303237),
    muted = Color(0xFFA7A097),
    subtle = Color(0xFF948D84),
    heroStart = Color(0xFF1F2124),
    heroEnd = Color(0xFF1C1E21),
    accentStrong = Color(0xFFF4B57A),
    onAccentStrong = Color(0xFF1E1207),
    trackOff = Color(0xFF2C2F33),
    statusConnected = Color(0xFF7EC4D6),
    powerIdleStart = Color(0xFF3A3D42),
    powerIdleEnd = Color(0xFF2C2F33),
    powerConnectingStart = Color(0xFF8FD0E0),
    powerConnectingEnd = Color(0xFF5B9FB0),
    powerConnectedStart = Color(0xFFF0A35E),
    powerConnectedEnd = Color(0xFFE09044),
    accentStart = Color(0xFFF0A35E),
    accentEnd = Color(0xFFF0A35E),
    onAccent = Color(0xFF1E1207),
    onAccentSoft = Color(0xFFF4B57A),
    accentLine = Color(0x66F0A35E),
    ok = Color(0xFF7EC4D6),
    okSoft = Color(0xFF1B2A2F),
    coral = Color(0xFFF0A35E),
    coralSoft = Color(0xFF2C231A),
    coralInk = Color(0xFFF4B57A),
    sky = Color(0xFF7EC4D6),
    skyInk = Color(0xFF7EC4D6),
    skySoft = Color(0xFF1B2A2F),
    skyLine = Color(0xFF2C4A52),
    sandInk = Color(0xFFF0C27A),
    roseInk = Color(0xFFE3907E),
    roseLine = Color(0x4DE3907E),
    orange = Color(0xFFF0A35E),
    orangeSoft = Color(0xFF2C231A),
    orangeInk = Color(0xFFF4B57A),
    heroBorder = Color(0xFF303237),
    heroText = Color(0xFFF2EEE8),
    heroMuted = Color(0xFFA7A097),
    heroPrimaryInk = Color(0xFF7EC4D6),
    heroActionStart = Color(0xFFF0A35E),
    heroActionEnd = Color(0xFFF0A35E),
    heroActionInk = Color(0xFF1E1207),
    heroChipBg = Color(0xFF26282C),
    heroNodeBg = Color(0xFF26282C),
    heroNodeBorder = Color(0xFF303237),
    toggleOn = Color(0xFFF0A35E),
    toggleKnob = Color(0xFF1E1207),
    navActiveStart = Color(0xFFF0A35E),
    navActiveEnd = Color(0xFFF0A35E),
    navActiveInk = Color(0xFF1E1207),
    navBorder = Color(0xFF303237),
    cardBorderStrong = Color(0xFF303237),
    wash = Color(0xFF141517),
    link = Color(0xFFF4B57A),
    star = Color(0xFFF0A35E),
    iconMuted = Color(0xFF948D84),
    surface2 = Color(0xFF26282C),
    surface3 = Color(0xFF2C2F33),
    ink = Color(0xFFF2EEE8),
    ink2 = Color(0xFFA7A097),
    lineSoft = Color(0xFF24262A),
)

// 线路主题：蓝=代理，绿=直连，红=拦截；柔和冷雾底色 + 1dp 精细描边。
internal val TransitLightSemanticColors = SemanticColors(
    sage = Color(0xFF0F52BA),
    sageSoft = Color(0xFFE1ECFC),
    rose = Color(0xFFB3263E),
    roseSoft = Color(0xFFFAE0E5),
    blue = Color(0xFF0F52BA),
    blueSoft = Color(0xFFE1ECFC),
    sand = Color(0xFF8F4C00),
    sandSoft = Color(0xFFFBEBD5),
    warmGray = Color(0xFF47596F),
    line = Color(0xFFDDE5F0),
    muted = Color(0xFF47596F),
    subtle = Color(0xFF47596F),
    heroStart = Color(0xFFEAF1FA),
    heroEnd = Color(0xFFEAF1FA),
    accentStrong = Color(0xFF0F52BA),
    onAccentStrong = Color(0xFFFFFFFF),
    trackOff = Color(0xFFCBD5E3),
    statusConnected = Color(0xFF08735A),
    powerIdleStart = Color(0xFF64768D),
    powerIdleEnd = Color(0xFF64768D),
    powerConnectingStart = Color(0xFF0F52BA),
    powerConnectingEnd = Color(0xFF0F52BA),
    powerConnectedStart = Color(0xFF0F52BA),
    powerConnectedEnd = Color(0xFF0F52BA),
    accentStart = Color(0xFF0F52BA),
    accentEnd = Color(0xFF0F52BA),
    onAccent = Color(0xFFFFFFFF),
    onAccentSoft = Color(0xFF0F52BA),
    accentLine = Color(0x660F52BA),
    ok = Color(0xFF08735A),
    okSoft = Color(0xFFD9F1E8),
    coral = Color(0xFF47596F),
    coralSoft = Color(0xFFEEF2F8),
    coralInk = Color(0xFF47596F),
    sky = Color(0xFF0F52BA),
    skyInk = Color(0xFF0F52BA),
    skySoft = Color(0xFFE1ECFC),
    skyLine = Color(0xFFB9D2F7),
    sandInk = Color(0xFF8F4C00),
    roseInk = Color(0xFFB3263E),
    roseLine = Color(0x4DB3263E),
    orange = Color(0xFF8F4C00),
    orangeSoft = Color(0xFFFBEBD5),
    orangeInk = Color(0xFF8F4C00),
    heroBorder = Color(0xFFD7E2F1),
    heroText = Color(0xFF0E2138),
    heroMuted = Color(0xFF47596F),
    heroPrimaryInk = Color(0xFF0F52BA),
    heroActionStart = Color(0xFF0F52BA),
    heroActionEnd = Color(0xFF0F52BA),
    heroActionInk = Color(0xFFFFFFFF),
    heroChipBg = Color(0xFFFFFFFF),
    heroNodeBg = Color(0xFFFFFFFF),
    heroNodeBorder = Color(0xFFDDE5F0),
    toggleOn = Color(0xFF0F52BA),
    toggleKnob = Color(0xFFFFFFFF),
    navActiveStart = Color(0xFFE1ECFC),
    navActiveEnd = Color(0xFFE1ECFC),
    navActiveInk = Color(0xFF0F52BA),
    navBorder = Color(0xFFDDE5F0),
    cardBorderStrong = Color(0xFFDDE5F0),
    wash = Color(0xFFF4F6FA),
    link = Color(0xFF0F52BA),
    star = Color(0xFF0F52BA),
    iconMuted = Color(0xFF64768D),
    surface2 = Color(0xFFEEF2F8),
    surface3 = Color(0xFFCBD5E3),
    ink = Color(0xFF0E2138),
    ink2 = Color(0xFF47596F),
    lineSoft = Color(0xFFE8EEF6),
)

internal val TransitDarkSemanticColors = SemanticColors(
    sage = Color(0xFF7DB2FF),
    sageSoft = Color(0xFF1C3454),
    rose = Color(0xFFFF8F9E),
    roseSoft = Color(0xFF43222B),
    blue = Color(0xFF7DB2FF),
    blueSoft = Color(0xFF1C3454),
    sand = Color(0xFFF0B064),
    sandSoft = Color(0xFF3A2C19),
    warmGray = Color(0xFFA6B6CA),
    line = Color(0xFF24354B),
    muted = Color(0xFFA6B6CA),
    subtle = Color(0xFFA6B6CA),
    heroStart = Color(0xFF121E2E),
    heroEnd = Color(0xFF121E2E),
    accentStrong = Color(0xFF7DB2FF),
    onAccentStrong = Color(0xFF061E3B),
    trackOff = Color(0xFF2E3F55),
    statusConnected = Color(0xFF4FCBA6),
    powerIdleStart = Color(0xFF7F92AA),
    powerIdleEnd = Color(0xFF7F92AA),
    powerConnectingStart = Color(0xFF7DB2FF),
    powerConnectingEnd = Color(0xFF7DB2FF),
    powerConnectedStart = Color(0xFF7DB2FF),
    powerConnectedEnd = Color(0xFF7DB2FF),
    accentStart = Color(0xFF7DB2FF),
    accentEnd = Color(0xFF7DB2FF),
    onAccent = Color(0xFF061E3B),
    onAccentSoft = Color(0xFFA9CCFF),
    accentLine = Color(0x667DB2FF),
    ok = Color(0xFF4FCBA6),
    okSoft = Color(0xFF133932),
    coral = Color(0xFFA6B6CA),
    coralSoft = Color(0xFF1C2B3F),
    coralInk = Color(0xFFA6B6CA),
    sky = Color(0xFF7DB2FF),
    skyInk = Color(0xFFA9CCFF),
    skySoft = Color(0xFF1C3454),
    skyLine = Color(0xFF2E4F7D),
    sandInk = Color(0xFFF0B064),
    roseInk = Color(0xFFFF8F9E),
    roseLine = Color(0x4DFF8F9E),
    orange = Color(0xFFF0B064),
    orangeSoft = Color(0xFF3A2C19),
    orangeInk = Color(0xFFF0B064),
    heroBorder = Color(0xFF1F3047),
    heroText = Color(0xFFEDF3FA),
    heroMuted = Color(0xFFA6B6CA),
    heroPrimaryInk = Color(0xFFA9CCFF),
    heroActionStart = Color(0xFF7DB2FF),
    heroActionEnd = Color(0xFF7DB2FF),
    heroActionInk = Color(0xFF061E3B),
    heroChipBg = Color(0xFF1B2B41),
    heroNodeBg = Color(0xFF1B2B41),
    heroNodeBorder = Color(0xFF2C415E),
    toggleOn = Color(0xFF7DB2FF),
    toggleKnob = Color(0xFF061E3B),
    navActiveStart = Color(0xFF1C3454),
    navActiveEnd = Color(0xFF1C3454),
    navActiveInk = Color(0xFFA9CCFF),
    navBorder = Color(0xFF24354B),
    cardBorderStrong = Color(0xFF24354B),
    wash = Color(0xFF0C131D),
    link = Color(0xFF7DB2FF),
    star = Color(0xFF7DB2FF),
    iconMuted = Color(0xFF7F92AA),
    surface2 = Color(0xFF1C2B3F),
    surface3 = Color(0xFF2E3F55),
    ink = Color(0xFFEDF3FA),
    ink2 = Color(0xFFA6B6CA),
    lineSoft = Color(0xFF1D2C40),
)

fun semanticColorsFor(style: ThemeStyle, dark: Boolean): SemanticColors = when (style) {
    ThemeStyle.MORANDI -> if (dark) DarkSemanticColors else LightSemanticColors
    ThemeStyle.SEA_GLASS -> if (dark) SeaGlassDarkSemanticColors else SeaGlassLightSemanticColors
    ThemeStyle.HANDMADE -> if (dark) HandmadeDarkSemanticColors else HandmadeLightSemanticColors
    ThemeStyle.TRANSIT -> if (dark) TransitDarkSemanticColors else TransitLightSemanticColors
}

/** 手作主题的标题用衬线字族、字重 600；其余主题保持原样。 */
@Composable
fun handmadeTitle(base: TextStyle): TextStyle {
    if (LocalThemeStyle.current != ThemeStyle.HANDMADE) return base
    return base.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
}

val LocalSemanticColors = staticCompositionLocalOf { TransitLightSemanticColors }

val LocalIsDarkTheme = staticCompositionLocalOf { false }

val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.TRANSIT }

val AppSemanticColors: SemanticColors
    @Composable get() = LocalSemanticColors.current

object AppDimens {
    val ScreenHorizontal = AppSpacing.Screen
    val SectionSpacing = AppSpacing.Md
    val ListSpacing = AppSpacing.Xs
    val CardCorner = AppRadii.Card
    val LargeCardCorner = AppRadii.CardLarge
    val ChipCorner = 13.dp
    val BadgeCorner = 10.dp
    val BorderWidth = 1.dp
    val CardElevation = 2.dp
}

object AppTextSizes {
    val SectionTitle = 13.sp
    val ItemTitle = 13.5.sp
    val ItemTitleLine = 17.sp
    val ItemMeta = 10.5.sp
    val ItemMetaLine = 13.sp
    val Badge = 10.sp
    val HeaderTitle = 18.sp
    val HeaderSubtitle = 10.5.sp
}

@Composable
fun SemanticColors.cardBorder(dark: Boolean): Color =
    when (LocalThemeStyle.current) {
        ThemeStyle.SEA_GLASS -> if (dark) lineSoft else cardBorderStrong
        ThemeStyle.HANDMADE, ThemeStyle.TRANSIT -> line
        else -> line.copy(alpha = if (dark) 0.68f else 0.58f)
    }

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
    onSurfaceVariant = Color(0xFF56615B),
    outline = Color(0xFF858078),
    error = MorandiPalette.Rose,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DBBD3),
    onPrimary = Color(0xFF132331),
    primaryContainer = Color(0xFF29465B),
    onPrimaryContainer = Color(0xFFDCEBF6),
    secondary = Color(0xFF9DB1C3),
    onSecondary = Color(0xFF13212D),
    secondaryContainer = Color(0xFF2D4051),
    onSecondaryContainer = Color(0xFFDCE8F1),
    tertiary = Color(0xFFC7A9B1),
    background = Color(0xFF111821),
    onBackground = Color(0xFFE7EDF3),
    surface = Color(0xFF1A2430),
    onSurface = Color(0xFFE7EDF3),
    surfaceVariant = Color(0xFF263442),
    onSurfaceVariant = Color(0xFFADBCCB),
    outline = Color(0xFF587087),
    error = Color(0xFFD6A8B0),
    errorContainer = Color(0xFF4D3038),
    onError = Color(0xFF2B161B),
    onErrorContainer = Color(0xFFFFE0E5),
)

private val SeaGlassLightColors = lightColorScheme(
    primary = SeaGlassPalette.Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9ECFB),
    onPrimaryContainer = Color(0xFF144E86),
    secondary = SeaGlassPalette.SkyInk,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9ECFB),
    onSecondaryContainer = Color(0xFF0F2438),
    tertiary = SeaGlassPalette.Rose,
    onTertiary = Color.White,
    background = Color(0xFFEAF4FB),
    onBackground = SeaGlassPalette.Ink,
    surface = Color.White,
    onSurface = SeaGlassPalette.Ink,
    surfaceVariant = Color(0xFFE2EEF8),
    onSurfaceVariant = Color(0xFF526C82),
    outline = Color(0xFF6B859B),
    error = SeaGlassPalette.Rose,
    onError = Color.White,
    errorContainer = Color(0xFFF9DFE4),
    onErrorContainer = Color(0xFF7F2A3A),
)

private val SeaGlassDarkColors = darkColorScheme(
    primary = SeaGlassPalette.DarkBlue,
    onPrimary = SeaGlassPalette.DarkInk,
    primaryContainer = Color(0xFF1D4262),
    onPrimaryContainer = Color(0xFFD6EEFF),
    secondary = Color(0xFF8FD0FF),
    onSecondary = SeaGlassPalette.DarkInk,
    secondaryContainer = Color(0xFF1B3B57),
    onSecondaryContainer = Color(0xFFD6EEFF),
    tertiary = Color(0xFFF08CA0),
    onTertiary = Color(0xFF3B0E17),
    background = Color(0xFF0C1A29),
    onBackground = SeaGlassPalette.InkDark,
    surface = Color(0xFF122435),
    onSurface = SeaGlassPalette.InkDark,
    surfaceVariant = Color(0xFF193046),
    onSurfaceVariant = Color(0xFF93ADC2),
    outline = Color(0xFF7692A8),
    error = Color(0xFFF08CA0),
    onError = Color(0xFF3B0E17),
    errorContainer = Color(0xFF4D2530),
    onErrorContainer = Color(0xFFFFD9DF),
)

private val HandmadeLightColors = lightColorScheme(
    primary = Color(0xFFA9542A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3E1D3),
    onPrimaryContainer = Color(0xFF8A3F1F),
    secondary = Color(0xFF5E7A4A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EBDD),
    onSecondaryContainer = Color(0xFF46612F),
    tertiary = Color(0xFFA9542A),
    onTertiary = Color.White,
    background = Color(0xFFF6EFE6),
    onBackground = Color(0xFF2B1D14),
    surface = Color(0xFFFFF9F2),
    onSurface = Color(0xFF2B1D14),
    surfaceVariant = Color(0xFFF1E7DA),
    onSurfaceVariant = Color(0xFF6E5A4B),
    outline = Color(0xFF9A8876),
    error = Color(0xFF9E3B2B),
    onError = Color.White,
    errorContainer = Color(0xFFF5DCD3),
    onErrorContainer = Color(0xFF8A2E20),
)

private val HandmadeDarkColors = darkColorScheme(
    primary = Color(0xFFF0A35E),
    onPrimary = Color(0xFF1E1207),
    primaryContainer = Color(0xFF2C231A),
    onPrimaryContainer = Color(0xFFF4B57A),
    secondary = Color(0xFF7EC4D6),
    onSecondary = Color(0xFF06262E),
    secondaryContainer = Color(0xFF1B2A2F),
    onSecondaryContainer = Color(0xFF7EC4D6),
    tertiary = Color(0xFFF4B57A),
    onTertiary = Color(0xFF1E1207),
    background = Color(0xFF141517),
    onBackground = Color(0xFFF2EEE8),
    surface = Color(0xFF1F2124),
    onSurface = Color(0xFFF2EEE8),
    surfaceVariant = Color(0xFF26282C),
    onSurfaceVariant = Color(0xFFA7A097),
    outline = Color(0xFF6A6D74),
    error = Color(0xFFE3907E),
    onError = Color(0xFF2B1210),
    errorContainer = Color(0xFF35211F),
    onErrorContainer = Color(0xFFE3907E),
)


private val TransitLightColors = lightColorScheme(
    primary = Color(0xFF0F52BA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE1ECFC),
    onPrimaryContainer = Color(0xFF0E2138),
    secondary = Color(0xFF08735A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9F1E8),
    onSecondaryContainer = Color(0xFF08735A),
    tertiary = Color(0xFF8F4C00),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF0E2138),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E2138),
    surfaceVariant = Color(0xFFEEF2F8),
    onSurfaceVariant = Color(0xFF47596F),
    outline = Color(0xFF64768D),
    outlineVariant = Color(0xFFDDE5F0),
    error = Color(0xFFB3263E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFAE0E5),
    onErrorContainer = Color(0xFFB3263E),
)

private val TransitDarkColors = darkColorScheme(
    primary = Color(0xFF7DB2FF),
    onPrimary = Color(0xFF061E3B),
    primaryContainer = Color(0xFF1C3454),
    onPrimaryContainer = Color(0xFFEDF3FA),
    secondary = Color(0xFF4FCBA6),
    onSecondary = Color(0xFF062A20),
    secondaryContainer = Color(0xFF133932),
    onSecondaryContainer = Color(0xFF4FCBA6),
    tertiary = Color(0xFFF0B064),
    onTertiary = Color(0xFF062A20),
    background = Color(0xFF0C131D),
    onBackground = Color(0xFFEDF3FA),
    surface = Color(0xFF152131),
    onSurface = Color(0xFFEDF3FA),
    surfaceVariant = Color(0xFF1C2B3F),
    onSurfaceVariant = Color(0xFFA6B6CA),
    outline = Color(0xFF7F92AA),
    outlineVariant = Color(0xFF24354B),
    error = Color(0xFFFF8F9E),
    onError = Color(0xFF3B0A14),
    errorContainer = Color(0xFF43222B),
    onErrorContainer = Color(0xFFFF8F9E),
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
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp,
    ),
)


private val TransitTypography = AppTypography.copy(
    displaySmall = AppTypography.displaySmall.copy(
        fontFamily = TransitFontFamily,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = AppTypography.headlineMedium.copy(
        fontFamily = TransitFontFamily,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    titleLarge = AppTypography.titleLarge.copy(
        fontFamily = TransitFontFamily,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = AppTypography.titleMedium.copy(
        fontFamily = TransitFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = AppTypography.bodyLarge.copy(
        fontFamily = TransitFontFamily,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = AppTypography.bodyMedium.copy(
        fontFamily = TransitFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelLarge = AppTypography.labelLarge.copy(
        fontFamily = TransitFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelSmall = AppTypography.labelSmall.copy(
        fontFamily = TransitFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    ),
)
private val HandmadeTypography = AppTypography.copy(
    displaySmall = AppTypography.displaySmall.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    headlineMedium = AppTypography.headlineMedium.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    titleLarge = AppTypography.titleLarge.copy(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
    ),
)

private val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(AppDimens.BadgeCorner),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)

@Composable
fun MorandiTheme(
    themeMode: ThemeMode,
    themeStyle: ThemeStyle = ThemeStyle.TRANSIT,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val semantic = semanticColorsFor(themeStyle, dark)
    val usesStatusOk = themeStyle != ThemeStyle.MORANDI
    val statusPalette = AppStatusPalette(
        connected = semantic.statusConnected,
        connecting = semantic.powerConnectingStart,
        disconnected = semantic.subtle,
        latencyLow = if (usesStatusOk) semantic.ok else semantic.sage,
        latencyMedium = if (themeStyle == ThemeStyle.HANDMADE) semantic.sandInk else semantic.sand,
        latencyHigh = semantic.rose,
        latencyUnavailable = semantic.subtle,
        success = if (usesStatusOk) semantic.ok else semantic.sage,
        warning = if (themeStyle == ThemeStyle.HANDMADE) semantic.sandInk else semantic.sand,
        error = semantic.rose,
    )
    val colorScheme = when (themeStyle) {
        ThemeStyle.MORANDI -> if (dark) DarkColors else LightColors
        ThemeStyle.SEA_GLASS -> if (dark) SeaGlassDarkColors else SeaGlassLightColors
        ThemeStyle.HANDMADE -> if (dark) HandmadeDarkColors else HandmadeLightColors
        ThemeStyle.TRANSIT -> if (dark) TransitDarkColors else TransitLightColors
    }

    CompositionLocalProvider(
        LocalSemanticColors provides semantic,
        LocalIsDarkTheme provides dark,
        LocalThemeStyle provides themeStyle,
        LocalAppStatusPalette provides statusPalette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = when (themeStyle) {
                ThemeStyle.HANDMADE -> HandmadeTypography
                ThemeStyle.TRANSIT -> TransitTypography
                else -> AppTypography
            },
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
