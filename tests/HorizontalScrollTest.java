import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.gui.generic.BasicZoomModel;
import com.cburch.logisim.prefs.AppPreferences;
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
				CanvasPane pane = new CanvasPane(canvas);
				test(pane);
				testPan(canvas, pane);
				testPointerZoom(canvas, pane);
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

	private static void testPan(Canvas canvas, CanvasPane pane) {
		pane.getViewport().setViewPosition(new Point(200, 150));
		pan(canvas, MouseEvent.MOUSE_PRESSED, 270, 160, 2);
		pan(canvas, MouseEvent.MOUSE_DRAGGED, 210, 125, 0);
		pan(canvas, MouseEvent.MOUSE_DRAGGED, 195, 205, 0);
		pan(canvas, MouseEvent.MOUSE_RELEASED, 195, 205, 2);
		check(pane.getViewport().getViewPosition().equals(new Point(275, 105)), "middle drag");
		check(canvas.getProject().getLastAction() == null, "pan leaves history alone");
		pan(canvas, MouseEvent.MOUSE_PRESSED, 20, 20, 2);
		pan(canvas, MouseEvent.MOUSE_DRAGGED, 520, 320, 0);
		pan(canvas, MouseEvent.MOUSE_RELEASED, 520, 320, 2);
		check(pane.getViewport().getViewPosition().equals(new Point()), "pan stops at origin");
	}

	private static void pan(Canvas canvas, int type, int x, int y, int button) {
		MouseEvent e = new MouseEvent(canvas, type, System.currentTimeMillis(),
				type == MouseEvent.MOUSE_RELEASED ? 0 : MouseEvent.BUTTON2_DOWN_MASK,
				0, 0, x, y, 1, false, button);
		canvas.dispatchEvent(e);
		check(e.isConsumed(), "pan captured before active tool");
	}

	private static void testPointerZoom(Canvas canvas, CanvasPane pane) {
		BasicZoomModel zoom = new BasicZoomModel(AppPreferences.LAYOUT_SHOW_GRID,
				AppPreferences.LAYOUT_ZOOM, new double[] {20, 100, 400});
		zoom.setZoomFactor(1);
		pane.setZoomModel(zoom);
		CircuitMutation add = new CircuitMutation(canvas.getCircuit());
		add.add(Wire.create(Location.create(1000, 900), Location.create(1300, 900)));
		add.execute();
		canvas.recomputeSize();
		pane.doLayout();
		pane.getViewport().doLayout();
		pane.getViewport().setViewPosition(new Point(200, 300));
		Point cursor = SwingUtilities.convertPoint(pane, 40, 40, pane.getViewport());
		int ctrl = KeyEvent.CTRL_DOWN_MASK;
		for (int i = 0; i < 100; i++) wheel(pane, ctrl, -0.01);
		check(Math.abs(zoom.getZoomFactor() - 1.15) < 0.00001, "high-resolution zoom");
		Point view = pane.getViewport().getViewPosition();
		check(Math.abs((view.x + cursor.x) / 1.15 - 200 - cursor.x) < 0.5
				&& Math.abs((view.y + cursor.y) / 1.15 - 300 - cursor.y) < 0.5, "pointer anchor");
		wheel(pane, ctrl, 1);
		check(pane.getViewport().getViewPosition().equals(new Point(200, 300)), "zoom round trip");
		wheel(pane, ctrl, -100);
		check(zoom.getZoomFactor() == 4.0, "zoom maximum");
		wheel(pane, ctrl, 100);
		check(zoom.getZoomFactor() == 0.2, "zoom minimum");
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
