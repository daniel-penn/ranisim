package com.cburch.logisim.gui.generic;

import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;

/** Keep the original selection model and listeners, even for dynamic lists of outputs. */
public final class ChoiceControl extends JPanel implements ListDataListener {
	private final JComboBox<?> choices;
	private final JButton toggle = new JButton();

	public ChoiceControl(JComboBox<?> choices) {
		super(new CardLayout());
		this.choices = choices;
		add(choices, "list");
		add(toggle, "toggle");
		toggle.addActionListener(e -> choices.setSelectedIndex(choices.getSelectedIndex() == 0 ? 1 : 0));
		choices.addItemListener(e -> refresh());
		choices.getModel().addListDataListener(this);
		choices.addPropertyChangeListener("enabled", e -> refresh());
		refresh();
	}

	public void contentsChanged(ListDataEvent e) { refresh(); }
	public void intervalAdded(ListDataEvent e) { refresh(); }
	public void intervalRemoved(ListDataEvent e) { refresh(); }

	public void refresh() {
		boolean two = choices.getItemCount() == 2;
		if (two) {
			toggle.setEnabled(choices.isEnabled());
			toggle.setText(String.valueOf(choices.getSelectedItem()));
			int index = choices.getSelectedIndex();
			toggle.setIcon(index == 1 ? Switch.ON : Switch.OFF);
			toggle.setToolTipText(String.valueOf(choices.getItemAt(index == 0 ? 1 : 0)));
		}
		((CardLayout) getLayout()).show(this, two ? "toggle" : "list");
	}

	enum Switch implements Icon {
		OFF, ON, MIXED;
		public int getIconWidth() { return 23; }
		public int getIconHeight() { return 14; }

		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D copy = (Graphics2D) g.create();
			copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			copy.setColor(this == ON ? new Color(34, 118, 175) : new Color(118, 125, 133));
			copy.fillRoundRect(x + 1, y + 1, 22, 12, 12, 12);
			copy.setColor(Color.WHITE);
			if (this == MIXED) copy.fillRect(x + 8, y + 6, 8, 2);
			else copy.fillOval(x + (this == ON ? 12 : 3), y + 3, 8, 8);
			copy.dispose();
		}
	}
}
