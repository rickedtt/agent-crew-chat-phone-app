#!/bin/sh
# One-line install of USS Taylor Bridge for Linux, for the current user only (no sudo).
# Made for Arch/Omarchy, works on any x86-64 Linux with curl and tar:
#   curl -fsSL https://raw.githubusercontent.com/rickedtt/agent-crew-chat-phone-app/main/desktop/packaging/get-taylor-bridge.sh | sh
# Fetches a private Java 21 build kit (kept in ~/.cache/taylor-bridge for later updates), builds the app from
# this repository, and installs it with install.sh (app launcher entry + ~/.local/bin/taylor-bridge).
# The app's UPDATE button runs this same script again when the branch it follows gets new commits.
#   TB_TRACK  branch the installed app follows for updates (default main)
#   TB_REF    commit or branch to build (default: TB_TRACK)
set -eu
REPO=rickedtt/agent-crew-chat-phone-app
TRACK=${TB_TRACK:-main}
REF=${TB_REF:-$TRACK}

say() { printf '\033[38;5;209m== %s\033[0m\n' "$*"; }
[ "$(uname -m)" = x86_64 ] || { echo "This build is for x86-64 only."; exit 1; }
for c in curl tar; do command -v $c >/dev/null 2>&1 || { echo "Needs $c"; exit 1; }; done

cache="${XDG_CACHE_HOME:-$HOME/.cache}/taylor-bridge"
mkdir -p "$cache"
work=$(mktemp -d "${TMPDIR:-/tmp}/taylor-bridge.XXXXXX")
trap 'rm -rf "$work"' EXIT

# Pin the exact commit, so the app knows what it was built from.
case "$REF" in
  [0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f]*) SHA=$REF ;;
  *) SHA=$(curl -fsSL -H "Accept: application/vnd.github.sha" "https://api.github.com/repos/$REPO/commits/$REF" || true) ;;
esac
[ -n "$SHA" ] || SHA=$REF

if [ -n "${TB_JAVA_HOME:-}" ]; then
  JAVA_HOME="$TB_JAVA_HOME"
elif [ -x "$cache/jdk21/bin/jpackage" ]; then
  JAVA_HOME="$cache/jdk21"
else
  say "Fetching Java 21 build kit (Eclipse Temurin)"
  if ! curl -fsSL "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse" -o "$work/jdk.tgz"; then
    jdk_url=$(curl -fsSL "https://api.github.com/repos/adoptium/temurin21-binaries/releases/latest" \
      | grep -o '"browser_download_url": *"[^"]*OpenJDK21U-jdk_x64_linux_hotspot_[^"]*\.tar\.gz"' | head -1 | sed 's/.*"\(https[^"]*\)"/\1/')
    [ -n "$jdk_url" ] || { echo "Could not download Java 21."; exit 1; }
    curl -fsSL "$jdk_url" -o "$work/jdk.tgz"
  fi
  rm -rf "$cache/jdk21.new"; mkdir -p "$cache/jdk21.new"
  tar -xzf "$work/jdk.tgz" -C "$cache/jdk21.new" --strip-components=1
  rm -rf "$cache/jdk21"; mv "$cache/jdk21.new" "$cache/jdk21"
  JAVA_HOME="$cache/jdk21"
fi
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"

say "Fetching source ($TRACK @ $(printf %.7s "$SHA"))"
mkdir -p "$work/src"
curl -fsSL "https://codeload.github.com/$REPO/tar.gz/$SHA" | tar -xz -C "$work/src" --strip-components=1

say "Building (a few minutes)"
cd "$work/src/desktop"
chmod +x gradlew
GRADLE_USER_HOME="$cache/gradle" ./gradlew --no-daemon -q createDistributable -PtbCommit="$SHA" -PtbRef="$TRACK"

say "Installing"
app="$work/src/desktop/build/compose/binaries/main/app/taylor-bridge"
cp packaging/install.sh "$app/install.sh"
sh "$app/install.sh"
say "Done. Open it from the app launcher: USS Taylor Bridge"
