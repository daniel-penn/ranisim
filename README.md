<p align="center">
  <img src="src/resources/logisim/img/ranisim-header.png" width="454" alt="Ranisim — a graphical tool for designing and simulating logic circuits">
</p>

<h1 align="center">Ranisim</h1>

<p align="center">
  <a href="#installation"><strong>Installation</strong></a> &nbsp; · &nbsp;
  <a href="#shortcuts"><strong>Shortcuts</strong></a> &nbsp; · &nbsp;
  <a href="CHANGELOG.md"><strong>Changelog</strong></a>
</p>

Ranisim is a completely backwards-compatible, UI-focused fork of Carl Burch’s Logisim 2.7.1. Its main purpose is to add all the UI features you'd really just expect to be there. This branch keeps the original circuit format and simulator. See the [cumulative changelog](CHANGELOG.md) for all changes since classic Logisim. The JAR includes the source, help and [GPL license](scripts/data/COPYING.TXT).

## Core Features

### Editing and wiring

- Hold <kbd>Shift</kbd> while dragging a wire to draw as many bends as you like. Trace back to retract it, even from the end of an existing wire. Release Shift to return to a single elbow. One undo covers the entire route.
- <kbd>Ctrl+V</kbd> starts a snapped floating paste preview under the pointer or viewport center. Copy no longer alters undo history.
- Move selected parts one grid square with the arrow keys. Hold <kbd>Shift</kbd> to leave unselected wires behind.
- Press <kbd>R</kbd> to turn a part clockwise or <kbd>Shift+R</kbd> to turn it counterclockwise before or after placement. Placed parts rotate individually. Arrow keys detach the placement preview from the pointer; adjust it as often as needed before confirming, while <kbd>R</kbd>/<kbd>Shift+R</kbd> rotate without detaching.
- Rotate a floating paste as a group, wires included. Click or press <kbd>Enter</kbd> to place it. <kbd>Escape</kbd> cancels the paste, placement or current drag.
- [Assign shortcuts](#shortcuts) to individual components, tools and subcircuits in **Preferences → Shortcuts**.
- Redo undone edits with <kbd>Ctrl+Y</kbd> (<kbd>Cmd+Y</kbd> on macOS).
- Poke a wire or select it to read its connected width.

### Gates and attributes

- New projects using the bundled template start multi-input gates at two inputs. In existing circuits a missing input count still means five. Saved tool settings and custom templates keep their values.
- Type an input count or bit width and press <kbd>Enter</kbd> or <kbd>Tab</kbd>, or choose from the dropdown. <kbd>Escape</kbd> cancels. Changing data width preserves input inversions.
- Type multi-digit attribute numbers (such as `16` inputs or `Alt+8` bits) without a timeout race.

<p align="center"><em>Pressing <kbd>2</kbd> with five inputs selected</em></p>

<p align="center">
  <img src="docs/readme/gates.svg" width="880" alt="Pressing 2 in the input field can give an AND gate 20 inputs in Logisim 2.7.1. Ranisim gives it 2.">
</p>

### Navigation and shortcuts

- Zoom in with <kbd>Ctrl+plus</kbd> and out with <kbd>Ctrl+minus</kbd>.
- Pinch or hold <kbd>Ctrl</kbd> and scroll to zoom around the pointer. Drag with the middle mouse button to pan without changing tools.
- Pan horizontally with <kbd>Shift</kbd>+mouse wheel, horizontal tilt wheel, or Left/Right arrow keys.
- <kbd>Ctrl+0</kbd> selects the 10th tool instead of the 11th.
- Hovering over the canvas no longer steals focus from text fields or the inspector.

<details>
<summary><strong>More editing and save fixes</strong></summary>

- On the canvas, Backspace edits a pending number, Enter applies it in one undo step and Escape cancels.
- Delete and Backspace both work in the project tree. The layout and appearance editors keep independent zoom levels.
- Ranisim finishes writing a temporary file before replacing the previous save. Saving preserves the selection and leaves a floating paste unplaced.
- Canceling Quit keeps all project windows open. Image export checks the final filenames for conflicts before writing, even for a batch of circuits.

</details>

## Installation

You’ll need a **desktop Java runtime, version 8 or newer**. Check [GitHub Releases](https://github.com/daniel-penn/ranisim/releases) for installers and the standalone JAR. Until the first release is published, [build from source](#build-from-source).

### Windows

Run `Ranisim-2.7.1-Setup.exe`, then press the **Windows key**, type **Ranisim** and press **Enter**. Setup offers a desktop shortcut and an optional association for `.circ` files.

### Linux

Open a terminal in the directory containing the downloaded package. Run the command for your distribution.

**Debian, Ubuntu and Linux Mint** (amd64)

```sh
sudo apt install ./ranisim_2.7.1-1_amd64.deb
```

**Fedora** (x86_64)

```sh
sudo dnf install ./ranisim-2.7.1-1.fc45.x86_64.rpm
```

Both packages install the **Ranisim** app and icon. Press <kbd>Meta</kbd> and search for **Ranisim** in your application launcher, or run `ranisim` from a terminal.

### macOS and other platforms

Run the standalone JAR from its download directory. This also works on Windows and Linux.

```sh
java -jar ranisim-2.7.1.jar
```

## Shortcuts

Try giving the AND gate its own key.

1. Open **Preferences → Shortcuts** and search for **AND Gate**.
2. Double-click its row, press <kbd>A</kbd> and click **Assign**.
3. Return to the canvas and press <kbd>A</kbd>. An AND gate appears under the pointer, ready to place.

If a key is taken, **Reassign** moves it to the new action. **Clear** removes a binding and **Reset** restores its default. Changes apply immediately and stay in your local preferences. Component shortcuts use the active project’s loaded libraries. Subcircuit shortcuts match by name.

<details>
<summary><strong>Default keyboard and mouse controls</strong></summary>

Use <kbd>Cmd</kbd> for menu shortcuts on macOS. You can also customize mouse and wheel modifiers in **Preferences → Shortcuts**.

| Control | Action |
| --- | --- |
| <kbd>R</kbd> / <kbd>Shift</kbd>+<kbd>R</kbd> | Rotate clockwise / counterclockwise. Placed parts turn individually. A floating group turns as a unit. |
| Arrow keys / <kbd>Shift</kbd> + arrows | Move one square. Plain arrows respect the keep-connected preference. Shift leaves unselected wires behind. |
| <kbd>Ctrl</kbd>+<kbd>V</kbd> / <kbd>Ctrl</kbd>+<kbd>D</kbd> | Paste / duplicate. |
| <kbd>Enter</kbd> or left click | Place the preview. |
| <kbd>Esc</kbd> | Cancel the current edit or gesture, or return to the Edit tool. |
| <kbd>Ctrl</kbd>+<kbd>Z</kbd> / <kbd>Ctrl</kbd>+<kbd>Y</kbd> | Undo / redo. |
| <kbd>Delete</kbd> or <kbd>Backspace</kbd> | Remove the selection in Edit or Select, or remove a circuit in the project tree. |
| <kbd>Shift</kbd> + drag while wiring | Trace or retract a route. Dashed red sections will be removed. |
| <kbd>Alt</kbd>+<kbd>Shift</kbd> + drag | Start a multi-bend wire on empty canvas with the Edit tool. |
| <kbd>Backspace</kbd> while tracing | Retract the last leg of the wire. |
| Middle-button drag | Pan in any direction. |
| <kbd>Shift</kbd> + scroll or wheel tilt | Pan horizontally. Left and right arrows also pan when the active tool leaves them free. |
| <kbd>Ctrl</kbd>+<kbd>+</kbd> / <kbd>Ctrl</kbd>+<kbd>−</kbd> | Zoom in / out. Equals and keypad plus and minus also work with Ctrl. |
| <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>0</kbd> | Return to 100% zoom. |
| <kbd>Ctrl</kbd>+<kbd>G</kbd> | Toggle the grid. |
| <kbd>Ctrl</kbd>+<kbd>1</kbd> through <kbd>9</kbd>, then <kbd>Ctrl</kbd>+<kbd>0</kbd> | Select toolbar tools one through ten. |

</details>

## Build from source

On Linux, install Git, Python 3 and a JDK that supports `javac --release 8`. The build has been tested with OpenJDK 25.

```sh
git clone https://github.com/daniel-penn/ranisim.git
cd ranisim
python3 -B scripts/create-jar.py
java -jar ranisim-2.7.1.jar
```

For native pinch gestures on Linux under X11 or XWayland, install a C compiler, JDK headers and the libxcb development files including XInput before building. Pinch also works on systems that translate it to Ctrl+scroll. Support varies by device and desktop.

<details>
<summary><strong>Run the regression and compatibility tests</strong></summary>

Run `tests/run.sh` from the repository root after building. To also check that original Logisim can open a circuit generated by Ranisim, build the classic JAR and run the suite with both versions.

```sh
scripts/build-logisim.sh
tests/run.sh ranisim-2.7.1.jar logisim-2.7.1.jar
```

</details>

## Packaging

See [packaging/README.md](packaging/README.md) for reproducible `.deb`, `.rpm`, and Windows NSIS installer build scripts and clean-uninstall instructions.

---

[UX backlog](docs/Ranisim-UX.md) · [Artwork catalog](docs/logisim-logos.html) · [Icon contact sheet](docs/logisim-logos.png)
