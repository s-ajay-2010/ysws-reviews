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
        refresh(applicationContext, notify = true, onlyDue = true)
        Updater.autoUpdate(applicationContext)
        // The tick chains itself; the periodic job only restarts the chain if it died (KEEP)
        scheduleTick(applicationContext, if ("tick" in tags) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP)
        return Result.success()
    }

    companion object {
        private const val CHANNEL = "queue"

        /** Site is due when any of its programs' interval (own if pinged, else the default) has passed. */
        private fun due(store: Store, site: Site, prev: List<Row>, now: Long): Boolean {
            val keys = prev.filter { it.site == site.name }.map { it.key }
            val pinged = store.pings
            val min = (keys.filter { it in pinged }.map { store.intervalFor(it) } + store.intervalMin).min()
            // A little slack so a job that wakes slightly early still counts
            return now - store.lastCheck(site.name) >= (min * 60_000L) - 30_000L
        }

        suspend fun refresh(ctx: Context, notify: Boolean, onlyDue: Boolean = false): List<Row> = withContext(Dispatchers.IO) {
            val store = Store(ctx)
            store.bindScrapers()
            val active = Scrapers.SITES.filter { it.configured }
            val activeNames = active.map { it.name }.toSet()
            // Rows of sites whose URL was removed go away
            val prev = store.rows.filter { it.site in activeNames }
            val now = System.currentTimeMillis()
            val sites = if (onlyDue) active.filter { due(store, it, prev, now) } else active
            if (sites.isEmpty()) { if (prev.size != store.rows.size) { store.rows = prev; QueueWidget.update(ctx) }; return@withContext prev }
            val fresh = coroutineScope {
                sites.map { s -> async { Scrapers.run(s, prev) } }.awaitAll().flatten()
            }
            sites.forEach { store.setLastCheck(it.name, now) }
            val names = sites.map { it.name }.toSet()
            // Keep untouched sites' rows, in the usual site order
            val rows = (prev.filter { it.site !in names } + fresh).sortedBy { r -> Scrapers.SITES.indexOfFirst { it.name == r.site } }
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
            val pi = PendingIntent.getActivity(ctx, r.key.hashCode(),
                Intent(ctx, LoginActivity::class.java).putExtra("url", r.url), PendingIntent.FLAG_IMMUTABLE)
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

        private val NET = Constraints(requiredNetworkType = NetworkType.CONNECTED)

        fun schedule(ctx: Context) {
            // Android's periodic work can't run more often than every 15 min: it stays as the safety net
            val min = Store(ctx).wakeMinutes().toLong().coerceAtLeast(15)
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(min, TimeUnit.MINUTES).setConstraints(NET).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("refresh", ExistingPeriodicWorkPolicy.UPDATE, req)
            scheduleTick(ctx, ExistingWorkPolicy.REPLACE)
        }

        /** For intervals under 15 min: a one-off run that re-schedules itself after each check. */
        private fun scheduleTick(ctx: Context, policy: ExistingWorkPolicy) {
            val wm = WorkManager.getInstance(ctx)
            val wake = Store(ctx).wakeMinutes()
            if (wake >= 15) { wm.cancelUniqueWork("tick"); return }
            val req = OneTimeWorkRequestBuilder<RefreshWorker>().setInitialDelay(wake.toLong(), TimeUnit.MINUTES).setConstraints(NET).addTag("tick").build()
            wm.enqueueUniqueWork("tick", policy, req)
        }
    }
}
