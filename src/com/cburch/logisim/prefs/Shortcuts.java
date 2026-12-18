package com.cburch.logisim.prefs;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import static java.awt.event.KeyEvent.*;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import javax.swing.InputMap;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;

/** Application-wide shortcuts. GUI registrations and edits run on the Swing event thread. */
public final class Shortcuts {
	private static final int MENU = GraphicsEnvironment.isHeadless() ? CTRL_DOWN_MASK
			: Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
	private static final int MODS = CTRL_DOWN_MASK | ALT_DOWN_MASK | SHIFT_DOWN_MASK
			| META_DOWN_MASK | ALT_GRAPH_DOWN_MASK;
	private static final String PREFIX = "shortcut.";
	private static final Map<String, Binding> bindings = new LinkedHashMap<>();
	private static final Map<KeyStroke, Binding> owners = new LinkedHashMap<>();

	// Never retain a window through one of its controls or actions.
	private static final Map<JMenuItem, Binding> menus = new WeakHashMap<>();
	private static final Map<InputMap, Map<Binding, String>> maps = new WeakHashMap<>();

	public static final class Binding {
		public final String id;
		public final String group;
		public final KeyStroke original;
		private KeyStroke key;

		private Binding(String id, String group, KeyStroke original) {
			this.id = id;
			this.group = group;
			this.original = key = original;
		}

		public KeyStroke getKey() { return key; }
		public boolean isModifier() { return group.equals("drag") || group.equals("wheel"); }
		public boolean isTool() { return id.startsWith("tool/"); }
		public boolean changed() { return !java.util.Objects.equals(original, key); }
	}

	private Shortcuts() { }

	private static void add(String group, String id, int code, int mods) {
		KeyStroke key = code == VK_UNDEFINED ? null : KeyStroke.getKeyStroke(code, mods);
		bindings.put(id, new Binding(id, group, key));
	}

	static {
		// Menu names double as stable preference IDs and translation keys.
		add("fileMenu", "fileNewItem", VK_N, MENU);
		add("fileMenu", "fileOpenItem", VK_O, MENU);
		add("fileMenu", "fileCloseItem", VK_W, MENU | SHIFT_DOWN_MASK);
		add("fileMenu", "fileSaveItem", VK_S, MENU);
		add("fileMenu", "fileSaveAsItem", VK_S, MENU | SHIFT_DOWN_MASK);
		add("fileMenu", "fileExportImageItem", VK_UNDEFINED, 0);
		add("fileMenu", "filePrintItem", VK_P, MENU);
		add("fileMenu", "filePreferencesItem", VK_UNDEFINED, 0);
		add("fileMenu", "fileQuitItem", VK_Q, MENU);
		add("editMenu", "editUndoItem", VK_Z, MENU);
		add("editMenu", "editRedoItem", VK_Y, MENU);
		add("editMenu", "editCutItem", VK_X, MENU);
		add("editMenu", "editCopyItem", VK_C, MENU);
		add("editMenu", "editPasteItem", VK_V, MENU);
		add("editMenu", "editClearItem", VK_DELETE, 0);
		add("editMenu", "editDuplicateItem", VK_D, MENU);
		add("editMenu", "editSelectAllItem", VK_A, MENU);
		add("editMenu", "editRaiseItem", VK_UP, MENU);
		add("editMenu", "editLowerItem", VK_DOWN, MENU);
		add("editMenu", "editRaiseTopItem", VK_UP, MENU | SHIFT_DOWN_MASK);
		add("editMenu", "editLowerBottomItem", VK_DOWN, MENU | SHIFT_DOWN_MASK);
		add("editMenu", "editAddControlItem", VK_UNDEFINED, 0);
		add("editMenu", "editRemoveControlItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectAddCircuitItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectLoadBuiltinItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectLoadLogisimItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectLoadJarItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectUnloadLibrariesItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectMoveCircuitUpItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectMoveCircuitDownItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectSetAsMainItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectRemoveCircuitItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectRevertAppearanceItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectEditCircuitLayoutItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectEditCircuitAppearanceItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectViewToolboxItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectViewSimulationItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectAnalyzeCircuitItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectGetCircuitStatisticsItem", VK_UNDEFINED, 0);
		add("projectMenu", "projectOptionsItem", VK_UNDEFINED, 0);
		add("simulateMenu", "simulateRunItem", VK_E, MENU);
		add("simulateMenu", "simulateResetItem", VK_R, MENU);
		add("simulateMenu", "simulateStepItem", VK_I, MENU);
		add("simulateMenu", "simulateTickOnceItem", VK_T, MENU);
		add("simulateMenu", "simulateTickItem", VK_K, MENU);
		add("simulateMenu", "simulateLogItem", VK_UNDEFINED, 0);
		add("simulateMenu", "simulateDownStateMenu", VK_RIGHT, MENU);
		add("simulateMenu", "simulateUpStateMenu", VK_LEFT, MENU);
		add("windowMenu", "windowMinimizeItem", VK_M, MENU);
		add("windowMenu", "windowZoomItem", VK_UNDEFINED, 0);
		add("windowMenu", "windowCloseItem", VK_W, MENU);
		add("helpMenu", "helpTutorialItem", VK_UNDEFINED, 0);
		add("helpMenu", "helpGuideItem", VK_UNDEFINED, 0);
		add("helpMenu", "helpLibraryItem", VK_UNDEFINED, 0);
		add("helpMenu", "helpAboutItem", VK_UNDEFINED, 0);
		add("editor", "backspace", VK_BACK_SPACE, 0);
		add("editor", "insert", VK_INSERT, 0);
		add("editor", "rotate", VK_R, 0);
		add("editor", "rotateBack", VK_R, SHIFT_DOWN_MASK);
		add("editor", "confirm", VK_ENTER, 0);
		add("editor", "cancel", VK_ESCAPE, 0);
		direction("Left", VK_LEFT);
		direction("Right", VK_RIGHT);
		direction("Up", VK_UP);
		direction("Down", VK_DOWN);
		add("view", "zoomIn", VK_EQUALS, MENU);
		add("view", "zoomInShift", VK_EQUALS, MENU | SHIFT_DOWN_MASK);
		add("view", "zoomInPlus", VK_PLUS, MENU);
		add("view", "zoomInShiftPlus", VK_PLUS, MENU | SHIFT_DOWN_MASK);
		add("view", "zoomInPad", VK_ADD, MENU);
		add("view", "zoomOut", VK_MINUS, MENU);
		add("view", "zoomOutPad", VK_SUBTRACT, MENU);
		add("view", "grid", VK_G, MENU);
		add("view", "zoomReset", VK_0, MENU | SHIFT_DOWN_MASK);
		for (int i = 1; i <= 10; i++) add("toolbar", "slot" + i, VK_0 + i % 10, MENU);
		add("drag", "traceWire", VK_SHIFT, 0);
		add("drag", "invertTool", VK_ALT, 0);
		add("drag", "extendSelection", VK_SHIFT, 0);
		add("drag", "toggleConnect", VK_SHIFT, 0);
		add("wheel", "wheelPan", VK_SHIFT, 0);
		add("wheel", "wheelZoom", VK_CONTROL, 0);
		add("wheel", "wheelZoomAlt", VK_META, 0);
		load();
	}

