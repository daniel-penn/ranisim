# Ranisim changelog

This is the cumulative record of changes from Carl Burch’s Logisim 2.7.1, SVN revision 246, Git commit `54d2de3`. Entries are newest first. The file format still identifies itself as Logisim 2.7.1.

## 2026-12-20 · Ranisim 1.0.0

- About, the command line, the JAR manifest and installers identify Ranisim as 1.0.0. Circuit files still use the Logisim 2.7.1 source marker and defaults.
- Downloads and launchers now use stable filenames. Debian and RPM packages use epoch 1 so upgrades from earlier builds work despite the lower version number.

## 2026-12-20 · Group toggles and large displays

- Hold a switch for 350 ms and drag across matching rows. Release to turn the range on if any value is off or mixed, or turn it off if every value is on. This replaces copying the first switch. One undo restores the previous values.
- Scale editor controls, sidebar text, icons and rows with the display’s logical resolution, up to twice their original size at 4K. The draggable sidebar keeps its chosen width percentage. Circuit zoom, simulation and the file format are unchanged.

## 2026-12-20 · Junction previews, toggles and undo history

- Removed redundant hover boxes from inspector switches. Only clipped values show a tooltip.
- Show junction dots while routing wires, including Shift routes, floating pastes and moves. Plain crossings stay unmarked. The preview does not change circuit connectivity.
- Two-choice fields in the inspector now show a switch and their current value. Click to flip, or press Space or Enter on a focused value. Hold for 350 ms and drag up or down to copy the starting value to matching editable rows. Release to apply the highlighted range in one undo step. Escape cancels the drag.
- Two-choice selectors in Preferences, simulation options and the analyzer also switch with one click. Longer lists still open as dropdowns.
- Increased both project and drawing undo limits from 64 to 1,000 actions. History stays in memory. These changes preserve the Logisim 2.7.1 circuit format and simulation rules.

## 2026-12-20 · README and installation guide

- Added a visual comparison of gate input entry, a shortcut reference and platform-specific installation instructions to the README. This documentation update leaves the editor, simulator and circuit format unchanged.
- Restored the original README introduction, feature descriptions and packaging instructions while keeping the new layout and installation guide.
- Updated the README with the shorter feature list and redrew the gate comparison using the editors’ grid, toolbar, gate shapes and port spacing. No changes to editing, simulation or circuit compatibility.

## 2026-12-18 · Installer builds and fresh checkouts

- Fixed Windows setup command quoting and silent installation. The optional circuit file association now preserves the previous handler and restores it on uninstall if Ranisim still owns it.
- Package builders refuse to clear a nonempty staging directory. Linux builds detect the bundled native gesture library before choosing a package architecture.
- The stock compatibility build uses the original 2.7.1 commit when the classic branch has no local checkout. The circuit format and editor controls are unchanged.

## 2026-12-17 · Editing focus, floating paste, exact numeric entry, save safety and installers

