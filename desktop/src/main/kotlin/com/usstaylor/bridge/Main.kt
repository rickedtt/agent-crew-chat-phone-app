package com.usstaylor.bridge

import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.loadXmlImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.usstaylor.bridge.ui.BridgeApp
import org.xml.sax.InputSource
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import kotlin.system.exitProcess

fun main() = application {
    val vm = androidx.compose.runtime.remember { BridgeVM() }
    val icon = androidx.compose.runtime.remember {
        BridgeVM::class.java.getResourceAsStream("/icon/ic_launcher_fg.xml")!!.use { loadXmlImageVector(InputSource(it), Density(1f)) }
    }
    val quit = { vm.close(); exitApplication() }
    Window(
        onCloseRequest = quit,
        title = "USS Taylor Bridge",
        icon = rememberVectorPainter(icon),
        state = rememberWindowState(size = DpSize(520.dp, 940.dp)),
        onPreviewKeyEvent = { e ->
            // Escape plays the part of Android's Back: close the update panel, then return to the Bridge, then to all hands.
            if (e.type == KeyEventType.KeyDown && e.key == Key.Escape &&
                (vm.showUpdate || vm.screen != Screen.BRIDGE || vm.direct != null)) {
                when {
                    vm.showUpdate -> vm.showUpdate = false
                    vm.screen != Screen.BRIDGE -> vm.screen = Screen.BRIDGE
                    else -> vm.openDirect(null)
                }
                true
            } else if (e.type == KeyEventType.KeyDown && e.key == Key.F5) { vm.refresh(); true } else false
        },
    ) {
        window.minimumSize = java.awt.Dimension(400, 640)
        BridgeApp(
            vm = vm,
            onAttach = {
                val d = FileDialog(window as Frame, "Attach a file", FileDialog.LOAD)
                d.isVisible = true
                val f = d.files.firstOrNull()
                if (f != null) vm.sendAttachment(f)
            },
            onRestart = { restart(); quit() },
        )
    }
}

/** Starts a fresh copy of the installed app, so the new version is the one running. */
private fun restart() {
    val installed = System.getProperty("jpackage.app-path")?.let(::File) ?: File("/opt/taylor-bridge/bin/taylor-bridge")
    val cmd = ProcessHandle.current().info().command().orElse(null)
    runCatching {
        if (installed.canExecute()) ProcessBuilder(installed.path).start()
        else if (cmd != null) ProcessBuilder(cmd, "-cp", System.getProperty("java.class.path"), "com.usstaylor.bridge.MainKt").start()
    }
}
