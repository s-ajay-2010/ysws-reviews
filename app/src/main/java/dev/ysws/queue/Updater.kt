package dev.ysws.queue

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Self-update from the repo's GitHub releases: check, download, hand to PackageInstaller. */
object Updater {
    private const val API = "https://api.github.com/repos/s-ajay-2010/ysws-reviews/releases/latest"
    private const val CHANNEL = "updates"

    data class Release(val tag: String, val apkUrl: String)

    fun currentCode(ctx: Context): Long {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        @Suppress("DEPRECATION") return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    }

    fun currentName(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0)?.versionName }.getOrNull() ?: "?"

    /** "v1.1.0" → [1, 1, 0]. */
    private fun parts(v: String) = v.trim().removePrefix("v").split('.').map { p -> p.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

    /** True if version [a] is newer than [b], comparing major.minor.patch. */
    fun newer(a: String, b: String): Boolean {
        val x = parts(a); val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    /** Latest release, if its tag (vMAJOR.MINOR.PATCH) is a newer version than what's installed. */
    fun check(ctx: Context): Release? {
        val c = URL(API).openConnection() as HttpURLConnection
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.connectTimeout = 20000; c.readTimeout = 20000
        if (c.responseCode != 200) throw RuntimeException("GitHub HTTP ${c.responseCode}")
        val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        val tag = o.getString("tag_name")
        val assets = o.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
        return if (newer(tag, currentName(ctx))) Release(tag, apk.getString("browser_download_url")) else null
    }

    /** Downloads the APK and starts the install. On Android 12+, once this app installed itself, updates go through silently. */
    fun install(ctx: Context, r: Release) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(ctx.packageName)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            val c = URL(r.apkUrl).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true
            c.connectTimeout = 20000; c.readTimeout = 60000
            c.inputStream.use { input -> s.openWrite("app.apk", 0, -1).use { out -> input.copyTo(out); s.fsync(out) } }
            val cb = PendingIntent.getBroadcast(ctx, 7, Intent(ctx, UpdateReceiver::class.java).putExtra("tag", r.tag),
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0))
            s.commit(cb.intentSender)
        }
    }

    /** Background path: check, and if there's an update install it (or ask, via notification). */
    fun autoUpdate(ctx: Context) {
        val store = Store(ctx)
        if (!store.autoUpdate || System.currentTimeMillis() - store.lastUpdateCheck < 3 * 3600_000L) return
        store.lastUpdateCheck = System.currentTimeMillis()
        runCatching { check(ctx)?.let { install(ctx, it) } }
    }

    fun notifyConfirm(ctx: Context, confirm: Intent, tag: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
        val pi = PendingIntent.getActivity(ctx, 8, confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("YSWS Queue $tag is ready").setContentText("Tap to install the update")
            .setContentIntent(pi).setAutoCancel(true).build()
        NotificationManagerCompat.from(ctx).notify(9001, n)
    }
}

/** PackageInstaller result: when Android wants a confirmation, show it (or a notification if we're in the background). */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                val tag = intent.getStringExtra("tag") ?: ""
                if (App.foreground) ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                else Updater.notifyConfirm(ctx, confirm, tag)
            }
        }
    }
}

object App { @Volatile var foreground = false }
