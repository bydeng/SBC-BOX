package io.singbox.compose.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

private val FlagRed = Color(0xFFC85861)
private val FlagDarkRed = Color(0xFFB84B56)
private val FlagBlue = Color(0xFF426B9A)
private val FlagDarkBlue = Color(0xFF354E6E)
private val FlagLightBlue = Color(0xFF8FB8D2)
private val FlagCream = Color(0xFFF5F0E8)
private val FlagGreen = Color(0xFF4D8168)
private val FlagDarkGreen = Color(0xFF3F765F)
private val FlagGold = Color(0xFFE2BF65)
private val FlagYellow = Color(0xFFE3CA6E)
private val FlagOrange = Color(0xFFD58D58)
private val FlagBlack = Color(0xFF343A40)
private val FlagTeal = Color(0xFF4C9B9D)
private val FlagMaroon = Color(0xFF7C3E48)

internal val CanvasRegionFlagCodes: Set<String> = setOf(
    "ID", "IT", "SE", "CH", "FI", "NO", "DK", "IE", "NZ", "MX", "AR", "CL", "CO",
    "AE", "SA", "IL", "EG", "ZA", "UA", "KZ", "PK", "BD", "LK", "NP", "KH", "LA",
    "MM", "MN", "AT", "BE", "PT", "GR", "CZ", "HU", "RO", "BG", "RS", "HR", "IS",
    "LU", "CY", "QA", "KW", "JO", "LB", "IR", "MA", "KE", "NG", "PE", "UY", "VE",
    "CN", "NL", "VN", "PH", "ES", "PL", "BR", "MO",
)

@Composable
internal fun RegionFlag(code: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRegionFlag(code)
    }
}

