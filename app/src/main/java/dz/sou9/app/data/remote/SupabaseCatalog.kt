package dz.sou9.app.data.remote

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

/**
 * Reads the catalogue from Supabase through its PostgREST API, with the public anon key.
 * Row-level security (supabase/migrations) only allows SELECT for that key.
 */
class SupabaseCatalog(
    baseUrl: String,
    private val anonKey: String,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) : CatalogRepository {

    override val isDemo = false

    private val rest = baseUrl.trimEnd('/') + "/rest/v1"
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private suspend fun call(request: Request): String = withContext(Dispatchers.IO) {
        val req = request.newBuilder()
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $anonKey")
            .header("Accept", "application/json")
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IOException("Supabase ${res.code}: ${body.take(200)}")
            body
        }
    }

    private suspend fun get(path: String, params: Map<String, String>): String {
        val url = "$rest/$path".toHttpUrl().newBuilder().apply {
            params.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        return call(Request.Builder().url(url).get().build())
    }

    private suspend fun rpc(fn: String, body: JsonObject): String =
        call(
            Request.Builder().url("$rest/rpc/$fn")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
        )

    override suspend fun search(query: SearchQuery): List<ProductSummary> {
        val body = buildJsonObject {
            put("p_query", query.text.ifBlank { null })
            put("p_category", query.categorySlug)
            put("p_wilaya", query.wilayaCode)
            put("p_sort", when (query.sort) {
                SortOrder.RELEVANCE -> "relevance"
                SortOrder.PRICE_ASC -> "price_asc"
                SortOrder.PRICE_DESC -> "price_desc"
                SortOrder.DISCOUNT -> "discount"
            })
            put("p_in_stock_only", query.inStockOnly)
            put("p_min_discount", query.minDiscount)
            put("p_seller", query.sellerId)
            query.productIds?.let { ids -> putJsonArray("p_ids") { ids.forEach { add(JsonPrimitive(it)) } } }
            put("p_limit", query.limit)
        }
        return json.decodeFromString<List<SummaryDto>>(rpc("search_products", body)).map { it.toModel() }
    }

    override suspend fun product(id: String): ProductDetail? {
        val rows = json.decodeFromString<List<ProductDto>>(
            get("products", mapOf("id" to "eq.$id", "select" to "id,name,brand,model,category_slug,image_url,specs"))
        )
        val p = rows.firstOrNull() ?: return null
        val summary = search(SearchQuery(productIds = listOf(id), inStockOnly = false, limit = 1)).firstOrNull()
            ?: ProductSummary(p.id, p.name, p.brand, p.categorySlug ?: "", p.imageUrl, 0, 0, 0, null, false, 0)
        val specs = p.specs?.mapValues { (_, v) -> runCatching { v.jsonPrimitive.content }.getOrDefault(v.toString()) }.orEmpty()
        return ProductDetail(summary, model = p.model, specs = specs)
    }

    override suspend fun offers(productId: String): List<Offer> =
        json.decodeFromString<List<OfferDto>>(
            get("offer_details", mapOf("product_id" to "eq.$productId", "order" to "price.asc"))
        ).map { it.toModel() }

    override suspend fun priceHistory(productId: String, days: Int): List<PricePoint> {
        val from = LocalDate.now(ZoneOffset.UTC).minusDays(days.toLong())
        return json.decodeFromString<List<DailyPriceDto>>(
            get("product_daily_prices", mapOf(
                "product_id" to "eq.$productId",
                "day" to "gte.$from",
                "select" to "day,min_price",
                "order" to "day.asc",
            ))
        ).map { PricePoint(LocalDate.parse(it.day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), it.minPrice) }
    }

    override suspend fun seller(id: String): Seller? =
        json.decodeFromString<List<SellerDto>>(get("sellers_public", mapOf("id" to "eq.$id")))
            .firstOrNull()?.toModel()
}

private fun parseTime(s: String?): Long =
    s?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() ?: runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        ?: 0L

private fun sellerKind(s: String?) = when (s) {
    "marketplace" -> SellerKind.MARKETPLACE
    "local_shop" -> SellerKind.LOCAL_SHOP
    else -> SellerKind.RETAILER
}

@Serializable
internal data class SummaryDto(
    val id: String,
    val name: String,
    val brand: String? = null,
    @SerialName("category_slug") val categorySlug: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("best_price") val bestPrice: Long,
    @SerialName("max_price") val maxPrice: Long,
    @SerialName("offer_count") val offerCount: Int,
    @SerialName("reference_price") val referencePrice: Long? = null,
    @SerialName("in_stock") val inStock: Boolean = true,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toModel() = ProductSummary(id, name, brand, categorySlug ?: "", imageUrl, bestPrice, maxPrice, offerCount, referencePrice, inStock, parseTime(updatedAt))
}

@Serializable
internal data class ProductDto(
    val id: String,
    val name: String,
    val brand: String? = null,
    val model: String? = null,
    @SerialName("category_slug") val categorySlug: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    val specs: Map<String, JsonElement>? = null,
)

@Serializable
internal data class SellerDto(
    val id: String,
    val name: String,
    val kind: String? = null,
    @SerialName("wilaya_code") val wilayaCode: Int? = null,
    @SerialName("delivers_nationwide") val deliversNationwide: Boolean = false,
    @SerialName("delivery_wilayas") val deliveryWilayas: List<Int>? = null,
    val rating: Double? = null,
    val verified: Boolean = false,
    val website: String? = null,
    val phone: String? = null,
    val description: String? = null,
    @SerialName("source_name") val sourceName: String? = null,
) {
    fun toModel() = Seller(id, name, sellerKind(kind), wilayaCode, deliversNationwide, deliveryWilayas.orEmpty(), rating, verified, website, phone, description, sourceName)
}

@Serializable
internal data class OfferDto(
    val id: String,
    @SerialName("product_id") val productId: String,
    val title: String,
    val url: String? = null,
    val price: Long,
    @SerialName("old_price") val oldPrice: Long? = null,
    @SerialName("in_stock") val inStock: Boolean = true,
    val condition: String? = null,
    @SerialName("wilaya_code") val wilayaCode: Int? = null,
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("seller_id") val sellerId: String,
    @SerialName("seller_name") val sellerName: String,
    @SerialName("seller_kind") val sellerKind: String? = null,
    @SerialName("seller_wilaya_code") val sellerWilayaCode: Int? = null,
    @SerialName("delivers_nationwide") val deliversNationwide: Boolean = false,
    @SerialName("delivery_wilayas") val deliveryWilayas: List<Int>? = null,
    @SerialName("seller_rating") val sellerRating: Double? = null,
    @SerialName("seller_verified") val sellerVerified: Boolean = false,
    @SerialName("source_name") val sourceName: String? = null,
) {
    fun toModel(): Offer {
        val seller = Seller(sellerId, sellerName, sellerKind(sellerKind), sellerWilayaCode, deliversNationwide,
            deliveryWilayas.orEmpty(), sellerRating, sellerVerified, sourceName = sourceName)
        return Offer(
            id = id, productId = productId, seller = seller, title = title, price = price, oldPrice = oldPrice,
            inStock = inStock,
            condition = when (condition) { "used" -> Condition.USED; "refurbished" -> Condition.REFURBISHED; else -> Condition.NEW },
            wilayaCode = wilayaCode ?: sellerWilayaCode, url = url, lastSeenAt = parseTime(lastSeenAt),
        )
    }
}

@Serializable
internal data class DailyPriceDto(
    val day: String,
    @SerialName("min_price") val minPrice: Long,
)
