package dz.sou9.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dz.sou9.app.data.local.UserPrefs
import dz.sou9.app.data.model.Categories
import dz.sou9.app.data.model.Category
import dz.sou9.app.data.model.ProductSummary
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.model.SortOrder
import dz.sou9.app.data.repository.CatalogRepository
import dz.sou9.app.ui.Load
import dz.sou9.app.ui.components.CrossedRibbons
import dz.sou9.app.ui.components.ErrorBanner
import dz.sou9.app.ui.components.ProductCard
import dz.sou9.app.ui.components.ProductRow
import dz.sou9.app.ui.components.SectionHeader
import dz.sou9.app.ui.components.Sticker
import dz.sou9.app.ui.components.TickerBar
import dz.sou9.app.ui.components.categoryIcon
import dz.sou9.app.ui.load
import dz.sou9.app.ui.navigation.BottomBarClearance
import dz.sou9.app.ui.navigation.Nav
import dz.sou9.app.ui.sou9ViewModel
import dz.sou9.app.ui.theme.Display
import dz.sou9.app.ui.theme.Sou9Colors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class HomeData(val deals: List<ProductSummary>, val popular: List<ProductSummary>, val catalogue: List<ProductSummary>)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val catalog: CatalogRepository, prefs: UserPrefs) : ViewModel() {
    val isDemo = catalog.isDemo
    private val refresh = MutableStateFlow(0)

    val state = combine(prefs.wilaya.distinctUntilChanged(), refresh) { w, _ -> w }
        .flatMapLatest { wilaya ->
            flow {
                emit(Load.Loading)
                emit(load {
                    kotlinx.coroutines.coroutineScope {
                        val deals = async { catalog.search(SearchQuery(wilayaCode = wilaya, sort = SortOrder.DISCOUNT, minDiscount = 5, limit = 12)) }
                        val popular = async { catalog.search(SearchQuery(wilayaCode = wilaya, sort = SortOrder.RELEVANCE, limit = 6)) }
                        val all = async { catalog.search(SearchQuery(wilayaCode = wilaya, sort = SortOrder.PRICE_DESC, limit = 24)) }
                        HomeData(deals.await(), popular.await(), all.await())
                    }
                })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    fun retry() { refresh.value++ }
}

@Composable
fun HomeScreen(nav: Nav) {
    val vm = sou9ViewModel { HomeViewModel(it.catalog, it.prefs) }
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(contentPadding = PaddingValues(bottom = BottomBarClearance)) {
        item {
            TickerBar(listOf("Prix mis à jour toutes les 6 h", "Filtre par wilaya", "Alertes de baisse gratuites", "Compare avant d'acheter"))
        }
        item { TopRow(nav) }
        item { Hero(nav) }
        item { CrossedRibbons(listOf("Compare", "Économise", "Ta wilaya", "Prix à jour", "Kheir soum")) }
        item {
            SectionHeader("Catégories", badge = "${Categories.all.size}")
            Spacer(Modifier.height(14.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(Categories.all, key = { it.slug }) { c -> CategoryTile(c) { nav.search(category = c.slug) } }
            }
            Spacer(Modifier.height(34.dp))
        }
        when (val s = state) {
            Load.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Sou9Colors.Tomato) }
            }
            is Load.Failed -> item { ErrorBanner(s.message, vm::retry) }
            is Load.Ready -> {
                if (s.value.deals.isNotEmpty()) item {
                    SectionHeader("Bons plans", badge = "${s.value.deals.size}", action = "Voir tout", onAction = nav::deals)
                    Spacer(Modifier.height(8.dp))
                    // A staggered, slightly tilted line-up of cards.
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(s.value.deals, key = { _, p -> p.id }) { i, p ->
                            ProductCard(p, onClick = { nav.product(p.id) },
                                modifier = Modifier.width(176.dp).offset(y = if (i % 2 == 0) 0.dp else 18.dp),
                                tilt = if (i % 3 == 0) -1.5f else if (i % 3 == 1) 1f else 0f)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
                item {
                    SectionHeader("Les plus comparés", action = "Rechercher", onAction = { nav.search() })
                    Spacer(Modifier.height(14.dp))
                }
                items(s.value.popular, key = { "pop-" + it.id }) { p ->
                    ProductRow(p, onClick = { nav.product(p.id) }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp))
                }
                if (s.value.catalogue.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(30.dp))
                        SectionHeader("Tout le catalogue", action = "Voir tout", onAction = { nav.search() })
                        Spacer(Modifier.height(16.dp))
                    }
                    items(s.value.catalogue.chunked(2), key = { row -> "all-" + row.first().id }) { row ->
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { p -> ProductCard(p, onClick = { nav.product(p.id) }, modifier = Modifier.weight(1f)) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            dz.sou9.app.ui.components.InkButton("Parcourir tout le catalogue", { nav.search() })
                        }
                    }
                }
            }
        }
        item { HowItWorks() }
        if (vm.isDemo) item { DemoNotice(Modifier.padding(top = 4.dp)) }
    }
}

