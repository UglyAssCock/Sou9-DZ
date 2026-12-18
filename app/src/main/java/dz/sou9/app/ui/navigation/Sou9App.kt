package dz.sou9.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dz.sou9.app.ui.screens.AlertsScreen
import dz.sou9.app.ui.screens.DealsScreen
import dz.sou9.app.ui.screens.HomeScreen
import dz.sou9.app.ui.screens.ProductScreen
import dz.sou9.app.ui.screens.SearchScreen
import dz.sou9.app.ui.screens.SellerScreen
import dz.sou9.app.ui.screens.WishlistScreen
import dz.sou9.app.ui.theme.Sou9Colors

object Routes {
    const val HOME = "home"
    const val SEARCH = "search?category={category}&q={q}"
    const val DEALS = "deals"
    const val WISHLIST = "wishlist"
    const val ALERTS = "alerts"
    const val PRODUCT = "product/{id}"
    const val SELLER = "seller/{id}"

    fun search(category: String? = null, q: String? = null) =
        "search?category=${category.orEmpty()}&q=${android.net.Uri.encode(q.orEmpty())}"
    fun product(id: String) = "product/${android.net.Uri.encode(id)}"
    fun seller(id: String) = "seller/${android.net.Uri.encode(id)}"
}

/** Navigation callbacks handed to screens, so screens never touch the NavController. */
class Nav(private val nav: NavHostController) {
    fun product(id: String) = nav.navigate(Routes.product(id))
    fun seller(id: String) = nav.navigate(Routes.seller(id))
    fun search(category: String? = null, q: String? = null) =
        tab(Routes.search(category, q), restore = category == null && q == null)
    fun deals() = tab(Routes.DEALS)
    fun wishlist() = tab(Routes.WISHLIST)
    fun alerts() = tab(Routes.ALERTS)
    fun back() { nav.popBackStack() }

    fun tab(route: String, restore: Boolean = true) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = restore
    }
}

private data class Tab(val route: String, val pattern: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, Routes.HOME, "Accueil", Icons.Rounded.Home),
    Tab(Routes.search(), Routes.SEARCH, "Recherche", Icons.Rounded.Search),
    Tab(Routes.DEALS, Routes.DEALS, "Promos", Icons.Rounded.LocalOffer),
    Tab(Routes.WISHLIST, Routes.WISHLIST, "Favoris", Icons.Rounded.FavoriteBorder),
    Tab(Routes.ALERTS, Routes.ALERTS, "Alertes", Icons.Rounded.NotificationsNone),
)

@Composable
fun Sou9App(openProductId: String?, onProductOpened: () -> Unit) {
    val navController = rememberNavController()
    val nav = remember(navController) { Nav(navController) }
    val entry by navController.currentBackStackEntryAsState()
    val currentPattern = entry?.destination?.route

    LaunchedEffect(openProductId) {
        if (openProductId != null) { nav.product(openProductId); onProductOpened() }
    }

    Column(Modifier.fillMaxSize().background(Sou9Colors.Cream)) {
        // The status bar always sits on an ink strip, matching the black ticker of the home page.
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Sou9Colors.Ink))
        Box(Modifier.weight(1f)) {
            NavHost(navController, startDestination = Routes.HOME) {
                composable(Routes.HOME) { HomeScreen(nav) }
                composable(
                    Routes.SEARCH,
                    arguments = listOf(
                        navArgument("category") { type = NavType.StringType; defaultValue = "" },
                        navArgument("q") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    SearchScreen(nav, initialCategory = e.arguments?.getString("category").orEmpty().ifBlank { null },
                        initialText = e.arguments?.getString("q").orEmpty())
                }
                composable(Routes.DEALS) { DealsScreen(nav) }
                composable(Routes.WISHLIST) { WishlistScreen(nav) }
                composable(Routes.ALERTS) { AlertsScreen(nav) }
                composable(Routes.PRODUCT, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                    ProductScreen(nav, e.arguments?.getString("id").orEmpty())
                }
                composable(Routes.SELLER, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                    SellerScreen(nav, e.arguments?.getString("id").orEmpty())
                }
            }
            AnimatedBottomBar(
                visible = tabs.any { it.pattern == currentPattern },
                currentPattern = currentPattern,
                onSelect = { nav.tab(it) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

// Kept outside any Column/Row so the scope-free AnimatedVisibility overload is used.
@Composable
private fun AnimatedBottomBar(visible: Boolean, currentPattern: String?, onSelect: (String) -> Unit, modifier: Modifier) {
    AnimatedVisibility(visible, modifier, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
        BottomBar(currentPattern, onSelect)
    }
}

/** Floating ink pill with the five top-level destinations. */
@Composable
private fun BottomBar(currentPattern: String?, onSelect: (String) -> Unit) {
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth()
            .shadow(16.dp, CircleShape)
            .clip(CircleShape)
            .background(Sou9Colors.Ink)
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        tabs.forEach { t ->
            val selected = t.pattern == currentPattern
            Column(
                Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) Sou9Colors.Sun else Sou9Colors.Ink)
                    .clickable { onSelect(t.route) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(t.icon, null, tint = if (selected) Sou9Colors.Ink else Sou9Colors.Cream, modifier = Modifier.size(22.dp))
                Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (selected) Sou9Colors.Ink else Sou9Colors.Cream.copy(alpha = 0.7f))
            }
        }
    }
}

/** Bottom padding that keeps list content clear of the floating bar. */
val BottomBarClearance = 104.dp
