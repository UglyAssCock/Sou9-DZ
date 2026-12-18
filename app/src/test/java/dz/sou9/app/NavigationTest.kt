package dz.sou9.app

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import dz.sou9.app.ui.components.LocalReduceMotion
import dz.sou9.app.ui.navigation.Sou9App
import dz.sou9.app.ui.theme.Sou9Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Taps through the real app: product list → product page → store link. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h2000dp-xhdpi")
class NavigationTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun waitForText(text: String) = rule.waitUntil(10_000) {
        rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun tappingAProductOpensItsPageAndOffersOpenTheBrowser() {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                Sou9Theme { Sou9App(openProductId = null, onProductOpened = {}) }
            }
        }
        waitForText("Les plus comparés")

        // A row in "Les plus comparés" shows "N offres".
        rule.onAllNodesWithText(" offres", substring = true).onFirst().performClick()
        waitForText("Historique du prix")
        waitForText("Les offres")

        rule.onAllNodesWithText("Chercher").onFirst().performClick()
        val started: Intent = shadowOf(rule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertTrue(started.dataString!!.startsWith("https://"))
    }

    @Test fun tappingADealCardOpensTheProduct() {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                Sou9Theme { Sou9App(openProductId = null, onProductOpened = {}) }
            }
        }
        waitForText("Bons plans")
        // "dès <price>" only appears on product cards.
        rule.onAllNodesWithText("dès").onFirst().performClick()
        waitForText("Historique du prix")
    }
}
