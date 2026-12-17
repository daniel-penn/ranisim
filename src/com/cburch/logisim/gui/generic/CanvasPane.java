/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.gui.generic;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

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
				double oldZoom = ((Double) e.getOldValue()).doubleValue();
				Rectangle r = getViewport().getViewRect();
				double cx = (r.x + r.width / 2) / oldZoom;
				double cy = (r.y + r.height / 2) / oldZoom;


				double newZoom = ((Double) e.getNewValue()).doubleValue();
				contents.recomputeSize();
				r = getViewport().getViewRect();
				int hv = (int) (cx * newZoom) - r.width / 2;
				int vv = (int) (cy * newZoom) - r.height / 2;
				getHorizontalScrollBar().setValue(hv);
				getVerticalScrollBar().setValue(vv);
			}
		}
	}

	private CanvasPaneContents contents;
	private Listener listener;
	private ZoomModel zoomModel;
	private double horizontalRemainder;
	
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
		bindHorizontalKey(KeyEvent.VK_LEFT, -1);
		bindHorizontalKey(KeyEvent.VK_RIGHT, 1);
	}

	private void bindHorizontalKey(int key, final int direction) {
		// A focused tool (for example, setting a part's facing) gets first refusal.
		String name = direction < 0 ? "panLeft" : "panRight";
		InputMap keys = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
		keys.put(KeyStroke.getKeyStroke(key, 0), name);
		keys.put(KeyStroke.getKeyStroke(key, KeyEvent.SHIFT_DOWN_MASK), name);
		getActionMap().put(name, new AbstractAction() {
			public void actionPerformed(ActionEvent e) {
				scrollHorizontal(direction, 1, false);
			}
		});
	}

	@Override
	protected void processMouseWheelEvent(MouseWheelEvent e) {
		if (!isWheelScrollingEnabled() || !e.isShiftDown()) {
			super.processMouseWheelEvent(e);
			return;
		}
		if (!e.isConsumed()) {
			scrollHorizontal(e.getPreciseWheelRotation(), e.getScrollAmount(),
					e.getScrollType() == MouseWheelEvent.WHEEL_BLOCK_SCROLL);
			e.consume();
		}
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
		Dimension minSize = getViewportSize();
		if (minSize.width > width) width = minSize.width;
		if (minSize.height > height) height = minSize.height;
		return new Dimension(width, height);
	}
}
