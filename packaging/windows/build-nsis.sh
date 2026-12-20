#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ROOT_DIR=$(cd "$SCRIPT_DIR/../.." && pwd)

VERSION="1.0.0"
JAR_PATH="$ROOT_DIR/ranisim.jar"
OUT_DIR="$ROOT_DIR/dist"
STAGE_DIR=""
STAGE_ONLY=0

usage() {
    cat <<'EOF'
Usage: packaging/windows/build-nsis.sh [OPTIONS]

Options:
  --jar PATH         Path to ranisim.jar (default: ranisim.jar)
  --out DIR          Output directory for Setup.exe (default: dist/)
  --version VER      Installer version (default: 1.0.0)
  --stage-dir DIR    Explicit staging directory
  --stage-only       Stage NSIS inputs without invoking makensis
  -h, --help         Show this help
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --jar) JAR_PATH=$2; shift 2 ;;
        --out) OUT_DIR=$2; shift 2 ;;
        --version) VERSION=$2; shift 2 ;;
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

mkdir -p "$STAGE_DIR"
cp "$JAR_PATH" "$STAGE_DIR/ranisim.jar"
cp "$ROOT_DIR/www/root/logisim.ico" "$STAGE_DIR/logisim.ico"
cp "$SCRIPT_DIR/wizard.bmp" "$STAGE_DIR/wizard.bmp"
cp "$SCRIPT_DIR/welcome-header.bmp" "$STAGE_DIR/welcome-header.bmp"
cp "$SCRIPT_DIR/ranisim-launcher.vbs" "$SCRIPT_DIR/ranisim.cmd" "$STAGE_DIR/"
cp "$ROOT_DIR/scripts/data/COPYING.TXT" "$STAGE_DIR/COPYING.TXT"
cp "$ROOT_DIR/README.md" "$STAGE_DIR/README.md"
cp "$ROOT_DIR/CHANGELOG.md" "$STAGE_DIR/CHANGELOG.md"
cp "$SCRIPT_DIR/ranisim.nsi" "$STAGE_DIR/ranisim.nsi"

find "$STAGE_DIR" -exec touch -h -d "@${SOURCE_DATE_EPOCH}" {} + 2>/dev/null || true

if [[ "$STAGE_ONLY" -eq 1 ]]; then
    echo "Staged Windows NSIS inputs at: $STAGE_DIR"
    exit 0
fi

if ! command -v makensis >/dev/null 2>&1; then
    echo "Error: makensis not found in PATH. Use --stage-only or install NSIS." >&2
    exit 1
fi

mkdir -p "$OUT_DIR"
OUT_DIR=$(cd "$OUT_DIR" && pwd)
OUT_EXE="$OUT_DIR/Ranisim-Setup.exe"
makensis -DPRODUCT_VERSION="$VERSION" -DOUT_FILE="$OUT_EXE" "$STAGE_DIR/ranisim.nsi"
echo "Created Windows installer: $OUT_EXE"
