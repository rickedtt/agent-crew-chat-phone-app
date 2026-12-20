package com.usstaylor.bridge

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.usstaylor.bridge.data.*
import com.usstaylor.bridge.update.Release
import com.usstaylor.bridge.update.Updater
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.UUID

enum class Screen { BRIDGE, CREW, STATUS, LOG, SETUP }
enum class Link { NONE, CONNECTING, OK, DOWN }

class BridgeVM(private val dirs: AppDirs = AppDirs.default()) {
    /** Lives as long as the window; cancelled in [close]. */
    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val prefs = Prefs(File(dirs.config, "settings.json"))
    private val storeFile = File(dirs.data, "bridge.json")

    val versionName: String = BuildInfo.version

    // Settings
    var relayUrl by mutableStateOf(prefs.getString("relay", "") ?: "")
        internal set
    var relayKey by mutableStateOf(prefs.getString("key", "") ?: "")
        internal set
    var repo by mutableStateOf(prefs.getString("repo", null) ?: BuildInfo.repo)
        internal set

    /** Text in the message dock; voice input lands here for the Captain to check before sending. */
    var draft by mutableStateOf("")

    // Navigation
    var screen by mutableStateOf(Screen.BRIDGE)
    var direct by mutableStateOf<String?>(null)
        internal set

    // Data (only what the relay reports)
    val messages = mutableStateListOf<Msg>()
    var crew by mutableStateOf<Map<String, CrewReport>>(emptyMap())
        internal set
    var status by mutableStateOf<ShipStatus?>(null)
        internal set
    var statusFetchedAt by mutableStateOf(0L)
        internal set
    var mission by mutableStateOf<Mission?>(null)
        internal set
    var link by mutableStateOf(if (relayUrl.isBlank()) Link.NONE else Link.CONNECTING)
        internal set
    var linkError by mutableStateOf<String?>(null)
        internal set
    var lastOk by mutableStateOf(0L)
        internal set
    val lastSeen = mutableStateMapOf<String, Long>()
    val encrypted get() = relayUrl.trim().startsWith("https://", true)

    // Update
    var release by mutableStateOf<Release?>(null)
        internal set
    var versionNote by mutableStateOf<String?>(null)
        internal set
    var showUpdate by mutableStateOf(false)
    var dlProgress by mutableStateOf<Float?>(null)
        internal set
    var updateError by mutableStateOf<String?>(null)
        internal set

    private var pollJob: Job? = null
    private var sinceMs = 0L

    init {
        load()
        startPolling()
        viewModelScope.launch { while (isActive) { checkUpdate(quiet = true); delay(30 * 60_000L) } }
    }

    // ---------- persistence ----------
    private fun load() {
        runCatching {
            if (!storeFile.exists()) return
            val o = JSONObject(storeFile.readText())
            o.optJSONArray("messages")?.let { a -> for (i in 0 until a.length()) messages += Msg.fromStore(a.getJSONObject(i)) }
            o.optJSONObject("lastSeen")?.let { s -> s.keys().forEach { k -> lastSeen[k] = s.getLong(k) } }
            sinceMs = o.optLong("since", 0L).coerceAtMost(System.currentTimeMillis())
        }
        messages.sortBy { it.time }
    }