	private static void direction(String name, int code) {
		add("editor", "move" + name, code, 0);
		add("editor", "detach" + name, code, SHIFT_DOWN_MASK);
		add("editor", "label" + name, code, ALT_DOWN_MASK);
	}

	public static Binding tool(String id) {
		return bindings.computeIfAbsent(id, name -> new Binding(name, "tools", null));
	}

	public static Collection<Binding> all() {
		return Collections.unmodifiableCollection(bindings.values());
	}

	public static Binding get(String id) {
		Binding binding = bindings.get(id);
		if (binding == null) throw new IllegalArgumentException(id);
		return binding;
	}

	public static Binding owner(KeyStroke key) { return owners.get(key); }

	// Different gestures can share a modifier. Only wheel actions compete.
	public static Binding conflict(Binding target, KeyStroke key) {
		if (key == null) return null;
		if (!target.isModifier()) return owner(key) == target ? null : owner(key);
		if (target.group.equals("wheel")) {
			for (Binding b : all()) {
				if (b != target && b.group.equals("wheel") && key.equals(b.key)) return b;
			}
		}
		return null;
	}

	public static boolean modifierKey(String id, KeyEvent event) {
		KeyStroke key = get(id).key;
		return key != null && key.getKeyCode() == event.getKeyCode();
	}

	private static int mask(String id) {
		KeyStroke key = get(id).key;
		if (key == null) return 0;
		switch (key.getKeyCode()) {
		case VK_SHIFT: return SHIFT_DOWN_MASK;
		case VK_CONTROL: return CTRL_DOWN_MASK;
		case VK_ALT: return ALT_DOWN_MASK;
		case VK_META: return META_DOWN_MASK;
		default: return 0;
		}
	}

	public static boolean held(String id, int modifiers) {
		return (modifiers & mask(id)) != 0;
	}

	public static KeyStroke stroke(KeyEvent event) {
		return KeyStroke.getKeyStroke(event.getKeyCode(), event.getModifiersEx() & MODS);
	}

