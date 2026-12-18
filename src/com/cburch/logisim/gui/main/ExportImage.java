/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.gui.main;

import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitState;
import com.cburch.logisim.comp.ComponentDrawContext;
import com.cburch.logisim.data.Bounds;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.util.GifEncoder;
import com.cburch.logisim.util.StringGetter;
import com.cburch.logisim.util.StringUtil;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextArea;
import javax.swing.ProgressMonitor;
import javax.swing.SwingConstants;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.filechooser.FileFilter;

public class ExportImage {
	private static final int SLIDER_DIVISIONS = 6;

	private static final int FORMAT_GIF = 0;
	private static final int FORMAT_PNG = 1;
	private static final int FORMAT_JPG = 2;
	
	private static final int BORDER_SIZE = 5;

	public enum OverwritePolicy { REPLACE_ALL, SKIP_EXISTING, CANCEL }

	private ExportImage() { }

	public static File resolveSingleFile(File dest, String[] extensions) {
		if (dest == null || extensions == null || extensions.length == 0) return dest;
		String name = dest.getName().toLowerCase(Locale.ROOT);
		for (String ext : extensions) {
			String suffix = ext.startsWith(".") ? ext.toLowerCase(Locale.ROOT)
					: "." + ext.toLowerCase(Locale.ROOT);
			if (name.endsWith(suffix)) {
				return dest;
			}
		}
		String primary = extensions[0].startsWith(".") ? extensions[0] : "." + extensions[0];
		return new File(dest.getParentFile(), dest.getName() + primary);
	}

	public static Map<Circuit, File> resolveTargets(List<Circuit> circuits, File dest, String[] extensions) {
		Map<Circuit, File> targets = new LinkedHashMap<>();
		if (circuits == null || dest == null) return targets;
		String primary = (extensions != null && extensions.length > 0)
				? (extensions[0].startsWith(".") ? extensions[0] : "." + extensions[0]) : "";
		if (circuits.size() > 1 || dest.isDirectory()) {
			for (Circuit circ : circuits) {
				targets.put(circ, new File(dest, circ.getName() + primary));
			}
		} else if (circuits.size() == 1) {
			targets.put(circuits.get(0), resolveSingleFile(dest, extensions));
		}
		return targets;
	}

	public static List<File> findExistingTargets(Map<Circuit, File> targets) {
		List<File> existing = new ArrayList<>();
		for (File file : targets.values()) {
			if (file != null && file.exists()) {
				existing.add(file);
			}
		}
		return existing;
	}

	public static Map<Circuit, File> filterTargetsForPolicy(Map<Circuit, File> targets, OverwritePolicy policy) {
		if (policy == null || policy == OverwritePolicy.CANCEL) return null;
		if (policy == OverwritePolicy.REPLACE_ALL) {
			return new LinkedHashMap<>(targets);
		}
		Map<Circuit, File> filtered = new LinkedHashMap<>();
		for (Map.Entry<Circuit, File> entry : targets.entrySet()) {
			if (!entry.getValue().exists()) {
				filtered.put(entry.getKey(), entry.getValue());
			}
		}
		return filtered;
	}

	private static OverwritePolicy promptBatchCollisions(Frame frame, List<File> collisions) {
		StringBuilder body = new StringBuilder();
		body.append(Strings.get("exportBatchOverwriteMessage")).append('\n');
		for (File f : collisions) {
			body.append("  ").append(f.getName()).append(" (").append(f.getAbsolutePath()).append(")\n");
		}
		JTextArea area = new JTextArea(Math.min(10, collisions.size() + 2), 52);
		area.setEditable(false);
		area.setText(body.toString());
		area.setCaretPosition(0);
		Object[] opts = {
				Strings.get("exportBatchReplaceAll"),
				Strings.get("exportBatchSkipExisting"),
				Strings.get("exportBatchCancel")
			};
		int choice = JOptionPane.showOptionDialog(frame, new JScrollPane(area),
				Strings.get("confirmOverwriteTitle"),
				JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null,
				opts, opts[2]);
		if (choice == 0) return OverwritePolicy.REPLACE_ALL;
		if (choice == 1) return OverwritePolicy.SKIP_EXISTING;
		return OverwritePolicy.CANCEL;
	}

