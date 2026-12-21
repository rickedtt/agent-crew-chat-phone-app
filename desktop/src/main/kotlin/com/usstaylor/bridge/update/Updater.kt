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
    /** True when this is the portable .tar.gz (installs without root, for Arch and other non-Debian systems). */
    val portable: Boolean = false,
    /** Set for a source update: the commit to build. The app rebuilds itself from it with get-taylor-bridge.sh. */
    val sourceSha: String? = null,
    /** Branch a source update follows. */
    val track: String? = null,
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

    /** Home of the running app (the folder holding bin/ and lib/), from the jpackage launcher. */
    fun appHome(): File? = System.getProperty("jpackage.app-path")?.let { File(it).absoluteFile.parentFile?.parentFile }

    /** The .deb fits a Debian-family system with the app in /opt; anything else (Arch, Omarchy, Fedora) takes the tarball. */
    fun wantsPortable(): Boolean {
        val home = appHome() ?: return !onPath("dpkg")
        return !(onPath("dpkg") && home.path.startsWith("/opt/"))
    }

    /** Picks the Linux package out of one release, or null if that release has none. */
    fun fromRelease(o: JSONObject, portable: Boolean = wantsPortable()): Release? {
        val tag = o.optString("tag_name")
        val assets = o.optJSONArray("assets") ?: return null
        val list = (0 until assets.length()).map { assets.getJSONObject(it) }
        val pick = if (portable) list.firstOrNull { it.optString("name").lowercase().endsWith("-linux-x64.tar.gz") }
            else list.firstOrNull { it.optString("name").lowercase().endsWith(".deb") }
        pick ?: return null
        val name = pick.optString("name")
        val sha = list.firstOrNull { it.optString("name").equals("$name.sha256", ignoreCase = true) }
            ?.optString("browser_download_url")
        return Release(
            tag = tag, version = tag.removePrefix("linux-").removePrefix("v").removePrefix("V"),
            notes = o.optString("body").trim(),
            apkUrl = pick.getString("browser_download_url"), apkSize = pick.optLong("size"), shaUrl = sha,
            fileName = name, portable = portable,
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

    /**
     * Source updates, for copies built by get-taylor-bridge.sh (the Omarchy install): newer when the branch it
     * follows has moved past the commit it was built from. Works with no GitHub release at all.
     */
    fun checkSource(repo: String, ref: String, built: String): Release? {
        if (ref.isBlank() || built.isBlank()) return null
        val c = conn("https://api.github.com/repos/${repo.trim()}/commits/${java.net.URLEncoder.encode(ref, "UTF-8")}")
        try {
            // A merged-and-deleted branch: follow main from then on.
            if (c.responseCode == 404 || c.responseCode == 422) {
                if (ref != "main") return checkSource(repo, "main", built)
                throw IOException("Branch $ref not found in $repo")
            }
            if (c.responseCode == 403 || c.responseCode == 429) throw IOException("GitHub rate limit, try again in an hour")
            if (c.responseCode !in 200..299) throw IOException("GitHub answered ${c.responseCode}")
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val sha = o.getString("sha")
            if (sha.equals(built, ignoreCase = true)) return null
            // Commit message without its trailer lines (Co-Authored-By and the like).
            val msg = o.optJSONObject("commit")?.optString("message").orEmpty().lines()
                .filterNot { Regex("^[A-Za-z-]+: \\S").containsMatchIn(it) && it.substringBefore(':').contains('-') }
                .joinToString("\n").trim()
            return Release(
                tag = sha.take(7), version = "build ${sha.take(7)}", notes = msg,
                apkUrl = "https://raw.githubusercontent.com/${repo.trim()}/$sha/desktop/packaging/get-taylor-bridge.sh",
                apkSize = 0, shaUrl = null, fileName = "get-taylor-bridge.sh", portable = true, sourceSha = sha, track = ref,
            )
        } finally {
            c.disconnect()
        }
    }

    /**
     * Rebuilds and reinstalls from [r]'s commit by running its own get-taylor-bridge.sh (for this user, no sudo).
     * [line] gets each "== step" line so the panel can show where it is.
     */
    fun installFromSource(cache: File, r: Release, ref: String, line: (String) -> Unit) {
        val dir = File(cache, "updates").apply { mkdirs() }
        val script = File(dir, "get-taylor-bridge.sh")
        val c = conn(r.apkUrl)
        try {
            if (c.responseCode !in 200..299) throw IOException("Installer download answered ${c.responseCode}")
            c.inputStream.use { inp -> script.outputStream().use { inp.copyTo(it) } }
        } finally { c.disconnect() }
        val log = File(dir, "update.log")
        val pb = ProcessBuilder("sh", script.absolutePath).redirectErrorStream(true)
        pb.environment()["TB_REF"] = r.sourceSha
        pb.environment()["TB_TRACK"] = r.track ?: ref
        val p = pb.start()
        log.bufferedWriter().use { w ->
            p.inputStream.bufferedReader().forEachLine { l ->
                w.write(l); w.newLine(); w.flush()
                val clean = l.replace(Regex("\u001B\\[[0-9;]*m"), "")
                if (clean.startsWith("== ")) line(clean.removePrefix("== ").uppercase())
            }
        }
        if (p.waitFor() != 0) throw IOException("Update build failed. Details: ${log.absolutePath}")
        installState.value = "INSTALLED // RESTART TO FINISH"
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

    fun onPath(cmd: String) = System.getenv("PATH").orEmpty().split(':').any { File(it, cmd).canExecute() }

    /**
     * Installs the checked .deb. pkexec shows the desktop's own password prompt; the Captain types it once.
     * Without pkexec the package is handed to the system's software installer instead.
     */
    fun install(deb: File, portable: Boolean = false) {
        if (portable) { installPortable(deb); return }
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

    /** Unpacks the tarball beside the running copy, then swaps folders. No password needed: it is the Captain's own folder. */
    private fun installPortable(tgz: File) {
        val home = appHome() ?: throw IOException("Can't tell where the app is installed. Run install.sh from the new download.")
        val parent = home.parentFile
        if (!parent.canWrite()) throw IOException("No write access to ${parent.path}")
        installState.value = "UNPACKING"
        val stage = File(parent, ".taylor-bridge-new").apply { deleteRecursively(); mkdirs() }
        val p = ProcessBuilder("tar", "-xzf", tgz.absolutePath, "-C", stage.absolutePath).redirectErrorStream(true).start()
        val log = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) { stage.deleteRecursively(); throw IOException("Unpack failed: " + log.lines().lastOrNull { it.isNotBlank() }.orEmpty()) }
        val fresh = File(stage, "taylor-bridge")
        if (!File(fresh, "bin/taylor-bridge").exists()) { stage.deleteRecursively(); throw IOException("The download did not contain the app") }
        val old = File(parent, ".taylor-bridge-old").apply { deleteRecursively() }
        if (!home.renameTo(old)) { stage.deleteRecursively(); throw IOException("Could not replace ${home.path}") }
        if (!fresh.renameTo(home)) { old.renameTo(home); stage.deleteRecursively(); throw IOException("Could not replace ${home.path}") }
        old.deleteRecursively(); stage.deleteRecursively()
        installState.value = "INSTALLED // RESTART TO FINISH"
    }
}
