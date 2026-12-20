package com.usstaylor.bridge

import com.usstaylor.bridge.update.Updater
import java.io.File
import java.nio.file.Files
import kotlin.test.*

/** The in-place update used on Arch/Omarchy: unpack the new tarball and swap it in for the running copy. */
class PortableUpdateTest {
    @Test fun swapsTheAppFolder() {
        val root = Files.createTempDirectory("tbup").toFile()
        val home = File(root, "taylor-bridge-app").apply { File(this, "bin").mkdirs() }
        File(home, "bin/taylor-bridge").writeText("old")
        // A tarball laid out like the release one: taylor-bridge/bin/taylor-bridge
        val src = File(root, "src/taylor-bridge/bin").apply { mkdirs() }
        File(src, "taylor-bridge").writeText("new")
        val tgz = File(root, "t.tar.gz")
        assertEquals(0, ProcessBuilder("tar", "-czf", tgz.path, "-C", File(root, "src").path, "taylor-bridge").start().waitFor())
        val prev = System.getProperty("jpackage.app-path")
        System.setProperty("jpackage.app-path", File(home, "bin/taylor-bridge").path)
        try {
            Updater.install(tgz, portable = true)
        } finally {
            if (prev == null) System.clearProperty("jpackage.app-path") else System.setProperty("jpackage.app-path", prev)
        }
        assertEquals("new", File(home, "bin/taylor-bridge").readText())
        assertEquals(listOf("src", "t.tar.gz", "taylor-bridge-app"), root.list()!!.sorted())
    }
}
