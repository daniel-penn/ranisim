package com.cburch.logisim.tools;

import java.awt.Graphics;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.comp.EndData;
import com.cburch.logisim.data.Location;

/** Predict the junction dots after wire splitting, without editing the circuit. */
public final class WirePreview {
	private final ArrayList<Wire> wires = new ArrayList<>();
	private final Map<Location, Junction> points = new HashMap<>();

	private static class Junction {
		int pins;
		int branches;

		// Overlaps merge on placement. Count each direction only once.
		void add(Wire wire, Location at) {
			if (!wire.getEnd0().equals(at)) branches |= wire.isVertical() ? 1 : 2;
			if (!wire.getEnd1().equals(at)) branches |= wire.isVertical() ? 4 : 8;
		}
	}

	public void add(Wire wire) {
		if (wire.getLength() == 0) return;
		wires.add(wire);
		points.computeIfAbsent(wire.getEnd0(), p -> new Junction());
		points.computeIfAbsent(wire.getEnd1(), p -> new Junction());
	}

	public void add(Component comp, int dx, int dy) {
		if (comp instanceof Wire) {
			Wire w = (Wire) comp;
			add(Wire.create(w.getEnd0().translate(dx, dy), w.getEnd1().translate(dx, dy)));
		} else {
			for (EndData end : comp.getEnds()) {
				Location at = end.getLocation().translate(dx, dy);
				points.computeIfAbsent(at, p -> new Junction()).pins++;
			}
		}
	}

	public void draw(Graphics g, Circuit circuit, Collection<Component> removed) {
		if (wires.isEmpty()) return;
		// A crossing only splits wires when there is a pin or endpoint there.
		for (Wire wire : wires) {
			for (Location at : wire) {
				Junction j = points.get(at);
				if (j == null) {
					for (Component c : circuit.getComponents(at)) {
						if (!removed.contains(c)) {
							j = new Junction();
							points.put(at, j);
							break;
						}
					}
				}
				if (j != null) j.add(wire, at);
			}
		}
		// Probe the shorter of the two lists, so a large paste doesn't scan the
		// entire circuit separately for every new endpoint.
		for (Wire wire : circuit.getWires()) {
			if (removed.contains(wire)) continue;
			if (wire.getLength() / 10 < points.size()) {
				for (Location at : wire) {
					Junction j = points.get(at);
					if (j != null && j.branches != 0) j.add(wire, at);
				}
			} else {
				for (Map.Entry<Location, Junction> entry : points.entrySet()) {
					Location at = entry.getKey();
					Junction j = entry.getValue();
					if (j.branches != 0 && wire.contains(at)) j.add(wire, at);
				}
			}
		}
		for (Map.Entry<Location, Junction> entry : points.entrySet()) {
			Location at = entry.getKey();
			Junction j = entry.getValue();
			if (j.branches == 0) continue;
			int count = j.pins;
			for (Component pin : circuit.getNonWires(at)) {
				if (!removed.contains(pin)) count++;
			}
			if (count + Integer.bitCount(j.branches) > 2) {
				g.fillOval(at.getX() - 4, at.getY() - 4, 8, 8);
			}
		}
	}
}
