package dz.sou9.app.data.sample

import dz.sou9.app.data.model.Condition
import dz.sou9.app.data.model.Offer
import dz.sou9.app.data.model.PricePoint
import dz.sou9.app.data.model.ProductDetail
import dz.sou9.app.data.model.ProductSummary
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.model.Seller
import dz.sou9.app.data.model.SellerKind
import dz.sou9.app.data.model.SortOrder
import dz.sou9.app.data.repository.CatalogRepository
import dz.sou9.app.util.normalizeForSearch
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Bundled demo catalogue, used when no backend is configured.
 *
 * Seller names are fictional and prices are illustrative, so the app never presents
 * invented numbers as a real store's price. The UI shows a "démo" badge in this mode.
 */
class SampleCatalog(private val now: () -> Long = System::currentTimeMillis) : CatalogRepository {

    override val isDemo = true

    private val sellers = listOf(
        Seller("s-babez", "Bab Ezzouar Tech", SellerKind.RETAILER, 16, deliversNationwide = true, rating = 4.6, verified = true,
            description = "Smartphones, PC et accessoires. Livraison partout en Algérie.", phone = "0550 00 00 00"),
        Seller("s-wahran", "Wahran Mobile", SellerKind.LOCAL_SHOP, 31, deliversNationwide = false, deliveryWilayas = listOf(27, 22, 13, 46, 29), rating = 4.3,
            description = "Boutique de téléphonie au centre-ville d'Oran."),
        Seller("s-cirta", "Cirta Électro", SellerKind.RETAILER, 25, deliversNationwide = true, rating = 4.4, verified = true,
            description = "Électroménager et TV, garantie 2 ans."),
        Seller("s-atlas", "Atlas Market", SellerKind.MARKETPLACE, 16, deliversNationwide = true, rating = 4.1,
            description = "Marketplace multi-vendeurs. Paiement à la livraison."),
        Seller("s-kasbah", "Maison Kasbah", SellerKind.RETAILER, 16, deliversNationwide = false, deliveryWilayas = listOf(9, 35, 42, 10, 26), rating = 4.7, verified = true,
            description = "Meubles et déco, fabrication locale."),
        Seller("s-setif", "Sétif Shop", SellerKind.LOCAL_SHOP, 19, deliversNationwide = false, deliveryWilayas = listOf(34, 5, 43, 6, 28), rating = 4.0,
            description = "Tout pour la maison, prix de gros."),
        Seller("s-sahara", "Sahara Sport", SellerKind.RETAILER, 30, deliversNationwide = true, rating = 4.2,
            description = "Équipement sportif et fitness."),
        Seller("s-annaba", "Hippone Beauté", SellerKind.LOCAL_SHOP, 23, deliversNationwide = false, deliveryWilayas = listOf(36, 24, 21, 41), rating = 4.5,
            description = "Parfums et cosmétiques authentiques."),
        Seller("s-djurdjura", "Djurdjura Auto", SellerKind.LOCAL_SHOP, 15, deliversNationwide = true, rating = 3.9,
            description = "Pièces et accessoires auto."),
        Seller("s-souk", "Souk Ennas", SellerKind.MARKETPLACE, null, deliversNationwide = true, rating = 3.8,
            description = "Petites annonces de particuliers et pros."),
    ).associateBy { it.id }

    private data class Seed(
        val id: String, val name: String, val brand: String?, val category: String,
        val basePrice: Long, val sellerIds: List<String>, val specs: Map<String, String> = emptyMap(),
        val dropPercent: Int = 0,
    )

