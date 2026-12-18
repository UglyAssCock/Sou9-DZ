package dz.sou9.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dz.sou9.app.data.local.UserPrefs
import dz.sou9.app.data.model.PriceAlert
import dz.sou9.app.data.model.ProductSummary
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.model.Seller
import dz.sou9.app.data.model.SellerKind
import dz.sou9.app.data.model.Wilayas
import dz.sou9.app.data.repository.CatalogRepository
import dz.sou9.app.ui.Load
import dz.sou9.app.ui.components.EmptyState
import dz.sou9.app.ui.components.ErrorBanner
import dz.sou9.app.ui.components.ProductRow
import dz.sou9.app.ui.components.Tag
import dz.sou9.app.ui.load
import dz.sou9.app.ui.navigation.BottomBarClearance
import dz.sou9.app.ui.navigation.Nav
import dz.sou9.app.ui.sou9ViewModel
import dz.sou9.app.ui.theme.Sou9Colors
import dz.sou9.app.util.formatDzd
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Composable
private fun Loading() = Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(color = Sou9Colors.Tomato)
}

// ---------------------------------------------------------------- Wishlist

@OptIn(ExperimentalCoroutinesApi::class)
class WishlistViewModel(private val catalog: CatalogRepository, private val prefs: UserPrefs) : ViewModel() {
    private val attempt = MutableStateFlow(0)
    val items = combine(prefs.wishlist.distinctUntilChanged(), prefs.wilaya, attempt) { ids, w, _ -> ids to w }
        .flatMapLatest { (ids, w) ->
            flow<Load<List<ProductSummary>>> {
                if (ids.isEmpty()) { emit(Load.Ready(emptyList())); return@flow }
                emit(Load.Loading)
                emit(load { catalog.search(SearchQuery(productIds = ids.toList(), wilayaCode = w, inStockOnly = false, limit = ids.size)) })
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    fun retry() { attempt.value++ }
    fun remove(id: String) = viewModelScope.launch { prefs.toggleWishlist(id) }
}

@Composable
fun WishlistScreen(nav: Nav) {
    val vm = sou9ViewModel { WishlistViewModel(it.catalog, it.prefs) }
    val state by vm.items.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = BottomBarClearance)) {
        item { PageHeader("Favoris") }
        when (val s = state) {
            Load.Loading -> item { Loading() }
            is Load.Failed -> item { ErrorBanner(s.message, vm::retry) }
            is Load.Ready -> if (s.value.isEmpty()) item {
                EmptyState("Rien en favori", "Touche le cœur d'un produit pour le garder sous la main et suivre son prix.",
                    action = "Explorer les promos", onAction = nav::deals)
            } else items(s.value, key = { it.id }) { p ->
                ProductRow(p, onClick = { nav.product(p.id) }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                    wished = true, onToggleWish = { vm.remove(p.id) })
            }
        }
    }
}

// ---------------------------------------------------------------- Alerts

data class AlertRow(val alert: PriceAlert, val current: ProductSummary?)

@OptIn(ExperimentalCoroutinesApi::class)
class AlertsViewModel(private val catalog: CatalogRepository, private val prefs: UserPrefs) : ViewModel() {
    val rows = prefs.alerts.flatMapLatest { alerts ->
        flow<Load<List<AlertRow>>> {
            if (alerts.isEmpty()) { emit(Load.Ready(emptyList())); return@flow }
            emit(Load.Ready(alerts.map { AlertRow(it, null) }))
            val prices = runCatching {
                catalog.search(SearchQuery(productIds = alerts.map { it.productId }, inStockOnly = false, limit = alerts.size))
            }.getOrDefault(emptyList()).associateBy { it.id }
            emit(Load.Ready(alerts.sortedByDescending { it.createdAt }.map { AlertRow(it, prices[it.productId]) }))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    fun delete(id: String) = viewModelScope.launch { prefs.removeAlert(id) }
}

@Composable
fun AlertsScreen(nav: Nav) {
    val vm = sou9ViewModel { AlertsViewModel(it.catalog, it.prefs) }
    val state by vm.rows.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = BottomBarClearance)) {
        item {
            PageHeader("Alertes")
            Text("Vérifiées toutes les 6 heures. Une notification part dès que le meilleur prix passe sous votre seuil.",
                style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.InkSoft, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            Spacer(Modifier.height(10.dp))
        }
        when (val s = state) {
            Load.Loading -> item { Loading() }
            is Load.Failed -> item { ErrorBanner(s.message, {}) }
            is Load.Ready -> if (s.value.isEmpty()) item {
                EmptyState("Aucune alerte", "Sur une fiche produit, choisis ton prix cible : on te prévient quand il est atteint.",
                    action = "Chercher un produit", onAction = { nav.search() })
            } else items(s.value, key = { it.alert.productId }) { r -> AlertItem(r, { nav.product(r.alert.productId) }, { vm.delete(r.alert.productId) }) }
        }
    }
}

@Composable
private fun AlertItem(r: AlertRow, onClick: () -> Unit, onDelete: () -> Unit) {
    val current = r.current?.bestPrice ?: r.alert.lastSeenPrice
    val reached = current != null && current <= r.alert.targetPrice
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(if (reached) Sou9Colors.Lime else Color.White).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(r.alert.productName, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag("Cible ${formatDzd(r.alert.targetPrice)}", bg = Sou9Colors.Ink, fg = Sou9Colors.Cream)
                if (reached) Tag("ATTEINT", bg = Sou9Colors.Pink, fg = Color.White)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (current == null) "Prix actuel indisponible" else "Actuellement ${formatDzd(current)}" +
                    if (!reached) " · encore ${formatDzd(current - r.alert.targetPrice)}" else "",
                style = MaterialTheme.typography.bodySmall, color = Sou9Colors.InkSoft,
            )
        }
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, "Supprimer l'alerte") }
    }
}