	static void doExport(Project proj) {
		// First display circuit/parameter selection dialog
		Frame frame = proj.getFrame();
		CircuitJList list = new CircuitJList(proj, true);
		if (list.getModel().getSize() == 0) {
			JOptionPane.showMessageDialog(proj.getFrame(),
					Strings.get("exportEmptyCircuitsMessage"),
					Strings.get("exportEmptyCircuitsTitle"),
					JOptionPane.YES_NO_OPTION);
			return;
		}
		OptionsPanel options = new OptionsPanel(list);
		int action = JOptionPane.showConfirmDialog(frame,
				options, Strings.get("exportImageSelect"),
				JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE);
		if (action != JOptionPane.OK_OPTION) return;
		List<Circuit> circuits = list.getSelectedCircuits();
		double scale = options.getScale();
		boolean printerView = options.getPrinterView();
		if (circuits.isEmpty()) return;
		
		ImageFileFilter filter;
		int fmt = options.getImageFormat();
		switch (options.getImageFormat()) {
		case FORMAT_GIF:
			filter = new ImageFileFilter(fmt, Strings.getter("exportGifFilter"),
				new String[] { "gif" });
			break;
		case FORMAT_PNG:
			filter = new ImageFileFilter(fmt, Strings.getter("exportPngFilter"),
				new String[] { "png" });
			break;
		case FORMAT_JPG:
			filter = new ImageFileFilter(fmt, Strings.getter("exportJpgFilter"),
				new String[] { "jpg", "jpeg", "jpe", "jfi", "jfif", "jfi" });
			break;
		default:
			System.err.println("unexpected format; aborted"); //OK
			return;
		}
		
		// Then display file chooser
		Loader loader = proj.getLogisimFile().getLoader();
		JFileChooser chooser = loader.createChooser();
		if (circuits.size() > 1) {
			chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
			chooser.setDialogTitle(Strings.get("exportImageDirectorySelect"));
		} else {
			chooser.setFileFilter(filter);
			chooser.setDialogTitle(Strings.get("exportImageFileSelect"));
		}
		int returnVal = chooser.showDialog(frame, Strings.get("exportImageButton"));
		if (returnVal != JFileChooser.APPROVE_OPTION) return;

		// Determine whether destination is valid
		File dest = chooser.getSelectedFile();
		chooser.setCurrentDirectory(dest.isDirectory() ? dest : dest.getParentFile());
		boolean batchMode = circuits.size() > 1 || dest.isDirectory();
		if (batchMode && dest.exists() && !dest.isDirectory()) {
			JOptionPane.showMessageDialog(proj.getFrame(),
					Strings.get("exportNewDirectoryErrorMessage"),
					Strings.get("exportNewDirectoryErrorTitle"),
					JOptionPane.ERROR_MESSAGE);
			return;
		}
		Map<Circuit, File> targets = resolveTargets(circuits, dest, filter.extensions);
		if (!batchMode) {
			File target = targets.values().iterator().next();
			if (target.exists()) {
				int confirm = JOptionPane.showConfirmDialog(proj.getFrame(),
					StringUtil.format(Strings.get("confirmOverwriteFileMessage"),
						target.getName(), target.getAbsolutePath()),
					Strings.get("confirmOverwriteTitle"),
					JOptionPane.YES_NO_OPTION);
				if (confirm != JOptionPane.YES_OPTION) return;
			}
		} else {
			List<File> collisions = findExistingTargets(targets);
			if (!collisions.isEmpty()) {
				OverwritePolicy policy = promptBatchCollisions(frame, collisions);
				targets = filterTargetsForPolicy(targets, policy);
				if (targets == null || targets.isEmpty()) return;
			}
			if (!dest.exists() && !dest.mkdirs()) {
				JOptionPane.showMessageDialog(proj.getFrame(),
						Strings.get("exportNewDirectoryErrorMessage"),
						Strings.get("exportNewDirectoryErrorTitle"),
						JOptionPane.ERROR_MESSAGE);
				return;
			}
		}

		// Create the progress monitor
		ProgressMonitor monitor = new ProgressMonitor(frame,
				Strings.get("exportImageProgress"),
				null,
				0, Math.max(1, targets.size()));
		monitor.setMillisToDecideToPopup(100);
		monitor.setMillisToPopup(200);
		monitor.setProgress(0);

		// And start a thread to actually perform the operation
		// (This is run in a thread so that Swing will update the
		// monitor.)
		new ExportThread(frame, frame.getCanvas(), filter,
				targets, scale, printerView, monitor).start();

	}

