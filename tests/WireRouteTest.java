import java.awt.Graphics;
import java.awt.image.BufferedImage;
import com.cburch.logisim.comp.ComponentDrawContext;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.SwingUtilities;

import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.proj.Action;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.base.Base;
import com.cburch.logisim.tools.Tool;

public class WireRouteTest {
	private final Project project = new Project(LogisimFile.createNew(new Loader(null)));
	private final Canvas canvas = new Canvas(project);
	private final Base base = new Base();
	private final Tool wiring = base.getTool("Wiring Tool");
	private final Tool edit = base.getTool("Edit Tool");
	private Tool tool;
	private int x, y;
	private boolean shift;

	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> new WireRouteTest().run());
	}

	private void run() {
		try {
			// Back around a corner and change direction before releasing.
			start(wiring, 10, 10, true);
			move(70, 10, 70, 50, 110, 50, 110, 90, 110, 50, 90, 50, 90, 80, 150, 80);
			expect();
			release();
			Wire a = wire(10, 10, 70, 10);
			Wire b = wire(70, 10, 70, 50);
			Wire c = wire(70, 50, 90, 50);
			Wire d = wire(90, 50, 90, 80);
			Wire e = wire(90, 80, 150, 80);
			expect(a,b,c,d,e);
			project.undoAction();
			expect();
			project.redoAction();
			expect(a,b,c,d,e);
			project.undoAction();
			expect();

			// Releasing Shift locks the prefix. Only the final elbow follows the cursor.
			start(wiring, 10, 10, true);
			move(70, 10, 70, 50);
			releaseShift();
			move(100, 50, 100, 90, 140, 90);
			expect();
			release();
			expect(a, b, wire(70,50,140,50), wire(140,50,140,90));
			project.undoAction();
			expect();
			start(wiring, 10, 10, true);
			move(70, 10, 70, 50);
			releaseShift();
			move(100, 50, 100, 90, 140, 90);
			key(KeyEvent.VK_SHIFT);
			move(190,90,190,130);
			release();
			expect(a, b, wire(70,50,140,50), wire(140,50,140,90),
					wire(140,90,190,90), wire(190,90,190,130));
			project.undoAction();
			expect();

			CircuitMutation seed = new CircuitMutation(canvas.getCircuit());
			Wire branch = wire(70, 50, 70, 90);
			seed.addAll(Arrays.asList(a,b,c,d,e,branch));
			seed.execute();

			start(edit, 150, 80, true);
			move(90, 80, 90, 60);
			releaseShift();
			move(110, 60, 110, 100, 130, 100);
			expect(a,b,c,d,e,branch);
			release();
			expect(a,b,c,branch,wire(90,50,90,60),wire(90,60,130,60),wire(130,60,130,100));
			project.undoAction();
			expect(a,b,c,d,e,branch);

			// Follow an existing run backwards, partially shorten a segment,
			// then leave it to route a new extension. Preserve the branch.
			start(edit, 150, 80, true);
			move(90, 80, 90, 50, 70, 50, 70, 10, 40, 10, 40, 40, 20, 40);
			expect(a,b,c,d,e,branch);
			if (edit.getHiddenComponents(canvas).size() != 5) throw new AssertionError("Preview");
			release();
			expect(wire(10,10,40,10), wire(40,10,40,40), wire(20,40,40,40), branch);
			project.undoAction();
			expect(a,b,c,d,e,branch);

			start(edit, 150, 80, true);
			move(90, 80, 90, 50, 70, 50, 70, 10, 10, 10);
			release();
			expect(branch);
			project.undoAction();
			expect(a,b,c,d,e,branch);

			Action before = project.getLastAction();
			start(edit, 150, 80, true);
			move(90, 80, 90, 50, 90, 80, 150, 80);
			release();
			start(edit, 150, 80, true);
			move(90, 80, 90, 50);
			key(KeyEvent.VK_ESCAPE);
			move(50, 50);
			release();
			expect(a,b,c,d,e,branch);
			if (before != project.getLastAction()) throw new AssertionError("Cancel or no-op in history");

			start(edit, 150, 80, true);
			move(90, 80, 90, 50, 70, 50);
			key(KeyEvent.VK_BACK_SPACE);
			key(KeyEvent.VK_BACK_SPACE);
			release();
			expect(a,b,c,d,branch);
			project.undoAction();

			// A moving endpoint joins a wire, then passes through it without a junction.
			for (boolean trace : new boolean[] { false, true }) {
				start(wiring, 120, 60, trace);
				move(120, 80);
				expectDot(120, 80, true);
				move(120, 100);
				expectDot(120, 80, false);
				expect(a,b,c,d,e,branch);
				move(120, 80);
				release();
				if (canvas.getCircuit().getWires(Location.create(120, 80)).size() != 3)
					throw new AssertionError("Junction missing after placement");
				project.undoAction();

				// A new horizontal segment passes through an existing endpoint.
				start(wiring, 40, 90, trace);
				move(100, 90);
				expectDot(70, 90, true);
				expectDot(100, 90, false);
				key(KeyEvent.VK_ESCAPE);
				expect(a,b,c,d,e,branch);
			}
			start(wiring, 180, 40, true);
			move(280,40,280,100,220,100,220,40);
			expectDot(220,40,true);
			expectDot(280,40,false);
			key(KeyEvent.VK_ESCAPE);

			// A perpendicular crossing is not a junction or a retraction.
			start(wiring, 120, 60, true);
			move(120, 100, 150, 100);
			release();
			expect(a,b,c,d,e,branch,wire(120,60,120,100),wire(120,100,150,100));
			project.undoAction();

			// Engage Shift mid-drag. Its release before mouse-up keeps the path.
			start(wiring, 200, 100, false);
			move(230, 100, 230, 130);
			key(KeyEvent.VK_SHIFT);
			move(260, 130, 260, 150);
			release();
			expect(a,b,c,d,e,branch,wire(200,100,230,100),wire(230,100,230,130),
					wire(230,130,260,130),wire(260,130,260,150));
			project.undoAction();

			// Classic drags still have one elbow and classic shortening still works.
			start(wiring, 200, 100, false);
			move(230, 100, 230, 130, 260, 130);
			release();
			expect(a,b,c,d,e,branch,wire(200,100,260,100),wire(260,100,260,130));
			project.undoAction();
			start(edit, 150, 80, false);
			move(130,80);
			release();
			expect(a,b,c,d,wire(90,80,130,80),branch);
			project.undoAction();

			start(wiring, 300, 100, true);
			for (int i = 1; i <= 100; i++) {
				move(300 + 10*i, 90 + 10*i, 300 + 10*i, 100 + 10*i);
			}
			release();
			if (canvas.getCircuit().getWires().size() != 206) throw new AssertionError("Long route");
			project.undoAction();
			expect(a,b,c,d,e,branch);

			testRightClickCancel(a, b, c, d, e, branch);
		} finally {
			canvas.closeCanvas();
			project.getSimulator().shutDown();
		}
	}

	private void testRightClickCancel(Wire a, Wire b, Wire c, Wire d, Wire e, Wire branch) {
		int b1 = MouseEvent.BUTTON1_DOWN_MASK;
		int b3 = MouseEvent.BUTTON3_DOWN_MASK;
		int sh = MouseEvent.SHIFT_DOWN_MASK;
		Action before = project.getLastAction();

		// 1. EditTool + Shift multi-bend trail canceled by right-click while BUTTON1 is held.
		useCanvasTool(edit);
		dispatch(MouseEvent.MOUSE_PRESSED, 150, 80, b1 | sh, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_DRAGGED, 190, 80, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_DRAGGED, 190, 120, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_PRESSED, 190, 120, b1 | b3 | sh, MouseEvent.BUTTON3);
		dispatch(MouseEvent.MOUSE_RELEASED, 190, 120, b1 | sh, MouseEvent.BUTTON3);
		dispatch(MouseEvent.MOUSE_DRAGGED, 220, 120, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_RELEASED, 220, 120, sh, MouseEvent.BUTTON1);
		expect(a,b,c,d,e,branch);
		if (project.getLastAction() != before) throw new AssertionError("Canceled Edit Shift trail in history");
		dispatch(MouseEvent.MOUSE_PRESSED, 70, 90, b1 | sh, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_DRAGGED, 70, 120, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_DRAGGED, 100, 120, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_RELEASED, 100, 120, sh, MouseEvent.BUTTON1);
		expect(a,b,c,d,e,wire(70,50,70,120),wire(70,120,100,120));
		project.undoAction();
		expect(a,b,c,d,e,branch);

		// 2. EditTool + ordinary wire drag canceled by right-click, releasing BUTTON1 before BUTTON3.
		dispatch(MouseEvent.MOUSE_PRESSED, 150, 80, b1, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_DRAGGED, 190, 80, b1, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_PRESSED, 190, 80, b1 | b3, MouseEvent.BUTTON3);
		dispatch(MouseEvent.MOUSE_RELEASED, 190, 80, b3, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_RELEASED, 190, 80, 0, MouseEvent.BUTTON3);
		expect(a,b,c,d,e,branch);
		if (project.getLastAction() != before) throw new AssertionError("Canceled Edit drag in history");
		dispatch(MouseEvent.MOUSE_PRESSED, 70, 90, b1, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_DRAGGED, 70, 130, b1, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_RELEASED, 70, 130, 0, MouseEvent.BUTTON1);
		expect(a,b,c,d,e,wire(70,50,70,130));
		project.undoAction();
		expect(a,b,c,d,e,branch);

		// 3. WiringTool + Shift wire trail canceled by right-click while BUTTON1 is held.
		useCanvasTool(wiring);
		dispatch(MouseEvent.MOUSE_PRESSED, 200, 40, b1 | sh, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_DRAGGED, 240, 40, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_DRAGGED, 240, 80, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_PRESSED, 240, 80, b1 | b3 | sh, MouseEvent.BUTTON3);
		dispatch(MouseEvent.MOUSE_RELEASED, 240, 80, b1 | sh, MouseEvent.BUTTON3);
		dispatch(MouseEvent.MOUSE_DRAGGED, 260, 80, b1 | sh, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_RELEASED, 260, 80, sh, MouseEvent.BUTTON1);
		expect(a,b,c,d,e,branch);
		if (project.getLastAction() != before) throw new AssertionError("Canceled Wiring Shift trail in history");
		dispatch(MouseEvent.MOUSE_PRESSED, 200, 100, b1, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_DRAGGED, 240, 100, b1, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_RELEASED, 240, 100, 0, MouseEvent.BUTTON1);
		expect(a,b,c,d,e,branch,wire(200,100,240,100));
		project.undoAction();
		expect(a,b,c,d,e,branch);

		// 4. WiringTool click-move-click trail canceled by right-click (default Button3 -> MenuTool).
		dispatch(MouseEvent.MOUSE_PRESSED, 200, 40, b1, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_RELEASED, 200, 40, 0, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_MOVED, 260, 40, 0, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_PRESSED, 260, 40, b3, MouseEvent.BUTTON3);
		dispatch(MouseEvent.MOUSE_RELEASED, 260, 40, 0, MouseEvent.BUTTON3);
		expect(a,b,c,d,e,branch);
		if (project.getLastAction() != before) throw new AssertionError("Canceled click-move-click trail in history");
		dispatch(MouseEvent.MOUSE_PRESSED, 200, 100, b1, MouseEvent.BUTTON1);
		dispatch(MouseEvent.MOUSE_DRAGGED, 240, 100, b1, MouseEvent.NOBUTTON);
		dispatch(MouseEvent.MOUSE_RELEASED, 240, 100, 0, MouseEvent.BUTTON1);
		expect(a,b,c,d,e,branch,wire(200,100,240,100));
		project.undoAction();
		expect(a,b,c,d,e,branch);
	}

	private void useCanvasTool(Tool next) {
		if (tool != null) tool.deselect(canvas);
		tool = next;
		project.setTool(next);
		next.select(canvas);
	}

	private void dispatch(int id, int px, int py, int modifiers, int button) {
		x = px;
		y = py;
		canvas.dispatchEvent(new MouseEvent(canvas, id, System.currentTimeMillis(),
				modifiers, px, py, 1, false, button));
	}

	private void expectDot(int x, int y, boolean expected) {
		BufferedImage img = new BufferedImage(320, 180, BufferedImage.TYPE_INT_ARGB);
		Graphics g = img.getGraphics();
		try {
			tool.draw(canvas, new ComponentDrawContext(canvas, canvas.getCircuit(),
					project.getCircuitState(), g, g));
			// Off the stroke of both the vertical and horizontal legs.
			boolean dot = (img.getRGB(x + 2, y + 2) >>> 24) != 0;
			if (dot != expected) throw new AssertionError("Junction preview at " + x + "," + y);
		} finally {
			g.dispose();
		}
	}

	private void start(Tool next, int x, int y, boolean shift) {
		if (tool != null) tool.deselect(canvas);
		tool = next;
		this.shift = shift;
		tool.select(canvas);
		this.x = x;
		this.y = y;
		tool.mousePressed(canvas, null, mouse(MouseEvent.MOUSE_PRESSED, shift ? MouseEvent.SHIFT_DOWN_MASK : 0));
	}

	private void move(int... coords) {
		for (int i = 0; i < coords.length; i += 2) {
			x = coords[i];
			y = coords[i + 1];
			tool.mouseDragged(canvas, null, mouse(MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON1_DOWN_MASK
					| (shift ? MouseEvent.SHIFT_DOWN_MASK : 0)));
		}
	}

	private void release() {
		tool.mouseReleased(canvas, null, mouse(MouseEvent.MOUSE_RELEASED, 0));
	}

	private MouseEvent mouse(int id, int modifiers) {
		return new MouseEvent(canvas, id, System.currentTimeMillis(), modifiers, x, y, 1, false);
	}

	private void releaseShift() {
		shift = false;
		tool.keyReleased(canvas, new KeyEvent(canvas, KeyEvent.KEY_RELEASED,
				System.currentTimeMillis(), 0, KeyEvent.VK_SHIFT, KeyEvent.CHAR_UNDEFINED));
	}

	private void key(int code) {
		if (code == KeyEvent.VK_SHIFT) shift = true;
		tool.keyPressed(canvas, new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
				System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED));
	}

	private static Wire wire(int x, int y, int u, int v) {
		return Wire.create(Location.create(x,y), Location.create(u,v));
	}

	private void expect(Wire... wires) {
		Set<Wire> expected = new HashSet<>(Arrays.asList(wires));
		if (!canvas.getCircuit().getWires().equals(expected)) {
			throw new AssertionError("Expected " + expected + ", got " + canvas.getCircuit().getWires());
		}
	}
}
