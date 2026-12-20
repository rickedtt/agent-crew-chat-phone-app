package com.usstaylor.bridge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usstaylor.bridge.*
import com.usstaylor.bridge.data.*
import kotlinx.coroutines.launch

// ---------------- CREW ----------------
@Composable
fun CrewPanel(vm: BridgeVM, modifier: Modifier) {
    Column(modifier) {
        PanelHeader("Crew // Roster", L.Sky) {
            T(if (vm.crew.isEmpty()) "NO CREW FEED" else "FROM CREW STATUS FEED", lc(9.sp, L.Mute, FontWeight.SemiBold))
        }
        LazyColumn(Modifier.padding(top = 8.dp)) {
            items(CREW, key = { it.id }) { o ->
                val rep = vm.crew[o.id]
                Row(
                    Modifier.padding(bottom = 8.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp, topEnd = 4.dp, bottomEnd = 22.dp))
                        .background(L.Panel).clickable { vm.openDirect(o.id) }.padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Badge(o.emblem, o.color, 56.dp, 72.dp, RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            T(o.name.uppercase(), lc(18.sp, L.Ink))
                            o.alias?.let { T("  ${it.uppercase()}", lc(12.sp, L.Mute, FontWeight.Normal)) }
                        }
                        T(o.role.uppercase(), lc(11.sp, o.color, FontWeight.Normal), maxLines = 1)
                        Chip(rep?.status, o.color, 9.sp)
                        T(rep?.task ?: "No current task reported", body(12.sp, if (rep?.task != null) L.Ink else L.Mute), Modifier.padding(top = 3.dp), maxLines = 2)
                        T(rep?.lastReport?.let { "LAST REPORT ${stamp(it).uppercase()}" } ?: "NO REPORT", lc(10.sp, L.Sky, FontWeight.SemiBold))
                    }
                    val n = vm.unread(o.id)
                    if (n > 0) Pill("$n new", L.Red, size = 10.sp, pad = PaddingValues(horizontal = 6.dp, vertical = 1.dp))
                }
            }
        }
    }
}

// ---------------- STATUS ----------------
@Composable
fun StatusPanel(vm: BridgeVM, modifier: Modifier) {
    val s = vm.status
    Column(modifier.verticalScroll(rememberScrollState())) {
        PanelHeader("Ship's Status", L.Lav) {
            val (lbl, live) = freshness(vm)
            if (live) Pill(lbl, L.Sky, size = 10.sp, pad = PaddingValues(horizontal = 8.dp, vertical = 1.dp))
            else OutlinePill(lbl, L.Mute, size = 10.sp)
        }
        listOf(
            Triple("bills", "Bills", L.Orange), Triple("savings", "Savings", L.Sky),
            Triple("cashBox", "Cash box", L.Gold), Triple("workingBalance", "Working balance", L.Lav),
        ).forEach { (k, label, c) ->
            val r = s?.rows?.get(k)
            Column(
                Modifier.padding(top = 10.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp))
                    .background(c).padding(start = 10.dp).background(L.Panel).padding(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(label.uppercase(), lc(17.sp, c), Modifier.weight(1f))
                    T(r?.value ?: "NO DATA", lc(22.sp, if (r?.value != null) L.Ink else L.Mute))
                }
                Meter(if (r?.value != null) r.fill else null, c, Modifier.padding(vertical = 6.dp).fillMaxWidth().height(10.dp))
                r?.sub?.let { T(it.uppercase(), lc(11.sp, L.Mute, FontWeight.Normal)) }
                r?.items?.forEach { (n, v) ->
                    Row(Modifier.padding(top = 3.dp)) {
                        T(n, body(13.sp), Modifier.weight(1f))
                        T(v.uppercase(), lc(12.sp, c, FontWeight.SemiBold))
                    }
                }
                val src = r?.source ?: s?.source
                val asOf = r?.asOf ?: s?.asOf
                T(
                    listOf(src?.let { "SOURCE: ${it.uppercase()}" } ?: "SOURCE: NONE",
                        asOf?.let { "AS OF ${stamp(it).uppercase()}" } ?: "AS OF —").joinToString("  //  "),
                    lc(10.sp, L.Sky, FontWeight.SemiBold), Modifier.padding(top = 4.dp),
                )
            }
        }
        T(
            if (s == null) "No figures have arrived. The relay serves them at /api/status; until it does, every row reads NO DATA."
            else "Figures are shown exactly as the relay sent them. Nothing here is estimated.",
            body(12.sp, L.Mute), Modifier.padding(top = 12.dp),
        )
    }
}

