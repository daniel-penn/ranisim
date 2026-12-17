/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.gui.start;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

import com.cburch.logisim.Main;

public class About {
	static final int IMAGE_BORDER = 10;
	static final int IMAGE_WIDTH = 454;
	static final int IMAGE_HEIGHT = 274;
	private static final String HEADER_PATH = "resources/logisim/img/ranisim-header.png";
	
	private static class PanelThread extends Thread {
		private MyPanel panel;
		private boolean running = true;
		
		PanelThread(MyPanel panel) {
			this.panel = panel;
		}
		
		@Override
		public void run() {
			long start = System.currentTimeMillis();
			while (running) {
				long elapse = System.currentTimeMillis() - start;
				panel.credits.setScroll((int) elapse);
				panel.repaint();
				try {
					Thread.sleep(20);
				} catch (InterruptedException ex) { }
			}
		}
	}
	
	private static class MyPanel extends JPanel implements AncestorListener {
		private final BufferedImage headerImage;
		private AboutCredits credits;
		private PanelThread thread = null;

		public MyPanel() {
			setLayout(null);
			
			BufferedImage loaded = null;
			URL url = About.class.getClassLoader().getResource(HEADER_PATH);
			if (url != null) {
				try {
					loaded = ImageIO.read(url);
				} catch (IOException ex) { }
			}
			this.headerImage = loaded;

			int prefWidth = IMAGE_WIDTH + 2 * IMAGE_BORDER;
			int creditsHeight = IMAGE_HEIGHT / 2 + IMAGE_BORDER;
			int prefHeight = IMAGE_HEIGHT + creditsHeight + IMAGE_BORDER;
			setPreferredSize(new Dimension(prefWidth, prefHeight));
			setBackground(Color.WHITE);
			addAncestorListener(this);
			
			credits = new AboutCredits();
			credits.setBounds(0, IMAGE_BORDER + IMAGE_HEIGHT, prefWidth, creditsHeight);
			add(credits);
		}

		@Override
		public void paintComponent(Graphics g) {
			super.paintComponent(g);
			if (headerImage != null) {
				g.drawImage(headerImage, IMAGE_BORDER, IMAGE_BORDER,
						IMAGE_WIDTH, IMAGE_HEIGHT, this);
			}
		}

		public void ancestorAdded(AncestorEvent arg0) {
			if (thread == null) {
				thread = new PanelThread(this);
				thread.start();
			}
		}

		public void ancestorRemoved(AncestorEvent arg0) {
			if (thread != null) {
				thread.running = false;
			}
		}

		public void ancestorMoved(AncestorEvent arg0) { }
	}

	private About() { }

	public static MyPanel getImagePanel() {
		return new MyPanel();
	}

	public static void showAboutDialog(JFrame owner) {
		MyPanel imgPanel = getImagePanel();
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(imgPanel);
		panel.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));

		JOptionPane.showMessageDialog(owner, panel,
				"Ranisim " + Main.VERSION_NAME, JOptionPane.PLAIN_MESSAGE);
	}
}