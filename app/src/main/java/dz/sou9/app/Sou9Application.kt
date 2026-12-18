package dz.sou9.app

import android.app.Application
import dz.sou9.app.work.PriceAlertWorker

class Sou9Application : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        PriceAlertWorker.createChannel(this)
        // WorkManager may be unavailable in some test/instrumented contexts; alerts are best-effort.
        runCatching { PriceAlertWorker.schedule(this) }
    }
}
