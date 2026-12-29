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
 * [openPath] is the queue page under that address; [extra] names another endpoint the site needs (also user-entered).
 */
class Site(val name: String, val openPath: String, val extra: String? = null, val fn: (String) -> List<Row>) {
    val base: String? get() = Scrapers.urls(name)
    val configured get() = base != null && (extra == null || Scrapers.urls(extra) != null)
    val loginUrl get() = base ?: ""
    val openUrl get() = base?.let { it + openPath } ?: ""
}

/** Port of the ysws-reviews scraper: every request rides on the cookies from the in-app login WebView. */
object Scrapers {
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131 Mobile Safari/537.36"
    var terraToken: () -> String? = { null }
    /** Site name (or extra endpoint name) → the base URL the user entered, without a trailing slash. */
    var urls: (String) -> String? = { null }

    const val TERRA_API = "Terra API"

    val SITES = listOf(
        Site("Ari", "/programs", fn = ::ari),
        Site("URI", "/programs", fn = ::uri),
        Site("Thesis", "/", fn = ::thesis),
        Site("cont.d", "/review", fn = ::contd),
        Site("Terra", "/admin", extra = TERRA_API, fn = ::terra),
        Site("Shipmas", "/admin/reviews", fn = ::shipmas),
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

    fun uri(base: String): List<Row> {
        val t = clean(get("$base/programs"))
        val heads = Regex("""text-\[17\.5px\][^"]*">([^<]+)</div>""").findAll(t).toList()
        return heads.mapIndexed { i, h ->
            val end = if (i + 1 < heads.size) heads[i + 1].range.first else t.length
            val chunk = t.substring(h.range.last + 1, end)
            val stages = Regex("""text-\[15px\] font-bold[^"]*">([^<]+)</div>.*?(\d+) waiting to review""", S).findAll(chunk)
                .map { Stage(unesc(it.groupValues[1]), it.groupValues[2].toInt()) }.toList()
            row("URI", unesc(h.groupValues[1]), "$base/programs", stages.ifEmpty { listOf(Stage("Waiting", 0)) })
        }
    }

    fun thesis(base: String): List<Row> {
        val home = get("$base/")
        var progs: List<Pair<String, String?>> = Regex("""href="/p/([^"/]+)">([^<]+)</a><span""").findAll(home)
            .map { it.groupValues[1] to it.groupValues[2] }.toList()
        if (progs.isEmpty()) {
            Regex("""url=/p/([^/"]+)""").find(home)?.let { progs = listOf(it.groupValues[1] to null) }
        }
        val out = progs.map { (slug, n) ->
            val page = text(clean(get("$base/p/$slug/t1")))
            val name = n ?: Regex("""Thesis \| Thesis \| ([^|]+?) \|""").find(page.replace(" · ", " | "))
                ?.groupValues?.get(1)?.trim() ?: slug.replaceFirstChar { it.uppercase() }
            val stages = mutableListOf<Stage>(); val seen = mutableSetOf<String>()
            for (m in Regex("""\b(T\d) ([A-Z][a-z]+)(?: (\d+))?(?= T\d |$| [A-Z])""").findAll(page)) {
                val tier = m.groupValues[1]
                if (!seen.add(tier)) break
                stages += Stage("$tier ${m.groupValues[2]}", m.groupValues[3].toIntOrNull() ?: 0)
            }
            if (stages.isEmpty()) stages += Stage("Waiting", num(Regex("""Reviews\s+(\d+)"""), page))
            row("Thesis", unesc(name), "$base/p/$slug/t1", stages)
        }
        if (out.isEmpty()) throw RuntimeException("no programs found")
        return out
    }

    fun contd(base: String): List<Row> {
        val main = clean(get("$base/review"))
        val ships = text(clean(get("$base/review/ships")))
        val pool = text(clean(get("$base/review/pool")))
        val stages = mutableListOf(
            Stage("1st pass", num(Regex("""1st pass\s+(\d+)"""), ships)),
            Stage("Pool", num(Regex("""Pending\s+(\d+)"""), pool)),
        )
        Regex("""(\d+)(?:<!-- -->)?\s*waiting on builders""").find(main)?.let {
            stages += Stage("With builders", it.groupValues[1].toInt(), info = true)
        }
        return listOf(row("cont.d", "cont.d", "$base/review", stages))
    }

    fun terra(base: String): List<Row> {
        val api = urls(TERRA_API) ?: throw RuntimeException("no API URL set")
        val tok = terraToken()?.takeIf { it.isNotBlank() } ?: throw RuntimeException("not signed in")
        val (code, body) = http("$api/review/queue", mapOf("Authorization" to "Bearer $tok"))
        if (code == 401 || code == 403) throw RuntimeException("not signed in")
        if (code >= 300) throw RuntimeException("HTTP $code")
        val arr = JSONObject(body).optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { arr.getJSONObject(it) }
        fun tier(o: JSONObject) = o.opt("triageTier")?.takeIf { it != JSONObject.NULL && it.toString().isNotEmpty() && it != false }
        val tiers = sortedMapOf<String, Int>()
        items.forEach { i -> tier(i)?.let { t -> val n = if (t.toString().all(Char::isDigit)) "T$t" else t.toString(); tiers[n] = (tiers[n] ?: 0) + 1 } }
        val stages = mutableListOf<Stage>()
        if (tiers.isNotEmpty()) {
            tiers.forEach { (k, v) -> stages += Stage(k, v) }
            val untriaged = items.count { tier(it) == null }
            if (untriaged > 0) stages += Stage("Untriaged", untriaged)
        } else {
            stages += Stage("New ships", items.count { !it.optBoolean("isUpdate") })
            stages += Stage("Updates", items.count { it.optBoolean("isUpdate") })
        }
        val claimed = items.count { !it.isNull("claimedBy") && it.has("claimedBy") && it.opt("claimedBy").toString().isNotEmpty() }
        if (claimed > 0) stages += Stage("Claimed", claimed, info = true)
        return listOf(row("Terra", "Terra", "$base/admin", stages))
    }

    fun shipmas(base: String): List<Row> {
        val url = "$base/admin/reviews"
        val t = text(clean(get(url)))
        val stages = mutableListOf(Stage("Waiting", num(Regex("""Copy tracker post (\d+) waiting"""), t)))
        val grant = num(Regex("""(\d+) approved, to grant"""), t)
        if (grant > 0) stages += Stage("To grant", grant, info = true)
        return listOf(row("Shipmas", "Shipmas", url, stages))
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
