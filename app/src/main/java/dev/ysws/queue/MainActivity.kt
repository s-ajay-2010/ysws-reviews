package dev.ysws.queue

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33)
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        RefreshWorker.schedule(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFEC3750))) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf(store.rows) }
    var updated by remember { mutableLongStateOf(store.updated) }
    var loading by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    fun refresh() {
        if (loading) return
        loading = true
        scope.launch {
            rows = RefreshWorker.refresh(ctx, notify = false)
            updated = store.updated
            loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Reviews", "Logins", "Pings").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> Queue(rows, updated, loading, ::refresh)
            1 -> Logins(store) { refresh() }
            2 -> Pings(store, rows)
        }
    }
}

private fun open(ctx: android.content.Context, url: String) =
    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

@Composable
fun Queue(rows: List<Row>, updated: Long, loading: Boolean, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val total = rows.filter { it.error == null }.sumOf { it.pending.coerceAtLeast(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$total pending", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (updated > 0) Text("Updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(updated)),
                    style = MaterialTheme.typography.bodySmall)
            }
            if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            else TextButton(onClick = refresh) { Text("Refresh") }
        }
        LazyColumn(contentPadding = PaddingValues(12.dp, 0.dp, 12.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.groupBy { it.site }.forEach { (site, list) ->
                item(key = "h$site") { Text(site, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(4.dp, 8.dp, 0.dp, 0.dp)) }
                items(list, key = { it.key }) { r -> Card(r) { open(ctx, r.url) } }
            }
        }
    }
}

@Composable
fun Card(r: Row, onOpen: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        if (r.error != null && r.stages.isEmpty()) {
            // Couldn't load: heading and Open site only
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${r.program} · Couldn't load", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onOpen) { Text("Open site") }
            }
            return@ElevatedCard
        }
        Box {
            Column(Modifier.padding(16.dp).then(if (r.stale) Modifier.blur(4.dp).alpha(0.5f) else Modifier)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.program, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${r.pending}", fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        color = if (r.pending > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
                if (r.stages.size > 1 || r.stages.any { it.info }) {
                    Spacer(Modifier.height(6.dp))
                    r.stages.forEach { s ->
                        Row {
                            Text(s.name, Modifier.weight(1f).alpha(if (s.info) 0.6f else 1f), style = MaterialTheme.typography.bodySmall)
                            Text("${s.count}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.alpha(if (s.info) 0.6f else 1f))
                        }
                    }
                }
            }
            if (r.stale) Row(Modifier.matchParentSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${r.program} · Couldn't load", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onOpen) { Text("Open site") }
            }
        }
    }
}

@Composable
fun Logins(store: Store, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResume { tick++; onBack() }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Sign in to each site once. The app reuses these logins to read your review queues.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(4.dp)) }
        items(Scrapers.SITES, key = { it.name }) { s ->
            val signedIn = remember(tick) {
                if (s.name == "Terra") !store.terraToken.isNullOrBlank()
                else !CookieManager.getInstance().getCookie(s.loginUrl).isNullOrBlank()
            }
            ElevatedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.SemiBold)
                        Text(if (signedIn) "Has a session" else "Not signed in", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = { ctx.startActivity(Intent(ctx, LoginActivity::class.java).putExtra("url", s.openUrl)) }) {
                        Text(if (signedIn) "Open" else "Sign in")
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = {
                CookieManager.getInstance().removeAllCookies(null); store.terraToken = null; tick++
            }, Modifier.fillMaxWidth()) { Text("Sign out of all") }
        }
    }
}

@Composable
fun Pings(store: Store, rows: List<Row>) {
    val ctx = LocalContext.current
    var pings by remember { mutableStateOf(store.pings) }
    var mode by remember { mutableStateOf(store.pingMode) }
    var interval by remember { mutableIntStateOf(store.intervalMin) }
    val keys = (rows.filter { it.stages.isNotEmpty() }.map { it.key } + pings).distinct().sorted()
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            Text("Check every", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60, 180).forEach { m ->
                    FilterChip(selected = interval == m, onClick = {
                        interval = m; store.intervalMin = m; RefreshWorker.schedule(ctx)
                    }, label = { Text(if (m < 60) "${m}m" else "${m / 60}h") })
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Ping when", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "any", onClick = { mode = "any"; store.pingMode = "any" }, label = { Text("Queue changes") })
                FilterChip(selected = mode == "up", onClick = { mode = "up"; store.pingMode = "up" }, label = { Text("Queue grows") })
            }
            Spacer(Modifier.height(12.dp))
            Text("Ping for", style = MaterialTheme.typography.titleSmall)
            if (keys.isEmpty()) Text("Sign in and refresh to list your YSWS programs.", style = MaterialTheme.typography.bodySmall)
        }
        items(keys, key = { it }) { k ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(k.split("/", limit = 2).let { (s, p) -> if (s == p) s else "$s · $p" }, Modifier.weight(1f))
                Switch(checked = k in pings, onCheckedChange = {
                    pings = if (it) pings + k else pings - k; store.pings = pings
                })
            }
        }
    }
}

@Composable
fun LifecycleResume(onResume: () -> Unit) {
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val cb by rememberUpdatedState(onResume)
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) cb() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
}
