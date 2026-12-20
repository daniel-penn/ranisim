#!/usr/bin/env bash
# Build classic Logisim 2.7.1 with Python 3 and a JDK supporting --release 8.
set -euo pipefail
root=$(cd -- "$(dirname -- "$0")/.." && pwd)
repo=${1:-"$root"}
dest=$(cd -- "${2:-"$root"}" && pwd)
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
if grep -q "jar_filename = 'ranisim.jar'" "$repo/scripts/create-jar.py"; then
    # Keep building classic Logisim even while the Ranisim branch is active.
    classic=classic-2.7.1
    if ! git -C "$repo" rev-parse --verify --quiet "$classic^{commit}" >/dev/null; then
        classic=54d2de37b489faa7895a0a3dfb4ad1d05a45cb0e
    fi
    git -C "$repo" archive "$classic" scripts src libs notes doc | tar -xf - -C "$tmp"
else
    cp -R "$repo"/{scripts,src,libs,notes,doc} "$tmp/"
fi
cd "$tmp"
sed -i '1s/^\xEF\xBB\xBF//' src/com/cburch/draw/shapes/CurveUtil.java
sed -i "s/'-source', '1.5', '-target', '1.5'/'--release', '8', '-Xlint:-options', '-encoding', 'UTF-8'/" scripts/create-jar.py
python3 scripts/create-jar.py
jarfile=logisim-fragile-2.7.1.jar
run=(timeout 15 java -Djava.awt.headless=true "-Djava.util.prefs.userRoot=$tmp/prefs" -jar "$jarfile")
[[ $("${run[@]}" -version) == 2.7.1 ]]
# Select the self-contained two-bit adder in the bundled verification example.
sed 's/main name="tester"/main name="simple"/' doc/circs/verify.circ > simple.circ
"${run[@]}" simple.circ -tty table > actual.txt
python3 -c '
from pathlib import Path
rows = [line.split() for line in Path("actual.txt").read_text().splitlines()]
expected = [[f"{a:02b}", f"{b:02b}", f"{a+b:03b}"] for b in range(4) for a in range(4)]
if rows != expected:
    raise SystemExit(f"Unexpected simulation output: {rows}")
print("All 16 adder cases passed.")
'
cp "$jarfile" "$dest/logisim-2.7.1.jar"
