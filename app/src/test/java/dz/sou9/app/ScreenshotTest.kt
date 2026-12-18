package dz.sou9.app

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dz.sou9.app.ui.components.LocalReduceMotion
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.navigation.compose.rememberNavController
import dz.sou9.app.ui.navigation.Nav
import dz.sou9.app.ui.navigation.Sou9App
import dz.sou9.app.ui.screens.DealsScreen
import dz.sou9.app.ui.screens.SearchScreen
import dz.sou9.app.ui.theme.Sou9Theme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Renders real screens on the JVM (Robolectric native graphics) and writes PNGs to
 * app/build/screenshots, so the UI can be reviewed without a device. CI uploads them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h2000dp-xhdpi")
class ScreenshotTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(name: String, waitForText: String, content: @Composable () -> Unit) {
        rule.setContent { CompositionLocalProvider(LocalReduceMotion provides true) { Sou9Theme { content() } } }
        rule.mainClock.autoAdvance = false
        val deadline = System.currentTimeMillis() + 15_000
        while (rule.onAllNodesWithText(waitForText, substring = true).fetchSemanticsNodes().isEmpty()) {
            check(System.currentTimeMillis() < deadline) { "'$waitForText' never appeared on $name" }
            rule.mainClock.advanceTimeBy(100)
            // Coroutine delays on Dispatchers.Main (e.g. the search debounce) run on Robolectric's looper clock.
            ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
            Thread.sleep(20)
        }
        rule.mainClock.advanceTimeBy(1_500) // let enter animations settle
        // Draw the view directly: captureToImage() waits for idle, which never comes with
        // the infinitely scrolling ribbons.
        val root = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { root.draw(Canvas(bmp)) }
        val out = File("build/screenshots").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home() = shoot("1_home", "Les plus comparés") { Sou9App(openProductId = null, onProductOpened = {}) }

    @Test fun product() = shoot("2_product", "Historique du prix") { Sou9App(openProductId = "p-rn13", onProductOpened = {}) }

    @Test fun deals() = shoot("3_deals", "boutique") { DealsScreen(Nav(rememberNavController())) }

    @Test fun search() = shoot("4_search", " DA") {
        SearchScreen(Nav(rememberNavController()), initialCategory = null, initialText = "")
    }

    @Test fun productFurniture() = shoot("5_product_sofa", "Historique du prix") { Sou9App(openProductId = "p-salon", onProductOpened = {}) }
}
