package dev.ysws.queue

import android.content.Context
import org.json.JSONArray

/** Cached rows, Terra token and ping settings, in SharedPreferences. */
class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("ysws", Context.MODE_PRIVATE)

    var rows: List<Row>
        get() = runCatching {
            val a = JSONArray(p.getString("rows", "[]"))
            (0 until a.length()).map { Row.fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        set(v) { p.edit().putString("rows", JSONArray().apply { v.forEach { put(it.toJson()) } }.toString()).putLong("updated", System.currentTimeMillis()).apply() }

    val updated get() = p.getLong("updated", 0)

    var terraToken: String?
        get() = p.getString("terra_token", null)
        set(v) { p.edit().putString("terra_token", v).apply() }

    /** Program keys ("Site/Program") that ping when their queue changes. */
    var pings: Set<String>
        get() = p.getStringSet("pings", emptySet())!!.toSet()
        set(v) { p.edit().putStringSet("pings", v).apply() }

    /** "any" = ping on every change, "up" = only when the queue grows. */
    var pingMode: String
        get() = p.getString("ping_mode", "any")!!
        set(v) { p.edit().putString("ping_mode", v).apply() }

    var intervalMin: Int
        get() = p.getInt("interval", 15)
        set(v) { p.edit().putInt("interval", v).apply() }
}
