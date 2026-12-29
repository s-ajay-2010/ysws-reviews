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
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.graphics.Color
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.rounded.CheckCircle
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
        ThemeState.palette = Store(this).palette
        setContent {
            CaelestiaTheme(ThemeState.palette) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { App() }
            }
        }
    }
}

/** The chosen palette, observed by the theme so a change in Settings → Appearance applies at once. */
object ThemeState { var palette by mutableStateOf("caelestia") }

private data class TabDef(val label: String, val icon: ImageVector)
private val TABS = listOf(TabDef("Reviews", Icons.Rounded.RateReview), TabDef("Logins", Icons.Rounded.Key), TabDef("Settings", Icons.Rounded.Settings))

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
                val color by animateColorAsState(if (on) cs.primary else cs.onSurfaceVariant, Tokens.Anim.effect(), label = "tab")
                val w by animateDpAsState(if (on) 56.dp else 0.dp, Tokens.Anim.spatial(), label = "ind")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(Tokens.Rounding.normal)).clickable { onSelect(i) }.padding(top = Tokens.Padding.normal),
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
        GridCells.Adaptive(300.dp),
        contentPadding = PaddingValues(Tokens.Padding.larger, Tokens.Padding.small, Tokens.Padding.larger, Tokens.Spacing.large),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.normal),
        verticalArrangement = Arrangement.spacedBy(Tokens.Spacing.normal),
    ) {
        // Header as on the desktop dashboard: title + "YSWS queues · time", big total, round refresh button
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(Tokens.Padding.small, Tokens.Padding.larger, 0.dp, Tokens.Padding.smaller),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Reviews", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, fontFamily = Rubik, color = cs.onSurface)
                    Text(
                        if (loading) "refreshing…" else "YSWS queues" + if (updated > 0) " · " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(updated)) else "",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val shown by animateIntAsState(total, Tokens.Anim.spatial(), label = "total")
                    Text("$shown", fontSize = 48.sp, lineHeight = 48.sp, fontWeight = FontWeight.Medium, fontFamily = Rubik, color = cs.primary)
                    Text("waiting in total", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Spacer(Modifier.width(Tokens.Spacing.normal))
                val src = remember { MutableInteractionSource() }
                Surface(onClick = refresh, enabled = !loading, shape = CircleShape, color = cs.surfaceContainerHigh,
                    interactionSource = src, modifier = Modifier.size(40.dp).pressScale(src, 0.9f)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = cs.primary)
                        else Icon(Icons.Rounded.Refresh, "Refresh", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        if (rows.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Text(if (loading) "Loading review queues…" else "Add a site in Settings → Sites, then sign in on Logins.",
                color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))
        }
        items(rows, key = { it.key }) { r -> QueueCard(r, Modifier.animateItem(fadeInSpec = Tokens.Anim.effect(), placementSpec = Tokens.Anim.spatial(), fadeOutSpec = Tokens.Anim.effect())) { open(ctx, r.url) } }
    }
}

