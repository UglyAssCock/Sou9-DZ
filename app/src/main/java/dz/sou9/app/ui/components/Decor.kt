package dz.sou9.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dz.sou9.app.ui.theme.Display
import dz.sou9.app.ui.theme.Sou9Colors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** True when the system has animations turned off; the scrolling ribbons then stand still. */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
private fun Modifier.marqueeUnlessReduced(velocity: androidx.compose.ui.unit.Dp): Modifier =
    if (LocalReduceMotion.current) this else this.basicMarquee(iterations = Int.MAX_VALUE, velocity = velocity)

/** Zig-zag starburst, used for price stickers ("-18%", "Top prix"). */
class StarburstShape(private val points: Int = 14, private val depth: Float = 0.14f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = Offset(size.width / 2, size.height / 2)
        val rOuter = minOf(size.width, size.height) / 2
        val rInner = rOuter * (1 - depth)
        val path = Path()
        val steps = points * 2
        for (i in 0 until steps) {
            val r = if (i % 2 == 0) rOuter else rInner
            val a = (i.toDouble() / steps) * 2 * PI - PI / 2
            val x = c.x + (r * cos(a)).toFloat()
            val y = c.y + (r * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

@Composable
fun Sticker(
    top: String,
    bottom: String? = null,
    modifier: Modifier = Modifier,
    color: Color = Sou9Colors.Pink,
    textColor: Color = Color.White,
    rotation: Float = 12f,
    size: Int = 64,
) {
    Box(
        modifier
            .rotate(rotation)
            .size(size.dp)
            .background(color, StarburstShape()),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(top, color = textColor, fontFamily = Display, fontWeight = FontWeight.ExtraBold,
                fontSize = (size * 0.24f).sp, lineHeight = (size * 0.24f).sp)
            if (bottom != null) {
                Text(bottom, color = textColor, style = MaterialTheme.typography.labelSmall,
                    fontSize = (size * 0.13f).sp, lineHeight = (size * 0.14f).sp)
            }
        }
    }
}

/** Black announcement bar that scrolls forever, like a shop's top banner. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TickerBar(items: List<String>, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(Sou9Colors.Ink).padding(vertical = 7.dp)) {
        Row(Modifier.marqueeUnlessReduced(40.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(3) {
                items.forEachIndexed { i, t ->
                    Text(t.uppercase(), color = if (i % 2 == 1) Sou9Colors.Sun else Sou9Colors.Cream,
                        style = MaterialTheme.typography.labelSmall)
                    Text("✱", color = Sou9Colors.Tomato, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** Two crossing tilted bands of scrolling words. */
@Composable
fun CrossedRibbons(words: List<String>, modifier: Modifier = Modifier) {
    val width = LocalConfiguration.current.screenWidthDp.dp + 80.dp
    Box(modifier.fillMaxWidth().clipToBounds().padding(vertical = 26.dp), contentAlignment = Alignment.Center) {
        Ribbon(words.reversed(), Sou9Colors.Pink, Sou9Colors.Ink, rotation = 4f, width = width, velocity = 28)
        Ribbon(words, Sou9Colors.Ink, Sou9Colors.Cream, rotation = -3.5f, width = width, velocity = 36)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Ribbon(words: List<String>, bg: Color, fg: Color, rotation: Float, width: androidx.compose.ui.unit.Dp, velocity: Int) {
    Box(Modifier.requiredWidth(width).rotate(rotation).background(bg).padding(vertical = 9.dp)) {
        Row(Modifier.marqueeUnlessReduced(velocity.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(4) {
                words.forEach { w ->
                    Text(w.uppercase(), color = fg, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    Text("  ✱  ", color = Sou9Colors.Tomato, fontFamily = Display, fontSize = 22.sp)
                }
            }
        }
    }
}
