package dev.ysws.queue

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        refresh(applicationContext, notify = true)
        return Result.success()
    }

    companion object {
        private const val CHANNEL = "queue"

        suspend fun refresh(ctx: Context, notify: Boolean): List<Row> = withContext(Dispatchers.IO) {
            val store = Store(ctx)
            Scrapers.terraToken = { store.terraToken }
            val prev = store.rows
            val rows = coroutineScope {
                Scrapers.SITES.map { s -> async { Scrapers.run(s, prev) } }.awaitAll().flatten()
            }
            store.rows = rows
            QueueWidget.update(ctx)
            if (notify) ping(ctx, store, prev, rows)
            rows
        }

        private fun ping(ctx: Context, store: Store, prev: List<Row>, rows: List<Row>) {
            val pings = store.pings
            val old = prev.filter { it.error == null }.associateBy { it.key }
            for (r in rows) {
                if (r.key !in pings || r.error != null) continue
                val before = old[r.key]?.pending ?: continue
                val now = r.pending
                if (now == before || (store.pingMode == "up" && now < before)) continue
                notify(ctx, r, before, now)
            }
        }

        private fun notify(ctx: Context, r: Row, before: Int, now: Int) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                android.os.Build.VERSION.SDK_INT >= 33) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Queue updates", NotificationManager.IMPORTANCE_DEFAULT))
            val pi = PendingIntent.getActivity(ctx, r.key.hashCode(), Intent(Intent.ACTION_VIEW, Uri.parse(r.url)), PendingIntent.FLAG_IMMUTABLE)
            val title = if (r.site == r.program) r.site else "${r.site} · ${r.program}"
            val detail = r.stages.joinToString(" · ") { "${it.name} ${it.count}" }
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("$title: $before → $now")
                .setContentText(detail)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(ctx).notify(r.key.hashCode(), n)
        }

        fun schedule(ctx: Context) {
            val min = Store(ctx).intervalMin.toLong().coerceAtLeast(15)
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(min, TimeUnit.MINUTES)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
