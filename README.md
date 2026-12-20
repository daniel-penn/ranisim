<p align="center">
  <img src="src/resources/logisim/img/ranisim-header.png" width="454" alt="Ranisim — a graphical tool for designing and simulating logic circuits">
</p>

<h1 align="center">Ranisim</h1>

<p align="center">
  <a href="#installation"><strong>Installation</strong></a> &nbsp; · &nbsp;
  <a href="#shortcuts"><strong>Shortcuts</strong></a> &nbsp; · &nbsp;
  <a href="CHANGELOG.md"><strong>Changelog</strong></a>
</p>

Ranisim is a backwards-compatible fork of Carl Burch’s **Logisim 2.7.1**. It keeps the original simulator and `.circ` file format while fixing the little things that get in the way of drawing a circuit.

Take the AND gate. You’ve got five inputs. You want two. You click the input count and press <kbd>2</kbd>.

How many inputs do you get?

<p align="center">
  <img src="docs/readme/gates.svg" width="880" alt="Pressing 2 in the input field can give an AND gate 20 inputs in Logisim 2.7.1. Ranisim gives it 2.">
</p>

Classic Logisim can jump straight to **20**. Ranisim accepts exactly what you type. Multi-input gates in new projects start at **two** with the bundled template. Old files that omit the count still open with five, and custom templates keep their settings.

## Core features

- **Draw wires around corners.** Hold <kbd>Shift</kbd> and drag through as many bends as you like. Trace back to retract, even from the end of an existing wire. Release Shift to finish with a single elbow. One undo covers the whole route.
- **Paste under the pointer.** <kbd>Ctrl</kbd>+<kbd>V</kbd> previews the group on the grid. Rotate it with <kbd>R</kbd>, wires included. Click or press <kbd>Enter</kbd> to place it, or <kbd>Esc</kbd> to cancel.
- **Move one square at a time.** Arrow keys detach a preview from the mouse for precise placement. On an existing selection, hold <kbd>Shift</kbd> while nudging to leave unselected wires behind.
- **Give any component its own key.** [Assign a shortcut](#shortcuts) to a gate, tool or subcircuit. It stays put when you rearrange the toolbar.
- **Zoom where you’re pointing.** Pinch or hold <kbd>Ctrl</kbd> and scroll. Drag with the middle mouse button to pan without switching tools.
- **Check a bus at a glance.** Poke a wire to see its width beside the live value, or select it to see the width in the inspector.
- **Set gate inputs and data bits.** Type `16` for sixteen inputs or <kbd>Alt</kbd>+<kbd>8</kbd> for eight bits. The pending value stays visible until you confirm or cancel. Changing data width preserves input inversions.
- **Redo with <kbd>Ctrl</kbd>+<kbd>Y</kbd>.** Copying leaves undo and redo history intact. Canceling a paste leaves the circuit unchanged.

<details>
<summary><strong>More editing and save fixes</strong></summary>

- A preview follows the pointer as you rotate it. Only the arrow keys detach it. If you paste with the pointer outside the canvas, the preview starts in the center of the view.
- In the inspector, type a number and press Enter or Tab, or pick a value from the dropdown. On the canvas, Backspace edits a pending number, Enter applies it in one undo step and Esc cancels. There’s no typing timeout.
- Moving the pointer over the canvas leaves keyboard focus in the field you’re editing. The layout and appearance editors keep independent zoom levels.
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

The [packaging guide](packaging/README.md) covers building the Windows NSIS installer, Debian package and RPM from the compiled JAR, along with uninstall instructions.

The JAR includes the source code, built-in help and [GNU GPL license](scripts/data/COPYING.TXT).

---

[UX backlog](docs/Ranisim-UX.md) · [Artwork catalog](docs/logisim-logos.html) · [Icon contact sheet](docs/logisim-logos.png)
