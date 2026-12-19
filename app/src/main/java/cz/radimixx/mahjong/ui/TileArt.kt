package cz.radimixx.mahjong.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import cz.radimixx.mahjong.game.Suit
import cz.radimixx.mahjong.game.TileFaces

data class TileSkin(
    val face: Color,
    val faceShade: Color,
    val side: Color,
    val sideEdge: Color,
    val border: Color,
    val dots: List<Color>,
    val bamboo: Color,
    val bambooAccent: Color,
    val charNumber: Color,
    val charSymbol: Color,
    val wind: Color,
    val red: Color,
    val green: Color,
    val blue: Color,
    val outlineOnly: Boolean,
    val arabicNumbers: Boolean,
)

object TileSkins {
    val classic = TileSkin(
        face = Color(0xFFFFFBF0), faceShade = Color(0xFFEDE2C8),
        side = Color(0xFFC9A66B), sideEdge = Color(0xFF8C6D3A), border = Color(0xFF9C7F4E),
        dots = listOf(Color(0xFF1565C0), Color(0xFFC62828), Color(0xFF2E7D32)),
        bamboo = Color(0xFF2E7D32), bambooAccent = Color(0xFFC62828),
        charNumber = Color(0xFF1A237E), charSymbol = Color(0xFFC62828),
        wind = Color(0xFF263238), red = Color(0xFFC62828), green = Color(0xFF2E7D32), blue = Color(0xFF1565C0),
        outlineOnly = false, arabicNumbers = false,
    )
    val minimal = TileSkin(
        face = Color(0xFFFFFFFF), faceShade = Color(0xFFF2F2F2),
        side = Color(0xFFB0BEC5), sideEdge = Color(0xFF78909C), border = Color(0xFFCFD8DC),
        dots = listOf(Color(0xFF37474F), Color(0xFFE53935), Color(0xFF00897B)),
        bamboo = Color(0xFF00897B), bambooAccent = Color(0xFFE53935),
        charNumber = Color(0xFF37474F), charSymbol = Color(0xFFE53935),
        wind = Color(0xFF37474F), red = Color(0xFFE53935), green = Color(0xFF00897B), blue = Color(0xFF1E88E5),
        outlineOnly = false, arabicNumbers = true,
    )
    val neon = TileSkin(
        face = Color(0xFF1B1F2E), faceShade = Color(0xFF10131D),
        side = Color(0xFF2B1B4A), sideEdge = Color(0xFF0A0614), border = Color(0xFF00E5FF),
        dots = listOf(Color(0xFF00E5FF), Color(0xFFFF4081), Color(0xFF76FF03)),
        bamboo = Color(0xFF76FF03), bambooAccent = Color(0xFFFF4081),
        charNumber = Color(0xFF00E5FF), charSymbol = Color(0xFFFF4081),
        wind = Color(0xFFFFEA00), red = Color(0xFFFF4081), green = Color(0xFF76FF03), blue = Color(0xFF00E5FF),
        outlineOnly = true, arabicNumbers = true,
    )

    fun byId(id: String): TileSkin = when (id) {
        "minimal" -> minimal
        "neon" -> neon
        else -> classic
    }
}

object Backgrounds {
    fun brush(id: String): Brush = when (id) {
        "wood" -> Brush.verticalGradient(listOf(Color(0xFF6D4C33), Color(0xFF4A3121), Color(0xFF3A2618)))
        "navy" -> Brush.verticalGradient(listOf(Color(0xFF1A2A4F), Color(0xFF0E1830), Color(0xFF070D1C)))
        "amethyst" -> Brush.verticalGradient(listOf(Color(0xFF4A2565), Color(0xFF2C1440), Color(0xFF1A0B27)))
        else -> Brush.verticalGradient(listOf(Color(0xFF1F6B4F), Color(0xFF15513B), Color(0xFF0D3A2A)))
    }