// ---------------------------------------------------------------- Seller

data class SellerData(val seller: Seller, val products: List<ProductSummary>)

class SellerViewModel(private val catalog: CatalogRepository, private val id: String) : ViewModel() {
    private val attempt = MutableStateFlow(0)
    @OptIn(ExperimentalCoroutinesApi::class)
    val data = attempt.flatMapLatest {
        flow<Load<SellerData?>> {
            emit(Load.Loading)
            emit(load {
                coroutineScope {
                    val s = async { catalog.seller(id) }
                    val p = async { catalog.search(SearchQuery(sellerId = id, inStockOnly = false, limit = 60)) }
                    s.await()?.let { SellerData(it, p.await()) }
                }
            })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    fun retry() { attempt.value++ }
}

@Composable
fun SellerScreen(nav: Nav, sellerId: String) {
    val vm = sou9ViewModel(key = "seller-$sellerId") { SellerViewModel(it.catalog, sellerId) }
    val state by vm.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { PageHeader("", onBack = nav::back) }
        when (val s = state) {
            Load.Loading -> item { Loading() }
            is Load.Failed -> item { ErrorBanner(s.message, vm::retry) }
            is Load.Ready -> {
                val d = s.value
                if (d == null) item { EmptyState("Vendeur introuvable", "Ce vendeur n'est plus référencé.") }
                else {
                    item { SellerHeader(d.seller, onCall = { phone ->
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' })))
                    }, onWeb = { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) }
                    item {
                        Text("${d.products.size} produit${if (d.products.size > 1) "s" else ""} comparé${if (d.products.size > 1) "s" else ""}",
                            style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
                    }
                    items(d.products, key = { it.id }) { p ->
                        ProductRow(p, onClick = { nav.product(p.id) }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerHeader(s: Seller, onCall: (String) -> Unit, onWeb: (String) -> Unit) {
    Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Sou9Colors.Tomato).padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).background(Sou9Colors.Cream, CircleShape), contentAlignment = Alignment.Center) {
                Text(s.name.take(1).uppercase(), style = MaterialTheme.typography.headlineLarge)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    if (s.verified) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Verified, "Vérifié", tint = Sou9Colors.Sun) }
                }
                Text(when (s.kind) { SellerKind.MARKETPLACE -> "Marketplace"; SellerKind.RETAILER -> "Enseigne"; SellerKind.LOCAL_SHOP -> "Boutique locale" },
                    style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
        s.description?.let {
            Spacer(Modifier.height(14.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
        Spacer(Modifier.height(14.dp))
        Fact(Icons.Rounded.Place, Wilayas.byCode(s.wilayaCode)?.label ?: "En ligne uniquement")
        Fact(Icons.Rounded.LocalShipping, when {
            s.deliversNationwide -> "Livraison dans toutes les wilayas"
            s.deliveryWilayas.isNotEmpty() -> "Livre aussi : " + s.deliveryWilayas.mapNotNull { Wilayas.byCode(it)?.name }.joinToString(", ")
            else -> "Retrait en boutique"
        })
        s.rating?.let { Fact(Icons.Rounded.Star, "%.1f / 5".format(it)) }
        s.sourceName?.let { Fact(Icons.Rounded.Public, "Source : $it") }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            s.phone?.let { phone -> ActionChip(Icons.Rounded.Call, "Appeler") { onCall(phone) } }
            s.website?.let { url -> ActionChip(Icons.Rounded.Public, "Site web") { onWeb(url) } }
        }
    }
}

@Composable
private fun Fact(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = Sou9Colors.Cream, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
    }
}

@Composable
private fun ActionChip(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(Sou9Colors.Ink).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Sou9Colors.Cream, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = Sou9Colors.Cream)
    }
}
