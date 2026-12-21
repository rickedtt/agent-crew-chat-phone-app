package com.usstaylor.bridge.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usstaylor.bridge.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Header(vm: BridgeVM) {
    val title = when (vm.screen) {
        Screen.BRIDGE -> "Bridge"; Screen.CREW -> "Crew"; Screen.STATUS -> "Status"
        Screen.LOG -> "Log"; Screen.SETUP -> "Setup"
    }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp)) {
        Box(Modifier.weight(1f).height(112.dp)) {
            Box(Modifier.matchParentSize().background(L.Frame, ElbowShape(40.dp, 52.dp, 48.dp, 24.dp, roundEnd = true)))
            Row(Modifier.padding(start = 50.dp, end = 18.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                EmblemIcon(Emblem.INSIGNIA, Modifier.size(20.dp), L.Sky)
                Spacer(Modifier.width(8.dp))
                T("USS TAYLOR — ${title.uppercase()}", lc(24.sp, L.Ink), maxLines = 1)
            }
            Column(Modifier.padding(start = 48.dp, top = 58.dp)) {
                Pill("NCC-1701-T // Deck 01", L.Sky, size = 12.sp, pad = PaddingValues(horizontal = 12.dp, vertical = 3.dp))
                Row(Modifier.padding(top = 6.dp, start = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf(60 to L.Sky, 18 to L.Lav, 6 to L.Lav, 6 to L.Lav).forEach { (w, c) ->
                        Box(Modifier.size(w.dp, 7.dp).clip(RoundedCornerShape(3.dp)).background(c))
                    }
                }
            }
        }
        Column(Modifier.width(98.dp).padding(start = 6.dp)) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 16.dp))
                    .background(L.Lav).padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                T("STARDATE", lc(10.sp, weight = androidx.compose.ui.text.font.FontWeight.SemiBold))
                // Year.day-of-year from this computer's clock, same as the phone (Dec 20, 2026 = 2026.354).
                var sd by remember { mutableStateOf(stardate()) }
                LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); sd = stardate() } }
                T(sd, lc(22.sp), maxLines = 1)
            }
            Spacer(Modifier.height(5.dp))
            // Tap the version pill to check for an update.
            Box(Modifier.fillMaxWidth().heightIn(min = 26.dp).clip(RoundedCornerShape(50)).background(L.Gold)
                .clickable { vm.checkUpdate() }.padding(vertical = 3.dp), contentAlignment = Alignment.Center) {
                T(vm.versionNote ?: "LCARS v${vm.versionName}", lc(12.sp), maxLines = 1)
            }
            // Always there: lit orange when an update is waiting, otherwise a click checks for one.
            val r = vm.release
            var showVer by remember { mutableStateOf(false) }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 30.dp).clip(RoundedCornerShape(50))
                .background(if (r != null) L.Orange else L.Black)
                .border(2.dp, if (r != null) L.OnFill else L.Orange, RoundedCornerShape(50))
                .combinedClickable(onClick = { vm.updatePressed() }, onLongClick = { showVer = !showVer })
                .padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                T(if (showVer && r != null) r.version.uppercase() else "▲ UPDATE", lc(13.sp, if (r != null) L.OnFill else L.Orange), maxLines = 1)
            }
        }
    }
    Box(Modifier.padding(start = 52.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).fillMaxWidth().height(5.dp)
        .clip(RoundedCornerShape(3.dp)).background(L.Sky))
}

@Composable
fun Rail(vm: BridgeVM, modifier: Modifier) {
    Column(modifier.width(88.dp).fillMaxHeight()) {
        Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(bottomStart = 18.dp)).background(L.Lav))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
            NavButton("Bridge", L.Peach, vm.screen == Screen.BRIDGE) { vm.screen = Screen.BRIDGE }
            NavButton("Crew", L.Sky, vm.screen == Screen.CREW) { vm.screen = Screen.CREW }
            NavButton("Status", L.Lav, vm.screen == Screen.STATUS) { vm.screen = Screen.STATUS }
            NavButton("Log", L.Gold, vm.screen == Screen.LOG) { vm.screen = Screen.LOG }
            NavButton("Setup", L.Tan, vm.screen == Screen.SETUP) { vm.screen = Screen.SETUP }
            Spacer(Modifier.height(6.dp))
            CREW.forEach { o -> RosterMini(vm, o) }
        }
        Uplink(vm)
    }
}

@Composable
private fun NavButton(label: String, color: Color, active: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(44.dp).clickable(onClick = onClick).padding(vertical = 3.dp)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(topEnd = 50.dp, bottomEnd = 50.dp))
            .background(if (active) L.Sky else L.FrameHi).padding(start = 8.dp, bottom = 4.dp),
            contentAlignment = Alignment.BottomStart) {
            T(label.uppercase(), lc(14.sp, if (active) L.OnFill else L.Ink), maxLines = 1)
        }
        // Thin accent bar in the screen's own colour, like the cards in the Captain's reference.
        if (!active) Box(Modifier.padding(vertical = 3.dp).width(4.dp).fillMaxHeight().background(color))
    }
}

