/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.tools.key;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Locale;

import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.prefs.Shortcuts;

public abstract class NumericConfigurator<V> implements KeyConfigurator, Cloneable {
	private Attribute<V> attr;
	private int minValue;
	private int maxValue;
	private int radix;
	private int modsEx;
	private StringBuilder pending;
	
	public NumericConfigurator(Attribute<V> attr, int min, int max, int modifiersEx) {
		this(attr, min, max, modifiersEx, 10);
	}
	
	public NumericConfigurator(Attribute<V> attr, int min, int max,
			int modifiersEx, int radix) {
		this.attr = attr;
		this.minValue = min;
		this.maxValue = max;
		this.radix = radix;
		this.modsEx = modifiersEx;
		this.pending = new StringBuilder();
	}
	
	@Override
	public NumericConfigurator<V> clone() {
		try {
			@SuppressWarnings("unchecked")
			NumericConfigurator<V> ret = (NumericConfigurator<V>) super.clone();
			ret.pending = new StringBuilder();
			return ret;
		} catch (CloneNotSupportedException e) {
			e.printStackTrace();
			return null;
		}
	}
	
	protected int getMinimumValue(AttributeSet attrs) {
		return minValue;
	}
	
	protected int getMaximumValue(AttributeSet attrs) {
		return maxValue;
	}
	
	protected abstract V createValue(int value);
	
	@Override
	public boolean isPending() {
		return pending.length() > 0;
	}

	@Override
	public void cancelPending() {
		pending.setLength(0);
	}

	@Override
	public boolean isPendingValid(AttributeSet attrs) {
		return parsePending(attrs) != null;
	}

	@Override
	public String getPendingDisplay(AttributeSet attrs) {
		if (pending.length() == 0) return null;
		String label = attr.getDisplayName() + ": " + pending;
		if (isPendingValid(attrs)) {
			return label;
		}
		int min = getMinimumValue(attrs);
		int max = getMaximumValue(attrs);
		boolean hexUnsigned = radix == 16 && min == Integer.MIN_VALUE && max == Integer.MAX_VALUE;
		String minStr = hexUnsigned ? "0" : Integer.toString(min, radix).toUpperCase(Locale.ROOT);
		String maxStr = hexUnsigned ? "FFFFFFFF" : Integer.toString(max, radix).toUpperCase(Locale.ROOT);
		return label + " (" + minStr + "\u2013" + maxStr + ")";
	}

	private Integer parsePending(AttributeSet attrs) {
		if (pending.length() == 0) return null;
		int min = getMinimumValue(attrs);
		int max = getMaximumValue(attrs);
		String text = pending.toString();
		if (radix == 16 && min == Integer.MIN_VALUE && max == Integer.MAX_VALUE) {
			if (text.length() > 8) return null;
			try {
				long val = Long.parseLong(text, 16);
				if (val >= 0 && val <= 0xFFFFFFFFL) {
					return Integer.valueOf((int) val);
				}
			} catch (NumberFormatException ignored) { }
			return null;
		}
		try {
			long val = Long.parseLong(text, radix);
			if (val >= min && val <= max) {
				return Integer.valueOf((int) val);
			}
		} catch (NumberFormatException ignored) { }
		return null;
	}

	public static void drawPendingBadge(Graphics g, int x, int y, String text, boolean valid) {
		if (g == null || text == null || text.isEmpty()) return;
		Graphics g2 = g.create();
		Font font = g2.getFont().deriveFont(Font.BOLD, 12f);
		g2.setFont(font);
		FontMetrics fm = g2.getFontMetrics();
		int pad = 4;
		int w = fm.stringWidth(text) + 2 * pad;
		int h = fm.getAscent() + fm.getDescent() + 2 * pad;
		int bx = Math.max(2, x);
		int by = Math.max(2, y - fm.getAscent() - pad);
		g2.setColor(valid ? new Color(255, 255, 210) : new Color(255, 224, 224));
		g2.fillRect(bx, by, w, h);
		g2.setColor(valid ? Color.BLACK : new Color(180, 0, 0));
		g2.drawRect(bx, by, w, h);
		g2.drawString(text, bx + pad, by + pad + fm.getAscent());
		g2.dispose();
	}

	public KeyConfigurationResult keyEventReceived(KeyConfigurationEvent event) {
		if (event.getType() == KeyConfigurationEvent.KEY_TYPED) {
			KeyEvent e = event.getKeyEvent();
			char ch = e.getKeyChar();
			int digit = Character.digit(ch, radix);
			if (digit >= 0) {
				int mods = e.getModifiersEx();
				boolean match = mods == modsEx
						|| (pending.length() > 0 && mods == 0)
						|| (radix > 10 && modsEx == 0 && mods == InputEvent.SHIFT_DOWN_MASK
								&& Character.isLetter(ch));
				if (match) {
					if (pending.length() < 16) {
						pending.append(radix > 10 ? Character.toUpperCase(ch) : ch);
					}
					event.consume();
				}
			}
		} else if (event.getType() == KeyConfigurationEvent.KEY_PRESSED && pending.length() > 0) {
			KeyEvent e = event.getKeyEvent();
			if (Shortcuts.matchesIgnoring("cancel", e, "invertTool", "traceWire")
					|| e.getKeyCode() == KeyEvent.VK_ESCAPE) {
				pending.setLength(0);
				event.consume();
				return null;
			}
			if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE) {
				pending.deleteCharAt(pending.length() - 1);
				event.consume();
				return null;
			}
			if (Shortcuts.matchesIgnoring("confirm", e, "invertTool", "traceWire")
					|| e.getKeyCode() == KeyEvent.VK_ENTER) {
				event.consume();
				Integer val = parsePending(event.getAttributeSet());
				if (val == null) {
					return null;
				}
				pending.setLength(0);
				return new KeyConfigurationResult(event, attr, createValue(val.intValue()));
			}
		}
		return null;
	}
}
