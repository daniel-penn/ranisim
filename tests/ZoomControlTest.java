import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.cburch.logisim.gui.generic.BasicZoomModel;
import com.cburch.logisim.gui.generic.ZoomControl;
import com.cburch.logisim.gui.generic.ZoomModel;
import com.cburch.logisim.prefs.AppPreferences;

public class ZoomControlTest {
	private static final int SHORTCUT = InputEvent.CTRL_DOWN_MASK;

	public static void main(String[] args) throws Exception {
		System.setProperty("java.awt.headless", "true");
		SwingUtilities.invokeAndWait(ZoomControlTest::testZoom);
	}

	private static void testZoom() {
		ZoomModel layout = new BasicZoomModel(AppPreferences.LAYOUT_SHOW_GRID,
				AppPreferences.LAYOUT_ZOOM, new double[] { 75, 100, 133, 150, 200 });
		ZoomModel appearance = new BasicZoomModel(AppPreferences.APPEARANCE_SHOW_GRID,
				AppPreferences.APPEARANCE_ZOOM, new double[] { 100, 150, 200, 300 });
		layout.setZoomFactor(1.0);
		appearance.setZoomFactor(1.0);
		ZoomControl control = new ZoomControl(null);
		press(control, KeyEvent.VK_EQUALS, SHORTCUT, false);

		control.setZoomModel(layout);
		press(control, KeyEvent.VK_EQUALS, SHORTCUT, true);
		verifyZoom(layout, 1.33);
		press(control, KeyEvent.VK_EQUALS, SHORTCUT | InputEvent.SHIFT_DOWN_MASK, true);
		verifyZoom(layout, 1.5);
		press(control, KeyEvent.VK_PLUS, SHORTCUT, true);
		verifyZoom(layout, 2.0);
		press(control, KeyEvent.VK_ADD, SHORTCUT, true);
		verifyZoom(layout, 2.0);
		press(control, KeyEvent.VK_MINUS, SHORTCUT, true);
		verifyZoom(layout, 1.5);
		press(control, KeyEvent.VK_SUBTRACT, SHORTCUT, true);
		verifyZoom(layout, 1.33);

		control.setZoomModel(appearance);
		press(control, KeyEvent.VK_ADD, SHORTCUT, true);
		verifyZoom(appearance, 1.5);
		verifyZoom(layout, 1.33);
		press(control, KeyEvent.VK_SUBTRACT, SHORTCUT, true);
		press(control, KeyEvent.VK_SUBTRACT, SHORTCUT, true);
		verifyZoom(appearance, 1.0);

		press(control, KeyEvent.VK_ADD, SHORTCUT, true);
		press(control, KeyEvent.VK_0, SHORTCUT | InputEvent.SHIFT_DOWN_MASK, true);
		verifyZoom(appearance, 1.0);
		boolean grid = appearance.getShowGrid();
		press(control, KeyEvent.VK_G, SHORTCUT, true);
		if (appearance.getShowGrid() == grid) throw new AssertionError("toggle grid");
		verifyZoom(layout, 1.33);

		JSpinner spinner = (JSpinner) control.getComponent(0);
		for (String invalid : new String[] { "0%", "-50%", "NaN", "Infinity", "invalid" }) {
			spinner.setValue(invalid);
			verifyZoom(appearance, 1.0);
		}
		spinner.setValue("175%");
		press(control, KeyEvent.VK_PLUS, SHORTCUT | InputEvent.SHIFT_DOWN_MASK, true);
		verifyZoom(appearance, 2.0);

		control.setEnabled(false);
		press(control, KeyEvent.VK_MINUS, SHORTCUT, false);
		verifyZoom(appearance, 2.0);
		control.setEnabled(true);
		control.setZoomModel(null);
		press(control, KeyEvent.VK_MINUS, SHORTCUT, false);
		verifyZoom(appearance, 2.0);
	}

	private static void press(ZoomControl control, int keyCode, int modifiers, boolean enabled) {
		KeyStroke stroke = KeyStroke.getKeyStroke(keyCode, modifiers);
		Object binding = control.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(stroke);
		Action action = control.getActionMap().get(binding);
		if (action == null || action.isEnabled() != enabled) {
			throw new AssertionError("Unexpected binding state for " + stroke);
		}
		action.actionPerformed(new ActionEvent(control, ActionEvent.ACTION_PERFORMED, binding.toString()));
	}

	private static void verifyZoom(ZoomModel model, double expected) {
		if (model.getZoomFactor() != expected) {
			throw new AssertionError("Expected zoom " + expected + ", got " + model.getZoomFactor());
		}
	}
}
