package com.longweekend.optimizer.ui.screens.findbreak

import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

internal data class CoastColors(
    val sky: Color, val ink: Color, val button: Color, val buttonInk: Color,
    val horizon: Color, val light: Color, val ridge: Color, val sea: Color,
    val shore: Color, val night: Boolean
)

internal val DayCoast = CoastColors(
    sky = Color(0xFF07564B), ink = Color.White, button = Color(0xFFD8F5EC), buttonInk = Color(0xFF07564B),
    horizon = Color(0xFF65B3A0), light = Color(0xFFFFDB93), ridge = Color(0xFF3B8E81),
    sea = Color(0xFF258277), shore = Color(0xFF083F3B), night = false
)
internal val EveningCoast = CoastColors(
    sky = Color(0xFF102827), ink = Color(0xFFBDCEC6), button = Color(0xFF264943), buttonInk = Color(0xFFAFCFC5),
    horizon = Color(0xFF374F56), light = Color(0xFF96AEA7), ridge = Color(0xFF244245),
    sea = Color(0xFF1F4142), shore = Color(0xFF0D2121), night = true
)
internal val MidnightCoast = CoastColors(
    sky = Color(0xFF000000), ink = Color(0xFFA9BCB4), button = Color(0xFF142E29), buttonInk = Color(0xFFA2C3BB),
    horizon = Color.Black, light = Color(0xFF75978D), ridge = Color.Black,
    sea = Color.Black, shore = Color.Black, night = true
)

/** Keep the illustration in the space beside the button, below even a wrapped holiday name. */
@Composable
internal fun Coastline(colors: CoastColors, scenery: State<Float>?, modifier: Modifier) {
    val glow = remember(colors) {
        Brush.radialGradient(listOf(colors.horizon, colors.sky), Offset(259f, 53f), 53f)
    }
    val water = remember(colors) { Brush.verticalGradient(listOf(colors.sea, colors.sky), 55f, 104f) }
    Canvas(modifier) {
        val scale = minOf(size.width / 350f, size.height / 104f)
        val width = size.width / scale
        withTransform({
            translate(size.width - 350f * scale, size.height - 104f * scale)
            scale(scale, scale, Offset.Zero)
        }) {
            if (colors == MidnightCoast) {
                moonlitOutline(colors.light)
                return@withTransform
            }
            val left = 350f - width
            val progress = scenery?.value ?: 1f
            val sun = Offset(259f, 38f + (1f - progress) * 7f)
            drawCircle(glow, 53f, Offset(259f, 53f))
            drawCircle(colors.light, if (colors.night) 11f else 17f, sun)
            if (colors.night) {
                for ((x, y) in CoastPaths.stars) {
                    drawCircle(colors.light.copy(alpha = .7f), .85f, Offset(x, y))
                }
            } else {
                for ((x, y) in CoastPaths.birds) {
                    drawLine(colors.light, Offset(x - 3, y - 1), Offset(x, y + 1), 1.2f)
                    drawLine(colors.light, Offset(x, y + 1), Offset(x + 4, y - 2), 1.2f)
                }
            }
            drawPath(CoastPaths.ridge, colors.ridge)
            drawRect(water,
                Offset(left, 55f), Size(width, 49f))
            // Broken reflection and the more distant headland.
            for (i in 0..8) {
                val y = 57f + i * 4f
                val x = sun.x + (i % 3 - 1) * 3f
                val half = 13f - i
                drawLine(colors.light.copy(alpha = (.75f - i * .075f) * progress),
                    Offset(x - half, y), Offset(x + half, y), 1.5f, StrokeCap.Round)
            }
            drawPath(CoastPaths.headland, colors.sky)
            // Sailboat.
            translate(left = -6f * (1f - progress)) {
                drawPath(CoastPaths.sails, colors.ink.copy(alpha = .85f))
                drawPath(CoastPaths.hull, colors.shore)
            }
            drawPath(CoastPaths.point, colors.sky)
            // Cypress silhouettes on the near shore.
            drawPath(CoastPaths.shore, colors.shore)
            for ((x, height) in CoastPaths.cypresses) {
                val y = 88f - (x - 306f) * .5f
                drawOval(colors.shore, Offset(x - 3f, y - height), Size(6f, height + 4f))
            }
        }
    }
}

