/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.gui.generic;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import javax.swing.AbstractAction;
import javax.swing.AbstractSpinnerModel;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;

public class ZoomControl extends JPanel {
	private class SpinnerModel extends AbstractSpinnerModel
			implements PropertyChangeListener {
		public Object getNextValue() {
			if (model == null) return null;
			double zoom = model.getZoomFactor();
			double[] choices = model.getZoomOptions();
			double factor = zoom * 100.0 * 1.001;
			for (int i = 0; i < choices.length; i++) {
				if (choices[i] > factor) return toString(choices[i]);
			}
			return null;
		}

		public Object getPreviousValue() {
			if (model == null) return null;
			double zoom = model.getZoomFactor();
			double[] choices = model.getZoomOptions();
			double factor = zoom * 100.0 * 0.999;
			for (int i = choices.length - 1; i >= 0; i--) {
				if (choices[i] < factor) return toString(choices[i]);
			}
			return null;
		}

		public Object getValue() {
			if (model == null) return "";
			double zoom = model.getZoomFactor();
			return toString(zoom * 100.0);
		}
		
		private String toString(double factor) {
			if (factor > 10) {
				return (int) (factor + 0.5) + "%";
			} else if (factor > 0.1) {
				return (int) (factor * 100 + 0.5) / 100.0 + "%";
			} else {
				return factor + "%";
			}
		}

		public void setValue(Object value) {
			if (model != null && value instanceof String) {
				String s = ((String) value).trim();
				if (s.endsWith("%")) s = s.substring(0, s.length() - 1);
				try {
					double zoom = Double.parseDouble(s) / 100.0;
					if (zoom > 0.0 && !Double.isInfinite(zoom)) {
						model.setZoomFactor(zoom);
					}
				} catch (NumberFormatException e) { }
			}
		}

		private void refresh() {
			fireStateChanged();
		}

		public void propertyChange(PropertyChangeEvent evt) {
			refresh();
		}
	}
	
	private class GridIcon extends JComponent
			implements MouseListener, PropertyChangeListener {
		boolean state = true;
		
		public GridIcon() {
			addMouseListener(this);
			setPreferredSize(new Dimension(15, 15));
			setToolTipText("");
			setFocusable(true);
		}
		
		@Override
		public String getToolTipText(MouseEvent e) {
			return Strings.get("zoomShowGrid");
		}

		private void update() {
			boolean grid = model != null && model.getShowGrid();
			if (grid != state) {
				state = grid;
				repaint();
			}
		}
		
		@Override
		protected void paintComponent(Graphics g) {
			int width = getWidth();
			int height = getHeight();
			g.setColor(state ? Color.black : getBackground().darker());
			int dim = (Math.min(width, height) - 4) / 3 * 3 + 1;
			int xoff = (width - dim) / 2;
			int yoff = (height - dim) / 2;
			for (int x = 0; x < dim; x += 3) {
				for (int y = 0; y < dim; y += 3) {
					g.drawLine(x + xoff, y + yoff, x + xoff, y + yoff);
				}
			}
		}

		public void mouseClicked(MouseEvent e) { }
		public void mouseEntered(MouseEvent e) { }
		public void mouseExited(MouseEvent e) { }
		public void mouseReleased(MouseEvent e) { }

		public void mousePressed(MouseEvent e) {
			if (isEnabled() && model != null) model.setShowGrid(!state);
		}

		public void propertyChange(PropertyChangeEvent evt) {
			update();
		}
	}
	
	private ZoomModel model;
	private JSpinner spinner;
	private SpinnerModel spinnerModel;
	private GridIcon grid;
	
	public ZoomControl(ZoomModel initialModel) {
		super(new BorderLayout());
		
		spinnerModel = new SpinnerModel();
		spinner = new JSpinner(spinnerModel);
		this.add(spinner, BorderLayout.CENTER);
		
		grid = new GridIcon();
		this.add(grid, BorderLayout.EAST);
		setZoomModel(initialModel);

		int mask = GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_DOWN_MASK
				: getToolkit().getMenuShortcutKeyMask();
		InputMap shortcuts = getInputMap(WHEN_IN_FOCUSED_WINDOW);
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, mask), "zoomIn");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, mask | InputEvent.SHIFT_DOWN_MASK), "zoomIn");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_PLUS, mask), "zoomIn");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_PLUS, mask | InputEvent.SHIFT_DOWN_MASK), "zoomIn");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_ADD, mask), "zoomIn");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, mask), "zoomOut");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_SUBTRACT, mask), "zoomOut");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_G, mask), "toggleGrid");
		shortcuts.put(KeyStroke.getKeyStroke(KeyEvent.VK_0, mask | InputEvent.SHIFT_DOWN_MASK), "actualSize");
		getActionMap().put("toggleGrid", new AbstractAction() {
			public void actionPerformed(ActionEvent e) {
				if (model != null && ZoomControl.this.isEnabled()) model.setShowGrid(!model.getShowGrid());
			}
		});
		getActionMap().put("actualSize", new AbstractAction() {
			public void actionPerformed(ActionEvent e) {
				if (model != null && ZoomControl.this.isEnabled()) model.setZoomFactor(1.0);
			}
		});
		getActionMap().put("zoomIn", new ZoomAction(true));
		getActionMap().put("zoomOut", new ZoomAction(false));
	}

	private class ZoomAction extends AbstractAction {
		private final boolean zoomIn;

		ZoomAction(boolean zoomIn) {
			this.zoomIn = zoomIn;
		}

		@Override
		public boolean isEnabled() {
			return ZoomControl.this.isEnabled() && model != null;
		}

		public void actionPerformed(ActionEvent event) {
			if (!isEnabled()) return;
			Object value = zoomIn ? spinnerModel.getNextValue() : spinnerModel.getPreviousValue();
			spinnerModel.setValue(value);
		}
	}

	private void updateEnabledState() {
		boolean enabled = isEnabled() && model != null;
		spinner.setEnabled(enabled);
		grid.setEnabled(enabled);
	}

	@Override
	public void setEnabled(boolean enabled) {
		super.setEnabled(enabled);
		updateEnabledState();
	}

	public void setZoomModel(ZoomModel value) {
		ZoomModel oldModel = model;
		if (oldModel != null) {
			oldModel.removePropertyChangeListener(ZoomModel.SHOW_GRID, grid);
			oldModel.removePropertyChangeListener(ZoomModel.ZOOM, spinnerModel);
		}
		model = value;
		if (value != null) {
			value.addPropertyChangeListener(ZoomModel.SHOW_GRID, grid);
			value.addPropertyChangeListener(ZoomModel.ZOOM, spinnerModel);
		}
		spinnerModel.refresh();
		grid.update();
		updateEnabledState();
	}
}
