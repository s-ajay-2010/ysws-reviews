package dev.ysws.queue

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onResume() { super.onResume(); App.foreground = true }
    override fun onPause() { super.onPause(); App.foreground = false }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33)
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        RefreshWorker.schedule(this)
        Thread { Updater.autoUpdate(this) }.start()
        setContent {
            CaelestiaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { App() }
            }
        }
    }
}

private data class TabDef(val label: String, val icon: ImageVector)
private val TABS = listOf(TabDef("Reviews", Icons.Outlined.RateReview), TabDef("Logins", Icons.Outlined.Key), TabDef("Settings", Icons.Outlined.Settings))

@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx).also { it.bindScrapers() } }
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf(store.rows) }
    var updated by remember { mutableLongStateOf(store.updated) }
    var loading by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var hidden by remember { mutableStateOf(store.hidden) }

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
        TopTabs(tab) { tab = it }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> Reviews(rows.filter { it.key !in hidden }, updated, loading, ::refresh)
                1 -> Logins(store, onSetUp = { tab = 2 }) { refresh() }
                2 -> Settings(store, rows) { hidden = store.hidden; QueueWidget.update(ctx) }
            }
        }
    }
}

/** Caelestia dashboard tabs: icon over label, a short rounded indicator under the active one, divider below. */
@Composable
fun TopTabs(selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            TABS.forEachIndexed { i, t ->
                val on = i == selected
                val color by animateColorAsState(if (on) cs.primary else cs.onSurface, label = "tab")
                val w by animateDpAsState(if (on) 56.dp else 0.dp, label = "ind")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onSelect(i) }.padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(t.icon, null, tint = color, modifier = Modifier.size(24.dp))
                    Text(t.label, color = color, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                    Box(Modifier.width(w).height(3.dp).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(cs.primary))
                }
            }
        }
        HorizontalDivider(color = cs.outlineVariant)
    }
}

/** Opens the site inside the app, on the same WebView session the scraper uses, so you can sign in there. */
private fun open(ctx: Context, url: String) = ctx.startActivity(Intent(ctx, LoginActivity::class.java).putExtra("url", url))

@Composable
fun Reviews(rows: List<Row>, updated: Long, loading: Boolean, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val total = rows.filter { it.error == null }.sumOf { it.pending.coerceAtLeast(0) }
    LazyVerticalGrid(
        GridCells.Adaptive(160.dp),
        contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(4.dp, 12.dp, 0.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Reviews", fontSize = 34.sp, fontWeight = FontWeight.SemiBold, fontFamily = Rubik, color = cs.onSurface)
                    Text(
                        if (loading) "refreshing…" else if (updated > 0) "updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(updated)) else "",
                        style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$total", fontSize = 56.sp, lineHeight = 56.sp, fontWeight = FontWeight.Medium, fontFamily = Rubik, color = cs.primary)
                    Text("waiting in total", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                IconButton(onClick = refresh, enabled = !loading) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = cs.onSurfaceVariant)
                    else Icon(Icons.Rounded.Refresh, "Refresh", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (rows.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Text("Sign in on the Logins tab to see your queues.", color = cs.outline, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(32.dp))
        }
        items(rows, key = { it.key }) { r -> QueueCard(r) { open(ctx, r.url) } }
    }
}

@Composable
fun QueueCard(r: Row, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val failed = r.error != null
    val expired = r.error == "not signed in"
    Surface(onClick = onOpen, shape = RoundedCornerShape(26.dp), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp)) {
        Box(contentAlignment = Alignment.Center) {
            // Last good numbers stay visible, blurred, behind an error
            if (!failed || r.stale) Column(
                Modifier.fillMaxWidth().padding(16.dp).then(if (failed) Modifier.blur(6.dp).alpha(0.35f) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (r.site == r.program) r.site else r.program, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (r.site != r.program) Text(r.site, style = MaterialTheme.typography.labelMedium, color = cs.outline)
                Text("${r.pending.coerceAtLeast(0)}", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium, fontFamily = Rubik,
                    color = if (r.pending > 0) cs.primary else cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 2.dp))
                if (r.stages.size > 1 || r.stages.any { it.info }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        r.stages.take(3).forEach { s -> StageChip(s) }
                    }
                    if (r.stages.size > 3) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                        r.stages.drop(3).forEach { s -> StageChip(s) }
                    }
                }
            }
            if (failed) Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (expired) Icons.Outlined.LockClock else Icons.Outlined.ErrorOutline, null,
                        tint = if (expired) cs.primary else cs.error, modifier = Modifier.size(20.dp))
                    Text(if (expired) "${r.site} session expired" else "Couldn't load ${r.site}", style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold, color = cs.onSurface, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(12.dp))
                PillButton("Open site", Icons.AutoMirrored.Rounded.OpenInNew, onOpen)
            }
        }
    }
}

