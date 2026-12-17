package com.cburch.logisim.gui.generic;

import java.awt.Component;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import javax.swing.SwingUtilities;

/** Optional XInput2 support for X11 and XWayland Swing windows. */
public final class LinuxGestures extends PinchGesture {
	private static native long windowId(Window frame);
	private static native long open(long xid);
	private static native int next(long handle, double[] event);
	private static native void decide(long handle, int device, long id, boolean accept);
	private static native void close(long handle);

	private static boolean loaded;
	private static boolean load() {
		if (loaded) return true;
		try (InputStream in = LinuxGestures.class.getResourceAsStream("/native/gestures.so")) {
			if (in == null) return false;
			Path path = Files.createTempFile("ranisim-gestures-", ".so");
			try {
				Files.copy(in, path, StandardCopyOption.REPLACE_EXISTING);
				System.loadLibrary("jawt");
				System.load(path.toAbsolutePath().toString());
				loaded = true;
			} finally {
				Files.deleteIfExists(path);
			}
		} catch (IOException | LinkageError | SecurityException e) {
			System.err.println("Ranisim native pinch unavailable: " + e.getMessage());
		}
		return loaded;
	}

	public static void install(Window window) {
		if (!window.getToolkit().getClass().getName().equals("sun.awt.X11.XToolkit")
				|| !load()) return;
		long xid = windowId(window);
		if (xid == 0) return;
		LinuxGestures listener = new LinuxGestures(window);
		window.addWindowListener(new WindowAdapter() {
			@Override public void windowClosed(WindowEvent e) {
				listener.running = false;
			}
		});
		Thread thread = new Thread(() -> listener.listen(xid), "Ranisim XInput2");
		thread.setDaemon(true);
		thread.start();
	}

	private final Window window;
	private volatile boolean running = true;
	private long handle;
	private CanvasPane target;
	private double initialZoom;
	private Point anchor;

	private LinuxGestures(Window window) {
		this.window = window;
	}

	private void listen(long xid) {
		handle = open(xid);
		if (handle == 0) return;
		try {
			double[] event = new double[4];
			while (running) {
				int type = next(handle, event);
				if (type < 0) break;
				if (type > 0) SwingUtilities.invokeAndWait(() -> dispatch(type, event));
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (InvocationTargetException e) {
			e.getCause().printStackTrace();
		} finally {
			close(handle);
		}
	}

	// The worker waits for the EDT before recycling the event buffer.
	private void dispatch(int type, double[] data) {
		if (!running || !window.isShowing()) return;
		AffineTransform tx = window.getGraphicsConfiguration().getDefaultTransform();
		Point p = new Point((int) Math.round(data[0] / tx.getScaleX()),
				(int) Math.round(data[1] / tx.getScaleY()));
		long id = (long) data[2];
		int device = (int) data[3];
		switch (type) {
		case 18: down(device, id, p); break;
		case 19: move(device, id, p); break;
		case 20: up(device, id); break;
		case 27: begin(p); break; // XI_GesturePinchBegin
		case 28: scale(data[2]); break; // scale since the gesture began
		case 29: target = null; break;
		}
	}

	@Override boolean begin(Point center) {
		target = null;
		Point local = new Point(center);
		SwingUtilities.convertPointFromScreen(local, window);
		Component hit = SwingUtilities.getDeepestComponentAt(window, local.x, local.y);
		if (hit == null) return false;
		CanvasPane pane = (CanvasPane) SwingUtilities.getAncestorOfClass(CanvasPane.class, hit);
		if (pane == null) return false;
		anchor = SwingUtilities.convertPoint(window, local, pane.getViewport());
		if (!pane.getViewport().contains(anchor)) return false;
		target = pane;
		initialZoom = pane.getZoomFactor();
		return true;
	}

	@Override void scale(double ratio) {
		if (target != null && target.isShowing()) target.zoomAt(anchor, initialZoom * ratio);
	}

	@Override void decide(int device, long id, boolean accept) {
		decide(handle, device, id, accept);
	}
}
