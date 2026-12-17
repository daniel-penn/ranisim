package com.cburch.logisim.gui.generic;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Arrays;

public class PinchTest extends PinchGesture {
	private Point center;
	private double ratio;
	private ArrayList<Long> decisions = new ArrayList<>();

	@Override boolean begin(Point p) {
		center = p;
		return p.x > 0;
	}

	@Override void scale(double value) { ratio = value; }
	@Override void decide(int device, long id, boolean accept) { decisions.add(accept ? id : -id); }

	public static void main(String[] args) {
		new PinchTest().run();
	}

	private void run() {
		down(2, 1, new Point(0, 0)); // outside the canvas
		down(2, 2, new Point(100, 100));
		up(2, 2); // one-finger tap
		down(2, 3, new Point(100, 100));
		move(2, 3, new Point(120, 100)); // one-finger drag
		down(2, 4, new Point(100, 100));
		down(2, 5, new Point(200, 100));
		if (!center.equals(new Point(150, 100))) throw new AssertionError("midpoint");
		move(2, 5, new Point(250, 100));
		if (ratio != 1.5) throw new AssertionError("spread");
		move(2, 4, new Point(200, 100));
		if (ratio != 0.5) throw new AssertionError("pinch");
		up(2, 4);
		move(2, 5, new Point(120, 100));
		up(2, 5);
		if (ratio != 0.5) throw new AssertionError("remaining finger");
		down(2, 6, new Point(50, 50));
		up(2, 6);
		if (!decisions.equals(Arrays.asList(-1L, -2L, -3L, 4L, 5L, -6L))) {
			throw new AssertionError("touch handling " + decisions);
		}
	}
}