@Composable
private fun RosterMini(vm: BridgeVM, o: Officer) {
    val on = vm.direct == o.id && vm.screen == Screen.BRIDGE
    val unread = vm.unread(o.id)
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                .background(if (on) Color(0xFF1A1C28) else Color.Transparent)
                .clickable { vm.openDirect(o.id) }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Badge(o.emblem, o.color, 28.dp, 32.dp)
                if (unread > 0) Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(14.dp)
                    .clip(CircleShape).background(L.Red), contentAlignment = Alignment.Center) {
                    T(if (unread > 9) "9+" else "$unread", lc(8.sp, L.OnFill))
                }
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                T(o.name.uppercase(), lc(12.sp, L.Ink), maxLines = 1)
                T(o.short.uppercase(), lc(9.sp, o.color, androidx.compose.ui.text.font.FontWeight.Normal), maxLines = 1)
                Chip(vm.crew[o.id]?.status, o.color, 7.5.sp)
            }
            if (on) Box(Modifier.width(3.dp).height(36.dp).background(o.color))
        }
        DashRule()
    }
}

@Composable
fun DashRule() {
    Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(12) { Box(Modifier.size(4.dp, 3.dp).background(Color(0xFF23263A))) }
    }
}

/** Uplink meter reflects the real relay link only. */
@Composable
private fun Uplink(vm: BridgeVM) {
    val lit = when (vm.link) { Link.OK -> 5; Link.CONNECTING -> 1; else -> 0 }
    val label = when (vm.link) {
        Link.NONE -> "NO RELAY SET"
        Link.CONNECTING -> "CONNECTING"
        Link.OK -> if (vm.encrypted) "SECURE // LINKED" else "LINKED // OPEN"
        Link.DOWN -> "LINK DOWN"
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp)
            .clip(RoundedCornerShape(bottomStart = 18.dp))
            .background(L.Frame).padding(start = 12.dp, bottom = 5.dp)
            .background(L.Black).padding(6.dp),
    ) {
        T("UPLINK", lc(11.sp, L.Sky))
        Row(Modifier.padding(vertical = 3.dp).fillMaxWidth().height(12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(5) { i ->
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp))
                    .background(if (i < lit) (if (i == 4) L.Sky else L.Lav) else Color(0xFF2A2C3A)))
            }
        }
        T(label, lc(9.sp, if (vm.link == Link.DOWN) L.Red else L.Sky), maxLines = 1)
    }
}

/** LCARS panel for an available update: version, notes, DOWNLOAD AND INSTALL, progress. */
@Composable
fun UpdatePanel(vm: BridgeVM, onRestart: () -> Unit) {
    val r = vm.release ?: return
    val installState by com.usstaylor.bridge.update.Updater.installState.collectAsState()
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(enabled = vm.dlProgress == null) { vm.showUpdate = false },
        contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(20.dp).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, bottomStart = 30.dp))
                .background(L.Frame).padding(start = 14.dp, top = 14.dp, bottom = 14.dp)
                .background(L.Black).clickable(enabled = false) {}.padding(14.dp),
        ) {
            Pill(if (r.sourceSha != null) "Update // ${r.version}" else "Update // v${r.version}", L.Orange, size = 18.sp)
            T("INSTALLED: v${vm.versionName}", lc(12.sp, L.Mute), Modifier.padding(top = 8.dp))
            Column(Modifier.padding(vertical = 10.dp).heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                T(r.notes.ifBlank { "No release notes were published with this version." }, body(14.sp))
            }
            val p = vm.dlProgress
            if (p != null) {
                Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(3.dp)).background(L.Hair)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(p).background(L.Sky))
                }
                T(if (p < 1f) "DOWNLOADING ${(p * 100).toInt()}%" else (installState ?: vm.buildStep ?: "CHECKED // INSTALLING"),
                    lc(12.sp, L.Sky), Modifier.padding(top = 6.dp))
            }
            vm.updateError?.let { T(it.uppercase(), lc(12.sp, L.Red), Modifier.padding(top = 6.dp)) }
            if (!vm.installed && vm.dlProgress == null) T(if (vm.release?.sourceSha != null) "Builds the new version from source on this computer (a few minutes), then replaces this copy. No password needed."
                else if (vm.release?.portable == true) "The new version replaces this copy in place." else "Linux asks for your password to install the new package.",
                body(13.sp, L.Peach), Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.installed) Pill("Restart", L.Gold, Modifier.heightIn(min = 44.dp), size = 16.sp,
                    pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp), onClick = onRestart)
                else Pill("Download and install", L.Orange, Modifier.heightIn(min = 44.dp), size = 16.sp,
                    pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    onClick = if (vm.dlProgress == null) ({ vm.downloadAndInstall() }) else null)
                Pill("Later", L.Lav, Modifier.heightIn(min = 44.dp), size = 16.sp,
                    pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    onClick = { vm.showUpdate = false; vm.clearUpdateError() })
            }
        }
    }
}

/** Stardate as the crew agreed it: year.day-of-year, day padded to 3 digits. */
fun stardate(d: java.time.LocalDate = java.time.LocalDate.now()): String = "%d.%03d".format(d.year, d.dayOfYear)