@Composable
private fun TopRow(nav: Nav) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Logo()
        Spacer(Modifier.weight(1f))
        WilayaChip()
        Spacer(Modifier.width(8.dp))
        CircleIconButton(Icons.Rounded.NotificationsNone, "Alertes", nav::alerts)
    }
}

@Composable
fun Logo(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Sticker("9", null, color = Sou9Colors.Tomato, rotation = -10f, size = 40)
        Spacer(Modifier.width(6.dp))
        Text("sou9", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, letterSpacing = (-0.5).sp)
        Text("dz", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Sou9Colors.Cream,
            modifier = Modifier.padding(start = 4.dp).background(Sou9Colors.Mint, CircleShape).padding(horizontal = 6.dp, vertical = 1.dp))
    }
}

@Composable
private fun Hero(nav: Nav) {
    Column(Modifier.padding(horizontal = 20.dp).padding(top = 10.dp)) {
        Box(Modifier.fillMaxWidth()) {
            Text("Le bon\nprix,\npartout.", style = MaterialTheme.typography.displayLarge, color = Sou9Colors.Tomato)
            Sticker("100%", "DZ", Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 4.dp), rotation = 14f, size = 92)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Compare les prix des boutiques et marketplaces algériennes, suis leur historique et sois prévenu quand ça baisse.",
            style = MaterialTheme.typography.bodyLarge, color = Sou9Colors.InkSoft,
        )
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().clip(CircleShape).background(Color.White).border(2.dp, Sou9Colors.Ink, CircleShape)
                .clickable { nav.search() }.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("iPhone 15, clim 12000 BTU, PS5…", style = MaterialTheme.typography.bodyLarge, color = Sou9Colors.InkSoft, modifier = Modifier.weight(1f), maxLines = 1)
            Box(Modifier.size(44.dp).background(Sou9Colors.Ink, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Search, "Rechercher", tint = Sou9Colors.Cream)
            }
        }
    }
}

@Composable
private fun CategoryTile(c: Category, onClick: () -> Unit) {
    Column(
        Modifier.width(132.dp).clip(RoundedCornerShape(22.dp)).background(Sou9Colors.accent(c.accent)).clickable(onClick = onClick).padding(12.dp),
    ) {
        Box(Modifier.size(44.dp).background(Sou9Colors.accentSoft(c.accent), CircleShape), contentAlignment = Alignment.Center) {
            Icon(categoryIcon(c.slug), null, tint = Sou9Colors.Ink, modifier = Modifier.rotate(-6f))
        }
        Spacer(Modifier.height(18.dp))
        Text(c.name, style = MaterialTheme.typography.titleSmall, fontSize = 13.sp, color = Sou9Colors.onAccent(c.accent), maxLines = 2, modifier = Modifier.height(36.dp))
        Text(c.nameAr, style = MaterialTheme.typography.bodySmall, color = Sou9Colors.onAccent(c.accent).copy(alpha = 0.75f), maxLines = 1)
    }
}

@Composable
private fun HowItWorks() {
    Column(
        Modifier.padding(16.dp).padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Sou9Colors.Ink).padding(22.dp)
    ) {
        Text("Comment ça marche", style = MaterialTheme.typography.headlineMedium, color = Sou9Colors.Cream)
        Spacer(Modifier.height(16.dp))
        listOf(
            Triple("1", "Cherche", "Un produit, une marque, une référence."),
            Triple("2", "Compare", "Toutes les offres qui livrent dans ta wilaya, de la moins chère à la plus chère."),
            Triple("3", "Économise", "Suis l'historique et crée une alerte : on te prévient quand le prix baisse."),
        ).forEachIndexed { i, (n, t, d) ->
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.size(38.dp).background(listOf(Sou9Colors.Sun, Sou9Colors.Pink, Sou9Colors.Lime)[i], CircleShape), contentAlignment = Alignment.Center) {
                    Text(n, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Sou9Colors.Ink)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(t, style = MaterialTheme.typography.titleLarge, color = Sou9Colors.Cream)
                    Text(d, style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.Cream.copy(alpha = 0.7f))
                }
            }
        }
    }
}
