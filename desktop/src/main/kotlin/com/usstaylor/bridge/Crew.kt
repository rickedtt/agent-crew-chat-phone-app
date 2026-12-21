package com.usstaylor.bridge

import androidx.compose.ui.graphics.Color
import com.usstaylor.bridge.ui.L

enum class Emblem { CHEVRON, WRENCH, MAST, BOOK, ATOM, GEAR, INGOT, INSIGNIA }

data class Officer(
    val id: String,
    val name: String,
    val alias: String?,
    val role: String,
    val short: String,
    val color: Color,
    val emblem: Emblem,
    val aliases: Set<String>,
)

/** Roster from the Captain's bridge crew image, in that order. */
val CREW = listOf(
    Officer("riker", "Riker", "Muse", "First Officer", "First Officer", L.Orange, Emblem.CHEVRON,
        setOf("riker", "muse", "commander riker", "first officer")),
    Officer("torres", "Torres", "Codex", "Builds and Operations", "Builds + Ops", L.Red, Emblem.WRENCH,
        setOf("torres", "codex", "lieutenant torres")),
    Officer("data", "Data", "Hermes", "Dispatch: Telegram and Discord", "Dispatch", L.Lav, Emblem.MAST,
        setOf("data", "hermes", "dispatch")),
    Officer("tpol", "T'Pol", "ChatGPT", "Research and Writing", "Research", L.Sky, Emblem.BOOK,
        setOf("tpol", "t'pol", "t’pol", "chatgpt", "gpt")),
    Officer("spock", "Spock", "Claude", "Science and Review", "Science", L.Peri, Emblem.ATOM,
        setOf("spock", "claude")),
    Officer("laforge", "La Forge", "Claude Code", "Engineering and Systems", "Engineering", L.Gold, Emblem.GEAR,
        setOf("laforge", "la forge", "la-forge", "jordy", "geordi", "claude code", "claude-code", "claudecode")),
    Officer("quark", "Quark", null, "Trader and Markets", "Trader", L.Tan, Emblem.INGOT,
        setOf("quark", "trader", "market pilot", "market-pilot", "quartermaster")),
)

const val CAPTAIN = "captain"
const val ALL = "all"
private val CAPTAIN_ALIASES = setOf("captain", "thomas", "the captain", "me")
private val ALL_ALIASES = setOf("all", "crew", "bridge", "all hands", "all-hands", "everyone")

fun officer(id: String?): Officer? = CREW.firstOrNull { it.id == id }

private fun norm(s: String) = s.trim().lowercase().replace('_', ' ')

/** Map any name the relay sends ("Commander Riker", "hermes", "thomas") to an officer id, "captain", or the raw name. */
fun normalizeWho(raw: String?): String {
    if (raw.isNullOrBlank()) return "unknown"
    val n = norm(raw)
    if (n in CAPTAIN_ALIASES || n.startsWith("captain")) return CAPTAIN
    if (n in ALL_ALIASES) return ALL
    CREW.firstOrNull { it.id == n || n in it.aliases }?.let { return it.id }
    // Longest alias contained in the string, so "claude code" wins over "claude".
    val hit = CREW.flatMap { o -> o.aliases.map { it to o } }
        .filter { (a, _) -> Regex("\\b" + Regex.escape(a) + "\\b").containsMatchIn(n) }
        .maxByOrNull { it.first.length }
    return hit?.second?.id ?: raw.trim()
}

fun normalizeTo(raw: String?): String = if (raw.isNullOrBlank()) ALL else normalizeWho(raw)

data class Stage(val id: String, val label: String, val color: Color, val owners: String)

/** Workflow from the Captain's crew image. */
val STAGES = listOf(
    Stage("objective", "Objective", L.Orange, "Captain"),
    Stage("coordination", "Coordination", L.Peach, "Riker, Data"),
    Stage("research", "Research", L.Sky, "T'Pol"),
    Stage("build", "Build", L.Red, "Torres"),
    Stage("review", "Review", L.Lav, "Spock"),
    Stage("systems check", "Systems check", L.Peri, "La Forge"),
    Stage("verified", "Verified", L.Tan, "Spock, La Forge"),
    Stage("captain", "Captain", L.Gold, "Thomas"),
)

fun stageIndex(raw: String?): Int {
    if (raw.isNullOrBlank()) return -1
    val n = raw.trim().lowercase().replace('_', ' ').replace('-', ' ')
    return STAGES.indexOfFirst { it.id == n || it.label.lowercase() == n }
}