- **Focus and universal Escape (R021, R022)**: Hovering over the canvas no longer steals keyboard focus from labels, inspectors or search fields; clicking the canvas, choosing a toolbar tool, or pasting/duplicating focuses the canvas deliberately. **Escape** (and any custom **Cancel** shortcut in **Preferences → Shortcuts**) cancels an active ordinary or multi-turn wire drag, selection move or marquee drag, uncommitted floating paste or duplicate (without placing or losing existing objects or adding phantom undo entries), and component placement, returning to the Edit tool once active gestures/carets are cleared while still respecting active label text editors and simulated keyboard input.
- **Floating paste, rotation tracking, and Copy history (R068, R081)**: **Ctrl+V** now starts a grid-snapped floating paste preview centered at the pointer (or viewport center when off-canvas) that tracks pointer movement smoothly without half-grid jitter on slow drags until arrow keys detach it for fine positioning (**R**/**Shift+R** rotate both component placement previews and floating pastes without detaching pointer tracking). Click or **Enter** validates bounds and component collisions before committing in a single undo/redo step; **Escape** cancels cleanly without dirtying the project. **Copy** (`Ctrl+C` or context menu) writes to the clipboard directly without consuming an undo step or clearing the redo stack.
- **Exact numeric keyboard entry (R005–R006)**: Numeric attribute entry on selected components and placement previews (e.g., gate inputs, **Alt+digits** bit width, splitter fan-out, hex constants) no longer races an 800 ms timer or silently replaces prior digits when a multi-digit number exceeds the maximum. Pending digits are shown in a badge beside the component/preview, **Backspace** edits, **Enter** confirms and commits in one undo step (rejecting out-of-range values without changing attributes), and **Escape** cancels. Customized shortcuts and simulated keyboard input stay unaffected, and placement tools clone configurators per tool instance.
- **Save and export safety (R082–R088, R123–R124)**: Saves now write and flush/sync to a sibling temporary file and close cleanly before atomically replacing the target (with a safe backup-swap fallback and explicit recovery paths on failure). XML configuration/transformer errors now propagate as save failures rather than succeeding with partial output, preserving the original file and dirty flag and showing copyable error details. **Save As** recognizes `.circ` case-insensitively, treats closing/canceling the extension prompt as cancel, and shows the final filename and path in overwrite confirmation. Saving commits open canvas label edits while preserving the active tool, selection, and any uncommitted floating paste. **Quit** collects all dirty-project decisions and saves before closing any window so canceling on a later project closes nothing. Image export resolves target extensions before checking overwrites and preflights batch directory collisions with Replace All / Skip Existing / Cancel options.
- **Packaging and tests**: Added reproducible build sources and scripts under `packaging/` for Debian (`.deb`), Fedora/RHEL/openSUSE (`.rpm`), and Windows NSIS (`.exe`) for Ranisim with launcher scripts, icons, Java 8+ dependencies, `.circ` file associations, and clean uninstallers. Added `FocusAndCancelTest`, `PasteAndRepeatTest`, `NumericEntryTest`, and `SaveSafetyTest` to `tests/run.sh`. The `.circ` file format and simulator behavior remain compatible with Logisim 2.7.1.

## 2026-12-17 · Customizable shortcuts and component placement

- Open **Preferences → Shortcuts** to search by action, library or key. Filter for commands, components and tools, or customized entries. Double-click a row to record a binding. Clear or reset one row, or restore all defaults. Reassigning a key requires confirmation and clears its previous assignment.
- Customize menu actions, simulation controls, editor movement and rotation, placement, deletion, wire retraction, pin label directions, toolbar slots, zoom, grid and the modifiers for layout mouse and wheel gestures. Menu labels and toolbar shortcut hints update in open windows.
- Assign a key to a component, tool or named subcircuit. In the focused layout, the key selects the current project's tool and shows its preview at the pointer or viewport center. Move with the mouse or keyboard and click or press **Enter** to place. Component shortcuts start unassigned. A missing library is never imported automatically.
- Existing defaults are preserved. The shortcuts listed below are defaults. Ordinary text editing, simulator input and operating system shortcuts stay separate. Bindings are stored in local preferences and never written to circuit files. Updated English help and added shortcut persistence, conflict and reset tests.

## 2026-12-17 · Placement previews, wire mode switching and panning

- Release **Shift** during a wire drag to keep the route so far and return to a single movable elbow at the current tip. Press Shift again to resume tracing. This works while drawing or retracting, with one undo for the entire drag.
- **Arrow keys** move a new component or floating paste by one square without placing it. **R** and **Shift+R** rotate the preview. Pasted groups rotate together, including their wires. After a keyboard adjustment the preview stays independent of the pointer until **Enter** or a fresh left click places it. **Escape** returns a new component to mouse placement.
- **Shift+arrows** now move placed parts one square without rerouting unselected wires. Selected wires move with the group. Plain arrows continue to respect the keep-connected preference.
- **Middle-button drag** pans the layout and appearance editors in both axes, even on an empty canvas. The view stops at the top and left edges. Panning does not activate tools or change undo history.
- Updated the English help and tests for placement, movement, wire modes and panning. The file format and simulator are unchanged.

## 2026-12-17 · Keyboard movement and pointer zoom

- **Arrows** move the current selection by one grid square in Edit and Select. **Shift+arrows** move five. Each step uses the same conflict checks, wire routing preference and undo history as dragging. The routing worker now exits with the editor.
- **R** and **Shift+R** still rotate selected parts. Arrows set facing during placement and pan when no tool claims them. **Escape** clears a placed selection. **Enter** places a floating paste or duplicate.
- **Ctrl+G** toggles the current editor’s grid. **Ctrl+Shift+0** returns to 100% zoom. Use the platform shortcut modifier on macOS.
- **Ctrl+scroll** zooms around the pointer in layout and appearance. Fractional scroll events retain subpixel offsets, and the painted grid stays aligned with snapping at intermediate zoom levels.
- On Linux, an optional XInput2 bridge handles two-finger touchscreen pinch around the midpoint and touchpad pinch around the cursor. The build includes the native library and its source when supported. Other systems can use pinch when the driver supplies Ctrl+wheel events.
- Added tests for keyboard movement, shortcuts, gesture recognition and anchored zoom. Existing circuit files and simulation behavior are unchanged.

## 2026-12-17 · Project files and original artwork

- The repository includes the UX backlog and numbered Logisim artwork catalog under `docs/`. Entries #130 and #131 show the original macOS app and document icons. Earlier numbers are unchanged.
- The classic build script uses the local `classic-2.7.1` branch and the documentation uses relative paths so the checkout can move. Both JARs can be rebuilt from the repository. The circuit format is unchanged.

## 2026-12-17 · Ranisim branding: header and icon

- Replaced the splash screen and Help → About header graphic (`About.java`, `src/resources/logisim/img/ranisim-header.png`) and the About dialog title (`Ranisim` and its version) with the custom Ranisim header.
- Replaced all website header banners (`www/*/header.png`, `www/*/header.svg`) across all locales (`de`, `el`, `en`, `es`, `pt`, `root`, `ru`).
- Replaced all application icon variants (`src/resources/logisim/img/logisim-icon-{16,20,24,48,64,128}.png`), the website favicon (`www/root/logisim.ico`), and the macOS app/document icons (`scripts/data/Logisim.app/Contents/Resources/LogisimApp.icns`, `LogisimDoc.icns`) with the new multi-input OR gate icon.

## 2026-12-17 · Redo and horizontal scrolling

- Added **Redo** (`Ctrl+Y`, `Cmd+Y` on macOS) to the Edit menu with translations across all bundled locales (`de`, `el`, `en`, `es`, `pt`, `ru`).
- Restores both before- and after-edit selections on undo/redo, preserves original component identity when redoing selection edits (drop, delete, duplicate, paste, translate, cut/copy), and tracks dirty state by revision identity so branching history after a save never falsely marks the file clean and edits do not coalesce across the saved revision.
- Added horizontal canvas scrolling: **Shift+wheel** scrolls horizontally with fractional/subpixel accumulation, X11 horizontal tilt wheel events (buttons 6/7 via AWT buttons 4/5) scroll horizontally in both layout and appearance canvases without activating canvas tools, and **Left** / **Right** (including **Shift+Left** / **Shift+Right**) pan horizontally whenever the focused tool does not consume the arrow key for facing edits.
- Added `HistoryTest`, `HorizontalScrollTest`, and redo checks in `WireRouteTest`.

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
