import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import static java.awt.event.KeyEvent.*;

import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.gui.main.Selection;
import com.cburch.logisim.gui.main.SelectionActions;
import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.Builtin;
import com.cburch.logisim.std.base.Base;
import com.cburch.logisim.std.base.Text;
import com.cburch.logisim.std.io.Keyboard;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.tools.AddTool;
import com.cburch.logisim.tools.EditTool;
import com.cburch.logisim.tools.Library;
import com.cburch.logisim.tools.SelectTool;
import com.cburch.logisim.tools.Tool;

public class FocusAndCancelTest {
	private static class SpyCanvas extends Canvas {
		int focusRequests;
		private final Graphics fallbackG = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB).getGraphics();

		SpyCanvas(Project proj) {
			super(proj);
		}

		@Override
		public Graphics getGraphics() {
			Graphics g = super.getGraphics();
			return g != null ? g : fallbackG;
		}

		@Override
		public void requestFocus() {
			focusRequests++;
			super.requestFocus();
		}

		@Override
		public boolean requestFocusInWindow() {
			focusRequests++;
			return super.requestFocusInWindow();
		}
	}

	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				new FocusAndCancelTest().run();
			} finally {
				Shortcuts.resetAll();
			}
		});
	}

	private void run() {
		Loader loader = new Loader(null);
		LogisimFile file = LogisimFile.createNew(loader);
		Library base = new Builtin().getLibrary("Base");
		file.addLibrary(base);
		Project project = new Project(file);
		SpyCanvas canvas = new SpyCanvas(project);
		try {
			Tool edit = base.getTool("Edit Tool");
			Tool select = base.getTool("Select Tool");
			Tool wiring = base.getTool("Wiring Tool");
			Tool text = base.getTool("Text Tool");
			Tool poke = base.getTool("Poke Tool");
			AddTool addPin = new AddTool(Pin.FACTORY);

			// R021: Hovering over the canvas must not steal focus.
			for (Tool t : new Tool[] { edit, select, addPin }) {
				project.setTool(t);
				t.select(canvas);
				canvas.focusRequests = 0;
				t.mouseEntered(canvas, null, mouse(canvas, MouseEvent.MOUSE_ENTERED, 50, 50, 0));
				check(canvas.focusRequests == 0, "hover stole focus in " + t.getName());
			}
			// Deliberate click on canvas still requests focus.
			project.setTool(edit);
			canvas.focusRequests = 0;
			canvas.dispatchEvent(mouse(canvas, MouseEvent.MOUSE_PRESSED, 50, 50, MouseEvent.BUTTON1_DOWN_MASK));
			canvas.dispatchEvent(mouse(canvas, MouseEvent.MOUSE_RELEASED, 50, 50, 0));
			check(canvas.focusRequests > 0, "deliberate click should focus canvas");

			// R022: Ordinary wire drag canceled by Escape (WiringTool & EditTool).
			project.setTool(wiring);
			wiring.select(canvas);
			wiring.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 20, 20, MouseEvent.BUTTON1_DOWN_MASK));
			wiring.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 80, 20, MouseEvent.BUTTON1_DOWN_MASK));
			pressKey(canvas, wiring, VK_ESCAPE, 0);
			wiring.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 100, 40, MouseEvent.BUTTON1_DOWN_MASK));
			wiring.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 100, 40, 0));
			check(canvas.getCircuit().getWires().isEmpty(), "ordinary wire drag canceled");
			check(project.getLastAction() == null, "no undo after wire cancel");

			// Second Escape in WiringTool returns to EditTool.
			pressKey(canvas, wiring, VK_ESCAPE, 0);
			check(project.getTool() instanceof EditTool, "Escape from idle WiringTool returns to Edit");

			// Ordinary wire drag inside EditTool from an existing pin.
			Circuit circ = canvas.getCircuit();
			Component pin = Pin.FACTORY.createComponent(Location.create(100, 100), Pin.FACTORY.createAttributeSet());
			CircuitMutation mut = new CircuitMutation(circ);
			mut.add(pin);
			project.doAction(mut.toAction(() -> "Add Pin"));
			Action before = project.getLastAction();
			project.setFileAsClean();

			project.setTool(edit);
			edit.select(canvas);
			edit.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 100, 100, MouseEvent.BUTTON1_DOWN_MASK));
			edit.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 160, 100, MouseEvent.BUTTON1_DOWN_MASK));
			pressKey(canvas, edit, VK_ESCAPE, 0);
			edit.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 180, 120, MouseEvent.BUTTON1_DOWN_MASK));
			edit.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 180, 120, 0));
			check(circ.getWires().isEmpty(), "EditTool ordinary wire drag canceled");
			check(project.getLastAction() == before && !project.isFileDirty(), "EditTool wire cancel kept state clean");

			// Alt+Escape cancels a wire drag started on blank canvas with invertTool (Alt) held.
			edit.mouseMoved(canvas, null, mouse(canvas, MouseEvent.MOUSE_MOVED, 250, 250, ALT_DOWN_MASK));
			edit.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 250, 250, MouseEvent.BUTTON1_DOWN_MASK | ALT_DOWN_MASK));
			edit.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 310, 250, MouseEvent.BUTTON1_DOWN_MASK | ALT_DOWN_MASK));
			pressKey(canvas, edit, VK_ESCAPE, ALT_DOWN_MASK);
			edit.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 330, 270, MouseEvent.BUTTON1_DOWN_MASK | ALT_DOWN_MASK));
			edit.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 330, 270, 0));
			check(circ.getWires().isEmpty(), "EditTool Alt+Escape wire drag canceled");
			check(project.getLastAction() == before && !project.isFileDirty(), "EditTool Alt+Escape left state clean");

			// SelectTool MOVING drag canceled by Escape preserves selection & original location.
			Selection sel = canvas.getSelection();
			project.setTool(select);
			select.select(canvas);
			sel.add(pin);
			select.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 100, 100, MouseEvent.BUTTON1_DOWN_MASK));
			select.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 180, 160, MouseEvent.BUTTON1_DOWN_MASK));
			pressKey(canvas, select, VK_ESCAPE, 0);
			select.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 220, 160, MouseEvent.BUTTON1_DOWN_MASK));
			select.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 220, 160, 0));
			check(circ.contains(pin) && sel.contains(pin), "canceled move kept pin at original location and selected");
			check(project.getLastAction() == before && !project.isFileDirty(), "canceled move added no undo");

			// SelectTool RECT_SELECT drag canceled by Escape leaves selection empty.
			SelectionActions.dropAll(sel);
			select.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 10, 10, MouseEvent.BUTTON1_DOWN_MASK));
			select.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 200, 200, MouseEvent.BUTTON1_DOWN_MASK));
			pressKey(canvas, select, VK_ESCAPE, 0);
			select.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 200, 200, 0));
			check(sel.isEmpty(), "canceled rect select did not select pin");

			// Floating duplicate canceled by Escape does not place copy or lose original.
			sel.add(pin);
			project.doAction(SelectionActions.duplicate(sel));
			check(!sel.getFloatingComponents().isEmpty(), "duplicate floating");
			pressKey(canvas, select, VK_ESCAPE, 0);
			check(sel.isEmpty() && circ.getNonWires().size() == 1 && circ.contains(pin),
					"canceled duplicate leaves only original");
			check(project.getLastAction() == before && !project.isFileDirty(),
					"canceled duplicate leaves no phantom undo or dirty flag");

			// AddTool Escape cancels placement and returns to EditTool.
			project.setTool(addPin);
			addPin.select(canvas);
			addPin.preview(canvas);
			pressKey(canvas, addPin, VK_ESCAPE, 0);
			check(project.getTool() instanceof EditTool, "AddTool Escape returns to Edit");
			check(circ.getNonWires().size() == 1, "AddTool Escape placed nothing");

			// TextTool active caret consumes Escape without leaving TextTool; second Escape returns to Edit.
			Component label = Text.FACTORY.createComponent(Location.create(200, 200), Text.FACTORY.createAttributeSet());
			label.getAttributeSet().setValue(Text.ATTR_TEXT, "hello");
			CircuitMutation addLabel = new CircuitMutation(circ);
			addLabel.add(label);
			project.doAction(addLabel.toAction(() -> "Add Label"));

			project.setTool(text);
			text.select(canvas);
			text.mousePressed(canvas, canvas.getGraphics(), mouse(canvas, MouseEvent.MOUSE_PRESSED, 200, 200, MouseEvent.BUTTON1_DOWN_MASK));
			check(text.isEditingText(), "TextTool editing active");
			pressKey(canvas, text, VK_ESCAPE, 0);
			check(!text.isEditingText() && project.getTool() == text, "Escape cancels caret, keeps TextTool");
			pressKey(canvas, text, VK_ESCAPE, 0);
			check(project.getTool() instanceof EditTool, "second Escape exits TextTool to Edit");

			// PokeTool with simulated Keyboard receives keys and releases caret on Escape.
			Keyboard kbFactory = new Keyboard();
			AttributeSet kbAttrs = kbFactory.createAttributeSet();
			Component kb = kbFactory.createComponent(Location.create(300, 100), kbAttrs);
			CircuitMutation addKb = new CircuitMutation(circ);
			addKb.add(kb);
			project.doAction(addKb.toAction(() -> "Add Keyboard"));
			project.setTool(poke);
			poke.select(canvas);
			poke.mousePressed(canvas, canvas.getGraphics(), mouse(canvas, MouseEvent.MOUSE_PRESSED, 320, 100, MouseEvent.BUTTON1_DOWN_MASK));
			check(poke.isEditingText(), "PokeTool editing simulated Keyboard");
			pressKey(canvas, poke, VK_ESCAPE, 0);
			check(!poke.isEditingText() && project.getTool() == poke, "Escape releases simulated Keyboard caret");
			pressKey(canvas, poke, VK_ESCAPE, 0);
			check(project.getTool() instanceof EditTool, "second Escape exits PokeTool to Edit");

			// Custom Cancel binding (Q) cancels placement and returns to Edit.
			Shortcuts.assign(Shortcuts.get("cancel"), KeyStroke.getKeyStroke(VK_Q, 0));
			project.setTool(addPin);
			addPin.select(canvas);
			addPin.preview(canvas);
			pressKey(canvas, addPin, VK_Q, 0);
			check(project.getTool() instanceof EditTool, "custom cancel shortcut returns to Edit");

			// Custom Cancel binding (Shift+Escape) still works when matchesIgnoring strips Shift.
			Shortcuts.assign(Shortcuts.get("cancel"), KeyStroke.getKeyStroke(VK_ESCAPE, SHIFT_DOWN_MASK));
			SelectionActions.dropAll(sel);
			project.setTool(select);
			select.select(canvas);
			sel.add(pin);
			select.mousePressed(canvas, null, mouse(canvas, MouseEvent.MOUSE_PRESSED, 100, 100, MouseEvent.BUTTON1_DOWN_MASK));
			select.mouseDragged(canvas, null, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 160, 160, MouseEvent.BUTTON1_DOWN_MASK));
			pressKey(canvas, select, VK_ESCAPE, SHIFT_DOWN_MASK);
			select.mouseReleased(canvas, null, mouse(canvas, MouseEvent.MOUSE_RELEASED, 160, 160, 0));
			check(circ.contains(pin) && sel.contains(pin), "Shift+Escape custom cancel keeps pin in place");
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
