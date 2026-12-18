/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.tools.key;

import java.awt.event.KeyEvent;
import java.util.HashMap;

import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.prefs.Shortcuts;

public class ParallelConfigurator implements KeyConfigurator, Cloneable {
	public static ParallelConfigurator create(KeyConfigurator a, KeyConfigurator b) {
		return new ParallelConfigurator(new KeyConfigurator[] { a, b });
	}

	public static ParallelConfigurator create(KeyConfigurator[] configs) {
		return new ParallelConfigurator(configs);
	}
	
	private KeyConfigurator[] handlers;
	
	private ParallelConfigurator(KeyConfigurator[] handlers) {
		this.handlers = handlers;
	}
	
	@Override
	public ParallelConfigurator clone() {
		ParallelConfigurator ret;
		try {
			ret = (ParallelConfigurator) super.clone();
		} catch (CloneNotSupportedException e) {
			e.printStackTrace();
			return null;
		}
		int len = this.handlers.length;
		ret.handlers = new KeyConfigurator[len];
		for (int i = 0; i < len; i++) {
			ret.handlers[i] = this.handlers[i].clone();
		}
		return ret;
	}
	
	@Override
	public boolean isPending() {
		for (KeyConfigurator h : handlers) {
			if (h.isPending()) return true;
		}
		return false;
	}

	@Override
	public String getPendingDisplay(AttributeSet attrs) {
		StringBuilder ret = new StringBuilder();
		for (KeyConfigurator h : handlers) {
			if (h.isPending()) {
				String s = h.getPendingDisplay(attrs);
				if (s != null && !s.isEmpty()) {
					if (ret.length() > 0) ret.append(" | ");
					ret.append(s);
				}
			}
		}
		return ret.length() == 0 ? null : ret.toString();
	}

	@Override
	public boolean isPendingValid(AttributeSet attrs) {
		for (KeyConfigurator h : handlers) {
			if (h.isPending() && !h.isPendingValid(attrs)) return false;
		}
		return true;
	}

	@Override
	public void cancelPending() {
		for (KeyConfigurator h : handlers) {
			h.cancelPending();
		}
	}

	public KeyConfigurationResult keyEventReceived(KeyConfigurationEvent event) {
		KeyConfigurator[] hs = handlers;
		if (event.isConsumed()) {
			return null;
		}
		if (event.getType() == KeyConfigurationEvent.KEY_PRESSED && isPending()) {
			KeyEvent ke = event.getKeyEvent();
			if ((Shortcuts.matchesIgnoring("confirm", ke, "invertTool", "traceWire")
					|| ke.getKeyCode() == KeyEvent.VK_ENTER)
					&& !isPendingValid(event.getAttributeSet())) {
				event.consume();
				return null;
			}
		}
		KeyConfigurationResult first = null;
		HashMap<Attribute<?>,Object> map = null;
		for (int i = 0; i < hs.length; i++) {
			KeyConfigurationResult result = hs[i].keyEventReceived(event);
			if (result != null) {
				if (first == null) {
					first = result;
				} else if (map == null) {
					map = new HashMap<Attribute<?>,Object>(first.getAttributeValues());
					map.putAll(result.getAttributeValues());
				} else {
					map.putAll(result.getAttributeValues());
				}
			}
		}
		if (map != null) {
			return new KeyConfigurationResult(event, map);
		} else {
			return first;
		}
	}
}
