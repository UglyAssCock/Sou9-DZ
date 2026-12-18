package dz.sou9.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dz.sou9.app.data.local.UserPrefs
import dz.sou9.app.data.model.Categories
import dz.sou9.app.data.model.ProductSummary
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.model.SortOrder
import dz.sou9.app.data.repository.CatalogRepository
import dz.sou9.app.ui.Load
import dz.sou9.app.ui.components.EmptyState
import dz.sou9.app.ui.components.ErrorBanner
import dz.sou9.app.ui.components.FilterPill
import dz.sou9.app.ui.components.OutlinePill
import dz.sou9.app.ui.components.ProductRow
import dz.sou9.app.ui.load
import dz.sou9.app.ui.navigation.BottomBarClearance
import dz.sou9.app.ui.navigation.Nav
import dz.sou9.app.ui.sou9ViewModel
import dz.sou9.app.ui.theme.Sou9Colors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchFilters(
    val text: String = "",
    val category: String? = null,
    val sort: SortOrder = SortOrder.RELEVANCE,
    val inStockOnly: Boolean = true,
    val attempt: Int = 0,
    val limit: Int = PAGE,
)

const val PAGE = 40

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    private val catalog: CatalogRepository,
    private val prefs: UserPrefs,
    initialCategory: String?,
    initialText: String,
) : ViewModel() {

    val filters = MutableStateFlow(SearchFilters(text = initialText, category = initialCategory))
    val recent = prefs.recentSearches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val wishlist = prefs.wishlist.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val results = combine(filters.debounce(250), prefs.wilaya) { f, w -> f to w }
        .flatMapLatest { (f, w) ->
            flow<Load<List<ProductSummary>>?> {
                // Empty query = browse the whole catalogue.
                emit(Load.Loading)
                emit(load {
                    catalog.search(SearchQuery(text = f.text, categorySlug = f.category, wilayaCode = w, sort = f.sort,
                        inStockOnly = f.inStockOnly, limit = f.limit))
                })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setText(t: String) = filters.update { it.copy(text = t, limit = PAGE) }
    fun setCategory(c: String?) = filters.update { it.copy(category = c, limit = PAGE) }
    fun setSort(s: SortOrder) = filters.update { it.copy(sort = s, limit = PAGE) }
    fun loadMore() = filters.update { it.copy(limit = it.limit + PAGE) }
    fun retry() = filters.update { it.copy(attempt = it.attempt + 1) }
    fun toggleStock() = filters.update { it.copy(inStockOnly = !it.inStockOnly) }
    fun commitSearch() = viewModelScope.launch { prefs.addRecentSearch(filters.value.text) }
    fun toggleWish(id: String) = viewModelScope.launch { prefs.toggleWishlist(id) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(nav: Nav, initialCategory: String?, initialText: String) {
    val vm = sou9ViewModel(key = "search-$initialCategory-$initialText") { SearchViewModel(it.catalog, it.prefs, initialCategory, initialText) }
    val f by vm.filters.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val wishlist by vm.wishlist.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = BottomBarClearance)) {
        item {
            PageHeader("Recherche", trailing = { WilayaChip() })
            OutlinedTextField(
                value = f.text, onValueChange = vm::setText, singleLine = true,
                placeholder = { Text("Produit, marque, modèle…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (f.text.isNotEmpty()) IconButton(onClick = { vm.setText("") }) { Icon(Icons.Rounded.Close, "Effacer") }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.commitSearch() }),
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Sou9Colors.Ink, unfocusedBorderColor = Sou9Colors.Ink,
                    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterPill("Tout", f.category == null, { vm.setCategory(null) }) }
                items(Categories.all, key = { it.slug }) { c ->
                    FilterPill(c.name, f.category == c.slug, { vm.setCategory(if (f.category == c.slug) null else c.slug) })
                }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortPill(f.sort, vm::setSort)
                FilterPill("En stock", f.inStockOnly, vm::toggleStock, leading = Icons.Rounded.Inventory2)
            }
        }

        if (f.text.isBlank() && recent.isNotEmpty()) item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Recherches récentes", style = MaterialTheme.typography.labelMedium, color = Sou9Colors.InkSoft)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { q -> FilterPill(q, false, { vm.setText(q) }, leading = Icons.Rounded.History) }
                }
            }
        }
        when (val r = results) {
            null, Load.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Sou9Colors.Tomato) }
            }
            is Load.Failed -> item { ErrorBanner(r.message, { vm.retry() }) }
            is Load.Ready -> {
                if (r.value.isEmpty()) item {
                    EmptyState("Rien trouvé", "Essaie un autre mot, retire le filtre « En stock » ou choisis « Toute l'Algérie ».")
                } else {
                    item {
                        Text((if (r.value.size >= f.limit) "${r.value.size}+" else "${r.value.size}") +
                            " produit${if (r.value.size > 1) "s" else ""}" + (if (f.text.isBlank() && f.category == null) " au catalogue" else ""), style = MaterialTheme.typography.labelMedium,
                            color = Sou9Colors.InkSoft, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                    }
                    items(r.value, key = { it.id }) { p ->
                        ProductRow(p, onClick = { vm.commitSearch(); nav.product(p.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                            wished = p.id in wishlist, onToggleWish = { vm.toggleWish(p.id) })
                    }
                    if (r.value.size >= f.limit) item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            OutlinePill("Voir plus de produits", vm::loadMore)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortPill(sort: SortOrder, onSort: (SortOrder) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterPill(sort.label, sort != SortOrder.RELEVANCE, { open = true }, leading = Icons.Rounded.SwapVert)
        DropdownMenu(open, onDismissRequest = { open = false }) {
            SortOrder.entries.forEach { s ->
                DropdownMenuItem(text = { Text(s.label) }, onClick = { onSort(s); open = false })
            }
        }
    }
}
