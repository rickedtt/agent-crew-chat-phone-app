package com.usstaylor.bridge

import android.app.Application
import android.content.Context
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.usstaylor.bridge.data.*
import com.usstaylor.bridge.ui.BridgeApp
import org.junit.Rule
import org.junit.Test

/** Layout checks only. The sample lines here are test fixtures and never ship in the APK. */
class ScreensTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, maxPercentDifference = 0.1)

    private class TestApp(base: Context) : Application() { init { attachBaseContext(base) } }

    private fun vm(seed: Boolean): BridgeVM {
        val vm = BridgeVM(TestApp(paparazzi.context))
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

    private fun shot(v: BridgeVM) = paparazzi.snapshot {
        BridgeApp(v, canInstall = true, onAllowInstalls = {}, onAttach = {}, onVoice = {}, recording = false)
    }

    @Test fun bridgeEmpty() = shot(vm(false))
    @Test fun bridgeSeeded() = shot(vm(true))
    @Test fun directTorres() = shot(vm(true).apply { openDirect("torres") })
    @Test fun crew() = shot(vm(true).apply { screen = Screen.CREW })
    @Test fun status() = shot(vm(false).apply { screen = Screen.STATUS })
    @Test fun log() = shot(vm(true).apply { screen = Screen.LOG })
    @Test fun setup() = shot(vm(false).apply { screen = Screen.SETUP })
}
