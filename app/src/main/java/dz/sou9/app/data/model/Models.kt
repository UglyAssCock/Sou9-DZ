package dz.sou9.app.data.model

/** A product category. [accent] indexes into the UI's accent palette. */
data class Category(
    val slug: String,
    val name: String,
    val nameAr: String,
    val accent: Int,
)

data class Wilaya(val code: Int, val name: String, val nameAr: String) {
    val label: String get() = "%02d · %s".format(code, name)
}

enum class SellerKind { MARKETPLACE, RETAILER, LOCAL_SHOP }

data class Seller(
    val id: String,
    val name: String,
    val kind: SellerKind,
    val wilayaCode: Int?,
    val deliversNationwide: Boolean,
    val deliveryWilayas: List<Int> = emptyList(),
    val rating: Double? = null,
    val verified: Boolean = false,
    val website: String? = null,
    val phone: String? = null,
    val description: String? = null,
    val sourceName: String? = null,
) {
    fun servesWilaya(code: Int?): Boolean =
        code == null || deliversNationwide || wilayaCode == code || code in deliveryWilayas
}

enum class Condition { NEW, USED, REFURBISHED }

/** One seller's listing for a canonical product. Prices are in Algerian dinars (DZD). */
data class Offer(
    val id: String,
    val productId: String,
    val seller: Seller,
    val title: String,
    val price: Long,
    val oldPrice: Long? = null,
    val inStock: Boolean = true,
    val condition: Condition = Condition.NEW,
    val wilayaCode: Int? = seller.wilayaCode,
    val url: String? = null,
    val lastSeenAt: Long,
) {
    fun availableIn(code: Int?): Boolean =
        code == null || seller.deliversNationwide || wilayaCode == code || code in seller.deliveryWilayas
}

/** A canonical product as shown in lists: one row per product, aggregated over its offers. */
data class ProductSummary(
    val id: String,
    val name: String,
    val brand: String?,
    val categorySlug: String,
    val imageUrl: String?,
    val bestPrice: Long,
    val maxPrice: Long,
    val offerCount: Int,
    /** Typical recent price (30-day median of the daily best price). Used for "deal" detection. */
    val referencePrice: Long?,
    val inStock: Boolean,
    val updatedAt: Long,
) {
    val discountPercent: Int
        get() = if (referencePrice != null && referencePrice > bestPrice)
            ((referencePrice - bestPrice) * 100 / referencePrice).toInt() else 0

    /** How much you save by picking the cheapest seller instead of the most expensive one. */
    val spread: Long get() = maxPrice - bestPrice
}

data class ProductDetail(
    val summary: ProductSummary,
    val model: String? = null,
    val specs: Map<String, String> = emptyMap(),
)

data class PricePoint(val dayEpochMillis: Long, val minPrice: Long)

data class PriceAlert(
    val productId: String,
    val productName: String,
    val targetPrice: Long,
    val createdAt: Long,
    val lastSeenPrice: Long? = null,
    val triggeredAt: Long? = null,
)

enum class SortOrder(val label: String) {
    RELEVANCE("Pertinence"),
    PRICE_ASC("Prix ↑"),
    PRICE_DESC("Prix ↓"),
    DISCOUNT("Meilleures baisses"),
}

data class SearchQuery(
    val text: String = "",
    val categorySlug: String? = null,
    val wilayaCode: Int? = null,
    val sort: SortOrder = SortOrder.RELEVANCE,
    val inStockOnly: Boolean = true,
    val minDiscount: Int = 0,
    val sellerId: String? = null,
    val productIds: List<String>? = null,
    val limit: Int = 40,
)
