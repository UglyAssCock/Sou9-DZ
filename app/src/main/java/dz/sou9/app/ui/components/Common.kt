package dz.sou9.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dz.sou9.app.ui.theme.Sou9Colors

fun categoryIcon(slug: String?): ImageVector = when (slug) {
    "smartphones" -> Icons.Rounded.Smartphone
    "electronics" -> Icons.Rounded.Headphones
    "computers-gaming" -> Icons.Rounded.SportsEsports
    "home-appliances" -> Icons.Rounded.Kitchen
    "fashion" -> Icons.Rounded.Checkroom
    "furniture" -> Icons.Rounded.Chair
    "groceries" -> Icons.Rounded.ShoppingBasket
    "beauty" -> Icons.Rounded.Spa
    "automotive" -> Icons.Rounded.DirectionsCar
    "sports" -> Icons.Rounded.SportsSoccer
    else -> Icons.Rounded.Storefront
}

@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = Sou9Colors.Ink, contentColor: Color = Sou9Colors.Cream) {
    Button(
        onClick = onClick, modifier = modifier.height(48.dp), shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 22.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (icon != null) {
            Spacer(Modifier.width(8.dp)); Icon(icon, null, Modifier.size(18.dp))
        }
    }
}

@Composable
fun OutlinePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.height(36.dp), shape = CircleShape,
        border = BorderStroke(1.5.dp, Sou9Colors.Ink),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Sou9Colors.Ink),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) { Text(text, style = MaterialTheme.typography.labelMedium) }
}

/** "Les bons plans  [12]           (Voir tout)" */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, badge: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.headlineLarge, maxLines = 1, softWrap = false,
                modifier = Modifier.weight(1f, fill = false))
            if (badge != null) {
                Spacer(Modifier.width(8.dp))
                Text(badge, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.background(Sou9Colors.Sun, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp))
            }
        }
        if (action != null) { Spacer(Modifier.width(10.dp)); OutlinePill(action, onAction) }
    }
}

@Composable
fun Tag(text: String, modifier: Modifier = Modifier, bg: Color = Sou9Colors.CreamDeep, fg: Color = Sou9Colors.Ink) {
    Text(text, color = fg, style = MaterialTheme.typography.labelSmall,
        modifier = modifier.background(bg, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp))
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: ImageVector? = null) {
    Row(
        modifier
            .clip(CircleShape)
            .background(if (selected) Sou9Colors.Ink else Color.Transparent)
            .border(1.5.dp, Sou9Colors.Ink, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val fg = if (selected) Sou9Colors.Cream else Sou9Colors.Ink
        if (leading != null) Icon(leading, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Sticker("?", null, color = Sou9Colors.Sun, textColor = Sou9Colors.Ink, rotation = -8f, size = 72)
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.InkSoft, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            InkButton(action, onAction, icon = Icons.AutoMirrored.Rounded.ArrowForward)
        }
    }
}

@Composable
fun ErrorBanner(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(16.dp).background(Color(0xFFFFE1D6), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        OutlinePill("Réessayer", onRetry)
    }
}
