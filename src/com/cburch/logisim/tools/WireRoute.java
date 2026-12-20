package com.cburch.logisim.tools;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.util.GraphicsUtil;

/** One Shift-drag. Only the preview changes until the mouse is released. */
final class WireRoute {
	private final Circuit circuit;
	private final ArrayList<Location> points = new ArrayList<>();
	private final Set<Component> removed = new HashSet<>();
	private final ArrayList<Wire> added = new ArrayList<>();
	private Wire partial;
	private Wire cut;
	private Wire remainder;

	WireRoute(Circuit circuit, Location start) {
		this.circuit = circuit;
		points.add(start);
	}

	WireRoute(WireRoute prefix) {
		circuit = prefix.circuit;
		points.addAll(prefix.points);
		preview();
	}

	Location tip() {
		return points.get(points.size() - 1);
	}

	Set<Component> hidden() {
		return removed;
	}

	void moveTo(Location next) {
		int last = points.size() - 1;
		Location tip = points.get(last);
		if (tip.equals(next)) return;
		int dx = next.getX() - tip.getX();
		int dy = next.getY() - tip.getY();
		if (dx != 0 && dy != 0) {
			// A coalesced mouse event may skip a grid corner. Finish the
			// current leg first, including when backing out around a bend.
			boolean horizontal = last == 0 ? Math.abs(dx) >= Math.abs(dy)
					: points.get(last - 1).getY() == tip.getY();
			append(horizontal ? tip.translate(dx, 0) : tip.translate(0, dy));
		}
		append(next);
		preview();
	}

	private void append(Location next) {
		int last = points.size() - 1;
		if (last > 0) {
			Location base = points.get(last - 1);
			if (base.equals(next)) {
				points.remove(last);
				return;
			}
			if (base.getX() == next.getX() || base.getY() == next.getY()) {
				// Replace the moving tip when extending or retracing a straight leg.
				points.set(last, next);
				return;
			}
		}
		points.add(next);
	}

	void stepBack() {
		if (points.size() > 1) {
			points.remove(points.size() - 1);
			preview();
		}
	}

	// Only the uninterrupted prefix traced from an existing endpoint is
	// subtractive. Crossing or joining an unrelated wire never cuts it.
	private void preview() {
		removed.clear();
		added.clear();
		partial = cut = remainder = null;
		for (int i = 1; i < points.size(); i++) {
			Location from = points.get(i - 1);
			Location to = points.get(i);
			while (added.isEmpty() && remainder == null && !from.equals(to)) {
				Wire old = following(from, to);
				if (old == null) break;
				removed.add(old);
				Location far = old.getOtherEnd(from);
				if (!far.equals(to) && old.contains(to)) {
					partial = old;
					cut = Wire.create(from, to);
					remainder = Wire.create(to, far);
					from = to;
				} else {
					from = far;
				}
			}
			if (!from.equals(to)) added.add(Wire.create(from, to));
		}
	}

	private Wire following(Location from, Location to) {
		Wire leg = Wire.create(from, to);
		for (Wire wire : circuit.getWires(from)) {
			if (!removed.contains(wire) && wire.overlaps(leg, false)) return wire;
		}
		return null;
	}

	void draw(Canvas canvas, Graphics g) {
		g.setColor(Color.BLACK);
		GraphicsUtil.switchToWidth(g, Wire.WIDTH);
		WirePreview preview = new WirePreview();
		if (remainder != null) {
			drawLine(g, remainder);
			preview.add(remainder);
		}
		for (int i = 0; i < added.size(); i++) {
			Wire wire = segment(canvas, i);
			drawLine(g, wire);
			preview.add(wire);
		}
		preview.draw(g, circuit, removed);
		if (!removed.isEmpty()) {
			g.setColor(new Color(190, 55, 45));
			if (g instanceof Graphics2D) {
				((Graphics2D) g).setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT,
						BasicStroke.JOIN_MITER, 10, new float[] { 5, 4 }, 0));
			}
			for (Component wire : removed) {
				drawLine(g, wire == partial ? cut : (Wire) wire);
			}
		}
	}

	private Wire segment(Canvas canvas, int i) {
		Wire wire = added.get(i);
		if (i == 0 && removed.isEmpty()) {
			wire = WiringTool.checkForRepairs(canvas, wire, points.get(0));
		}
		if (i == added.size() - 1) {
			wire = WiringTool.checkForRepairs(canvas, wire, points.get(points.size() - 1));
		}
		return wire;
	}

	static void drawLine(Graphics g, Wire wire) {
		Location a = wire.getEnd0();
		Location b = wire.getEnd1();
		g.drawLine(a.getX(), a.getY(), b.getX(), b.getY());
	}

	CircuitMutation finish(Canvas canvas) {
		CircuitMutation change = new CircuitMutation(circuit);
		if (canvas.getCircuit() != circuit || !canvas.getProject().getLogisimFile().contains(circuit)) {
			return change;
		}
		for (Component wire : removed) {
			if (!circuit.contains(wire)) return new CircuitMutation(circuit);
			if (wire == partial) change.replace(wire, remainder);
			else change.remove(wire);
		}
		for (int i = 0; i < added.size(); i++) {
			Wire wire = segment(canvas, i);
			if (!circuit.contains(wire) || removed.contains(wire)) change.add(wire);
		}
		return change;
	}
}
