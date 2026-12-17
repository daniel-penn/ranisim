import java.awt.event.KeyEvent;
import static java.awt.event.KeyEvent.*;
import java.util.HashSet;
import java.util.Set;

import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.generic.ZoomControl;
import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.prefs.Shortcuts.Binding;
import com.cburch.logisim.std.Builtin;
import com.cburch.logisim.tools.ToolShortcuts;

public class ShortcutTest {
	private static final KeyStroke R = KeyStroke.getKeyStroke(VK_R, 0);
	private static final KeyStroke J = KeyStroke.getKeyStroke(VK_J, CTRL_DOWN_MASK);
	private static final KeyStroke Z = KeyStroke.getKeyStroke(VK_Z, CTRL_DOWN_MASK);
	private static final KeyStroke ALT = KeyStroke.getKeyStroke(VK_ALT, 0);

	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> test(args[0]));
	}

	private static void test(String phase) {
		Binding undo = Shortcuts.get("editUndoItem");
		Binding rotate = Shortcuts.get("rotate");
		Binding grid = Shortcuts.get("grid");
		Binding trace = Shortcuts.get("traceWire");
		JMenuItem menu = new JMenuItem();
		Shortcuts.bind(menu, undo.id);
		ZoomControl zoom = new ZoomControl(null);
		InputMap keys = zoom.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		if (phase.equals("read")) {
			check(Shortcuts.owner(R).id.equals("tool/Gates/AND Gate"), "restore component before opening preferences");
			check(rotate.getKey() == null, "cleared default persisted");
			check(J.equals(menu.getAccelerator()), "new menu uses saved binding");
			check(Shortcuts.held(trace.id, ALT_DOWN_MASK), "saved modifier");
			Shortcuts.resetAll();
			check(Shortcuts.owner(R) == rotate && menu.getAccelerator().equals(Z), "reset all");
			return;
		}

		Set<KeyStroke> unique = new HashSet<>();
		for (Binding b : Shortcuts.all()) {
			check(!b.changed(), "unexpected customization " + b.id);
			if (!b.isModifier() && b.original != null) check(unique.add(b.original), "duplicate " + b.id);
		}
		if (phase.equals("reset")) return;

		Builtin builtin = new Builtin();
		Builtin another = new Builtin();
		ToolShortcuts.collect(builtin, (binding, group, tool) -> {
			check(ToolShortcuts.resolve(builtin, binding) == tool, "tool path " + binding.id);
			check(ToolShortcuts.resolve(another, binding) != null, "another project " + binding.id);
		});
		LogisimFile file = LogisimFile.createNew(new Loader(null));
		ToolShortcuts.collect(file, (binding, group, tool) ->
				check(ToolShortcuts.resolve(file, binding) == tool, "local circuit"));
		Binding gate = Shortcuts.get("tool/Gates/AND Gate");
		check(ToolShortcuts.resolve(file, gate) == null, "no implicit library imports");
		file.addLibrary(another.getLibrary("Gates"));
		check(ToolShortcuts.resolve(file, gate) == another.getLibrary("Gates").getTool("AND Gate"),
				"use project's tool");

		check(Shortcuts.conflict(gate, R) == rotate, "conflict detection");
		Shortcuts.assign(gate, R);
		check(rotate.getKey() == null && Shortcuts.owner(R) == gate, "steal binding");
		Shortcuts.assign(grid, J);
		check(keys.get(grid.original) == null && "toggleGrid".equals(keys.get(J)), "live input map");
		Shortcuts.assign(undo, J);
		check(keys.get(J) == null && J.equals(menu.getAccelerator()), "live map to menu");
		Shortcuts.assign(grid, grid.original);
		check("toggleGrid".equals(keys.get(grid.original)), "restore single binding");
		check(Shortcuts.conflict(trace, ALT) == null, "different drag contexts");
		check(Shortcuts.conflict(Shortcuts.get("wheelPan"), KeyStroke.getKeyStroke(VK_CONTROL, 0))
				== Shortcuts.get("wheelZoom"), "wheel conflict");
		Shortcuts.assign(trace, ALT);
		KeyEvent back = new KeyEvent(menu, KEY_PRESSED, 0, ALT_DOWN_MASK | BUTTON1_DOWN_MASK,
				VK_BACK_SPACE, CHAR_UNDEFINED);
		check(Shortcuts.matchesDuringRoute("backspace", back), "retract while tracing");
	}

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
	}
}
