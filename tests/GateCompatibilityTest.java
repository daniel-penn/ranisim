package com.cburch.logisim.std.gates;

import java.io.File;
import java.io.InputStream;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.AttributeSet;
import com.cburch.logisim.data.BitWidth;
import com.cburch.logisim.data.Direction;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.instance.StdAttr;
import com.cburch.logisim.tools.AddTool;
import com.cburch.logisim.tools.Tool;

/** The "read" mode can also run against the original Logisim 2.7.1 JAR. */
public class GateCompatibilityTest {
	public static void main(String[] args) throws Exception {
		File destination = new File(args[0]);
		if (args.length == 1) {
			checkPolarity();
			writeProject(destination);
		}
		LogisimFile file = new Loader(null).openLogisimFile(destination);
		checkTools(file);
		int count = 0;
		for (Component gate : file.getMainCircuit().getNonWires()) {
			int expected = gate.getLocation().getX() == 100 ? 5 : 2;
			checkInputs(gate.getAttributeSet(), expected);
			if (gate.getEnds().size() != expected + 1) throw new AssertionError("Port count");
			count++;
		}
		if (count != 2) throw new AssertionError("Gate count");
	}

	private static void checkPolarity() {
		GateAttributes attrs = new GateAttributes(false);
		attrs.setValue(GateAttributes.ATTR_INPUTS, 32);
		NegateAttribute first = new NegateAttribute(0, Direction.NORTH);
		NegateAttribute last = new NegateAttribute(31, Direction.SOUTH);
		attrs.setValue(first, true);
		attrs.setValue(last, true);
		attrs.setValue(StdAttr.WIDTH, BitWidth.create(8));
		if (!attrs.getValue(first) || !attrs.getValue(last)) throw new AssertionError("Lost inversion");
		try {
			GateAttributes.ATTR_INPUTS.parse("4294967298");
			throw new AssertionError("Accepted overflow");
		} catch (NumberFormatException expected) { }
	}

	private static void checkInputs(AttributeSet attrs, int expected) {
		int actual = attrs.getValue(GateAttributes.ATTR_INPUTS);
		if (actual != expected) throw new AssertionError("Expected " + expected + " inputs, got " + actual);
	}

	private static void checkTools(LogisimFile file) {
		for (String name : new String[] { "AND Gate", "OR Gate", "NAND Gate", "NOR Gate",
				"XOR Gate", "XNOR Gate", "Odd Parity", "Even Parity" }) {
			checkInputs(file.getLibrary("Gates").getTool(name).getAttributeSet(), 2);
		}
		int count = 0;
		for (Tool tool : file.getOptions().getToolbarData().getContents()) {
			if (tool != null && ("AND Gate".equals(tool.getName()) || "OR Gate".equals(tool.getName()))) {
				checkInputs(tool.getAttributeSet(), 2);
				count++;
			}
		}
		if (count != 2) throw new AssertionError("Toolbar gates");
	}

	private static void writeProject(File destination) throws Exception {
		if (destination.exists()) throw new IllegalArgumentException("Use a new test file");
		Loader loader = new Loader(null);
		LogisimFile file;
		try (InputStream in = GateCompatibilityTest.class.getResourceAsStream("/resources/logisim/default.templ")) {
			file = loader.openLogisimFile(in);
		}
		checkTools(file);
		AddTool tool = (AddTool) file.getLibrary("Gates").getTool("AND Gate");
		AttributeSet legacy = tool.getFactory().createAttributeSet();
		checkInputs(legacy, 5);
		Circuit circuit = file.getMainCircuit();
		CircuitMutation edit = new CircuitMutation(circuit);
		edit.add(tool.getFactory().createComponent(Location.create(100, 100), legacy));
		edit.add(tool.getFactory().createComponent(Location.create(200, 100),
				(AttributeSet) tool.getAttributeSet().clone()));
		edit.execute();
		if (!loader.save(file, destination)) throw new AssertionError("Save failed");
	}
}