	public static boolean matches(String id, KeyEvent event) {
		return get(id) == owner(stroke(event));
	}

	public static boolean matchesWithModifier(String id, KeyEvent event, String modifierId) {
		int mods = event.getModifiersEx() & MODS;
		return matches(id, event) || get(id) == owner(
				KeyStroke.getKeyStroke(event.getKeyCode(), mods & ~mask(modifierId)));
	}

	public static boolean matchesIgnoring(String id, KeyEvent event, String... modifierIds) {
		if (matches(id, event)) return true;
		int mods = event.getModifiersEx() & MODS;
		for (String modifierId : modifierIds) {
			mods &= ~mask(modifierId);
		}
		return get(id) == owner(KeyStroke.getKeyStroke(event.getKeyCode(), mods));
	}

	// The tracing modifier may already be held when retracting or cancelling.
	public static boolean matchesDuringRoute(String id, KeyEvent event) {
		return matchesWithModifier(id, event, "traceWire");
	}

	public static boolean deletes(KeyEvent event) {
		return matches("editClearItem", event) || matches("backspace", event);
	}

	public static String display(KeyStroke key) {
		if (key == null) return "";
		String mods = InputEvent.getModifiersExText(key.getModifiers() & MODS);
		return (mods.isEmpty() ? "" : mods + "+") + KeyEvent.getKeyText(key.getKeyCode());
	}

	private static void load() {
		Preferences prefs = AppPreferences.getPrefs();
		try {
			for (String name : prefs.keys()) {
				if (!name.startsWith(PREFIX)) continue;
				String[] parts = prefs.get(name, "").split(":", 3);
				if (parts.length != 3) continue;
				String id = parts[2];
				Binding b = id.startsWith("tool/") ? tool(id) : bindings.get(id);
				if (b == null) continue;
				try {
					int code = Integer.parseInt(parts[0]);
					int mods = Integer.parseInt(parts[1]);
					b.key = code == VK_UNDEFINED ? null : KeyStroke.getKeyStroke(code, mods & MODS);
				} catch (NumberFormatException ignored) { /* Keep this action's default. */ }
			}
		} catch (BackingStoreException e) {
			System.err.println("Unable to read shortcuts: " + e);
		}
		for (Binding b : all()) {
			if (!b.isModifier() && b.key != null) owners.put(b.key, b);
		}
	}

	private static void save(Binding b, KeyStroke key) {
		// Library paths can exceed Preferences.MAX_KEY_LENGTH.
		String name = PREFIX + UUID.nameUUIDFromBytes(b.id.getBytes(StandardCharsets.UTF_8));
		if (!b.isModifier() && b.key != null) owners.remove(b.key, b);
		b.key = key;
		if (!b.isModifier() && key != null) owners.put(key, b);
		Preferences prefs = AppPreferences.getPrefs();
		if (b.changed()) {
			String value = key == null ? "0:0" : key.getKeyCode() + ":" + (key.getModifiers() & MODS);
			prefs.put(name, value + ":" + b.id);
		} else {
			prefs.remove(name);
		}
	}

	/** Caller must confirm any conflict before reassigning. */
	public static void assign(Binding b, KeyStroke key) {
		Binding other = conflict(b, key);
		if (other != null) save(other, null);
		save(b, key);
		refresh();
	}

	public static void resetAll() {
		for (Binding b : all()) if (b.changed()) save(b, b.original);
		refresh();
	}

	public static void bind(JMenuItem item, String id) {
		Binding b = id == null ? null : get(id);
		if (b == null) menus.remove(item);
		else menus.put(item, b);
		item.setAccelerator(b == null ? null : b.key);
	}

	public static void bind(InputMap map, String action, String id) {
		Binding b = get(id);
		maps.computeIfAbsent(map, k -> new LinkedHashMap<>()).put(b, action);
		install(map, b, action);
	}

	private static void install(InputMap map, Binding b, String action) {
		// Mask inherited scroll-pane arrows when the user removes their binding.
		if (b.original != null && b.changed() && map.get(b.original) != null
				&& !maps.get(map).containsKey(owner(b.original))) {
			map.put(b.original, "none");
		}
		if (b.key != null) map.put(b.key, action);
	}

	private static void refresh() {
		menus.forEach((item, b) -> item.setAccelerator(b.key));
		maps.forEach((map, actions) -> {
			KeyStroke[] keys = map.keys();
			if (keys != null) {
				for (KeyStroke key : keys) if (actions.containsValue(map.get(key))) map.remove(key);
			}
			actions.forEach((b, action) -> install(map, b, action));
		});
	}
}