    fun preview(id: String): Color = when (id) {
        "wood" -> Color(0xFF5A3D29)
        "navy" -> Color(0xFF14223F)
        "amethyst" -> Color(0xFF3B1C52)
        else -> Color(0xFF1A5E45)
    }
}

/** Cache změřených textů, aby se při každém snímku neměřilo znovu. */
class GlyphCache(private val measurer: TextMeasurer) {
    private val map = HashMap<String, TextLayoutResult>()

    fun get(scope: DrawScope, text: String, sizePx: Float, color: Color, bold: Boolean = false): TextLayoutResult {
        val key = "$text|${sizePx.toInt()}|${color.value}|$bold"
        map[key]?.let { return it }
        if (map.size > 400) map.clear()
        val style = with(scope) {
            TextStyle(
                color = color,
                fontSize = sizePx.toSp(),
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            )
        }
        val result = measurer.measure(AnnotatedString(text), style = style)
        map[key] = result
        return result
    }
}

private val CHINESE_NUMBERS = listOf("一", "二", "三", "四", "五", "六", "七", "八", "九")
private val WIND_CHARS = listOf("東", "南", "西", "北")
private val WIND_LETTERS = listOf("V", "J", "Z", "S")
private val FLOWERS = listOf("🌸", "🌼", "🌺", "🌷")
private val SEASONS = listOf("🌱", "☀️", "🍁", "❄️")

private val DOT_LAYOUTS: List<List<Pair<Float, Float>>> = listOf(
    listOf(0.5f to 0.5f),
    listOf(0.5f to 0.27f, 0.5f to 0.73f),
    listOf(0.27f to 0.24f, 0.5f to 0.5f, 0.73f to 0.76f),
    listOf(0.3f to 0.3f, 0.7f to 0.3f, 0.3f to 0.7f, 0.7f to 0.7f),
    listOf(0.28f to 0.25f, 0.72f to 0.25f, 0.5f to 0.5f, 0.28f to 0.75f, 0.72f to 0.75f),
    listOf(0.3f to 0.2f, 0.7f to 0.2f, 0.3f to 0.5f, 0.7f to 0.5f, 0.3f to 0.8f, 0.7f to 0.8f),
    listOf(0.24f to 0.16f, 0.5f to 0.28f, 0.76f to 0.4f, 0.3f to 0.64f, 0.7f to 0.64f, 0.3f to 0.86f, 0.7f to 0.86f),
    listOf(0.3f to 0.15f, 0.7f to 0.15f, 0.3f to 0.38f, 0.7f to 0.38f, 0.3f to 0.62f, 0.7f to 0.62f, 0.3f to 0.85f, 0.7f to 0.85f),
    listOf(
        0.22f to 0.2f, 0.5f to 0.2f, 0.78f to 0.2f,
        0.22f to 0.5f, 0.5f to 0.5f, 0.78f to 0.5f,
        0.22f to 0.8f, 0.5f to 0.8f, 0.78f to 0.8f,
    ),
)

/**
 * Nakreslí celý kámen.
 * @param dim 0..1 ztmavení (zablokovaný kámen)
 * @param overlay barva zvýraznění (výběr / nápověda) nebo null
 */
