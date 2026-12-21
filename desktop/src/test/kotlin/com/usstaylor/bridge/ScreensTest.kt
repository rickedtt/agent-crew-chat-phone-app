package com.usstaylor.bridge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.loadXmlImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.Composable
import com.usstaylor.bridge.data.*
import com.usstaylor.bridge.ui.BridgeApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.xml.sax.InputSource
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

/** Layout checks only. The sample lines here are test fixtures and never ship in the package. */
class ScreensTest {
    private val out = File("build/snapshots").apply { mkdirs() }

    private fun vm(seed: Boolean): BridgeVM {
        val tmp = Files.createTempDirectory("tb").toFile()
        val vm = BridgeVM(AppDirs(File(tmp, "c"), File(tmp, "d"), File(tmp, "k")))
        if (seed) {
            val t = System.currentTimeMillis()
            vm.messages.clear()
            vm.messages += Msg("1", "riker", ALL, "Test line from the First Officer.", t - 300_000)
            vm.messages += Msg("2", "data", ALL, "Test relay line.", t - 240_000)
            vm.messages += Msg("3", "riker", ALL, "Test question.", t - 200_000, tag = "RE: Cash box")
            vm.messages += Msg("4", "quark", ALL, "Test confirmation.", t - 100_000)
            vm.messages += Msg("5", CAPTAIN, ALL, "Test transmission from the Captain.", t - 50_000)
            vm.messages += Msg("6", "torres", CAPTAIN, "Test direct line.", t - 40_000)
            vm.link = Link.OK
            vm.crew = mapOf("riker" to CrewReport("riker", "ON DUTY", "Test task", t - 600_000),
                "quark" to CrewReport("quark", "OFF DUTY", null, null))
            vm.mission = Mission("Test mission", 3, emptySet())
        }
        return vm
    }

    private fun render(name: String, w: Int, h: Int, scale: Float, content: @Composable () -> Unit) = runBlocking {
        withContext(Dispatchers.Main) {
            val scene = ImageComposeScene(w, h, Density(scale), content = content)
            val img = scene.render(); scene.render(1_000_000_000)
            val png = scene.render(2_000_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes
            scene.close()
            File(out, "$name.png").writeBytes(png)
            assertTrue(png.size > 1000)
        }
    }

    private fun shot(name: String, v: BridgeVM) = render(name, 1040, 1880, 2f) { BridgeApp(v, onAttach = {}, onRestart = {}) }

    @Test fun bridgeEmpty() = shot("bridgeEmpty", vm(false))
    @Test fun bridgeSeeded() = shot("bridgeSeeded", vm(true))
    @Test fun directTorres() = shot("directTorres", vm(true).apply { openDirect("torres") })
    @Test fun crew() = shot("crew", vm(true).apply { screen = Screen.CREW })
    @Test fun status() = shot("status", vm(false).apply { screen = Screen.STATUS })
    @Test fun log() = shot("log", vm(true).apply { screen = Screen.LOG })
    @Test fun setup() = shot("setup", vm(false).apply { screen = Screen.SETUP })

    /** Also produces the 256 px desktop icon used by the .deb (copied to packaging/). */
    @Test fun icon() {
        val v = BridgeVM::class.java.getResourceAsStream("/icon/ic_launcher_fg.xml")!!.use { loadXmlImageVector(InputSource(it), Density(1f)) }
        render("icon", 256, 256, 256f / 108f) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.Black)) {
                Image(rememberVectorPainter(v), null, Modifier.fillMaxSize())
            }
        }
    }
}
