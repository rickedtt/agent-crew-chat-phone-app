#!/bin/sh
# One-line install of USS Taylor Bridge for Linux, for the current user only (no sudo).
# Made for Arch/Omarchy, works on any x86-64 Linux with curl and tar:
#   curl -fsSL https://raw.githubusercontent.com/rickedtt/agent-crew-chat-phone-app/<branch>/desktop/packaging/get-taylor-bridge.sh | sh
# It fetches a private Java 21 build kit into a temp folder, builds the app from this repository,
# installs it with install.sh (app menu launcher + ~/.local/bin/taylor-bridge), then removes the temp folder.
set -eu
REPO=rickedtt/agent-crew-chat-phone-app
REF=${TB_REF:-claude/project-thread-dp08cd}

say() { printf '\033[38;5;209m== %s\033[0m\n' "$*"; }
[ "$(uname -m)" = x86_64 ] || { echo "This build is for x86-64 only."; exit 1; }
for c in curl tar; do command -v $c >/dev/null 2>&1 || { echo "Needs $c"; exit 1; }; done

work=$(mktemp -d "${TMPDIR:-/tmp}/taylor-bridge.XXXXXX")
trap 'rm -rf "$work"' EXIT

if [ -n "${TB_JAVA_HOME:-}" ]; then
  export JAVA_HOME="$TB_JAVA_HOME"
else
  say "Fetching Java 21 build kit (Eclipse Temurin)"
  mkdir -p "$work/jdk"
  if ! curl -fsSL "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse" -o "$work/jdk.tgz"; then
    jdk_url=$(curl -fsSL "https://api.github.com/repos/adoptium/temurin21-binaries/releases/latest" \
      | grep -o '"browser_download_url": *"[^"]*OpenJDK21U-jdk_x64_linux_hotspot_[^"]*\.tar\.gz"' | head -1 | sed 's/.*"\(https[^"]*\)"/\1/')
    [ -n "$jdk_url" ] || { echo "Could not download Java 21."; exit 1; }
    curl -fsSL "$jdk_url" -o "$work/jdk.tgz"
  fi
  tar -xzf "$work/jdk.tgz" -C "$work/jdk" --strip-components=1
  rm -f "$work/jdk.tgz"
  export JAVA_HOME="$work/jdk"
fi
export PATH="$JAVA_HOME/bin:$PATH"

say "Fetching USS Taylor Bridge source ($REF)"
mkdir -p "$work/src"
curl -fsSL "https://codeload.github.com/$REPO/tar.gz/$REF" | tar -xz -C "$work/src" --strip-components=1

say "Building (first build takes a few minutes)"
cd "$work/src/desktop"
chmod +x gradlew
GRADLE_USER_HOME="$work/gradle" ./gradlew --no-daemon -q createDistributable

say "Installing"
app="$work/src/desktop/build/compose/binaries/main/app/taylor-bridge"
cp packaging/install.sh "$app/install.sh"
sh "$app/install.sh"
say "Done. Open it from the app launcher: USS Taylor Bridge"
