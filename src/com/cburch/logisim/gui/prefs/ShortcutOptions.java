package com.cburch.logisim.gui.prefs;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;

import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.prefs.Shortcuts.Binding;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.proj.Projects;
import com.cburch.logisim.std.Builtin;
import com.cburch.logisim.tools.ToolShortcuts;
import com.cburch.logisim.util.LocaleManager;
import com.cburch.logisim.util.StringUtil;

class ShortcutOptions extends OptionsPanel {
	private static final LocaleManager menu = new LocaleManager("resources/logisim", "menu");
	private static final LocaleManager window = new LocaleManager("resources/logisim", "util");

	private static class Row {
		final Binding binding;
		final String group, action;

		Row(Binding binding, String group, String action) {
			this.binding = binding;
			this.group = group;
			this.action = action;
		}

		String value(int column) {
			switch (column) {
			case 0: return group;
			case 1: return action;
			case 2: return Shortcuts.display(binding.getKey());
			default: return Shortcuts.display(binding.original);
			}
		}
	}

	private final Map<Binding, Row> rows = new LinkedHashMap<>();
	private final List<Row> visible = new ArrayList<>();
	private final AbstractTableModel model = new AbstractTableModel() {
		private final String[] headers = {"shortcutGroup", "shortcutAction", "shortcutKey", "shortcutDefault"};
		public int getColumnCount() { return headers.length; }
		public String getColumnName(int col) { return Strings.get(headers[col]); }
		public int getRowCount() { return visible.size(); }
		public Object getValueAt(int row, int col) { return visible.get(row).value(col); }
	};
	private final JTable table = new JTable(model);
	private final JTextField search = new JTextField();
	private final JLabel searchLabel = new JLabel();
	private final JComboBox<String> filter = new JComboBox<>();
	private final JLabel help = new JLabel();
	private final JButton change = new JButton();
	private final JButton clear = new JButton();
	private final JButton reset = new JButton();
	private final JButton resetAll = new JButton();

