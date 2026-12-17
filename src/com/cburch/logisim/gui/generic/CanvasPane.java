/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.gui.generic;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.util.MacCompatibility;

public class CanvasPane extends JScrollPane {
	private class Listener implements ComponentListener, PropertyChangeListener {

		//
		// ComponentListener methods
		//
		public void componentResized(ComponentEvent e) {
			contents.recomputeSize();
		}

		public void componentMoved(ComponentEvent e) { }
		public void componentShown(ComponentEvent e) { }
		public void componentHidden(ComponentEvent e) { }

		public void propertyChange(PropertyChangeEvent e) {
			String prop = e.getPropertyName();
			if (prop.equals(ZoomModel.ZOOM)) {
				double oldZoom = (Double) e.getOldValue();
				double newZoom = (Double) e.getNewValue();
				Rectangle r = getViewport().getViewRect();
				Point anchor = zoomAnchor != null ? zoomAnchor : new Point(r.width / 2, r.height / 2);
				// Preserve subpixel offsets between small high-resolution wheel events.
				if (Math.round(viewX) != r.x) viewX = r.x;
				if (Math.round(viewY) != r.y) viewY = r.y;
				viewX = Math.max(0, (viewX + anchor.x) * newZoom / oldZoom - anchor.x);
				viewY = Math.max(0, (viewY + anchor.y) * newZoom / oldZoom - anchor.y);
				int x = (int) Math.round(viewX);
				int y = (int) Math.round(viewY);
				// Give the pointer room to stay anchored even beyond the last component.
				minimumViewSize = zoomAnchor == null ? null : new Dimension(x + r.width, y + r.height);
				contents.recomputeSize();
				getViewport().setViewSize(getViewport().getView().getPreferredSize());
				doLayout();
				Dimension size = getViewport().getViewSize();
				Dimension extent = getViewport().getExtentSize();
				x = Math.max(0, Math.min(x, size.width - extent.width));
				y = Math.max(0, Math.min(y, size.height - extent.height));
				getViewport().setViewPosition(new Point(x, y));
			}
		}
	}

	private CanvasPaneContents contents;
	private Listener listener;
	private ZoomModel zoomModel;
	private double horizontalRemainder;
	private double viewX, viewY;
	private Point zoomAnchor;
	private Dimension minimumViewSize;
	private Point panStart;
	private Point panOrigin;
	private Cursor previousCursor;
	
	public CanvasPane(CanvasPaneContents contents) {
		super((Component) contents);
		this.contents = contents;
		this.listener = new Listener();
		this.zoomModel = null;
		if (MacCompatibility.mrjVersion >= 0.0) {
			setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
			setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
		}

		addComponentListener(listener);
		contents.setCanvasPane(this);
		bindHorizontalKey("Left", -1);
		bindHorizontalKey("Right", 1);
		InputMap keys = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
		Shortcuts.bind(keys, "unitScrollUp", "moveUp");
		Shortcuts.bind(keys, "unitScrollDown", "moveDown");
	}

	private void bindHorizontalKey(String key, final int direction) {
		// The focused tool handles selection moves and placement directions first.
		String name = direction < 0 ? "panLeft" : "panRight";
		InputMap keys = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
		Shortcuts.bind(keys, name, "move" + key);
		Shortcuts.bind(keys, name, "detach" + key);
		getActionMap().put(name, new AbstractAction() {
			public void actionPerformed(ActionEvent e) {
				scrollHorizontal(direction, 1, false);
			}
		});
	}

	// The anchor is in viewport pixels. Model notifications run synchronously.
	void zoomAt(Point anchor, double factor) {
		if (zoomModel == null || !Double.isFinite(factor) || factor <= 0) return;
		double[] levels = zoomModel.getZoomOptions();
		if (levels.length == 0) return;
		zoomAnchor = anchor;
		try {
			zoomModel.setZoomFactor(Math.max(levels[0] / 100,
					Math.min(levels[levels.length - 1] / 100, factor)));
		} finally {
			zoomAnchor = null;
		}
	}

	@Override
	protected void processMouseWheelEvent(MouseWheelEvent e) {
		if (isWheelScrollingEnabled() && !e.isConsumed() && zoomModel != null
				&& (Shortcuts.held("wheelZoom", e.getModifiersEx())
						|| Shortcuts.held("wheelZoomAlt", e.getModifiersEx()))) {
			Point point = SwingUtilities.convertPoint(this, e.getPoint(), getViewport());
			zoomAt(point, getZoomFactor() * Math.pow(1.15, -e.getPreciseWheelRotation()));
			e.consume();
			return;
		}
		if (!isWheelScrollingEnabled() || !Shortcuts.held("wheelPan", e.getModifiersEx())) {
			super.processMouseWheelEvent(e);
			return;
		}
		if (!e.isConsumed()) {
			scrollHorizontal(e.getPreciseWheelRotation(), e.getScrollAmount(),
					e.getScrollType() == MouseWheelEvent.WHEEL_BLOCK_SCROLL);
			e.consume();
		}
	}

