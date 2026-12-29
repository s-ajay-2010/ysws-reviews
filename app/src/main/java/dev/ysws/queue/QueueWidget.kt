package dev.ysws.queue

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.text.DateFormat
import java.util.Date

/** A widget list entry: a site heading, or one program in that site's group. */
data class WidgetItem(val head: Boolean, val name: String, val count: Int?, val first: Boolean = false, val last: Boolean = false)

/** Caelestia-style home screen widget: header, big total, scrollable grouped per-site rows. */
class QueueWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx)

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == REFRESH) WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<RefreshWorker>().build())
    }

    companion object {
        private const val REFRESH = "dev.ysws.queue.WIDGET_REFRESH"

        /** Shown programs grouped by site; a site with one same-named program is a single row with no heading. */
        fun items(store: Store): List<WidgetItem> {
            val hidden = store.hidden
            return store.rows.filter { it.key !in hidden }.groupBy { it.site }.flatMap { (site, list) ->
                fun n(r: Row) = if (r.error != null) null else r.pending.coerceAtLeast(0)
                if (list.size == 1 && list[0].program == site) listOf(WidgetItem(false, site, n(list[0]), first = true, last = true))
                else {
                    val total = if (list.any { it.error != null }) null else list.sumOf { it.pending.coerceAtLeast(0) }
                    listOf(WidgetItem(true, site, total)) + list.mapIndexed { i, r ->
                        WidgetItem(false, r.program, n(r), first = i == 0, last = i == list.lastIndex)
                    }
                }
            }
        }

        fun update(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, QueueWidget::class.java))
            if (ids.isEmpty()) return
            val store = Store(ctx)
            val hidden = store.hidden
            val rows = store.rows.filter { it.key !in hidden }
            val total = rows.filter { it.error == null }.sumOf { it.pending.coerceAtLeast(0) }

            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            for (id in ids) {
                val v = RemoteViews(ctx.packageName, R.layout.widget)
                v.setTextViewText(R.id.count, if (rows.isEmpty()) "–" else "$total")
                v.setTextViewText(R.id.updated, if (store.updated > 0)
                    "updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(store.updated)) else "open the app to sign in")
                val svc = Intent(ctx, WidgetRows::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
                @Suppress("DEPRECATION") v.setRemoteAdapter(R.id.list, svc)
                // Rows are tappable too (they fill in this template) and open the app
                val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                v.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java),
                    mutable or PendingIntent.FLAG_UPDATE_CURRENT))
                v.setOnClickPendingIntent(R.id.root, open)
                v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(ctx, 1,
                    Intent(ctx, QueueWidget::class.java).setAction(REFRESH), PendingIntent.FLAG_IMMUTABLE))
                mgr.updateAppWidget(id, v)
            }
            @Suppress("DEPRECATION") mgr.notifyAppWidgetViewDataChanged(ids, R.id.list)
        }
    }
}

/** Feeds the widget's scrollable site list. */
class WidgetRows : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = object : RemoteViewsFactory {
        private var items = emptyList<WidgetItem>()
        private val ctx = applicationContext
        override fun onCreate() {}
        override fun onDataSetChanged() { items = QueueWidget.items(Store(ctx)) }
        override fun onDestroy() {}
        override fun getCount() = items.size
        override fun getViewTypeCount() = 2
        override fun getItemId(i: Int) = i.toLong()
        override fun hasStableIds() = false
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewAt(i: Int): RemoteViews {
            val e = items[i]
            val n = e.count
            if (e.head) {
                val v = RemoteViews(ctx.packageName, R.layout.widget_head)
                v.setTextViewText(R.id.name, e.name)
                v.setTextViewText(R.id.num, n?.toString() ?: "!")
                v.setOnClickFillInIntent(R.id.row, Intent())
                return v
            }
            val v = RemoteViews(ctx.packageName, R.layout.widget_row)
            v.setInt(R.id.row, "setBackgroundResource", when {
                e.first && e.last -> R.drawable.row_single
                e.first -> R.drawable.row_first
                e.last -> R.drawable.row_last
                else -> R.drawable.row_mid
            })
            v.setTextViewText(R.id.name, e.name)
            v.setTextViewText(R.id.num, n?.toString() ?: "!")
            v.setTextColor(R.id.num, ContextCompat.getColor(ctx, when {
                n == null -> R.color.w_error; n > 0 -> R.color.w_primary; else -> R.color.w_dim
            }))
            v.setOnClickFillInIntent(R.id.row, Intent())
            return v
        }
    }
}
