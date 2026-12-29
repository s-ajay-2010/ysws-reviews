package dev.ysws.queue

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.text.DateFormat
import java.util.Date

/** Home screen widget: total pending, per-site breakdown, tap to open, ↻ to refresh. */
class QueueWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx)

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == REFRESH) {
            WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<RefreshWorker>().build())
        }
    }

    companion object {
        private const val REFRESH = "dev.ysws.queue.WIDGET_REFRESH"

        fun update(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, QueueWidget::class.java))
            if (ids.isEmpty()) return
            val store = Store(ctx)
            val rows = store.rows
            val ok = rows.filter { it.pending >= 0 && !it.stale }
            val total = ok.sumOf { it.pending }
            val failed = rows.filter { it.pending < 0 || it.stale }.map { it.site }.distinct()
            val sites = rows.groupBy { it.site }.map { (site, list) ->
                if (site in failed) "$site  —" else "$site  ${list.sumOf { it.pending }}"
            }.joinToString("\n")

            val v = RemoteViews(ctx.packageName, R.layout.widget)
            v.setTextViewText(R.id.count, if (rows.isEmpty()) "–" else "$total")
            v.setTextViewText(R.id.label, if (total == 1) "pending review" else "pending reviews")
            v.setTextViewText(R.id.sites, sites)
            v.setViewVisibility(R.id.sites, if (sites.isEmpty()) View.GONE else View.VISIBLE)
            v.setTextViewText(R.id.updated, if (store.updated > 0)
                "Updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(store.updated)) else "Open the app to sign in")
            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(ctx, 0,
                Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(ctx, 1,
                Intent(ctx, QueueWidget::class.java).setAction(REFRESH), PendingIntent.FLAG_IMMUTABLE))
            mgr.updateAppWidget(ids, v)
        }
    }
}
