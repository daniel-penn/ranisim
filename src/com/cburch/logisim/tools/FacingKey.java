package com.cburch.logisim.tools;

import java.awt.event.KeyEvent;
import java.util.function.UnaryOperator;

import com.cburch.logisim.comp.ComponentFactory;
import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Direction;
import com.cburch.logisim.prefs.Shortcuts;

/** Facing changes shared by component placement and selection. */
final class FacingKey {
	private FacingKey() { }

	static UnaryOperator<Direction> forEvent(KeyEvent event) {
		if (Shortcuts.matches("rotate", event)) return Direction::getRight;
		if (Shortcuts.matches("rotateBack", event)) return Direction::getLeft;
		return null;
	}

	static Direction arrow(KeyEvent event) {
		Shortcuts.Binding binding = Shortcuts.owner(Shortcuts.stroke(event));
		if (binding == null) return null;
		switch (binding.id) {
		case "moveLeft":  case "detachLeft":  return Direction.WEST;
		case "moveRight": case "detachRight": return Direction.EAST;
		case "moveUp":    case "detachUp":    return Direction.NORTH;
		case "moveDown":  case "detachDown":  return Direction.SOUTH;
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
