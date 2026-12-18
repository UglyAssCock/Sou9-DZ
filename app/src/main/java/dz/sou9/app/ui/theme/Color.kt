package dz.sou9.app.ui.theme

import androidx.compose.ui.graphics.Color

object Sou9Colors {
    val Cream = Color(0xFFFFF6E9)
    val CreamDeep = Color(0xFFF7E8D2)
    val Ink = Color(0xFF17120E)
    val InkSoft = Color(0xFF5B5047)
    val Line = Color(0xFFE6D6C0)

    val Tomato = Color(0xFFFF5A1F)
    val Pink = Color(0xFFFF3E9A)
    val Sun = Color(0xFFFFC531)
    val Lime = Color(0xFFB5E655)
    val Mint = Color(0xFF00A36C)   // nod to the Algerian flag green
    val Sky = Color(0xFF6CC6FF)
    val Lilac = Color(0xFFB9A2FF)

    val Drop = Color(0xFF00A36C)
    val Rise = Color(0xFFE5361B)

    /** Card fills and their softer image-well tint, indexed by Category.accent. */
    private val accents = listOf(
        Tomato to Color(0xFFFFD3BF),
        Sky to Color(0xFFD5EEFF),
        Lilac to Color(0xFFE8DFFF),
        Sun to Color(0xFFFFEDB8),
        Pink to Color(0xFFFFCFE5),
        Color(0xFFC98B5B) to Color(0xFFF1DCC8),
        Lime to Color(0xFFE8F7C8),
        Color(0xFFFF8FB8) to Color(0xFFFFE0EB),
        Color(0xFF9AA3AE) to Color(0xFFE3E7EB),
        Mint to Color(0xFFC6EEDC),
    )

    fun accent(i: Int): Color = accents[Math.floorMod(i, accents.size)].first
    fun accentSoft(i: Int): Color = accents[Math.floorMod(i, accents.size)].second

    /** Text color that reads on a given accent. */
    fun onAccent(i: Int): Color = when (Math.floorMod(i, accents.size)) {
        0, 4, 9 -> Color.White
        else -> Ink
    }
}
