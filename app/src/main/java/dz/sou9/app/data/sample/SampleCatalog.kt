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
        Seller("s-tlemcen", "Tlemcen Mode", SellerKind.LOCAL_SHOP, 13, deliversNationwide = false, deliveryWilayas = listOf(31, 46, 22, 20), rating = 4.4,
            description = "Prêt-à-porter homme, femme et traditionnel."),
        Seller("s-blida", "Mitidja Hyper", SellerKind.RETAILER, 9, deliversNationwide = false, deliveryWilayas = listOf(16, 35, 42, 44, 26, 10), rating = 4.2, verified = true,
            description = "Hypermarché : épicerie, maison, hygiène."),
        Seller("s-soummam", "Soummam Gaming", SellerKind.RETAILER, 6, deliversNationwide = true, rating = 4.6, verified = true,
            description = "Consoles, PC gamer et périphériques."),
    ).associateBy { it.id }

    /** Which shops sell which categories. Each product gets 2–5 of its category's shops. */
    private val pools = mapOf(
        "smartphones" to listOf("s-babez", "s-wahran", "s-atlas", "s-setif", "s-souk", "s-soummam"),
        "electronics" to listOf("s-babez", "s-cirta", "s-atlas", "s-wahran", "s-soummam", "s-souk"),
        "computers-gaming" to listOf("s-soummam", "s-babez", "s-atlas", "s-setif", "s-souk"),
        "home-appliances" to listOf("s-cirta", "s-setif", "s-atlas", "s-blida"),
        "fashion" to listOf("s-tlemcen", "s-atlas", "s-sahara", "s-souk"),
        "furniture" to listOf("s-kasbah", "s-setif", "s-atlas", "s-blida"),
        "groceries" to listOf("s-blida", "s-setif", "s-atlas"),
        "beauty" to listOf("s-annaba", "s-blida", "s-atlas", "s-souk"),
        "automotive" to listOf("s-djurdjura", "s-atlas", "s-souk", "s-setif"),
        "sports" to listOf("s-sahara", "s-atlas", "s-souk", "s-tlemcen"),
    )

    private data class Seed(
        val id: String, val name: String, val brand: String?, val category: String,
        val basePrice: Long, val sellerIds: List<String>, val specs: Map<String, String> = emptyMap(),
        val dropPercent: Int = 0,
    )

    private class CategoryBuilder(val category: String, val pool: List<String>, val out: MutableList<Seed>) {
        fun p(id: String, name: String, brand: String?, price: Long, drop: Int = 0, specs: Map<String, String> = emptyMap(), shops: List<String>? = null) {
            val r = Random(id.hashCode())
            val n = (2 + r.nextInt(4)).coerceAtMost(pool.size)
            // The classifieds marketplace (used items) is never the reference shop, so keep it last.
            out += Seed(id, name, brand, category, price, (shops ?: pool.shuffled(r).take(n)).sortedBy { it == "s-souk" }, specs, drop)
        }
    }

    private val seeds: List<Seed> = buildList {
        fun cat(slug: String, body: CategoryBuilder.() -> Unit) = CategoryBuilder(slug, pools.getValue(slug), this).body()

        cat("smartphones") {
            p("p-a55", "Samsung Galaxy A55 5G 8/256 Go", "Samsung", 78_900, 12,
                mapOf("Écran" to "6,6\" Super AMOLED 120 Hz", "Stockage" to "256 Go", "RAM" to "8 Go", "Batterie" to "5000 mAh"),
                shops = listOf("s-babez", "s-wahran", "s-atlas", "s-souk"))
            p("p-rn13", "Xiaomi Redmi Note 13 Pro 8/256 Go", "Xiaomi", 52_500, 18,
                mapOf("Écran" to "6,67\" AMOLED", "Appareil photo" to "200 MP", "Stockage" to "256 Go"),
                shops = listOf("s-babez", "s-wahran", "s-atlas", "s-setif", "s-souk"))
            p("p-ip15", "Apple iPhone 15 128 Go", "Apple", 168_000, specs = mapOf("Puce" to "A16 Bionic", "Stockage" to "128 Go", "Écran" to "6,1\" OLED"))
            p("p-hot40", "Infinix Hot 40 Pro 8/256 Go", "Infinix", 31_900, 9)
            p("p-a35", "Samsung Galaxy A35 5G 8/256 Go", "Samsung", 62_900, 6)
            p("p-s24fe", "Samsung Galaxy S24 FE 8/256 Go", "Samsung", 129_000, 8)
            p("p-a15", "Samsung Galaxy A15 4/128 Go", "Samsung", 31_900)
            p("p-rn13s", "Xiaomi Redmi Note 13 8/256 Go", "Xiaomi", 39_900, 5)
            p("p-r13c", "Xiaomi Redmi 13C 6/128 Go", "Xiaomi", 23_900, 10)
            p("p-x6pro", "Xiaomi Poco X6 Pro 12/512 Go", "Xiaomi", 74_900)
            p("p-ip13", "Apple iPhone 13 128 Go", "Apple", 119_000, 6)
            p("p-reno11", "Oppo Reno 11 F 8/256 Go", "Oppo", 58_900)
            p("p-c67", "Realme C67 8/256 Go", "Realme", 33_900, 7)
            p("p-x8b", "Honor X8b 8/256 Go", "Honor", 41_900, 11)
            p("p-spark20", "Tecno Spark 20 Pro 8/256 Go", "Tecno", 29_900)
        }
        cat("electronics") {
            p("p-tv55", "Smart TV 4K 55\" Android TV", "Condor", 74_000, 15,
                mapOf("Taille" to "55\"", "Résolution" to "4K UHD", "Système" to "Android TV"))
            p("p-tv43", "Smart TV Full HD 43\"", "Iris", 42_000)
            p("p-tv65", "Smart TV QLED 4K 65\"", "Samsung", 189_000, 7)
            p("p-buds", "Écouteurs sans fil ANC", "JBL", 14_500)
            p("p-airpods", "Apple AirPods Pro 2", "Apple", 52_000, 9)
            p("p-wh720", "Casque Bluetooth à réduction de bruit", "Sony", 26_900, 14)
            p("p-watch", "Montre connectée Redmi Watch 4", "Xiaomi", 16_900, 7)
            p("p-gw6", "Samsung Galaxy Watch 6 40 mm", "Samsung", 39_900)
            p("p-flip6", "Enceinte Bluetooth étanche", "JBL", 24_500, 12)
            p("p-tvbox", "TV Box Android 4K", "Géant", 8_900)
            p("p-eos", "Appareil photo reflex 24 MP + objectif 18-55", "Canon", 98_000)
            p("p-taba9", "Tablette Samsung Galaxy Tab A9+ 64 Go", "Samsung", 42_900, 10)
        }
        cat("computers-gaming") {
            p("p-ps5", "Sony PlayStation 5 Slim 1 To", "Sony", 112_000, 10,
                mapOf("Stockage" to "1 To SSD", "Édition" to "Standard (lecteur)"))
            p("p-ideapad", "Lenovo IdeaPad Slim 3 i5 16/512", "Lenovo", 109_000,
                specs = mapOf("Processeur" to "Intel Core i5-12450H", "RAM" to "16 Go", "SSD" to "512 Go"))
            p("p-mouse", "Souris gaming RGB 16000 DPI", "Logitech", 7_900, 22)
            p("p-dualsense", "Manette sans fil PS5", "Sony", 15_900, 8)
            p("p-xboxs", "Xbox Series S 512 Go", "Microsoft", 76_000)
            p("p-switch", "Nintendo Switch OLED", "Nintendo", 82_000, 5)
            p("p-victus", "HP Victus 15 i5 RTX 3050 16/512", "HP", 165_000, 9)
            p("p-mba", "Apple MacBook Air M2 8/256", "Apple", 189_000, 5)
            p("p-tuf", "Asus TUF Gaming A15 Ryzen 7 RTX 4060", "Asus", 239_000)
            p("p-kbd", "Clavier mécanique RGB", "Redragon", 8_500)
            p("p-mon27", "Écran gaming 27\" 165 Hz", "MSI", 54_000, 13)
            p("p-ssd1t", "SSD NVMe 1 To", "Samsung", 14_900, 6)
        }
        cat("home-appliances") {
            p("p-clim", "Climatiseur 12000 BTU Inverter", "Condor", 62_000, 14,
                mapOf("Puissance" to "12000 BTU", "Technologie" to "Inverter", "Classe" to "A++"))
            p("p-clim18", "Climatiseur 18000 BTU Inverter", "LG", 98_000)
            p("p-frigo", "Réfrigérateur No Frost 460 L", "Brandt", 98_000)
            p("p-frigo350", "Réfrigérateur combiné 350 L", "Iris", 72_000, 8)
            p("p-lave", "Machine à laver 8 kg 1400 tr/min", "LG", 84_500, 6)
            p("p-lave7", "Machine à laver 7 kg", "Condor", 56_000)
            p("p-cuisiniere", "Cuisinière 4 feux avec four", "Enie", 45_000)
            p("p-mo", "Micro-ondes 25 L grill", "Samsung", 21_900, 10)
            p("p-aspi", "Aspirateur sans sac 2000 W", "Philips", 18_900)
            p("p-chauffage", "Chauffage à gaz 12 kW", "Enie", 24_000, 12)
            p("p-fer", "Fer à repasser vapeur", "Philips", 6_900)
            p("p-lv", "Lave-vaisselle 12 couverts", "Beko", 79_000, 7)
        }
        cat("fashion") {
            p("p-sneak", "Baskets running homme", "Adidas", 11_500, 25)
            p("p-airmax", "Baskets lifestyle homme", "Nike", 24_000)
            p("p-veste", "Veste matelassée hiver", null, 6_900)
            p("p-jean", "Jean slim homme", "Levi's", 8_900, 10)
            p("p-robe", "Robe kabyle brodée", null, 18_000)
            p("p-abaya", "Abaya brodée femme", null, 7_500, 15)
            p("p-sac", "Sac à main cuir femme", null, 12_000, 15)
            p("p-casio", "Montre homme acier", "Casio", 9_500)
            p("p-tshirt", "T-shirt coton oversize", "Puma", 3_900, 20)
            p("p-surv", "Survêtement homme", "Adidas", 13_900)
            p("p-lunettes", "Lunettes de soleil polarisées", null, 4_500)
        }
        cat("furniture") {
            p("p-salon", "Salon d'angle 7 places velours", null, 145_000, 11)
            p("p-canape", "Canapé 3 places convertible", null, 68_000)
            p("p-matelas", "Matelas orthopédique 160×200", null, 38_000)
            p("p-lit", "Lit double 160×200 avec sommier", null, 59_000, 9)
            p("p-armoire", "Armoire 3 portes miroir", null, 52_000)
            p("p-table", "Table à manger + 6 chaises", null, 79_000, 12)
            p("p-bureau", "Bureau d'angle 120 cm", null, 21_000)
            p("p-chaise", "Chaise de bureau ergonomique", null, 18_900, 15)
            p("p-commode", "Commode 5 tiroirs", null, 24_000)
            p("p-meubletv", "Meuble TV moderne 180 cm", null, 27_000)
        }
        cat("groceries") {
            p("p-huile", "Huile de table 5 L", "Elio", 650)
            p("p-cafe", "Café moulu 250 g (lot de 4)", null, 1_400, 8)
            p("p-semoule", "Semoule extra 25 kg", null, 1_900)
            p("p-sucre", "Sucre blanc 5 kg", null, 480)
            p("p-lait", "Lait en poudre 1 kg", null, 1_500, 6)
            p("p-the", "Thé vert 500 g", null, 850)
            p("p-pates", "Pâtes 500 g (lot de 10)", null, 1_500, 10)
            p("p-dattes", "Dattes Deglet Nour 1 kg", null, 950)
            p("p-eau", "Eau minérale 1,5 L (pack de 6)", null, 270)
            p("p-fromage", "Fromage en portions (32)", null, 650, 7)
        }
        cat("beauty") {
            p("p-parfum", "Eau de parfum homme 100 ml", null, 13_500, 16)
            p("p-parfumf", "Eau de parfum femme 100 ml", null, 15_900)
            p("p-lisseur", "Lisseur cheveux céramique", "Philips", 6_200)
            p("p-seche", "Sèche-cheveux 2200 W", "Babyliss", 7_900, 10)
            p("p-tondeuse", "Tondeuse barbe rechargeable", "Philips", 8_900)
            p("p-creme", "Crème hydratante visage 50 ml", "Nivea", 1_900)
            p("p-shampoing", "Shampoing 400 ml", null, 900, 12)
            p("p-brosse", "Brosse à dents électrique", "Oral-B", 8_500, 12)
            p("p-serum", "Sérum vitamine C 30 ml", null, 2_900)
        }
        cat("automotive") {
            p("p-pneu", "Pneu 205/55 R16 (unité)", "Michelin", 16_800)
            p("p-pneu15", "Pneu 185/65 R15 (unité)", "Continental", 12_900, 8)
            p("p-batterie", "Batterie voiture 70 Ah", null, 17_500, 10)
            p("p-huilemoteur", "Huile moteur 5W30 5 L", "Total", 6_900)
            p("p-dashcam", "Dashcam Full HD avant/arrière", null, 8_900, 13)
            p("p-autoradio", "Autoradio Android 9\" CarPlay", null, 19_900)
            p("p-casquemoto", "Casque moto intégral", null, 12_500)
            p("p-housse", "Housse siège auto (jeu complet)", null, 7_500, 9)
        }
        cat("sports") {
            p("p-velo", "Vélo VTT 27,5\" 21 vitesses", null, 39_000, 10)
            p("p-tapis", "Tapis de course pliable", null, 72_000)
            p("p-halteres", "Haltères réglables 2×20 kg", null, 21_000, 12)
            p("p-ballon", "Ballon de football taille 5", "Adidas", 4_900)
            p("p-maillot", "Maillot de football domicile", null, 6_500)
            p("p-trott", "Trottinette électrique 350 W", null, 59_000, 9)
            p("p-veloapp", "Vélo d'appartement", null, 34_000)
            p("p-yoga", "Tapis de yoga 6 mm", null, 2_900)
            p("p-raquette", "Raquette de tennis", "Wilson", 14_500)
            p("p-banc", "Banc de musculation", null, 25_000, 7)
        }
    }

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
