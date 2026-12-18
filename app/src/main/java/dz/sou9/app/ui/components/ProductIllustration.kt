package dz.sou9.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import dz.sou9.app.ui.theme.Sou9Colors
import dz.sou9.app.util.normalizeForSearch

/**
 * What a product looks like, guessed from its name and category. Used to draw an
 * illustration when a product has no photo (demo data, or a store feed without images).
 */
enum class ProductKind {
    PHONE, TABLET, TV, HEADPHONES, WATCH, SPEAKER, CAMERA, CONSOLE, GAMEPAD, BOX, LAPTOP, MOUSE, KEYBOARD, CHIP,
    AC, RADIATOR, FRIDGE, WASHER, STOVE, MICROWAVE, HAIRDRYER, STRAIGHTENER,
    SNEAKER, TSHIRT, JACKET, PANTS, DRESS, BAG, GLASSES,
    SOFA, BED, WARDROBE, TABLE, CHAIR,
    BOTTLE, JAR, SACK, PERFUME,
    TIRE, BATTERY, HELMET,
    BIKE, SCOOTER, TREADMILL, DUMBBELL, BALL, MAT, RACKET,
    GENERIC;

    companion object {
        // Order matters: the first rule that matches wins ("meuble tv" is furniture, "eau de parfum" is perfume).
        private val rules: List<Pair<Regex, ProductKind>> = listOf(
            "meuble tv" to TABLE,
            "meuble|armoire|commode" to WARDROBE,
            "parfum|serum" to PERFUME,
            "huile|\\beau\\b|shampoing|gel douche|bouteille|soda|jus" to BOTTLE,
            "semoule|sucre|pates|\\briz\\b|farine|lentilles" to SACK,
            "cafe|\\bthe\\b|lait|dattes|fromage|creme|confiture|miel" to JAR,
            "pneu" to TIRE,
            "batterie" to BATTERY,
            "casque moto|casque integral" to HELMET,
            "casque|ecouteurs|airpods|buds" to HEADPHONES,
            "montre|watch" to WATCH,
            "tablette|galaxy tab|ipad|autoradio" to TABLET,
            "tv box|demodulateur|recepteur" to BOX,
            "manette" to GAMEPAD,
            "playstation|ps5|ps4|xbox|nintendo|console" to CONSOLE,
            "macbook|laptop|pc portable|ideapad|victus|tuf gaming|vivobook|thinkpad|ordinateur portable" to LAPTOP,
            "souris" to MOUSE,
            "clavier" to KEYBOARD,
            "ssd|disque dur|cle usb" to CHIP,
            "\\btv\\b|televiseur|ecran|moniteur" to TV,
            "enceinte|haut parleur" to SPEAKER,
            "appareil photo|dashcam|camera" to CAMERA,
            "climatiseur" to AC,
            "chauffage|radiateur" to RADIATOR,
            "refrigerateur|frigo|congelateur" to FRIDGE,
            "machine a laver|lave linge|lave vaisselle" to WASHER,
            "cuisiniere|four\\b" to STOVE,
            "micro ondes" to MICROWAVE,
            "lisseur|tondeuse|brosse a dents" to STRAIGHTENER,
            "seche cheveux|aspirateur|robot|fer a repasser|mixeur|blender" to HAIRDRYER,
            "baskets|chaussures|sneakers|espadrilles" to SNEAKER,
            "veste|survetement|blouson|manteau|doudoune" to JACKET,
            "jean|pantalon" to PANTS,
            "robe|abaya|djellaba|gandoura" to DRESS,
            "t shirt|tshirt|maillot|polo|chemise" to TSHIRT,
            "\\bsac\\b|cartable" to BAG,
            "lunettes" to GLASSES,
            "salon|canape|fauteuil" to SOFA,
            "matelas|\\blit\\b" to BED,
            "\\bchaise\\b|siege|tabouret" to CHAIR,
            "table|bureau" to TABLE,
            "trottinette" to SCOOTER,
            "velo" to BIKE,
            "tapis de course" to TREADMILL,
            "tapis" to MAT,
            "halteres|banc de musculation|kettlebell" to DUMBBELL,
            "ballon" to BALL,
            "raquette" to RACKET,
            "smartphone|telephone|iphone|galaxy|redmi|poco|pixel|honor|infinix|tecno|realme|oppo|xiaomi|nokia" to PHONE,
        ).map { (k, v) -> Regex(k) to v }

        private val byCategory = mapOf(
            "smartphones" to PHONE, "electronics" to SPEAKER, "computers-gaming" to LAPTOP,
            "home-appliances" to FRIDGE, "fashion" to TSHIRT, "furniture" to SOFA, "groceries" to JAR,
            "beauty" to PERFUME, "automotive" to TIRE, "sports" to BALL,
        )

        fun guess(name: String, categorySlug: String?): ProductKind {
            val n = " ${normalizeForSearch(name)} "
            return rules.firstOrNull { it.first.containsMatchIn(n) }?.second ?: byCategory[categorySlug] ?: GENERIC
        }
    }
}

