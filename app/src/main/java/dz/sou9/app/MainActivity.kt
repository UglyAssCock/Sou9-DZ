package dz.sou9.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import dz.sou9.app.ui.components.LocalReduceMotion
import dz.sou9.app.ui.navigation.Sou9App
import dz.sou9.app.ui.theme.Sou9Colors
import dz.sou9.app.ui.theme.Sou9Theme

class MainActivity : ComponentActivity() {

    private var pendingProduct by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Sou9Colors.Ink.toArgb()),
            navigationBarStyle = SystemBarStyle.light(Sou9Colors.Cream.toArgb(), Sou9Colors.Ink.toArgb()),
        )
        super.onCreate(savedInstanceState)
        pendingProduct = intent?.getStringExtra(EXTRA_PRODUCT_ID)
        setContent {
            val animationsOff = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            CompositionLocalProvider(LocalReduceMotion provides animationsOff) {
                Sou9Theme {
                    Sou9App(openProductId = pendingProduct, onProductOpened = { pendingProduct = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_PRODUCT_ID)?.let { pendingProduct = it }
    }

    companion object {
        const val EXTRA_PRODUCT_ID = "product_id"
    }
}
