import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import static java.awt.event.KeyEvent.*;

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
import com.cburch.logisim.prefs.AppPreferences;
import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.Builtin;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.tools.AddTool;
import com.cburch.logisim.tools.EditTool;
import com.cburch.logisim.tools.Library;
import com.cburch.logisim.tools.SelectTool;
import com.cburch.logisim.tools.Tool;

public class PasteAndRepeatTest {
	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			String prevAfter = AppPreferences.ADD_AFTER.get();
			try {
				new PasteAndRepeatTest().run();
			} finally {
				AppPreferences.ADD_AFTER.set(prevAfter);
				Shortcuts.resetAll();
			}
		});
	}

	private void run() {
		Loader loader = new Loader(null);
		LogisimFile file = LogisimFile.createNew(loader);
		Builtin builtin = new Builtin();
		Library base = builtin.getLibrary("Base");
		file.addLibrary(base);
		file.addLibrary(builtin.getLibrary("Wiring"));
		Library gates = builtin.getLibrary("Gates");
		file.addLibrary(gates);
		Project project = new Project(file);
		Canvas canvas = new Canvas(project);
		try {
			Circuit circ = canvas.getCircuit();
			Selection sel = canvas.getSelection();
			Tool edit = base.getTool("Edit Tool");
			project.setTool(edit);
			edit.select(canvas);

			// R081: Move A, copy B, undo restores A while keeping clipboard and preserving redo.
			Component pinA = Pin.FACTORY.createComponent(Location.create(100, 100), Pin.FACTORY.createAttributeSet());
			Component pinB = Pin.FACTORY.createComponent(Location.create(200, 100), Pin.FACTORY.createAttributeSet());
			CircuitMutation seed = new CircuitMutation(circ);
			seed.add(pinA);
			seed.add(pinB);
			project.doAction(seed.toAction(() -> "Seed"));

			sel.add(pinA);
			project.doAction(SelectionActions.translate(sel, 20, 0, null));
			Action moveAction = project.getLastAction();
			Component movedA = sel.getComponents().iterator().next();

			// Create a redo entry, undo back to move, or test redo preservation during copy:
			sel.add(pinB);
			project.doAction(SelectionActions.translate(sel, 0, 20, null));
			project.undoAction(); // now redoLog has the 2nd translate, undoLog top is moveAction
			Action redoTop = project.getRedoAction();
			check(redoTop != null, "redo available before copy");

			SelectionActions.dropAll(sel);
			sel.add(pinB);
			// Both direct copyToClipboard and proj.doAction(copy) must not touch undo/redo.
			SelectionActions.copyToClipboard(sel);
			check(project.getLastAction() == moveAction && project.getRedoAction() == redoTop,
					"copyToClipboard leaves undo/redo intact");
			project.doAction(SelectionActions.copy(sel));
			check(project.getLastAction() == moveAction && project.getRedoAction() == redoTop,
					"non-modifying Copy action leaves undo/redo intact");

			project.undoAction(); // must undo moveA, NOT copy!
			check(circ.contains(pinA) && !circ.contains(movedA), "undo restored A directly after copy");

			// R068: Floating Ctrl+V preview follows mouse, rotates without detaching, detaches on arrows, validates collisions, commits & cancels cleanly.
			project.setFileAsClean();
			SelectionActions.dropAll(sel);
			Action beforePaste = project.getLastAction();
			check(SelectionActions.startPastePreview(project, canvas), "startPastePreview");
			check(sel.isPointerFollowing() && sel.isPreviewOnly() && !sel.getFloatingComponents().isEmpty(),
					"floating preview started");
			check(!project.isFileDirty() && project.getLastAction() == beforePaste,
					"preview did not dirty file or add undo");

			// Move with pointer over pinA's bounds center (90, 100 -> port at 100, 100).
			int cx = pinA.getBounds().getX() + pinA.getBounds().getWidth() / 2;
			int cy = pinA.getBounds().getY() + pinA.getBounds().getHeight() / 2;
			edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, cx, cy, 0));
			check(sel.hasFloatingConflict(), "conflict detected over pinA");
			// Click to commit while conflicting must be rejected and stay floating.
			edit.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, cx, cy, MouseEvent.BUTTON1_DOWN_MASK));
			edit.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, cx, cy, 0));
			check(sel.isPreviewOnly() && circ.getNonWires().size() == 2, "conflicting commit rejected");

			// Move to empty area (300, 200), rotate with R without detaching, then detach with arrow key.
			edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, 300, 200, 0));
			check(!sel.hasFloatingConflict(), "empty area valid");
			pressKey(canvas, edit, VK_R, 0);
			check(sel.isPreviewOnly() && sel.isPointerFollowing() && !sel.isKeyboardPlacement(),
					"R rotation preserves pointer tracking in floating paste");
			edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, 340, 220, 0));
			Location movedRotated = sel.getFloatingComponents().iterator().next().getLocation();
			check(movedRotated.getX() >= 320 && movedRotated.getY() >= 200,
					"floating paste still follows pointer after R rotation");
			pressKey(canvas, edit, VK_RIGHT, 0);
			check(!sel.isPointerFollowing() && sel.isKeyboardPlacement(), "arrow detached from pointer");
			Location detachedLoc = sel.getFloatingComponents().iterator().next().getLocation();
			edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, 450, 450, 0));
			check(sel.getFloatingComponents().iterator().next().getLocation().equals(detachedLoc),
					"pointer move ignored after detach");
			pressKey(canvas, edit, VK_R, 0);
			check(sel.isPreviewOnly(), "rotation keeps preview floating");

			// Escape cancels floating paste without adding to circuit or undo history.
			pressKey(canvas, edit, VK_ESCAPE, 0);
			check(sel.isEmpty() && circ.getNonWires().size() == 2, "Escape canceled floating paste");
			check(!project.isFileDirty() && project.getLastAction() == beforePaste,
					"canceled paste left undo and dirty state clean");

			// Start preview again and commit with Enter -> single undo/redo preserving identity.
			check(SelectionActions.startPastePreview(project, canvas), "restart preview");
			edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, 300, 240, 0));
			pressKey(canvas, edit, VK_ENTER, 0);
			check(sel.isEmpty() && circ.getNonWires().size() == 3, "Enter committed paste");
			Component pasted = null;
			for (Component c : circ.getNonWires()) {
				if (c != pinA && c != pinB) pasted = c;
			}
			check(pasted != null, "pasted component present");
			project.undoAction();
			check(circ.getNonWires().size() == 2 && sel.isEmpty(), "undo paste removed component cleanly");
			project.redoAction();
			check(circ.contains(pasted), "redo restored exact pasted component");
			project.undoAction();

			// Slow mouse motion across odd-grid-width component (AND gate width=50) must move monotonically without jitter.
			AddTool addAnd = (AddTool) gates.getTool("AND Gate");
			Component gate = addAnd.getFactory().createComponent(Location.create(250, 200),
					addAnd.getFactory().createAttributeSet());
			check(gate.getBounds().getWidth() % 20 == 10, "AND gate has odd grid width (center at +x5)");
			SelectionActions.dropAll(sel);
			sel.add(gate);
			SelectionActions.copyToClipboard(sel);
			SelectionActions.dropAll(sel);
			check(SelectionActions.startPastePreview(project, canvas), "start gate paste preview");
			int prevX = Integer.MIN_VALUE;
			for (int mx = 200; mx <= 260; mx++) {
				edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, mx, 220, 0));
				int curX = sel.getFloatingComponents().iterator().next().getLocation().getX();
				check(curX >= prevX, "slow pointer drag right must not jitter backwards at mx=" + mx
						+ " (curX=" + curX + ", prevX=" + prevX + ")");
				prevX = curX;
			}
			for (int mx = 260; mx >= 200; mx--) {
				edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, mx, 220, 0));
				int curX = sel.getFloatingComponents().iterator().next().getLocation().getX();
				check(curX <= prevX, "slow pointer drag left must not jitter forwards at mx=" + mx
						+ " (curX=" + curX + ", prevX=" + prevX + ")");
				prevX = curX;
			}
			pressKey(canvas, edit, VK_ESCAPE, 0);
			check(sel.isEmpty(), "Escape canceled gate paste preview");

			// ADD_AFTER preference controls whether AddTool returns to Edit or stays active, and R never detaches AddTool.
			AppPreferences.ADD_AFTER.set(AppPreferences.ADD_AFTER_EDIT);
			AddTool addPin = new AddTool(Pin.FACTORY);
			project.setTool(addPin);
			addPin.select(canvas);
			addPin.preview(canvas);

			// R rotates AddTool without detaching from mouse movement.
			addPin.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, 380, 100, 0));
			pressKey(canvas, addPin, VK_R, 0);
			addPin.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, 400, 100, 0));

			// Plain click switches back to EditTool and places at pointer (400, 100), not stale pre-R location.
			addPin.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 400, 100, MouseEvent.BUTTON1_DOWN_MASK));
			addPin.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 400, 100, 0));
			check(project.getTool() instanceof EditTool, "default placement returns to Edit");
			Component placedAfterR = null;
			for (Component c : circ.getNonWires()) {
				if (c != pinA && c != pinB) placedAfterR = c;
			}
			check(placedAfterR != null && placedAfterR.getLocation().equals(Location.create(400, 100)),
					"AddTool followed mouse after R rotation");

			// ADD_AFTER_UNCHANGED keeps AddTool active; Escape exits to EditTool.
			AppPreferences.ADD_AFTER.set(AppPreferences.ADD_AFTER_UNCHANGED);
			project.setTool(addPin);
			addPin.select(canvas);
			addPin.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 400, 160, MouseEvent.BUTTON1_DOWN_MASK));
			addPin.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 400, 160, 0));
			check(project.getTool() == addPin, "ADD_AFTER_UNCHANGED keeps AddTool active");
			pressKey(canvas, addPin, VK_ESCAPE, 0);
			check(project.getTool() instanceof EditTool, "Escape exits AddTool to Edit");
		} finally {
			canvas.closeCanvas();
			project.getSimulator().shutDown();
		}
	}

	private static MouseEvent mouse(Canvas canvas, int id, int x, int y, int mods) {
		return new MouseEvent(canvas, id, System.currentTimeMillis(), mods, x, y, 1, false, MouseEvent.BUTTON1);
	}

	private static void pressKey(Canvas canvas, Tool tool, int code, int mods) {
		KeyEvent e = new KeyEvent(canvas, KEY_PRESSED, System.currentTimeMillis(), mods, code, CHAR_UNDEFINED);
		tool.keyPressed(canvas, e);
		check(e.isConsumed(), "expected consumed key " + code);
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
