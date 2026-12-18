package dz.sou9.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import dz.sou9.app.data.model.Categories
import dz.sou9.app.data.model.ProductSummary
import dz.sou9.app.ui.theme.Display
import dz.sou9.app.ui.theme.Sou9Colors
import dz.sou9.app.util.formatDzd

private fun accentOf(p: ProductSummary) = Categories.bySlug(p.categorySlug)?.accent ?: 0

/** Product image, or an illustrated placeholder (category glyph + brand) while there is none. */
@Composable
fun ProductArt(p: ProductSummary, modifier: Modifier = Modifier, iconSize: Int = 56) {
    val accent = accentOf(p)
    Box(modifier.background(Sou9Colors.accentSoft(accent)), contentAlignment = Alignment.Center) {
        val placeholder = @Composable {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.size((iconSize * 1.7f).dp).background(Sou9Colors.accent(accent).copy(alpha = 0.22f), CircleShape))
                Icon(categoryIcon(p.categorySlug), null, tint = Sou9Colors.Ink, modifier = Modifier.size(iconSize.dp).rotate(-8f))
                if (p.brand != null) {
                    Text(p.brand.uppercase(), style = MaterialTheme.typography.labelSmall, color = Sou9Colors.Ink.copy(alpha = 0.55f),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
                }
            }
        }
        if (p.imageUrl.isNullOrBlank()) placeholder()
        else SubcomposeAsyncImage(
            model = p.imageUrl, contentDescription = p.name, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(12.dp),
            loading = { placeholder() }, error = { placeholder() },
        )
    }
}

/**
 * The tall colourful card of the home "lineup": a saturated frame around a soft image well,
 * a sticker for the discount, then name, best price and offer count.
 */
@Composable
fun ProductCard(
    p: ProductSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tilt: Float = 0f,
) {
    val accent = accentOf(p)
    val fg = Sou9Colors.onAccent(accent)
    Box(modifier.rotate(tilt)) {
        Column(
            Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Sou9Colors.accent(accent))
                .clickable(onClick = onClick)
                .padding(8.dp)
        ) {
            ProductArt(p, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)), iconSize = 52)
            Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                Text("${p.offerCount} boutique${if (p.offerCount > 1) "s" else ""}", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.8f))
                Spacer(Modifier.height(4.dp))
                Text(p.name, style = MaterialTheme.typography.titleMedium, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.height(40.dp))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text("dès", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.8f))
                        Text(formatDzd(p.bestPrice), fontFamily = Display, fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge, color = fg, maxLines = 1)
                        if (p.referencePrice != null && p.discountPercent > 0) {
                            Text(formatDzd(p.referencePrice), style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.7f),
                                textDecoration = TextDecoration.LineThrough)
                        }
                    }
                    Box(Modifier.size(36.dp).background(Sou9Colors.Ink, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, "Comparer", tint = Sou9Colors.Cream, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        if (p.discountPercent > 0) {
            Sticker("-${p.discountPercent}%", "baisse", Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-10).dp),
                color = if (accent == 4) Sou9Colors.Sun else Sou9Colors.Pink,
                textColor = if (accent == 4) Sou9Colors.Ink else Color.White, size = 60)
        }
    }
}

/** Compact horizontal row used in search results, wishlist and seller pages. */
@Composable
fun ProductRow(
    p: ProductSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wished: Boolean? = null,
    onToggleWish: () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ProductArt(p, Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)), iconSize = 34)
            if (p.discountPercent > 0) {
                Tag("-${p.discountPercent}%", Modifier.padding(6.dp), bg = Sou9Colors.Pink, fg = Color.White)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatDzd(p.bestPrice), style = MaterialTheme.typography.titleLarge)
                if (p.spread > 0) {
                    Text("→ ${formatDzd(p.maxPrice)}", style = MaterialTheme.typography.bodySmall, color = Sou9Colors.InkSoft, maxLines = 1)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storefront, null, Modifier.size(14.dp), tint = Sou9Colors.InkSoft)
                Spacer(Modifier.width(4.dp))
                Text(
                    "${p.offerCount} offre${if (p.offerCount > 1) "s" else ""}" + if (!p.inStock) " · rupture" else "",
                    style = MaterialTheme.typography.bodySmall, color = Sou9Colors.InkSoft,
                )
            }
        }
        if (wished != null) {
            IconButton(onClick = onToggleWish) {
                Icon(if (wished) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (wished) "Retirer des favoris" else "Ajouter aux favoris",
                    tint = if (wished) Sou9Colors.Pink else Sou9Colors.Ink)
            }
        }
    }
}
