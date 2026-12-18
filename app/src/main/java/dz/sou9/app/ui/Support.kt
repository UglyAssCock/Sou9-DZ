package dz.sou9.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dz.sou9.app.AppContainer
import dz.sou9.app.Sou9Application

/** Loading state of one async piece of screen data. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>

    val valueOrNull: T? get() = (this as? Ready<T>)?.value
}

suspend fun <T> load(block: suspend () -> T): Load<T> =
    try {
        Load.Ready(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Load.Failed("Impossible de charger les prix. Vérifiez votre connexion.")
    }

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as Sou9Application).container

@Composable
inline fun <reified VM : ViewModel> sou9ViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}
