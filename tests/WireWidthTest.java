import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.circuit.Wire;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.BitWidth;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.instance.StdAttr;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.std.wiring.Tunnel;

public class WireWidthTest {
	public static void main(String[] args) {
		Circuit circuit = new Circuit("wire-width");
		Location left = Location.create(50, 50);
		Location right = Location.create(100, 50);
		Wire wire = Wire.create(left, right);
		Component source = pin(left, 8);
		Component sink = pin(right, 4);
		CircuitMutation mutation = new CircuitMutation(circuit);
		mutation.add(wire);
		mutation.execute();
		checkWidth(circuit, wire, 0);

		mutation = new CircuitMutation(circuit);
		mutation.add(source);
		mutation.execute();
		checkWidth(circuit, wire, 8);

		mutation = new CircuitMutation(circuit);
		mutation.add(sink);
		mutation.execute();
		checkWidth(circuit, wire, 0);

		mutation = new CircuitMutation(circuit);
		mutation.set(sink, StdAttr.WIDTH, BitWidth.create(8));
		mutation.execute();
		checkWidth(circuit, wire, 8);

		AttributeSet tunnelAttrs = Tunnel.FACTORY.createAttributeSet();
		tunnelAttrs.setValue(StdAttr.WIDTH, BitWidth.ONE);
		Component tunnel = Tunnel.FACTORY.createComponent(right, tunnelAttrs);
		mutation = new CircuitMutation(circuit);
		mutation.add(tunnel);
		mutation.execute();
		checkWidth(circuit, wire, 0);

		mutation = new CircuitMutation(circuit);
		mutation.remove(wire);
		mutation.execute();
		checkWidth(circuit, wire, 0);
	}

	private static Component pin(Location location, int width) {
		AttributeSet attrs = Pin.FACTORY.createAttributeSet();
		attrs.setValue(Pin.ATTR_TYPE, Boolean.TRUE);
		attrs.setValue(StdAttr.WIDTH, BitWidth.create(width));
		return Pin.FACTORY.createComponent(location, attrs);
	}

	private static void checkWidth(Circuit circuit, Wire wire, int expected) {
		int width = circuit.getWireWidth(wire).getWidth();
		if (width != expected) {
			throw new AssertionError("Expected width " + expected + ", got " + width);
		}
	}
}
