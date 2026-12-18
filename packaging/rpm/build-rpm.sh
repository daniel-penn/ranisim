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
Usage: packaging/rpm/build-rpm.sh [OPTIONS]

Options:
  --jar PATH         Path to ranisim-<version>.jar (default: ranisim-2.7.1.jar)
  --out DIR          Output directory for .rpm (default: dist/)
  --version VER      Package version (default: 2.7.1)
  --release REL      Package release (default: 1)
  --arch ARCH        "auto", "noarch", or target arch (default: auto)
  --stage-dir DIR    Explicit RPM build/staging directory
  --stage-only       Stage RPM spec and source tarball without invoking rpmbuild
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

NOARCH=1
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
        NOARCH=0
        ARCH=$(uname -m)
    else
        NOARCH=1
        ARCH="noarch"
    fi
elif [[ "$ARCH" == "noarch" ]]; then
    NOARCH=1
else
    NOARCH=0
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

RPMTOP="$STAGE_DIR/rpmbuild"
mkdir -p "$RPMTOP"/{BUILD,BUILDROOT,RPMS,SOURCES,SPECS,SRPMS}

SRC_STAGE="$STAGE_DIR/ranisim-$VERSION"
mkdir -p "$SRC_STAGE/packaging/common" "$SRC_STAGE/src/resources/logisim/img"
cp "$JAR_PATH" "$SRC_STAGE/ranisim-${VERSION}.jar"
cp "$ROOT_DIR/scripts/data/COPYING.TXT" "$SRC_STAGE/COPYING.TXT"
cp "$ROOT_DIR/README.md" "$SRC_STAGE/README.md"
cp "$ROOT_DIR/CHANGELOG.md" "$SRC_STAGE/CHANGELOG.md"
cp "$ROOT_DIR/packaging/common/ranisim" "$SRC_STAGE/packaging/common/ranisim"
cp "$ROOT_DIR/packaging/common/ranisim.desktop" "$SRC_STAGE/packaging/common/ranisim.desktop"
cp "$ROOT_DIR/packaging/common/ranisim-mime.xml" "$SRC_STAGE/packaging/common/ranisim-mime.xml"
for size in 16 24 48 64 128; do
    cp "$ROOT_DIR/src/resources/logisim/img/logisim-icon-${size}.png" \
        "$SRC_STAGE/src/resources/logisim/img/logisim-icon-${size}.png"
done

TAR_ARGS=(-C "$STAGE_DIR" -czf "$RPMTOP/SOURCES/ranisim-${VERSION}.tar.gz" "ranisim-${VERSION}")
if tar --help 2>&1 | grep -q -- '--sort'; then
    TAR_ARGS=(--sort=name --mtime="@${SOURCE_DATE_EPOCH}" --owner=0 --group=0 --numeric-owner "${TAR_ARGS[@]}")
fi
tar "${TAR_ARGS[@]}"
cp "$SCRIPT_DIR/ranisim.spec" "$RPMTOP/SPECS/ranisim.spec"

if [[ "$STAGE_ONLY" -eq 1 ]]; then
    echo "Staged RPM build tree at: $RPMTOP"
    exit 0
fi

if ! command -v rpmbuild >/dev/null 2>&1; then
    echo "Error: rpmbuild not found in PATH. Use --stage-only or install rpm-build." >&2
    exit 1
fi

RPM_ARGS=(
    -bb
    --define "_topdir $RPMTOP"
    --define "ranisim_version $VERSION"
    --define "ranisim_release $RELEASE"
    --define "ranisim_noarch $NOARCH"
    --define "source_date_epoch_from_changelog 0"
    --define "clamp_mtime_to_source_date_epoch 1"
    --define "use_source_date_epoch_as_buildtime 1"
)
if [[ "$NOARCH" -eq 0 ]]; then
    RPM_ARGS+=(--target "$ARCH")
fi

rpmbuild "${RPM_ARGS[@]}" "$RPMTOP/SPECS/ranisim.spec"
mkdir -p "$OUT_DIR"
find "$RPMTOP/RPMS" -name '*.rpm' -exec cp -v {} "$OUT_DIR/" \;
