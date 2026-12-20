/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.gui.main;

import java.awt.Color;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitEvent;
import com.cburch.logisim.circuit.CircuitListener;
import com.cburch.logisim.circuit.ReplacementMap;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.comp.ComponentDrawContext;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Bounds;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.proj.ProjectEvent;
import com.cburch.logisim.proj.ProjectListener;
import com.cburch.logisim.tools.CustomHandles;
import com.cburch.logisim.tools.WirePreview;

public class Selection extends SelectionBase {
	public static class Event {
		Object source;
		Event(Object source) { this.source = source; }
		public Object getSource() { return source; }
	}

	public static interface Listener {
		public void selectionChanged(Selection.Event event);
	}
	
	private class MyListener implements ProjectListener, CircuitListener {
		private final WeakHashMap<Action, SelectionSave> before = new WeakHashMap<>();
		private final WeakHashMap<Action, SelectionSave> after = new WeakHashMap<>();

		public void projectChanged(ProjectEvent event) {
			int type = event.getAction();
			if (type == ProjectEvent.ACTION_START) {
				Action act = (Action) event.getData();
				if (!(act instanceof SelectionActions.CommitFloating)) {
					before.put(act, SelectionSave.create(Selection.this));
				}
			} else if (type == ProjectEvent.ACTION_COMPLETE || type == ProjectEvent.ACTION_MERGE) {
				Action act = (Action) event.getData();
				if (act == null) return;
				SelectionSave save = before.get(type == ProjectEvent.ACTION_MERGE
						? event.getOldData() : act);
				if (save != null && !save.isSame(Selection.this)) {
					before.put(act, save);
					after.put(act, SelectionSave.create(Selection.this));
				} else {
					before.remove(act);
					after.remove(act);
				}
			} else if (type == ProjectEvent.UNDO_COMPLETE || type == ProjectEvent.REDO_COMPLETE) {
				Circuit circ = event.getProject().getCurrentCircuit();
				SelectionSave save = (type == ProjectEvent.UNDO_COMPLETE ? before : after)
						.get(event.getData());
				if (save != null) {
					lifted.clear();
					selected.clear();
					for (int i = 0; i < 2; i++) {
						Component[] cs;
						if (i == 0) cs = save.getFloatingComponents();
						else cs = save.getAnchoredComponents();

						if (cs != null) {
							for (Component c : cs) {
								if (circ.contains(c)) {
									selected.add(c);
								} else {
									lifted.add(c);
								}
							}
						}
					}
					fireSelectionChanged();
				}
			}
		}
		
		public void circuitChanged(CircuitEvent event) {
			if (event.getAction() == CircuitEvent.TRANSACTION_DONE) {
				Circuit circuit = event.getCircuit();
				ReplacementMap repl = event.getResult().getReplacementMap(circuit);
				boolean change = false;
				
				ArrayList<Component> oldAnchored;
				oldAnchored = new ArrayList<Component>(getComponents());
				for (Component comp : oldAnchored) {
					Collection<Component> replacedBy = repl.get(comp);
					if (replacedBy != null) {
						change = true;
						selected.remove(comp);
						lifted.remove(comp);
						for (Component add : replacedBy) {
							if (circuit.contains(add)) {
								selected.add(add);
							} else {
								lifted.add(add);
							}
						}
					}
				}
				
				if (change) {
					fireSelectionChanged();
				}
			}
		}       
	}

	private MyListener myListener;
	private boolean isVisible = true;
	private SelectionAttributes attrs;

	public Selection(Project proj, Canvas canvas) {
		super(proj);
		
		myListener = new MyListener();
		attrs = new SelectionAttributes(canvas, this);
		proj.addProjectListener(myListener);
		proj.addCircuitListener(myListener);
	}

	//
	// query methods
	//
	private boolean keyboardPlacement;
	private boolean pointerFollowing;
	private boolean previewOnly;

	public boolean isKeyboardPlacement() {
		return keyboardPlacement;
	}

	public boolean isPointerFollowing() {
		return pointerFollowing;
	}

	public boolean isPreviewOnly() {
		return previewOnly;
	}

	public boolean isFloatingPlacement() {
		return keyboardPlacement || pointerFollowing;
	}

	@Override
	public void fireSelectionChanged() {
		keyboardPlacement = false;
		pointerFollowing = false;
		previewOnly = false;
		super.fireSelectionChanged();
	}

	void startFloatingPreview(Collection<Component> comps) {
		selected.clear();
		lifted.clear();
		lifted.addAll(comps);
		fireSelectionChanged();
		pointerFollowing = true;
		previewOnly = true;
	}

	public void moveFloatingTo(Location target) {
		if (lifted.isEmpty()) return;
		Bounds bds = computeBounds(lifted);
		int cx = bds.getX() + bds.getWidth() / 2;
		int cy = bds.getY() + bds.getHeight() / 2;
		int dx = snapDeltaToGrid(target.getX() - cx);
		int dy = snapDeltaToGrid(target.getY() - cy);
		if (bds.getX() + dx < 0) {
			dx += ((-bds.getX() - dx + 9) / 10) * 10;
		}
		if (bds.getY() + dy < 0) {
			dy += ((-bds.getY() - dy + 9) / 10) * 10;
		}
		if (dx == 0 && dy == 0) return;
		HashMap<Component, Component> moved = copyComponents(lifted, dx, dy);
		boolean wasPointer = pointerFollowing;
		boolean wasPreview = previewOnly;
		lifted.clear();
		lifted.addAll(moved.values());
		super.fireSelectionChanged();
		pointerFollowing = wasPointer;
		previewOnly = wasPreview;
	}

