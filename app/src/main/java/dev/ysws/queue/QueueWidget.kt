package dev.ysws.queue

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.text.DateFormat
import java.util.Date

/** Caelestia-style home screen widget: header, big total, grouped per-site rows. Tap opens the app, ↻ refreshes. */
class QueueWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx)

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == REFRESH) WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<RefreshWorker>().build())
    }

    companion object {
        private const val REFRESH = "dev.ysws.queue.WIDGET_REFRESH"
        private val ROWS = listOf(R.id.r0, R.id.r1, R.id.r2, R.id.r3, R.id.r4, R.id.r5)
        private val NAMES = listOf(R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5)
        private val COUNTS = listOf(R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5)

        fun update(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, QueueWidget::class.java))
            if (ids.isEmpty()) return
            val store = Store(ctx)
            val hidden = store.hidden
            val rows = store.rows.filter { it.key !in hidden }
            val total = rows.filter { it.error == null }.sumOf { it.pending.coerceAtLeast(0) }
            // One row per site: its total, or "!" when it couldn't load
            val sites = rows.groupBy { it.site }.map { (site, list) ->
                site to if (list.any { it.error != null }) null else list.sumOf { it.pending.coerceAtLeast(0) }
            }.take(ROWS.size)

            val primary = ContextCompat.getColor(ctx, R.color.w_primary)
            val dim = ContextCompat.getColor(ctx, R.color.w_dim)
            val err = ContextCompat.getColor(ctx, R.color.w_error)
            val v = RemoteViews(ctx.packageName, R.layout.widget)
            v.setTextViewText(R.id.count, if (rows.isEmpty()) "–" else "$total")
            v.setTextViewText(R.id.updated, if (store.updated > 0)
                "updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(store.updated)) else "open the app to sign in")
            ROWS.forEachIndexed { i, id ->
                val s = sites.getOrNull(i)
                v.setViewVisibility(id, if (s == null) View.GONE else View.VISIBLE)
                if (s == null) return@forEachIndexed
                val bg = when {
                    sites.size == 1 -> R.drawable.row_single
                    i == 0 -> R.drawable.row_first
                    i == sites.lastIndex -> R.drawable.row_last
                    else -> R.drawable.row_mid
                }
                v.setInt(id, "setBackgroundResource", bg)
                v.setTextViewText(NAMES[i], s.first)
                val n = s.second
                v.setTextViewText(COUNTS[i], n?.toString() ?: "!")
                v.setTextColor(COUNTS[i], when { n == null -> err; n > 0 -> primary; else -> dim })
            }
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(ctx, 0,
                Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(ctx, 1,
                Intent(ctx, QueueWidget::class.java).setAction(REFRESH), PendingIntent.FLAG_IMMUTABLE))
            mgr.updateAppWidget(ids, v)
        }
    }
}
