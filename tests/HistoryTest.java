import javax.swing.SwingUtilities;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.gui.main.Selection;
import com.cburch.logisim.gui.main.SelectionActions;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.wiring.Pin;

public class HistoryTest {
	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			Project project = new Project(LogisimFile.createNew(new Loader(null)));
			Canvas canvas = new Canvas(project);
			try {
				checkHistory(project, canvas.getSelection());
				checkLimit(project);
			} finally {
				canvas.closeCanvas();
				project.getSimulator().shutDown();
			}
		});
	}

	private static void checkHistory(Project project, Selection selection) {
		Circuit circuit = project.getCurrentCircuit();
		Component pin = Pin.FACTORY.createComponent(Location.create(100, 100),
				Pin.FACTORY.createAttributeSet());
		CircuitMutation mutation = new CircuitMutation(circuit);
		mutation.add(pin);
		project.doAction(mutation.toAction(() -> "Place pin"));
		project.setFileAsClean();
		selection.add(pin);
		project.doAction(SelectionActions.duplicate(selection));
		project.doAction(SelectionActions.translate(selection, 100, 0, null));
		Component copy = selection.getComponents().iterator().next();
		check(copy != pin && circuit.contains(copy), "duplicate and move");
		project.doAction(SelectionActions.clear(selection));
		project.undoAction();
		check(selection.contains(copy), "undo delete");
		project.undoAction();
		check(!circuit.contains(copy) && selection.contains(pin), "undo merged move");
		check(!project.isFileDirty(), "at save");
		project.undoAction();
		check(project.isFileDirty() && !circuit.contains(pin), "before save");
		project.redoAction();
		check(!project.isFileDirty() && circuit.contains(pin), "redo to save");
		project.redoAction();
		check(circuit.contains(copy) && selection.contains(copy), "redo with original identity");
		SelectionActions.dropAll(selection);
		selection.add(pin);
		project.redoAction();
		check(circuit.contains(pin) && !circuit.contains(copy), "delete original target");
		project.undoAction();
		check(circuit.contains(copy) && selection.contains(copy), "undo after redo");
		project.doAction(SelectionActions.cut(selection));
		check(project.getRedoAction() == null, "new edit discards redo");
		project.undoAction();
		project.redoAction();
		check(!circuit.contains(copy) && circuit.contains(pin), "redo cut");

		project.undoAction();
		project.undoAction();
		project.undoAction();
		project.doAction(mutation.toAction(() -> "Other placement"));
		check(project.isFileDirty(), "different branch at save depth");
		project.undoAction();
		project.setLogisimFile(LogisimFile.createNew(new Loader(null)));
		check(project.getRedoAction() == null && project.getLastAction() == null, "file change");
		project.redoAction();
		check(project.getCurrentCircuit().getNonWires().isEmpty(), "empty redo");
	}

	private static void checkLimit(Project project) {
		int[] balance = new int[2];
		com.cburch.draw.undo.UndoLog log = new com.cburch.draw.undo.UndoLog();
		for (int i = 0; i < 1001; i++) {
			project.doAction(new com.cburch.logisim.proj.Action() {
				public String getName() { return "increment"; }
				public void doIt(Project p) { balance[0]++; }
				public void undo(Project p) { balance[0]--; }
			});
			log.doAction(new com.cburch.draw.undo.Action() {
				public String getName() { return "increment"; }
				public void doIt() { balance[1]++; }
				public void undo() { balance[1]--; }
			});
		}
		for (int i = 0; i < 1001; i++) {
			project.undoAction();
			log.undoAction();
		}
		check(balance[0] == 1 && balance[1] == 1, "exactly 1000 actions retained");
		for (int i = 0; i < 1000; i++) {
			project.redoAction();
			log.redoAction();
		}
		check(balance[0] == 1001 && balance[1] == 1001, "redo full history");
	}

	private static void check(boolean success, String message) {
		if (!success) throw new AssertionError(message);
	}
}
