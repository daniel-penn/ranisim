import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import javax.xml.transform.TransformerException;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitMutation;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Location;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.file.LogisimFile;
import com.cburch.logisim.gui.main.Canvas;
import com.cburch.logisim.gui.main.ExportImage;
import com.cburch.logisim.gui.main.Frame;
import com.cburch.logisim.gui.main.Selection;
import com.cburch.logisim.gui.main.SelectionActions;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.proj.ProjectActions;
import com.cburch.logisim.std.Builtin;
import com.cburch.logisim.std.base.Text;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.tools.AddTool;
import com.cburch.logisim.tools.Library;
import com.cburch.logisim.tools.Tool;

public class SaveSafetyTest {
	public static void main(String[] args) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				new SaveSafetyTest().run();
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}

	private void run() throws Exception {
		Path tmp = Files.createTempDirectory("ranisim-save-test-");
		try {
			testStagedSaveAndXmlFailure(tmp);
			testSaveAsExtensionAndCase(tmp);
			testSavePreservesToolSelectionAndFloating(tmp);
			testQuitNoPartialCloses(tmp);
			testExportImageChecks(tmp);
		} finally {
			deleteRecursively(tmp);
		}
	}

	private void testStagedSaveAndXmlFailure(Path tmp) throws Exception {
		Loader loader = new Loader(null);
		LogisimFile file = LogisimFile.createNew(loader);
		Builtin builtin = loader.getBuiltin();
		Library base = builtin.getLibrary("Base");
		file.addLibrary(base);
		file.addLibrary(builtin.getLibrary("Wiring"));
		Project proj = new Project(file);
		try {
			File target = tmp.resolve("circuit.circ").toFile();
			check(loader.save(file, target), "initial save succeeded: " + loader.getLastSaveError());
			byte[] originalBytes = Files.readAllBytes(target.toPath());
			check(listFiles(tmp).size() == 1, "no leftover temp files after save");

			// R084: formatError surfaces non-null cause instead of ": null".
			String formatted = LogisimFile.formatError("XML error",
					new TransformerException((String) null, new RuntimeException("bad node value")));
			check(formatted.contains("bad node value") && !formatted.contains(": null"),
					"meaningful error message: " + formatted);

			// Modify project so it is dirty, then add an unresolvable toolbar tool to trigger real XML failure.
			CircuitMutation mut = new CircuitMutation(proj.getCurrentCircuit());
			mut.add(Pin.FACTORY.createComponent(Location.create(100, 100), Pin.FACTORY.createAttributeSet()));
			proj.doAction(mut.toAction(() -> "Add Pin"));
			check(proj.isFileDirty(), "project is dirty");

			file.getOptions().getToolbarData().addTool(builtin.getLibrary("Gates").getTool("AND Gate")); // Gates lib not loaded -> XmlWriter fails
			boolean threwWrite = false;
			try {
				file.write(new ByteArrayOutputStream(), loader);
			} catch (IOException expected) {
				threwWrite = true;
			}
			check(threwWrite, "LogisimFile.write propagated XML failure");

			boolean saved = ProjectActions.doSave(proj, target);
			check(!saved, "failed save returns false");
			check(proj.isFileDirty(), "dirty flag preserved on save failure");
			check(Arrays.equals(originalBytes, Files.readAllBytes(target.toPath())),
					"original file preserved byte-for-byte on failure");
			check(listFiles(tmp).size() == 1, "temp file cleaned up on failure");
			check(loader.getLastSaveError() != null && !loader.getLastSaveError().trim().isEmpty(),
					"lastSaveError recorded");
		} finally {
			proj.getSimulator().shutDown();
		}
	}

	private void testSaveAsExtensionAndCase(Path tmp) {
		// R086: case-insensitive .CIRC without prompting.
		File upper = tmp.resolve("Adder.CIRC").toFile();
		File resolved = ProjectActions.resolveSaveAsFile(upper, ext -> {
			throw new AssertionError("should not prompt for .CIRC");
		});
		check(resolved.equals(upper), "case-insensitive .CIRC accepted");
		check(Loader.hasLogisimExtension("foo.Circ"), "Loader.hasLogisimExtension case-insensitive");

		// Missing extension appends .circ automatically.
		File noExt = tmp.resolve("adder").toFile();
		check(ProjectActions.resolveSaveAsFile(noExt, ext -> ProjectActions.ExtensionChoice.CANCEL)
				.equals(tmp.resolve("adder.circ").toFile()), "missing extension appends .circ");

		// R085: Closing/canceling extension prompt cancels save; explicit KEEP keeps typed extension.
		File txt = tmp.resolve("notes.txt").toFile();
		check(ProjectActions.resolveSaveAsFile(txt, ext -> ProjectActions.ExtensionChoice.CANCEL) == null,
				"Cancel extension prompt cancels save");
		check(ProjectActions.resolveSaveAsFile(txt, ext -> null) == null,
				"null extension choice cancels save");
		check(ProjectActions.resolveSaveAsFile(txt, ext -> ProjectActions.ExtensionChoice.KEEP).equals(txt),
				"explicit KEEP keeps .txt");
		check(ProjectActions.resolveSaveAsFile(txt, ext -> ProjectActions.ExtensionChoice.REPLACE)
				.equals(tmp.resolve("notes.circ").toFile()), "REPLACE uses .circ");
		check(ProjectActions.resolveSaveAsFile(txt, ext -> ProjectActions.ExtensionChoice.APPEND)
				.equals(tmp.resolve("notes.txt.circ").toFile()), "APPEND adds .circ");
	}

	private void testSavePreservesToolSelectionAndFloating(Path tmp) throws Exception {
		Loader loader = new Loader(null);
		LogisimFile file = LogisimFile.createNew(loader);
		Builtin builtin = loader.getBuiltin();
		Library base = builtin.getLibrary("Base");
		file.addLibrary(base);
		file.addLibrary(builtin.getLibrary("Wiring"));
		Project proj = new Project(file);
		Graphics fallbackG = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB).getGraphics();
		Canvas canvas = new Canvas(proj) {
			@Override
			public Graphics getGraphics() {
				Graphics g = super.getGraphics();
				return g != null ? g : fallbackG;
			}
		};
		// Need a real frame? Headless ProjectActions.doSave checks frame != null for TextTool commit,
		// and preserves proj.getTool() + canvas selection directly.
		try {
			Tool select = base.getTool("Select Tool");
			Tool addPin = new AddTool(Pin.FACTORY);
			proj.setTool(addPin);
			Component pin = Pin.FACTORY.createComponent(Location.create(80, 80), Pin.FACTORY.createAttributeSet());
			CircuitMutation mut = new CircuitMutation(proj.getCurrentCircuit());
			mut.add(pin);
			proj.doAction(mut.toAction(() -> "Add Pin"));

			Selection sel = canvas.getSelection();
			sel.add(pin);
			SelectionActions.copyToClipboard(sel);
			SelectionActions.startPastePreview(proj, canvas);
			check(!sel.getFloatingComponents().isEmpty() && proj.getCurrentCircuit().getNonWires().size() == 1,
					"floating paste present before save");

			File out = tmp.resolve("preserve.circ").toFile();
			check(ProjectActions.doSave(proj, out), "save succeeded");
			check(proj.getTool() == addPin, "active tool preserved across Save");
			check(!sel.getFloatingComponents().isEmpty(), "floating paste still floating after Save");
			check(proj.getCurrentCircuit().getNonWires().size() == 1,
					"floating paste was NOT silently committed on Save");

			// Reload saved file and verify floating component wasn't serialized.
			LogisimFile reloaded = new Loader(null).openLogisimFile(out);
			check(reloaded.getMainCircuit().getNonWires().size() == 1,
					"saved .circ contains only committed components");

			// Verify Tool.commitPendingEdit commits open TextTool caret.
			Tool text = base.getTool("Text Tool");
			Component lbl = Text.FACTORY.createComponent(Location.create(160, 160), Text.FACTORY.createAttributeSet());
			lbl.getAttributeSet().setValue(Text.ATTR_TEXT, "old");
			CircuitMutation mut2 = new CircuitMutation(proj.getCurrentCircuit());
			mut2.add(lbl);
			proj.doAction(mut2.toAction(() -> "Add Text"));
			text.select(canvas);
			text.mousePressed(canvas, canvas.getGraphics(), new java.awt.event.MouseEvent(canvas,
					java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
					java.awt.event.MouseEvent.BUTTON1_DOWN_MASK, 160, 160, 1, false,
					java.awt.event.MouseEvent.BUTTON1));
			text.keyTyped(canvas, new java.awt.event.KeyEvent(canvas, java.awt.event.KeyEvent.KEY_TYPED,
					System.currentTimeMillis(), 0, java.awt.event.KeyEvent.VK_UNDEFINED, 'X'));
			text.commitPendingEdit(canvas);
			check(!text.isEditingText() && lbl.getAttributeSet().getValue(Text.ATTR_TEXT).contains("X"),
					"commitPendingEdit committed active TextTool label");
		} finally {
			canvas.closeCanvas();
			proj.getSimulator().shutDown();
		}
	}

	private static LogisimFile projectFile(Project proj) {
		return proj.getLogisimFile();
	}

	private void testQuitNoPartialCloses(Path tmp) {
		List<Project> projects = new ArrayList<>();
		List<Project> closed = new ArrayList<>();
		List<Project> saved = new ArrayList<>();
		try {
			for (int i = 0; i < 3; i++) {
				Project p = new Project(LogisimFile.createNew(new Loader(null)));
				CircuitMutation mut = new CircuitMutation(p.getCurrentCircuit());
				mut.add(Pin.FACTORY.createComponent(Location.create(40, 40), Pin.FACTORY.createAttributeSet()));
				p.doAction(mut.toAction(() -> "Dirty"));
				projects.add(p);
			}

			// Cancel on the 3rd project after Save & Discard on the first two -> 0 saved, 0 closed!
			boolean quitOk = ProjectActions.confirmQuit(projects, p -> {
				int idx = projects.indexOf(p);
				if (idx == 0) return Frame.CloseChoice.SAVE;
				if (idx == 1) return Frame.CloseChoice.DISCARD;
				return Frame.CloseChoice.CANCEL;
			}, p -> {
				saved.add(p);
				return true;
			}, closed::add);
			check(!quitOk && closed.isEmpty() && saved.isEmpty(),
					"canceling Quit on 3rd project closes and saves nothing");

			// Failed save on 2nd project also closes nothing!
			quitOk = ProjectActions.confirmQuit(projects, p -> Frame.CloseChoice.SAVE,
					p -> projects.indexOf(p) == 0, closed::add);
			check(!quitOk && closed.isEmpty(), "failed save during Quit closes nothing");

			// All succeed -> all 3 closed!
			quitOk = ProjectActions.confirmQuit(projects, p -> Frame.CloseChoice.DISCARD,
					p -> true, closed::add);
			check(quitOk && closed.size() == 3, "successful Quit closes all 3 projects");
		} finally {
			for (Project p : projects) p.getSimulator().shutDown();
		}
	}

	private void testExportImageChecks(Path tmp) throws Exception {
		// R123: choosing "adder" resolves to "adder.png" before overwrite check.
		File adderNoExt = tmp.resolve("adder").toFile();
		File adderPng = tmp.resolve("adder.png").toFile();
		Files.write(adderPng.toPath(), new byte[] { 1, 2, 3 });
		File resolved = ExportImage.resolveSingleFile(adderNoExt, new String[] { ".png" });
		check(resolved.equals(adderPng) && resolved.exists(), "single export resolved extension before overwrite");

		// R124: batch export preflight detects collisions and supports REPLACE_ALL, SKIP_EXISTING, CANCEL.
		Project proj = new Project(LogisimFile.createNew(new Loader(null)));
		try {
			Circuit c1 = proj.getCurrentCircuit();
			Circuit c2 = new Circuit("alu");
			proj.getLogisimFile().addCircuit(c2);
			File batchDir = tmp.resolve("export_out").toFile();
			batchDir.mkdir();
			File collide = new File(batchDir, c1.getName() + ".png");
			Files.write(collide.toPath(), new byte[] { 9 });

			Map<Circuit, File> targets = ExportImage.resolveTargets(
					Arrays.asList(c1, c2), batchDir, new String[] { ".png" });
			List<File> collisions = ExportImage.findExistingTargets(targets);
			check(collisions.size() == 1 && collisions.get(0).equals(collide), "batch detected existing collision");

			check(ExportImage.filterTargetsForPolicy(targets, ExportImage.OverwritePolicy.CANCEL) == null,
					"batch cancel returns null");
			Map<Circuit, File> skipped = ExportImage.filterTargetsForPolicy(
					targets, ExportImage.OverwritePolicy.SKIP_EXISTING);
			check(skipped.size() == 1 && skipped.containsKey(c2) && !skipped.containsKey(c1),
					"batch skip existing keeps only non-colliding circuit");
			Map<Circuit, File> replaced = ExportImage.filterTargetsForPolicy(
					targets, ExportImage.OverwritePolicy.REPLACE_ALL);
			check(replaced.size() == 2, "batch replace all keeps both targets");
		} finally {
			proj.getSimulator().shutDown();
		}
	}

	private static List<Path> listFiles(Path dir) throws IOException {
		List<Path> ret = new ArrayList<>();
		try (java.util.stream.Stream<Path> s = Files.list(dir)) {
			s.forEach(ret::add);
		}
		return ret;
	}

	private static void deleteRecursively(Path root) throws IOException {
		if (!Files.exists(root)) return;
		try (java.util.stream.Stream<Path> walk = Files.walk(root)) {
			walk.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
				try { Files.deleteIfExists(p); } catch (IOException ignored) { }
			});
		}
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
