/* Copyright (c) 2010, Carl Burch. License information is located in the
 * com.cburch.logisim.Main source code and at www.cburch.com/logisim/. */

package com.cburch.logisim.file;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Stack;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.filechooser.FileFilter;

import com.cburch.logisim.std.Builtin;
import com.cburch.logisim.tools.Library;
import com.cburch.logisim.util.JFileChoosers;
import com.cburch.logisim.util.MacCompatibility;
import com.cburch.logisim.util.StringUtil;
import com.cburch.logisim.util.ZipClassLoader;

public class Loader implements LibraryLoader {
	public static final String LOGISIM_EXTENSION = ".circ";
	public static final FileFilter LOGISIM_FILTER = new LogisimFileFilter();
	public static final FileFilter JAR_FILTER = new JarFileFilter();

	private static class LogisimFileFilter extends FileFilter {
		@Override
		public boolean accept(File f) {
			return f.isDirectory() || hasLogisimExtension(f.getName());
		}

		@Override
		public String getDescription() {
			return Strings.get("logisimFileFilter");
		}
	}

	public static boolean hasLogisimExtension(String name) {
		return name != null && name.toLowerCase(Locale.ROOT).endsWith(LOGISIM_EXTENSION);
	}

	private static class JarFileFilter extends FileFilter {
		@Override
		public boolean accept(File f) {
			return f.isDirectory()
				|| f.getName().endsWith(".jar");
		}

		@Override
		public String getDescription() {
			return Strings.get("jarFileFilter");
		}
	}
	
	// fixed
	private Component parent;
	private Builtin builtin = new Builtin();

	// to be cleared with each new file
	private File mainFile = null;
	private Stack<File> filesOpening = new Stack<File>();
	private Map<File,File> substitutions = new HashMap<File,File>();
	private String lastSaveError = null;

	public Loader(Component parent) {
		this.parent = parent;
		clear();
	}

	public String getLastSaveError() {
		return lastSaveError;
	}
	
	public Builtin getBuiltin() {
		return builtin;
	}
	
	public void setParent(Component value) {
		parent = value;
	}
	
	private File getSubstitution(File source) {
		File ret = substitutions.get(source);
		return ret == null ? source : ret;
	}

	//
	// file chooser related methods
	//
	public File getMainFile() {
		return mainFile;
	}

	public JFileChooser createChooser() {
		return JFileChoosers.createAt(getCurrentDirectory());
	}

	// used here and in LibraryManager only
	File getCurrentDirectory() {
		File ref;
		if (!filesOpening.empty()) {
			ref = filesOpening.peek();
		} else {
			ref = mainFile;
		}
		return ref == null ? null : ref.getParentFile();
	}

	private void setMainFile(File value) {
		mainFile = value;
	}

	//
	// more substantive methods accessed from outside this package
	//
	public void clear() {
		filesOpening.clear();
		mainFile = null;
	}
	
	public LogisimFile openLogisimFile(File file, Map<File,File> substitutions)
			throws LoadFailedException {
		this.substitutions = substitutions;
		try {
			return openLogisimFile(file);
		} finally {
			this.substitutions = Collections.emptyMap();
		}
	}

	public LogisimFile openLogisimFile(File file) throws LoadFailedException {
		try {
			LogisimFile ret = loadLogisimFile(file);
			if (ret != null) setMainFile(file);
			showMessages(ret);
			return ret;
		} catch (LoaderException e) {
			throw new LoadFailedException(e.getMessage(), e.isShown());
		}
	}
	
	public LogisimFile openLogisimFile(InputStream reader)
			throws LoadFailedException, IOException {
		LogisimFile ret = null;
		try {
			ret = LogisimFile.load(reader, this);
		} catch (LoaderException e) {
			return null;
		}
		showMessages(ret);
		return ret;
	}

	public Library loadLogisimLibrary(File file) {
		File actual = getSubstitution(file);
		LoadedLibrary ret = LibraryManager.instance.loadLogisimLibrary(this, actual);
		if (ret != null) {
			LogisimFile retBase = (LogisimFile) ret.getBase();
			showMessages(retBase);
		}
		return ret;
	}
	
	public Library loadJarLibrary(File file, String className) {
		File actual = getSubstitution(file);
		return LibraryManager.instance.loadJarLibrary(this, actual, className);
	}
	
	public void reload(LoadedLibrary lib) {
		LibraryManager.instance.reload(this, lib);
	}
	