	ShortcutOptions(PreferencesFrame frame) {
		super(frame, new BorderLayout(8, 8));
		setBorder(BorderFactory.createEmptyBorder(10, 12, 4, 12));
		JPanel top = new JPanel(new BorderLayout(8, 0));
		searchLabel.setLabelFor(search);
		top.add(searchLabel, BorderLayout.WEST);
		top.add(search, BorderLayout.CENTER);
		top.add(filter, BorderLayout.EAST);
		add(top, BorderLayout.NORTH);

		table.setRowHeight(Math.max(24, table.getFont().getSize() + 10));
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setShowVerticalLines(false);
		table.setFillsViewportHeight(true);
		table.setAutoCreateRowSorter(true);
		table.getSelectionModel().addListSelectionListener(e -> updateButtons());
		table.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)
						&& table.rowAtPoint(e.getPoint()) >= 0) record();
			}
		});
		table.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "changeShortcut");
		table.getActionMap().put("changeShortcut", new AbstractAction() {
			public void actionPerformed(ActionEvent event) { record(); }
		});
		add(new JScrollPane(table), BorderLayout.CENTER);

		JPanel bottom = new JPanel(new BorderLayout());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 4));
		buttons.add(change);
		buttons.add(clear);
		buttons.add(reset);
		bottom.add(help, BorderLayout.NORTH);
		bottom.add(buttons, BorderLayout.WEST);
		JPanel defaults = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 4));
		defaults.add(resetAll);
		bottom.add(defaults, BorderLayout.EAST);
		add(bottom, BorderLayout.SOUTH);
		change.addActionListener(e -> record());
		clear.addActionListener(e -> assign(selected(), null));
		reset.addActionListener(e -> restore());
		resetAll.addActionListener(e -> {
			if (JOptionPane.showConfirmDialog(this, Strings.get("shortcutConfirmAll"), getTitle(),
					JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
				Shortcuts.resetAll();
				refresh();
			}
		});
		search.getDocument().addDocumentListener(new DocumentListener() {
			public void changedUpdate(DocumentEvent e) { filterRows(); }
			public void insertUpdate(DocumentEvent e) { filterRows(); }
			public void removeUpdate(DocumentEvent e) { filterRows(); }
		});
		filter.addActionListener(e -> filterRows());
		frame.addWindowListener(new WindowAdapter() {
			public void windowActivated(WindowEvent e) { refresh(); }
		});
	}

	public String getTitle() { return Strings.get("shortcutTitle"); }
	public String getHelpText() { return Strings.get("shortcutHelp"); }

	public void localeChanged() {
		searchLabel.setText(Strings.get("shortcutSearch"));
		help.setText(getHelpText());
		change.setText(Strings.get("shortcutChange"));
		clear.setText(Strings.get("shortcutClear"));
		reset.setText(Strings.get("shortcutReset"));
		resetAll.setText(Strings.get("shortcutResetAll"));
		int index = filter.getSelectedIndex();
		filter.removeAllItems();
		for (String key : new String[] {"shortcutAll", "shortcutCommands", "shortcutTools", "shortcutChanged"}) {
			filter.addItem(Strings.get(key));
		}
		filter.setSelectedIndex(Math.max(0, index));
		model.fireTableStructureChanged();
		int[] widths = {118, 306, 138, 138};
		for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
		refresh();
	}

	private void refresh() {
		rows.clear();
		for (Binding b : Shortcuts.all()) {
			if (b.isTool()) continue;
			String group, label;
			if (b.group.endsWith("Menu")) {
				LocaleManager source = b.group.equals("windowMenu") ? window : menu;
				group = source.get(b.group);
				label = source.get(b.id).replace("%s", "").trim();
			} else {
				group = Strings.get(b.group);
				label = b.group.equals("toolbar")
						? StringUtil.format(Strings.get("shortcutSlot"), b.id.substring(4))
						: Strings.get(b.id);
			}
			rows.put(b, new Row(b, group, label));
		}
		ToolShortcuts.Visitor visitor = (binding, group, tool) -> rows.put(binding,
				new Row(binding, group.isEmpty() ? Strings.get("shortcutCircuits") : group, tool.getDisplayName()));
		ToolShortcuts.collect(new Builtin(), visitor);
		for (Project project : Projects.getOpenProjects()) {
			ToolShortcuts.collect(project.getLogisimFile(), visitor);
		}
		// Keep saved assignments accessible even with that library closed.
		for (Binding b : Shortcuts.all()) {
			if (b.isTool() && b.changed() && !rows.containsKey(b)) {
				rows.put(b, new Row(b, Strings.get("shortcutUnavailable"), b.id.substring(5)));
			}
		}
		filterRows();
	}

	private Binding selected() {
		int index = table.getSelectedRow();
		return index < 0 ? null : visible.get(table.convertRowIndexToModel(index)).binding;
	}

	private void filterRows() {
		Binding keep = selected();
		visible.clear();
		String query = search.getText().trim().toLowerCase(Locale.ROOT);
		int category = filter.getSelectedIndex();
		for (Row row : rows.values()) {
			Binding b = row.binding;
			if ((category == 1 && b.isTool()) || (category == 2 && !b.isTool())
					|| (category == 3 && !b.changed())) continue;
			String text = row.group + " " + row.action + " " + row.value(2) + " " + row.value(3);
			if (text.toLowerCase(Locale.ROOT).contains(query)) visible.add(row);
		}
		model.fireTableDataChanged();
		int i = visible.indexOf(rows.get(keep));
		if (i >= 0) {
			int view = table.convertRowIndexToView(i);
			table.setRowSelectionInterval(view, view);
		}
		updateButtons();
	}

	private void updateButtons() {
		Binding b = selected();
		change.setEnabled(b != null);
		clear.setEnabled(b != null && b.getKey() != null);
		reset.setEnabled(b != null && b.changed());
		resetAll.setEnabled(rows.keySet().stream().anyMatch(Binding::changed));
	}

	private void assign(Binding binding, KeyStroke key) {
		Shortcuts.assign(binding, key);
		filterRows();
	}

	private String conflict(Binding binding, KeyStroke key) {
		Binding owner = Shortcuts.conflict(binding, key);
		if (owner == null) return null;
		Row row = rows.get(owner);
		return StringUtil.format(Strings.get("shortcutConflict"), row.group + " / " + row.action);
	}

	private void restore() {
		Binding b = selected();
		String warning = conflict(b, b.original);
		if (warning == null || JOptionPane.showConfirmDialog(this, warning, getTitle(),
				JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) assign(b, b.original);
	}

	private void record() {
		Binding b = selected();
		if (b == null) return;
		Recorder dialog = new Recorder(b);
		KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
		manager.addKeyEventDispatcher(dialog);
		try {
			dialog.setVisible(true);
		} finally {
			manager.removeKeyEventDispatcher(dialog);
			dialog.dispose();
		}
	}

	private class Recorder extends JDialog implements KeyEventDispatcher {
		private final Binding binding;
		private final JLabel key = new JLabel(" ", SwingConstants.CENTER);
		private final JLabel notice = new JLabel(Strings.get("shortcutPress"), SwingConstants.CENTER);
		private final JButton apply = new JButton(Strings.get("shortcutAssign"));
		private KeyStroke candidate;

		Recorder(Binding b) {
			super(getPreferencesFrame(), Strings.get("shortcutTitle"), true);
			binding = b;
			if (b.isModifier()) notice.setText(Strings.get("shortcutHold"));
			Row row = rows.get(b);
			JPanel content = new JPanel(new BorderLayout(10, 12));
			content.setBorder(BorderFactory.createEmptyBorder(16, 22, 8, 22));
			content.add(new JLabel(row.group + " / " + row.action, SwingConstants.CENTER), BorderLayout.NORTH);
			key.setFocusable(true);
			key.setFont(key.getFont().deriveFont(Font.BOLD, 21f));
			content.add(key, BorderLayout.CENTER);
			JPanel bottom = new JPanel(new BorderLayout(6, 8));
			bottom.add(notice, BorderLayout.NORTH);
			JButton cancel = new JButton(Strings.get("shortcutCancel"));
			cancel.addActionListener(e -> dispose());
			apply.setEnabled(false);
			apply.addActionListener(e -> {
				assign(binding, candidate);
				dispose();
			});
			JPanel buttons = new JPanel();
			buttons.add(cancel);
			buttons.add(apply);
			bottom.add(buttons, BorderLayout.SOUTH);
			content.add(bottom, BorderLayout.SOUTH);
			setContentPane(content);
			pack();
			setSize(Math.max(460, getWidth()), getHeight());
			setLocationRelativeTo(getPreferencesFrame());
		}

		public boolean dispatchKeyEvent(KeyEvent e) {
			// Tab to the dialog buttons to finish recording using the keyboard alone.
			if (!isActive() || e.getKeyCode() == KeyEvent.VK_TAB || getFocusOwner() instanceof JButton) {
				return false;
			}
			if (e.getID() != KeyEvent.KEY_PRESSED) return true;
			int code = e.getKeyCode();
			boolean modifier = code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_ALT
					|| code == KeyEvent.VK_CONTROL || code == KeyEvent.VK_META;
			if (code == KeyEvent.VK_UNDEFINED || code == KeyEvent.VK_ALT_GRAPH) return true;
			if (binding.isModifier() != modifier) return true;
			candidate = modifier ? KeyStroke.getKeyStroke(code, 0) : Shortcuts.stroke(e);
			key.setText(Shortcuts.display(candidate));
			String warning = conflict(binding, candidate);
			String error = null;
			if (!modifier && !binding.isTool() && !binding.group.equals("editor")
					&& !e.isControlDown() && !e.isAltDown() && !e.isMetaDown()
					&& e.getKeyChar() != KeyEvent.CHAR_UNDEFINED && !Character.isISOControl(e.getKeyChar())) {
				error = Strings.get("shortcutGlobal");
			}
			apply.setEnabled(error == null);
			apply.setText(Strings.get(warning == null ? "shortcutAssign" : "shortcutReassign"));
			String hint = Strings.get(modifier ? "shortcutHold" : "shortcutPress");
			notice.setText(error != null ? error : warning == null ? hint : warning);
			if (getPreferredSize().width > getWidth()) {
				pack();
				setLocationRelativeTo(getPreferencesFrame());
			}
			return true;
		}
	}
}
