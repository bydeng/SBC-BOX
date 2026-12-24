package io.singbox.compose.ui.flclash

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

class FlClashThemeContrastTest {
    @Test
    fun lightColorSchemeTextPairsMeetContrastTarget() {
        val colors = FlClashLightColors
        assertPair("onSurface", colors.onSurface, "surface", colors.surface)
        assertPair("onSurfaceVariant", colors.onSurfaceVariant, "surface", colors.surface)
        assertPair("primary", colors.primary, "background", colors.background)
        assertPair("onPrimary", colors.onPrimary, "primary", colors.primary)
        assertPair(
            "onPrimaryContainer",
            colors.onPrimaryContainer,
            "primaryContainer",
            colors.primaryContainer,
        )
        assertPair("onError", colors.onError, "error", colors.error)
        assertOutline(colors.outline, colors.background)
    }

    @Test
    fun darkColorSchemeTextPairsMeetContrastTarget() {
        val colors = FlClashDarkColors
        assertPair("onSurface", colors.onSurface, "surface", colors.surface)
        assertPair("onSurfaceVariant", colors.onSurfaceVariant, "surface", colors.surface)
        assertPair("primary", colors.primary, "background", colors.background)
        assertPair("onPrimary", colors.onPrimary, "primary", colors.primary)
        assertPair(
            "onPrimaryContainer",
            colors.onPrimaryContainer,
            "primaryContainer",
            colors.primaryContainer,
        )
        assertPair("onError", colors.onError, "error", colors.error)
        assertOutline(colors.outline, colors.background)
    }

    @Test
    fun latencyTextTokensRemainReadableInBothThemes() {
        assertPair(
            "light latency low",
            FlClashLightExtended.latencyLow,
            "light surface",
            FlClashLightColors.surface,
        )
        assertPair(
            "light latency medium",
            FlClashLightExtended.latencyMedium,
            "light surface",
            FlClashLightColors.surface,
        )
        assertPair(
            "light latency high",
            FlClashLightExtended.latencyHigh,
            "light surface",
            FlClashLightColors.surface,
        )
        assertPair(
            "light latency unavailable",
            FlClashLightExtended.latencyUnavailable,
            "light surface",
            FlClashLightColors.surface,
        )
        assertPair(
            "dark latency low",
            FlClashDarkExtended.latencyLow,
            "dark surface",
            FlClashDarkColors.surface,
        )
        assertPair(
            "dark latency medium",
            FlClashDarkExtended.latencyMedium,
            "dark surface",
            FlClashDarkColors.surface,
        )
        assertPair(
            "dark latency high",
            FlClashDarkExtended.latencyHigh,
            "dark surface",
            FlClashDarkColors.surface,
        )
        assertPair(
            "dark latency unavailable",
            FlClashDarkExtended.latencyUnavailable,
            "dark surface",
            FlClashDarkColors.surface,
        )
    }

    @Test
    fun auroraColorSchemesMeetContrastTargets() {
        assertScheme("aurora light", AuroraLightColors, AuroraLightExtended)
        assertScheme("aurora dark", AuroraDarkColors, AuroraDarkExtended)
    }

    private fun assertScheme(
        prefix: String,
        colors: androidx.compose.material3.ColorScheme,
        extended: FlClashExtendedColors,
    ) {
        assertPair("$prefix onSurface", colors.onSurface, "surface", colors.surface)
        assertPair(
            "$prefix onSurfaceVariant",
            colors.onSurfaceVariant,
            "surface",
            colors.surface,
        )
        assertPair("$prefix primary", colors.primary, "background", colors.background)
        assertPair("$prefix onPrimary", colors.onPrimary, "primary", colors.primary)
        assertPair(
            "$prefix onPrimaryContainer",
            colors.onPrimaryContainer,
            "primaryContainer",
            colors.primaryContainer,
        )
        assertPair("$prefix onError", colors.onError, "error", colors.error)
        assertOutline(colors.outline, colors.background)
        assertPair("$prefix latency low", extended.latencyLow, "surface", colors.surface)
        assertPair(
            "$prefix latency medium",
            extended.latencyMedium,
            "surface",
            colors.surface,
        )
        assertPair("$prefix latency high", extended.latencyHigh, "surface", colors.surface)
        assertPair(
            "$prefix latency unavailable",
            extended.latencyUnavailable,
            "surface",
            colors.surface,
        )
    }

    private fun assertPair(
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

    private fun assertOutline(outline: Color, background: Color) {
        val ratio = contrast(outline, background)
        assertTrue("outline contrast ${"%.2f".format(ratio)} < 3.0", ratio >= 3.0)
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
