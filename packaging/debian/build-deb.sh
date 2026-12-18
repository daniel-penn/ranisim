#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ROOT_DIR=$(cd "$SCRIPT_DIR/../.." && pwd)

VERSION="2.7.1"
RELEASE="1"
ARCH="auto"
JAR_PATH="$ROOT_DIR/ranisim-$VERSION.jar"
OUT_DIR="$ROOT_DIR/dist"
STAGE_DIR=""
STAGE_ONLY=0

usage() {
    cat <<'EOF'
Usage: packaging/debian/build-deb.sh [OPTIONS]

Options:
  --jar PATH         Path to ranisim-<version>.jar (default: ranisim-2.7.1.jar)
  --out DIR          Output directory for .deb (default: dist/)
  --version VER      Package version (default: 2.7.1)
  --release REL      Package release (default: 1)
  --arch ARCH        Debian arch or "auto" (default: auto)
  --stage-dir DIR    Explicit staging directory
  --stage-only       Stage package tree without invoking dpkg-deb
  -h, --help         Show this help
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --jar) JAR_PATH=$2; shift 2 ;;
        --out) OUT_DIR=$2; shift 2 ;;
        --version) VERSION=$2; shift 2 ;;
        --release) RELEASE=$2; shift 2 ;;
        --arch) ARCH=$2; shift 2 ;;
        --stage-dir) STAGE_DIR=$2; shift 2 ;;
        --stage-only) STAGE_ONLY=1; shift ;;
        -h|--help) usage; exit 0 ;;
        *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
    esac
done

if [[ ! -f "$JAR_PATH" ]]; then
    echo "Error: JAR file not found at $JAR_PATH. Run 'python3 -B scripts/create-jar.py' first." >&2
    exit 1
fi

if [[ "$ARCH" == "auto" ]]; then
    has_native=0
    if command -v jar >/dev/null 2>&1; then
        if jar tf "$JAR_PATH" 2>/dev/null | grep -x 'native/gestures\.so' >/dev/null; then
            has_native=1
        fi
    elif command -v unzip >/dev/null 2>&1; then
        if unzip -Z1 "$JAR_PATH" 2>/dev/null | grep -x 'native/gestures\.so' >/dev/null; then
            has_native=1
        fi
    fi
    if [[ "$has_native" -eq 1 ]]; then
        if command -v dpkg >/dev/null 2>&1; then
            ARCH=$(dpkg --print-architecture)
        else
            case "$(uname -m)" in
                x86_64) ARCH="amd64" ;;
                aarch64|arm64) ARCH="arm64" ;;
                armv7l) ARCH="armhf" ;;
                i386|i686) ARCH="i386" ;;
                *) ARCH="$(uname -m)" ;;
            esac
        fi
    else
        ARCH="all"
    fi
fi

SOURCE_DATE_EPOCH=${SOURCE_DATE_EPOCH:-$(git -C "$ROOT_DIR" log -1 --format=%ct 2>/dev/null || date +%s)}
export SOURCE_DATE_EPOCH

CLEANUP_STAGE=0
if [[ -z "$STAGE_DIR" ]]; then
    STAGE_DIR=$(mktemp -d)
    if [[ "$STAGE_ONLY" -eq 0 ]]; then
        CLEANUP_STAGE=1
    fi
else
    mkdir -p "$STAGE_DIR"
    if [[ -n "$(ls -A -- "$STAGE_DIR")" ]]; then
        echo "Choose an empty staging directory." >&2
        exit 2
    fi
    STAGE_DIR=$(cd "$STAGE_DIR" && pwd)
fi

cleanup() {
    if [[ "$CLEANUP_STAGE" -eq 1 && -d "$STAGE_DIR" ]]; then
        rm -rf -- "$STAGE_DIR"
    fi
}
trap cleanup EXIT