	private static class OptionsPanel extends JPanel implements ChangeListener {
		JSlider slider;
		JLabel curScale;
		JCheckBox printerView;
		JRadioButton formatPng;
		JRadioButton formatGif;
		JRadioButton formatJpg;
		GridBagLayout gridbag;
		GridBagConstraints gbc;
		Dimension curScaleDim;

		OptionsPanel(JList list) {
			// set up components
			formatPng = new JRadioButton("PNG");
			formatGif = new JRadioButton("GIF");
			formatJpg = new JRadioButton("JPEG");
			ButtonGroup bgroup = new ButtonGroup();
			bgroup.add(formatPng);
			bgroup.add(formatGif);
			bgroup.add(formatJpg);
			formatPng.setSelected(true);

			slider = new JSlider(JSlider.HORIZONTAL,
					-3 * SLIDER_DIVISIONS, 3 * SLIDER_DIVISIONS, 0);
			slider.setMajorTickSpacing(10);
			slider.addChangeListener(this);
			curScale = new JLabel("222%");
			curScale.setHorizontalAlignment(SwingConstants.RIGHT);
			curScale.setVerticalAlignment(SwingConstants.CENTER);
			curScaleDim = new Dimension(curScale.getPreferredSize());
			curScaleDim.height = Math.max(curScaleDim.height,
					slider.getPreferredSize().height);
			stateChanged(null);

			printerView = new JCheckBox();
			printerView.setSelected(true);

			// set up panel
			gridbag = new GridBagLayout();
			gbc = new GridBagConstraints();
			setLayout(gridbag);

			// now add components into panel
			gbc.gridy = 0;
			gbc.gridx = GridBagConstraints.RELATIVE;
			gbc.anchor = GridBagConstraints.NORTHWEST;
			gbc.insets = new Insets(5, 0, 5, 0);
			gbc.fill = GridBagConstraints.NONE;
			addGb(new JLabel(Strings.get("labelCircuits") + " "));
			gbc.fill = GridBagConstraints.HORIZONTAL;
			addGb(new JScrollPane(list));
			gbc.fill = GridBagConstraints.NONE;
			
			gbc.gridy++;
			addGb(new JLabel(Strings.get("labelImageFormat") + " "));
			Box formatsPanel = new Box(BoxLayout.Y_AXIS);
			formatsPanel.add(formatPng);
			formatsPanel.add(formatGif);
			formatsPanel.add(formatJpg);
			addGb(formatsPanel);
			
			gbc.gridy++;
			addGb(new JLabel(Strings.get("labelScale") + " "));
			addGb(slider);
			addGb(curScale);
			
			gbc.gridy++;
			addGb(new JLabel(Strings.get("labelPrinterView") + " "));
			addGb(printerView);
		}
		
		private void addGb(JComponent comp) {
			gridbag.setConstraints(comp, gbc);
			add(comp);
		}

		double getScale() {
			return Math.pow(2.0, (double) slider.getValue() / SLIDER_DIVISIONS);
		}
		
		boolean getPrinterView() { return printerView.isSelected(); }
		
