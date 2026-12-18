package dz.sou9.app.data.repository

import dz.sou9.app.data.model.Offer
import dz.sou9.app.data.model.PricePoint
import dz.sou9.app.data.model.ProductDetail
import dz.sou9.app.data.model.ProductSummary
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.model.Seller

/**
 * Read-only access to the price-comparison catalogue.
 *
 * The automated pipeline (see /pipeline) is the only writer; the app only reads.
 */
interface CatalogRepository {
    /** True when the data is bundled demo data rather than the live backend. */
    val isDemo: Boolean

    suspend fun search(query: SearchQuery): List<ProductSummary>
    suspend fun product(id: String): ProductDetail?
    suspend fun offers(productId: String): List<Offer>
    suspend fun priceHistory(productId: String, days: Int): List<PricePoint>
    suspend fun seller(id: String): Seller?
}
