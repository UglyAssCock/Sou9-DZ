package dz.sou9.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dz.sou9.app.data.model.PriceAlert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "sou9_prefs")

/**
 * On-device user state: wishlist, price alerts and the chosen wilaya.
 * Kept local so the app works without an account.
 */
class UserPrefs(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val store get() = context.dataStore

    val wishlist: Flow<Set<String>> = store.data.map { it[WISHLIST].orEmpty() }

    val wilaya: Flow<Int?> = store.data.map { p -> p[WILAYA]?.takeIf { it > 0 } }

    val alerts: Flow<List<PriceAlert>> = store.data.map { p ->
        p[ALERTS]?.let { raw -> runCatching { json.decodeFromString<List<AlertJson>>(raw) }.getOrNull() }
            .orEmpty().map { it.toModel() }
    }

    val recentSearches: Flow<List<String>> = store.data.map { p ->
        p[RECENT]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
    }

    suspend fun toggleWishlist(productId: String) {
        store.edit { p ->
            val cur = p[WISHLIST].orEmpty()
            p[WISHLIST] = if (productId in cur) cur - productId else cur + productId
        }
    }

    suspend fun setWilaya(code: Int?) {
        store.edit { it[WILAYA] = code ?: 0 }
    }

    suspend fun upsertAlert(alert: PriceAlert) = editAlerts { list ->
        list.filterNot { it.productId == alert.productId } + alert
    }

    suspend fun removeAlert(productId: String) = editAlerts { list -> list.filterNot { it.productId == productId } }

    suspend fun currentAlerts(): List<PriceAlert> = alerts.first()

    suspend fun replaceAlerts(newList: List<PriceAlert>) = editAlerts { newList }

    suspend fun addRecentSearch(q: String) {
        val text = q.trim().takeIf { it.length >= 2 } ?: return
        store.edit { p ->
            val cur = p[RECENT]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
            p[RECENT] = (listOf(text) + cur.filterNot { it.equals(text, ignoreCase = true) }).take(8).joinToString("\n")
        }
    }

    private suspend fun editAlerts(transform: (List<PriceAlert>) -> List<PriceAlert>) {
        store.edit { p ->
            val cur = p[ALERTS]?.let { runCatching { json.decodeFromString<List<AlertJson>>(it) }.getOrNull() }
                .orEmpty().map { it.toModel() }
            p[ALERTS] = json.encodeToString(transform(cur).map { AlertJson.from(it) })
        }
    }

    @Serializable
    private data class AlertJson(
        val productId: String,
        val productName: String,
        val targetPrice: Long,
        val createdAt: Long,
        val lastSeenPrice: Long? = null,
        val triggeredAt: Long? = null,
    ) {
        fun toModel() = PriceAlert(productId, productName, targetPrice, createdAt, lastSeenPrice, triggeredAt)
        companion object {
            fun from(a: PriceAlert) = AlertJson(a.productId, a.productName, a.targetPrice, a.createdAt, a.lastSeenPrice, a.triggeredAt)
        }
    }

    private companion object {
        val WISHLIST = stringSetPreferencesKey("wishlist")
        val WILAYA = intPreferencesKey("wilaya")
        val ALERTS = stringPreferencesKey("alerts")
        val RECENT = stringPreferencesKey("recent_searches")
    }
}