	// A small or empty circuit should still have room to pan and place parts.
	public void ensureViewSize(int right, int bottom) {
		Dimension size = getViewport().getViewSize();
		if (right <= size.width && bottom <= size.height) return;
		if (minimumViewSize == null) minimumViewSize = new Dimension();
		if (right > size.width) minimumViewSize.width = right + 64;
		if (bottom > size.height) minimumViewSize.height = bottom + 64;
		contents.recomputeSize();
		getViewport().setViewSize(getViewport().getView().getPreferredSize());
		doLayout();
	}

	// Run before either editor converts mouse coordinates to circuit units.
	public boolean handlePan(MouseEvent e) {
		Component view = e.getComponent();
		if (e.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isMiddleMouseButton(e)) {
			panStart = e.getLocationOnScreen();
			panOrigin = getViewport().getViewPosition();
			previousCursor = view.getCursor();
			view.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
		} else if (panStart != null && e.getID() == MouseEvent.MOUSE_DRAGGED) {
			Dimension extent = getViewport().getExtentSize();
			int x = Math.max(0, panOrigin.x + panStart.x - e.getXOnScreen());
			int y = Math.max(0, panOrigin.y + panStart.y - e.getYOnScreen());
			ensureViewSize(x + extent.width, y + extent.height);
			getViewport().setViewPosition(new Point(x, y));
		} else if (e.getID() == MouseEvent.MOUSE_RELEASED && SwingUtilities.isMiddleMouseButton(e)) {
			if (panStart != null) view.setCursor(previousCursor);
			panStart = null;
		} else if (panStart == null && !SwingUtilities.isMiddleMouseButton(e)) {
			return false;
		}
		e.consume();
		return true;
	}

	// X11 wheel buttons 6/7 arrive as AWT buttons 4/5 on OpenJDK's XToolkit.
	// Intercept the whole click before it can activate the canvas tool.
	public boolean handleHorizontalButton(MouseEvent e) {
		int button = e.getButton();
		if ((button != 4 && button != 5)
				|| !getToolkit().getClass().getName().equals("sun.awt.X11.XToolkit")) {
			return false;
		}
		if (e.getID() == MouseEvent.MOUSE_PRESSED && isWheelScrollingEnabled()) {
			scrollHorizontal(button == 4 ? -1 : 1, 3, false);
		}
		e.consume();
		return true;
	}

	private void scrollHorizontal(double rotation, int amount, boolean block) {
		if (rotation == 0) return;
		JScrollBar bar = getHorizontalScrollBar();
		int direction = rotation < 0 ? -1 : 1;
		double step = block ? bar.getBlockIncrement(direction)
				: (double) bar.getUnitIncrement(direction) * amount;
		double delta = rotation * step + horizontalRemainder;
		int low = bar.getMinimum();
		int high = bar.getMaximum() - bar.getVisibleAmount();
		double target = bar.getValue() + delta;
		int value = (int) Math.round(Math.max(low, Math.min(high, target)));
		horizontalRemainder = target <= low || target >= high ? 0 : target - value;
		bar.setValue(value);
	}
	
	public void setZoomModel(ZoomModel model) {
		ZoomModel oldModel = zoomModel;
		if (oldModel != null) {
			oldModel.removePropertyChangeListener(ZoomModel.ZOOM, listener);
		}
		zoomModel = model;
		if (model != null) {
			model.addPropertyChangeListener(ZoomModel.ZOOM, listener);
		}
	}
	
	public double getZoomFactor() {
		ZoomModel model = zoomModel;
		return model == null ? 1.0 : model.getZoomFactor();
	}
	
	public Dimension getViewportSize() {
		Dimension size = new Dimension();
		getViewport().getSize(size);
		return size;
	}

	public int supportScrollableBlockIncrement(Rectangle visibleRect,
			int orientation, int direction) {
		int unit = supportScrollableUnitIncrement(visibleRect, orientation,
			direction);
		if (orientation == SwingConstants.VERTICAL) {
			return visibleRect.height / unit * unit;
		} else {
			return visibleRect.width / unit * unit;
		}
	}

	public int supportScrollableUnitIncrement(Rectangle visibleRect,
			int orientation, int direction) {
		double zoom = getZoomFactor();
		long increment = Math.round(10 * zoom);
		return (int) Math.max(1, Math.min(Integer.MAX_VALUE, increment));
	}
	
	public Dimension supportPreferredSize(int width, int height) {
		double zoom = getZoomFactor();
		if (zoom != 1.0) {
			width = (int) Math.ceil(width * zoom);
			height = (int) Math.ceil(height * zoom);
		}
		if (minimumViewSize != null) {
			width = Math.max(width, minimumViewSize.width);
			height = Math.max(height, minimumViewSize.height);
		}
		Dimension minSize = getViewportSize();
		if (minSize.width > width) width = minSize.width;
		if (minSize.height > height) height = minSize.height;
		return new Dimension(width, height);
	}
}
