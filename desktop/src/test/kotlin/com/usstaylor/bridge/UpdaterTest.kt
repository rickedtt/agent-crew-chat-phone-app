package com.usstaylor.bridge

import com.usstaylor.bridge.update.Updater
import org.json.JSONObject
import kotlin.test.*

class UpdaterTest {
    @Test fun versions() {
        assertTrue(Updater.isNewer("v1.1", "1.0"))
        assertTrue(Updater.isNewer("v1.10", "1.9"))
        assertFalse(Updater.isNewer("v1.0", "1.0"))
    }

    @Test fun picksDebAndItsOwnChecksum() {
        val o = JSONObject("""{"tag_name":"v1.1","body":"notes","assets":[
          {"name":"taylor-bridge-v1.1.apk","browser_download_url":"a","size":1},
          {"name":"taylor-bridge-v1.1.apk.sha256","browser_download_url":"as"},
          {"name":"taylor-bridge_1.1.0_amd64.deb","browser_download_url":"d","size":2},
          {"name":"taylor-bridge_1.1.0_amd64.deb.sha256","browser_download_url":"ds"}]}""")
        val r = Updater.fromRelease(o, portable = false)!!
        assertEquals("d", r.apkUrl); assertEquals("ds", r.shaUrl); assertEquals("1.1", r.version)
    }

    @Test fun androidOnlyReleaseIsSkipped() {
        assertNull(Updater.fromRelease(JSONObject("""{"tag_name":"v1.0","assets":[{"name":"x.apk","browser_download_url":"a"}]}"""), portable = false))
    }

    @Test fun archTakesTheTarball() {
        val o = JSONObject("""{"tag_name":"v1.1","assets":[
          {"name":"taylor-bridge_1.1.0_amd64.deb","browser_download_url":"d"},
          {"name":"taylor-bridge-1.1.0-linux-x64.tar.gz","browser_download_url":"t","size":3},
          {"name":"taylor-bridge-1.1.0-linux-x64.tar.gz.sha256","browser_download_url":"ts"}]}""")
        val r = Updater.fromRelease(o, portable = true)!!
        assertEquals("t", r.apkUrl); assertEquals("ts", r.shaUrl); assertTrue(r.portable)
    }

    @Test fun stardateMatchesThePhone() {
        assertEquals("2026.354", com.usstaylor.bridge.ui.stardate(java.time.LocalDate.of(2026, 12, 20)))
        assertEquals("2027.001", com.usstaylor.bridge.ui.stardate(java.time.LocalDate.of(2027, 1, 1)))
    }

    @Test fun clockIsTwelveHour() {
        val s = com.usstaylor.bridge.data.clock(java.time.LocalDate.now().atTime(22, 42).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        assertEquals("10:42 PM", s)
    }
}