    private val seeds = listOf(
        Seed("p-a55", "Samsung Galaxy A55 5G 8/256 Go", "Samsung", "smartphones", 78_900, listOf("s-babez", "s-wahran", "s-atlas", "s-souk"),
            mapOf("Écran" to "6,6\" Super AMOLED 120 Hz", "Stockage" to "256 Go", "RAM" to "8 Go", "Batterie" to "5000 mAh"), dropPercent = 12),
        Seed("p-rn13", "Xiaomi Redmi Note 13 Pro 8/256 Go", "Xiaomi", "smartphones", 52_500, listOf("s-babez", "s-wahran", "s-atlas", "s-setif", "s-souk"),
            mapOf("Écran" to "6,67\" AMOLED", "Appareil photo" to "200 MP", "Stockage" to "256 Go"), dropPercent = 18),
        Seed("p-ip15", "Apple iPhone 15 128 Go", "Apple", "smartphones", 168_000, listOf("s-babez", "s-atlas", "s-souk"),
            mapOf("Puce" to "A16 Bionic", "Stockage" to "128 Go", "Écran" to "6,1\" OLED")),
        Seed("p-hot40", "Infinix Hot 40 Pro 8/256 Go", "Infinix", "smartphones", 31_900, listOf("s-wahran", "s-setif", "s-atlas"), dropPercent = 9),
        Seed("p-tv55", "Smart TV 4K 55\" Android TV", "Condor", "electronics", 74_000, listOf("s-cirta", "s-atlas", "s-setif"),
            mapOf("Taille" to "55\"", "Résolution" to "4K UHD", "Système" to "Android TV"), dropPercent = 15),
        Seed("p-buds", "Écouteurs sans fil ANC", "JBL", "electronics", 14_500, listOf("s-babez", "s-atlas", "s-wahran")),
        Seed("p-watch", "Montre connectée Redmi Watch 4", "Xiaomi", "electronics", 16_900, listOf("s-babez", "s-atlas"), dropPercent = 7),
        Seed("p-ps5", "Sony PlayStation 5 Slim 1 To", "Sony", "computers-gaming", 112_000, listOf("s-babez", "s-atlas", "s-souk"),
            mapOf("Stockage" to "1 To SSD", "Édition" to "Standard (lecteur)"), dropPercent = 10),
        Seed("p-ideapad", "Lenovo IdeaPad Slim 3 i5 16/512", "Lenovo", "computers-gaming", 109_000, listOf("s-babez", "s-atlas", "s-setif"),
            mapOf("Processeur" to "Intel Core i5-12450H", "RAM" to "16 Go", "SSD" to "512 Go")),
        Seed("p-mouse", "Souris gaming RGB 16000 DPI", "Logitech", "computers-gaming", 7_900, listOf("s-babez", "s-atlas", "s-wahran"), dropPercent = 22),
        Seed("p-clim", "Climatiseur 12000 BTU Inverter", "Condor", "home-appliances", 62_000, listOf("s-cirta", "s-setif", "s-atlas"),
            mapOf("Puissance" to "12000 BTU", "Technologie" to "Inverter", "Classe" to "A++"), dropPercent = 14),
        Seed("p-frigo", "Réfrigérateur No Frost 460 L", "Brandt", "home-appliances", 98_000, listOf("s-cirta", "s-setif")),
        Seed("p-lave", "Machine à laver 8 kg 1400 tr/min", "LG", "home-appliances", 84_500, listOf("s-cirta", "s-atlas", "s-setif"), dropPercent = 6),
        Seed("p-sneak", "Baskets running homme", "Adidas", "fashion", 11_500, listOf("s-sahara", "s-atlas", "s-souk"), dropPercent = 25),
        Seed("p-veste", "Veste matelassée hiver", null, "fashion", 6_900, listOf("s-atlas", "s-souk")),
        Seed("p-salon", "Salon d'angle 7 places velours", null, "furniture", 145_000, listOf("s-kasbah", "s-setif"), dropPercent = 11),
        Seed("p-matelas", "Matelas orthopédique 160×200", null, "furniture", 38_000, listOf("s-kasbah", "s-setif", "s-atlas")),
        Seed("p-huile", "Huile de table 5 L", "Elio", "groceries", 650, listOf("s-setif", "s-atlas")),
        Seed("p-cafe", "Café moulu 250 g (lot de 4)", null, "groceries", 1_400, listOf("s-setif", "s-atlas"), dropPercent = 8),
        Seed("p-parfum", "Eau de parfum homme 100 ml", null, "beauty", 13_500, listOf("s-annaba", "s-atlas", "s-souk"), dropPercent = 16),
        Seed("p-lisseur", "Lisseur cheveux céramique", "Philips", "beauty", 6_200, listOf("s-annaba", "s-atlas")),
        Seed("p-pneu", "Pneu 205/55 R16 (unité)", "Michelin", "automotive", 16_800, listOf("s-djurdjura", "s-atlas")),
        Seed("p-dashcam", "Dashcam Full HD avant/arrière", null, "automotive", 8_900, listOf("s-djurdjura", "s-atlas", "s-souk"), dropPercent = 13),
        Seed("p-velo", "Vélo VTT 27,5\" 21 vitesses", null, "sports", 39_000, listOf("s-sahara", "s-atlas", "s-souk"), dropPercent = 10),
        Seed("p-tapis", "Tapis de course pliable", null, "sports", 72_000, listOf("s-sahara", "s-atlas")),
    )

    private fun rnd(key: String) = Random(key.hashCode())

    private fun round50(v: Double): Long = ((v / 50.0).roundToLong() * 50).coerceAtLeast(50)

