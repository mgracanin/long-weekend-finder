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

internal enum class Landscape { COAST, CABIN, HILLS }
internal val WinterCoast = DayCoast.copy(sky = Color(0xFF104D50), ridge = Color(0xFF518F89), shore = Color(0xFF09373B))
internal val TwilightCoast = DayCoast.copy(
    sky = Color(0xFF17445A), horizon = Color(0xFF406477), ridge = Color(0xFF397285),
    sea = Color(0xFF245A6C), shore = Color(0xFF092F40), night = true
)
internal val MeadowCoast = DayCoast.copy(sky = Color(0xFF234F47), ridge = Color(0xFF639985), sea = Color(0xFF427869))

/** Keep the illustration in the space beside the button, below even a wrapped holiday name. */
@Composable
internal fun Coastline(colors: CoastColors, scenery: State<Float>?, modifier: Modifier, landscape: Landscape = Landscape.COAST) {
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
            if (landscape != Landscape.COAST) {
                drawLandscape(colors, landscape)
                return@withTransform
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

// Geometry is shared across cards and frames in the same 350 x 104 coordinate space.
private object LandscapePaths {
    val peaks = Path().apply {
        moveTo(112f, 104f); lineTo(195f, 46f); lineTo(242f, 72f)
        lineTo(319f, 25f); lineTo(350f, 56f); lineTo(350f, 104f); close()
    }
    val snow = Path().apply {
        moveTo(295f, 40f); lineTo(319f, 25f); lineTo(339f, 45f)
        lineTo(319f, 36f); lineTo(314f, 42f); lineTo(309f, 38f); close()
    }
    val ridgeHill = Path().apply {
        moveTo(163f, 104f); quadraticTo(266f, 17f, 350f, 49f); lineTo(350f, 104f); close()
    }
    val hill = Path().apply {
        moveTo(68f, 104f); quadraticTo(176f, 35f, 299f, 104f); close()
    }
    val slope = Path().apply {
        moveTo(145f, 104f); quadraticTo(266f, 56f, 350f, 69f); lineTo(350f, 104f); close()
    }
    val foreground = Path().apply {
        moveTo(251f, 104f); quadraticTo(285f, 84f, 350f, 78f); lineTo(350f, 104f); close()
    }
    val cabin = Path().apply {
        moveTo(218f, 84f); lineTo(218f, 68f); lineTo(232f, 54f)
        lineTo(269f, 62f); lineTo(269f, 84f); close()
    }
    val roof = Path().apply {
        moveTo(212f, 69f); lineTo(231f, 50f); lineTo(259f, 50f)
        lineTo(276f, 67f); lineTo(246f, 67f); lineTo(231f, 55f); lineTo(217f, 69f); close()
    }
    val fir = Path().apply {
        moveTo(-10f, 0f); lineTo(-5f, -13f); lineTo(-8f, -13f)
        lineTo(0f, -35f); lineTo(8f, -13f); lineTo(5f, -13f); lineTo(10f, 0f); close()
    }
}

private fun DrawScope.drawLandscape(colors: CoastColors, landscape: Landscape) {
    val winter = landscape == Landscape.CABIN
    val snow = if (colors.night) colors.horizon else Color(0xFFBDE0D6)
    with(LandscapePaths) {
        if (winter) {
            drawPath(peaks, colors.ridge)
            drawPath(LandscapePaths.snow, snow)
        } else {
            drawPath(ridgeHill, colors.ridge)
        }
        drawPath(hill, colors.sea)
        drawPath(slope, if (winter) snow else colors.ridge)
        if (winter) {
            drawPath(cabin, colors.shore)
            drawPath(roof, if (colors.night) colors.light else Color(0xFFFFF3DB))
            drawRect(colors.light, Offset(226f, 71f), Size(8f, 8f))
            drawRect(colors.light, Offset(249f, 71f), Size(6f, 6f))
            drawRect(colors.light, Offset(259f, 71f), Size(6f, 6f))
        }
        drawPath(foreground, colors.shore)
        translate(300f, 89f) { drawPath(fir, colors.shore) }
        translate(319f, 77f) { drawPath(fir, colors.shore) }
        translate(337f, 84f) { drawPath(fir, colors.shore) }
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