PKG_ROOT="$STAGE_DIR/ranisim_${VERSION}-${RELEASE}_${ARCH}"
mkdir -p \
    "$PKG_ROOT/DEBIAN" \
    "$PKG_ROOT/usr/bin" \
    "$PKG_ROOT/usr/share/ranisim" \
    "$PKG_ROOT/usr/share/applications" \
    "$PKG_ROOT/usr/share/mime/packages" \
    "$PKG_ROOT/usr/share/doc/ranisim"

sed "s|/usr/share/ranisim/ranisim-2.7.1.jar|/usr/share/ranisim/ranisim-${VERSION}.jar|g" \
    "$ROOT_DIR/packaging/common/ranisim" > "$PKG_ROOT/usr/bin/ranisim"
chmod 0755 "$PKG_ROOT/usr/bin/ranisim"

install -m 0644 "$JAR_PATH" "$PKG_ROOT/usr/share/ranisim/ranisim-${VERSION}.jar"
install -m 0644 "$ROOT_DIR/packaging/common/ranisim.desktop" "$PKG_ROOT/usr/share/applications/ranisim.desktop"
install -m 0644 "$ROOT_DIR/packaging/common/ranisim-mime.xml" "$PKG_ROOT/usr/share/mime/packages/ranisim.xml"

for size in 16 24 48 64 128; do
    icon_dir="$PKG_ROOT/usr/share/icons/hicolor/${size}x${size}/apps"
    mkdir -p "$icon_dir"
    install -m 0644 "$ROOT_DIR/src/resources/logisim/img/logisim-icon-${size}.png" \
        "$icon_dir/ranisim.png"
done

install -m 0644 "$ROOT_DIR/scripts/data/COPYING.TXT" "$PKG_ROOT/usr/share/doc/ranisim/copyright"
install -m 0644 "$ROOT_DIR/README.md" "$PKG_ROOT/usr/share/doc/ranisim/README.md"
install -m 0644 "$ROOT_DIR/CHANGELOG.md" "$PKG_ROOT/usr/share/doc/ranisim/CHANGELOG.md"

INSTALLED_SIZE=$(du -sk "$PKG_ROOT/usr" | awk '{print $1}')
sed -e "s/@VERSION@/${VERSION}/g" \
    -e "s/@RELEASE@/${RELEASE}/g" \
    -e "s/@ARCH@/${ARCH}/g" \
    "$SCRIPT_DIR/control.in" > "$PKG_ROOT/DEBIAN/control"
printf 'Installed-Size: %s\n' "$INSTALLED_SIZE" >> "$PKG_ROOT/DEBIAN/control"
chmod 0644 "$PKG_ROOT/DEBIAN/control"

install -m 0755 "$SCRIPT_DIR/postinst" "$PKG_ROOT/DEBIAN/postinst"
install -m 0755 "$SCRIPT_DIR/postrm" "$PKG_ROOT/DEBIAN/postrm"

find "$PKG_ROOT" -exec touch -h -d "@${SOURCE_DATE_EPOCH}" {} + 2>/dev/null || true

if [[ "$STAGE_ONLY" -eq 1 ]]; then
    echo "Staged Debian package root at: $PKG_ROOT"
    exit 0
fi

if ! command -v dpkg-deb >/dev/null 2>&1; then
    echo "Error: dpkg-deb not found in PATH. Use --stage-only or install dpkg." >&2
    exit 1
fi

mkdir -p "$OUT_DIR"
DEB_FILE="$OUT_DIR/ranisim_${VERSION}-${RELEASE}_${ARCH}.deb"
if dpkg-deb --help 2>&1 | grep -q -- '--root-owner-group'; then
    dpkg-deb --root-owner-group -Zxz --build "$PKG_ROOT" "$DEB_FILE"
elif command -v fakeroot >/dev/null 2>&1; then
    fakeroot dpkg-deb -Zxz --build "$PKG_ROOT" "$DEB_FILE"
else
    dpkg-deb -Zxz --build "$PKG_ROOT" "$DEB_FILE"
fi
echo "Created Debian package: $DEB_FILE"
