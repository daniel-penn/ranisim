# Ranisim changelog

This is the cumulative record of changes from Carl Burch’s Logisim 2.7.1, SVN revision 246, Git commit `54d2de3`. Entries are newest first. The file format still identifies itself as Logisim 2.7.1.

## 2026-12-17 · Multi-bend wiring

- Hold **Shift** while starting a wire or press it during a drag. Trace as many horizontal and vertical legs as needed in the Edit or Wiring tool. Shift can be released once routing has started. Ordinary dragging keeps the classic one-elbow behavior.
- Trace back over the new route to shorten it, or press **Backspace** to undo the latest leg. Returning along the route to its start leaves the circuit unchanged.
- Start at an existing wire endpoint and follow the wire to retract it through bends. Dashed red sections will be removed. Turn away at any point to draw a new extension. Other branches and crossing wires stay in place.
- Release the mouse to commit the entire change. **Escape** discards the preview and **Ctrl+Z** undoes a completed route in one step. Saved routes use standard Logisim wire segments.
- Wire propagation now takes the circuit’s read lock so a large routing change or undo cannot modify the wire set during connectivity calculation.
- Added routing regression tests, updated the English tooltips and bundled help, and included this cumulative changelog in the repository and executable JAR.

## 2026-12-17 · First Ranisim build · 99857a2

### Editing and navigation

- The bundled new-project template presets AND, OR, NAND, NOR, XOR, XNOR and both parity gates to two inputs. The toolbar presets match. Existing files with omitted input counts still load with five inputs. Custom templates retain their own defaults.
- Bounded integer and bit-width dropdowns also accept exact typed numbers. Enter and Tab commit the whole value, Escape cancels, and invalid choices are rejected. Parsing an integer outside the 32-bit range no longer wraps to a legal value.
- Changing a gate’s data width preserves input inversions, including on 32-input gates.
- **R** rotates a placement preview or selected parts clockwise. **Shift+R** rotates counterclockwise. Each part turns in place. Arrow keys set an absolute facing. Facing edits skip wires and read-only attributes, respect circuit ownership and support undo.
- The Poke tool shows the connected bit width beside wire values. Wire-only selections show a read-only width in the inspector. Conflicting and unresolved widths show “Unknown width”. Mixed widths leave the field blank. Derived widths are never saved.
- The layout and appearance editors accept the platform shortcut modifier with +, =, − and the keypad equivalents. Each uses its own zoom steps. Disabled or missing zoom models are handled safely. Nonpositive and nonfinite zoom levels are rejected. Scroll increments stay positive and page scrolling uses the requested axis.
- The platform shortcut modifier with 0 now selects the tenth toolbar tool. Delete shares Backspace’s removal action in the project tree.

### Build and verification

- Renamed the main window and executable JAR to Ranisim. Kept classic component identifiers, version metadata and file defaults.
- Updated the Python build scripts for modern Python and JDKs. The compiler now targets Java 8 with UTF-8 sources. Removed a stray byte-order mark from CurveUtil.java.
- Added build instructions, ignored generated JARs and Python caches, and added tests for numeric input, rotation, wire widths, zoom, gate compatibility and the 16 two-bit adder cases. The optional interoperability check opens a generated project with stock Logisim.
