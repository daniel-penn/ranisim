package com.cburch.logisim.gui.generic;

import java.awt.Point;

// Coordinates are logical screen pixels. Only a two-finger gesture takes
// ownership of the touches. A single contact is replayed by the window system.
abstract class PinchGesture {
	private long first = -1;
	private long second = -1;
	private int device;
	private final Point a = new Point();
	private final Point b = new Point();
	private double distance;
	private boolean pinching;

	abstract boolean begin(Point center);
	abstract void scale(double ratio);
	abstract void decide(int device, long id, boolean accept);

	void down(int source, long id, Point p) {
		if (first == -1 && !pinching && begin(p)) {
			first = id;
			device = source;
			a.setLocation(p);
		} else if (first != -1 && !pinching && source == device && a.distance(p) > 0
				&& begin(new Point((a.x + p.x) / 2, (a.y + p.y) / 2))) {
			second = id;
			b.setLocation(p);
			distance = a.distance(b);
			pinching = true;
			decide(device, first, true);
			decide(device, second, true);
		} else {
			decide(source, id, false);
		}
	}

	void move(int source, long id, Point p) {
		if (source != device || (id != first && id != second)) return;
		if (!pinching) {
			if (a.distance(p) >= 8) up(source, id);
		} else if (first != -1 && second != -1) {
			(id == first ? a : b).setLocation(p);
			scale(a.distance(b) / distance);
		}
	}

	void up(int source, long id) {
		if (source != device) return;
		if (id == first) {
			if (!pinching) decide(device, id, false);
			first = -1;
		} else if (id == second) {
			second = -1;
		}
		if (first == -1 && second == -1) pinching = false;
	}
}