    private fun save() {
        val snapshot = messages.takeLast(3000).map { it.toJson() }
        val seen = JSONObject().apply { lastSeen.forEach { (k, v) -> put(k, v) } }
        val since = sinceMs
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val o = JSONObject().put("messages", JSONArray(snapshot)).put("lastSeen", seen).put("since", since)
                val tmp = File(storeFile.parentFile, "bridge.json.tmp")
                tmp.writeText(o.toString()); tmp.renameTo(storeFile)
            }
        }
    }

    fun saveSettings(url: String, key: String, repoName: String) {
        relayUrl = url.trim(); relayKey = key.trim(); repo = repoName.trim()
        prefs.put(mapOf("relay" to relayUrl, "key" to relayKey, "repo" to repo))
        if (relayUrl.isBlank()) { link = Link.NONE; crew = emptyMap(); status = null; mission = null }
        startPolling()
    }

    // ---------- relay ----------
    private fun startPolling() {
        pollJob?.cancel()
        if (relayUrl.isBlank()) { link = Link.NONE; return }
        link = Link.CONNECTING
        pollJob = viewModelScope.launch {
            while (isActive) {
                pollOnce()
                delay(15_000)
            }
        }
    }

    fun refresh() { viewModelScope.launch { pollOnce() } }

    private suspend fun pollOnce() {
        val url = relayUrl; if (url.isBlank()) return
        val r = Relay(url, relayKey)
        try {
            // Ask for a wide window, not just "after the newest message seen": one mailbox file stamped in the
            // future (e.g. a UTC time read as local) would otherwise hide every newer message until that time passed.
            // Messages merge by id, so the overlap costs nothing but bandwidth.
            val now = System.currentTimeMillis()
            val since = if (messages.none { it.state == "SENT" }) 0L else (minOf(sinceMs, now) - 3L * 24 * 3600_000).coerceAtLeast(0)
            val got = withContext(Dispatchers.IO) { r.get("/api/messages?since=$since") }
            val arr = got.optJSONArray("messages") ?: JSONArray()
            val incoming = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(Msg::fromRelay) }
            merge(incoming)
            link = Link.OK; linkError = null; lastOk = System.currentTimeMillis()
            flushOutbox(r)
            withContext(Dispatchers.IO) {
                val c = runCatching { r.getOptional("/api/crew") }.getOrNull()
                val s = runCatching { r.getOptional("/api/status") }.getOrNull()
                val m = runCatching { r.getOptional("/api/mission") }.getOrNull()
                withContext(Dispatchers.Main) {
                    crew = c?.let(::parseCrew) ?: emptyMap()
                    status = s?.let(::parseStatus)
                    if (s != null) statusFetchedAt = System.currentTimeMillis()
                    mission = m?.let(::parseMission)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            link = Link.DOWN
            linkError = when (e) {
                is HttpStatus -> if (e.code == 401 || e.code == 403) "ACCESS KEY REFUSED" else "RELAY ANSWERED ${e.code}"
                is java.net.UnknownHostException -> "RELAY ADDRESS NOT FOUND"
                is java.net.SocketTimeoutException -> "RELAY TIMED OUT"
                is java.net.ConnectException -> "RELAY NOT REACHABLE"
                is org.json.JSONException -> "RELAY SENT BAD DATA"
                else -> (e.message ?: "LINK FAILED").uppercase().take(60)
            }
        }
    }

    private fun merge(incoming: List<Msg>) {
        if (incoming.isEmpty()) return
        var changed = false
        val byId = messages.withIndex().associate { it.value.id to it.index }.toMutableMap()
        for (m in incoming) {
            // The relay echoes our clientId, so the Captain's local copy is replaced, not duplicated.
            val localIdx = m.clientId?.let { cid -> messages.indexOfFirst { it.id == cid } }?.takeIf { it >= 0 }
            val idx = localIdx ?: byId[m.id]
            if (idx != null) {
                val old = messages[idx]
                if (old != m.copy(attachment = m.attachment ?: old.attachment)) { messages[idx] = m.copy(attachment = m.attachment ?: old.attachment); changed = true }
            } else {
                messages += m; changed = true
            }
            if (m.time > sinceMs && m.time <= System.currentTimeMillis() + 5 * 60_000) sinceMs = m.time
        }
        if (changed) {
            messages.sortBy { it.time }
            direct?.let { lastSeen[it] = System.currentTimeMillis() }
            save()
        }
    }

    private suspend fun flushOutbox(r: Relay) {
        val pending = messages.filter { it.from == CAPTAIN && (it.state == "QUEUED" || it.state == "FAILED") && it.id.startsWith("local-") }
        for (m in pending) deliver(r, m)
    }

    private val attachments = mutableMapOf<String, JSONObject>()

    private suspend fun deliver(r: Relay, m: Msg) {
        val body = JSONObject().put("to", m.to).put("text", m.text).put("clientId", m.id).put("time", m.time)
        attachments[m.id]?.let { body.put("attachment", it) }
        try {
            val res = withContext(Dispatchers.IO) { r.post("/api/messages", body) }
            attachments.remove(m.id)
            val echoed = res.optJSONObject("message")?.let(Msg::fromRelay)
            replace(m.id) { echoed ?: it.copy(state = "SENT") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            replace(m.id) { it.copy(state = if (m.attachment != null && attachments[m.id] == null) "FAILED" else "QUEUED") }
        }
    }

    private fun replace(id: String, f: (Msg) -> Msg) {
        val i = messages.indexOfFirst { it.id == id }
        if (i >= 0) { messages[i] = f(messages[i]); messages.sortBy { it.time }; save() }
    }

    fun send(text: String) {
        val t = text.trim(); if (t.isEmpty()) return
        queue(Msg("local-" + UUID.randomUUID(), CAPTAIN, direct ?: ALL, t, System.currentTimeMillis(), state = "QUEUED"))
    }

    fun sendAttachment(file: File) {
        viewModelScope.launch {
            val picked = withContext(Dispatchers.IO) {
                runCatching {
                    if (file.length() > 8 * 1024 * 1024) error("too large")
                    val bytes = file.readBytes()
                    val mime = runCatching { Files.probeContentType(file.toPath()) }.getOrNull() ?: "application/octet-stream"
                    Triple(file.name, mime, bytes)
                }.getOrNull()
            }
            val id = "local-" + UUID.randomUUID()
            if (picked == null) {
                messages += Msg(id, CAPTAIN, direct ?: ALL, "Attachment could not be read (files over 8 MB are refused).",
                    System.currentTimeMillis(), state = "FAILED"); save(); return@launch
            }
            attachments[id] = JSONObject().put("name", picked.first).put("mime", picked.second)
                .put("data", Base64.getEncoder().encodeToString(picked.third))
            queue(Msg(id, CAPTAIN, direct ?: ALL, "Attached: ${picked.first}", System.currentTimeMillis(),
                attachment = picked.first, state = "QUEUED"))
        }
    }

    private fun queue(m: Msg) {
        messages += m; save()
        if (relayUrl.isNotBlank()) viewModelScope.launch { deliver(Relay(relayUrl, relayKey), m) }
    }

    fun retry(id: String) {
        val m = messages.firstOrNull { it.id == id } ?: return
        if (relayUrl.isNotBlank()) viewModelScope.launch { deliver(Relay(relayUrl, relayKey), m) }
    }

    // ---------- views ----------
    fun openDirect(id: String?) {
        direct = if (id == null || id == direct) null else id
        direct?.let { lastSeen[it] = System.currentTimeMillis(); save() }
        screen = Screen.BRIDGE
    }

    fun isDirectWithCaptain(m: Msg) = (m.from == CAPTAIN && officer(m.to) != null) || (m.to == CAPTAIN && officer(m.from) != null)

    fun feed(): List<Msg> {
        val d = direct
        return if (d == null) messages.filter { !isDirectWithCaptain(it) }
        else messages.filter { (it.from == CAPTAIN && it.to == d) || (it.from == d && it.to == CAPTAIN) }
    }

    fun unread(id: String): Int {
        val seen = lastSeen[id] ?: 0L
        return messages.count { it.from == id && it.to == CAPTAIN && it.time > seen }
    }

    fun captainLog(): List<Msg> = messages.filter { it.from == CAPTAIN }.reversed()

    // ---------- update ----------
    private var noteJob: Job? = null
    private fun note(s: String) {
        versionNote = s
        noteJob?.cancel()
        noteJob = viewModelScope.launch { delay(3500); versionNote = null }
    }

    /** Release first (a newer packaged version), then, for source-built copies, a newer commit on the branch. */
    fun checkUpdate(quiet: Boolean = false, openIfFound: Boolean = false) {
        if (repo.isBlank() || !repo.contains('/')) { if (!quiet) note("NO REPO SET"); return }
        if (!quiet) versionNote = "CHECKING…"
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) {
                    val fromSource = BuildInfo.commit.isNotBlank() && Updater.appHome()?.path?.startsWith("/opt/") != true
                    if (fromSource) Updater.checkSource(repo, BuildInfo.ref, BuildInfo.commit)
                    else Updater.check(repo, versionName)
                }
                release = r
                if (!quiet) note(if (r == null) "UP TO DATE" else "UPDATE READY")
                if (r != null && openIfFound) showUpdate = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!quiet) note("CHECK FAILED")
                if (openIfFound) { updateError = (e.message ?: "Check failed").take(140) }
            }
        }
    }

    /** The always-visible UPDATE pill: opens the panel if an update is known, otherwise checks now. */
    fun updatePressed() { if (release != null) showUpdate = true else checkUpdate(quiet = false, openIfFound = true) }

    /** Current step of a source update ("BUILDING …"), shown in the update panel. */
    var buildStep by mutableStateOf<String?>(null)
        internal set

    /** Set once the new package is installed; the UI then offers RESTART. */
    var installed by mutableStateOf(false)
        internal set

    fun downloadAndInstall() {
        val r = release ?: return
        updateError = null
        dlProgress = 0f
        viewModelScope.launch {
            try {
                if (r.sourceSha != null) {
                    dlProgress = 1f
                    withContext(Dispatchers.IO) { Updater.installFromSource(dirs.cache, r, BuildInfo.ref) { l -> viewModelScope.launch { buildStep = l } } }
                } else {
                    val f = withContext(Dispatchers.IO) { Updater.download(dirs.cache, r) { p -> viewModelScope.launch { dlProgress = p } } }
                    dlProgress = 1f
                    withContext(Dispatchers.IO) { Updater.install(f, r.portable) }
                }
                installed = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateError = (e.message ?: "Download failed").take(140)
                dlProgress = null
            }
        }
    }

    fun close() { viewModelScope.cancel() }

    fun clearUpdateError() { updateError = null; dlProgress = null }

    suspend fun testLink(url: String, key: String): String = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext "NO RELAY ADDRESS"
        try {
            val o = Relay(url, key).get("/api/messages?since=${System.currentTimeMillis()}")
            if (o.has("messages")) "UPLINK OK" else "RELAY ANSWERED, BUT NOT WITH MESSAGES"
        } catch (e: HttpStatus) {
            if (e.code == 401 || e.code == 403) "ACCESS KEY REFUSED" else "RELAY ANSWERED ${e.code}"
        } catch (e: Exception) {
            "LINK FAILED: " + (e.message ?: e.javaClass.simpleName)
        }
    }
}
