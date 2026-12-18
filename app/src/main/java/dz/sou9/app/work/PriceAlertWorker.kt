package dz.sou9.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dz.sou9.app.MainActivity
import dz.sou9.app.R
import dz.sou9.app.Sou9Application
import dz.sou9.app.data.model.AlertRules
import dz.sou9.app.data.model.PriceAlert
import dz.sou9.app.data.model.SearchQuery
import dz.sou9.app.util.formatDzd
import java.util.concurrent.TimeUnit

/**
 * Periodically checks every price alert against the current best price and notifies
 * once when the price falls to or below the target. The alert re-arms if the price
 * goes back above the target.
 */
class PriceAlertWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as Sou9Application).container
        val prefs = container.prefs
        val alerts = prefs.currentAlerts()
        if (alerts.isEmpty()) return Result.success()

        val products = runCatching {
            container.catalog.search(
                SearchQuery(productIds = alerts.map { it.productId }, inStockOnly = true, limit = alerts.size)
            )
        }.getOrElse { return Result.retry() }.associateBy { it.id }

        val now = System.currentTimeMillis()
        val updated = alerts.map { alert ->
            val price = products[alert.productId]?.bestPrice ?: return@map alert
            AlertRules.evaluate(alert, price, now).also { next ->
                if (next.triggeredAt != null && alert.triggeredAt == null) notify(next, price)
            }
        }
        prefs.replaceAlerts(updated)
        return Result.success()
    }

    private fun notify(alert: PriceAlert, price: Long) {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(ctx, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_PRODUCT_ID, alert.productId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(ctx, alert.productId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Le prix a baissé : ${formatDzd(price)}")
            .setContentText("${alert.productName} est sous votre seuil de ${formatDzd(alert.targetPrice)}.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        NotificationManagerCompat.from(ctx).notify(alert.productId.hashCode(), n)
    }

    companion object {
        const val CHANNEL_ID = "price_alerts"
        private const val WORK_NAME = "price-alerts"

        fun createChannel(context: Context) {
            val ch = NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_price_alerts), NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = context.getString(R.string.channel_price_alerts_desc)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<PriceAlertWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
