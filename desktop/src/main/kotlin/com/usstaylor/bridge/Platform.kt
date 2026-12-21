package com.usstaylor.bridge

import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties

/** Version and update repository baked in at build time (desktop stand-in for Android's BuildConfig). */
object BuildInfo {
    private val p = Properties().apply {
        BuildInfo::class.java.getResourceAsStream("/buildinfo.properties")?.use { load(it) }
    }
    val version: String = p.getProperty("version", "0.0")
    val repo: String = p.getProperty("repo", "")
    /** Git commit this copy was built from, and the branch it follows for source updates. Blank if unknown. */
    val commit: String = p.getProperty("commit", "")
    val ref: String = p.getProperty("ref", "")
}

/** XDG folders: settings in ~/.config, chat history in ~/.local/share, downloads in ~/.cache. */
class AppDirs(val config: File, val data: File, val cache: File) {
    init { listOf(config, data, cache).forEach { it.mkdirs() } }

    companion object {
        private fun xdg(env: String, fallback: String): File {
            val v = System.getenv(env)
            val base = if (!v.isNullOrBlank()) File(v) else File(System.getProperty("user.home"), fallback)
            return File(base, "taylor-bridge")
        }
        fun default() = AppDirs(xdg("XDG_CONFIG_HOME", ".config"), xdg("XDG_DATA_HOME", ".local/share"), xdg("XDG_CACHE_HOME", ".cache"))
    }
}

/** Small JSON settings file. Holds the relay access key, so it is readable by the Captain's account only. */
class Prefs(private val file: File) {
    private var values: Map<String, String> = runCatching {
        val o = JSONObject(file.readText())
        o.keySet().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    fun getString(key: String, default: String?): String? = values[key] ?: default

    fun put(changes: Map<String, String>) {
        values = values + changes
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(JSONObject(values).toString(2))
            runCatching { Files.setPosixFilePermissions(tmp.toPath(), PosixFilePermissions.fromString("rw-------")) }
            tmp.renameTo(file)
        }
    }
}
