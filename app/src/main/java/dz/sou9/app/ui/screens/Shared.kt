package dz.sou9.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dz.sou9.app.data.model.Wilayas
import dz.sou9.app.ui.appContainer
import dz.sou9.app.ui.components.WilayaPickerSheet
import dz.sou9.app.ui.theme.Sou9Colors
import kotlinx.coroutines.launch

/** "📍 Alger ▾" chip; opens the wilaya sheet and saves the choice app-wide. */
@Composable
fun WilayaChip(modifier: Modifier = Modifier, dark: Boolean = false) {
    val prefs = appContainer().prefs
    val wilaya by prefs.wilaya.collectAsState(initial = null)
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val fg = if (dark) Sou9Colors.Cream else Sou9Colors.Ink
    Row(
        modifier
            .clip(CircleShape)
            .background(if (dark) Sou9Colors.Ink else Color.White)
            .clickable { open = true }
            .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Place, null, tint = Sou9Colors.Tomato, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(Wilayas.byCode(wilaya)?.name ?: "Toute l'Algérie", style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = fg, modifier = Modifier.size(18.dp))
    }
    if (open) {
        WilayaPickerSheet(wilaya, onPick = { code -> scope.launch { prefs.setWilaya(code) }; open = false }, onDismiss = { open = false })
    }
}

@Composable
fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit,
                     modifier: Modifier = Modifier, bg: Color = Color.White, tint: Color = Sou9Colors.Ink) {
    Box(
        modifier.size(44.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint) }
}

/** Title row for secondary pages: back button + big title. */
@Composable
fun PageHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onBack != null) CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onBack)
        Text(title, style = MaterialTheme.typography.displayMedium, fontSize = 38.sp, lineHeight = 38.sp,
            maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun DemoNotice(modifier: Modifier = Modifier) {
    Text(
        "Mode démo · vendeurs fictifs et prix d'illustration. Configurez Supabase pour les vraies données.",
        style = MaterialTheme.typography.bodySmall, color = Sou9Colors.InkSoft,
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp)
            .background(Sou9Colors.CreamDeep, RoundedCornerShape(14.dp)).padding(12.dp),
    )
}