@Composable
fun StageChip(s: Stage) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = if (s.info) cs.surfaceContainerHigh else cs.secondaryContainer) {
        Text("${s.name} ${s.count}", style = MaterialTheme.typography.labelSmall, maxLines = 1,
            color = if (s.info) cs.outline else cs.onSecondaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

/** Caelestia's tonal pill: primary container fill, icon + label. */
@Composable
fun PillButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(10.dp), color = cs.primary.copy(alpha = 0.85f)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
            Text(text, color = cs.onPrimary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun Logins(store: Store, onSetUp: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResume { tick++; onBack() }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val sites = Scrapers.SITES.filter { it.configured }
        item { SectionHeader("Accounts", first = true) }
        if (sites.isEmpty()) item {
            GroupRow(first = true, last = true, onClick = onSetUp) {
                Icon(Icons.Outlined.Language, null, tint = cs.onSurfaceVariant)
                RowText("No sites yet", "Add their addresses in Settings → Sites", Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
            }
        }
        itemsIndexed(sites, key = { _, s -> s.name }) { i, s ->
            val signedIn = remember(tick) {
                if (s.name == "Terra") !store.terraToken.isNullOrBlank()
                else !CookieManager.getInstance().getCookie(s.loginUrl).isNullOrBlank()
            }
            GroupRow(first = i == 0, last = i == sites.lastIndex,
                onClick = { ctx.startActivity(Intent(ctx, LoginActivity::class.java).putExtra("url", s.openUrl)) }) {
                Icon(if (signedIn) Icons.Outlined.CheckCircle else Icons.AutoMirrored.Rounded.Login, null,
                    tint = if (signedIn) cs.primary else cs.onSurfaceVariant)
                RowText(s.name, if (signedIn) "Signed in" else "Tap to sign in", Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        item {
            Text("The app reuses these sessions to read your review queues.", style = MaterialTheme.typography.bodySmall,
                color = cs.outline, modifier = Modifier.padding(12.dp, 10.dp))
        }
        item { SectionHeader("Session") }
        item {
            GroupRow(first = true, last = true, onClick = {
                CookieManager.getInstance().removeAllCookies(null); store.terraToken = null; tick++
            }) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = cs.error)
                RowText("Sign out of all", "Clears every site's cookies", Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun Pings(store: Store, rows: List<Row>) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var pings by remember { mutableStateOf(store.pings) }
    var mode by remember { mutableStateOf(store.pingMode) }
    var interval by remember { mutableIntStateOf(store.intervalMin) }
    val known = rows.filter { it.stages.isNotEmpty() }
    val keys = (known.map { it.key } + pings).distinct().sorted()
    var intervals by remember { mutableStateOf(keys.associateWith { store.intervalFor(it) }) }
    val steps = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360)
    fun fmt(m: Int) = if (m < 60) "$m min" else if (m % 60 == 0) "${m / 60} h" else "${m / 60}h ${m % 60}m"
    fun setPing(k: String, on: Boolean) { pings = if (on) pings + k else pings - k; store.pings = pings; RefreshWorker.schedule(ctx) }
    fun step(k: String, up: Boolean) {
        val cur = intervals[k] ?: store.intervalFor(k)
        val next = (if (up) steps.firstOrNull { it > cur } else steps.lastOrNull { it < cur }) ?: return
        store.setIntervalFor(k, next); intervals = intervals + (k to next); RefreshWorker.schedule(ctx)
    }

    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { SectionHeader("General", first = true) }
        item {
            GroupRow(first = true, last = false) {
                Icon(Icons.Outlined.Schedule, null, tint = cs.onSurfaceVariant)
                RowText("Default check", "Polling for programs without their own interval", Modifier.weight(1f))
                Stepper(fmt(interval),
                    onMinus = { steps.lastOrNull { it < interval }?.let { interval = it; store.intervalMin = it; RefreshWorker.schedule(ctx) } },
                    onPlus = { steps.firstOrNull { it > interval }?.let { interval = it; store.intervalMin = it; RefreshWorker.schedule(ctx) } })
            }
        }
        item {
            GroupRow(first = false, last = true) {
                Icon(Icons.Outlined.NotificationsActive, null, tint = cs.onSurfaceVariant)
                RowText("Only when it grows", "Ping only when a queue goes up, not when it drains", Modifier.weight(1f))
                Switch(checked = mode == "up", onCheckedChange = { mode = if (it) "up" else "any"; store.pingMode = mode })
            }
        }
        item { SectionHeader("Reviews (YSWS)") }
        if (keys.isEmpty()) item {
            Text("Sign in and refresh to list your YSWS programs.", style = MaterialTheme.typography.bodySmall, color = cs.outline,
                modifier = Modifier.padding(12.dp))
        }
        // One small group per YSWS, like Caelestia: notify toggle, then (while on) its own poll interval
        itemsIndexed(keys, key = { _, k -> k }) { i, k ->
            val r = known.firstOrNull { it.key == k }
            val (site, prog) = k.split("/", limit = 2).let { p -> p[0] to p.getOrElse(1) { p[0] } }
            val on = k in pings
            Column(Modifier.padding(top = if (i == 0) 0.dp else 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GroupRow(first = true, last = false) {
                    RowText(if (site == prog) site else "$site · $prog",
                        r?.stages?.joinToString(" · ") { "${it.name} ${it.count}" } ?: r?.error, Modifier.weight(1f))
                }
                GroupRow(first = false, last = !on, onClick = { setPing(k, !on) }) {
                    RowText("Notify on new ships", "Notification when its pending count changes", Modifier.weight(1f))
                    Switch(checked = on, onCheckedChange = { setPing(k, it) })
                }
                if (on) GroupRow(first = false, last = true) {
                    RowText("Check every", "Minutes between polls of $site for this program (min 5)", Modifier.weight(1f))
                    Stepper(fmt(intervals[k] ?: store.intervalFor(k)), onMinus = { step(k, false) }, onPlus = { step(k, true) })
                }
            }
        }
    }
}

@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepBtn("−", onMinus)
        Text(value, style = MaterialTheme.typography.labelLarge, color = cs.onSurface, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp))
        StepBtn("+", onPlus)
    }
}

@Composable
private fun StepBtn(t: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(cs.secondaryContainer)
        .clickable(remember { MutableInteractionSource() }, LocalIndication.current, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(t, color = cs.onSecondaryContainer, fontSize = 18.sp)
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


/** Settings: a list of options, each opening its own page (Caelestia's nexus-style sub pages). */
@Composable
fun Settings(store: Store, rows: List<Row>, onHiddenChanged: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = page != null) { page = null }
    when (page) {
        "notifications" -> SubPage("Notifications", { page = null }) { Pings(store, rows) }
        "homepage" -> SubPage("Homepage", { page = null }) { Homepage(store, rows, onHiddenChanged) }
        "updates" -> SubPage("Updates", { page = null }) { Updates(store) }
        "sites" -> SubPage("Sites", { page = null }) { Sites(store) }
        else -> {
            val cs = MaterialTheme.colorScheme
            val shown = rows.map { it.key }.distinct().count { it !in store.hidden }
            val total = rows.map { it.key }.distinct().size
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item { SectionHeader("Settings", first = true) }
                item {
                    val n = Scrapers.SITES.count { it.configured }
                    GroupRow(first = true, last = false, onClick = { page = "sites" }) {
                        Icon(Icons.Outlined.Language, null, tint = cs.onSurfaceVariant)
                        RowText("Sites", if (n == 0) "Add the review sites you use" else "$n of ${Scrapers.SITES.size} set up", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
                item {
                    GroupRow(first = false, last = false, onClick = { page = "notifications" }) {
                        Icon(Icons.Outlined.NotificationsActive, null, tint = cs.onSurfaceVariant)
                        RowText("Notifications", "${store.pings.size} pinged · check intervals", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
                item {
                    GroupRow(first = false, last = false, onClick = { page = "homepage" }) {
                        Icon(Icons.Outlined.Dashboard, null, tint = cs.onSurfaceVariant)
                        RowText("Homepage", if (total == 0) "Choose which YSWS show on Reviews" else "$shown of $total YSWS shown", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
                item {
                    GroupRow(first = false, last = true, onClick = { page = "updates" }) {
                        Icon(Icons.Outlined.SystemUpdate, null, tint = cs.onSurfaceVariant)
                        RowText("Updates", "Version ${Updater.currentName(LocalContext.current)} · auto-update ${if (store.autoUpdate) "on" else "off"}", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp, 8.dp, 12.dp, 0.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = cs.onSurface) }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, color = cs.onSurface)
        }
        Box(Modifier.weight(1f)) { content() }
    }
}

/** Which YSWS programs appear on the Reviews homepage and the widget. */
@Composable
fun Homepage(store: Store, rows: List<Row>, onChanged: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var hidden by remember { mutableStateOf(store.hidden) }
    val bySite = rows.distinctBy { it.key }.groupBy { it.site }
    fun set(k: String, show: Boolean) { hidden = if (show) hidden - k else hidden + k; store.hidden = hidden; onChanged() }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (bySite.isEmpty()) item {
            Text("Sign in and refresh to list your YSWS programs.", style = MaterialTheme.typography.bodySmall, color = cs.outline,
                modifier = Modifier.padding(12.dp))
        }
        bySite.entries.forEachIndexed { si, (site, list) ->
            item(key = "h$site") { SectionHeader(site, first = si == 0) }
            itemsIndexed(list, key = { _, r -> r.key }) { i, r ->
                val on = r.key !in hidden
                GroupRow(first = i == 0, last = i == list.lastIndex, onClick = { set(r.key, !on) }) {
                    RowText(if (r.site == r.program) r.site else r.program,
                        if (r.error != null && r.stages.isEmpty()) "Couldn't load" else "${r.pending.coerceAtLeast(0)} pending", Modifier.weight(1f))
                    Switch(checked = on, onCheckedChange = { set(r.key, it) })
                }
            }
        }
        item {
            Text("Hidden YSWS are still checked and can still notify you.", style = MaterialTheme.typography.bodySmall,
                color = cs.outline, modifier = Modifier.padding(12.dp, 10.dp))
        }
    }
}


/** Where each review site lives. Nothing is built in: the user types each address (kept only on this device). */
@Composable
fun Sites(store: Store) {
    val cs = MaterialTheme.colorScheme
    val fields = Scrapers.SITES.flatMap { listOfNotNull(it.name, it.extra) }
    val values = remember { mutableStateMapOf<String, String>().apply { fields.forEach { put(it, store.siteUrl(it) ?: "") } } }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SectionHeader("Site addresses", first = true) }
        items(fields, key = { it }) { f ->
            OutlinedTextField(
                value = values[f] ?: "",
                onValueChange = { values[f] = it; store.setSiteUrl(f, it) },
                label = { Text(f) },
                placeholder = { Text(if (f == Scrapers.TERRA_API) "API base URL" else "https://…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Text("Leave a site blank to skip it. Addresses stay on this device. After adding one, sign in to it from Logins.",
                style = MaterialTheme.typography.bodySmall, color = cs.outline, modifier = Modifier.padding(12.dp, 10.dp))
        }
    }
}

/** Self-update settings: current version, auto-update switch, check now. */
@Composable
fun Updates(store: Store) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(store.autoUpdate) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun checkNow() {
        if (busy) return
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            status = "Allow \"Install unknown apps\" for YSWS Queue, then check again"
            ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
            return
        }
        busy = true; status = "Checking…"
        scope.launch {
            status = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val r = Updater.check(ctx) ?: return@runCatching "You're on the latest version"
                    Updater.install(ctx, r); "Installing ${r.tag}…"
                }.getOrElse { "Couldn't check: ${it.message}" }
            }
            busy = false
        }
    }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { SectionHeader("App", first = true) }
        item {
            GroupRow(first = true, last = false) {
                RowText("Version", Updater.currentName(ctx), Modifier.weight(1f))
            }
        }
        item {
            GroupRow(first = false, last = false, onClick = { auto = !auto; store.autoUpdate = auto }) {
                RowText("Update automatically", "Checks GitHub releases every few hours and installs new versions", Modifier.weight(1f))
                Switch(checked = auto, onCheckedChange = { auto = it; store.autoUpdate = it })
            }
        }
        item {
            GroupRow(first = false, last = true, onClick = ::checkNow) {
                RowText("Check for updates", status, Modifier.weight(1f))
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        }
        item {
            Text("The first update asks you to confirm. After that, Android 12+ installs updates without asking.",
                style = MaterialTheme.typography.bodySmall, color = cs.outline, modifier = Modifier.padding(12.dp, 10.dp))
        }
    }
}