		int getImageFormat() {
			if (formatGif.isSelected()) return FORMAT_GIF;
			if (formatJpg.isSelected()) return FORMAT_JPG;
			return FORMAT_PNG;
		}

		public void stateChanged(ChangeEvent e) {
			double scale = getScale();
			curScale.setText((int) Math.round(100.0 * scale) + "%");
			if (curScaleDim != null) curScale.setPreferredSize(curScaleDim);
		}
	}
	
	private static class ImageFileFilter extends FileFilter {
		private int type;
		private String[] extensions;
		private StringGetter desc;
		
		private ImageFileFilter(int type, StringGetter desc, String[] exts) {
			this.type = type;
			this.desc = desc;
			extensions = new String[exts.length];
			for (int i = 0; i < exts.length; i++) {
				extensions[i] = "." + exts[i].toLowerCase();    
			}
		}
		
		@Override
		public boolean accept(File f) {
			String name = f.getName().toLowerCase();
			for (int i = 0; i < extensions.length; i++) {
				if (name.endsWith(extensions[i])) return true;
			}
			return f.isDirectory();
		}

		@Override
		public String getDescription() {
			return desc.get();
		}
	}

	private static class ExportThread extends Thread {
		Frame frame;
		Canvas canvas;
		ImageFileFilter filter;
		Map<Circuit, File> targets;
		double scale;
		boolean printerView;
		ProgressMonitor monitor;

		ExportThread(Frame frame, Canvas canvas, ImageFileFilter f,
				Map<Circuit, File> targets, double scale, boolean printerView,
				ProgressMonitor monitor) {
			this.frame = frame;
			this.canvas = canvas;
			this.filter = f;
			this.targets = targets;
			this.scale = scale;
			this.printerView = printerView;
			this.monitor = monitor;
		}

		@Override
		public void run() {
			int done = 0;
			try {
				for (Map.Entry<Circuit, File> entry : targets.entrySet()) {
					if (monitor.isCanceled()) break;
					monitor.setNote(entry.getValue().getName());
					export(entry.getKey(), entry.getValue());
					monitor.setProgress(++done);
				}
			} finally {
				monitor.close();
			}
		}
		
		private void export(Circuit circuit, File where) {
			Bounds bds = circuit.getBounds(canvas.getGraphics())
				.expand(BORDER_SIZE);
			int width = (int) Math.round(bds.getWidth() * scale);
			int height = (int) Math.round(bds.getHeight() * scale);
			BufferedImage img = new BufferedImage(width, height,
					BufferedImage.TYPE_INT_RGB);
			Graphics base = img.getGraphics();
			Graphics g = base.create();
			try {
				g.setColor(Color.white);
				g.fillRect(0, 0, width, height);
				g.setColor(Color.black);
				if (g instanceof Graphics2D) {
					((Graphics2D) g).scale(scale, scale);
					((Graphics2D) g).translate(-bds.getX(), -bds.getY());
				} else {
					JOptionPane.showMessageDialog(frame,
							Strings.get("couldNotCreateImage"));
					return;
				}

				CircuitState circuitState = canvas.getProject().getCircuitState(circuit);
				ComponentDrawContext context = new ComponentDrawContext(canvas,
						circuit, circuitState, base, g, printerView);
				circuit.draw(context, null);

				try {
					switch (filter.type) {
					case FORMAT_GIF: GifEncoder.toFile(img, where, monitor); break;
					case FORMAT_PNG: ImageIO.write(img, "PNG", where); break;
					case FORMAT_JPG: ImageIO.write(img, "JPEG", where); break;
					}
				} catch (Exception e) {
					String detail = e.getMessage();
					String msg = where.getAbsolutePath()
							+ (detail == null || detail.isEmpty() ? "" : (": " + detail));
					JOptionPane.showMessageDialog(frame,
							StringUtil.format(Strings.get("couldNotCreateFileDetail"), msg));
				}
			} finally {
				g.dispose();
			}
		}
	}
}