/** Product colours: picked per product so a grid of phones doesn't look identical. */
private val bodyColors = listOf(
    Color(0xFF2B2B2E), Color(0xFFF2F2F0), Color(0xFF9DB4C8), Color(0xFF3D5AFE), Color(0xFFE53935),
    Color(0xFF2E9D63), Color(0xFFFFB300), Color(0xFF8E5BD8), Color(0xFF00897B), Color(0xFFB07A4B),
)

fun productBodyColor(seed: String): Color = bodyColors[Math.floorMod(seed.hashCode(), bodyColors.size)]

private val ink = Sou9Colors.Ink
private val white = Color(0xFFFDFDFB)
private val silver = Color(0xFFC9CED6)
private val glass = Color(0xFF26323F)

/** Flat, outlined product drawing in the app's sticker style. */
@Composable
fun ProductIllustration(kind: ProductKind, body: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension * 0.92f
        val ox = (size.width - s) / 2
        val oy = (size.height - s) / 2
        val k = Kit(this, ox, oy, s)
        // soft floor shadow
        drawOval(Color.Black.copy(alpha = 0.10f), Offset(ox + s * 0.2f, oy + s * 0.88f), Size(s * 0.6f, s * 0.06f))
        k.draw(kind, body)
    }
}

private class Kit(val d: DrawScope, val ox: Float, val oy: Float, val s: Float) {
    private val line get() = s * 0.014f
    fun x(f: Float) = ox + f * s
    fun y(f: Float) = oy + f * s
    fun o(fx: Float, fy: Float) = Offset(x(fx), y(fy))

    fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float, fill: Color, stroke: Boolean = true) {
        val tl = o(l, t); val sz = Size((r - l) * s, (b - t) * s); val cr = CornerRadius(rad * s)
        d.drawRoundRect(fill, tl, sz, cr)
        if (stroke) d.drawRoundRect(ink, tl, sz, cr, style = Stroke(line))
    }

    fun rrBrush(l: Float, t: Float, r: Float, b: Float, rad: Float, brush: Brush) =
        d.drawRoundRect(brush, o(l, t), Size((r - l) * s, (b - t) * s), CornerRadius(rad * s))

    fun circle(cx: Float, cy: Float, r: Float, fill: Color, stroke: Boolean = true) {
        d.drawCircle(fill, r * s, o(cx, cy))
        if (stroke) d.drawCircle(ink, r * s, o(cx, cy), style = Stroke(line))
    }

    fun ring(cx: Float, cy: Float, r: Float, w: Float, color: Color = ink) =
        d.drawCircle(color, r * s, o(cx, cy), style = Stroke(w * s))

    fun ln(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 0.014f, color: Color = ink) =
        d.drawLine(color, o(x1, y1), o(x2, y2), w * s, cap = StrokeCap.Round)

    fun poly(fill: Color, vararg pts: Float) {
        val p = Path().apply {
            moveTo(x(pts[0]), y(pts[1]))
            var i = 2
            while (i < pts.size) { lineTo(x(pts[i]), y(pts[i + 1])); i += 2 }
            close()
        }
        d.drawPath(p, fill)
        d.drawPath(p, ink, style = Stroke(line))
    }

    fun shine(l: Float, t: Float, r: Float, b: Float) =
        rr(l, t, r, b, (r - l) / 2, Color.White.copy(alpha = 0.45f), stroke = false)

    private val screen = Brush.linearGradient(listOf(Color(0xFF4F8DFF), Color(0xFFB65CFF), Color(0xFFFF8A5B)))

    fun draw(kind: ProductKind, c: Color) {
        val dark = lerp(c, Color.Black, 0.25f)
        when (kind) {
            ProductKind.PHONE -> {
                rr(0.32f, 0.10f, 0.68f, 0.88f, 0.07f, c)
                rr(0.36f, 0.15f, 0.53f, 0.36f, 0.05f, dark)
                circle(0.405f, 0.20f, 0.032f, glass); circle(0.405f, 0.30f, 0.032f, glass); circle(0.48f, 0.25f, 0.026f, glass)
                circle(0.48f, 0.32f, 0.01f, Color(0xFFFFF2B0), stroke = false)
                shine(0.62f, 0.2f, 0.645f, 0.6f)
            }
            ProductKind.TABLET -> {
                rr(0.14f, 0.22f, 0.86f, 0.76f, 0.05f, ink)
                rrBrush(0.18f, 0.26f, 0.82f, 0.72f, 0.03f, screen)
                circle(0.5f, 0.24f, 0.008f, glass, stroke = false)
            }
            ProductKind.TV -> {
                rr(0.08f, 0.18f, 0.92f, 0.68f, 0.02f, ink)
                rrBrush(0.11f, 0.21f, 0.89f, 0.65f, 0.01f, screen)
                poly(silver, 0.44f, 0.68f, 0.56f, 0.68f, 0.6f, 0.78f, 0.4f, 0.78f)
                rr(0.3f, 0.78f, 0.7f, 0.82f, 0.02f, silver)
            }
            ProductKind.HEADPHONES -> {
                d.drawArc(ink, 180f, 180f, false, o(0.24f, 0.16f), Size(0.52f * s, 0.62f * s), style = Stroke(0.07f * s, cap = StrokeCap.Round))
                d.drawArc(c, 180f, 180f, false, o(0.24f, 0.16f), Size(0.52f * s, 0.62f * s), style = Stroke(0.04f * s, cap = StrokeCap.Round))
                rr(0.16f, 0.42f, 0.34f, 0.74f, 0.08f, c); rr(0.66f, 0.42f, 0.84f, 0.74f, 0.08f, c)
                rr(0.3f, 0.47f, 0.36f, 0.69f, 0.03f, dark); rr(0.64f, 0.47f, 0.7f, 0.69f, 0.03f, dark)
            }
            ProductKind.WATCH -> {
                rr(0.4f, 0.08f, 0.6f, 0.92f, 0.06f, c)
                rr(0.29f, 0.28f, 0.71f, 0.72f, 0.11f, ink)
                rr(0.32f, 0.31f, 0.68f, 0.69f, 0.09f, glass)
                ring(0.5f, 0.5f, 0.11f, 0.025f, Sou9Colors.Lime)
                d.drawArc(Sou9Colors.Pink, -90f, 230f, false, o(0.43f, 0.43f), Size(0.14f * s, 0.14f * s), style = Stroke(0.02f * s, cap = StrokeCap.Round))
                rr(0.71f, 0.42f, 0.74f, 0.5f, 0.01f, silver)
            }
            ProductKind.SPEAKER -> {
                rr(0.14f, 0.34f, 0.86f, 0.66f, 0.16f, c)
                circle(0.26f, 0.5f, 0.09f, dark); circle(0.74f, 0.5f, 0.09f, dark)
                for (i in 0..5) ln(0.38f + i * 0.048f, 0.4f, 0.38f + i * 0.048f, 0.6f, 0.012f, dark)
                shine(0.3f, 0.37f, 0.7f, 0.39f)
            }
            ProductKind.CAMERA -> {
                rr(0.36f, 0.22f, 0.56f, 0.34f, 0.03f, ink)
                rr(0.14f, 0.3f, 0.86f, 0.74f, 0.07f, ink)
                rr(0.14f, 0.42f, 0.86f, 0.62f, 0.0f, c, stroke = false)
                circle(0.5f, 0.52f, 0.17f, silver); circle(0.5f, 0.52f, 0.12f, glass); circle(0.46f, 0.48f, 0.03f, Color(0x88FFFFFF), stroke = false)
                circle(0.76f, 0.36f, 0.03f, Sou9Colors.Tomato, stroke = false)
            }
            ProductKind.CONSOLE -> {
                rr(0.30f, 0.1f, 0.62f, 0.86f, 0.06f, white)
                rr(0.42f, 0.1f, 0.50f, 0.86f, 0.02f, ink)
                rr(0.24f, 0.84f, 0.68f, 0.9f, 0.02f, ink)
                circle(0.36f, 0.78f, 0.015f, c, stroke = false)
            }
            ProductKind.GAMEPAD -> {
                circle(0.3f, 0.6f, 0.13f, c); circle(0.7f, 0.6f, 0.13f, c)
                rr(0.2f, 0.36f, 0.8f, 0.64f, 0.12f, c)
                rr(0.24f, 0.46f, 0.36f, 0.5f, 0.01f, ink, stroke = false); rr(0.28f, 0.42f, 0.32f, 0.54f, 0.01f, ink, stroke = false)
                circle(0.68f, 0.44f, 0.025f, Sou9Colors.Sun); circle(0.74f, 0.5f, 0.025f, Sou9Colors.Pink)
                circle(0.62f, 0.5f, 0.025f, Sou9Colors.Sky); circle(0.68f, 0.56f, 0.025f, Sou9Colors.Lime)
                circle(0.42f, 0.58f, 0.045f, ink); circle(0.58f, 0.58f, 0.045f, ink)
            }
            ProductKind.BOX -> {
                rr(0.22f, 0.44f, 0.78f, 0.64f, 0.04f, ink)
                circle(0.68f, 0.54f, 0.018f, Sou9Colors.Lime, stroke = false)
                rr(0.3f, 0.52f, 0.5f, 0.56f, 0.01f, c, stroke = false)
                rr(0.36f, 0.24f, 0.64f, 0.38f, 0.04f, c); ln(0.4f, 0.31f, 0.6f, 0.31f, 0.012f, ink)
            }
            ProductKind.LAPTOP -> {
                rr(0.2f, 0.18f, 0.8f, 0.62f, 0.03f, ink)
                rrBrush(0.23f, 0.21f, 0.77f, 0.59f, 0.01f, screen)
                poly(c, 0.12f, 0.64f, 0.88f, 0.64f, 0.94f, 0.74f, 0.06f, 0.74f)
                rr(0.42f, 0.66f, 0.58f, 0.69f, 0.01f, dark, stroke = false)
            }
            ProductKind.MOUSE -> {
                rr(0.34f, 0.16f, 0.66f, 0.84f, 0.16f, c)
                ln(0.5f, 0.17f, 0.5f, 0.42f); ln(0.35f, 0.42f, 0.65f, 0.42f)
                rr(0.475f, 0.24f, 0.525f, 0.34f, 0.025f, ink)
                ln(0.38f, 0.62f, 0.62f, 0.62f, 0.02f, Sou9Colors.Pink)
            }
            ProductKind.KEYBOARD -> {
                rr(0.08f, 0.34f, 0.92f, 0.66f, 0.04f, c)
                for (row in 0..2) for (col in 0..9) {
                    val l = 0.12f + col * 0.079f; val t = 0.38f + row * 0.075f
                    rr(l, t, l + 0.06f, t + 0.055f, 0.01f, white)
                }
                rr(0.28f, 0.6f, 0.72f, 0.64f, 0.01f, white)
            }
            ProductKind.CHIP -> {
                rr(0.12f, 0.4f, 0.88f, 0.6f, 0.02f, ink)
                rr(0.2f, 0.44f, 0.4f, 0.56f, 0.01f, c, stroke = false); rr(0.46f, 0.44f, 0.66f, 0.56f, 0.01f, glass, stroke = false)
                for (i in 0..5) rr(0.72f + i * 0.025f, 0.46f, 0.735f + i * 0.025f, 0.54f, 0.0f, Sou9Colors.Sun, stroke = false)
            }
            ProductKind.AC -> {
                rr(0.08f, 0.3f, 0.92f, 0.58f, 0.08f, white)
                ln(0.14f, 0.5f, 0.86f, 0.5f, 0.012f)
                rr(0.7f, 0.36f, 0.84f, 0.42f, 0.02f, glass)
                ln(0.18f, 0.36f, 0.6f, 0.36f, 0.008f, silver)
                for (i in 0..2) {
                    val xx = 0.32f + i * 0.18f
                    d.drawArc(c, 20f, 140f, false, o(xx - 0.07f, 0.56f + i * 0.0f), Size(0.14f * s, 0.14f * s), style = Stroke(0.02f * s, cap = StrokeCap.Round))
                    d.drawArc(c, 20f, 140f, false, o(xx - 0.07f, 0.64f), Size(0.14f * s, 0.14f * s), style = Stroke(0.02f * s, cap = StrokeCap.Round))
                }
            }
            ProductKind.RADIATOR -> {
                rr(0.16f, 0.28f, 0.84f, 0.76f, 0.05f, white)
                for (i in 0..6) rr(0.22f + i * 0.083f, 0.34f, 0.26f + i * 0.083f, 0.64f, 0.02f, c)
                rr(0.2f, 0.68f, 0.8f, 0.72f, 0.01f, Sou9Colors.Tomato, stroke = false)
            }
            ProductKind.FRIDGE -> {
                rr(0.28f, 0.08f, 0.72f, 0.9f, 0.05f, c)
                ln(0.28f, 0.38f, 0.72f, 0.38f)
                rr(0.34f, 0.18f, 0.37f, 0.32f, 0.015f, ink); rr(0.34f, 0.44f, 0.37f, 0.62f, 0.015f, ink)
                shine(0.64f, 0.14f, 0.665f, 0.34f); shine(0.64f, 0.44f, 0.665f, 0.84f)
            }
            ProductKind.WASHER -> {
                rr(0.22f, 0.12f, 0.78f, 0.88f, 0.05f, white)
                ln(0.22f, 0.27f, 0.78f, 0.27f)
                circle(0.32f, 0.195f, 0.025f, c); rr(0.5f, 0.17f, 0.7f, 0.22f, 0.02f, glass)
                circle(0.5f, 0.57f, 0.19f, silver); circle(0.5f, 0.57f, 0.14f, Color(0xFF7FC8F8))
                d.drawArc(Color.White.copy(alpha = 0.7f), 200f, 70f, false, o(0.4f, 0.47f), Size(0.2f * s, 0.2f * s), style = Stroke(0.02f * s, cap = StrokeCap.Round))
            }
            ProductKind.STOVE -> {
                rr(0.2f, 0.22f, 0.8f, 0.88f, 0.04f, white)
                rr(0.2f, 0.22f, 0.8f, 0.34f, 0.04f, ink)
                for (i in 0..3) circle(0.29f + i * 0.14f, 0.28f, 0.035f, c)
                for (i in 0..3) circle(0.29f + i * 0.14f, 0.41f, 0.025f, silver)
                rr(0.28f, 0.5f, 0.72f, 0.8f, 0.03f, glass)
                ln(0.32f, 0.48f, 0.68f, 0.48f, 0.016f)
            }
            ProductKind.MICROWAVE -> {
                rr(0.1f, 0.3f, 0.9f, 0.72f, 0.04f, c)
                rr(0.15f, 0.36f, 0.64f, 0.66f, 0.03f, glass)
                for (i in 0..2) rr(0.7f, 0.38f + i * 0.08f, 0.84f, 0.43f + i * 0.08f, 0.01f, white)
                shine(0.18f, 0.39f, 0.35f, 0.41f)
            }
            ProductKind.HAIRDRYER -> {
                rr(0.36f, 0.46f, 0.5f, 0.84f, 0.06f, c)
                rr(0.16f, 0.24f, 0.66f, 0.5f, 0.13f, c)
                rr(0.64f, 0.3f, 0.84f, 0.44f, 0.03f, dark)
                circle(0.28f, 0.37f, 0.07f, dark)
                circle(0.43f, 0.6f, 0.02f, white)
            }
            ProductKind.STRAIGHTENER -> {
                d.turn(-20f, o(0.5f, 0.5f)) {
                    rr(0.44f, 0.1f, 0.5f, 0.86f, 0.03f, c); rr(0.5f, 0.1f, 0.56f, 0.86f, 0.03f, dark)
                    rr(0.445f, 0.12f, 0.495f, 0.48f, 0.01f, silver, stroke = false)
                    circle(0.5f, 0.86f, 0.03f, ink)
                }
            }
            ProductKind.SNEAKER -> {
                poly(c, 0.1f, 0.66f, 0.16f, 0.46f, 0.36f, 0.42f, 0.5f, 0.28f, 0.66f, 0.3f, 0.7f, 0.46f, 0.9f, 0.56f, 0.92f, 0.66f)
                rr(0.08f, 0.64f, 0.94f, 0.74f, 0.04f, white)
                for (i in 0..2) ln(0.44f + i * 0.05f, 0.38f + i * 0.02f, 0.52f + i * 0.05f, 0.42f + i * 0.03f, 0.012f, white)
                poly(white, 0.3f, 0.6f, 0.52f, 0.5f, 0.7f, 0.56f, 0.5f, 0.58f)
            }
            ProductKind.TSHIRT, ProductKind.JACKET -> {
                val long = kind == ProductKind.JACKET
                if (long) poly(c, 0.3f, 0.2f, 0.08f, 0.38f, 0.1f, 0.84f, 0.22f, 0.84f, 0.24f, 0.46f, 0.3f, 0.4f)
                if (long) poly(c, 0.7f, 0.2f, 0.92f, 0.38f, 0.9f, 0.84f, 0.78f, 0.84f, 0.76f, 0.46f, 0.7f, 0.4f)
                poly(c, 0.36f, 0.16f, 0.64f, 0.16f, 0.88f, 0.3f, 0.8f, 0.44f, 0.72f, 0.4f, 0.72f, 0.86f, 0.28f, 0.86f, 0.28f, 0.4f, 0.2f, 0.44f, 0.12f, 0.3f)
                d.drawArc(ink, 0f, 180f, false, o(0.42f, 0.1f), Size(0.16f * s, 0.12f * s), style = Stroke(line))
                if (long) ln(0.5f, 0.22f, 0.5f, 0.86f, 0.012f) else rr(0.38f, 0.42f, 0.62f, 0.58f, 0.04f, white.copy(alpha = 0.6f), stroke = false)
            }
            ProductKind.PANTS -> {
                poly(c, 0.3f, 0.12f, 0.7f, 0.12f, 0.74f, 0.88f, 0.56f, 0.88f, 0.5f, 0.36f, 0.44f, 0.88f, 0.26f, 0.88f)
                rr(0.3f, 0.12f, 0.7f, 0.18f, 0.0f, dark)
                ln(0.36f, 0.24f, 0.42f, 0.3f, 0.01f, Sou9Colors.Sun); ln(0.64f, 0.24f, 0.58f, 0.3f, 0.01f, Sou9Colors.Sun)
            }
            ProductKind.DRESS -> {
                poly(c, 0.38f, 0.12f, 0.62f, 0.12f, 0.66f, 0.38f, 0.84f, 0.88f, 0.16f, 0.88f, 0.34f, 0.38f)
                rr(0.33f, 0.36f, 0.67f, 0.42f, 0.02f, Sou9Colors.Sun)
                for (i in 0..4) circle(0.28f + i * 0.11f, 0.8f, 0.018f, Sou9Colors.Sun, stroke = false)
            }
            ProductKind.BAG -> {
                d.drawArc(ink, 180f, 180f, false, o(0.32f, 0.2f), Size(0.36f * s, 0.4f * s), style = Stroke(0.035f * s))
                rr(0.2f, 0.38f, 0.8f, 0.84f, 0.07f, c)
                rr(0.2f, 0.38f, 0.8f, 0.52f, 0.07f, dark)
                rr(0.45f, 0.48f, 0.55f, 0.56f, 0.02f, Sou9Colors.Sun)
            }
            ProductKind.GLASSES -> {
                rr(0.12f, 0.4f, 0.44f, 0.62f, 0.09f, glass); rr(0.56f, 0.4f, 0.88f, 0.62f, 0.09f, glass)
                d.drawArc(ink, 200f, 140f, false, o(0.42f, 0.42f), Size(0.16f * s, 0.1f * s), style = Stroke(0.025f * s))
                ln(0.12f, 0.44f, 0.06f, 0.4f, 0.02f); ln(0.88f, 0.44f, 0.94f, 0.4f, 0.02f)
                shine(0.18f, 0.45f, 0.3f, 0.47f); shine(0.62f, 0.45f, 0.74f, 0.47f)
            }
            ProductKind.SOFA -> {
                rr(0.14f, 0.3f, 0.86f, 0.58f, 0.06f, c)
                rr(0.14f, 0.54f, 0.86f, 0.7f, 0.04f, dark)
                rr(0.06f, 0.42f, 0.2f, 0.74f, 0.05f, c); rr(0.8f, 0.42f, 0.94f, 0.74f, 0.05f, c)
                ln(0.5f, 0.32f, 0.5f, 0.56f, 0.01f)
                rr(0.12f, 0.74f, 0.16f, 0.8f, 0.01f, ink); rr(0.84f, 0.74f, 0.88f, 0.8f, 0.01f, ink)
            }
            ProductKind.BED -> {
                rr(0.08f, 0.28f, 0.18f, 0.78f, 0.03f, c)
                rr(0.12f, 0.5f, 0.92f, 0.62f, 0.03f, white)
                rr(0.12f, 0.62f, 0.92f, 0.72f, 0.02f, dark)
                rr(0.2f, 0.42f, 0.36f, 0.52f, 0.04f, white)
                rr(0.4f, 0.46f, 0.92f, 0.56f, 0.03f, Sou9Colors.Sky)
                rr(0.88f, 0.72f, 0.91f, 0.8f, 0.0f, ink); rr(0.13f, 0.72f, 0.16f, 0.8f, 0.0f, ink)
            }
            ProductKind.WARDROBE -> {
                rr(0.22f, 0.1f, 0.78f, 0.86f, 0.03f, c)
                ln(0.41f, 0.1f, 0.41f, 0.86f); ln(0.59f, 0.1f, 0.59f, 0.86f)
                rr(0.43f, 0.16f, 0.57f, 0.8f, 0.02f, Color(0xFFDCEAF5))
                circle(0.38f, 0.48f, 0.015f, ink); circle(0.62f, 0.48f, 0.015f, ink)
                rr(0.24f, 0.86f, 0.28f, 0.9f, 0.0f, ink); rr(0.72f, 0.86f, 0.76f, 0.9f, 0.0f, ink)
            }
            ProductKind.TABLE -> {
                rr(0.1f, 0.4f, 0.9f, 0.47f, 0.02f, c)
                rr(0.16f, 0.47f, 0.2f, 0.84f, 0.01f, dark); rr(0.8f, 0.47f, 0.84f, 0.84f, 0.01f, dark)
                rr(0.3f, 0.47f, 0.34f, 0.76f, 0.01f, dark); rr(0.66f, 0.47f, 0.7f, 0.76f, 0.01f, dark)
                rr(0.4f, 0.3f, 0.5f, 0.4f, 0.03f, Sou9Colors.Lime)
            }
            ProductKind.CHAIR -> {
                rr(0.34f, 0.12f, 0.66f, 0.46f, 0.06f, c)
                rr(0.3f, 0.48f, 0.7f, 0.58f, 0.04f, c)
                rr(0.48f, 0.58f, 0.52f, 0.76f, 0.0f, ink)
                ln(0.24f, 0.8f, 0.76f, 0.8f, 0.025f); circle(0.24f, 0.84f, 0.03f, ink); circle(0.76f, 0.84f, 0.03f, ink); circle(0.5f, 0.84f, 0.03f, ink)
            }
            ProductKind.BOTTLE -> {
                rr(0.44f, 0.08f, 0.56f, 0.16f, 0.02f, Sou9Colors.Tomato)
                poly(c.copy(alpha = 0.85f), 0.44f, 0.16f, 0.56f, 0.16f, 0.56f, 0.24f, 0.68f, 0.34f, 0.68f, 0.88f, 0.32f, 0.88f, 0.32f, 0.34f, 0.44f, 0.24f)
                rr(0.32f, 0.48f, 0.68f, 0.7f, 0.0f, white)
                rr(0.38f, 0.54f, 0.62f, 0.58f, 0.01f, Sou9Colors.Tomato, stroke = false); rr(0.38f, 0.62f, 0.56f, 0.64f, 0.01f, silver, stroke = false)
                shine(0.6f, 0.36f, 0.63f, 0.46f)
            }
            ProductKind.JAR -> {
                rr(0.3f, 0.16f, 0.7f, 0.28f, 0.03f, c)
                rr(0.26f, 0.26f, 0.74f, 0.86f, 0.08f, Color(0xFFF7E3C3))
                rr(0.26f, 0.44f, 0.74f, 0.7f, 0.0f, c)
                circle(0.5f, 0.57f, 0.08f, white)
                shine(0.66f, 0.3f, 0.69f, 0.42f)
            }
            ProductKind.SACK -> {
                poly(Color(0xFFF1E2C4), 0.24f, 0.3f, 0.76f, 0.3f, 0.82f, 0.86f, 0.18f, 0.86f)
                poly(Color(0xFFF1E2C4), 0.3f, 0.3f, 0.36f, 0.14f, 0.5f, 0.22f, 0.64f, 0.14f, 0.7f, 0.3f)
                rr(0.28f, 0.48f, 0.72f, 0.72f, 0.03f, c)
                ln(0.36f, 0.56f, 0.64f, 0.56f, 0.02f, white); ln(0.36f, 0.64f, 0.56f, 0.64f, 0.015f, white)
            }
            ProductKind.PERFUME -> {
                rr(0.42f, 0.12f, 0.58f, 0.28f, 0.02f, Sou9Colors.Sun)
                rr(0.46f, 0.28f, 0.54f, 0.34f, 0.0f, silver)
                rr(0.26f, 0.34f, 0.74f, 0.86f, 0.08f, c.copy(alpha = 0.55f))
                rr(0.3f, 0.5f, 0.7f, 0.82f, 0.05f, c, stroke = false)
                rr(0.36f, 0.56f, 0.64f, 0.66f, 0.02f, white)
                shine(0.3f, 0.38f, 0.34f, 0.5f)
            }
            ProductKind.TIRE -> {
                circle(0.5f, 0.5f, 0.38f, Color(0xFF2A2A2A))
                for (i in 0 until 16) {
                    val a = Math.toRadians(i * 22.5).toFloat()
                    ln(0.5f + 0.31f * kotlin.math.cos(a), 0.5f + 0.31f * kotlin.math.sin(a), 0.5f + 0.37f * kotlin.math.cos(a), 0.5f + 0.37f * kotlin.math.sin(a), 0.012f, Color(0xFF555555))
                }
                circle(0.5f, 0.5f, 0.21f, silver)
                for (i in 0 until 5) {
                    val a = Math.toRadians(i * 72.0 - 90).toFloat()
                    ln(0.5f, 0.5f, 0.5f + 0.19f * kotlin.math.cos(a), 0.5f + 0.19f * kotlin.math.sin(a), 0.035f, Color(0xFF8D96A3))
                }
                circle(0.5f, 0.5f, 0.05f, c)
            }
            ProductKind.BATTERY -> {
                rr(0.26f, 0.28f, 0.36f, 0.34f, 0.01f, silver); rr(0.64f, 0.28f, 0.74f, 0.34f, 0.01f, silver)
                rr(0.16f, 0.34f, 0.84f, 0.8f, 0.04f, ink)
                rr(0.16f, 0.48f, 0.84f, 0.64f, 0.0f, c, stroke = false)
                ln(0.27f, 0.41f, 0.35f, 0.41f, 0.02f, white); ln(0.31f, 0.37f, 0.31f, 0.45f, 0.02f, white)
                ln(0.65f, 0.41f, 0.73f, 0.41f, 0.02f, white)
            }
            ProductKind.HELMET -> {
                poly(c, 0.16f, 0.66f, 0.16f, 0.5f, 0.24f, 0.3f, 0.42f, 0.18f, 0.6f, 0.18f, 0.78f, 0.3f, 0.86f, 0.5f, 0.86f, 0.72f, 0.3f, 0.78f)
                poly(glass, 0.42f, 0.38f, 0.82f, 0.38f, 0.86f, 0.56f, 0.46f, 0.58f)
                shine(0.5f, 0.42f, 0.7f, 0.44f)
            }
            ProductKind.BIKE, ProductKind.SCOOTER -> {
                val scooter = kind == ProductKind.SCOOTER
                val r = if (scooter) 0.1f else 0.17f
                ring(0.24f, 0.66f, r, 0.03f); ring(0.76f, 0.66f, r, 0.03f)
                if (scooter) {
                    rr(0.24f, 0.62f, 0.7f, 0.68f, 0.02f, c)
                    ln(0.72f, 0.66f, 0.66f, 0.2f, 0.03f, c); ln(0.58f, 0.2f, 0.74f, 0.2f, 0.03f)
                } else {
                    ln(0.24f, 0.66f, 0.44f, 0.66f, 0.03f, c); ln(0.44f, 0.66f, 0.66f, 0.42f, 0.03f, c)
                    ln(0.38f, 0.42f, 0.66f, 0.42f, 0.03f, c); ln(0.24f, 0.66f, 0.38f, 0.42f, 0.03f, c)
                    ln(0.38f, 0.42f, 0.44f, 0.66f, 0.03f, c); ln(0.66f, 0.42f, 0.76f, 0.66f, 0.03f, c)
                    ln(0.34f, 0.36f, 0.44f, 0.36f, 0.035f); ln(0.66f, 0.42f, 0.62f, 0.3f, 0.025f); ln(0.58f, 0.3f, 0.7f, 0.3f, 0.03f)
                }
            }
            ProductKind.TREADMILL -> {
                poly(c, 0.08f, 0.7f, 0.84f, 0.62f, 0.9f, 0.7f, 0.14f, 0.8f)
                ln(0.82f, 0.64f, 0.72f, 0.24f, 0.03f)
                rr(0.6f, 0.18f, 0.82f, 0.28f, 0.03f, ink); rr(0.63f, 0.2f, 0.75f, 0.25f, 0.01f, Sou9Colors.Lime, stroke = false)
                ln(0.7f, 0.34f, 0.5f, 0.38f, 0.025f)
            }
            ProductKind.DUMBBELL -> {
                rr(0.2f, 0.47f, 0.8f, 0.53f, 0.02f, silver)
                rr(0.14f, 0.32f, 0.24f, 0.68f, 0.03f, c); rr(0.76f, 0.32f, 0.86f, 0.68f, 0.03f, c)
                rr(0.24f, 0.37f, 0.3f, 0.63f, 0.02f, dark); rr(0.7f, 0.37f, 0.76f, 0.63f, 0.02f, dark)
            }
            ProductKind.BALL -> {
                circle(0.5f, 0.5f, 0.34f, white)
                poly(ink, 0.5f, 0.4f, 0.585f, 0.46f, 0.555f, 0.56f, 0.445f, 0.56f, 0.415f, 0.46f)
                ln(0.5f, 0.4f, 0.5f, 0.2f, 0.012f); ln(0.585f, 0.46f, 0.78f, 0.4f, 0.012f); ln(0.415f, 0.46f, 0.22f, 0.4f, 0.012f)
                ln(0.555f, 0.56f, 0.66f, 0.76f, 0.012f); ln(0.445f, 0.56f, 0.34f, 0.76f, 0.012f)
                d.drawArc(c, 200f, 60f, false, o(0.2f, 0.2f), Size(0.6f * s, 0.6f * s), style = Stroke(0.03f * s))
            }
            ProductKind.MAT -> {
                rr(0.14f, 0.44f, 0.76f, 0.64f, 0.1f, c)
                circle(0.76f, 0.54f, 0.12f, c); ring(0.76f, 0.54f, 0.06f, 0.012f, dark); circle(0.76f, 0.54f, 0.02f, dark)
            }
            ProductKind.RACKET -> {
                d.turn(-30f, o(0.5f, 0.5f)) {
                    d.drawOval(c, o(0.3f, 0.08f), Size(0.4f * s, 0.5f * s), style = Stroke(0.04f * s))
                    for (i in 1..5) ln(0.3f + i * 0.067f, 0.12f, 0.3f + i * 0.067f, 0.54f, 0.006f, silver)
                    for (i in 1..6) ln(0.32f, 0.08f + i * 0.071f, 0.68f, 0.08f + i * 0.071f, 0.006f, silver)
                    rr(0.47f, 0.58f, 0.53f, 0.92f, 0.02f, ink)
                }
            }
            ProductKind.GENERIC -> {
                rr(0.24f, 0.3f, 0.76f, 0.82f, 0.04f, Color(0xFFE8C9A0))
                poly(Color(0xFFD9B585), 0.24f, 0.3f, 0.36f, 0.18f, 0.88f, 0.18f, 0.76f, 0.3f)
                rr(0.44f, 0.3f, 0.56f, 0.82f, 0.0f, c, stroke = false)
            }
        }
    }
}

private fun lerp(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t, green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t, alpha = a.alpha,
)

private inline fun DrawScope.turn(deg: Float, pivot: Offset, block: () -> Unit) {
    drawContext.transform.rotate(deg, pivot)
    block()
    drawContext.transform.rotate(-deg, pivot)
}
