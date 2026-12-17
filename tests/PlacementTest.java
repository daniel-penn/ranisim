import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import static java.awt.event.KeyEvent.*;

import javax.swing.SwingUtilities;

import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Direction;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.instance.StdAttr;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.tools.AddTool;

public class PlacementTest {
	private final Project project = new Project(LogisimFile.createNew(new Loader(null)));
	private final Canvas canvas = new Canvas(project);
	private final AddTool tool = new AddTool(Pin.FACTORY);

	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> new PlacementTest().run());
	}

	private void run() {
		try {
			tool.select(canvas);
			tool.mouseMoved(canvas, null, mouse(MouseEvent.MOUSE_MOVED, 100, 100));
			Direction initial = tool.getAttributeSet().getValue(StdAttr.FACING);
			key(VK_LEFT, 0);
			key(VK_UP, SHIFT_DOWN_MASK);
			tool.mouseMoved(canvas, null, mouse(MouseEvent.MOUSE_MOVED, 330, 330));
			check(tool.getAttributeSet().getValue(StdAttr.FACING) == initial, "arrow changed facing");
			key(VK_R, 0);
			check(canvas.getCircuit().getNonWires().isEmpty(), "preview committed early");
			key(VK_ENTER, 0);
			Component part = canvas.getCircuit().getNonWires().iterator().next();
			check(part.getLocation().equals(Location.create(90, 90)), "placement followed pointer");
			check(part.getAttributeSet().getValue(StdAttr.FACING) == initial.getRight(), "rotation");

			tool.mousePressed(canvas, null, mouse(MouseEvent.MOUSE_PRESSED, 220, 180));
			key(VK_RIGHT, BUTTON1_DOWN_MASK);
			tool.mouseDragged(canvas, null, mouse(MouseEvent.MOUSE_DRAGGED, 400, 330));
			tool.mouseReleased(canvas, null, mouse(MouseEvent.MOUSE_RELEASED, 400, 330));
			check(canvas.getCircuit().getNonWires().size() == 1, "old mouse release placed preview");
			tool.mousePressed(canvas, null, mouse(MouseEvent.MOUSE_PRESSED, 420, 300));
			tool.mouseReleased(canvas, null, mouse(MouseEvent.MOUSE_RELEASED, 420, 300));
			check(!canvas.getCircuit().getNonWires(Location.create(230,180)).isEmpty(), "confirm by click");
			project.undoAction();
			check(canvas.getCircuit().getNonWires().size() == 1, "undo placement");
		} finally {
			canvas.closeCanvas();
			project.getSimulator().shutDown();
		}
	}

	private MouseEvent mouse(int id, int x, int y) {
		return new MouseEvent(canvas, id, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1);
	}

	private void key(int code, int modifiers) {
		KeyEvent e = new KeyEvent(canvas, KEY_PRESSED, System.currentTimeMillis(), modifiers, code, CHAR_UNDEFINED);
		tool.keyPressed(canvas, e);
		check(e.isConsumed(), "key " + code);
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
