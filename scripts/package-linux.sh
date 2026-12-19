#!/usr/bin/env bash
# Build a Linux AppImage of the Electron wrapper.
# Usage: scripts/package-linux.sh [version] [x86_64|aarch64]
# Needs: site/circuitjs.html (run ./gradlew makeSite first), node + npm, curl.
set -euo pipefail

VERSION="${1:-0.1.0-beta.1}"
HOST_ARCH="${2:-$(uname -m)}"
case "$HOST_ARCH" in
  x86_64|amd64)  ELECTRON_ARCH=x64;   AI_ARCH=x86_64  ;;
  aarch64|arm64) ELECTRON_ARCH=arm64; AI_ARCH=aarch64 ;;
  *) echo "Unsupported arch: $HOST_ARCH" >&2; exit 1 ;;
esac

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_DIR="$REPO_ROOT/app"
SITE_DIR="$REPO_ROOT/site"
TOOLS_DIR="$REPO_ROOT/.tools"
RELEASE_DIR="$REPO_ROOT/release"
NAME="falstad-vactrol-synth-mod"
APPDIR="$REPO_ROOT/build/AppDir-$AI_ARCH"
OUT="Falstad-Circuit-Simulator-Vactrol-DIY-Synth-Mod-v${VERSION}-linux-${AI_ARCH}.AppImage"

[ -f "$SITE_DIR/circuitjs.html" ] || { echo "site/circuitjs.html missing. Run ./gradlew makeSite first." >&2; exit 1; }

rm -rf "$APP_DIR/war" "$APP_DIR/dist" "$APPDIR"
cp -r "$SITE_DIR" "$APP_DIR/war"

( cd "$APP_DIR" && npm ci && ELECTRON_ARCH="$ELECTRON_ARCH" npm run package:linux )

PKG_DIR="$(find "$APP_DIR/dist" -mindepth 1 -maxdepth 1 -type d | head -n1)"
[ -n "$PKG_DIR" ] || { echo "Electron package directory was not created" >&2; exit 1; }

# --- AppDir -----------------------------------------------------------
mkdir -p "$APPDIR/usr/lib/$NAME"
cp -r "$PKG_DIR/." "$APPDIR/usr/lib/$NAME/"
for n in LICENSE COPYING.txt LICENSING.md MODIFICATIONS.md THIRD_PARTY_NOTICES.md README.md; do
  cp "$REPO_ROOT/$n" "$APPDIR/usr/lib/$NAME/"
done

cp "$REPO_ROOT/war/icon512.png" "$APPDIR/$NAME.png"
cp "$REPO_ROOT/war/icon512.png" "$APPDIR/.DirIcon"

cat > "$APPDIR/$NAME.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=Falstad Circuit Simulator (Vactrol DIY synth mod)
Comment=CircuitJS fork with vactrols, BJT reverse-avalanche and audio export
Exec=$NAME %F
Icon=$NAME
Categories=Education;Electronics;Science;
Terminal=false
DESKTOP

# The AppImage can't ship a SUID chrome-sandbox, so run with --no-sandbox.
cat > "$APPDIR/AppRun" <<'APPRUN'
#!/bin/sh
HERE="$(dirname "$(readlink -f "$0")")"
exec "$HERE/usr/lib/falstad-vactrol-synth-mod/falstad-vactrol-synth-mod" --no-sandbox "$@"
APPRUN
chmod +x "$APPDIR/AppRun"

# --- appimagetool -----------------------------------------------------
mkdir -p "$TOOLS_DIR" "$RELEASE_DIR"
TOOL="$TOOLS_DIR/appimagetool-$AI_ARCH.AppImage"
if [ ! -x "$TOOL" ]; then
  curl -fsSL -o "$TOOL" \
    "https://github.com/AppImage/appimagetool/releases/download/continuous/appimagetool-${AI_ARCH}.AppImage"
  chmod +x "$TOOL"
fi

ARCH="$AI_ARCH" APPIMAGE_EXTRACT_AND_RUN=1 "$TOOL" --no-appstream "$APPDIR" "$RELEASE_DIR/$OUT"

( cd "$RELEASE_DIR" && sha256sum "$OUT" > "SHA256SUMS-linux-$AI_ARCH.txt" )
echo "$RELEASE_DIR/$OUT"
