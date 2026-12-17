import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseWheelEvent;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.generic.CanvasPane;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.proj.Project;

public class HorizontalScrollTest {
	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			Project project = new Project(LogisimFile.createNew(new Loader(null)));
			Canvas canvas = new Canvas(project);
			try {
				test(new CanvasPane(canvas));
			} finally {
				canvas.closeCanvas();
				project.getSimulator().shutDown();
			}
		});
	}

	private static void test(CanvasPane pane) {
		pane.setSize(300, 200);
		pane.getViewport().getView().setPreferredSize(new Dimension(1200, 800));
		pane.doLayout();
		pane.getViewport().doLayout();
		JScrollBar x = pane.getHorizontalScrollBar();
		JScrollBar y = pane.getVerticalScrollBar();
		int shift = KeyEvent.SHIFT_DOWN_MASK;
		wheel(pane, shift, 1);
		check(x.getValue() == 30 && y.getValue() == 0, "one horizontal tick");
		wheel(pane, shift, -0.5);
		check(x.getValue() == 15, "fractional tick");
		for (int i = 0; i < 10; i++) wheel(pane, shift, 0.01);
		check(x.getValue() == 18, "subpixel accumulation");
		key(pane, KeyEvent.VK_RIGHT, 0);
		check(x.getValue() == 28, "right");
		key(pane, KeyEvent.VK_LEFT, shift);
		check(x.getValue() == 18, "shift left");
		wheel(pane, 0, 1);
		check(x.getValue() == 18 && y.getValue() > 0, "vertical scrolling");
		int vertical = y.getValue();
		wheel(pane, shift, -1000);
		check(x.getValue() == 0 && y.getValue() == vertical, "left edge");
		wheel(pane, shift, 1000);
		check(x.getValue() == x.getMaximum() - x.getVisibleAmount(), "right edge");
	}

	private static void key(CanvasPane pane, int key, int modifiers) {
		Object binding = pane.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.get(KeyStroke.getKeyStroke(key, modifiers));
		pane.getActionMap().get(binding).actionPerformed(new ActionEvent(pane, 0, "scroll"));
	}

	private static void wheel(CanvasPane pane, int modifiers, double rotation) {
		pane.dispatchEvent(new MouseWheelEvent(pane, MouseWheelEvent.MOUSE_WHEEL,
				System.currentTimeMillis(), modifiers, 40, 40, 40, 40, 0, false,
				MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, (int) rotation, rotation));
	}

	private static void check(boolean success, String message) {
		if (!success) throw new AssertionError(message);
	}
}
