import java.awt.event.KeyEvent;
import javax.swing.SwingUtilities;
import static java.awt.event.KeyEvent.*;

import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.gui.main.Selection;
import com.cburch.logisim.gui.main.SelectionActions;
import com.cburch.logisim.instance.StdAttr;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.base.Base;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.tools.Tool;

public class NudgeTest {
	private final Project project = new Project(LogisimFile.createNew(new Loader(null)));
	private final Canvas canvas = new Canvas(project);
	private final Selection selection = canvas.getSelection();
	private final Tool edit = new Base().getTool("Edit Tool");

	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> new NudgeTest().run());
	}

	private void run() {
		try {
			Component pin = pin(100, 100);
			Component other = pin(100, 200);
			Wire wire = Wire.create(pin.getLocation(), Location.create(200, 100));
			CircuitMutation add = new CircuitMutation(canvas.getCircuit());
			add.add(pin);
			add.add(other);
			add.add(wire);
			add.execute();
			check(!key(VK_LEFT, 0), "no selection should allow scrolling");
			selection.add(pin);
			check(!key(VK_LEFT, CTRL_DOWN_MASK), "preserve menu shortcuts");
			check(key(VK_RIGHT, 0), "consume nudge");
			Component moved = selection.getComponents().iterator().next();
			check(moved.getLocation().equals(Location.create(110, 100)), "one square");
			check(moved.getAttributeSet().getValue(StdAttr.FACING)
					== pin.getAttributeSet().getValue(StdAttr.FACING), "unchanged facing");
			check(canvas.getCircuit().getWires().contains(Wire.create(moved.getLocation(),
					Location.create(200, 100))), "stay connected");
			project.undoAction();
			check(selection.contains(pin) && canvas.getCircuit().contains(wire), "undo");
			project.redoAction();
			check(selection.contains(moved), "redo");
			project.undoAction();
			key(VK_DOWN, SHIFT_DOWN_MASK);
			check(selection.getComponents().iterator().next().getLocation().equals(Location.create(100, 110)),
					"shift moves one square");
			check(canvas.getCircuit().getWires().size() == 1 && canvas.getCircuit().contains(wire),
					"shift leaves connected wires");
			project.undoAction();
			selection.add(other);
			selection.add(wire);
			key(VK_UP, SHIFT_DOWN_MASK);
			check(selection.getComponents().size() == 3 && selection.contains(Wire.create(Location.create(100, 90),
					Location.create(200, 90))), "one square, whole group");
			project.undoAction();
			check(key(VK_ESCAPE, 0) && selection.isEmpty(), "deselect");
			selection.add(pin);
			for (int i = 0; i < 9; i++) key(VK_DOWN, SHIFT_DOWN_MASK);
			Object before = project.getLastAction();
			key(VK_DOWN, SHIFT_DOWN_MASK);
			check(before == project.getLastAction(), "blocked overlap");
			for (int i = 0; i < 9; i++) project.undoAction();
			for (int i = 0; i < 8; i++) key(VK_LEFT, SHIFT_DOWN_MASK);
			before = project.getLastAction();
			key(VK_LEFT, SHIFT_DOWN_MASK);
			check(before == project.getLastAction(), "blocked edge");
			for (int i = 0; i < 8; i++) project.undoAction();
			selection.add(wire);
			selection.add(other);
			project.doAction(SelectionActions.duplicate(selection));
			check(!selection.getFloatingComponents().isEmpty(), "floating copy");
			Wire copy = selectedWire();
			key(VK_RIGHT, 0);
			key(VK_RIGHT, 0);
			key(VK_DOWN, SHIFT_DOWN_MASK);
			Wire shifted = Wire.create(copy.getEnd0().translate(20, 10), copy.getEnd1().translate(20, 10));
			check(shifted.equals(selectedWire()), "move floating wire");
			check(selection.getFloatingComponents().size() == 3 && canvas.getCircuit().getNonWires().size() == 2,
					"arrows leave duplicate floating");
			key(VK_R, 0);
			check(selectedWire().isVertical(), "rotate floating wire");
			key(VK_R, SHIFT_DOWN_MASK);
			check(shifted.equals(selectedWire()), "rotate back");
			check(canvas.getCircuit().getWires().size() == 1, "rotation leaves preview floating");
			check(key(VK_ENTER, 0) && selection.isEmpty(), "place copy");
			check(canvas.getCircuit().getNonWires().size() == 4 && canvas.getCircuit().contains(shifted), "copy added");
			project.undoAction();
			check(canvas.getCircuit().getNonWires().size() == 2 && selection.contains(pin), "undo group once");
			project.redoAction();
			check(canvas.getCircuit().contains(shifted) && selection.isEmpty(), "redo group at final position");
		} finally {
			canvas.closeCanvas();
			project.getSimulator().shutDown();
		}
	}

	private Wire selectedWire() {
		for (Component c : selection.getFloatingComponents()) if (c instanceof Wire) return (Wire) c;
		throw new AssertionError("missing floating wire");
	}

	private static Component pin(int x, int y) {
		return Pin.FACTORY.createComponent(Location.create(x, y), Pin.FACTORY.createAttributeSet());
	}

	private boolean key(int code, int modifiers) {
		KeyEvent key = new KeyEvent(canvas, KEY_PRESSED, System.currentTimeMillis(), modifiers,
				code, CHAR_UNDEFINED);
		edit.keyPressed(canvas, key);
		return key.isConsumed();
	}

	private static void check(boolean success, String label) {
		if (!success) throw new AssertionError(label);
	}
}
