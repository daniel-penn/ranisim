import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import static java.awt.event.KeyEvent.*;

import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.SplitterFactory;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.BitWidth;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.gui.main.Selection;
import com.cburch.logisim.instance.StdAttr;
import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.Builtin;
import com.cburch.logisim.std.io.Keyboard;
import com.cburch.logisim.std.wiring.Constant;
import com.cburch.logisim.tools.AddTool;
import com.cburch.logisim.tools.Library;
import com.cburch.logisim.tools.SelectTool;
import com.cburch.logisim.tools.Tool;

public class NumericEntryTest {
	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				new NumericEntryTest().run();
			} finally {
				Shortcuts.resetAll();
			}
		});
	}

	private void run() {
		Builtin builtin = new Builtin();
		Loader loader = new Loader(null);
		LogisimFile file = LogisimFile.createNew(loader);
		Library base = builtin.getLibrary("Base");
		Library gatesLib = builtin.getLibrary("Gates");
		file.addLibrary(base);
		file.addLibrary(gatesLib);
		Project project = new Project(file);
		Graphics fallbackG = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB).getGraphics();
		Canvas canvas = new Canvas(project) {
			@Override
			public Graphics getGraphics() {
				Graphics g = super.getGraphics();
				return g != null ? g : fallbackG;
			}
		};
		try {
			Circuit circ = canvas.getCircuit();
			Selection sel = canvas.getSelection();
			SelectTool select = (SelectTool) base.getTool("Select Tool");
			project.setTool(select);
			select.select(canvas);

			AddTool andTool = (AddTool) gatesLib.getTool("AND Gate");
			AttributeSet gateAttrs = (AttributeSet) andTool.getFactory().createAttributeSet();
			@SuppressWarnings("unchecked")
			Attribute<Integer> inputsAttr = (Attribute<Integer>) gateAttrs.getAttribute("inputs");
			gateAttrs.setValue(inputsAttr, Integer.valueOf(5));
			Component gate = andTool.getFactory().createComponent(Location.create(120, 120), gateAttrs);
			CircuitMutation mut = new CircuitMutation(circ);
			mut.add(gate);
			project.doAction(mut.toAction(() -> "Add AND"));

			sel.add(gate);
			Action before = project.getLastAction();

			// R005: Typing 3 then 9 (max 32) shows pending "39" invalid without replacing 3 with 9.
			sendDigit(canvas, '3', 0);
			sendDigit(canvas, '9', 0);
			check(select.hasPendingNumeric(), "pending numeric active");
			String disp = select.getPendingNumericDisplay();
			check(disp != null && disp.contains("39") && disp.contains("2\u201332"),
					"invalid pending display: " + disp);
			check(gateAttrs.getValue(inputsAttr).intValue() == 5,
					"attribute unchanged before Enter");

			// Enter rejects invalid 39 without committing or creating undo.
			sendKey(canvas, VK_ENTER, 0);
			check(select.hasPendingNumeric() && project.getLastAction() == before,
					"invalid Enter rejected cleanly");
			check(gateAttrs.getValue(inputsAttr).intValue() == 5,
					"attribute still 5");

			// Backspace edits 39 -> 3, then 2 -> 32, Enter commits in ONE undo.
			sendKey(canvas, VK_BACK_SPACE, 0);
			check(select.getPendingNumericDisplay().contains(": 3"), "backspace edited to 3");
			sendDigit(canvas, '2', 0);
			sendKey(canvas, VK_ENTER, 0);
			check(!select.hasPendingNumeric(), "pending cleared after valid Enter");
			check(gateAttrs.getValue(inputsAttr).intValue() == 32, "committed 32 inputs");
			Action commit32 = project.getLastAction();
			check(commit32 != before, "one undo entry recorded");
			project.undoAction();
			check(gateAttrs.getValue(inputsAttr).intValue() == 5, "one undo restored 5");
			check(project.getLastAction() == before, "single undo step");

			// R006: Slow entry (no 800ms race) + Escape cancels pending without deselecting.
			sendDigit(canvas, '1', 0);
			try {
				Thread.sleep(50); // verify state stays pure event-driven
			} catch (InterruptedException ignored) { }
			sendDigit(canvas, '6', 0);
			sendKey(canvas, VK_ESCAPE, 0);
			check(!select.hasPendingNumeric() && sel.contains(gate),
					"Escape canceled pending without deselecting gate");
			check(gateAttrs.getValue(inputsAttr).intValue() == 5,
					"Escape left inputs at 5");

			// Confirm slow 16 commits cleanly.
			sendDigit(canvas, '1', 0);
			sendDigit(canvas, '6', 0);
			sendKey(canvas, VK_ENTER, 0);
			check(gateAttrs.getValue(inputsAttr).intValue() == 16, "committed 16");

			// Alt+digits sets BitWidth cleanly (1 then 2 -> 12 bits).
			sendDigit(canvas, '1', ALT_DOWN_MASK);
			sendDigit(canvas, '2', 0);
			sendKey(canvas, VK_ENTER, 0);
			check(gateAttrs.getValue(StdAttr.WIDTH).equals(BitWidth.create(12)), "Alt+12 set 12-bit width");

			// Hex ConstantConfigurator + Splitter ParallelConfigurator.
			AttributeSet constAttrs = Constant.FACTORY.createAttributeSet();
			constAttrs.setValue(StdAttr.WIDTH, BitWidth.create(8));
			Component constant = Constant.FACTORY.createComponent(Location.create(220, 120), constAttrs);
			CircuitMutation mut2 = new CircuitMutation(circ);
			mut2.add(constant);
			project.doAction(mut2.toAction(() -> "Add Const"));
			com.cburch.logisim.gui.main.SelectionActions.dropAll(sel);
			sel.add(constant);
			sendDigit(canvas, 'A', SHIFT_DOWN_MASK);
			sendDigit(canvas, 'F', SHIFT_DOWN_MASK);
			sendKey(canvas, VK_ENTER, 0);
			check(constAttrs.getValue(Constant.ATTR_VALUE).intValue() == 0xAF, "hex constant AF");

			Component splitter = SplitterFactory.instance.createComponent(Location.create(260, 120),
					SplitterFactory.instance.createAttributeSet());
			CircuitMutation mut3 = new CircuitMutation(circ);
			mut3.add(splitter);
			project.doAction(mut3.toAction(() -> "Add Splitter"));
			com.cburch.logisim.gui.main.SelectionActions.dropAll(sel);
			sel.add(splitter);
			sendDigit(canvas, '4', ALT_DOWN_MASK);
			sendKey(canvas, VK_ENTER, 0);
			@SuppressWarnings("unchecked")
			Attribute<BitWidth> splitterWidth = (Attribute<BitWidth>) splitter.getAttributeSet().getAttribute("incoming");
			check(splitter.getAttributeSet().getValue(splitterWidth).equals(BitWidth.create(4)),
					"splitter width 4 via ParallelConfigurator");

			// Customized shortcut on a digit must NOT be stolen by NumericConfigurator.
			com.cburch.logisim.gui.main.SelectionActions.dropAll(sel);
			sel.add(gate);
			Shortcuts.assign(Shortcuts.tool("tool/Gates/AND Gate"), KeyStroke.getKeyStroke(VK_2, 0));
			KeyEvent pressed2 = new KeyEvent(canvas, KEY_PRESSED, System.currentTimeMillis(), 0, VK_2, '2');
			dispatchKey(canvas, pressed2);
			KeyEvent typed2 = new KeyEvent(canvas, KEY_TYPED, System.currentTimeMillis(), 0, VK_UNDEFINED, '2');
			dispatchKey(canvas, typed2);
			check(project.getTool() == andTool && !select.hasPendingNumeric(),
					"custom shortcut '2' switched tool without entering pending numeric");

			// AddTool clones KeyConfigurator per tool instance and shows pending without premature placement.
			AddTool addGateA = new AddTool(andTool.getFactory());
			AddTool addGateB = new AddTool(andTool.getFactory());
			project.setTool(addGateA);
			addGateA.select(canvas);
			addGateA.preview(canvas);
			sendDigit(canvas, '1', 0);
			sendDigit(canvas, '0', 0);
			check(addGateA.getPendingNumericDisplay() != null && addGateB.getPendingNumericDisplay() == null,
					"AddTool cloned KeyConfigurator per instance");
			sendKey(canvas, VK_ESCAPE, 0);
			check(project.getTool() == addGateA && addGateA.getPendingNumericDisplay() == null,
					"Escape canceled AddTool numeric entry without leaving AddTool");
			sendDigit(canvas, '1', 0);
			sendDigit(canvas, '0', 0);
			sendKey(canvas, VK_ENTER, 0);
			check(addGateA.getAttributeSet().getValue(inputsAttr).intValue() == 10,
					"AddTool Enter confirmed 10 inputs");

			// Simulated Keyboard input still receives typed digits when poked.
			Tool poke = base.getTool("Poke Tool");
			Keyboard kbFactory = new Keyboard();
			Component kb = kbFactory.createComponent(Location.create(320, 200),
					kbFactory.createAttributeSet());
			CircuitMutation mut4 = new CircuitMutation(circ);
			mut4.add(kb);
			project.doAction(mut4.toAction(() -> "Add KB"));
			project.setTool(poke);
			poke.select(canvas);
			poke.mousePressed(canvas, canvas.getGraphics(), new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED,
					System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK, 340, 200, 1, false, MouseEvent.BUTTON1));
			sendDigit(canvas, '7', 0);
			check(!select.hasPendingNumeric(), "simulated Keyboard unaffected by numeric configurator");
		} finally {
			canvas.closeCanvas();
			project.getSimulator().shutDown();
		}
	}

	private static void dispatchKey(Canvas canvas, KeyEvent e) {
		for (KeyListener l : canvas.getKeyListeners()) {
			switch (e.getID()) {
			case KEY_PRESSED: l.keyPressed(e); break;
			case KEY_RELEASED: l.keyReleased(e); break;
			case KEY_TYPED: l.keyTyped(e); break;
			}
		}
	}

	private static void sendDigit(Canvas canvas, char ch, int mods) {
		int code = Character.isDigit(ch) ? (VK_0 + (ch - '0')) : KeyEvent.getExtendedKeyCodeForChar(ch);
		KeyEvent p = new KeyEvent(canvas, KEY_PRESSED, System.currentTimeMillis(), mods, code, ch);
		dispatchKey(canvas, p);
		KeyEvent t = new KeyEvent(canvas, KEY_TYPED, System.currentTimeMillis(), mods, VK_UNDEFINED, ch);
		dispatchKey(canvas, t);
	}

	private static void sendKey(Canvas canvas, int code, int mods) {
		KeyEvent p = new KeyEvent(canvas, KEY_PRESSED, System.currentTimeMillis(), mods, code, CHAR_UNDEFINED);
		dispatchKey(canvas, p);
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
