package com.cburch.logisim.tools;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.prefs.Shortcuts.Binding;

/** Store names only. Each layout must use its own project's tools and attributes. */
public final class ToolShortcuts {
	private ToolShortcuts() { }

	public interface Visitor {
		void visit(Binding binding, String library, Tool tool);
	}

	public static void collect(Library root, Visitor visitor) {
		collect(root, "tool/", "", visitor,
				Collections.newSetFromMap(new IdentityHashMap<Library, Boolean>()));
	}

	private static void collect(Library library, String path, String group,
			Visitor visitor, Set<Library> ancestors) {
		if (!ancestors.add(library)) return;
		for (Tool tool : library.getTools()) {
			visitor.visit(Shortcuts.tool(path + escape(tool.getName())), group, tool);
		}
		for (Library child : library.getLibraries()) {
			String label = group.isEmpty() ? child.getDisplayName() : group + " / " + child.getDisplayName();
			collect(child, path + escape(child.getName()) + "/", label, visitor, ancestors);
		}
		ancestors.remove(library);
	}

	private static String escape(String name) {
		return name.replace("%", "%25").replace("/", "%2F");
	}

	private static String unescape(String name) {
		return name.replace("%2F", "/").replace("%25", "%");
	}

	public static Tool resolve(Library library, Binding binding) {
		String[] path = binding.id.split("/", -1);
		for (int i = 1; i < path.length - 1; i++) {
			library = library.getLibrary(unescape(path[i]));
			if (library == null) return null;
		}
		return library.getTool(unescape(path[path.length - 1]));
	}
}
