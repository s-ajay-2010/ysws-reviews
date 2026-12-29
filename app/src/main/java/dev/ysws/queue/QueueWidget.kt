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
data class WidgetItem(val head: Boolean, val name: String, val count: Int?, val first: Boolean = false, val last: Boolean = false, val info: Boolean = false)

/** Caelestia-style home screen widget: header, big total, scrollable list. This one lists every program under its site. */
open class QueueWidget : AppWidgetProvider() {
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

        /** One row per site with its total (the compact widget). */
        fun siteItems(store: Store): List<WidgetItem> {
            val hidden = store.hidden
            val sites = store.rows.filter { it.key !in hidden }.groupBy { it.site }.toList()
            return sites.mapIndexed { i, (site, list) ->
                val n = if (list.any { it.error != null }) null else list.sumOf { it.pending.coerceAtLeast(0) }
                WidgetItem(false, site, n, first = i == 0, last = i == sites.lastIndex)
            }
        }

        /** The single-YSWS widget's list: that program's stages. */
        fun stageItems(store: Store, key: String?): List<WidgetItem> {
            val r = store.rows.firstOrNull { it.key == key } ?: return emptyList()
            if (r.error != null && r.stages.isEmpty()) return listOf(WidgetItem(false, "Couldn't load", null, first = true, last = true))
            return r.stages.mapIndexed { i, s -> WidgetItem(false, s.name, s.count, first = i == 0, last = i == r.stages.lastIndex, info = s.info) }
        }

        fun update(ctx: Context) {
            render(ctx, QueueWidget::class.java, "programs")
            render(ctx, SitesWidget::class.java, "sites")
            render(ctx, SingleWidget::class.java, "single")
        }

        private fun render(ctx: Context, cls: Class<out QueueWidget>, mode: String) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isEmpty()) return
            val store = Store(ctx)
            val hidden = store.hidden
            val all = store.rows.filter { it.key !in hidden }

            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            for (id in ids) {
                val key = if (mode == "single") store.widgetKey(id) else null
                val one = store.rows.firstOrNull { it.key == key }
                val rows = if (mode == "single") listOfNotNull(one) else all
                val total = rows.filter { it.error == null }.sumOf { it.pending.coerceAtLeast(0) }
                val v = RemoteViews(ctx.packageName, R.layout.widget)
                if (mode == "single") {
                    val title = when { one == null -> key?.substringAfter("/") ?: "Pick a YSWS"; one.site == one.program -> one.site; else -> "${one.site} · ${one.program}" }
                    v.setTextViewText(R.id.title, title)
                    v.setTextViewText(R.id.label, "waiting")
                }
                v.setTextViewText(R.id.count, if (rows.isEmpty() || one?.error != null && mode == "single") "–" else "$total")
                v.setTextViewText(R.id.updated, if (store.updated > 0)
                    "updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(store.updated)) else "open the app to sign in")
                val svc = Intent(ctx, WidgetRows::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra("mode", mode).putExtra("key", key)
                svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
                @Suppress("DEPRECATION") v.setRemoteAdapter(R.id.list, svc)
                // Rows are tappable too (they fill in this template) and open the app
                val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                v.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java),
                    mutable or PendingIntent.FLAG_UPDATE_CURRENT))
                v.setOnClickPendingIntent(R.id.root, open)
                v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(ctx, 1,
                    Intent(ctx, cls).setAction(REFRESH), PendingIntent.FLAG_IMMUTABLE))
                mgr.updateAppWidget(id, v)
            }
            @Suppress("DEPRECATION") mgr.notifyAppWidgetViewDataChanged(ids, R.id.list)
        }
    }
}

/** Compact widget: one row per site. */
class SitesWidget : QueueWidget()

/** One chosen YSWS program: its total and each stage. Picked in WidgetConfigActivity. */
class SingleWidget : QueueWidget() {
    override fun onDeleted(ctx: Context, ids: IntArray) { val s = Store(ctx); ids.forEach { s.setWidgetKey(it, null) } }
}

/** Feeds the widgets' scrollable lists. */
class WidgetRows : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = object : RemoteViewsFactory {
        private var items = emptyList<WidgetItem>()
        private val ctx = applicationContext
        override fun onCreate() {}
        private val mode = intent.getStringExtra("mode") ?: "programs"
        private val key = intent.getStringExtra("key")
        override fun onDataSetChanged() {
            items = Store(ctx).let {
                when (mode) { "sites" -> QueueWidget.siteItems(it); "single" -> QueueWidget.stageItems(it, key); else -> QueueWidget.items(it) }
            }
        }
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
                n == null -> R.color.w_error; e.info -> R.color.w_dim; n > 0 -> R.color.w_primary; else -> R.color.w_dim
            }))
            v.setOnClickFillInIntent(R.id.row, Intent())
            return v
        }
    }
}
