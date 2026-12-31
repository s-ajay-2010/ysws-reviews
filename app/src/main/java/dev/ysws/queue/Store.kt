package dev.ysws.queue

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Cached rows, site URLs and ping settings, in SharedPreferences. */
class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("ysws", Context.MODE_PRIVATE)

    var rows: List<Row>
        get() = runCatching {
            val a = JSONArray(p.getString("rows", "[]"))
            (0 until a.length()).map { Row.fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        set(v) { p.edit().putString("rows", JSONArray().apply { v.forEach { put(it.toJson()) } }.toString()).putLong("updated", System.currentTimeMillis()).apply() }

    val updated get() = p.getLong("updated", 0)

    /** Program keys ("Site/Program") that ping when their queue changes. */
    var pings: Set<String>
        get() = p.getStringSet("pings", null)?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("pings", v).apply() }

    /** Program keys hidden from the Reviews homepage (and widget). */
    var hidden: Set<String>
        get() = p.getStringSet("hidden", null)?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("hidden", v).apply() }

    /** "any" = ping on every change, "up" = only when the queue grows. */
    var pingMode: String
        get() = (p.getString("ping_mode", "any") ?: "any")
        set(v) { p.edit().putString("ping_mode", v).apply() }

    var intervalMin: Int
        get() = p.getInt("interval", 15)
        set(v) { p.edit().putInt("interval", v).apply() }

    /** Per-program "Check every" minutes (Caelestia's per-YSWS poll interval); unset = intervalMin. */
    fun intervalFor(key: String): Int = map("intervals").optInt(key, intervalMin)
    fun setIntervalFor(key: String, min: Int) = putMap("intervals", map("intervals").put(key, min))

    /** When each site was last fetched in the background. */
    fun lastCheck(site: String): Long = map("last_check").optLong(site, 0)
    fun setLastCheck(site: String, t: Long) = putMap("last_check", map("last_check").put(site, t))

    private fun map(k: String) = runCatching { JSONObject(p.getString(k, "{}")!!) }.getOrDefault(JSONObject())
    private fun putMap(k: String, o: JSONObject) { p.edit().putString(k, o.toString()).apply() }

    /** How often the background job must wake: the shortest interval any program asks for. */
    fun wakeMinutes(): Int = (pings.map { intervalFor(it) } + intervalMin).min()

    /** Which program a single-YSWS widget shows. */
    fun widgetKey(id: Int): String? = map("widget_keys").optString("$id").ifEmpty { null }
    fun setWidgetKey(id: Int, key: String?) = putMap("widget_keys", map("widget_keys").apply { if (key == null) remove("$id") else put("$id", key) })

    /** Base URL the user entered for a site; none are built in. */
    fun siteUrl(name: String): String? = map("site_urls").optString(name).ifEmpty { null }
    fun setSiteUrl(name: String, url: String?) {
        val v = normalizeUrl(url)
        putMap("site_urls", map("site_urls").apply { if (v == null) remove(name) else put(name, v) })
    }

    /** "caelestia" = the desktop shell's scheme, "wallpaper" = Material You from the phone's wallpaper. */
    var palette: String
        get() = (p.getString("palette", "caelestia") ?: "caelestia")
        set(v) { p.edit().putString("palette", v).apply() }

    var autoUpdate: Boolean
        get() = p.getBoolean("auto_update", true)
        set(v) { p.edit().putBoolean("auto_update", v).apply() }

    var lastUpdateCheck: Long
        get() = p.getLong("last_update_check", 0)
        set(v) { p.edit().putLong("last_update_check", v).apply() }

    /** Point the scrapers at this store's site URLs. */
    fun bindScrapers() {
        Scrapers.urls = { siteUrl(it) }
    }
}

/** "example.com/" → "https://example.com"; blank → null. */
fun normalizeUrl(url: String?): String? {
    val t = url?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return null
    return if (Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(t)) t else "https://$t"
}
