package com.usstaylor.bridge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usstaylor.bridge.*
import com.usstaylor.bridge.data.Msg
import com.usstaylor.bridge.data.stamp

@Composable
fun BridgePanel(vm: BridgeVM, modifier: Modifier) {
    Column(modifier) {
        Feed(vm, Modifier.weight(1f))
        MissionTrack(vm)
        StatusMini(vm)
    }
}

@Composable
private fun Feed(vm: BridgeVM, modifier: Modifier) {
    val d = officer(vm.direct)
    val feed = vm.feed()
    val list = rememberLazyListState()
    LaunchedEffect(feed.size, vm.direct) { if (feed.isNotEmpty()) list.scrollToItem(feed.size - 1) }
    Column(
        modifier.fillMaxWidth()
            .border(1.5.dp, L.Hair, RoundedCornerShape(18.dp, 18.dp, 0.dp, 18.dp))
            .padding(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(if (d == null) "Bridge channel // All hands" else "Direct // ${d.name}", d?.color ?: L.Sky,
                Modifier.weight(1f, fill = false).heightIn(min = 30.dp), size = 12.sp,
                pad = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                onClick = { vm.openDirect(null) })
            Spacer(Modifier.weight(0.01f).widthIn(min = 6.dp))
            val (lbl, col) = when {
                vm.link == Link.NONE -> "NO UPLINK" to L.Mute
                vm.link == Link.DOWN -> "LINK DOWN" to L.Red
                vm.encrypted -> "● ENCRYPTED" to L.Sky
                else -> "○ UNENCRYPTED" to L.Peach
            }
            T(lbl, lc(10.sp, col, androidx.compose.ui.text.font.FontWeight.SemiBold), maxLines = 1)
        }
        if (feed.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.Center) {
                T(if (d == null) "NO TRANSMISSIONS YET" else "NO DIRECT TRAFFIC WITH ${d.name.uppercase()}", lc(15.sp, L.Mute))
                val hint = when (vm.link) {
                    Link.NONE -> "No bridge relay is set, so no crew traffic can arrive. Open SETUP to enter the relay address."
                    Link.DOWN -> "The relay is not answering: ${vm.linkError ?: "link failed"}."
                    Link.CONNECTING -> "Connecting to the relay."
                    Link.OK -> "The relay is linked. New messages appear here."
                }
                T(hint, body(13.sp, L.Mute), Modifier.padding(top = 6.dp))
            }
        } else {
            LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
                items(feed, key = { it.id }) { m -> MessageRow(vm, m) }
            }
        }
    }
}

@Composable
private fun MessageRow(vm: BridgeVM, m: Msg) {
    val isCap = m.from == CAPTAIN
    val o = officer(m.from)
    val color = when { isCap -> L.Peach; o != null -> o.color; else -> L.Mute }
    val who = when {
        isCap -> "Captain" + (officer(m.to)?.let { " → ${it.name}" } ?: "")
        o != null -> "${o.name} — ${o.short}"
        else -> m.from
    }
    Row(Modifier.padding(top = 9.dp)) {
        if (isCap) Badge(Emblem.INSIGNIA, L.Peach, 30.dp, 30.dp, RoundedCornerShape(8.dp)) else OfficerBadge(o, m.from, 30.dp)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(who.uppercase(), lc(13.sp, color), Modifier.weight(1f)
                    .then(if (o != null) Modifier.clickable { vm.openDirect(o.id) } else Modifier), maxLines = 1)
                T(stamp(m.time).uppercase(), lc(10.sp, L.Sky, androidx.compose.ui.text.font.FontWeight.SemiBold), maxLines = 1)
            }
            Bubble(m.text, color)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                m.tag?.let { Tag(it, L.Gold) }
                m.attachment?.let { Tag("File: $it", L.Gold) }
                when (m.state) {
                    "QUEUED" -> Tag(if (vm.link == Link.NONE) "Not sent // no relay" else "Queued", L.Peach)
                    "FAILED" -> Box(Modifier.clickable { vm.retry(m.id) }) { Tag("Not sent // click to retry", L.Red) }
                }
            }
        }
    }
}

@Composable
fun Bubble(text: String, color: Color) {
    Column(Modifier.padding(top = 3.dp)) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(12.dp, 12.dp, 12.dp, 4.dp))
                .border(1.dp, color, RoundedCornerShape(12.dp, 12.dp, 12.dp, 4.dp))
                .background(L.Bubble),
        ) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(color))
            T(text, body(14.sp), Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
        }
        Box(Modifier.padding(start = 2.dp, end = 10.dp).fillMaxWidth().height(3.dp)
            .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(color.copy(alpha = 0.85f)))
    }
}

