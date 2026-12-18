package dz.sou9.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dz.sou9.app.data.local.UserPrefs
import dz.sou9.app.data.model.Categories
import dz.sou9.app.data.model.Condition
import dz.sou9.app.data.model.Offer
import dz.sou9.app.data.model.PriceAlert
import dz.sou9.app.data.model.PricePoint
import dz.sou9.app.data.model.ProductDetail
import dz.sou9.app.data.model.SellerKind
import dz.sou9.app.data.model.Wilayas
import dz.sou9.app.data.repository.CatalogRepository
import dz.sou9.app.ui.Load
import dz.sou9.app.ui.components.ErrorBanner
import dz.sou9.app.ui.components.FilterPill
import dz.sou9.app.ui.components.InkButton
import dz.sou9.app.ui.components.OutlinePill
import dz.sou9.app.ui.components.PriceChart
import dz.sou9.app.ui.components.ProductArt
import dz.sou9.app.ui.components.Sticker
import dz.sou9.app.ui.components.Tag
import dz.sou9.app.ui.load
import dz.sou9.app.ui.navigation.Nav
import dz.sou9.app.ui.sou9ViewModel
import dz.sou9.app.ui.theme.Sou9Colors
import dz.sou9.app.util.formatAgo
import dz.sou9.app.util.formatDzd
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProductData(val detail: ProductDetail, val offers: List<Offer>)

@OptIn(ExperimentalCoroutinesApi::class)
class ProductViewModel(private val catalog: CatalogRepository, private val prefs: UserPrefs, private val id: String) : ViewModel() {
    private val attempt = MutableStateFlow(0)
    val historyDays = MutableStateFlow(90)

