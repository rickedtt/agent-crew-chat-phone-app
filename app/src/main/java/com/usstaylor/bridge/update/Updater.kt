package com.usstaylor.bridge.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class Release(
    val tag: String,
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val shaUrl: String?,
)

/**
 * In-app updates from GitHub Releases.
 * Convention: tag vX.Y, one signed .apk asset, optional matching .sha256 asset, notes in the release body.
 */
object Updater {
    /** Result of the last install session, read by the UI. */
    val installState = MutableStateFlow<String?>(null)

    private fun conn(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "USS-Taylor-Bridge")
            setRequestProperty("Accept", "application/vnd.github+json")
        }

    /** Numeric compare of "1.10" vs "1.9", ignoring a leading v. */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(s: String) = s.trim().removePrefix("v").removePrefix("V")
            .split('.', '-', '+').map { it.takeWhile(Char::isDigit) }.takeWhile { it.isNotEmpty() }.map { it.toInt() }
        val a = parts(candidate); val b = parts(current)
        if (a.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Returns the latest release if it is newer than [current], null if we are up to date. Throws on failure. */
    fun check(repo: String, current: String): Release? {
        val c = conn("https://api.github.com/repos/${repo.trim()}/releases/latest")
        try {
            if (c.responseCode == 404) throw IOException("No published release in $repo")
            if (c.responseCode !in 200..299) throw IOException("GitHub answered ${c.responseCode}")
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val tag = o.optString("tag_name")
            if (!isNewer(tag, current)) return null
            val assets = o.optJSONArray("assets") ?: throw IOException("Release $tag has no files")
            val all = (0 until assets.length()).map { assets.getJSONObject(it) }
            val apk = all.firstOrNull { it.optString("name").lowercase().endsWith(".apk") }
                ?: throw IOException("Release $tag has no APK attached")
            // The checksum must belong to this APK by name; releases also carry Linux files and their checksums.
            val shaName = apk.optString("name") + ".sha256"
            val sha = all.firstOrNull { it.optString("name").equals(shaName, ignoreCase = true) }
                ?.optString("browser_download_url")
            return Release(
                tag = tag, version = tag.removePrefix("v").removePrefix("V"),
                notes = o.optString("body").trim(),
                apkUrl = apk.getString("browser_download_url"), apkSize = apk.optLong("size"), shaUrl = sha,
            )
        } finally {
            c.disconnect()
        }
    }

    /** Downloads into the app's own cache, then checks SHA-256 against the release's .sha256 file when there is one. */
    fun download(ctx: Context, r: Release, progress: (Float) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "taylor-bridge-${r.version}.apk")
        val md = MessageDigest.getInstance("SHA-256")
        val c = conn(r.apkUrl).apply { setRequestProperty("Accept", "application/octet-stream") }
        try {
            if (c.responseCode !in 200..299) throw IOException("Download answered ${c.responseCode}")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: r.apkSize
            var got = 0L
            c.inputStream.use { inp ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = inp.read(buf); if (n < 0) break
                        o.write(buf, 0, n); md.update(buf, 0, n); got += n
                        if (total > 0) progress((got.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        val hex = md.digest().joinToString("") { "%02x".format(it) }
        r.shaUrl?.let { url ->
            val s = conn(url)
            val want = try {
                s.inputStream.bufferedReader().use { it.readText() }.trim().split(Regex("\\s+")).first().lowercase()
            } finally { s.disconnect() }
            if (want != hex) { out.delete(); throw IOException("Checksum mismatch. The download was discarded.") }
        }
        return out
    }

    /** Hands the APK to Android's PackageInstaller. Android shows its own confirm; the Captain taps Install. */
    fun install(ctx: Context, apk: File) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(ctx.packageName)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            s.openWrite("base.apk", 0, apk.length()).use { o ->
                apk.inputStream().use { it.copyTo(o) }
                s.fsync(o)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName), flags)
            installState.value = "INSTALLING"
            s.commit(pending.intentSender)
        }
    }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (val st = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                Updater.installState.value = "WAITING FOR CONFIRM"
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.installState.value = "INSTALLED"
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Updater.installState.value = "INSTALL FAILED" + (if (st == PackageInstaller.STATUS_FAILURE_ABORTED) " // CANCELLED" else msg?.let { " // $it" } ?: "")
            }
        }
    }
}
