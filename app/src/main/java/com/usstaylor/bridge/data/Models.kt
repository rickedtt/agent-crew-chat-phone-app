package com.usstaylor.bridge.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.usstaylor.bridge.normalizeTo
import com.usstaylor.bridge.normalizeWho

/** One chat line. `from` and `to` are officer ids, "captain", "all", or a raw name the relay sent. */
data class Msg(
    val id: String,
    val from: String,
    val to: String,
    val text: String,
    val time: Long,
    val tag: String? = null,
    val attachment: String? = null,
    val clientId: String? = null,
    /** SENT for anything that came from or reached the relay; QUEUED or FAILED for the Captain's unsent lines. */
    val state: String = "SENT",
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("from", from); put("to", to); put("text", text); put("time", time)
        tag?.let { put("tag", it) }; attachment?.let { put("attachment", it) }
        clientId?.let { put("clientId", it) }; put("state", state)
    }

    companion object {
        /** Our own stored form. */
        fun fromStore(o: JSONObject) = Msg(
            o.getString("id"), o.getString("from"), o.getString("to"), o.optString("text"),
            o.getLong("time"), o.str("tag"), o.str("attachment"), o.str("clientId"), o.optString("state", "SENT"),
        )

        /** What the relay sends. Missing time means we cannot place it, so it is dropped rather than guessed. */
        fun fromRelay(o: JSONObject): Msg? {
            val time = parseTime(o.opt("time") ?: o.opt("timestamp") ?: o.opt("ts")) ?: return null
            val text = o.str("text") ?: o.str("body") ?: return null
            val id = o.str("id") ?: return null
            val from = normalizeWho(o.str("from") ?: o.str("author"))
            return Msg(
                id = id,
                from = from,
                to = normalizeTo(o.str("to")),
                text = if (from == com.usstaylor.bridge.CAPTAIN) text.replace(CAPTAIN_HEADER, "") else text,
                time = time,
                tag = o.str("tag") ?: o.str("re")?.let { "RE: $it" },
                attachment = o.str("attachment"),
                clientId = o.str("clientId"),
            )
        }
    }
}

data class CrewReport(val id: String, val status: String?, val task: String?, val lastReport: Long?)

/** One Ship's Status line. A null value means NO DATA; nothing is ever estimated. */
data class StatusRow(
    val value: String?,
    val sub: String?,
    val fill: Float?,
    val source: String?,
    val asOf: Long?,
    val items: List<Pair<String, String>>,
)

data class ShipStatus(val rows: Map<String, StatusRow>, val asOf: Long?, val source: String?)

data class Mission(val title: String?, val stage: Int, val done: Set<Int>)

/** "Thomas — 2026-12-20T06:34:38+00:00" header that mailbox files carry; the app shows its own 12-hour time instead. */
private val CAPTAIN_HEADER = Regex("""\A\s*Thomas\s+[—-]\s+\d{4}-\d{2}-\d{2}T[0-9:.+\-Z]+\s*\n+""")

fun JSONObject.str(k: String): String? =
    if (!has(k) || isNull(k)) null else opt(k)?.toString()?.takeIf { it.isNotBlank() }

fun parseTime(v: Any?): Long? = when (v) {
    null, JSONObject.NULL -> null
    is Number -> v.toLong().let { if (it < 100_000_000_000L) it * 1000 else it }
    is String -> v.trim().toLongOrNull()?.let { if (it < 100_000_000_000L) it * 1000 else it }
        ?: runCatching { OffsetDateTime.parse(v.trim()).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { java.time.Instant.parse(v.trim()).toEpochMilli() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(v.trim()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
    else -> null
}

fun parseCrew(o: JSONObject): Map<String, CrewReport> {
    val arr = o.optJSONArray("crew") ?: return emptyMap()
    val out = mutableMapOf<String, CrewReport>()
    for (i in 0 until arr.length()) {
        val c = arr.optJSONObject(i) ?: continue
        val id = normalizeWho(c.str("id") ?: c.str("name"))
        out[id] = CrewReport(id, c.str("status")?.uppercase(), c.str("task"), parseTime(c.opt("lastReport")))
    }
    return out
}

val STATUS_KEYS = listOf("bills", "savings", "cashBox", "workingBalance")

fun parseStatus(o: JSONObject): ShipStatus {
    val rows = mutableMapOf<String, StatusRow>()
    for (k in STATUS_KEYS) {
        val r = o.optJSONObject(k) ?: continue
        val items = mutableListOf<Pair<String, String>>()
        r.optJSONArray("items")?.let { a: JSONArray ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { it2 ->
                val n = it2.str("name") ?: return@let
                items += n to listOfNotNull(it2.str("amount"), it2.str("due")?.let { d -> "DUE $d" }).joinToString(" // ")
            }
        }
        rows[k] = StatusRow(
            value = r.str("value"), sub = r.str("sub"),
            fill = if (r.has("fill") && !r.isNull("fill")) r.optDouble("fill").toFloat().coerceIn(0f, 1f) else null,
            source = r.str("source"), asOf = parseTime(r.opt("asOf")), items = items,
        )
    }
    return ShipStatus(rows, parseTime(o.opt("asOf")), o.str("source"))
}

fun parseMission(o: JSONObject): Mission? {
    val stage = com.usstaylor.bridge.stageIndex(o.str("stage"))
    if (stage < 0) return null
    val done = mutableSetOf<Int>()
    o.optJSONArray("done")?.let { for (i in 0 until it.length()) com.usstaylor.bridge.stageIndex(it.optString(i)).takeIf { s -> s >= 0 }?.let(done::add) }
    return Mission(o.str("title"), stage, done)
}

private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
private val DAY = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val DAYFULL = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)

/** 12-hour clock, always. Never HH. */
fun clock(ms: Long): String = CLOCK.format(java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
fun dayShort(ms: Long): String = DAY.format(java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
fun dayFull(ms: Long): String = DAYFULL.format(java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
fun isToday(ms: Long): Boolean =
    java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate() == java.time.LocalDate.now()
/** "9:38 AM" today, "DEC 19 // 9:38 AM" otherwise. */
fun stamp(ms: Long): String = if (isToday(ms)) clock(ms) else "${dayShort(ms)} // ${clock(ms)}"

/**
 * Stardate from the device clock, in the year.day form the 2009 films used (2258.42 = day 42 of 2258).
 * Dec 20, 2026 reads 2026.354. Recomputed every minute; never hard-coded.
 */
fun stardate(ms: Long = System.currentTimeMillis()): String {
    val d = java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    return "%d.%03d".format(Locale.US, d.year, d.dayOfYear)
}
