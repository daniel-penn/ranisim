package com.cburch.logisim.gui.main;

import java.awt.Container;
import java.awt.event.MouseEvent;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.comp.ComponentFactory;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.generic.AttrTable;
import com.cburch.logisim.gui.generic.ChoiceControl;
import com.cburch.logisim.gui.generic.EditorScale;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.gates.Gates;
import com.cburch.logisim.tools.AddTool;

public class ToggleTest {
	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			Project project = new Project(LogisimFile.createNew(new Loader(null)));
			try {
				checkTable(project);
				checkStandalone();
			} finally {
				project.getSimulator().shutDown();
			}
		});
	}

	private static void checkTable(Project project) {
		AddTool tool = (AddTool) new Gates().getTool("AND Gate");
		ComponentFactory factory = tool.getFactory();
		AttributeSet attrs = factory.createAttributeSet();
		@SuppressWarnings("unchecked")
		com.cburch.logisim.data.Attribute<Integer> inputs =
				(com.cburch.logisim.data.Attribute<Integer>) attrs.getAttribute("inputs");
		attrs.setValue(inputs, 8);
		Component gate = factory.createComponent(Location.create(150, 100), attrs);
		CircuitMutation change = new CircuitMutation(project.getCurrentCircuit());
		change.add(gate);
		change.execute();
		AttrTable panel = new AttrTable(null);
		panel.setAttrTableModel(new AttrTableComponentModel(project, project.getCurrentCircuit(), gate));
		JTable table = find(panel);
		table.setSize(240, 600);
		table.doLayout();
		int row = attrs.getAttributes().indexOf(attrs.getAttribute("negate0"));
		check(row >= 0 && hasSwitch(table, row), "toggle displayed");
		MouseEvent hover = new MouseEvent(table, MouseEvent.MOUSE_MOVED, 0, 0,
				145, row * 20 + 10, 0, false);
		check(table.getToolTipText(hover) == null, "no duplicate hover label");
		table.getColumnModel().getColumn(1).setWidth(35);
		check(table.getValueAt(row, 1).equals(table.getToolTipText(hover)), "clipped label still readable");
		table.doLayout();
		check(!hasSwitch(table, 0), "ordinary selector unaffected");
		press(table, row);
		release(table, row, 80);
		check(!table.isEditing() && negated(attrs, 0), "click flips without editing");
		Action first = project.getLastAction();
		press(table, row);
		drag(table, row + 3);
		check(!negated(attrs, 1) && project.getLastAction() == first, "wait for release");
		release(table, row + 3, 600);
		for (int i = 0; i < 5; i++) check(negated(attrs, i) == (i < 4), "paint true");
		project.undoAction();
		check(project.getLastAction() == first && negated(attrs, 0) && !negated(attrs, 3), "one undo");
		project.redoAction();
		check(negated(attrs, 3), "redo");
		int fontSize = table.getFont().getSize();
		double large = EditorScale.forScreen(new java.awt.Rectangle(3840, 2160));
		EditorScale.apply(panel, large);
		check(table.getRowHeight() == 40 && table.getFont().getSize() == 2 * fontSize, "4K sizing");
		// Start on No in a mixed range, then repeat over all eight inputs.
		for (boolean expected : new boolean[] {true, false, true}) {
			press(table, row + 7);
			drag(table, row);
			release(table, row, 600);
			for (int i = 0; i < 8; i++) check(negated(attrs, i) == expected, "uniform range");
		}
		project.undoAction();
		for (int i = 0; i < 8; i++) check(!negated(attrs, i), "undo eight together");

		EditorScale.apply(panel, EditorScale.forScreen(new java.awt.Rectangle(1920, 1080)));
		check(table.getRowHeight() == 20 && table.getFont().getSize() == fontSize, "restore 1080p sizing");

		AddTool not = (AddTool) new Gates().getTool("NOT Gate");
		panel.setAttrTableModel(new AttrTableToolModel(project, not));
		attrs = not.getAttributeSet();
		row = attrs.getAttributes().indexOf(attrs.getAttribute("size"));
		check(hasSwitch(table, row), "two non-boolean options");
		Object old = attrs.getValue(attrs.getAttribute("size"));
		press(table, row);
		release(table, row, 30);
		check(old != attrs.getValue(attrs.getAttribute("size")), "toggle tool setting");
		project.undoAction();
		check(old == attrs.getValue(attrs.getAttribute("size")), "undo tool setting");
	}

	private static boolean negated(AttributeSet attrs, int i) {
		return Boolean.TRUE.equals(attrs.getValue(attrs.getAttribute("negate" + i)));
	}

	private static boolean hasSwitch(JTable table, int row) {
		return ((JLabel) table.prepareRenderer(table.getCellRenderer(row, 1), row, 1)).getIcon() != null;
	}

	private static void checkStandalone() {
		JComboBox<String> box = new JComboBox<>(new String[]{"A", "B"});
		ChoiceControl control = new ChoiceControl(box);
		JButton button = (JButton) control.getComponent(1);
		check(!box.isVisible() && button.isVisible(), "two choices use switch");
		button.doClick(0);
		check(box.getSelectedIndex() == 1 && "B".equals(button.getText()), "button updates model");
		box.addItem("C");
		check(box.isVisible() && !button.isVisible(), "more options restore dropdown");
		box.removeItem("C");
		check(button.isVisible(), "switch returns");
	}

	private static JTable find(Container parent) {
		if (parent instanceof JTable) return (JTable) parent;
		for (java.awt.Component child : parent.getComponents()) {
			if (child instanceof Container) {
				JTable result = find((Container) child);
				if (result != null) return result;
			}
		}
		return null;
	}

	private static void press(JTable table, int row) {
		mouse(table, row, MouseEvent.MOUSE_PRESSED, 0);
	}

	private static void drag(JTable table, int row) {
		mouse(table, row, MouseEvent.MOUSE_DRAGGED, 500);
	}

	private static void release(JTable table, int row, long time) {
		mouse(table, row, MouseEvent.MOUSE_RELEASED, time);
	}

	private static void mouse(JTable table, int row, int id, long time) {
		table.dispatchEvent(new MouseEvent(table, id, time,
				id == MouseEvent.MOUSE_RELEASED ? 0 : MouseEvent.BUTTON1_DOWN_MASK,
				180, row * table.getRowHeight() + table.getRowHeight() / 2, 1, false,
				id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1));
	}

	private static void check(boolean result, String msg) {
		if (!result) throw new AssertionError(msg);
	}
}