// ---------------- LOG ----------------
@Composable
fun LogPanel(vm: BridgeVM, modifier: Modifier) {
    var filter by remember { mutableStateOf("TODAY") }
    val now = System.currentTimeMillis()
    val all = vm.captainLog()
    val shown = when (filter) {
        "TODAY" -> all.filter { isToday(it.time) }
        "WEEK" -> all.filter { now - it.time < 7L * 24 * 3600_000 }
        else -> all
    }
    Column(modifier) {
        PanelHeader("Captain's Log", L.Gold) { T("${all.size} TRANSMISSIONS", lc(9.sp, L.Mute, FontWeight.SemiBold)) }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("TODAY", "WEEK", "ALL").forEach { f ->
                if (f == filter) Pill(f, L.Gold, Modifier.heightIn(min = 36.dp), size = 12.sp, pad = PaddingValues(horizontal = 14.dp, vertical = 8.dp))
                else Box(Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(50)).border(1.dp, L.tint(L.Gold), RoundedCornerShape(50))
                    .clickable { filter = f }.padding(horizontal = 14.dp, vertical = 8.dp)) { T(f, lc(12.sp, L.Gold)) }
            }
        }
        if (shown.isEmpty()) T("NO TRANSMISSIONS ${if (filter == "ALL") "YET" else "IN THIS RANGE"}", lc(14.sp, L.Mute), Modifier.padding(top = 16.dp))
        LazyColumn(Modifier.padding(top = 6.dp)) {
            items(shown, key = { it.id }) { m ->
                Column(Modifier.padding(top = 10.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        T(clock(m.time), lc(15.sp, L.Gold))
                        T("  ${dayFull(m.time).uppercase()}", lc(10.sp, L.Mute, FontWeight.Normal), Modifier.weight(1f))
                        T(("To " + (officer(m.to)?.name ?: "All hands")).uppercase(), lc(10.sp, officer(m.to)?.color ?: L.Sky, FontWeight.SemiBold))
                    }
                    Bubble(m.text, L.Gold)
                    if (m.state != "SENT") Tag(if (m.state == "FAILED") "Not sent" else "Queued", if (m.state == "FAILED") L.Red else L.Peach)
                }
            }
        }
    }
}

// ---------------- SETUP ----------------
@Composable
fun SetupPanel(vm: BridgeVM, modifier: Modifier) {
    var url by remember { mutableStateOf(vm.relayUrl) }
    var key by remember { mutableStateOf(vm.relayKey) }
    var repo by remember { mutableStateOf(vm.repo) }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(modifier.verticalScroll(rememberScrollState())) {
        PanelHeader("Setup", L.Tan)
        Field("Bridge relay address", url, "https://relay.example:8787", KeyboardType.Uri) { url = it }
        Field("Relay access key", key, "Shared key from the relay", KeyboardType.Password, secret = true) { key = it }
        Field("Update repository (owner/repo)", repo, "owner/repo", KeyboardType.Uri) { repo = it }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Save", L.Orange, Modifier.heightIn(min = 44.dp), size = 15.sp, pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                vm.saveSettings(url, key, repo); result = "SAVED"
            }
            Pill("Test uplink", L.Sky, Modifier.heightIn(min = 44.dp), size = 15.sp, pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                result = "TESTING…"; scope.launch { result = vm.testLink(url, key) }
            }
        }
        result?.let { T(it.uppercase(), lc(13.sp, if (it.startsWith("UPLINK OK") || it == "SAVED") L.Sky else L.Peach), Modifier.padding(top = 8.dp)) }

        T("VERSION", lc(14.sp, L.Gold), Modifier.padding(top = 18.dp))
        T("Installed: v${vm.versionName} (build ${BuildConfig.VERSION_CODE})", body(13.sp))
        T("Updates come from github.com/${vm.repo.ifBlank { "(not set)" }} releases. Tap the LCARS version pill in the header to check now.", body(12.sp, L.Mute))
        Pill("Check for update", L.Gold, Modifier.padding(top = 8.dp).heightIn(min = 44.dp), size = 15.sp,
            pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) { vm.checkUpdate() }
        vm.versionNote?.let { T(it, lc(13.sp, L.Sky), Modifier.padding(top = 6.dp)) }

        T("ABOUT THE RELAY", lc(14.sp, L.Gold), Modifier.padding(top = 18.dp))
        T("The bridge relay is a small service that runs next to the crew mailbox and passes messages to and from this phone. " +
            "Messages you send while it is unreachable wait on the phone and go out when the link returns. " +
            "Use an https address so the link is encrypted.", body(12.sp, L.Mute))
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Field(label: String, value: String, hint: String, type: KeyboardType, secret: Boolean = false, onChange: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    T(label.uppercase(), lc(12.sp, L.Sky), Modifier.padding(top = 12.dp, bottom = 4.dp))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
            .background(L.Tan).padding(start = 8.dp).background(L.Panel).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) T(hint, body(14.sp, L.Mute))
            BasicTextField(
                value, onChange, singleLine = true, textStyle = body(15.sp), cursorBrush = SolidColor(L.Orange),
                keyboardOptions = KeyboardOptions(keyboardType = type, autoCorrectEnabled = false),
                visualTransformation = if (secret && !show) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (secret) Box(Modifier.heightIn(min = 40.dp).clickable { show = !show }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            T(if (show) "HIDE" else "SHOW", lc(11.sp, L.Tan))
        }
    }
}

