/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.tools;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.function.UnaryOperator;

import javax.swing.Icon;
import javax.swing.JOptionPane;

import com.cburch.logisim.LogisimVersion;
import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitException;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.SubcircuitFactory;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.comp.ComponentFactory;
import com.cburch.logisim.comp.ComponentDrawContext;
import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeEvent;
import com.cburch.logisim.data.AttributeListener;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Bounds;
import com.cburch.logisim.data.Direction;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.gui.main.SelectionActions;
import com.cburch.logisim.gui.main.ToolAttributeAction;
import com.cburch.logisim.prefs.AppPreferences;
import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Dependencies;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.tools.key.KeyConfigurationEvent;
import com.cburch.logisim.tools.key.KeyConfigurator;
import com.cburch.logisim.tools.key.KeyConfigurationResult;
import com.cburch.logisim.tools.key.NumericConfigurator;
import com.cburch.logisim.util.StringUtil;

public class AddTool extends Tool {
	private static int INVALID_COORD = Integer.MIN_VALUE;
	
	private static int SHOW_NONE    = 0;
	private static int SHOW_GHOST   = 1;
	private static int SHOW_ADD     = 2;
	private static int SHOW_ADD_NO  = 3;

	private static Cursor cursor
		= Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);

	private class MyAttributeListener implements AttributeListener {
		public void attributeListChanged(AttributeEvent e) {
			bounds = null;
		}
		public void attributeValueChanged(AttributeEvent e) {
			bounds = null;
		}
	}

	private Class<? extends Library> descriptionBase;
	private FactoryDescription description;
	private boolean sourceLoadAttempted;
	private ComponentFactory factory;
	private AttributeSet attrs;
	private Bounds bounds;
	private boolean shouldSnap;
	private int lastX = INVALID_COORD;
	private int lastY = INVALID_COORD;
	private int state = SHOW_GHOST;
	private boolean keyboard;
	private boolean confirmClick;
	private boolean canceledPress;
	private Action lastAddition;
	private boolean keyHandlerTried;
	private KeyConfigurator keyHandler;
	
	public AddTool(Class<? extends Library> base, FactoryDescription description) {
		this.descriptionBase = base;
		this.description = description;
		this.sourceLoadAttempted = false;
		this.shouldSnap = true;
		this.attrs = new FactoryAttributes(base, description);
		attrs.addAttributeListener(new MyAttributeListener());
		this.keyHandlerTried = false;
	}

	public AddTool(ComponentFactory source) {
		this.description = null;
		this.sourceLoadAttempted = true;
		this.factory = source;
		this.bounds = null;
		this.attrs = new FactoryAttributes(source);
		attrs.addAttributeListener(new MyAttributeListener());
		Boolean value = (Boolean) source.getFeature(ComponentFactory.SHOULD_SNAP, attrs);
		this.shouldSnap = value == null ? true : value.booleanValue();
	}

	private AddTool(AddTool base) {
		this.descriptionBase = base.descriptionBase;
		this.description = base.description;
		this.sourceLoadAttempted = base.sourceLoadAttempted;
		this.factory = base.factory;
		this.bounds = base.bounds;
		this.shouldSnap = base.shouldSnap;
		this.attrs = (AttributeSet) base.attrs.clone();
		attrs.addAttributeListener(new MyAttributeListener());
	}
	
	@Override
	public boolean equals(Object other) {
		if (!(other instanceof AddTool)) return false;
		AddTool o = (AddTool) other;
		if (this.description != null) {
			return this.descriptionBase == o.descriptionBase
				&& this.description.equals(o.description);
		} else {
			return this.factory.equals(o.factory);
		}
	}
	
	@Override
	public int hashCode() {
		FactoryDescription desc = description;
		return desc != null ? desc.hashCode() : factory.hashCode();
	}
	
	@Override
	public boolean sharesSource(Tool other) {
		if (!(other instanceof AddTool)) return false;
		AddTool o = (AddTool) other;
		if (this.sourceLoadAttempted && o.sourceLoadAttempted) {
			return this.factory.equals(o.factory);
		} else if (this.description == null) {
			return o.description == null;
		} else {
			return this.description.equals(o.description);
		}
	}
	
	public ComponentFactory getFactory(boolean forceLoad) {
		return forceLoad ? getFactory() : factory;
	}

	public ComponentFactory getFactory() {
		ComponentFactory ret = factory;
		if (ret != null || sourceLoadAttempted) {
			return ret;
		} else {
			ret = description.getFactory(descriptionBase);
			if (ret != null) {
				AttributeSet base = getBaseAttributes();
				Boolean value = (Boolean) ret.getFeature(ComponentFactory.SHOULD_SNAP, base);
				shouldSnap = value == null ? true : value.booleanValue();
			}
			factory = ret;
			sourceLoadAttempted = true;
			return ret;
		}
	}

	@Override
	public String getName() {
		FactoryDescription desc = description;
		return desc == null ? factory.getName() : desc.getName();
	}

	@Override
	public String getDisplayName() {
		FactoryDescription desc = description;
		return desc == null ? factory.getDisplayName() : desc.getDisplayName();
	}

	@Override
	public String getDescription() {
		String ret;
		FactoryDescription desc = description;
		if (desc != null) {
			ret = desc.getToolTip();
		} else {
			ComponentFactory source = getFactory();
			if (source != null) {
				ret = (String) source.getFeature(ComponentFactory.TOOL_TIP,
						getAttributeSet());
			} else {
				ret = null;
			}
		}
		if (ret == null) {
			ret = StringUtil.format(Strings.get("addToolText"), getDisplayName());
		}
		return ret;
	}

	@Override
	public Tool cloneTool() {
		return new AddTool(this);
	}

	@Override
	public AttributeSet getAttributeSet() {
		return attrs;
	}
	
	@Override
	public boolean isAllDefaultValues(AttributeSet attrs, LogisimVersion ver) {
		return this.attrs == attrs && attrs instanceof FactoryAttributes
			&& !((FactoryAttributes) attrs).isFactoryInstantiated();
	}
	
	@Override
	public Object getDefaultAttributeValue(Attribute<?> attr, LogisimVersion ver) {
		return getFactory().getDefaultAttributeValue(attr, ver);
	}

	@Override
	public void draw(Canvas canvas, ComponentDrawContext context) {
		// next "if" suggested roughly by Kevin Walsh of Cornell to take care of
		// repaint problems on OpenJDK under Ubuntu
		int x = lastX;
		int y = lastY;
		if (x != INVALID_COORD && y != INVALID_COORD) {
			ComponentFactory source = getFactory();
			if (source != null) {
				if (state == SHOW_GHOST || keyboard) {
					source.drawGhost(context, Color.GRAY, x, y, getBaseAttributes());
				} else if (state == SHOW_ADD) {
					source.drawGhost(context, Color.BLACK, x, y, getBaseAttributes());
				}
			}
		}
		if (keyHandler != null && keyHandler.isPending()) {
			AttributeSet base = getBaseAttributes();
			String text = keyHandler.getPendingDisplay(base);
			if (text != null) {
				Bounds b = getBounds();
				Location anchor = (x == INVALID_COORD || y == INVALID_COORD)
						? canvas.getPlacementOrigin() : Location.create(x, y);
				NumericConfigurator.drawPendingBadge(context.getGraphics(),
						anchor.getX() + b.getX() + b.getWidth() + 4,
						anchor.getY() + b.getY() + 14,
						text, keyHandler.isPendingValid(base));
			}
		}
	}
	
	private AttributeSet getBaseAttributes() {
		AttributeSet ret = attrs;
		if (ret instanceof FactoryAttributes) {
			ret = ((FactoryAttributes) ret).getBase();
		}
		return ret;
	}

	public void cancelOp() { }

	@Override
	public void select(Canvas canvas) {
		setState(canvas, SHOW_GHOST);
		bounds = null;
	}

	@Override
	public void deselect(Canvas canvas) {
		if (keyHandler != null) keyHandler.cancelPending();
		keyboard = confirmClick = canceledPress = false;
		setState(canvas, SHOW_GHOST);
		moveTo(canvas, canvas.getGraphics(), INVALID_COORD, INVALID_COORD);
		bounds = null;
		lastAddition = null;
	}

	private synchronized void moveTo(Canvas canvas, Graphics g,
			int x, int y) {
		if (state != SHOW_NONE) expose(canvas, lastX, lastY);
		lastX = x;
		lastY = y;
		if (state != SHOW_NONE) expose(canvas, lastX, lastY);
	}

	@Override
	public void mouseEntered(Canvas canvas, Graphics g,
			MouseEvent e) {
		if (state == SHOW_GHOST || state == SHOW_NONE) {
			setState(canvas, SHOW_GHOST);
		} else if (state == SHOW_ADD_NO) {
			setState(canvas, SHOW_ADD);
		}
	}

	@Override
	public void mouseExited(Canvas canvas, Graphics g,
			MouseEvent e) {
		if (keyboard) return;
		if (state == SHOW_GHOST) {
			moveTo(canvas, canvas.getGraphics(), INVALID_COORD, INVALID_COORD);
			setState(canvas, SHOW_NONE);
		} else if (state == SHOW_ADD) {
			moveTo(canvas, canvas.getGraphics(), INVALID_COORD, INVALID_COORD);
			setState(canvas, SHOW_ADD_NO);
		}
	}

	@Override
	public void mouseMoved(Canvas canvas, Graphics g, MouseEvent e) {
		if (keyboard) return;
		if (state != SHOW_NONE) {
			if (shouldSnap) Canvas.snapToGrid(e);
			moveTo(canvas, g, e.getX(), e.getY());
		}
	}

	@Override
	public void mousePressed(Canvas canvas, Graphics g, MouseEvent e) {
		if (keyHandler != null) keyHandler.cancelPending();
		canceledPress = false;
		if (!canAdd(canvas)) return;
		if (keyboard) {
			confirmClick = e.getButton() == MouseEvent.BUTTON1;
			return;
		}
		if (shouldSnap) Canvas.snapToGrid(e);
		moveTo(canvas, g, e.getX(), e.getY());
		setState(canvas, SHOW_ADD);
	}

	@Override
	public void mouseDragged(Canvas canvas, Graphics g, MouseEvent e) {
		if (keyboard || canceledPress) return;
		if (state != SHOW_NONE) {
			if (shouldSnap) Canvas.snapToGrid(e);
			moveTo(canvas, g, e.getX(), e.getY());
		}
	}

	private boolean canAdd(Canvas canvas) {
		// verify the addition would be valid
		Circuit circ = canvas.getCircuit();
		if (!canvas.getProject().getLogisimFile().contains(circ)) {
			canvas.setErrorMessage(Strings.getter("cannotModifyError"));
			return false;
		}
		if (getFactory() == null) return false;
		if (factory instanceof SubcircuitFactory) {
			SubcircuitFactory circFact = (SubcircuitFactory) factory;
			Dependencies depends = canvas.getProject().getDependencies();
			if (!depends.canAdd(circ, circFact.getSubcircuit())) {
				canvas.setErrorMessage(Strings.getter("circularError"));
				return false;
			}
		}

		return true;
	}

	@Override
	public void mouseReleased(Canvas canvas, Graphics g, MouseEvent e) {
		if (canceledPress) {
			canceledPress = false;
			setState(canvas, SHOW_GHOST);
			return;
		}
		if (keyboard) {
			if (confirmClick && e.getButton() == MouseEvent.BUTTON1) {
				confirmClick = false;
				place(canvas, g);
			}
			return;
		}
		if (state != SHOW_ADD && state != SHOW_ADD_NO) return;
		if (state == SHOW_ADD) {
			if (shouldSnap) Canvas.snapToGrid(e);
			moveTo(canvas, g, e.getX(), e.getY());
		}
		place(canvas, g);
	}

	private void place(Canvas canvas, Graphics g) {
		Component added = null;
		if (keyboard || state == SHOW_ADD) {
			if (!canAdd(canvas)) return;
			Circuit circ = canvas.getCircuit();
			Location loc = Location.create(lastX, lastY);
			AttributeSet attrsCopy = (AttributeSet) attrs.clone();
			ComponentFactory source = getFactory();
			if (source == null) return;
			Component c = source.createComponent(loc, attrsCopy);
			
			if (circ.hasConflict(c)) {
				canvas.setErrorMessage(Strings.getter("exclusiveError"));
				return;
			}
			
			Bounds bds = g == null ? c.getBounds() : c.getBounds(g);
			if (bds.getX() < 0 || bds.getY() < 0) {
				canvas.setErrorMessage(Strings.getter("negativeCoordError"));
				return;
			}

			try {
				CircuitMutation mutation = new CircuitMutation(circ);
				mutation.add(c);
				Action action = mutation.toAction(Strings.getter("addComponentAction", factory.getDisplayGetter()));
				canvas.getProject().doAction(action);
				lastAddition = action;
				added = c;
				keyboard = confirmClick = false;
			} catch (CircuitException ex) {
				JOptionPane.showMessageDialog(canvas.getProject().getFrame(),
					ex.getMessage());
			}
			setState(canvas, SHOW_GHOST);
		} else if (state == SHOW_ADD_NO) {
			setState(canvas, SHOW_NONE);
		}
		
		Project proj = canvas.getProject();
		Tool next = determineNext(proj);
		if (next != null) {
			proj.setTool(next);
			Action act = SelectionActions.dropAll(canvas.getSelection());
			if (act != null) {
				proj.doAction(act);
			}
			if (added != null) canvas.getSelection().add(added);
		}
	}
	
	private Tool determineNext(Project proj) {
		String afterAdd = AppPreferences.ADD_AFTER.get();
		if (afterAdd.equals(AppPreferences.ADD_AFTER_UNCHANGED)) {
			return null;
		} else { // switch to Edit Tool
			Library base = proj.getLogisimFile().getLibrary("Base");
			if (base == null) {
				return null;
			} else {
				return base.getTool("Edit Tool");
			}
		}
	}
	
	public void preview(Canvas canvas) {
		Location origin = canvas.getPlacementOrigin();
		keyboard = confirmClick = false;
		setState(canvas, SHOW_GHOST);
		moveTo(canvas, null, origin.getX(), origin.getY());
	}

	private void detach(Canvas canvas) {
		if (lastX == INVALID_COORD) {
			Location origin = canvas.getPlacementOrigin();
			moveTo(canvas, null, origin.getX(), origin.getY());
		}
		keyboard = true;
		confirmClick = false;
		state = SHOW_GHOST;
	}

	public String getPendingNumericDisplay() {
		return keyHandler != null && keyHandler.isPending()
				? keyHandler.getPendingDisplay(getBaseAttributes()) : null;
	}

	@Override
	public void keyPressed(Canvas canvas, KeyEvent event) {
		if (keyHandler != null && keyHandler.isPending()) {
			processKeyEvent(canvas, event, KeyConfigurationEvent.KEY_PRESSED);
			if (event.isConsumed()) {
				canvas.repaint();
				return;
			}
		}
		if (Shortcuts.matches("confirm", event) && (keyboard
				|| (state == SHOW_GHOST && lastX != INVALID_COORD))) {
			keyboard = true;
			event.consume();
			place(canvas, null);
			return;
		}
		if (Shortcuts.matches("cancel", event)) {
			if (state == SHOW_ADD || state == SHOW_ADD_NO) {
				canceledPress = true;
			}
			keyboard = confirmClick = false;
			moveTo(canvas, null, INVALID_COORD, INVALID_COORD);
			setState(canvas, SHOW_GHOST);
			canvas.setErrorMessage(null);
			canvas.returnToEditTool();
			event.consume();
			return;
		}
		Direction arrow = FacingKey.arrow(event);
		if (arrow != null) {
			event.consume();
			if (!canAdd(canvas)) return;
			detach(canvas);
			Location next = Location.create(lastX, lastY).translate(arrow, 10);
			Bounds b = getFactory().getOffsetBounds(getBaseAttributes()).translate(next.getX(), next.getY());
			if ((next.getX() < lastX && b.getX() < 0) || (next.getY() < lastY && b.getY() < 0)) return;
			canvas.setErrorMessage(null);
			moveTo(canvas, null, next.getX(), next.getY());
			canvas.revealBounds(b);
			return;
		}
		processKeyEvent(canvas, event, KeyConfigurationEvent.KEY_PRESSED);

		if (event.isConsumed()) return;
		UnaryOperator<Direction> change = FacingKey.forEvent(event);
		if (change != null) {
			AttributeSet base = getBaseAttributes();
			Attribute<Direction> attr = FacingKey.attribute(getFactory(), base);
			if (attr != null) {
				Direction facing = base.getValue(attr);
				Direction next = change.apply(facing);
				if (next != facing) {
					canvas.getProject().doAction(ToolAttributeAction.create(this, attr, next));
					canvas.repaint();
				}
				event.consume();
			}
		} else if (Shortcuts.matches("backspace", event)
				&& lastAddition != null && canvas.getProject().getLastAction() == lastAddition) {
			canvas.getProject().undoAction();
			lastAddition = null;
		}
	}
	
	@Override
	public void keyReleased(Canvas canvas, KeyEvent event) {
		processKeyEvent(canvas, event, KeyConfigurationEvent.KEY_RELEASED);
	}
	
	@Override
	public void keyTyped(Canvas canvas, KeyEvent event) {
		processKeyEvent(canvas, event, KeyConfigurationEvent.KEY_TYPED);
	}
	
	private void processKeyEvent(Canvas canvas, KeyEvent event, int type) {
		KeyConfigurator handler = keyHandler;
		if (!keyHandlerTried) {
			ComponentFactory source = getFactory();
			AttributeSet baseAttrs = getBaseAttributes();
			Object raw = source.getFeature(KeyConfigurator.class, baseAttrs);
			handler = raw == null ? null : ((KeyConfigurator) raw).clone();
			keyHandler = handler;
			keyHandlerTried = true;
		}

		if (handler != null) {
			boolean hadPending = handler.isPending();
			AttributeSet baseAttrs = getBaseAttributes();
			KeyConfigurationEvent e = new KeyConfigurationEvent(type, baseAttrs, event, this);
			KeyConfigurationResult r = handler.keyEventReceived(e);
			if (e.isConsumed()) {
				event.consume();
			}
			if (r != null) {
				Action act = ToolAttributeAction.create(r);
				canvas.getProject().doAction(act);
			}
			if (e.isConsumed() || hadPending || handler.isPending()) {
				canvas.repaint();
			}
		}
	}
	
	@Override
	public void paintIcon(ComponentDrawContext c, int x, int y) {
		FactoryDescription desc = description;
		if (desc != null && !desc.isFactoryLoaded()) {
			Icon icon = desc.getIcon();
			if (icon != null) {
				icon.paintIcon(c.getDestination(), c.getGraphics(), x + 2, y + 2);
				return;
			}
		}
		
		ComponentFactory source = getFactory();
		if (source != null) {
			AttributeSet base = getBaseAttributes();
			source.paintIcon(c, x, y, base);
		}
	}

	private void expose(java.awt.Component c, int x, int y) {
		Bounds bds = getBounds();
		c.repaint(x + bds.getX(), y + bds.getY(),
			bds.getWidth(), bds.getHeight());
	}

	@Override
	public Cursor getCursor() { return cursor; }

	private void setState(Canvas canvas, int value) {
		if (value == SHOW_GHOST) {
			if (canvas.getProject().getLogisimFile().contains(canvas.getCircuit())
					&& AppPreferences.ADD_SHOW_GHOSTS.getBoolean()) {
				state = SHOW_GHOST;
			} else {
				state = SHOW_NONE;
			}
		} else{
			state = value;
		}
	}

	private Bounds getBounds() {
		Bounds ret = bounds;
		if (ret == null) {
			ComponentFactory source = getFactory();
			if (source == null) {
				ret = Bounds.EMPTY_BOUNDS;
			} else {
				AttributeSet base = getBaseAttributes();
				ret = source.getOffsetBounds(base).expand(5);
			}
			bounds = ret;
		}
		return ret;
	}
}
