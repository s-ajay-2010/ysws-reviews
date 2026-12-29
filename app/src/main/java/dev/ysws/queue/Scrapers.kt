package dev.ysws.queue

import android.text.Html
import android.webkit.CookieManager
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Stage(val name: String, val count: Int, val info: Boolean = false)

data class Row(
    val site: String,
    val program: String,
    val url: String,
    val stages: List<Stage>,
    val error: String? = null,
    val stale: Boolean = false,
) {
    val key get() = "$site/$program"
    val pending get() = if (stages.isEmpty() && error != null) -1 else stages.filter { !it.info }.sumOf { it.count }

    fun toJson(): JSONObject = JSONObject().apply {
        put("site", site); put("program", program); put("url", url)
        put("error", error); put("stale", stale)
        put("stages", JSONArray().apply {
            stages.forEach { put(JSONObject().put("name", it.name).put("count", it.count).put("info", it.info)) }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): Row {
            val st = o.optJSONArray("stages") ?: JSONArray()
            return Row(
                o.getString("site"), o.getString("program"), o.getString("url"),
                (0 until st.length()).map { st.getJSONObject(it).let { s -> Stage(s.getString("name"), s.getInt("count"), s.optBoolean("info")) } },
                if (o.isNull("error")) null else o.optString("error"), o.optBoolean("stale"),
            )
        }
    }
}

/**
 * A review site. Its address isn't built in: the user enters it in Settings → Sites (see [Scrapers.urls]).
 * [openPath] is the queue page under that address.
 */
class Site(val name: String, val openPath: String, val fn: (String) -> List<Row>) {
    val base: String? get() = Scrapers.urls(name)
    val configured get() = base != null
    val loginUrl get() = base ?: ""
    val openUrl get() = base?.let { it + openPath } ?: ""
}

/** Port of the ysws-reviews scraper: every request rides on the cookies from the in-app login WebView. */
object Scrapers {
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131 Mobile Safari/537.36"
    /** Site name → the base URL the user entered, without a trailing slash. */
    var urls: (String) -> String? = { null }

    val SITES = listOf(
        Site("Ari", "/programs", fn = ::ari),
    )

    private val S = setOf(RegexOption.DOT_MATCHES_ALL)

    private fun http(url: String, headers: Map<String, String>): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 20000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", UA)
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        val code = c.responseCode
        val body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        return code to body
    }

    fun get(url: String): String {
        val cookie = CookieManager.getInstance().getCookie(url) ?: ""
        val (code, body) = http(url, mapOf("Cookie" to cookie))
        if (code in 300..399) throw RuntimeException("not signed in")
        if (code >= 400) throw RuntimeException("HTTP $code")
        return body
    }

    private fun clean(p: String) = p.replace(Regex("<script.*?</script>|<style.*?</style>|<svg.*?</svg>", S), "")
    private fun unesc(s: String) = Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString()
    private fun text(s: String) = unesc(s.replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim()
    private fun row(site: String, program: String, url: String, stages: List<Stage>) = Row(site, program, url, stages)
    private fun num(r: Regex, t: String) = r.find(t)?.groupValues?.get(1)?.toInt() ?: 0

    fun ari(base: String): List<Row> {
        val t = clean(get("$base/programs"))
        return Regex("""class="name[^"]*" href="\.?(/p/[^"]+)">([^<]+)</a>(.*?)</p>""", S).findAll(t).map { m ->
            val n = num(Regex("""(\d+) waiting to review"""), text(m.groupValues[3]))
            row("Ari", unesc(m.groupValues[2]), base + m.groupValues[1], listOf(Stage("Needs review", n)))
        }.toList()
    }

    /** Runs one site; on failure keeps the last good numbers marked stale, like the desktop script. */
    fun run(site: Site, previous: List<Row>): List<Row> = try {
        site.fn(site.base ?: throw RuntimeException("no URL set"))
    } catch (e: Exception) {
        val err = e.message ?: e.javaClass.simpleName
        val old = previous.filter { it.site == site.name && it.stages.isNotEmpty() }
        if (old.isNotEmpty()) old.map { it.copy(error = err, stale = true) }
        else listOf(Row(site.name, site.name, site.openUrl, emptyList(), err))
    }
}
