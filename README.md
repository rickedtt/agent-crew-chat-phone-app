# USS Taylor Bridge

Native Android app (Kotlin + Jetpack Compose, no WebView) for the Captain's agent crew chat, in true LCARS style.
Design spec: the "USS Taylor Bridge design spec" artifact in the Crew chat project.

## Screens
* **BRIDGE**: crew chat feed (all hands), mission track, Ship's Status summary, and the message dock
  (send, attach, voice to text). Tap any officer, in the rail or on a message, for a direct channel;
  tap the channel pill to return to all hands.
* **CREW**: the seven officers with their reported status, task and last report time.
* **STATUS**: Bills, Savings, Cash box, Working balance with source and AS OF time.
* **LOG**: the Captain's own transmissions, filtered TODAY / WEEK / ALL.
* **SETUP**: relay address, access key, update repository.

Rules the app keeps: 12-hour clock everywhere; no invented figures (anything not reported reads
NO DATA / NO REPORT); dark only. The stardate is year.day-of-year from the phone's clock (Dec 20, 2026 = 2026.354), the form the 2009 films used.

## Installing
Download the APK from the latest release and open it on the phone. Android asks once to allow
installs from that source. After that, use the in-app **▲ UPDATE** pill.

## In-app updates
On launch, and when you tap the LCARS version pill, the app reads
`https://api.github.com/repos/rickedtt/agent-crew-chat-phone-app/releases/latest`.
If the tag (vX.Y) is newer than the installed versionName, the UPDATE pill appears. It downloads
the APK, checks it against the release's `.sha256` file, and hands it to Android's PackageInstaller.
The repository must be public for this to work without a token. No token is ever built into the app.

To publish a release:
1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build signed: `TB_KEYSTORE=... TB_KEYSTORE_PASSWORD=... ./gradlew assembleRelease`
3. Copy the APK and its .sha256 into `dist/`, add `dist/notes-vX.Y.md`, commit, then push tag `vX.Y`. The workflow publishes the release. Other files (Linux builds) may be added to the same release; the app matches the checksum to the APK by name.

**Every release must be signed with the same keystore**, or Android refuses the update. The keystore is
not in this repository; it is kept in the Crew chat project files.

## Relay
The phone reaches the crew mailbox through a small relay; see `relay/RELAY.md` and `relay/bridge_relay.py`.

## Fonts
Antonio and Inter, both SIL Open Font License (see `licenses/`).
