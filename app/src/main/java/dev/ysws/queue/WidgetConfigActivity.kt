package dev.ysws.queue

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Picks the YSWS program a "Reviews · One YSWS" widget shows. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val store = Store(this)
        val rows = store.rows.distinctBy { it.key }
        val current = store.widgetKey(id)

        fun pick(key: String) {
            store.setWidgetKey(id, key)
            QueueWidget.update(this)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        }

        setContent {
            CaelestiaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    LazyColumn(Modifier.systemBarsPadding(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        item { SectionHeader("Show on this widget", first = true) }
                        if (rows.isEmpty()) item {
                            Text("Open YSWS Queue, sign in and refresh first, then add this widget again.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(12.dp))
                        }
                        itemsIndexed(rows, key = { _, r -> r.key }) { i, r ->
                            GroupRow(first = i == 0, last = i == rows.lastIndex, onClick = { pick(r.key) }) {
                                RowText(if (r.site == r.program) r.site else "${r.site} · ${r.program}",
                                    (if (r.key == current) "Current · " else "") +
                                        if (r.error != null && r.stages.isEmpty()) "Couldn't load" else "${r.pending.coerceAtLeast(0)} pending",
                                    Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
