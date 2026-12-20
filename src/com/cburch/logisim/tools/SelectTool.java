/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.tools;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import javax.swing.Icon;

import com.cburch.logisim.LogisimVersion;
import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.ReplacementMap;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.comp.ComponentDrawContext;
import com.cburch.logisim.comp.ComponentFactory;
import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Bounds;
import com.cburch.logisim.data.Direction;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.gui.main.Selection;
import com.cburch.logisim.gui.main.SelectionActions;
import com.cburch.logisim.gui.main.Selection.Event;
import com.cburch.logisim.prefs.AppPreferences;
import com.cburch.logisim.prefs.Shortcuts;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.tools.key.KeyConfigurationEvent;
import com.cburch.logisim.tools.key.KeyConfigurator;
import com.cburch.logisim.tools.key.KeyConfigurationResult;
import com.cburch.logisim.tools.key.NumericConfigurator;
import com.cburch.logisim.tools.move.MoveResult;
import com.cburch.logisim.tools.move.MoveGesture;
import com.cburch.logisim.tools.move.MoveRequestListener;
import com.cburch.logisim.util.GraphicsUtil;
import com.cburch.logisim.util.Icons;
import com.cburch.logisim.util.StringGetter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

public class SelectTool extends Tool {
	private static final Cursor selectCursor
		= Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR);
	private static final Cursor rectSelectCursor
		= Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);
	private static final Cursor moveCursor
		= Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR);

	private static final int IDLE = 0;
	private static final int MOVING = 1;
	private static final int RECT_SELECT = 2;
	private static final Icon toolIcon = Icons.getIcon("select.gif");

	private static final Color COLOR_UNMATCHED = new Color(192, 0, 0);
	private static final Color COLOR_COMPUTING = new Color(96, 192, 96);
	private static final Color COLOR_RECT_SELECT = new Color(0, 64, 128, 255);
	private static final Color BACKGROUND_RECT_SELECT = new Color(192, 192, 255, 192);
	
	private static class MoveRequestHandler implements MoveRequestListener {
		private Canvas canvas;
		
		MoveRequestHandler(Canvas canvas) {
			this.canvas = canvas;
		}
		
		public void requestSatisfied(MoveGesture gesture, int dx, int dy) {
			clearCanvasMessage(canvas, dx, dy);
		}
	}
	
	private class Listener implements Selection.Listener {
		public void selectionChanged(Event event) {
			cancelPendingNumeric();
			keyHandlers = null;
		}
	}
	
	private Location start;
	private int state;
	private int curDx;
	private int curDy;
	private boolean drawConnections;
	private MoveGesture moveGesture;
	private HashMap<Component,KeyConfigurator> keyHandlers;
	private HashSet<Selection> selectionsAdded;
	private Listener selListener;
	private boolean canceledDrag;

	public SelectTool() {
		start = null;
		state = IDLE;
		selectionsAdded = new HashSet<Selection>();
		selListener = new Listener();
		keyHandlers = null;
	}
	
	@Override
	public boolean equals(Object other) {
		return other instanceof SelectTool;
	}
	
	@Override
	public int hashCode() {
		return SelectTool.class.hashCode();
	}

	@Override
	public String getName() {
		return "Select Tool";
	}

	@Override
	public String getDisplayName() {
		return Strings.get("selectTool");
	}

	@Override
	public String getDescription() {
		return Strings.get("selectToolDesc");
	}
	
	@Override
	public AttributeSet getAttributeSet(Canvas canvas) {
		return canvas.getSelection().getAttributeSet();
	}

	@Override
	public boolean isAllDefaultValues(AttributeSet attrs, LogisimVersion ver) {
		return true;
	}

	@Override
	public void draw(Canvas canvas, ComponentDrawContext context) {
		Project proj = canvas.getProject();
		int dx = curDx;
		int dy = curDy;
		if (state == MOVING) {
			WirePreview preview = new WirePreview();
			canvas.getSelection().drawGhostsShifted(context, dx, dy, preview);
			Set<Component> removed = canvas.getSelection().getComponents();

			MoveGesture gesture = moveGesture;
			if (gesture != null && drawConnections && (dx != 0 || dy != 0)) {
				MoveResult result = gesture.findResult(dx, dy);
				if (result != null) {
					removed = new HashSet<>(removed);
					removed.addAll(result.getReplacementMap().getRemovals());
					Collection<Wire> wiresToAdd = result.getWiresToAdd();
					Graphics g = context.getGraphics();
					GraphicsUtil.switchToWidth(g, 3);
					g.setColor(Color.GRAY);
					for (Wire w : wiresToAdd) {
						preview.add(w);
						Location loc0 = w.getEnd0();
						Location loc1 = w.getEnd1();
						g.drawLine(loc0.getX(), loc0.getY(),
								loc1.getX(), loc1.getY());
					}
					GraphicsUtil.switchToWidth(g, 1);
					g.setColor(COLOR_UNMATCHED);
					for (Location conn : result.getUnconnectedLocations()) {
						int connX = conn.getX();
						int connY = conn.getY();
						g.fillOval(connX - 3, connY - 3, 6, 6);
						g.fillOval(connX + dx - 3, connY + dy - 3, 6, 6);
					}
				}
			}
			context.getGraphics().setColor(Color.GRAY);
			preview.draw(context.getGraphics(), canvas.getCircuit(), removed);
		} else if (state == RECT_SELECT) {
			int left = start.getX();
			int right = left + dx;
			if (left > right) { int i = left; left = right; right = i; }
			int top = start.getY();
			int bot = top + dy;
			if (top > bot) { int i = top; top = bot; bot = i; }
			
			Graphics gBase = context.getGraphics();
			int w = right - left - 1;
			int h = bot - top - 1;
			if (w > 2 && h > 2) {
				gBase.setColor(BACKGROUND_RECT_SELECT);
				gBase.fillRect(left + 1, top + 1, w - 1, h - 1);
			}
			
			Circuit circ = canvas.getCircuit();
			Bounds bds = Bounds.create(left, top, right - left, bot - top);
			for (Component c : circ.getAllWithin(bds)) {
				Location cloc = c.getLocation();
				Graphics gDup = gBase.create();
				context.setGraphics(gDup);
				c.getFactory().drawGhost(context, COLOR_RECT_SELECT,
						cloc.getX(), cloc.getY(), c.getAttributeSet());
				gDup.dispose();
			}

			gBase.setColor(COLOR_RECT_SELECT);
			GraphicsUtil.switchToWidth(gBase, 2);
			if (w < 0) w = 0;
			if (h < 0) h = 0;
			gBase.drawRect(left, top, w, h);
		}
		if (hasPendingNumeric()) {
			String text = getPendingNumericDisplay();
			if (text != null) {
				Bounds bds = canvas.getSelection().getBounds();
				int px = bds == Bounds.EMPTY_BOUNDS ? 10 : bds.getX() + bds.getWidth() + 8;
				int py = bds == Bounds.EMPTY_BOUNDS ? 20 : bds.getY() + 14;
				NumericConfigurator.drawPendingBadge(context.getGraphics(), px, py,
						text, arePendingNumericValid());
			}
		}
	}
	
	@Override
	public void select(Canvas canvas) {
		Selection sel = canvas.getSelection();
		if (!selectionsAdded.contains(sel)) {
			sel.addListener(selListener);
		}
	}
	
	@Override
	public void deselect(Canvas canvas) {
		cancelPendingNumeric();
		moveGesture = null;
		canceledDrag = false;
	}
	
	@Override
	public void mouseEntered(Canvas canvas, Graphics g, MouseEvent e) {
	}

	@Override
	public void mouseMoved(Canvas canvas, Graphics g, MouseEvent e) {
		Selection sel = canvas.getSelection();
		if (state == IDLE && sel.isPointerFollowing() && !sel.getFloatingComponents().isEmpty()) {
			sel.moveFloatingTo(Location.create(e.getX(), e.getY()));
			if (sel.hasFloatingConflict()) {
				canvas.setErrorMessage(Strings.getter("exclusiveError"));
			} else {
				canvas.setErrorMessage(null);
			}
			canvas.repaint();
		}
	}

	private boolean commitFloatingSelection(Canvas canvas) {
		Project proj = canvas.getProject();
		Selection sel = canvas.getSelection();
		if (!proj.getLogisimFile().contains(canvas.getCircuit())) {
			canvas.setErrorMessage(Strings.getter("cannotModifyError"));
			return false;
		}
		if (sel.hasFloatingNegativeBounds()) {
			canvas.setErrorMessage(Strings.getter("negativeCoordError"));
			return false;
		}
		if (sel.hasFloatingConflict()) {
			canvas.setErrorMessage(Strings.getter("exclusiveError"));
			return false;
		}
		canvas.setErrorMessage(null);
		Action act = SelectionActions.commitFloating(sel);
		if (act != null) {
			proj.doAction(act);
		}
		canvas.repaint();
		return true;
	}

	@Override
	public void mousePressed(Canvas canvas, Graphics g, MouseEvent e) {
		cancelPendingNumeric();
		Project proj = canvas.getProject();
		Selection sel = canvas.getSelection();
		Circuit circuit = canvas.getCircuit();
		canceledDrag = false;
		start = Location.create(e.getX(), e.getY());
		curDx = 0;
		curDy = 0;
		moveGesture = null;

		if (sel.isFloatingPlacement() && e.getButton() == MouseEvent.BUTTON1) {
			if (sel.isPointerFollowing()) {
				sel.moveFloatingTo(Location.create(e.getX(), e.getY()));
			}
			commitFloatingSelection(canvas);
			return;
		}

		// if the user clicks into the selection,
		// selection is being modified
		Collection<Component> in_sel = sel.getComponentsContaining(start, g);
		if (!in_sel.isEmpty()) {
			if (!Shortcuts.held("extendSelection", e.getModifiersEx())) {
				setState(proj, MOVING);
				proj.repaintCanvas();
				return;
			} else {
				Action act = SelectionActions.drop(sel, in_sel);
				if (act != null) {
					proj.doAction(act);
				}
			}
		}

		// if the user clicks into a component outside selection, user
		// wants to add/reset selection
		Collection<Component> clicked = circuit.getAllContaining(start, g);
		if (!clicked.isEmpty()) {
			if (!Shortcuts.held("extendSelection", e.getModifiersEx())) {
				if (sel.getComponentsContaining(start).isEmpty()) {
					Action act = SelectionActions.dropAll(sel);
					if (act != null) {
						proj.doAction(act);
					}
				}
			}
			for (Component comp : clicked) {
				if (!in_sel.contains(comp)) {
					sel.add(comp);
				}
			}
			setState(proj, MOVING);
			proj.repaintCanvas();
			return;
		}

		// The user clicked on the background. This is a rectangular
		// selection, possibly extending the previous selection.
		if (!Shortcuts.held("extendSelection", e.getModifiersEx())) {
			Action act = SelectionActions.dropAll(sel);
			if (act != null) {
				proj.doAction(act);
			}
		}
		setState(proj, RECT_SELECT);
		proj.repaintCanvas();
	}

	@Override
	public void mouseDragged(Canvas canvas, Graphics g, MouseEvent e) {
		if (canceledDrag) return;
		if (state == MOVING) {
			Project proj = canvas.getProject();
			computeDxDy(canvas, e, g);
			handleMoveDrag(canvas, curDx, curDy, e.getModifiersEx());
		} else if (state == RECT_SELECT) {
			Project proj = canvas.getProject();
			curDx = e.getX() - start.getX();
			curDy = e.getY() - start.getY();
			proj.repaintCanvas();
		}
	}
	
	private void handleMoveDrag(Canvas canvas, int dx, int dy, int modsEx) {
		boolean connect = shouldConnect(canvas, modsEx);
		drawConnections = connect;
		if (connect) {
			MoveGesture gesture = moveGesture;
			if (gesture == null) {
				gesture = new MoveGesture(new MoveRequestHandler(canvas),
					canvas.getCircuit(), canvas.getSelection().getAnchoredComponents());
				moveGesture = gesture;
			}
			if (dx != 0 || dy != 0) {
				boolean queued = gesture.enqueueRequest(dx, dy);
				if (queued) {
					canvas.setErrorMessage(new ComputingMessage(dx, dy), COLOR_COMPUTING);
					// maybe CPU scheduled led the request to be satisfied
					// just before the "if(queued)" statement. In any case, it
					// doesn't hurt to check to ensure the message belongs.
					if (gesture.findResult(dx, dy) != null) {
						clearCanvasMessage(canvas, dx, dy);
					}
				}
			}
		}
		canvas.repaint();
	}

	private boolean shouldConnect(Canvas canvas, int modsEx) {
		return AppPreferences.MOVE_KEEP_CONNECT.getBoolean() != Shortcuts.held("toggleConnect", modsEx);
	}

	@Override
	public void mouseReleased(Canvas canvas, Graphics g, MouseEvent e) {
		if (canceledDrag) {
			canceledDrag = false;
			return;
		}
		Project proj = canvas.getProject();
		if (state == MOVING) {
			setState(proj, IDLE);
			computeDxDy(canvas, e, g);
			int dx = curDx;
			int dy = curDy;
			moveSelection(canvas, dx, dy, shouldConnect(canvas, e.getModifiersEx()));
			moveGesture = null;
			proj.repaintCanvas();
		} else if (state == RECT_SELECT) {
			Bounds bds = Bounds.create(start).add(start.getX() + curDx,
				start.getY() + curDy);
			Circuit circuit = canvas.getCircuit();
			Selection sel = canvas.getSelection();
			Collection<Component> in_sel = sel.getComponentsWithin(bds, g);
			for (Component comp : circuit.getAllWithin(bds, g)) {
				if (!in_sel.contains(comp)) sel.add(comp);
			}
			Action act = SelectionActions.drop(sel, in_sel);
			if (act != null) {
				proj.doAction(act);
			}
			setState(proj, IDLE);
			proj.repaintCanvas();
		}
	}
	
	private void moveSelection(Canvas canvas, int dx, int dy, boolean connect) {
		Project proj = canvas.getProject();
		Selection sel = canvas.getSelection();
		if (dx == 0 && dy == 0) return;
		if (!proj.getLogisimFile().contains(canvas.getCircuit())) {
			canvas.setErrorMessage(Strings.getter("cannotModifyError"));
			return;
		}
		if (sel.hasConflictWhenMoved(dx, dy)) {
			canvas.setErrorMessage(Strings.getter("exclusiveError"));
			return;
		}

		drawConnections = false;
		ReplacementMap repl = null;
		if (connect) {
			MoveGesture gesture = moveGesture;
			if (gesture == null) {
				gesture = new MoveGesture(new MoveRequestHandler(canvas),
						canvas.getCircuit(), sel.getAnchoredComponents());
			}
			canvas.setErrorMessage(new ComputingMessage(dx, dy), COLOR_COMPUTING);
			MoveResult result = gesture.forceRequest(dx, dy);
			clearCanvasMessage(canvas, dx, dy);
			if (result == null) return;
			repl = result.getReplacementMap();
		}
		proj.doAction(SelectionActions.translate(sel, dx, dy, repl));
	}

	private boolean selectionKey(Canvas canvas, KeyEvent e) {
		Project proj = canvas.getProject();
		Selection sel = canvas.getSelection();
		if ((state == MOVING || state == RECT_SELECT)
				&& Shortcuts.matchesIgnoring("cancel", e, "toggleConnect", "extendSelection")) {
			if (canvas.getErrorMessage() instanceof ComputingMessage) {
				canvas.setErrorMessage(null);
			}
			curDx = 0;
			curDy = 0;
			drawConnections = false;
			moveGesture = null;
			start = null;
			canceledDrag = true;
			setState(proj, IDLE);
			canvas.repaint();
			return true;
		}
		if (sel.isEmpty()) {
			if (state == IDLE && Shortcuts.matches("cancel", e)
					&& !(proj.getTool() instanceof EditTool)) {
				return canvas.returnToEditTool();
			}
			return false;
		}
		boolean floating = !sel.getFloatingComponents().isEmpty();
		if (state == IDLE && Shortcuts.matches("cancel", e)) {
			if (floating) {
				SelectionActions.cancelFloating(proj, sel);
				canvas.setErrorMessage(null);
				canvas.repaint();
				return true;
			} else {
				SelectionActions.dropAll(sel);
				canvas.repaint();
				return true;
			}
		}
		Direction arrow = FacingKey.arrow(e);
		UnaryOperator<Direction> turn = FacingKey.forEvent(e);
		if (floating && (arrow != null || turn != null) && (state == IDLE || state == MOVING)) {
			int dx = state == MOVING ? curDx : 0;
			int dy = state == MOVING ? curDy : 0;
			if (state == MOVING) {
				setState(canvas.getProject(), IDLE);
				moveGesture = null;
				drawConnections = false;
			}
			if (arrow != null) {
				Location delta = Location.create(0, 0).translate(arrow, 10);
				dx += delta.getX();
				dy += delta.getY();
			}
			positionFloating(canvas, dx, dy, turn, arrow != null);
			return true;
		}
		if (state != IDLE) return false;
		if (Shortcuts.matches("confirm", e) && floating) {
			commitFloatingSelection(canvas);
			return true;
		}
		if (arrow == null || (e.getModifiersEx() & KeyEvent.BUTTON1_DOWN_MASK) != 0) return false;
		Location delta = Location.create(0, 0).translate(arrow, 10);
		int dx = delta.getX();
		int dy = delta.getY();
		Bounds b = sel.getBounds();
		if ((dx < 0 && b.getX() + dx < 0) || (dy < 0 && b.getY() + dy < 0)) return true;
		canvas.setErrorMessage(null);
		boolean detached = Shortcuts.owner(Shortcuts.stroke(e)).id.startsWith("detach");
		moveSelection(canvas, dx, dy, !detached && AppPreferences.MOVE_KEEP_CONNECT.getBoolean());
		canvas.revealSelection();
		return true;
	}

	private void positionFloating(Canvas canvas, int dx, int dy, UnaryOperator<Direction> turn, boolean detach) {
		Selection sel = canvas.getSelection();
		Collection<Component> floating = sel.getFloatingComponents();
		// Rotate the whole group, including both ends of every wire. Preserve
		// the upper-left of its grid anchors so inverse turns round-trip exactly.
		Location first = floating.iterator().next().getLocation();
		int x = first.getX(), y = first.getY(), maxX = x, maxY = y;
		for (Component c : floating) {
			Location a = c.getLocation();
			Location b = c instanceof Wire ? ((Wire) c).getEnd1() : a;
			x = Math.min(x, a.getX());
			y = Math.min(y, a.getY());
			maxX = Math.max(maxX, b.getX());
			maxY = Math.max(maxY, b.getY());
		}
		Direction to = turn == null ? Direction.EAST : turn.apply(Direction.EAST);
		if (to == Direction.SOUTH) dx += maxY - y;
		if (to == Direction.NORTH) dy += maxX - x;
		ArrayList<Component> next = new ArrayList<>();
		for (Component c : floating) {
			Location loc = c.getLocation().rotate(Direction.EAST, to, x, y).translate(dx, dy);
			Component copy;
			if (c instanceof Wire) {
				Location end = ((Wire) c).getEnd1().rotate(Direction.EAST, to, x, y).translate(dx, dy);
				copy = Wire.create(loc, end);
			} else {
				AttributeSet attrs = (AttributeSet) c.getAttributeSet().clone();
				Attribute<Direction> attr = FacingKey.attribute(c.getFactory(), attrs);
				if (turn != null && attr != null) attrs.setValue(attr, turn.apply(attrs.getValue(attr)));
				copy = c.getFactory().createComponent(loc, attrs);
			}
			Bounds bounds = copy.getBounds();
			if (bounds.getX() < 0 || bounds.getY() < 0) {
				canvas.setErrorMessage(Strings.getter("negativeCoordError"));
				return;
			}
			next.add(copy);
		}
		SelectionActions.positionFloating(sel, next, detach);
		if (sel.hasFloatingConflict()) {
			canvas.setErrorMessage(Strings.getter("exclusiveError"));
		} else {
			canvas.setErrorMessage(null);
		}
		canvas.revealSelection();
		canvas.repaint();
	}

	public boolean hasPendingNumeric() {
		if (keyHandlers == null) return false;
		for (KeyConfigurator handler : keyHandlers.values()) {
			if (handler.isPending()) return true;
		}
		return false;
	}

	public String getPendingNumericDisplay() {
		if (keyHandlers == null) return null;
		for (Map.Entry<Component, KeyConfigurator> entry : keyHandlers.entrySet()) {
			if (entry.getValue().isPending()) {
				return entry.getValue().getPendingDisplay(entry.getKey().getAttributeSet());
			}
		}
		return null;
	}

	private boolean arePendingNumericValid() {
		if (keyHandlers == null) return true;
		for (Map.Entry<Component, KeyConfigurator> entry : keyHandlers.entrySet()) {
			if (entry.getValue().isPending()
					&& !entry.getValue().isPendingValid(entry.getKey().getAttributeSet())) {
				return false;
			}
		}
		return true;
	}

	private void cancelPendingNumeric() {
		if (keyHandlers == null) return;
		for (KeyConfigurator handler : keyHandlers.values()) {
			handler.cancelPending();
		}
	}

	@Override
	public void keyPressed(Canvas canvas, KeyEvent e) {
		if (hasPendingNumeric()) {
			processKeyEvent(canvas, e, KeyConfigurationEvent.KEY_PRESSED);
			if (e.isConsumed()) {
				canvas.repaint();
				return;
			}
		}
		if (selectionKey(canvas, e)) {
			e.consume();
		} else if (state == MOVING && Shortcuts.modifierKey("toggleConnect", e)) {
			handleMoveDrag(canvas, curDx, curDy, e.getModifiersEx());
		} else {
			if (Shortcuts.deletes(e)) {
				if (!canvas.getSelection().isEmpty()) {
					Action act = SelectionActions.clear(canvas.getSelection());
					canvas.getProject().doAction(act);
					e.consume();
				}
			} else {
				UnaryOperator<Direction> change = FacingKey.forEvent(e);
				if (state == IDLE && change != null && changeFacing(canvas, change)) {
					e.consume();
				} else {
					processKeyEvent(canvas, e, KeyConfigurationEvent.KEY_PRESSED);
				}
			}
		}
	}
	
	private boolean changeFacing(Canvas canvas, UnaryOperator<Direction> change) {
		Circuit circuit = canvas.getCircuit();
		if (!canvas.getProject().getLogisimFile().contains(circuit)) return false;
		boolean handled = false;
		SetAttributeAction act = new SetAttributeAction(circuit,
				Strings.getter("selectionRefaceAction"));
		for (Component comp : canvas.getSelection().getComponents()) {
			if (comp instanceof Wire) continue;
			AttributeSet attrs = comp.getAttributeSet();
			Attribute<Direction> attr = FacingKey.attribute(comp.getFactory(), attrs);
			if (attr != null) {
				handled = true;
				Direction facing = attrs.getValue(attr);
				Direction next = change.apply(facing);
				if (next != facing) act.set(comp, attr, next);
			}
		}
		if (!act.isEmpty()) canvas.getProject().doAction(act);
		return handled;
	}

	@Override
	public void keyReleased(Canvas canvas, KeyEvent e) {
		if (state == MOVING && Shortcuts.modifierKey("toggleConnect", e)) {
			handleMoveDrag(canvas, curDx, curDy, e.getModifiersEx());
		} else {
			processKeyEvent(canvas, e, KeyConfigurationEvent.KEY_RELEASED);
		}
	}
	
	@Override
	public void keyTyped(Canvas canvas, KeyEvent e) {
		processKeyEvent(canvas, e, KeyConfigurationEvent.KEY_TYPED);
	}
	
	private void processKeyEvent(Canvas canvas, KeyEvent e, int type) {
		HashMap<Component, KeyConfigurator> handlers = keyHandlers;
		if (handlers == null) {
			handlers = new HashMap<Component, KeyConfigurator>();
			Selection sel = canvas.getSelection();
			for (Component comp : sel.getComponents()) {
				ComponentFactory factory = comp.getFactory();
				AttributeSet attrs = comp.getAttributeSet();
				Object handler = factory.getFeature(KeyConfigurator.class, attrs);
				if (handler != null) {
					KeyConfigurator base = (KeyConfigurator) handler;
					handlers.put(comp, base.clone());
				}
			}
			keyHandlers = handlers;
		}

		if (!handlers.isEmpty()) {
			if (!canvas.getProject().getLogisimFile().contains(canvas.getCircuit())) {
				cancelPendingNumeric();
				return;
			}
			boolean hasPendingBefore = hasPendingNumeric();
			if (type == KeyConfigurationEvent.KEY_PRESSED && hasPendingBefore
					&& (Shortcuts.matchesIgnoring("confirm", e, "invertTool", "traceWire")
						|| e.getKeyCode() == KeyEvent.VK_ENTER)
					&& !arePendingNumericValid()) {
				e.consume();
				canvas.repaint();
				return;
			}
			boolean consume = false;
			ArrayList<KeyConfigurationResult> results;
			results = new ArrayList<KeyConfigurationResult>();
			for (Map.Entry<Component, KeyConfigurator> entry : handlers.entrySet()) {
				Component comp = entry.getKey();
				KeyConfigurator handler = entry.getValue();
				KeyConfigurationEvent event = new KeyConfigurationEvent(type,
						comp.getAttributeSet(), e, comp);
				KeyConfigurationResult result = handler.keyEventReceived(event);
				consume |= event.isConsumed();
				if (result != null) {
					results.add(result);
				}
			}
			if (consume) {
				e.consume();
			}
			if (!results.isEmpty()) {
				SetAttributeAction act = new SetAttributeAction(canvas.getCircuit(),
						Strings.getter("changeComponentAttributesAction"));
				for (KeyConfigurationResult result : results) {
					Component comp = (Component) result.getEvent().getData();
					Map<Attribute<?>,Object> newValues = result.getAttributeValues();
					for (Map.Entry<Attribute<?>,Object> entry : newValues.entrySet()) {
						act.set(comp, entry.getKey(), entry.getValue());
					}
				}
				if (!act.isEmpty()) {
					canvas.getProject().doAction(act);
				}
			}
			if (consume || hasPendingBefore || hasPendingNumeric()) {
				canvas.repaint();
			}
		}
	}

	private void computeDxDy(Canvas canvas, MouseEvent e, Graphics g) {
		Selection sel = canvas.getSelection();
		Bounds bds = sel.getBounds(g);
		int dx;
		int dy;
		if (bds == Bounds.EMPTY_BOUNDS) {
			dx = e.getX() - start.getX();
			dy = e.getY() - start.getY();
		} else {
			dx = Math.max(e.getX() - start.getX(), -bds.getX());
			dy = Math.max(e.getY() - start.getY(), -bds.getY());
		}

		if (sel.shouldSnap()) {
			dx = Canvas.snapXToGrid(dx);
			dy = Canvas.snapYToGrid(dy);
		}
		curDx = dx;
		curDy = dy;
	}

	@Override
	public void paintIcon(ComponentDrawContext c, int x, int y) {
		Graphics g = c.getGraphics();
		if (toolIcon != null) {
			toolIcon.paintIcon(c.getDestination(), g, x + 2, y + 2);
		} else {
			int[] xp = { x+ 5, x+ 5, x+ 9, x+12, x+14, x+11, x+16 };
			int[] yp = { y   , y+17, y+12, y+18, y+18, y+12, y+12 };
			g.setColor(java.awt.Color.black);
			g.fillPolygon(xp, yp, xp.length);
		}
	}

	@Override
	public Cursor getCursor() {
		return state == IDLE ? selectCursor :
			(state == RECT_SELECT ? rectSelectCursor : moveCursor);
	}
	
	@Override
	public Set<Component> getHiddenComponents(Canvas canvas) {
		if (state == MOVING) {
			int dx = curDx;
			int dy = curDy;
			if (dx == 0 && dy == 0) {
				return null;
			}

			Set<Component> sel = canvas.getSelection().getComponents();
			MoveGesture gesture = moveGesture;
			if (gesture != null && drawConnections) {
				MoveResult result = gesture.findResult(dx, dy);
				if (result != null) {
					HashSet<Component> ret = new HashSet<Component>(sel);
					ret.addAll(result.getReplacementMap().getRemovals());
					return ret;
				}
			}
			return sel;
		} else {
			return null;
		}
	}

	private void setState(Project proj, int new_state) {
		if (state == new_state) return; // do nothing if state not new

		state = new_state;
		if (proj.getFrame() != null && proj.getFrame().getCanvas() != null) {
			proj.getFrame().getCanvas().setCursor(getCursor());
		}
	}
	
	private static void clearCanvasMessage(Canvas canvas, int dx, int dy) {
		Object getter = canvas.getErrorMessage();
		if (getter instanceof ComputingMessage) {
			ComputingMessage msg = (ComputingMessage) getter;
			if (msg.dx == dx && msg.dy == dy) {
				canvas.setErrorMessage(null);
				canvas.repaint();
			}
		}
	}
	
	private static class ComputingMessage implements StringGetter {
		private int dx;
		private int dy;
		
		public ComputingMessage(int dx, int dy) { this.dx = dx; this.dy = dy; }
		
		public String get() {
			return Strings.get("moveWorkingMsg");
		}
	}
}