	// Moving the ghost changes the pending paste, not the circuit or its history.
	void positionFloating(Collection<Component> next, Action action, boolean detach) {
		boolean wasPreview = previewOnly;
		boolean wasKeyboard = keyboardPlacement;
		boolean wasPointer = pointerFollowing;
		lifted.clear();
		lifted.addAll(next);
		fireSelectionChanged();
		if (detach) {
			keyboardPlacement = true;
			pointerFollowing = false;
		} else {
			keyboardPlacement = wasKeyboard;
			pointerFollowing = wasPointer;
		}
		previewOnly = wasPreview;
		if (action != null && myListener.after.containsKey(action)) {
			myListener.after.put(action, SelectionSave.create(this));
		}
	}

	public void discardFloating() {
		if (lifted.isEmpty()) return;
		lifted.clear();
		fireSelectionChanged();
	}

	public boolean isEmpty() {
		return selected.isEmpty() && lifted.isEmpty();
	}
	
	public AttributeSet getAttributeSet() {
		return attrs;
	}

	@Override
	public boolean equals(Object other) {
		if (!(other instanceof Selection)) return false;
		Selection otherSelection = (Selection) other;
		return this.selected.equals(otherSelection.selected)
			&& this.lifted.equals(otherSelection.lifted);
	}

	public Set<Component> getComponents() {
		return unionSet;
	}
	
	public Collection<Component> getAnchoredComponents() {
		return selected;
	}
	
	public Collection<Component> getFloatingComponents() {
		return lifted;
	}

	public Collection<Component> getComponentsContaining(Location query) {
		HashSet<Component> ret = new HashSet<Component>();
		for (Component comp : unionSet) {
			if (comp.contains(query)) ret.add(comp);
		}
		return ret;
	}

	public Collection<Component> getComponentsContaining(Location query, Graphics g) {
		HashSet<Component> ret = new HashSet<Component>();
		for (Component comp : unionSet) {
			if (comp.contains(query, g)) ret.add(comp);
		}
		return ret;
	}

	public Collection<Component> getComponentsWithin(Bounds bds) {
		HashSet<Component> ret = new HashSet<Component>();
		for (Component comp : unionSet) {
			if (bds.contains(comp.getBounds())) ret.add(comp);
		}
		return ret;
	}

	public Collection<Component> getComponentsWithin(Bounds bds, Graphics g) {
		HashSet<Component> ret = new HashSet<Component>();
		for (Component comp : unionSet) {
			if (bds.contains(comp.getBounds(g))) ret.add(comp);
		}
		return ret;
	}

	public boolean contains(Component comp) {
		return unionSet.contains(comp);
	}

	//
	// graphics methods
	//
	public void draw(ComponentDrawContext context, Set<Component> hidden) {
		Graphics g = context.getGraphics();

		Color floatingColor = (hasFloatingConflict() || hasFloatingNegativeBounds())
				? new Color(220, 64, 64) : Color.GRAY;
		WirePreview preview = lifted.isEmpty() ? null : new WirePreview();
		for (Component c : lifted) {
			if (!hidden.contains(c)) {
				preview.add(c, 0, 0);
				Location loc = c.getLocation();
	
				Graphics g_new = g.create();
				context.setGraphics(g_new);
				c.getFactory().drawGhost(context, floatingColor,
						loc.getX(), loc.getY(), c.getAttributeSet());
				g_new.dispose();
			}
		}

		for (Component comp : unionSet) {
			if (!suppressHandles.contains(comp) && !hidden.contains(comp)) {
				Graphics g_new = g.create();
				context.setGraphics(g_new);
				CustomHandles handler
					= (CustomHandles) comp.getFeature(CustomHandles.class);
				if (handler == null) {
					context.drawHandles(comp);
				} else {
					handler.drawHandles(context);
				}
				g_new.dispose();
			}
		}

		context.setGraphics(g);
		if (preview != null) {
			Color saved = g.getColor();
			g.setColor(floatingColor);
			preview.draw(g, context.getCircuit(), hidden);
			g.setColor(saved);
		}
	}

	public void drawGhostsShifted(ComponentDrawContext context, int dx, int dy) {
		drawGhostsShifted(context, dx, dy, new WirePreview());
	}

	public void drawGhostsShifted(ComponentDrawContext context,
			int dx, int dy, WirePreview preview) {
		if (shouldSnap()) {
			dx = Canvas.snapXToGrid(dx);
			dy = Canvas.snapYToGrid(dy);
		}
		Graphics g = context.getGraphics();
		for (Component comp : unionSet) {
			preview.add(comp, dx, dy);
			AttributeSet attrs = comp.getAttributeSet();
			Location loc = comp.getLocation();
			int x = loc.getX() + dx;
			int y = loc.getY() + dy;
			context.setGraphics(g.create());
			comp.getFactory().drawGhost(context, Color.gray, x, y, attrs);
			context.getGraphics().dispose();
		}
		context.setGraphics(g);
	}
	
	@Override
	public void print() {
		System.err.println(" isVisible: " + isVisible); //OK
		super.print();
	}

}
