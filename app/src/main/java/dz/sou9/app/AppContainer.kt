package dz.sou9.app

import android.content.Context
import dz.sou9.app.data.local.UserPrefs
import dz.sou9.app.data.remote.SupabaseCatalog
import dz.sou9.app.data.repository.CatalogRepository
import dz.sou9.app.data.sample.SampleCatalog

/** Manual dependency container: small enough not to need a DI framework. */
class AppContainer(context: Context) {
    val prefs = UserPrefs(context.applicationContext)

    val catalog: CatalogRepository =
        if (BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank())
            SupabaseCatalog(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
        else SampleCatalog()
}
