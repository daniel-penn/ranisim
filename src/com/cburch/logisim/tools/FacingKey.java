package com.cburch.logisim.tools;

import java.awt.event.KeyEvent;
import java.util.function.UnaryOperator;

import com.cburch.logisim.comp.ComponentFactory;
import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Direction;

/** Facing changes shared by component placement and selection. */
final class FacingKey {
	private FacingKey() { }

	static UnaryOperator<Direction> forEvent(KeyEvent event) {
		if (event.getKeyCode() != KeyEvent.VK_R) return null;
		switch (event.getModifiersEx() & ~KeyEvent.BUTTON1_DOWN_MASK) {
		case 0: return Direction::getRight;
		case KeyEvent.SHIFT_DOWN_MASK: return Direction::getLeft;
		default: return null;
		}
	}

	static Direction arrow(KeyEvent event) {
		int mods = event.getModifiersEx() & ~KeyEvent.BUTTON1_DOWN_MASK;
		if (mods != 0 && mods != KeyEvent.SHIFT_DOWN_MASK) return null;
		switch (event.getKeyCode()) {
		case KeyEvent.VK_LEFT:  return Direction.WEST;
		case KeyEvent.VK_RIGHT: return Direction.EAST;
		case KeyEvent.VK_UP:    return Direction.NORTH;
		case KeyEvent.VK_DOWN:  return Direction.SOUTH;
		default: return null;
		}
	}

	@SuppressWarnings("unchecked")
	static Attribute<Direction> attribute(ComponentFactory factory, AttributeSet attrs) {
		if (factory == null) return null;
		Attribute<Direction> attr = (Attribute<Direction>) factory.getFeature(
				ComponentFactory.FACING_ATTRIBUTE_KEY, attrs);
		return attr == null || attrs.isReadOnly(attr) || attrs.getValue(attr) == null ? null : attr;
	}
}
