package dz.sou9.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val scheme = lightColorScheme(
    primary = Sou9Colors.Ink,
    onPrimary = Sou9Colors.Cream,
    secondary = Sou9Colors.Tomato,
    onSecondary = Color.White,
    tertiary = Sou9Colors.Pink,
    background = Sou9Colors.Cream,
    onBackground = Sou9Colors.Ink,
    surface = Sou9Colors.Cream,
    onSurface = Sou9Colors.Ink,
    surfaceVariant = Sou9Colors.CreamDeep,
    onSurfaceVariant = Sou9Colors.InkSoft,
    outline = Sou9Colors.Line,
    error = Sou9Colors.Rise,
)

/** The brand is a single, light, high-contrast look; it does not switch with the system theme. */
@Composable
fun Sou9Theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Sou9Typography, content = content)
}