    /** Offers are derived deterministically from the seed so screens stay stable between launches. */
    private val offersByProduct: Map<String, List<Offer>> = seeds.associate { s ->
        val r = rnd(s.id)
        val current = s.basePrice * (100 - s.dropPercent) / 100.0
        s.id to s.sellerIds.mapIndexed { i, sid ->
            val seller = sellers.getValue(sid)
            val factor = if (i == 0) 1.0 else 1.0 + r.nextDouble(0.02, 0.16)
            val price = round50(current * factor)
            val used = seller.kind == SellerKind.MARKETPLACE && sid == "s-souk"
            Offer(
                id = "${s.id}-$sid",
                productId = s.id,
                seller = seller,
                title = s.name + if (used) " (occasion, très bon état)" else "",
                price = if (used) round50(price * 0.82) else price,
                oldPrice = if (s.dropPercent > 0 && i == 0) s.basePrice else null,
                inStock = i != s.sellerIds.lastIndex || r.nextBoolean(),
                condition = if (used) Condition.USED else Condition.NEW,
                lastSeenAt = now() - r.nextLong(10, 360) * 60_000,
            )
        }
    }

    private fun summarize(s: Seed, all: List<Offer>): ProductSummary? {
        // Headline prices compare new items; used listings only count when nothing new is offered.
        val offers = all.filter { it.condition == Condition.NEW }.ifEmpty { all }
        if (offers.isEmpty()) return null
        return ProductSummary(
            id = s.id, name = s.name, brand = s.brand, categorySlug = s.category, imageUrl = null,
            bestPrice = offers.minOf { it.price }, maxPrice = offers.maxOf { it.price },
            offerCount = all.size,
            referencePrice = if (s.dropPercent > 0) s.basePrice else round50(newPrices(s.id).min() * 1.01),
            inStock = all.any { it.inStock },
            updatedAt = all.maxOf { it.lastSeenAt },
        )
    }

    private fun newPrices(productId: String) =
        offersByProduct.getValue(productId).filter { it.condition == Condition.NEW }.map { it.price }

    override suspend fun search(query: SearchQuery): List<ProductSummary> {
        val needle = normalizeForSearch(query.text)
        val tokens = needle.split(' ').filter { it.isNotBlank() }
        val rows = seeds.asSequence()
            .filter { query.categorySlug == null || it.category == query.categorySlug }
            .filter { query.productIds == null || it.id in query.productIds }
            .filter { s ->
                tokens.isEmpty() || normalizeForSearch("${s.name} ${s.brand.orEmpty()} ${s.category}").let { hay -> tokens.all { it in hay } }
            }
            .mapNotNull { s ->
                val offers = offersByProduct.getValue(s.id)
                    .filter { it.availableIn(query.wilayaCode) }
                    .filter { !query.inStockOnly || it.inStock }
                    .filter { query.sellerId == null || it.seller.id == query.sellerId }
                summarize(s, offers)
            }
            .filter { it.discountPercent >= query.minDiscount }
            .toList()
        val sorted = when (query.sort) {
            SortOrder.RELEVANCE -> rows.sortedByDescending { it.offerCount * 10 + it.discountPercent }
            SortOrder.PRICE_ASC -> rows.sortedBy { it.bestPrice }
            SortOrder.PRICE_DESC -> rows.sortedByDescending { it.bestPrice }
            SortOrder.DISCOUNT -> rows.sortedByDescending { it.discountPercent }
        }
        return sorted.take(query.limit)
    }

    override suspend fun product(id: String): ProductDetail? {
        val s = seeds.firstOrNull { it.id == id } ?: return null
        val summary = summarize(s, offersByProduct.getValue(id)) ?: return null
        return ProductDetail(summary, specs = s.specs)
    }

    override suspend fun offers(productId: String): List<Offer> =
        offersByProduct[productId].orEmpty().sortedBy { it.price }

    override suspend fun priceHistory(productId: String, days: Int): List<PricePoint> {
        val s = seeds.firstOrNull { it.id == productId } ?: return emptyList()
        val r = rnd(productId + "h")
        val today = now() / DAY * DAY
        val current = newPrices(productId).min().toDouble()
        val dropDay = (days * 0.15).toInt().coerceAtLeast(3)
        var level = s.basePrice.toDouble()
        return (days downTo 0).map { ago ->
            // A random walk around the base price that converges to today's best price.
            level += (s.basePrice - level) * 0.15 + s.basePrice * r.nextDouble(-0.012, 0.012)
            val v = if (ago <= dropDay) current + (level - current) * ago / dropDay else level
            PricePoint(today - ago * DAY, if (ago == 0) current.toLong() else round50(v))
        }
    }

    override suspend fun seller(id: String): Seller? = sellers[id]

    private companion object {
        const val DAY = 86_400_000L
    }
}
