# Ranisim

Ranisim is a UI-focused fork of Carl Burch’s Logisim 2.7.1. This branch keeps the original circuit format and simulator. The JAR includes the source, help and [GPL license](scripts/data/COPYING.TXT).

## Build and test on Linux

Use Python 3 and a JDK supporting `javac --release 8`. The build was tested with OpenJDK 25. From the repository root run

```sh
python3 -B scripts/create-jar.py
tests/run.sh
java -jar ranisim-2.7.1.jar
```

To also verify the generated circuit with stock Logisim, supply both JARs to the tests.

```sh
tests/run.sh ranisim-2.7.1.jar /path/to/logisim-2.7.1.jar
```

## Editor changes

- New projects using the bundled template start multi-input gates at two inputs. In existing circuits a missing input count still means five. Saved tool settings and custom templates keep their values.
- Type an input count or bit width and press Enter or Tab, or choose from the dropdown. Escape cancels. Changing data width preserves input inversions.
- Press R to turn a part clockwise or Shift+R to turn it counterclockwise before or after placement. Each selected part turns in place. Wires stay put. Use the arrow keys for absolute facing and Ctrl+Z to undo.
- Zoom in with Ctrl+= or Ctrl+plus and out with Ctrl+minus. Keypad plus and minus work too. On macOS use the platform menu modifier. The layout and appearance editors keep separate zoom levels.
- Poke a wire or select it to read its connected width. An unresolved or conflicting connection shows “Unknown width”. The inspector leaves mixed widths blank.
- Ctrl+0 selects the tenth tool. Delete and Backspace share the project tree’s removal action.
