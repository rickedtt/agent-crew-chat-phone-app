# USS Taylor Bridge for Linux

Native Linux desktop edition of the Bridge app (Kotlin + Compose for Desktop, no WebView). Same LCARS
screens as the Android app: BRIDGE, CREW, STATUS, LOG, SETUP, with all-hands and direct channels, the
Mission Track, the 12-hour clock, NO DATA instead of guessed figures, and the same relay protocol
(`../relay/RELAY.md`).

## Installing
* **Debian, Ubuntu, Mint, Pop!_OS:** download `taylor-bridge_X.Y.Z_amd64.deb` from the latest release and run
  `sudo apt install ./taylor-bridge_X.Y.Z_amd64.deb`. It appears in the app menu as *USS Taylor Bridge*
  and installs to `/opt/taylor-bridge`.
* **Arch, Omarchy, Fedora or any other x86-64 distro:** unpack `taylor-bridge-X.Y.Z-linux-x64.tar.gz` and run
  `./taylor-bridge/install.sh`. No root needed: it installs to `~/.local/share/taylor-bridge-app`, adds
  `taylor-bridge` to `~/.local/bin` and an app-menu launcher (it shows in the Omarchy/walker launcher).

The Java runtime is bundled; nothing else needs installing.

## Desktop differences from the phone
* **Escape** works as Back; **F5** polls the relay now.
* **Enter** sends; **Shift+Enter** starts a new line.
* ATTACH opens the file picker (8 MB limit, as on the phone).
* No VOICE pill: Linux has no built-in speech recogniser to hand off to.
* Settings live in `~/.config/taylor-bridge/settings.json` (owner-only), chat history in
  `~/.local/share/taylor-bridge/`.

## Updates
The **▲ UPDATE** pill is always in the header, under the version. It lights orange when an update is
waiting; otherwise a click checks right away (the app also checks at launch and every 30 minutes).

**Copies installed with the one-line installer (Omarchy/Arch):**
`curl -fsSL https://raw.githubusercontent.com/rickedtt/agent-crew-chat-phone-app/main/desktop/packaging/get-taylor-bridge.sh | sh`
These follow a branch (main by default). When it has a newer commit than the one the app was built
from, UPDATE rebuilds and reinstalls from that commit for this user, no password and no GitHub release
needed, then offers RESTART. The build log is in `~/.cache/taylor-bridge/updates/update.log`.

**Packaged copies (.deb, release tarball):**
The UPDATE pill reads the releases of the repository set under SETUP and offers the newest
non-prerelease that carries a Linux package. A .deb install in /opt takes the `.deb` (installed with
`pkexec dpkg -i`, the desktop's own password prompt); every other install takes the tarball and swaps
it in place, no password. Either way the file is checked against `<file>.sha256` from the same release,
then RESTART is offered.

The stardate is year.day-of-year from the computer's clock (Dec 20, 2026 = 2026.354), same as the phone.

Release order note: on release v1.1 only, upload the Linux files before the APK's `.sha256`, because
the Android v1.0 updater takes the last `.sha256` it finds.

## Building a release
Needs JDK 21 (with jpackage), Gradle, `dpkg-deb` and `fakeroot`.

1. Raise `appVersion` and `displayVersion` in `build.gradle.kts` (keep in step with the Android versionName).
2. Run `packaging/release.sh`. Files land in `build/release/`: the .deb, the .tar.gz and a `.sha256` for each.
3. Attach all four to the GitHub release `vX.Y`, next to the APK.

`./gradlew test` (or `gradle test`) renders every screen to `build/snapshots/` and checks the updater.
