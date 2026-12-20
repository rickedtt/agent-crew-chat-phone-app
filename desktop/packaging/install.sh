#!/bin/sh
# USS Taylor Bridge: install for this user only, no root needed. For Arch/Omarchy, Fedora, or any x86-64 Linux.
# Run it from the unpacked folder:  ./taylor-bridge/install.sh
# Installs to ~/.local/share/taylor-bridge-app, adds `taylor-bridge` to ~/.local/bin and an app-menu launcher.
# The in-app UPDATE button keeps this copy current after that.
set -eu
src=$(cd "$(dirname "$0")" && pwd)
data=${XDG_DATA_HOME:-$HOME/.local/share}
dest="$data/taylor-bridge-app"
bindir="$HOME/.local/bin"

if [ "$src" != "$dest" ]; then
  mkdir -p "$data"
  rm -rf "$dest.new"
  cp -a "$src" "$dest.new"
  rm -rf "$dest"
  mv "$dest.new" "$dest"
fi

mkdir -p "$bindir" "$data/applications" "$data/icons/hicolor/256x256/apps"
ln -sf "$dest/bin/taylor-bridge" "$bindir/taylor-bridge"
cp "$dest/lib/taylor-bridge.png" "$data/icons/hicolor/256x256/apps/taylor-bridge.png"
cat > "$data/applications/taylor-bridge.desktop" <<DESK
[Desktop Entry]
Type=Application
Name=USS Taylor Bridge
GenericName=Crew chat
Comment=LCARS bridge for the agent crew chat
Exec=$dest/bin/taylor-bridge
Icon=taylor-bridge
Terminal=false
Categories=Network;Chat;
StartupWMClass=com-usstaylor-bridge-MainKt
DESK
command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$data/applications" >/dev/null 2>&1 || true
command -v gtk-update-icon-cache >/dev/null 2>&1 && gtk-update-icon-cache -q "$data/icons/hicolor" >/dev/null 2>&1 || true

# The bundled Java needs a few X11 libraries (it runs through XWayland on Hyprland/Omarchy).
missing=""
for lib in libX11.so.6 libXext.so.6 libXi.so.6 libXrender.so.1 libXtst.so.6 libfreetype.so.6 libfontconfig.so.1 libGL.so.1; do
  ldconfig -p 2>/dev/null | grep -q "$lib" || missing="$missing $lib"
done
if [ -n "$missing" ]; then
  echo "Missing system libraries:$missing"
  if command -v pacman >/dev/null 2>&1; then
    echo "Install them with: sudo pacman -S --needed libx11 libxext libxi libxrender libxtst freetype2 fontconfig libglvnd"
  fi
fi

echo "Installed USS Taylor Bridge to $dest"
echo "Launch it from the app menu, or run: taylor-bridge"
