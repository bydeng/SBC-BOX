package io.singbox.compose.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    @Test
    fun lightThemeSemanticTextMeetsReadableContrast() {
        val colors = LightSemanticColors
        val backgrounds = listOf(
            "background" to Color(0xFFEBE6DE),
            "surface" to Color(0xFFF8F5F0),
            "surfaceVariant" to Color(0xFFEEE9E1),
        )
        val foregrounds = listOf(
            "sage" to colors.sage,
            "rose" to colors.rose,
            "blue" to colors.blue,
            "sand" to colors.sand,
            "warmGray" to colors.warmGray,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, background) ->
                assertContrast(name, foreground, backgroundName, background)
            }
        }
        assertContrast("sage on sageSoft", colors.sage, "sageSoft", colors.sageSoft)
        assertContrast("rose on roseSoft", colors.rose, "roseSoft", colors.roseSoft)
        assertContrast("blue on blueSoft", colors.blue, "blueSoft", colors.blueSoft)
        assertContrast("sand on sandSoft", colors.sand, "sandSoft", colors.sandSoft)
    }

    @Test
    fun darkThemeSemanticTextMeetsReadableContrast() {
        val colors = DarkSemanticColors
        val backgrounds = listOf(
            "background" to Color(0xFF111821),
            "surface" to Color(0xFF1A2430),
            "surfaceVariant" to Color(0xFF263442),
        )
        val foregrounds = listOf(
            "sage" to colors.sage,
            "rose" to colors.rose,
            "blue" to colors.blue,
            "sand" to colors.sand,
            "warmGray" to colors.warmGray,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, background) ->
                assertContrast(name, foreground, backgroundName, background)
            }
        }
        assertContrast("sage on sageSoft", colors.sage, "sageSoft", colors.sageSoft)
        assertContrast("rose on roseSoft", colors.rose, "roseSoft", colors.roseSoft)
        assertContrast("blue on blueSoft", colors.blue, "blueSoft", colors.blueSoft)
        assertContrast("sand on sandSoft", colors.sand, "sandSoft", colors.sandSoft)
    }

    @Test
    fun primaryButtonForegroundsRemainReadableInBothThemes() {
        assertContrast(
            "light onPrimary",
            Color(0xFFF8FBF8),
            "light primary",
            MorandiPalette.Sage,
        )
        assertContrast(
            "dark onPrimary",
            Color(0xFF132331),
            "dark primary",
            Color(0xFF9DBBD3),
        )
    }

    @Test
    fun inputOutlinesStayVisibleAgainstBothSurfaces() {
        val checks = listOf(
            Triple(Color(0xFF858078), Color(0xFFEBE6DE), "light outline on background"),
            Triple(Color(0xFF858078), Color(0xFFF8F5F0), "light outline on surface"),
            Triple(Color(0xFF587087), Color(0xFF111821), "dark outline on background"),
            Triple(Color(0xFF587087), Color(0xFF1A2430), "dark outline on surface"),
        )
        checks.forEach { (outline, background, label) ->
            val ratio = contrast(outline, background)
            assertTrue("$label: ${"%.2f".format(ratio)} < 3.0", ratio >= 3.0)
        }
    }

    @Test
    fun homePowerIconStaysVisibleOnLightAndDarkGradients() {
        val gradients = listOf(
            Color(0xFF628D78) to "light connected start",
            Color(0xFF345F4E) to "light connected end",
            Color(0xFF6288A3) to "dark connected start",
            Color(0xFF365E79) to "dark connected end",
            Color(0xFF667788) to "dark disconnected start",
            Color(0xFF4B5E73) to "dark disconnected end",
        )
        gradients.forEach { (background, label) ->
            val ratio = contrast(Color.White, background)
            assertTrue("$label: ${"%.2f".format(ratio)} < 3.0", ratio >= 3.0)
        }
        assertTrue(contrast(Color.White, MorandiPalette.WarmGray) >= 3.0)
        assertTrue(contrast(Color.White, LightSemanticColors.muted) >= 3.0)
    }

    @Test
    fun seaGlassLightTextAndTonesMeetReadableContrast() {
        val colors = SeaGlassLightSemanticColors
        val backgrounds = listOf(
            "background" to Color(0xFFEAF4FB),
            "surface" to Color(0xFFFFFFFF),
            "surface2" to Color(0xFFE2EEF8),
        )
        val foregrounds = listOf(
            "ink" to colors.ink,
            "ink2" to colors.ink2,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, background) ->
                assertContrast(name, foreground, backgroundName, background)
            }
        }
        assertContrast("onAccent on accentStart", colors.onAccent, "accentStart", colors.accentStart)
        assertContrast("onAccent on accentEnd", colors.onAccent, "accentEnd", colors.accentEnd)
        assertContrast("onAccentSoft on skySoft", colors.onAccentSoft, "skySoft", colors.skySoft)
        assertContrast("ok on okSoft", colors.ok, "okSoft", colors.okSoft)
        assertContrast("skyInk on skySoft", colors.skyInk, "skySoft", colors.skySoft)
        assertContrast("coralInk on coralSoft", colors.coralInk, "coralSoft", colors.coralSoft)
        assertContrast("roseInk on roseSoft", colors.roseInk, "roseSoft", colors.roseSoft)
        assertContrast("sandInk on sandSoft", colors.sandInk, "sandSoft", colors.sandSoft)
        assertContrast("orangeInk on orangeSoft", colors.orangeInk, "orangeSoft", colors.orangeSoft)
        assertContrast("heroMuted on heroStart", colors.heroMuted, "heroStart", colors.heroStart)
        assertContrast("heroMuted on heroEnd", colors.heroMuted, "heroEnd", colors.heroEnd)
        assertContrast("heroText on heroStart", colors.heroText, "heroStart", colors.heroStart)
        assertContrast("heroActionInk on heroActionStart", colors.heroActionInk, "heroActionStart", colors.heroActionStart)
        assertContrast("heroActionInk on heroActionEnd", colors.heroActionInk, "heroActionEnd", colors.heroActionEnd)
        assertTrue(
            "iconMuted on surface below 3.0",
            contrast(colors.iconMuted, Color(0xFFFFFFFF)) >= 3.0,
        )
    }

    @Test
    fun seaGlassDarkTextAndTonesMeetReadableContrast() {
        val colors = SeaGlassDarkSemanticColors
        val surface = Color(0xFF122435)
        val backgrounds = listOf(
            "background" to Color(0xFF0C1A29),
            "surface" to surface,
            "surface2" to Color(0xFF193046),
        )
        val foregrounds = listOf(
            "ink" to colors.ink,
            "ink2" to colors.ink2,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, background) ->
                assertContrast(name, foreground, backgroundName, background)
            }
        }
        assertContrast("onAccent on accentStart", colors.onAccent, "accentStart", colors.accentStart)
        assertContrast("onAccent on accentEnd", colors.onAccent, "accentEnd", colors.accentEnd)
        assertContrast(
            "onAccentSoft on skySoft",
            colors.onAccentSoft,
            "skySoft over surface",
            blend(colors.skySoft, surface),
        )
        assertContrast("ok on okSoft", colors.ok, "okSoft over surface", blend(colors.okSoft, surface))
        assertContrast(
            "coralInk on coralSoft",
            colors.coralInk,
            "coralSoft over surface",
            blend(colors.coralSoft, surface),
        )
        assertContrast(
            "roseInk on roseSoft",
            colors.roseInk,
            "roseSoft over surface",
            blend(colors.roseSoft, surface),
        )
        assertContrast(
            "sandInk on sandSoft",
            colors.sandInk,
            "sandSoft over surface",
            blend(colors.sandSoft, surface),
        )
        assertContrast("heroMuted on heroStart", colors.heroMuted, "heroStart", colors.heroStart)
        assertContrast("heroMuted on heroEnd", colors.heroMuted, "heroEnd", colors.heroEnd)
        assertContrast("heroText on heroStart", colors.heroText, "heroStart", colors.heroStart)
        assertContrast("heroActionInk on heroActionStart", colors.heroActionInk, "heroActionStart", colors.heroActionStart)
        assertContrast("heroActionInk on heroActionEnd", colors.heroActionInk, "heroActionEnd", colors.heroActionEnd)
        assertTrue(
            "iconMuted on surface below 3.0",
            contrast(colors.iconMuted, surface) >= 3.0,
        )
    }

    @Test
    fun handmadeLightTextAndTonesMeetReadableContrast() {
        val colors = HandmadeLightSemanticColors
        val backgrounds = listOf(
            "background" to Color(0xFFF6EFE6),
            "surface" to Color(0xFFFFF9F2),
            "surface2" to Color(0xFFF1E7DA),
        )
        val foregrounds = listOf(
            "ink" to colors.ink,
            "ink2" to colors.ink2,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, background) ->
                assertContrast(name, foreground, backgroundName, background)
            }
        }
        assertContrast("onAccent on accentStart", colors.onAccent, "accentStart", colors.accentStart)
        assertContrast("onAccent on accentEnd", colors.onAccent, "accentEnd", colors.accentEnd)
        assertContrast("sage on sageSoft", colors.sage, "sageSoft", colors.sageSoft)
        assertContrast("ok on okSoft", colors.ok, "okSoft", colors.okSoft)
        assertContrast("rose on roseSoft", colors.rose, "roseSoft", colors.roseSoft)
        assertContrast("sand on sandSoft", colors.sand, "sandSoft", colors.sandSoft)
        assertContrast("coralInk on coralSoft", colors.coralInk, "coralSoft", colors.coralSoft)
        assertContrast("heroMuted on heroStart", colors.heroMuted, "heroStart", colors.heroStart)
        assertContrast("heroMuted on heroEnd", colors.heroMuted, "heroEnd", colors.heroEnd)
        assertContrast("heroText on heroStart", colors.heroText, "heroStart", colors.heroStart)
        assertContrast("heroActionInk on heroActionStart", colors.heroActionInk, "heroActionStart", colors.heroActionStart)
        assertContrast("heroActionInk on heroActionEnd", colors.heroActionInk, "heroActionEnd", colors.heroActionEnd)
        assertTrue(
            "iconMuted on surface below 3.0",
            contrast(colors.iconMuted, Color(0xFFFFF9F2)) >= 3.0,
        )
    }

    @Test
    fun handmadeDarkTextAndTonesMeetReadableContrast() {
        val colors = HandmadeDarkSemanticColors
        val background = Color(0xFF141517)
        val surface = Color(0xFF1F2124)
        val backgrounds = listOf(
            "background" to background,
            "surface" to surface,
            "surface2" to Color(0xFF26282C),
        )
        val foregrounds = listOf(
            "ink" to colors.ink,
            "ink2" to colors.ink2,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, bg) ->
                assertContrast(name, foreground, backgroundName, bg)
            }
        }
        assertContrast("onAccent on accentStart", colors.onAccent, "accentStart", colors.accentStart)
        assertContrast("onAccent on accentEnd", colors.onAccent, "accentEnd", colors.accentEnd)
        assertContrast("ok on okSoft", colors.ok, "okSoft over surface", blend(colors.okSoft, surface))
        assertContrast("roseInk on roseSoft", colors.roseInk, "roseSoft over surface", blend(colors.roseSoft, surface))
        assertContrast("sandInk on sandSoft", colors.sandInk, "sandSoft over surface", blend(colors.sandSoft, surface))
        assertContrast("coralInk on coralSoft", colors.coralInk, "coralSoft over surface", blend(colors.coralSoft, surface))
        assertContrast("heroMuted on heroStart", colors.heroMuted, "heroStart", colors.heroStart)
        assertContrast("heroMuted on heroEnd", colors.heroMuted, "heroEnd", colors.heroEnd)
        assertContrast("heroText on heroStart", colors.heroText, "heroStart", colors.heroStart)
        assertContrast("heroActionInk on heroActionStart", colors.heroActionInk, "heroActionStart", colors.heroActionStart)
        assertContrast("heroActionInk on heroActionEnd", colors.heroActionInk, "heroActionEnd", colors.heroActionEnd)
        assertTrue(
            "iconMuted on surface below 3.0",
            contrast(colors.iconMuted, surface) >= 3.0,
        )
    }

    @Test
    fun transitLightTextAndTonesMeetReadableContrast() {
        val colors = TransitLightSemanticColors
        val backgrounds = listOf(
            "background" to Color(0xFFF6F8FB),
            "surface" to Color(0xFFFFFFFF),
            "surface2" to Color(0xFFE9EEF5),
        )
        val foregrounds = listOf(
            "ink" to colors.ink,
            "ink2" to colors.ink2,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, background) ->
                assertContrast(name, foreground, backgroundName, background)
            }
        }
        assertContrast("onAccent on accentStart", colors.onAccent, "accentStart", colors.accentStart)
        assertContrast("onAccent on accentEnd", colors.onAccent, "accentEnd", colors.accentEnd)
        assertContrast("sage on sageSoft", colors.sage, "sageSoft", colors.sageSoft)
        assertContrast("ok on okSoft", colors.ok, "okSoft", colors.okSoft)
        assertContrast("rose on roseSoft", colors.rose, "roseSoft", colors.roseSoft)
        assertContrast("sand on sandSoft", colors.sand, "sandSoft", colors.sandSoft)
        assertContrast("coralInk on coralSoft", colors.coralInk, "coralSoft", colors.coralSoft)
        assertContrast("heroMuted on heroStart", colors.heroMuted, "heroStart", colors.heroStart)
        assertContrast("heroMuted on heroEnd", colors.heroMuted, "heroEnd", colors.heroEnd)
        assertContrast("heroText on heroStart", colors.heroText, "heroStart", colors.heroStart)
        assertContrast("heroActionInk on heroActionStart", colors.heroActionInk, "heroActionStart", colors.heroActionStart)
        assertContrast("heroActionInk on heroActionEnd", colors.heroActionInk, "heroActionEnd", colors.heroActionEnd)
        assertTrue(
            "iconMuted on surface below 3.0",
            contrast(colors.iconMuted, Color(0xFFFFFFFF)) >= 3.0,
        )
    }

    @Test
    fun transitDarkTextAndTonesMeetReadableContrast() {
        val colors = TransitDarkSemanticColors
        val background = Color(0xFF0E1622)
        val surface = Color(0xFF162130)
        val backgrounds = listOf(
            "background" to background,
            "surface" to surface,
            "surface2" to Color(0xFF1D2A3B),
        )
        val foregrounds = listOf(
            "ink" to colors.ink,
            "ink2" to colors.ink2,
            "muted" to colors.muted,
            "subtle" to colors.subtle,
        )
        foregrounds.forEach { (name, foreground) ->
            backgrounds.forEach { (backgroundName, bg) ->
                assertContrast(name, foreground, backgroundName, bg)
            }
        }
        assertContrast("onAccent on accentStart", colors.onAccent, "accentStart", colors.accentStart)
        assertContrast("onAccent on accentEnd", colors.onAccent, "accentEnd", colors.accentEnd)
        assertContrast("ok on okSoft", colors.ok, "okSoft over surface", blend(colors.okSoft, surface))
        assertContrast("roseInk on roseSoft", colors.roseInk, "roseSoft over surface", blend(colors.roseSoft, surface))
        assertContrast("sandInk on sandSoft", colors.sandInk, "sandSoft over surface", blend(colors.sandSoft, surface))
        assertContrast("coralInk on coralSoft", colors.coralInk, "coralSoft over surface", blend(colors.coralSoft, surface))
        assertContrast("heroMuted on heroStart", colors.heroMuted, "heroStart", colors.heroStart)
        assertContrast("heroMuted on heroEnd", colors.heroMuted, "heroEnd", colors.heroEnd)
        assertContrast("heroText on heroStart", colors.heroText, "heroStart", colors.heroStart)
        assertContrast("heroActionInk on heroActionStart", colors.heroActionInk, "heroActionStart", colors.heroActionStart)
        assertContrast("heroActionInk on heroActionEnd", colors.heroActionInk, "heroActionEnd", colors.heroActionEnd)
        assertTrue(
            "iconMuted on surface below 3.0",
            contrast(colors.iconMuted, surface) >= 3.0,
        )
    }

    @Test
    fun transitRouteLinesAndNodeCardStayReadable() {
        listOf(
            TransitLightSemanticColors to Color(0xFFF6F8FB),
            TransitDarkSemanticColors to Color(0xFF0E1622),
        ).forEach { (colors, background) ->
            assertContrastAtLeast("node card title", colors.heroText, colors.heroNodeBg)
            assertContrastAtLeast("node card meta", colors.heroMuted, colors.heroNodeBg)
            assertContrastAtLeast("selected node meta", colors.muted, colors.sageSoft)
            listOf(colors.sky, colors.ok, colors.rose, colors.sand).forEach { tone ->
                assertContrastAtLeast("route label on background", tone, background)
            }
            listOf(colors.sky, colors.ok, colors.rose, colors.iconMuted).forEach { line ->
                listOf(colors.heroStart, background).forEach { base ->
                    assertTrue("route line below 3.0", contrast(line, base) >= 3.0)
                }
            }
        }
    }

    @Test
    fun statusPillsChipsAndRestartBannerMeetReadableContrast() {
        val palettes = listOf(
            Triple(LightSemanticColors, false, Color(0xFFF8F5F0)),
            Triple(DarkSemanticColors, true, Color(0xFF1A2430)),
            Triple(SeaGlassLightSemanticColors, false, Color(0xFFFFFFFF)),
            Triple(SeaGlassDarkSemanticColors, true, Color(0xFF122435)),
            Triple(HandmadeLightSemanticColors, false, Color(0xFFFFF9F2)),
            Triple(HandmadeDarkSemanticColors, true, Color(0xFF1F2124)),
            Triple(TransitLightSemanticColors, false, Color(0xFFFFFFFF)),
            Triple(TransitDarkSemanticColors, true, Color(0xFF162130)),
        )
        palettes.forEach { (colors, dark, surface) ->
            listOf(colors.heroStart, colors.heroEnd).forEach { hero ->
                val connectedBackground = if (dark) colors.surface2 else colors.okSoft
                assertContrastAtLeast(
                    "connected status pill",
                    colors.ok,
                    blend(connectedBackground, hero),
                )
                assertContrastAtLeast(
                    "connecting status pill",
                    colors.skyInk,
                    blend(colors.skySoft, hero),
                )
                assertContrastAtLeast(
                    "error status pill",
                    colors.roseInk,
                    blend(colors.roseSoft, hero),
                )
                assertContrastAtLeast(
                    "disconnected status pill",
                    colors.muted,
                    blend(colors.surface2, hero),
                )
            }
            assertContrastAtLeast("active filter chip start", colors.onAccent, colors.accentStart)
            assertContrastAtLeast("active filter chip end", colors.onAccent, colors.accentEnd)
            assertContrastAtLeast("inactive filter chip", colors.muted, surface)
        }

        val banners = listOf(
            Triple(Color(0xFFDCE7DF), Color(0xFF29352E), "Morandi light banner"),
            Triple(Color(0xFF29465B), Color(0xFFDCEBF6), "Morandi dark banner"),
            Triple(Color(0xFFD9ECFB), Color(0xFF144E86), "Sea Glass light banner"),
            Triple(Color(0xFF1D4262), Color(0xFFD6EEFF), "Sea Glass dark banner"),
            Triple(Color(0xFFD6E5FA), Color(0xFF0E2138), "Transit light banner"),
            Triple(Color(0xFF21395C), Color(0xFFEAF1FA), "Transit dark banner"),
        )
        banners.forEach { (background, foreground, label) ->
            assertContrastAtLeast(label, foreground, background)
        }
    }

    private fun blend(overlay: Color, base: Color): Color {
        val alpha = overlay.alpha
        return Color(
            red = overlay.red * alpha + base.red * (1f - alpha),
            green = overlay.green * alpha + base.green * (1f - alpha),
            blue = overlay.blue * alpha + base.blue * (1f - alpha),
            alpha = 1f,
        )
    }

    private fun assertContrastAtLeast(
        label: String,
        foreground: Color,
        background: Color,
    ) {
        val ratio = contrast(foreground, background)
        assertTrue("$label: ${"%.2f".format(ratio)} < 4.5", ratio >= 4.5)
    }

    private fun assertContrast(
        foregroundName: String,
        foreground: Color,
        backgroundName: String,
        background: Color,
    ) {
        val ratio = contrast(foreground, background)
        assertTrue(
            "$foregroundName on $backgroundName: ${"%.2f".format(ratio)} < 4.5",
            ratio >= 4.5,
        )
    }

    private fun contrast(first: Color, second: Color): Double {
        val firstLuminance = luminance(first)
        val secondLuminance = luminance(second)
        return (max(firstLuminance, secondLuminance) + 0.05) /
            (min(firstLuminance, secondLuminance) + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val normalized = value.toDouble()
            return if (normalized <= 0.03928) {
                normalized / 12.92
            } else {
                ((normalized + 0.055) / 1.055).pow(2.4)
            }
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}