/** A queue card like the desktop ReviewsTab: accent bubble + site, count on the right, stage chips below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QueueCard(r: Row, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val errored = r.error != null
    val expired = r.error == "not signed in"
    val stale = errored && r.stale
    val failed = errored && !stale
    val clear = r.pending == 0
    // Same accent rule as the shell: error, all clear (tertiary), busy (primary), otherwise secondary
    val target = when { failed -> cs.error; clear -> cs.tertiary; r.pending >= 50 -> cs.primary; else -> cs.secondary }
    val accent by animateColorAsState(target, Tokens.Anim.effect(), label = "accent")
    val src = remember { MutableInteractionSource() }
    Surface(onClick = onOpen, shape = RoundedCornerShape(Tokens.Rounding.extraLarge), color = cs.surfaceContainer,
        interactionSource = src, modifier = modifier.fillMaxWidth().pressScale(src)) {
        Column(Modifier.padding(Tokens.Padding.large + 3.dp), verticalArrangement = Arrangement.spacedBy(Tokens.Spacing.normal)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.normal)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Icon(when { failed && expired -> Icons.Rounded.LockClock; failed -> Icons.Rounded.ErrorOutline
                        clear -> Icons.Rounded.TaskAlt; else -> Icons.Rounded.RateReview }, null, tint = accent, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(r.site, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = accent,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (r.program != r.site) Text(r.program, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val n by animateIntAsState(r.pending.coerceAtLeast(0), Tokens.Anim.spatial(), label = "count")
                Text(if (failed) "!" else "$n", fontSize = 32.sp, lineHeight = 34.sp, fontWeight = FontWeight.Medium, fontFamily = Rubik,
                    color = cs.onSurface, modifier = if (stale) Modifier.alpha(0.4f) else Modifier)
            }
            if (errored) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.small)) {
                    Text(if (expired) "Session expired" else r.error ?: "", style = MaterialTheme.typography.bodySmall,
                        color = if (expired) cs.primary else cs.error, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    PillButton(if (expired) "Sign in" else "Open", Icons.AutoMirrored.Rounded.OpenInNew, onOpen)
                }
            }
            if (r.stages.isNotEmpty() && (r.stages.size > 1 || r.stages.any { it.info })) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.small), verticalArrangement = Arrangement.spacedBy(Tokens.Spacing.small),
                    modifier = if (stale) Modifier.alpha(0.4f) else Modifier) {
                    r.stages.forEach { s -> StageChip(s, accent) }
                }
            }
        }
    }
}

/** Outlined pill like the shell's stage chips; filled with the card's accent when it has work waiting. */
@Composable
fun StageChip(s: Stage, accent: Color) {
    val cs = MaterialTheme.colorScheme
    val active = !s.info && s.count > 0
    Surface(shape = CircleShape, color = if (active) accent.copy(alpha = 0.18f) else Color.Transparent,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.4f))) {
        Row(Modifier.padding(horizontal = Tokens.Padding.normal, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.small)) {
            Text(s.name, style = MaterialTheme.typography.labelMedium, color = if (s.info) cs.outline else cs.onSurfaceVariant, maxLines = 1)
            Text("${s.count}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                color = if (s.info) cs.outline else if (active) accent else cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
fun PillButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = CircleShape, color = cs.primary) {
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
                Icon(Icons.Rounded.Language, null, tint = cs.onSurfaceVariant)
                RowText("No sites yet", "Add their addresses in Settings → Sites", Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
            }
        }
        itemsIndexed(sites, key = { _, s -> s.name }) { i, s ->
            val signedIn = remember(tick) { !CookieManager.getInstance().getCookie(s.loginUrl).isNullOrBlank() }
            GroupRow(first = i == 0, last = i == sites.lastIndex,
                onClick = { ctx.startActivity(Intent(ctx, LoginActivity::class.java).putExtra("url", s.openUrl)) }) {
                Icon(if (signedIn) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.Login, null,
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
                CookieManager.getInstance().removeAllCookies(null); tick++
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
                Icon(Icons.Rounded.Schedule, null, tint = cs.onSurfaceVariant)
                RowText("Default check", "Polling for programs without their own interval", Modifier.weight(1f))
                Stepper(fmt(interval),
                    onMinus = { steps.lastOrNull { it < interval }?.let { interval = it; store.intervalMin = it; RefreshWorker.schedule(ctx) } },
                    onPlus = { steps.firstOrNull { it > interval }?.let { interval = it; store.intervalMin = it; RefreshWorker.schedule(ctx) } })
            }
        }
        item {
            GroupRow(first = false, last = true) {
                Icon(Icons.Rounded.NotificationsActive, null, tint = cs.onSurfaceVariant)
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
        "appearance" -> SubPage("Appearance", { page = null }) { Appearance(store) }
        else -> {
            val cs = MaterialTheme.colorScheme
            val shown = rows.map { it.key }.distinct().count { it !in store.hidden }
            val total = rows.map { it.key }.distinct().size
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item { SectionHeader("Settings", first = true) }
                item {
                    val n = Scrapers.SITES.count { it.configured }
                    GroupRow(first = true, last = false, onClick = { page = "sites" }) {
                        Icon(Icons.Rounded.Language, null, tint = cs.onSurfaceVariant)
                        RowText("Sites", if (n == 0) "Add the review sites you use" else "$n of ${Scrapers.SITES.size} set up", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
                item {
                    GroupRow(first = false, last = false, onClick = { page = "appearance" }) {
                        Icon(Icons.Rounded.Palette, null, tint = cs.onSurfaceVariant)
                        RowText("Appearance", if (ThemeState.palette == "wallpaper") "Wallpaper colours" else "Caelestia", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
                item {
                    GroupRow(first = false, last = false, onClick = { page = "notifications" }) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = cs.onSurfaceVariant)
                        RowText("Notifications", "${store.pings.size} pinged · check intervals", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
                item {
                    GroupRow(first = false, last = false, onClick = { page = "homepage" }) {
                        Icon(Icons.Rounded.Dashboard, null, tint = cs.onSurfaceVariant)
                        RowText("Homepage", if (total == 0) "Choose which YSWS show on Reviews" else "$shown of $total YSWS shown", Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
                item {
                    GroupRow(first = false, last = true, onClick = { page = "updates" }) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = cs.onSurfaceVariant)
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
    val fields = Scrapers.SITES.map { it.name }
    val values = remember { mutableStateMapOf<String, String>().apply { fields.forEach { put(it, store.siteUrl(it) ?: "") } } }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SectionHeader("Site addresses", first = true) }
        items(fields, key = { it }) { f ->
            OutlinedTextField(
                value = values[f] ?: "",
                onValueChange = { values[f] = it; store.setSiteUrl(f, it) },
                label = { Text(f) },
                placeholder = { Text("https://…") },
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

/** Palette choice: the desktop shell's scheme, or Material You from the wallpaper (Android 12+). */
@Composable
fun Appearance(store: Store) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val options = listOf("caelestia" to ("Caelestia" to "The desktop shell's colours"),
        "wallpaper" to ("Wallpaper" to if (Build.VERSION.SDK_INT >= 31) "Material You, from your phone's wallpaper" else "Needs Android 12 or newer"))
    LazyColumn(contentPadding = PaddingValues(Tokens.Padding.larger), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item { SectionHeader("Palette", first = true) }
        itemsIndexed(options) { i, (key, label) ->
            val on = ThemeState.palette == key
            fun choose() { ThemeState.palette = key; store.palette = key; QueueWidget.update(ctx) }
            GroupRow(first = i == 0, last = i == options.lastIndex, onClick = ::choose) {
                RowText(label.first, label.second, Modifier.weight(1f))
                RadioButton(selected = on, onClick = ::choose)
            }
        }
        item {
            Text("Home screen widgets follow this too.", style = MaterialTheme.typography.bodySmall, color = cs.outline,
                modifier = Modifier.padding(Tokens.Padding.larger, Tokens.Padding.normal))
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