    val data = attempt.flatMapLatest {
        flow<Load<ProductData?>> {
            emit(Load.Loading)
            emit(load {
                coroutineScope {
                    val d = async { catalog.product(id) }
                    val o = async { catalog.offers(id) }
                    d.await()?.let { ProductData(it, o.await()) }
                }
            })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    val history = historyDays.flatMapLatest { days ->
        flow<Load<List<PricePoint>>> { emit(Load.Loading); emit(load { catalog.priceHistory(id, days) }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    val wilaya = prefs.wilaya.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val wished = prefs.wishlist.map { id in it }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val alert = prefs.alerts.map { list -> list.firstOrNull { it.productId == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun retry() { attempt.value++ }
    fun toggleWish() = viewModelScope.launch { prefs.toggleWishlist(id) }
    fun saveAlert(name: String, target: Long, current: Long) = viewModelScope.launch {
        prefs.upsertAlert(PriceAlert(id, name, target, System.currentTimeMillis(), lastSeenPrice = current,
            triggeredAt = if (current <= target) System.currentTimeMillis() else null))
    }
    fun deleteAlert() = viewModelScope.launch { prefs.removeAlert(id) }
}

@Composable
fun ProductScreen(nav: Nav, productId: String) {
    val vm = sou9ViewModel(key = "product-$productId") { ProductViewModel(it.catalog, it.prefs, productId) }
    val state by vm.data.collectAsStateWithLifecycle()

    when (val s = state) {
        Load.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Sou9Colors.Tomato) }
        is Load.Failed -> Column { PageHeader("", onBack = nav::back); ErrorBanner(s.message, vm::retry) }
        is Load.Ready -> {
            val d = s.value
            if (d == null) Column {
                PageHeader("", onBack = nav::back)
                dz.sou9.app.ui.components.EmptyState("Produit introuvable", "Il a peut-être été retiré du comparateur.")
            } else ProductContent(nav, vm, d)
        }
    }
}

@Composable
private fun ProductContent(nav: Nav, vm: ProductViewModel, data: ProductData) {
    val p = data.detail.summary
    val wilaya by vm.wilaya.collectAsStateWithLifecycle()
    val wished by vm.wished.collectAsStateWithLifecycle()
    val alert by vm.alert.collectAsStateWithLifecycle()
    val history by vm.historyDays.collectAsStateWithLifecycle()
    val historyState by vm.history.collectAsStateWithLifecycle()
    var onlyMyWilaya by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current

    // New in-stock offers first (cheapest first), then used/refurbished, then out of stock.
    val shown = data.offers.filter { !onlyMyWilaya || it.availableIn(wilaya) }
        .sortedWith(compareBy<Offer>({ !it.inStock }, { it.condition != Condition.NEW }, { it.price }))
    // Headline "best price": new, in-stock offers first; used listings only if nothing else exists.
    val best = listOf<(Offer) -> Boolean>(
        { it.inStock && it.condition == Condition.NEW }, { it.condition == Condition.NEW }, { true },
    ).firstNotNullOfOrNull { rule -> shown.filter(rule).minByOrNull { it.price } }
    val accent = Categories.bySlug(p.categorySlug)?.accent ?: 0

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Box(Modifier.fillMaxWidth().background(Sou9Colors.accent(accent)).padding(bottom = 18.dp)) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Retour", nav::back)
                        Spacer(Modifier.weight(1f))
                        CircleIconButton(
                            if (wished) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            if (wished) "Retirer des favoris" else "Ajouter aux favoris",
                            vm::toggleWish, tint = if (wished) Sou9Colors.Pink else Sou9Colors.Ink,
                        )
                    }
                    ProductArt(p, Modifier.padding(horizontal = 40.dp).fillMaxWidth().aspectRatio(1.15f).clip(RoundedCornerShape(28.dp)), iconSize = 96)
                }
                if (p.discountPercent > 0) {
                    Sticker("-${p.discountPercent}%", "vs. habituel", Modifier.align(Alignment.BottomEnd).padding(end = 22.dp),
                        color = if (accent == 4) Sou9Colors.Sun else Sou9Colors.Pink,
                        textColor = if (accent == 4) Sou9Colors.Ink else Color.White, size = 92)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    p.brand?.let { Tag(it.uppercase(), bg = Sou9Colors.Ink, fg = Sou9Colors.Cream) }
                    Categories.bySlug(p.categorySlug)?.let { Tag(it.name) }
                }
                Spacer(Modifier.height(10.dp))
                Text(p.name, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(16.dp))
                if (best != null) {
                    Text("Meilleur prix", style = MaterialTheme.typography.labelMedium, color = Sou9Colors.InkSoft)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatDzd(best.price), style = MaterialTheme.typography.displayMedium, color = Sou9Colors.Tomato)
                        Spacer(Modifier.width(10.dp))
                        best.oldPrice?.takeIf { it > best.price }?.let {
                            Text(formatDzd(it), style = MaterialTheme.typography.bodyLarge, color = Sou9Colors.InkSoft,
                                textDecoration = TextDecoration.LineThrough, modifier = Modifier.padding(bottom = 6.dp))
                        }
                    }
                    Text("chez ${best.seller.name}", style = MaterialTheme.typography.titleSmall)
                    val worst = shown.maxOfOrNull { it.price } ?: best.price
                    if (worst > best.price) {
                        Spacer(Modifier.height(10.dp))
                        Text("Jusqu'à ${formatDzd(worst - best.price)} d'écart entre les offres ✱",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.background(Sou9Colors.Lime, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                } else {
                    Text("Aucune offre disponible pour le moment.", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        // ---- Offers comparison
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Les offres", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                Text("${shown.size}/${data.offers.size}", style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.background(Sou9Colors.Sun, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp))
            }
            if (wilaya != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Livrables à ${Wilayas.byCode(wilaya)?.name}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(onlyMyWilaya, { onlyMyWilaya = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = Sou9Colors.Ink, checkedThumbColor = Sou9Colors.Sun))
                }
            } else {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { WilayaChip() }
            }
            Spacer(Modifier.height(6.dp))
        }
        items(shown, key = { it.id }) { o ->
            OfferRow(o, isBest = o.id == best?.id, onSeller = { nav.seller(o.seller.id) }, onOpen = {
                openOffer(context, o, p.name)
            })
        }
        if (shown.isEmpty() && data.offers.isNotEmpty()) item {
            Column(Modifier.padding(20.dp)) {
                Text("Aucune offre ne livre dans votre wilaya.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinePill("Voir toutes les offres", { onlyMyWilaya = false })
            }
        }

        // ---- Price history
        item {
            Column(Modifier.padding(16.dp).padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White).padding(18.dp)) {
                Text("Historique du prix", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30 j", 90 to "3 mois", 365 to "1 an").forEach { (d, l) ->
                        FilterPill(l, history == d, { vm.historyDays.value = d })
                    }
                }
                Spacer(Modifier.height(14.dp))
                when (val h = historyState) {
                    Load.Loading -> Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Sou9Colors.Tomato) }
                    is Load.Failed -> Text(h.message, style = MaterialTheme.typography.bodyMedium)
                    is Load.Ready -> PriceChart(h.value)
                }
            }
        }

        // ---- Alert
        item { AlertCard(alert, p.name, best?.price ?: p.bestPrice, onSave = { t -> vm.saveAlert(p.name, t, best?.price ?: p.bestPrice) }, onDelete = vm::deleteAlert) }

        // ---- Specs
        if (data.detail.specs.isNotEmpty()) item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Caractéristiques", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                data.detail.specs.forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(k, style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.InkSoft, modifier = Modifier.weight(0.4f))
                        Text(v, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(0.6f))
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Sou9Colors.Line))
                }
            }
        }
        item {
            Text(
                "Les prix sont relevés automatiquement et peuvent avoir changé. Vérifiez toujours le prix final et les frais de livraison chez le vendeur.",
                style = MaterialTheme.typography.bodySmall, color = Sou9Colors.InkSoft,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp).navigationBarsPadding(),
            )
        }
    }
}

