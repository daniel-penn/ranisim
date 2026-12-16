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
		int modifiers = event.getModifiersEx();
		if (modifiers == KeyEvent.SHIFT_DOWN_MASK && event.getKeyCode() == KeyEvent.VK_R) {
			return Direction::getLeft;
		}
		if (modifiers != 0) return null;
		switch (event.getKeyCode()) {
		case KeyEvent.VK_R:     return Direction::getRight;
		case KeyEvent.VK_UP:    return d -> Direction.NORTH;
		case KeyEvent.VK_DOWN:  return d -> Direction.SOUTH;
		case KeyEvent.VK_LEFT:  return d -> Direction.WEST;
		case KeyEvent.VK_RIGHT: return d -> Direction.EAST;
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
