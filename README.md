# Ranisim

Ranisim is a UI-focused fork of Carl Burch’s Logisim 2.7.1. This branch keeps the original circuit format and simulator. See the [cumulative changelog](CHANGELOG.md) for all changes since classic Logisim. The JAR includes the source, help and [GPL license](scripts/data/COPYING.TXT).

## Build and test on Linux

Use Python 3 and a JDK supporting `javac --release 8`. The build was tested with OpenJDK 25. From the repository root run

```sh
python3 -B scripts/create-jar.py
tests/run.sh
java -jar ranisim-2.7.1.jar
```

To also verify the generated circuit with stock Logisim, build `logisim-2.7.1.jar` from the `classic-2.7.1` branch and supply both JARs to the tests.

```sh
scripts/build-logisim.sh
tests/run.sh ranisim-2.7.1.jar logisim-2.7.1.jar
```

## Design notes and assets

- [UX backlog](docs/Ranisim-UX.md) ([HTML view](docs/Ranisim-UX.html))
- [Logisim artwork catalog](docs/logisim-logos.html) and [contact sheet](docs/logisim-logos.png)

## Customize shortcuts

Open **Preferences → Shortcuts**. Search for an action or key, or choose **Components and tools** to browse parts by library. Double-click a row, press a key combination and click **Assign**. **Reassign** transfers an occupied key. **Clear** removes one binding. **Reset** restores its default. **Reset all** also clears component shortcuts.

For example, bind **AND Gate** to **A**. With the layout focused, press **A** to start placement. Move the preview with the pointer or arrows, rotate with **R** and press **Enter** or click to place. The shortcut uses the active project's tool and requires its library to be loaded. Subcircuit bindings apply by circuit name across projects.

Changes apply immediately and persist in application preferences. The controls below show the defaults.

## Keyboard and gesture controls

| Input | Effect |
| --- | --- |
| Arrows / Shift+arrows | Move one grid square. Hold Shift to leave unselected wires in place. |
| R / Shift+R | Rotate clockwise / counterclockwise. Floating groups rotate as a unit. |
| Escape | Cancel active wire/selection drag, floating paste/duplicate, text/poke caret, or return to Edit tool |
| Enter or left click | Confirm a keyboard-positioned component, floating paste, duplicate, or pending numeric entry |
| Middle-button drag | Pan the layout or appearance canvas. |
| Ctrl+G | Toggle the active grid. |
| Ctrl+Shift+0 | Reset the active editor to 100% zoom. |
| Ctrl+scroll | Zoom around the pointer. |
| Pinch | Zoom around two touchscreen contacts or the touchpad cursor. |

Use Command for menu shortcuts on macOS. The layout and appearance editors keep independent zoom levels. Zooming out stops at the canvas origin.

Native Linux pinch uses XInput2 on X11 or XWayland, with touch events from XI 2.2 or touchpad pinch events from XI 2.4. The optional bridge builds for the host architecture with a C compiler, JDK headers and libxcb development files including xinput. The JAR also accepts pinch gestures delivered as Ctrl+wheel events without the bridge. Device and compositor support varies.

## Drawing through multiple bends

In the Edit tool, start on a port or wire. To start on blank canvas use Alt+Shift or select the Wiring tool. **Shift-drag** along the grid and turn wherever you want. Release Shift to keep the route up to the current tip and drag a normal one-elbow wire from there. Press Shift again to resume tracing.

Trace back to retract a new route, or start at an existing endpoint and follow the sections you want to remove. Dashed red marks removal. Turn away to extend the wire in a new direction. Backspace steps back one leg. Escape cancels. Release to apply everything in one undoable edit.

## Editor changes

- New projects using the bundled template start multi-input gates at two inputs. In existing circuits a missing input count still means five. Saved tool settings and custom templates keep their values.
- Type an input count or bit width and press Enter or Tab, or choose from the dropdown. Escape cancels. Changing data width preserves input inversions.
- Press R to turn a part clockwise or Shift+R to turn it counterclockwise before or after placement. Placed parts rotate individually. Arrow keys detach the placement preview from the pointer; adjust it as often as needed before confirming, while R/Shift+R rotate without detaching.
- Zoom in with Ctrl+= or Ctrl+plus and out with Ctrl+minus. Keypad plus and minus work too. On macOS use the platform menu modifier. The layout and appearance editors keep separate zoom levels.
- Poke a wire or select it to read its connected width. An unresolved or conflicting connection shows “Unknown width”. The inspector leaves mixed widths blank.
- Ctrl+0 selects the tenth tool. Delete and Backspace share the project tree’s removal action.
- Redo undone edits with Ctrl+Y (Cmd+Y on macOS).
- Pan horizontally with Shift+mouse wheel, horizontal tilt wheel, or Left/Right arrow keys when the active tool leaves them free.
- Hovering over the canvas no longer steals focus from text fields or the inspector.
- **Ctrl+V** starts a snapped floating paste preview under the pointer or viewport center; **Copy** never alters undo or redo history.
- Type multi-digit attribute numbers (such as `16` inputs or `Alt+8` bits) without a timeout race; press **Enter** to apply in one undo step or **Escape** to cancel.
- Saves stage to a sibling temporary file before atomic replacement, propagate XML errors safely, and never partially close windows when **Quit** is canceled.

## Packaging

See [packaging/README.md](packaging/README.md) for reproducible `.deb`, `.rpm`, and Windows NSIS installer build scripts and clean-uninstall instructions.