fun DrawScope.drawTile(
    rect: Rect,
    depth: Float,
    face: Int,
    skin: TileSkin,
    glyphs: GlyphCache,
    dim: Float,
    overlay: Color?,
    overlayAlpha: Float,
    alpha: Float = 1f,
) {
    val size = Size(rect.width, rect.height)
    val corner = CornerRadius(rect.width * 0.12f)
    // stín
    drawRoundRect(
        color = Color.Black,
        topLeft = Offset(rect.left + depth * 1.6f, rect.top + depth * 1.9f),
        size = size,
        cornerRadius = corner,
        alpha = 0.25f * alpha,
    )
    // boční hrana (tloušťka kamene)
    drawRoundRect(
        color = skin.sideEdge,
        topLeft = Offset(rect.left + depth, rect.top + depth),
        size = size,
        cornerRadius = corner,
        alpha = alpha,
    )
    drawRoundRect(
        color = skin.side,
        topLeft = Offset(rect.left + depth * 0.55f, rect.top + depth * 0.55f),
        size = size,
        cornerRadius = corner,
        alpha = alpha,
    )
    // líc
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(skin.face, skin.faceShade), startY = rect.top, endY = rect.bottom),
        topLeft = rect.topLeft,
        size = size,
        cornerRadius = corner,
        alpha = alpha,
    )
    drawRoundRect(
        color = skin.border,
        topLeft = rect.topLeft,
        size = size,
        cornerRadius = corner,
        style = Stroke(width = maxOf(1f, rect.width * (if (skin.outlineOnly) 0.035f else 0.02f))),
        alpha = alpha,
    )

    val padX = rect.width * 0.13f
    val padY = rect.height * 0.1f
    val inner = Rect(rect.left + padX, rect.top + padY, rect.right - padX, rect.bottom - padY)
    drawFaceSymbol(inner, face, skin, glyphs, alpha)

    if (dim > 0f) {
        drawRoundRect(color = Color.Black, topLeft = rect.topLeft, size = size, cornerRadius = corner, alpha = dim * alpha)
    }
    if (overlay != null && overlayAlpha > 0f) {
        drawRoundRect(color = overlay, topLeft = rect.topLeft, size = size, cornerRadius = corner, alpha = overlayAlpha * alpha)
        drawRoundRect(
            color = overlay,
            topLeft = rect.topLeft,
            size = size,
            cornerRadius = corner,
            style = Stroke(width = rect.width * 0.06f),
            alpha = minOf(1f, overlayAlpha * 2f) * alpha,
        )
    }
}

private fun DrawScope.drawCenteredText(layout: TextLayoutResult, cx: Float, cy: Float, alpha: Float) {
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f),
        alpha = alpha,
    )
}