@Composable
fun Tag(text: String, color: Color) {
    Box(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(4.dp)).background(color).padding(horizontal = 6.dp, vertical = 1.dp)) {
        T(text.uppercase(), lc(9.sp), maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissionTrack(vm: BridgeVM) {
    val m = vm.mission
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("MISSION TRACK", lc(12.sp, L.Gold), Modifier.weight(1f))
            T((m?.title ?: if (m == null) "No active mission" else "Active mission").uppercase(),
                lc(9.sp, L.Mute, androidx.compose.ui.text.font.FontWeight.SemiBold), maxLines = 1)
        }
        FlowRow(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            STAGES.forEachIndexed { i, s ->
                val now = m != null && m.stage == i
                val done = m != null && (i in m.done || (m.done.isEmpty() && i < m.stage))
                val later = m != null && !now && !done
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .then(if (now) Modifier.background(s.color) else Modifier.border(1.dp, s.color.copy(alpha = if (later) 0.4f else 1f), RoundedCornerShape(50)))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    T((if (done) "✓ " else "") + s.label.uppercase(),
                        lc(9.sp, if (now) L.Black else s.color.copy(alpha = if (later) 0.4f else 1f)), maxLines = 1)
                }
            }
        }
    }
}

/** Freshness: LIVE only when the relay sent figures within 15 minutes of now. */
fun freshness(vm: BridgeVM): Pair<String, Boolean> {
    val s = vm.status ?: return (if (vm.link == Link.OK) "NO FEED" else "OFFLINE") to false
    val asOf = s.asOf ?: vm.statusFetchedAt
    val fresh = vm.link == Link.OK && System.currentTimeMillis() - asOf < 15 * 60_000
    return (if (fresh) "● LIVE" else "○ STALE") to fresh
}

@Composable
private fun StatusMini(vm: BridgeVM) {
    Column(
        Modifier.padding(top = 8.dp).fillMaxWidth()
            .border(1.5.dp, L.Hair, RoundedCornerShape(14.dp))
            .clickable { vm.screen = Screen.STATUS }
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.offset(x = (-8).dp).clip(SlopeTabShape(12.dp)).background(L.Lav)
                .padding(start = 10.dp, end = 26.dp, top = 4.dp, bottom = 4.dp)) { T("SHIP'S STATUS", lc(13.sp)) }
            Spacer(Modifier.weight(1f))
            val (lbl, live) = freshness(vm)
            if (live) Pill(lbl, L.Sky, size = 10.sp, pad = PaddingValues(horizontal = 8.dp, vertical = 1.dp))
            else OutlinePill(lbl, L.Mute, size = 10.sp)
        }
        listOf(Triple("bills", "Bills", L.Orange), Triple("savings", "Savings", L.Sky), Triple("cashBox", "Cash box", L.Gold)).forEach { (k, label, c) ->
            val r = vm.status?.rows?.get(k)
            Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                T(label.uppercase(), lc(13.sp, c), Modifier.width(62.dp), maxLines = 1)
                Meter(if (r?.value != null) r.fill else null, c, Modifier.weight(1f).height(9.dp))
                Column(Modifier.width(70.dp), horizontalAlignment = Alignment.End) {
                    T(r?.value ?: "NO DATA", lc(13.sp, L.Ink), maxLines = 1)
                    T((r?.sub ?: "—").uppercase(), lc(8.sp, L.Mute, androidx.compose.ui.text.font.FontWeight.Normal), maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun Dock(vm: BridgeVM, onAttach: () -> Unit) {
    val text = vm.draft
    val d = officer(vm.direct)
    val send = { vm.send(text); vm.draft = "" }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 6.dp, top = 8.dp)) {
        Box(Modifier.width(30.dp).height(96.dp).background(L.Orange, ElbowShape(18.dp, 18.dp, 22.dp, 10.dp, roundEnd = false, flipY = true)))
        Column(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50)).background(L.Orange)
                    .padding(start = 4.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(50)).clickable(onClick = onAttach), contentAlignment = Alignment.Center) {
                    T("+", lc(24.sp))
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) T((if (d == null) "Message the Bridge" else "Message ${d.name}").uppercase(), lc(19.sp), maxLines = 1)
                    BasicTextField(
                        value = text, onValueChange = { vm.draft = it },
                        textStyle = body(16.sp, L.Black), cursorBrush = SolidColor(L.Black), maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
                            // Desktop keyboard: Enter sends, Shift+Enter starts a new line.
                            if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter) && !e.isShiftPressed) {
                                if (text.isNotBlank()) send(); true
                            } else false
                        },
                    )
                }
                Row(
                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(50)).border(2.5.dp, L.Black, RoundedCornerShape(50))
                        .clickable(enabled = text.isNotBlank()) { send() }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PaperPlane(Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    T("SEND", lc(15.sp))
                }
            }
            Row(Modifier.padding(top = 6.dp, start = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("Attach", L.Sky, Modifier.heightIn(min = 40.dp), size = 13.sp, pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp), onClick = onAttach)
                Pill("Log", L.Lav, Modifier.heightIn(min = 40.dp), size = 13.sp, pad = PaddingValues(horizontal = 18.dp, vertical = 10.dp), onClick = { vm.screen = Screen.LOG })
                Spacer(Modifier.weight(1f))
                T("ENTER SENDS // SHIFT+ENTER NEW LINE", lc(10.sp, L.Mute, androidx.compose.ui.text.font.FontWeight.Normal), Modifier.padding(end = 8.dp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun PaperPlane(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val k = size.minDimension / 24f
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(2 * k, 12 * k); lineTo(22 * k, 3 * k); lineTo(15 * k, 22 * k); lineTo(11 * k, 13 * k); close()
        }
        drawPath(p, L.Black)
    }
}
