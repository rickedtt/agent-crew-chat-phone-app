import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.2.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
    id("org.jetbrains.compose") version "1.9.3"
}

// Keep in step with the Android app's versionName; the Update button compares against it.
val appVersion = "1.3.0"
val displayVersion = "1.3"
// GitHub repository (OWNER/REPO) the Update button checks. Can be changed inside the app under SETUP.
val updateRepo: String = (project.findProperty("updateRepo") as String?) ?: "rickedtt/agent-crew-chat-phone-app"

kotlin { jvmToolchain(21) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.foundation)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("org.json:json:20250517")
    testImplementation(kotlin("test"))
    testImplementation(compose.desktop.uiTestJUnit4)
}

// Version and update repo are baked in as a resource (the desktop equivalent of BuildConfig).
// Commit and branch for source updates: set by get-taylor-bridge.sh (-PtbCommit, -PtbRef), else read from git.
val tbCommit: String = (project.findProperty("tbCommit") as String?) ?: runCatching {
    providers.exec { commandLine("git", "rev-parse", "HEAD"); isIgnoreExitValue = true }.standardOutput.asText.get().trim()
}.getOrDefault("")
val tbRef: String = (project.findProperty("tbRef") as String?) ?: "main"

val genBuildInfo by tasks.registering {
    val out = layout.buildDirectory.dir("generated/buildinfo")
    inputs.property("v", displayVersion); inputs.property("r", updateRepo)
    inputs.property("c", tbCommit); inputs.property("f", tbRef)
    outputs.dir(out)
    doLast {
        val f = out.get().file("buildinfo.properties").asFile
        f.parentFile.mkdirs()
        f.writeText("version=$displayVersion\nrepo=$updateRepo\ncommit=$tbCommit\nref=$tbRef\n")
    }
}
sourceSets.main { resources.srcDir(genBuildInfo) }

compose.desktop {
    application {
        mainClass = "com.usstaylor.bridge.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Deb)
            packageName = "taylor-bridge"
            packageVersion = appVersion
            description = "USS Taylor Bridge: LCARS crew chat"
            vendor = "USS Taylor"
            modules("java.net.http", "java.prefs", "jdk.crypto.ec", "jdk.unsupported")
            linux {
                packageName = "taylor-bridge"
                debMaintainer = "uss-taylor@users.noreply.github.com"
                menuGroup = "Network;Chat"
                appCategory = "net"
                shortcut = true
                iconFile.set(project.file("packaging/taylor-bridge.png"))
            }
        }
        buildTypes.release.proguard { isEnabled.set(false) }
    }
}