private fun DrawScope.drawRegionFlag(code: String) {
    val w = size.width
    val h = size.height

    fun rect(color: Color, left: Float = 0f, top: Float = 0f, right: Float = 1f, bottom: Float = 1f) {
        drawRect(
            color = color,
            topLeft = Offset(left * w, top * h),
            size = Size((right - left) * w, (bottom - top) * h),
        )
    }

    fun drawHorizontal(colors: List<Color>) {
        val band = h / colors.size
        colors.forEachIndexed { index, color ->
            drawRect(color, Offset(0f, index * band), Size(w, band + 0.5f))
        }
    }

    fun drawVertical(colors: List<Color>) {
        val band = w / colors.size
        colors.forEachIndexed { index, color ->
            drawRect(color, Offset(index * band, 0f), Size(band + 0.5f, h))
        }
    }

    fun horizontal(first: Color, second: Color) = drawHorizontal(listOf(first, second))
    fun horizontal(first: Color, second: Color, third: Color) =
        drawHorizontal(listOf(first, second, third))
    fun horizontal(colors: List<Color>) = drawHorizontal(colors)

    fun vertical(first: Color, second: Color) = drawVertical(listOf(first, second))
    fun vertical(first: Color, second: Color, third: Color) =
        drawVertical(listOf(first, second, third))
    fun vertical(colors: List<Color>) = drawVertical(colors)

    fun circle(color: Color, x: Float, y: Float, radius: Float) {
        drawCircle(color, radius * w, Offset(x * w, y * h))
    }

    fun nordic(background: Color, cross: Color, inner: Color? = null) {
        rect(background)
        val crossWidth = w * 0.13f
        val verticalX = w * 0.31f
        drawRect(cross, Offset(verticalX - crossWidth / 2f, 0f), Size(crossWidth, h))
        drawRect(cross, Offset(0f, h * 0.5f - crossWidth / 2f), Size(w, crossWidth))
        if (inner != null) {
            val innerWidth = w * 0.065f
            drawRect(inner, Offset(verticalX - innerWidth / 2f, 0f), Size(innerWidth, h))
            drawRect(inner, Offset(0f, h * 0.5f - innerWidth / 2f), Size(w, innerWidth))
        }
    }

    fun star(color: Color, x: Float, y: Float, outer: Float, inner: Float, points: Int = 5) {
        val path = Path()
        repeat(points * 2) { index ->
            val radius = if (index % 2 == 0) outer else inner
            val angle = -Math.PI / 2.0 + index * Math.PI / points
            val px = (x + kotlin.math.cos(angle) * radius) * w
            val py = (y + kotlin.math.sin(angle) * radius) * h
            if (index == 0) path.moveTo(px.toFloat(), py.toFloat())
            else path.lineTo(px.toFloat(), py.toFloat())
        }
        path.close()
        drawPath(path, color)
    }

    fun path(color: Color, vararg points: Pair<Float, Float>) {
        val shape = Path()
        points.forEachIndexed { index, (x, y) ->
            if (index == 0) shape.moveTo(x * w, y * h) else shape.lineTo(x * w, y * h)
        }
        shape.close()
        drawPath(shape, color)
    }

    when (code) {
        "ID" -> horizontal(FlagRed, FlagCream)
        "IT" -> vertical(FlagGreen, FlagCream, FlagRed)
        "SE" -> nordic(FlagBlue, FlagGold)
        "CH" -> {
            rect(FlagDarkRed)
            rect(FlagCream, 0.4f, 0.2f, 0.6f, 0.8f)
            rect(FlagCream, 0.2f, 0.4f, 0.8f, 0.6f)
        }
        "FI" -> nordic(FlagCream, FlagBlue)
        "NO" -> nordic(FlagRed, FlagCream, FlagDarkBlue)
        "DK" -> nordic(FlagRed, FlagCream)
        "IE" -> vertical(FlagGreen, FlagCream, FlagOrange)
        "NZ" -> {
            rect(FlagDarkBlue)
            rect(FlagDarkBlue, 0f, 0f, 0.45f, 0.45f)
            rect(FlagCream, 0.18f, 0f, 0.27f, 0.45f)
            rect(FlagCream, 0f, 0.18f, 0.45f, 0.27f)
            rect(FlagRed, 0.205f, 0f, 0.245f, 0.45f)
            rect(FlagRed, 0f, 0.205f, 0.45f, 0.245f)
            circle(FlagRed, 0.72f, 0.26f, 0.035f)
            circle(FlagRed, 0.86f, 0.48f, 0.035f)
            circle(FlagRed, 0.68f, 0.52f, 0.035f)
            circle(FlagRed, 0.78f, 0.74f, 0.035f)
        }
        "MX" -> {
            vertical(FlagGreen, FlagCream, FlagRed)
            circle(FlagOrange, 0.5f, 0.5f, 0.09f)
        }
        "AR" -> {
            horizontal(FlagLightBlue, FlagCream, FlagLightBlue)
            circle(FlagGold, 0.5f, 0.5f, 0.075f)
        }
        "CL" -> {
            rect(FlagCream, bottom = 0.5f)
            rect(FlagRed, top = 0.5f)
            rect(FlagDarkBlue, right = 0.4f, bottom = 0.5f)
            star(FlagCream, 0.2f, 0.25f, 0.065f, 0.028f)
        }
        "CO" -> {
            rect(FlagYellow, bottom = 0.5f)
            rect(FlagBlue, top = 0.5f, bottom = 0.75f)
            rect(FlagRed, top = 0.75f)
        }
        "AE" -> {
            rect(FlagRed, right = 0.25f)
            rect(FlagGreen, left = 0.25f, bottom = 1f / 3f)
            rect(FlagCream, left = 0.25f, top = 1f / 3f, bottom = 2f / 3f)
            rect(FlagBlack, left = 0.25f, top = 2f / 3f)
        }
        "SA" -> {
            rect(FlagDarkGreen)
            drawLine(
                FlagCream,
                Offset(0.23f * w, 0.56f * h),
                Offset(0.77f * w, 0.56f * h),
                strokeWidth = h * 0.07f,
            )
            rect(FlagCream, 0.36f, 0.38f, 0.64f, 0.43f)
        }
        "IL" -> {
            rect(FlagCream)
            rect(FlagBlue, top = 0.11f, bottom = 0.19f)
            rect(FlagBlue, top = 0.81f, bottom = 0.89f)
            val top = Path().apply {
                moveTo(0.5f * w, 0.28f * h)
                lineTo(0.69f * w, 0.62f * h)
                lineTo(0.31f * w, 0.62f * h)
                close()
            }
            val bottom = Path().apply {
                moveTo(0.5f * w, 0.72f * h)
                lineTo(0.31f * w, 0.38f * h)
                lineTo(0.69f * w, 0.38f * h)
                close()
            }
            drawPath(top, FlagBlue, style = Stroke(width = w * 0.028f))
            drawPath(bottom, FlagBlue, style = Stroke(width = w * 0.028f))
        }
        "EG" -> {
            horizontal(FlagRed, FlagCream, FlagBlack)
            circle(FlagGold, 0.5f, 0.5f, 0.065f)
        }
        "ZA" -> {
            rect(FlagRed, bottom = 0.5f)
            rect(FlagBlue, top = 0.5f)
            drawLine(FlagGreen, Offset(0f, 0.5f * h), Offset(w, 0f), strokeWidth = h * 0.24f)
            drawLine(FlagGreen, Offset(0f, 0.5f * h), Offset(w, h), strokeWidth = h * 0.24f)
            rect(FlagGreen, right = 0.28f, top = 0.39f, bottom = 0.61f)
            path(FlagBlack, 0f to 0.2f, 0.26f to 0.5f, 0f to 0.8f)
        }
        "UA" -> horizontal(FlagBlue, FlagYellow)
        "KZ" -> {
            rect(FlagTeal)
            circle(FlagGold, 0.5f, 0.47f, 0.105f)
            rect(FlagGold, 0.22f, 0.27f, 0.27f, 0.73f)
        }
        "PK" -> {
            rect(FlagDarkGreen)
            rect(FlagCream, right = 0.25f)
            circle(FlagCream, 0.6f, 0.5f, 0.19f)
            circle(FlagDarkGreen, 0.64f, 0.47f, 0.16f)
            circle(FlagCream, 0.72f, 0.36f, 0.035f)
        }
        "BD" -> {
            rect(FlagDarkGreen)
            circle(FlagRed, 0.47f, 0.5f, 0.19f)
        }
        "LK" -> {
            rect(FlagGold)
            rect(FlagGreen, left = 0.1f, right = 0.21f, top = 0.1f, bottom = 0.9f)
            rect(FlagOrange, left = 0.22f, right = 0.33f, top = 0.1f, bottom = 0.9f)
            rect(FlagMaroon, left = 0.35f, top = 0.1f, right = 0.9f, bottom = 0.9f)
            circle(FlagGold, 0.62f, 0.5f, 0.09f)
        }
        "NP" -> {
            rect(FlagCream)
            path(FlagDarkBlue, 0.1f to 0.08f, 0.78f to 0.37f, 0.45f to 0.45f, 0.82f to 0.9f, 0.1f to 0.9f)
            path(FlagDarkRed, 0.16f to 0.17f, 0.67f to 0.37f, 0.36f to 0.44f, 0.7f to 0.82f, 0.16f to 0.82f)
            circle(FlagCream, 0.35f, 0.35f, 0.035f)
            star(FlagCream, 0.38f, 0.65f, 0.055f, 0.024f)
        }
        "KH" -> {
            rect(FlagBlue, bottom = 0.25f)
            rect(FlagRed, top = 0.25f, bottom = 0.75f)
            rect(FlagBlue, top = 0.75f)
            rect(FlagCream, 0.39f, 0.38f, 0.61f, 0.65f)
        }
        "LA" -> {
            rect(FlagRed, bottom = 0.25f)
            rect(FlagDarkBlue, top = 0.25f, bottom = 0.75f)
            rect(FlagRed, top = 0.75f)
            circle(FlagCream, 0.5f, 0.5f, 0.15f)
        }
        "MM" -> {
            horizontal(FlagYellow, FlagGreen, FlagRed)
            star(FlagCream, 0.5f, 0.5f, 0.18f, 0.075f)
        }
        "MN" -> {
            vertical(FlagRed, FlagDarkBlue, FlagRed)
            circle(FlagGold, 0.17f, 0.5f, 0.065f)
            rect(FlagGold, 0.15f, 0.24f, 0.19f, 0.39f)
        }
        "AT" -> horizontal(FlagRed, FlagCream, FlagRed)
        "BE" -> vertical(FlagBlack, FlagYellow, FlagRed)
        "PT" -> {
            rect(FlagGreen, right = 0.4f)
            rect(FlagRed, left = 0.4f)
            circle(FlagGold, 0.4f, 0.5f, 0.12f)
            circle(FlagCream, 0.4f, 0.5f, 0.065f)
        }
        "GR" -> {
            horizontal(listOf(
                FlagBlue, FlagCream, FlagBlue, FlagCream, FlagBlue,
                FlagCream, FlagBlue, FlagCream, FlagBlue,
            ))
            rect(FlagBlue, right = 0.5f, bottom = 0.5f)
            rect(FlagCream, 0.21f, 0f, 0.29f, 0.5f)
            rect(FlagCream, 0f, 0.21f, 0.5f, 0.29f)
        }
        "CZ" -> {
            rect(FlagCream, bottom = 0.5f)
            rect(FlagRed, top = 0.5f)
            path(FlagDarkBlue, 0f to 0f, 0.5f to 0.5f, 0f to 1f)
        }
        "HU" -> horizontal(FlagRed, FlagCream, FlagGreen)
        "RO" -> vertical(FlagDarkBlue, FlagYellow, FlagRed)
        "BG" -> horizontal(FlagCream, FlagGreen, FlagRed)
        "RS" -> {
            horizontal(FlagRed, FlagDarkBlue, FlagCream)
            circle(FlagGold, 0.34f, 0.46f, 0.085f)
        }
        "HR" -> {
            horizontal(FlagRed, FlagCream, FlagDarkBlue)
            circle(FlagRed, 0.5f, 0.5f, 0.12f)
            circle(FlagCream, 0.5f, 0.5f, 0.065f)
        }
        "IS" -> nordic(FlagDarkBlue, FlagCream, FlagRed)
        "LU" -> horizontal(FlagRed, FlagCream, FlagLightBlue)
        "CY" -> {
            rect(FlagCream)
            circle(FlagOrange, 0.5f, 0.52f, 0.2f)
            circle(FlagCream, 0.5f, 0.72f, 0.15f)
        }
        "QA" -> {
            rect(FlagCream, right = 0.25f)
            rect(FlagMaroon, left = 0.25f)
            repeat(4) { index ->
                val y = 0.125f + index * 0.25f
                path(FlagCream, 0.25f to y - 0.06f, 0.32f to y, 0.25f to y + 0.06f)
            }
        }
        "KW" -> {
            horizontal(FlagGreen, FlagCream, FlagRed)
            path(FlagBlack, 0f to 0f, 0.32f to 0.16f, 0.32f to 0.84f, 0f to 1f)
        }
        "JO" -> {
            horizontal(FlagBlack, FlagCream, FlagGreen)
            path(FlagRed, 0f to 0f, 0.48f to 0.5f, 0f to 1f)
            circle(FlagCream, 0.18f, 0.5f, 0.035f)
        }
        "LB" -> {
            rect(FlagRed, bottom = 0.25f)
            rect(FlagCream, top = 0.25f, bottom = 0.75f)
            rect(FlagRed, top = 0.75f)
            circle(FlagGreen, 0.5f, 0.5f, 0.13f)
        }
        "IR" -> {
            horizontal(FlagGreen, FlagCream, FlagRed)
            circle(FlagRed, 0.5f, 0.5f, 0.065f)
        }
        "MA" -> {
            rect(FlagDarkRed)
            star(FlagGreen, 0.5f, 0.5f, 0.16f, 0.07f)
        }
        "KE" -> {
            horizontal(FlagBlack, FlagRed, FlagGreen)
            rect(FlagCream, top = 0.29f, bottom = 0.33f)
            rect(FlagCream, top = 0.67f, bottom = 0.71f)
            circle(FlagRed, 0.5f, 0.5f, 0.115f)
            circle(FlagCream, 0.5f, 0.5f, 0.065f)
        }
        "NG" -> vertical(FlagGreen, FlagCream, FlagGreen)
        "PE" -> vertical(FlagRed, FlagCream, FlagRed)
        "UY" -> {
            rect(FlagCream)
            rect(FlagLightBlue, top = 0.125f, bottom = 0.25f)
            rect(FlagLightBlue, top = 0.375f, bottom = 0.5f)
            rect(FlagLightBlue, top = 0.625f, bottom = 0.75f)
            rect(FlagLightBlue, top = 0.875f)
            rect(FlagCream, right = 0.42f, bottom = 0.52f)
            circle(FlagGold, 0.21f, 0.26f, 0.075f)
        }
        "VE" -> {
            horizontal(FlagYellow, FlagBlue, FlagRed)
            repeat(5) { index ->
                circle(FlagCream, 0.35f + index * 0.075f, 0.48f, 0.014f)
            }
        }
        "CN" -> {
            rect(FlagRed)
            star(FlagGold, 0.17f, 0.27f, 0.14f, 0.055f)
            star(FlagGold, 0.32f, 0.12f, 0.045f, 0.018f)
            star(FlagGold, 0.40f, 0.24f, 0.045f, 0.018f)
            star(FlagGold, 0.40f, 0.39f, 0.045f, 0.018f)
            star(FlagGold, 0.32f, 0.51f, 0.045f, 0.018f)
        }
        "NL" -> horizontal(FlagRed, FlagCream, FlagBlue)
        "VN" -> {
            rect(FlagRed)
            star(FlagGold, 0.5f, 0.5f, 0.18f, 0.07f)
        }
        "PH" -> {
            rect(FlagBlue, bottom = 0.5f)
            rect(FlagRed, top = 0.5f)
            path(FlagCream, 0f to 0f, 0.42f to 0.5f, 0f to 1f)
            circle(FlagGold, 0.16f, 0.5f, 0.065f)
        }
        "ES" -> {
            rect(FlagRed, bottom = 0.25f)
            rect(FlagGold, top = 0.25f, bottom = 0.75f)
            rect(FlagRed, top = 0.75f)
        }
        "PL" -> horizontal(FlagCream, FlagRed)
        "BR" -> {
            rect(FlagGreen)
            path(FlagGold, 0.5f to 0.1f, 0.9f to 0.5f, 0.5f to 0.9f, 0.1f to 0.5f)
            circle(FlagBlue, 0.5f, 0.5f, 0.16f)
            rect(FlagCream, 0.36f, 0.46f, 0.64f, 0.51f)
        }
        "MO" -> {
            rect(FlagDarkGreen)
            circle(FlagCream, 0.5f, 0.48f, 0.2f)
            star(FlagGold, 0.5f, 0.48f, 0.095f, 0.038f)
            repeat(3) { index ->
                val x = 0.38f + index * 0.12f
                circle(FlagGold, x, 0.22f, 0.032f)
            }
        }
        else -> {
            rect(FlagDarkBlue)
            rect(FlagCream, top = 0.32f, bottom = 0.68f)
            circle(FlagGold, 0.5f, 0.5f, 0.1f)
        }
    }
}
