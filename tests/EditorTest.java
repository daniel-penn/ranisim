import java.awt.event.KeyEvent;
import javax.swing.SwingUtilities;

import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Attribute;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.Attributes;
import com.cburch.logisim.data.BitWidth;
import com.cburch.logisim.data.Direction;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.data.NumericComboBox;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.instance.StdAttr;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.base.Base;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.tools.Tool;

public class EditorTest {
	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			testNumbers();
			Project project = new Project(LogisimFile.createNew(new Loader(null)));
			Canvas canvas = new Canvas(project);
			try {
				testSelection(canvas);
			} finally {
				canvas.closeCanvas();
				project.getSimulator().shutDown();
			}
		});
	}

	private static void testNumbers() {
		Attribute<Integer> inputs = Attributes.forIntegerRange("inputs", 2, 32);
		NumericComboBox<?> box = (NumericComboBox<?>) inputs.getCellEditor(null, 5);
		for (int n : new int[] { 2, 20, 32, 1, 33 }) {
			box.getEditor().setItem(Integer.toString(n));
			Integer expected = n >= 2 && n <= 32 ? Integer.valueOf(n) : null;
			if (!java.util.Objects.equals(box.exactValue(), expected)) throw new AssertionError("Inputs " + n);
		}
		box = (NumericComboBox<?>) Attributes.forBitWidth("width", 1, 5).getCellEditor(null, BitWidth.ONE);
		box.getEditor().setItem("2");
		if (!BitWidth.create(2).equals(box.exactValue())) throw new AssertionError("Width type");
		box.getEditor().setItem("8");
		if (box.exactValue() != null) throw new AssertionError("Width limit");
	}

	private static void testSelection(Canvas canvas) {
		Project project = canvas.getProject();
		Location left = Location.create(100, 100);
		Wire wire = Wire.create(left, Location.create(200, 100));
		AttributeSet attrs = Pin.FACTORY.createAttributeSet();
		attrs.setValue(StdAttr.WIDTH, BitWidth.create(8));
		Component pin = Pin.FACTORY.createComponent(left, attrs);
		CircuitMutation mutation = new CircuitMutation(canvas.getCircuit());
		mutation.add(pin);
		mutation.add(wire);
		mutation.execute();
		canvas.getSelection().add(wire);
		AttributeSet props = canvas.getSelection().getAttributeSet();
		Attribute<?> width = props.getAttribute("wireBitWidth");
		if (width == null || !props.isReadOnly(width) || props.isToSave(width)
				|| !BitWidth.create(8).equals(props.getValue(width))) throw new AssertionError("Wire width");
		mutation = new CircuitMutation(canvas.getCircuit());
		mutation.set(pin, StdAttr.WIDTH, BitWidth.ONE);
		mutation.execute();
		if (!BitWidth.ONE.equals(props.getValue(width))) throw new AssertionError("Stale width");

		canvas.getSelection().add(pin);
		Tool edit = new Base().getTool("Edit Tool");
		Direction initial = attrs.getValue(StdAttr.FACING);
		rotate(canvas, edit, KeyEvent.CTRL_DOWN_MASK);
		checkFacing(attrs, initial);
		rotate(canvas, edit, 0);
		checkFacing(attrs, initial.getRight());
		project.undoAction();
		checkFacing(attrs, initial);
		rotate(canvas, edit, KeyEvent.SHIFT_DOWN_MASK);
		checkFacing(attrs, initial.getLeft());
	}

	private static void rotate(Canvas canvas, Tool tool, int modifiers) {
		tool.keyPressed(canvas, new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
				System.currentTimeMillis(), modifiers, KeyEvent.VK_R, 'r'));
	}

	private static void checkFacing(AttributeSet attrs, Direction expected) {
		if (attrs.getValue(StdAttr.FACING) != expected) throw new AssertionError("Expected " + expected);
	}
}
