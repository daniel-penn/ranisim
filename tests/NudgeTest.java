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
			selection.add(other);
			selection.add(wire);
			key(VK_UP, SHIFT_DOWN_MASK);
			check(selection.getComponents().size() == 3 && selection.contains(Wire.create(Location.create(100, 50),
					Location.create(200, 50))), "five squares, whole group");
			project.undoAction();
			check(key(VK_ESCAPE, 0) && selection.isEmpty(), "deselect");
			selection.add(pin);
			key(VK_DOWN, SHIFT_DOWN_MASK);
			Object before = project.getLastAction();
			key(VK_DOWN, SHIFT_DOWN_MASK);
			check(before == project.getLastAction(), "blocked overlap");
			project.undoAction();
			key(VK_LEFT, SHIFT_DOWN_MASK);
			before = project.getLastAction();
			key(VK_LEFT, SHIFT_DOWN_MASK);
			check(before == project.getLastAction(), "blocked edge");
			project.doAction(SelectionActions.duplicate(selection));
			check(!selection.getFloatingComponents().isEmpty(), "floating copy");
			check(key(VK_ENTER, 0) && selection.isEmpty(), "place copy");
			check(canvas.getCircuit().getNonWires().size() == 3, "copy added");
		} finally {
			canvas.closeCanvas();
			project.getSimulator().shutDown();
		}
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