	public boolean save(LogisimFile file, File dest) {
		lastSaveError = null;
		Library reference = LibraryManager.instance.findReference(file, dest);
		if (reference != null) {
			reportSaveError(StringUtil.format(Strings.get("fileCircularError"), reference.getDisplayName()));
			return false;
		}
		if (dest == null) {
			reportSaveError(Strings.get("fileSaveZeroError"));
			return false;
		}

		Path destPath = dest.toPath().toAbsolutePath();
		Path parentDir = destPath.getParent();
		if (Files.isDirectory(destPath)) {
			reportSaveError(StringUtil.format(Strings.get("fileSaveError"),
					destPath + " (is a directory)"));
			return false;
		}
		if (parentDir == null || !Files.isDirectory(parentDir)) {
			reportSaveError(StringUtil.format(Strings.get("fileSaveError"),
					destPath + " (parent directory does not exist)"));
			return false;
		}

		Path tempPath = null;
		try {
			tempPath = Files.createTempFile(parentDir, "." + destPath.getFileName().toString() + ".", ".tmp");
			try (FileOutputStream fwrite = new FileOutputStream(tempPath.toFile())) {
				file.write(fwrite, this);
				fwrite.flush();
				try {
					fwrite.getFD().sync();
				} catch (IOException ignored) { }
			}
			if (!Files.exists(tempPath) || Files.size(tempPath) == 0) {
				reportSaveError(StringUtil.format(Strings.get("fileSaveError"),
						destPath + ": " + Strings.get("fileSaveZeroError")));
				return false;
			}
			replaceFile(tempPath, destPath);
			tempPath = null;
			try {
				MacCompatibility.setFileCreatorAndType(dest, "LGSM", "circ");
			} catch (IOException ignored) { }
			file.setName(toProjectName(dest));
			File oldFile = getMainFile();
			setMainFile(dest);
			LibraryManager.instance.fileSaved(this, dest, oldFile, file);
			return true;
		} catch (RestoreFailedException e) {
			tempPath = null; // Keep staged output when restoring the original failed.
			reportSaveError(LogisimFile.formatError(
					StringUtil.format(Strings.get("fileSaveError"), destPath.toString()), e));
			return false;
		} catch (IOException | RuntimeException e) {
			reportSaveError(LogisimFile.formatError(
					StringUtil.format(Strings.get("fileSaveError"), destPath.toString()), e));
			return false;
		} finally {
			if (tempPath != null) {
				try {
					Files.deleteIfExists(tempPath);
				} catch (IOException ignored) { }
			}
		}
	}

	private static final class RestoreFailedException extends IOException {
		RestoreFailedException(String message, Throwable cause) {
			super(message, cause);
		}
	}

	private static void replaceFile(Path tempPath, Path destPath) throws IOException {
		try {
			Files.move(tempPath, destPath, StandardCopyOption.REPLACE_EXISTING,
					StandardCopyOption.ATOMIC_MOVE);
			return;
		} catch (AtomicMoveNotSupportedException ignored) {
			// Fall back to standard move or backup swap below.
		}
		try {
			Files.move(tempPath, destPath, StandardCopyOption.REPLACE_EXISTING);
			return;
		} catch (IOException moveError) {
			if (!Files.exists(destPath)) {
				throw moveError;
			}
			Path backupPath = createBackupPath(destPath);
			Files.move(destPath, backupPath);
			try {
				Files.move(tempPath, destPath);
			} catch (IOException swapError) {
				try {
					Files.move(backupPath, destPath);
				} catch (IOException restoreError) {
					throw new RestoreFailedException("Failed to replace " + destPath + " ("
							+ swapError.getMessage() + "); original preserved at "
							+ backupPath + "; staged output at " + tempPath, restoreError);
				}
				throw swapError;
			}
			Files.deleteIfExists(backupPath);
		}
	}

	private static Path createBackupPath(Path destPath) throws IOException {
		Path dir = destPath.getParent();
		String name = destPath.getFileName().toString();
		for (int i = 1; i <= 50; i++) {
			String suffix = i == 1 ? ".bak" : (".bak" + i);
			Path cand = dir.resolve(name + suffix);
			if (!Files.exists(cand)) return cand;
		}
		return Files.createTempFile(dir, "." + name + ".", ".bak");
	}

	private void reportSaveError(String message) {
		lastSaveError = message;
		if (GraphicsEnvironment.isHeadless()) return;
		JTextArea textArea = new JTextArea(5, 56);
		textArea.setEditable(false);
		textArea.setLineWrap(true);
		textArea.setWrapStyleWord(true);
		textArea.setText(message);
		textArea.setCaretPosition(0);
		JScrollPane scrollPane = new JScrollPane(textArea);
		scrollPane.setPreferredSize(new Dimension(420, 140));
		JOptionPane.showMessageDialog(parent, scrollPane,
				Strings.get("fileSaveErrorTitle"), JOptionPane.ERROR_MESSAGE);
	}

	//
	// methods for LibraryManager
	//  
	LogisimFile loadLogisimFile(File request) throws LoadFailedException {
		File actual = getSubstitution(request);
		for (File fileOpening : filesOpening) {
			if (fileOpening.equals(actual)) {
				throw new LoadFailedException(StringUtil.format(Strings.get("logisimCircularError"),
						toProjectName(actual)));
			}
		}

		LogisimFile ret = null;
		filesOpening.push(actual);
		try {
			ret = LogisimFile.load(actual, this);
		} catch (IOException e) {
			throw new LoadFailedException(StringUtil.format(Strings.get("logisimLoadError"),
					toProjectName(actual), e.toString()));
		} finally {
			filesOpening.pop();
		}
		ret.setName(toProjectName(actual));
		return ret;
	}

