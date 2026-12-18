package dz.sou9.app

import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.data.sample.SampleCatalog
import dz.sou9.app.ui.components.ProductKind
import dz.sou9.app.ui.components.ProductKind.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductKindTest {
    @Test fun guessesFromNames() {
        val cases = mapOf(
            "Samsung Galaxy A55 5G 8/256 Go" to PHONE,
            "Samsung Galaxy Watch 6 40 mm" to WATCH,
            "TV Box Android 4K" to BOX,
            "Smart TV QLED 4K 65\"" to TV,
            "Manette sans fil PS5" to GAMEPAD,
            "Sony PlayStation 5 Slim 1 To" to CONSOLE,
            "Huile de table 5 L" to BOTTLE,
            "Huile moteur 5W30 5 L" to BOTTLE,
            "Eau de parfum homme 100 ml" to PERFUME,
            "Table à manger + 6 chaises" to TABLE,
            "Chaise de bureau ergonomique" to CHAIR,
            "Meuble TV moderne 180 cm" to TABLE,
            "Casque moto intégral" to HELMET,
            "Casque Bluetooth à réduction de bruit" to HEADPHONES,
            "Tapis de course pliable" to TREADMILL,
            "Tapis de yoga 6 mm" to MAT,
            "Thé vert 500 g" to JAR,
            "Lave-vaisselle 12 couverts" to WASHER,
            "Micro-ondes 25 L grill" to MICROWAVE,
            "T-shirt coton oversize" to TSHIRT,
        )
        cases.forEach { (name, kind) -> assertEquals(name, kind, ProductKind.guess(name, null)) }
        assertEquals(PHONE, ProductKind.guess("Honor X8b", "smartphones"))
    }

    @Test fun demoCatalogueIsLargeAndEveryCategoryIsFilled() = runTest {
        val all = SampleCatalog().search(SearchQuery(inStockOnly = false, limit = 1000))
        assertTrue("only ${all.size} products", all.size >= 100)
        assertEquals(10, all.map { it.categorySlug }.toSet().size)
        assertTrue(all.all { it.offerCount >= 2 })
        // Nothing falls back to the generic box drawing.
        assertTrue(all.filter { ProductKind.guess(it.name, it.categorySlug) == GENERIC }.joinToString { it.name }, all.none { ProductKind.guess(it.name, it.categorySlug) == GENERIC })
    }
}
