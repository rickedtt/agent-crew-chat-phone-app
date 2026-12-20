package com.usstaylor.bridge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.usstaylor.bridge.BridgeVM
import com.usstaylor.bridge.Screen

@Composable
fun BridgeApp(
    vm: BridgeVM,
    canInstall: Boolean,
    onAllowInstalls: () -> Unit,
    onAttach: () -> Unit,
    onVoice: () -> Unit,
    recording: Boolean,
) {
    Box(Modifier.fillMaxSize().background(L.Black).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            Header(vm)
            Row(Modifier.weight(1f).padding(start = 8.dp, end = 8.dp)) {
                Rail(vm, Modifier)
                Spacer(Modifier.width(8.dp))
                val m = Modifier.weight(1f).fillMaxHeight()
                when (vm.screen) {
                    Screen.BRIDGE -> BridgePanel(vm, m)
                    Screen.CREW -> CrewPanel(vm, m)
                    Screen.STATUS -> StatusPanel(vm, m)
                    Screen.LOG -> LogPanel(vm, m)
                    Screen.SETUP -> SetupPanel(vm, m)
                }
            }
            if (vm.screen == Screen.BRIDGE) Dock(vm, onAttach, onVoice, recording)
            else Spacer(Modifier.height(8.dp))
        }
        if (vm.showUpdate) UpdatePanel(vm, canInstall, onAllowInstalls)
    }
}
