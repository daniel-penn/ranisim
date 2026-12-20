#!/usr/bin/env bash
# Usage: tests/run.sh [Ranisim JAR] [original Logisim 2.7.1 JAR]
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
jarfile=${1:-"$root/ranisim.jar"}
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
javac --release 8 -Xlint:-options -encoding UTF-8 -cp "$jarfile" -d "$tmp" "$root"/tests/*.java
run=(timeout 20 java -Djava.awt.headless=true "-Djava.util.prefs.userRoot=$tmp/prefs")
[[ $("${run[@]}" -jar "$jarfile" -version) == 1.0.0 ]]
for test in com.cburch.logisim.gui.main.ToggleTest EditorTest PlacementTest NudgeTest FocusAndCancelTest PasteAndRepeatTest NumericEntryTest SaveSafetyTest com.cburch.logisim.gui.generic.PinchTest HistoryTest HorizontalScrollTest WireWidthTest WireRouteTest ZoomControlTest; do
    "${run[@]}" -cp "$tmp:$jarfile" "$test"
    echo "$test passed"
done

# Exercise preference loading across separate JVMs.
for phase in write read reset; do
    "${run[@]}" -cp "$tmp:$jarfile" ShortcutTest "$phase"
done
echo "Shortcut customization, persistence and reset passed"

gate_test=com.cburch.logisim.std.gates.GateCompatibilityTest
"${run[@]}" -cp "$tmp:$jarfile" "$gate_test" "$tmp/gates.circ"
echo "Gate compatibility and polarity passed"
grep -q 'source="2.7.1"' "$tmp/gates.circ"
if [[ $# -ge 2 ]]; then
    "${run[@]}" -cp "$tmp:$2" "$gate_test" "$tmp/gates.circ" read
    echo "Original Logisim gate import passed"
fi

sed 's/main name="tester"/main name="simple"/' "$root/doc/circs/verify.circ" > "$tmp/simple.circ"
"${run[@]}" -jar "$jarfile" "$tmp/simple.circ" -tty table > "$tmp/actual"
python3 -c '
from pathlib import Path
import sys
rows = [line.split() for line in Path(sys.argv[1]).read_text().splitlines()]
expected = [[f"{a:02b}", f"{b:02b}", f"{a+b:03b}"] for b in range(4) for a in range(4)]
if rows != expected:
    raise SystemExit(f"Unexpected simulation output: {rows}")
print("All 16 adder cases passed")
' "$tmp/actual"
