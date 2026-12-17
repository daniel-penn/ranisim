/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.tools.key;

import java.awt.event.KeyEvent;

import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.Direction;
import com.cburch.logisim.prefs.Shortcuts;

public class DirectionConfigurator implements KeyConfigurator, Cloneable {
	private Attribute<Direction> attr;
	private int modsEx;
	
	public DirectionConfigurator(Attribute<Direction> attr, int modifiersEx) {
		this.attr = attr;
		this.modsEx = modifiersEx;
	}
	
	@Override
	public DirectionConfigurator clone() {
		try {
			return (DirectionConfigurator) super.clone();
		} catch (CloneNotSupportedException e) {
			e.printStackTrace();
			return null;
		}
	}
	
	public KeyConfigurationResult keyEventReceived(KeyConfigurationEvent event) {
		if (event.getType() != KeyConfigurationEvent.KEY_PRESSED) return null;
		KeyEvent e = event.getKeyEvent();
		Direction value = null;
		if (modsEx == KeyEvent.ALT_DOWN_MASK) {
			if (Shortcuts.matches("labelUp", e)) value = Direction.NORTH;
			else if (Shortcuts.matches("labelDown", e)) value = Direction.SOUTH;
			else if (Shortcuts.matches("labelLeft", e)) value = Direction.WEST;
			else if (Shortcuts.matches("labelRight", e)) value = Direction.EAST;
		} else if (e.getModifiersEx() == modsEx) {
			switch (e.getKeyCode()) {
			case KeyEvent.VK_UP: value = Direction.NORTH; break;
			case KeyEvent.VK_DOWN: value = Direction.SOUTH; break;
			case KeyEvent.VK_LEFT: value = Direction.WEST; break;
			case KeyEvent.VK_RIGHT: value = Direction.EAST; break;
			}
		}
		if (value == null) return null;
		event.consume();
		return new KeyConfigurationResult(event, attr, value);
	}
}