@Composable
private fun OfferRow(o: Offer, isBest: Boolean, onSeller: () -> Unit, onOpen: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isBest) Sou9Colors.Sun else Color.White)
            .then(if (isBest) Modifier.border(2.dp, Sou9Colors.Ink, RoundedCornerShape(20.dp)) else Modifier)
            .clickable(onClick = onOpen)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(onClick = onSeller)) {
                Text(o.seller.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (o.seller.verified) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.Verified, "Vendeur vérifié", tint = Sou9Colors.Mint, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (isBest) Tag("MEILLEUR PRIX", bg = Sou9Colors.Ink, fg = Sou9Colors.Sun)
                Tag(when (o.seller.kind) { SellerKind.MARKETPLACE -> "Marketplace"; SellerKind.RETAILER -> "Enseigne"; SellerKind.LOCAL_SHOP -> "Boutique" })
                if (o.condition != Condition.NEW) Tag(if (o.condition == Condition.USED) "Occasion" else "Reconditionné", bg = Sou9Colors.Lilac)
                if (!o.inStock) Tag("Rupture", bg = Color(0xFFFFD6CC))
            }
            Spacer(Modifier.height(5.dp))
            val where = when {
                o.seller.deliversNationwide -> "Livre partout"
                else -> Wilayas.byCode(o.wilayaCode)?.name ?: "—"
            }
            Text("$where · vu ${formatAgo(o.lastSeenAt)}", style = MaterialTheme.typography.bodySmall, color = Sou9Colors.InkSoft)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatDzd(o.price), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.clip(CircleShape).background(Sou9Colors.Ink).clickable(onClick = onOpen).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (o.url != null) "Voir l'offre" else "Chercher", style = MaterialTheme.typography.labelMedium, color = Sou9Colors.Cream)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(14.dp), tint = Sou9Colors.Cream)
            }
        }
    }
}

@Composable
private fun AlertCard(alert: PriceAlert?, name: String, current: Long, onSave: (Long) -> Unit, onDelete: () -> Unit) {
    var input by remember(alert, current) {
        mutableStateOf((alert?.targetPrice ?: (current * 0.9).toLong() / 100 * 100).toString())
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var justSaved by remember { mutableStateOf(false) }
    LaunchedEffect(justSaved) { if (justSaved) { kotlinx.coroutines.delay(2500); justSaved = false } }

    Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Sou9Colors.Ink).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsActive, null, tint = Sou9Colors.Sun)
            Spacer(Modifier.width(8.dp))
            Text(if (alert == null) "Alerte prix" else "Alerte active", style = MaterialTheme.typography.headlineMedium, color = Sou9Colors.Cream)
        }
        Spacer(Modifier.height(6.dp))
        Text("On vous prévient quand $name passe sous votre prix.", style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.Cream.copy(alpha = 0.7f))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15).forEach { pct ->
                val v = current * (100 - pct) / 100 / 100 * 100
                Text("-$pct%", style = MaterialTheme.typography.labelMedium, color = Sou9Colors.Ink,
                    modifier = Modifier.clip(CircleShape).background(if (input == v.toString()) Sou9Colors.Sun else Sou9Colors.Cream)
                        .clickable { input = v.toString() }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = input, onValueChange = { v -> input = v.filter(Char::isDigit).take(9) },
            singleLine = true, suffix = { Text("DA") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Sou9Colors.Cream, unfocusedContainerColor = Sou9Colors.Cream,
                focusedBorderColor = Sou9Colors.Sun, unfocusedBorderColor = Color.Transparent,
            ),
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            InkButton(
                if (justSaved) "Enregistrée ✓" else if (alert == null) "Créer l'alerte" else "Mettre à jour",
                onClick = {
                    val target = input.toLongOrNull() ?: return@InkButton
                    if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    onSave(target); justSaved = true
                },
                color = Sou9Colors.Sun, contentColor = Sou9Colors.Ink,
            )
            if (alert != null) {
                Spacer(Modifier.width(10.dp))
                Text("Supprimer", style = MaterialTheme.typography.labelLarge, color = Sou9Colors.Cream,
                    modifier = Modifier.clickable(onClick = onDelete).padding(8.dp))
            }
        }
    }
}

/**
 * Opens the store's page for an offer. Offers without a link (demo data, or a feed that
 * gives none) open a web search for the product instead, so a tap always leads somewhere.
 */
internal fun offerUrl(o: Offer, productName: String): String =
    o.url ?: ("https://www.google.com/search?q=" + Uri.encode("$productName prix Algérie"))

private fun openOffer(context: android.content.Context, o: Offer, productName: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(offerUrl(o, productName))).addCategory(Intent.CATEGORY_BROWSABLE)
    try {
        context.startActivity(intent)
    } catch (e: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "Aucun navigateur pour ouvrir l'offre", android.widget.Toast.LENGTH_SHORT).show()
    }
}