/** A few strokes replace the large sky glow, filled landscape and water on OLED. */
private fun DrawScope.moonlitOutline(ink: Color) {
    val muted = ink.copy(alpha = .55f)
    val stroke = CoastPaths.outline
    drawPath(CoastPaths.moonlitBoat, ink, style = stroke)
    drawPath(CoastPaths.moonlitRidge, muted, style = stroke)
    drawCircle(ink, 11f, Offset(284f, 26f))
    drawCircle(Color.Black, 10f, Offset(289f, 22f))
    for (i in 0..4) {
        val x = 284f + if (i % 2 == 0) 2f else -2f
        val y = 66f + i * 4f
        drawLine(muted, Offset(x - 11 + i * 2, y), Offset(x + 11 - i * 2, y), 1.2f)
    }
}

// Fixed design coordinates. Only the canvas transform and opacity change during motion.
private object CoastPaths {
    val outline = Stroke(width = 1.25f, cap = StrokeCap.Round)
    val cypresses = arrayOf(306f to 22f, 316f to 37f, 327f to 27f, 341f to 46f)
    val birds = arrayOf(216f to 21f, 226f to 14f)
    val stars = arrayOf(203f to 24f, 226f to 13f, 237f to 36f, 290f to 19f, 321f to 31f, 337f to 9f)
    val ridge = Path().apply {
        moveTo(112f, 59f)
        lineTo(194f, 40f)
        lineTo(212f, 45f)
        lineTo(230f, 42f)
        lineTo(263f, 54f)
        lineTo(310f, 35f)
        lineTo(350f, 26f)
        lineTo(350f, 59f)
        close()
    }
    val headland = Path().apply {
        moveTo(92f, 64f)
        lineTo(151f, 38f)
        lineTo(182f, 47f)
        lineTo(205f, 49f)
        lineTo(241f, 63f)
        close()
    }
    val sails = Path().apply {
        moveTo(217f, 53f)
        lineTo(217f, 75f)
        lineTo(205f, 75f)
        close()
        moveTo(219f, 58f)
        lineTo(228f, 75f)
        lineTo(219f, 75f)
        close()
    }
    val hull = Path().apply {
        moveTo(202f, 77f)
        lineTo(231f, 77f)
        lineTo(226f, 81f)
        lineTo(207f, 81f)
        close()
    }
    val point = Path().apply {
        moveTo(276f, 63f)
        lineTo(304f, 47f)
        lineTo(323f, 44f)
        lineTo(350f, 31f)
        lineTo(350f, 63f)
        close()
    }
    val shore = Path().apply {
        moveTo(185f, 104f)
        cubicTo(274f, 102f, 303f, 71f, 350f, 67f)
        lineTo(350f, 104f)
        close()
    }
    val moonlitBoat = Path().apply {
        moveTo(210f, 60f)
        lineTo(231f, 60f)
        lineTo(231f, 36f)
        close()
        moveTo(235f, 44f)
        lineTo(235f, 60f)
        lineTo(246f, 60f)
        close()
        moveTo(207f, 65f)
        lineTo(250f, 65f)
        lineTo(243f, 72f)
        lineTo(215f, 72f)
        close()
    }
    val moonlitRidge = Path().apply {
        moveTo(254f, 57f)
        lineTo(269f, 50f)
        lineTo(284f, 55f)
        lineTo(313f, 40f)
        lineTo(325f, 43f)
        lineTo(350f, 30f)
        moveTo(192f, 78f)
        lineTo(262f, 78f)
        moveTo(258f, 61f)
        lineTo(335f, 61f)
    }
}