	Library loadJarFile(File request, String className) throws LoadFailedException {
		File actual = getSubstitution(request);
		// Up until 2.1.8, this was written to use a URLClassLoader, which
		// worked pretty well, except that the class never releases its file
		// handles. For this reason, with 2.2.0, it's been switched to use
		// a custom-written class ZipClassLoader instead. The ZipClassLoader
		// is based on something downloaded off a forum, and I'm not as sure
		// that it works as well. It certainly does more file accesses.
		
		// Anyway, here's the line for this new version:
		ZipClassLoader loader = new ZipClassLoader(actual);
		
		// And here's the code that was present up until 2.1.8, and which I
		// know to work well except for the closing-files bit. If necessary, we
		// can revert by deleting the above declaration and reinstating the below.
		/*
		URL url;
		try {
			url = new URL("file", "localhost", file.getCanonicalPath());
		} catch (MalformedURLException e1) {
			throw new LoadFailedException("Internal error: Malformed URL");
		} catch (IOException e1) {
			throw new LoadFailedException(Strings.get("jarNotOpenedError"));
		}
		URLClassLoader loader = new URLClassLoader(new URL[] { url });
		*/
		
		// load library class from loader
		Class<?> retClass;
		try {
			retClass = loader.loadClass(className);
		} catch (ClassNotFoundException e) {
			throw new LoadFailedException(StringUtil.format(Strings.get("jarClassNotFoundError"), className));
		}
		if (!(Library.class.isAssignableFrom(retClass))) {
			throw new LoadFailedException(StringUtil.format(Strings.get("jarClassNotLibraryError"), className));
		}
		
		// instantiate library
		Library ret;
		try {
			ret = (Library) retClass.newInstance();
		} catch (Exception e) {
			throw new LoadFailedException(StringUtil.format(Strings.get("jarLibraryNotCreatedError"), className));
		}
		return ret;
	}

	//
	// Library methods
	//
	public Library loadLibrary(String desc) {
		return LibraryManager.instance.loadLibrary(this, desc);
	}

	public String getDescriptor(Library lib) {
		return LibraryManager.instance.getDescriptor(this, lib);
	}

	public void showError(String description) {
		if (!filesOpening.empty()) {
			File top = filesOpening.peek();
			String init = toProjectName(top) + ":";
			if (description.contains("\n")) {
				description = init + "\n" + description;
			} else {
				description = init + " " + description;
			}
		}
		lastSaveError = description;
		if (GraphicsEnvironment.isHeadless()) return;
		
		if (description.contains("\n") || description.length() > 60) {
			int lines = 1;
			for (int pos = description.indexOf('\n'); pos >= 0;
					pos = description.indexOf('\n', pos + 1)) {
				lines++;
			}
			lines = Math.max(4, Math.min(lines, 7));

			JTextArea textArea = new JTextArea(lines, 60);
			textArea.setEditable(false);
			textArea.setText(description);
			textArea.setCaretPosition(0);
			
			JScrollPane scrollPane = new JScrollPane(textArea);		
			scrollPane.setPreferredSize(new Dimension(350, 150));
			JOptionPane.showMessageDialog(parent, scrollPane,
					Strings.get("fileErrorTitle"), JOptionPane.ERROR_MESSAGE);
		} else {
			JOptionPane.showMessageDialog(parent, description,
					Strings.get("fileErrorTitle"), JOptionPane.ERROR_MESSAGE);
		}
	}

	private void showMessages(LogisimFile source) {
		if (source == null) return;
		String message = source.getMessage();
		while (message != null) {
			JOptionPane.showMessageDialog(parent,
				message, Strings.get("fileMessageTitle"),
				JOptionPane.INFORMATION_MESSAGE);
			message = source.getMessage();
		}
	}

	//
	// helper methods
	//
	File getFileFor(String name, FileFilter filter) {
		// Determine the actual file name.
		File file = new File(name);
		if (!file.isAbsolute()) {
			File currentDirectory = getCurrentDirectory();
			if (currentDirectory != null) file = new File(currentDirectory, name);
		}
		while (!file.canRead()) {
			// It doesn't exist. Figure it out from the user.
			JOptionPane.showMessageDialog(parent,
				StringUtil.format(Strings.get("fileLibraryMissingError"),
					file.getName()));
			JFileChooser chooser = createChooser();
			chooser.setFileFilter(filter);
			chooser.setDialogTitle(StringUtil.format(Strings.get("fileLibraryMissingTitle"), file.getName()));
			int action = chooser.showDialog(parent, Strings.get("fileLibraryMissingButton"));
			if (action != JFileChooser.APPROVE_OPTION) {
				throw new LoaderException(Strings.get("fileLoadCanceledError"));
			}
			file = chooser.getSelectedFile();
		}
		return file;
	}

	private String toProjectName(File file) {
		String ret = file.getName();
		if (hasLogisimExtension(ret)) {
			return ret.substring(0, ret.length() - LOGISIM_EXTENSION.length());
		} else {
			return ret;
		}
	}

}
