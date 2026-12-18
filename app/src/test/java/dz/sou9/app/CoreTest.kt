package dz.sou9.app

import dz.sou9.app.data.model.AlertRules
import dz.sou9.app.data.model.Condition
import dz.sou9.app.data.model.PriceAlert
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.model.SortOrder
import dz.sou9.app.data.model.Wilayas
import dz.sou9.app.data.sample.SampleCatalog
import dz.sou9.app.util.formatDzd
import dz.sou9.app.util.normalizeForSearch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatTest {
    @Test fun dinars() {
        assertEquals("149\u202F900 DA", formatDzd(149_900))
        assertEquals("650 DA", formatDzd(650))
        assertEquals("1\u202F000\u202F000 DA", formatDzd(1_000_000))
    }

    @Test fun normalize() {
        assertEquals("refrigerateur no frost 460 l", normalizeForSearch("Réfrigérateur No-Frost 460 L"))
    }

    @Test fun wilayas() {
        assertEquals(58, Wilayas.all.size)
        assertEquals("Alger", Wilayas.byCode(16)?.name)
        assertEquals((1..58).toList(), Wilayas.all.map { it.code })
    }
}

class AlertRulesTest {
    private val a = PriceAlert("p", "Phone", targetPrice = 50_000, createdAt = 0)

    @Test fun firesOnceThenRearms() {
        val above = AlertRules.evaluate(a, 55_000, 1)
        assertNull(above.triggeredAt)
        val hit = AlertRules.evaluate(above, 49_000, 2)
        assertEquals(2L, hit.triggeredAt)
        assertTrue(AlertRules.justTriggered(above, hit))
        val still = AlertRules.evaluate(hit, 48_000, 3)
        assertEquals(2L, still.triggeredAt)        // no second notification
        val rearmed = AlertRules.evaluate(still, 51_000, 4)
        assertNull(rearmed.triggeredAt)
    }
}

class SampleCatalogTest {
    private val catalog = SampleCatalog(now = { 1_750_000_000_000 })

    @Test fun searchMatchesAccentInsensitiveTokens() = runTest {
        val r = catalog.search(SearchQuery(text = "redmi note"))
        assertTrue(r.any { it.id == "p-rn13" })
        assertTrue(catalog.search(SearchQuery(text = "refrigerateur")).isNotEmpty())
    }

    @Test fun wilayaFilterOnlyKeepsDeliverableOffers() = runTest {
        // Tlemcen (13) is served by the Oran shop and nationwide sellers, not by the Sétif shop.
        val all = catalog.offers("p-rn13")
        val inTlemcen = all.filter { it.availableIn(13) }
        assertTrue(inTlemcen.size < all.size)
        val r = catalog.search(SearchQuery(productIds = listOf("p-rn13"), wilayaCode = 13, inStockOnly = false)).single()
        assertEquals(inTlemcen.filter { it.condition == Condition.NEW }.minOf { it.price }, r.bestPrice)
    }

    @Test fun sortAndDealsFilter() = runTest {
        val asc = catalog.search(SearchQuery(categorySlug = "smartphones", sort = SortOrder.PRICE_ASC))
        assertEquals(asc.map { it.bestPrice }.sorted(), asc.map { it.bestPrice })
        val deals = catalog.search(SearchQuery(minDiscount = 10, sort = SortOrder.DISCOUNT))
        assertTrue(deals.isNotEmpty())
        assertTrue(deals.all { it.discountPercent >= 10 })
    }

    @Test fun historyEndsAtCurrentBestPrice() = runTest {
        val h = catalog.priceHistory("p-a55", 90)
        assertEquals(91, h.size)
        assertEquals(catalog.offers("p-a55").filter { it.condition == Condition.NEW }.minOf { it.price }, h.last().minPrice)
        assertNotNull(catalog.product("p-a55"))
    }
}
