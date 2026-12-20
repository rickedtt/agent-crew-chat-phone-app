#!/bin/sh
# Builds the Linux release files into build/release:
#   taylor-bridge_<ver>_amd64.deb (+ .sha256)  for Debian, Ubuntu, Mint, Pop!_OS
#   taylor-bridge-<ver>-linux-x64.tar.gz (+ .sha256)  portable, any x86-64 distro: unpack and run bin/taylor-bridge
# jpackage writes the Depends line with the package names of the machine it ran on (Ubuntu 24.04 uses
# libasound2t64 and friends). Each such name gets its older name as an alternative so the .deb also
# installs on Ubuntu 22.04 and Debian 12.
set -eu
cd "$(dirname "$0")/.."
gradle --no-daemon -q packageDeb createDistributable
ver=$(sed -n 's/^val appVersion = "\(.*\)"/\1/p' build.gradle.kts)
out=build/release; rm -rf "$out" build/debfix; mkdir -p "$out"
deb=$(ls build/compose/binaries/main/deb/*.deb)
fakeroot sh -c "
  dpkg-deb -R '$deb' build/debfix
  sed -i -E '/^Depends:/{
    s/(lib[a-z0-9.+-]+)t64\b/\1t64 | \1/g
    s/libjpeg-turbo8\b/libjpeg-turbo8 | libjpeg62-turbo/
  }' build/debfix/DEBIAN/control
  # A missing menu folder must not fail the whole install: the app itself still works.
  sed -i -E 's/^(xdg-desktop-menu .*[^ ])[[:space:]]*$/\1 || true/' build/debfix/DEBIAN/postinst build/debfix/DEBIAN/prerm
  sed -i -e 's/^Name=.*/Name=USS Taylor Bridge/' -e 's/^Categories=.*/Categories=Network;Chat;/' build/debfix/opt/taylor-bridge/lib/*.desktop
  dpkg-deb -Zxz -b build/debfix '$out/taylor-bridge_${ver}_amd64.deb' >/dev/null
"
cp packaging/install.sh build/compose/binaries/main/app/taylor-bridge/install.sh
tar -C build/compose/binaries/main/app -czf "$out/taylor-bridge-${ver}-linux-x64.tar.gz" taylor-bridge
cd "$out"
for f in *.deb *.tar.gz; do sha256sum "$f" > "$f.sha256"; done
ls -la
