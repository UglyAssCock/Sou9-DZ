package dz.sou9.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dz.sou9.app.data.model.Wilayas
import dz.sou9.app.ui.theme.Sou9Colors
import dz.sou9.app.util.normalizeForSearch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WilayaPickerSheet(selected: Int?, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    var filter by remember { mutableStateOf("") }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Sou9Colors.Cream) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Votre wilaya", style = MaterialTheme.typography.headlineMedium)
            Text("On affiche les offres qui livrent chez vous.", style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.InkSoft)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = filter, onValueChange = { filter = it }, singleLine = true,
                placeholder = { Text("Chercher : Oran, 16, سطيف…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                shape = CircleShape, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Sou9Colors.Ink, unfocusedBorderColor = Sou9Colors.Ink),
            )
            Spacer(Modifier.height(10.dp))
        }
        val needle = normalizeForSearch(filter)
        val rows = Wilayas.all.filter {
            needle.isBlank() || normalizeForSearch(it.name).contains(needle) || it.code.toString() == needle ||
                "%02d".format(it.code) == needle || it.nameAr.contains(filter.trim())
        }
        LazyColumn(Modifier.fillMaxWidth().height(460.dp)) {
            if (needle.isBlank()) item {
                WilayaRow("Toute l'Algérie", "الجزائر كلها", selected == null) { onPick(null) }
            }
            items(rows, key = { it.code }) { w ->
                WilayaRow(w.label, w.nameAr, selected == w.code) { onPick(w.code) }
            }
        }
    }
}

@Composable
private fun WilayaRow(title: String, ar: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Sou9Colors.Sun else Sou9Colors.Cream)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(ar, style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.InkSoft)
        if (selected) {
            Spacer(Modifier.width(10.dp)); Icon(Icons.Rounded.Check, null)
        }
    }
}
