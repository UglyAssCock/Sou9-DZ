package dz.sou9.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dz.sou9.app.data.local.UserPrefs
import dz.sou9.app.data.model.ProductSummary
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.model.SortOrder
import dz.sou9.app.data.repository.CatalogRepository
import dz.sou9.app.ui.Load
import dz.sou9.app.ui.components.EmptyState
import dz.sou9.app.ui.components.ErrorBanner
import dz.sou9.app.ui.components.FilterPill
import dz.sou9.app.ui.components.ProductCard
import dz.sou9.app.ui.load
import dz.sou9.app.ui.navigation.BottomBarClearance
import dz.sou9.app.ui.navigation.Nav
import dz.sou9.app.ui.sou9ViewModel
import dz.sou9.app.ui.theme.Sou9Colors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class DealsViewModel(private val catalog: CatalogRepository, prefs: UserPrefs) : ViewModel() {
    val minDiscount = MutableStateFlow(5)
    private val retry = MutableStateFlow(0)

    val deals = combine(minDiscount, prefs.wilaya, retry) { d, w, _ -> d to w }
        .flatMapLatest { (d, w) ->
            flow<Load<List<ProductSummary>>> {
                emit(Load.Loading)
                emit(load { catalog.search(SearchQuery(wilayaCode = w, sort = SortOrder.DISCOUNT, minDiscount = d, limit = 60)) })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Load.Loading)

    fun retry() { retry.value++ }
}

@Composable
fun DealsScreen(nav: Nav) {
    val vm = sou9ViewModel { DealsViewModel(it.catalog, it.prefs) }
    val state by vm.deals.collectAsStateWithLifecycle()
    val min by vm.minDiscount.collectAsStateWithLifecycle()

    LazyVerticalGrid(
        GridCells.Adaptive(160.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = BottomBarClearance),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                PageHeader("Bons plans", trailing = { WilayaChip() })
                Text(
                    "Produits dont le meilleur prix actuel est sous leur prix habituel (médiane des 30 derniers jours).",
                    style = MaterialTheme.typography.bodyMedium, color = Sou9Colors.InkSoft, modifier = Modifier.padding(horizontal = 4.dp),
                )
                Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 20, 30).forEach { d -> FilterPill("-$d% et +", min == d, { vm.minDiscount.value = d }) }
                }
            }
        }
        when (val s = state) {
            Load.Loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Sou9Colors.Tomato) }
            }
            is Load.Failed -> item(span = { GridItemSpan(maxLineSpan) }) { ErrorBanner(s.message, vm::retry) }
            is Load.Ready -> if (s.value.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState("Pas de baisse pour l'instant", "Baisse le seuil ou repasse plus tard : les prix sont mis à jour plusieurs fois par jour.")
                }
            } else itemsIndexed(s.value, key = { _, p -> p.id }) { i, p ->
                ProductCard(p, onClick = { nav.product(p.id) }, modifier = Modifier.padding(top = 8.dp),
                    tilt = if (i % 2 == 0) -1f else 1f)
            }
        }
    }
}