private fun DrawScope.drawFaceSymbol(r: Rect, face: Int, skin: TileSkin, glyphs: GlyphCache, alpha: Float) {
    val rank = TileFaces.rank(face)
    when (TileFaces.suit(face)) {
        Suit.DOTS -> {
            val pts = DOT_LAYOUTS[rank - 1]
            val radius = r.width * when {
                rank == 1 -> 0.36f
                rank <= 4 -> 0.19f
                rank <= 6 -> 0.16f
                else -> 0.13f
            }
            pts.forEachIndexed { i, (fx, fy) ->
                val c = Offset(r.left + fx * r.width, r.top + fy * r.height)
                val color = when {
                    rank == 1 -> skin.dots[1]
                    rank == 5 && i == 2 -> skin.dots[1]
                    rank == 7 && i < 3 -> skin.dots[2]
                    else -> skin.dots[(i / 2) % skin.dots.size]
                }
                if (skin.outlineOnly) {
                    drawCircle(color = color, radius = radius * 0.85f, center = c, style = Stroke(width = radius * 0.3f), alpha = alpha)
                } else {
                    drawCircle(color = color, radius = radius, center = c, alpha = alpha)
                    drawCircle(color = skin.face, radius = radius * 0.5f, center = c, alpha = alpha)
                    drawCircle(color = color, radius = radius * 0.22f, center = c, alpha = alpha)
                }
            }
        }
        Suit.BAMBOO -> {
            if (rank == 1) {
                val w = r.width * 0.22f
                val h = r.height * 0.7f
                drawStick(Offset(r.center.x, r.center.y + r.height * 0.08f), w, h, skin.bamboo, skin, alpha)
                drawCircle(color = skin.bambooAccent, radius = r.width * 0.15f, center = Offset(r.center.x, r.top + r.height * 0.14f), alpha = alpha)
            } else {
                val pts = DOT_LAYOUTS[rank - 1]
                val w = r.width * (if (rank <= 4) 0.16f else 0.12f)
                val h = r.height * (if (rank <= 3) 0.34f else if (rank <= 6) 0.26f else 0.2f)
                pts.forEachIndexed { i, (fx, fy) ->
                    val accent = (rank == 5 && i == 2) || (rank == 9 && i % 3 == 1) || (rank == 7 && i == 1)
                    drawStick(
                        Offset(r.left + fx * r.width, r.top + fy * r.height),
                        w, h, if (accent) skin.bambooAccent else skin.bamboo, skin, alpha,
                    )
                }
            }
        }
        Suit.CHARACTERS -> {
            val numText = if (skin.arabicNumbers) rank.toString() else CHINESE_NUMBERS[rank - 1]
            val num = glyphs.get(this, numText, r.height * 0.36f, skin.charNumber, bold = true)
            drawCenteredText(num, r.center.x, r.top + r.height * 0.26f, alpha)
            val sym = glyphs.get(this, "萬", r.height * 0.4f, skin.charSymbol, bold = true)
            drawCenteredText(sym, r.center.x, r.top + r.height * 0.72f, alpha)
        }
        Suit.WIND -> {
            val ch = glyphs.get(this, WIND_CHARS[rank], r.height * 0.55f, skin.wind, bold = true)
            drawCenteredText(ch, r.center.x, r.center.y + r.height * 0.04f, alpha)
            val letter = glyphs.get(this, WIND_LETTERS[rank], r.height * 0.18f, skin.charSymbol, bold = true)
            drawCenteredText(letter, r.left + r.width * 0.12f, r.top + r.height * 0.08f, alpha)
        }
        Suit.DRAGON -> {
            when (rank) {
                0 -> drawCenteredText(glyphs.get(this, "中", r.height * 0.6f, skin.red, bold = true), r.center.x, r.center.y, alpha)
                1 -> drawCenteredText(glyphs.get(this, "發", r.height * 0.58f, skin.green, bold = true), r.center.x, r.center.y, alpha)
                else -> {
                    val w = r.width * 0.78f
                    val h = r.height * 0.7f
                    val tl = Offset(r.center.x - w / 2, r.center.y - h / 2)
                    drawRoundRect(skin.blue, tl, Size(w, h), CornerRadius(w * 0.08f), style = Stroke(width = r.width * 0.09f), alpha = alpha)
                    drawRoundRect(
                        skin.blue,
                        Offset(tl.x + w * 0.2f, tl.y + h * 0.2f),
                        Size(w * 0.6f, h * 0.6f),
                        CornerRadius(w * 0.05f),
                        style = Stroke(width = r.width * 0.04f),
                        alpha = alpha,
                    )
                }
            }
        }
        Suit.FLOWER -> {
            val g = glyphs.get(this, FLOWERS[rank], r.height * 0.5f, Color.Black)
            drawCenteredText(g, r.center.x, r.center.y, alpha)
            drawCenteredText(glyphs.get(this, "花", r.height * 0.16f, skin.charSymbol, true), r.right - r.width * 0.1f, r.top + r.height * 0.08f, alpha)
        }
        Suit.SEASON -> {
            val g = glyphs.get(this, SEASONS[rank], r.height * 0.5f, Color.Black)
            drawCenteredText(g, r.center.x, r.center.y, alpha)
            drawCenteredText(glyphs.get(this, "季", r.height * 0.16f, skin.charNumber, true), r.right - r.width * 0.1f, r.top + r.height * 0.08f, alpha)
        }
    }
}

private fun DrawScope.drawStick(center: Offset, w: Float, h: Float, color: Color, skin: TileSkin, alpha: Float) {
    val tl = Offset(center.x - w / 2, center.y - h / 2)
    if (skin.outlineOnly) {
        drawRoundRect(color, tl, Size(w, h), CornerRadius(w / 2), style = Stroke(width = w * 0.28f), alpha = alpha)
    } else {
        drawRoundRect(color, tl, Size(w, h), CornerRadius(w / 2), alpha = alpha)
        drawLine(skin.face, Offset(tl.x + w * 0.15f, center.y), Offset(tl.x + w * 0.85f, center.y), strokeWidth = maxOf(1f, h * 0.07f), alpha = alpha)
    }
}
