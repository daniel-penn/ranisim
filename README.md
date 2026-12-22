<p align="center">
  <img src="src/resources/logisim/img/ranisim-header.png" width="454" alt="Ranisim — a graphical tool for designing and simulating logic circuits">
</p>

<h1 align="center">Ranisim</h1>

<p align="center">
  <a href="#gallery"><strong>Gallery</strong></a> &nbsp; · &nbsp;
  <a href="#installation"><strong>Installation</strong></a> &nbsp; · &nbsp;
  <a href="CHANGELOG.md"><strong>Changelog</strong></a>
</p>

Ranisim is a backwards-compatible, UX-focused fork of Carl Burch’s Logisim 2.7.1. Its main purpose is to fix bugs and add UX features you'd expect in more modern software. See the [cumulative changelog](CHANGELOG.md) for all changes since classic Logisim.

## Core Features

### Editing and wiring

- Press <kbd>Shift</kbd> while dragging a wire to draw multiple bends in one go or trace back to retract them.
- Wire junction dots preview live while routing wires.
- <kbd>Ctrl+V</kbd> starts a snapped floating paste preview under the pointer or viewport center.
- Move selected parts with the arrow keys. Hold <kbd>Shift</kbd> to leave unselected wires behind.
- Press <kbd>R</kbd> to turn a part clockwise or <kbd>Shift+R</kbd> to turn it counterclockwise.
- Enter and Escape confirm and let go of selections accordingly.
- [Assign shortcuts](#navigation-and-shortcuts) to individual components, tools and subcircuits in **Preferences → Shortcuts**.
- Redo undone edits with <kbd>Ctrl+Y</kbd> (<kbd>Cmd+Y</kbd> on macOS).
- Poke a wire or select it to read its connected width.

### Gates and attributes

- Placed gates default to two inputs (instead of 5????).
- Input counts await <kbd>Enter</kbd> and default to lowest. For example, placing a gate and typing an input count of 3 will select 3 (instead of 30????).
- Type multi-digit attribute numbers (such as `16` inputs or `Alt+8` bits) without a timeout race.

<p align="center"><em>Pressing <kbd>2</kbd> with five inputs selected</em></p>

<p align="center">
  <img src="docs/readme/gates.svg" width="880">
</p>

- Two-choice attributes in the inspector are now toggles instead of a dropdown, as are two-choice settings in **Preferences**, simulation options and the analyzer.
- Drag-selecting multiple such toggles allows for bulk toggling.

### Navigation and shortcuts

- Zoom in with <kbd>Ctrl+plus</kbd> and out with <kbd>Ctrl+minus</kbd>.
- Pinch, or hold <kbd>Ctrl</kbd> and scroll to zoom around the pointer. Drag with the middle mouse button to pan.
- Pan horizontally with <kbd>Shift</kbd>+mouse wheel, horizontal tilt wheel, or Left/Right arrow keys.
- <kbd>Ctrl+0</kbd> now selects the 10th tool (instead of the 11th????).
- Hovering over the canvas no longer steals focus from text fields or the inspector.
- Editor controls, menus, sidebar text, icons and rows scale automatically on large displays (up to 2× at 4K) without changing circuit zoom.

## Gallery

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/readme/gallery-wiring.png" width="430" alt="Multi-bend wire routing with live junctions"><br>
      <strong>Multi-bend wiring &amp; junctions</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/readme/gallery-shortcuts.png" width="430" alt="Preferences Shortcuts editor with search and filters"><br>
      <strong>Customizable shortcuts</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/readme/gallery-toggles.png" width="430" alt="Inspector toggle switches and drag-to-bulk-toggle selection"><br>
      <strong>Inspector toggles &amp; bulk drag-toggling</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/readme/gallery-paste.png" width="430" alt="Snapped floating paste and rotation"><br>
      <strong>Floating paste &amp; rotation</strong>
    </td>
  </tr>
  <tr>
    <td colspan="2" align="center">
      <img src="docs/readme/gallery-lil-dude.png" width="430" alt="A lil dude"><br>
      <strong>A lil dude</strong><br>
      <sub>Credit to Idit Meyerovitch</sub>
    </td>
  </tr>
</table>

## Installation

You’ll need a **desktop Java runtime, version 8 or newer**. Check [GitHub Releases](https://github.com/daniel-penn/ranisim/releases) for installers and the standalone JAR.

### Windows

Install through [Ranisim-Setup.exe](https://github.com/daniel-penn/ranisim/releases/latest/download/Ranisim-Setup.exe). Setup offers a desktop shortcut and an optional association for `.circ` files.

### Linux

Use these commands to install or update from the latest GitHub release.

**Debian, Ubuntu and Linux Mint** (amd64)

```sh
curl -fL https://github.com/daniel-penn/ranisim/releases/latest/download/ranisim.deb -o /tmp/ranisim.deb
sudo apt install /tmp/ranisim.deb
```

**Fedora** (x86_64)

```sh
sudo dnf install https://github.com/daniel-penn/ranisim/releases/latest/download/ranisim.rpm
```

Both packages install the **Ranisim** app and icon.

### macOS and other platforms

Run the [standalone JAR](https://github.com/daniel-penn/ranisim/releases/latest/download/ranisim.jar) from its download directory. This also works on Windows and Linux.

```sh
java -jar ranisim.jar
```

## Build from source

On Linux, install Git, Python 3 and a JDK that supports `javac --release 8`. The build has been tested with OpenJDK 25.

```sh
git clone https://github.com/daniel-penn/ranisim.git
cd ranisim
python3 -B scripts/create-jar.py
java -jar ranisim.jar
```

## Packaging

See [packaging/README.md](packaging/README.md) for reproducible `.deb`, `.rpm`, and Windows NSIS installer build scripts and clean-uninstall instructions.

## Downloads

<p align="center">
  <a href="https://github.com/daniel-penn/ranisim/tree/metrics">
    <img src="https://raw.githubusercontent.com/daniel-penn/ranisim/refs/heads/metrics/downloads.svg" width="800" alt="Ranisim download history">
  </a>
</p>
