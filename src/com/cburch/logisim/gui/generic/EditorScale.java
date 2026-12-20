package com.cburch.logisim.gui.generic;

import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JTree;

import com.cburch.draw.toolbar.Toolbar;

/** Sizes in Swing's logical pixels, after any platform HiDPI scaling. */
public final class EditorScale {
	private EditorScale() { }

	public static double forScreen(Rectangle bounds) {
		double scale = Math.min(bounds.width / 1920.0, bounds.height / 1080.0);
		return Math.max(1, Math.min(2, Math.round(scale * 4) / 4.0));
	}

	public static void font(JComponent component, double scale) {
		Font base = (Font) component.getClientProperty("ranisim.baseFont");
		if (base == null) {
			base = component.getFont();
			if (base == null) return;
			component.putClientProperty("ranisim.baseFont", base);
		}
		component.setFont(base.deriveFont((float) (base.getSize2D() * scale)));
	}

	public static void apply(JComponent component, double scale) {
		if (component instanceof Toolbar) {
			((Toolbar) component).setEditorScale(scale);
		} else if (component instanceof AttrTable) {
			((AttrTable) component).setEditorScale(scale);
		} else if (component instanceof ZoomControl) {
			((ZoomControl) component).setEditorScale(scale);
		} else if (component instanceof JTree) {
			JTree tree = (JTree) component;
			tree.putClientProperty("ranisim.treeScale", scale);
			font(tree, scale);
			tree.setRowHeight(scale == 1 ? 0 : (int) Math.ceil(21 * scale));
		} else {
			if (component instanceof JMenuItem) font(component, scale);
			Component[] children = component instanceof JMenu
					? ((JMenu) component).getMenuComponents() : component.getComponents();
			for (Component child : children) {
				if (child instanceof JComponent) apply((JComponent) child, scale);
			}
		}
	}

	public static void treeLabel(JTree tree, JLabel label) {
		Double scale = (Double) tree.getClientProperty("ranisim.treeScale");
		if (scale == null) return;
		label.setFont(tree.getFont());
		label.setIconTextGap((int) Math.round(4 * scale));
		label.setIcon(icon(label.getIcon(), scale));
	}

	public static Icon icon(Icon icon, double scale) {
		if (scale == 1 || icon == null) return icon;
		return new Icon() {
			public int getIconWidth() { return (int) Math.ceil(icon.getIconWidth() * scale); }
			public int getIconHeight() { return (int) Math.ceil(icon.getIconHeight() * scale); }
			public void paintIcon(Component c, Graphics g, int x, int y) {
				Graphics2D copy = (Graphics2D) g.create();
				copy.translate(x, y);
				copy.scale(scale, scale);
				copy.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				icon.paintIcon(c, copy, 0, 0);
				copy.dispose();
			}
		};
	}
}
