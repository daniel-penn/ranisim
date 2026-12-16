package com.cburch.logisim.data;

import java.util.Objects;
import javax.swing.JComboBox;

/** A bounded numeric attribute. Typing must match a whole choice, never a prefix. */
public final class NumericComboBox<T> extends JComboBox<T> {
	NumericComboBox(T[] choices, T value) {
		super(choices);
		setEditable(true);
		setSelectedItem(value);
	}

	public String input() {
		return Objects.toString(getEditor().getItem(), "").trim();
	}

	public T exactValue() {
		// Tab can commit a table cell before Swing updates the dropdown selection.
		String text = input();
		for (int i = 0; i < getItemCount(); i++) {
			T choice = getItemAt(i);
			if (choice.toString().equals(text)) return choice;
		}
		return null;
	}
}
