package com.usstaylor.bridge.update

import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class Release(
    val tag: String,
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val shaUrl: String?,
    val fileName: String,
)

/**
 * In-app updates from GitHub Releases, Linux edition.
 * Convention: tag vX.Y; the Linux package is the .deb asset, with an optional `<name>.deb.sha256` beside it.
 * The same release can also carry the Android APK; each app picks its own file.
 */
object Updater {
    val installState = MutableStateFlow<String?>(null)

    private fun conn(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "USS-Taylor-Bridge-Linux")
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

    /** Picks the Linux package out of one release, or null if that release has none. */
    fun fromRelease(o: JSONObject): Release? {
        val tag = o.optString("tag_name")
        val assets = o.optJSONArray("assets") ?: return null
        val list = (0 until assets.length()).map { assets.getJSONObject(it) }
        val deb = list.firstOrNull { it.optString("name").lowercase().endsWith(".deb") } ?: return null
        val name = deb.optString("name")
        val sha = list.firstOrNull { it.optString("name").equals("$name.sha256", ignoreCase = true) }
            ?.optString("browser_download_url")
        return Release(
            tag = tag, version = tag.removePrefix("v").removePrefix("V"),
            notes = o.optString("body").trim(),
            apkUrl = deb.getString("browser_download_url"), apkSize = deb.optLong("size"), shaUrl = sha,
            fileName = name,
        )
    }

    /**
     * Newest published release that carries a .deb, if newer than [current]; null if up to date. Throws on failure.
     * Reads the release list (not /latest) so an Android-only release never hides a Linux one.
     */
    fun check(repo: String, current: String): Release? {
        val c = conn("https://api.github.com/repos/${repo.trim()}/releases?per_page=30")
        try {
            if (c.responseCode == 404) throw IOException("Repository $repo not found")
            if (c.responseCode !in 200..299) throw IOException("GitHub answered ${c.responseCode}")
            val arr = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
            val best = (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { !it.optBoolean("draft") && !it.optBoolean("prerelease") }
                .mapNotNull(::fromRelease)
                .fold<Release, Release?>(null) { acc, r -> if (acc == null || isNewer(r.version, acc.version)) r else acc }
            return best?.takeIf { isNewer(it.version, current) }
        } finally {
            c.disconnect()
        }
    }

    /** Downloads into ~/.cache/taylor-bridge/updates, then checks SHA-256 against the .sha256 file when there is one. */
    fun download(cache: File, r: Release, progress: (Float) -> Unit): File {
        val dir = File(cache, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, r.fileName.ifBlank { "taylor-bridge-${r.version}.deb" })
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

    private fun onPath(cmd: String) = System.getenv("PATH").orEmpty().split(':').any { File(it, cmd).canExecute() }

    /**
     * Installs the checked .deb. pkexec shows the desktop's own password prompt; the Captain types it once.
     * Without pkexec the package is handed to the system's software installer instead.
     */
    fun install(deb: File) {
        if (onPath("pkexec")) {
            installState.value = "WAITING FOR PASSWORD"
            val p = ProcessBuilder("pkexec", "dpkg", "-i", deb.absolutePath).redirectErrorStream(true).start()
            val log = p.inputStream.bufferedReader().readText()
            if (!p.waitFor(10, TimeUnit.MINUTES)) { p.destroy(); throw IOException("Install timed out") }
            when (p.exitValue()) {
                0 -> { installState.value = "INSTALLED // RESTART TO FINISH"; return }
                126, 127 -> throw IOException("Install cancelled")
                else -> throw IOException("Install failed: " + log.lines().lastOrNull { it.isNotBlank() }.orEmpty())
            }
        }
        if (onPath("xdg-open")) {
            ProcessBuilder("xdg-open", deb.absolutePath).start()
            installState.value = "OPENED IN SOFTWARE INSTALLER"
            return
        }
        throw IOException("No installer found. The package is at ${deb.absolutePath}")
    }
}
