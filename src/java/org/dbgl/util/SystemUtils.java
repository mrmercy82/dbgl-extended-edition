/*
 *  Copyright (C) 2006-2025  Ronald Blankendaal
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program; if not, write to the Free Software
 *  Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.
 */
package org.dbgl.util;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URI;

import org.apache.commons.lang3.Strings;
import org.dbgl.gui.controls.Mess_;
import org.eclipse.swt.program.Program;
import org.eclipse.swt.widgets.Shell;


public class SystemUtils {

	public static final String EOLN = System.getProperty("line.separator");

	public static final String OS_NAME = System.getProperty("os.name");
	public static final String OS_ARCH = System.getProperty("os.arch");
	public static final String OS_VERSION = System.getProperty("os.version");

	public static final String JVM_ARCH = System.getProperty("sun.arch.data.model");
	public static final String JVM_VERSION = System.getProperty("java.version");

	public static final boolean IS_WINDOWS = OS_NAME.startsWith("Windows");
	public static final boolean IS_LINUX = OS_NAME.startsWith("Linux");
	public static final boolean IS_OSX = OS_NAME.startsWith("Mac OS");

	public static final String USER_HOME = System.getProperty("user.home");
	public static final String SWT_LIB_PATH = System.getProperty("swt.library.path");

	public static final boolean USE_DBGL_DATA_LOCAL_APP_DATA = Boolean.parseBoolean(System.getProperty("dbgl.data.localappdata"));
	public static final boolean USE_DBGL_DATA_USER_HOME = Boolean.parseBoolean(System.getProperty("dbgl.data.userhome"));
	/**
	 * alpha 48: portable (e.g. on a USB stick): a file "portable" (or "portable.txt") next to DBGL keeps all its data in its own
	 * folder, never in the folder of the user, also when that folder is not writable (DBGL then says so instead)
	 */
	public static final boolean PORTABLE = new File("portable").isFile() || new File("portable.txt").isFile() || Boolean.getBoolean("dbgl.portable");
	public static final boolean USE_USER_HOME_DIR = !PORTABLE && (USE_DBGL_DATA_LOCAL_APP_DATA || USE_DBGL_DATA_USER_HOME);
	/**
	 * alpha 57: the package manager that installed DBGL (e.g. "scoop"; "appimage" for the AppImage), from -Ddbgl.packagemanager (launch.l4j.ini next to
	 * launch.exe); null if none. Such a DBGL is updated there, not with one click (that would change files the package
	 * manager keeps)
	 */
	public static final String PACKAGE_MANAGER = org.apache.commons.lang3.StringUtils.trimToNull(System.getProperty("dbgl.packagemanager"));

	public static final File USER_DATA_DIR = IS_WINDOWS ? new File(System.getenv("LOCALAPPDATA"), "/DBGL")
			: IS_LINUX ? new File(USER_HOME, "/.local/share/dbgl"): new File(USER_HOME, "/Library/dbgl");

	private SystemUtils() {
	}

	public static void openForEditing(File file, Shell shell) {
		if (!Program.launch(file.getPath()) && (!IS_LINUX || !tryToRun(new String[] {"xdg-open", "gnome-open"}, file.getPath())))
			Mess_.on(shell).key("general.error.openfile", file.toString()).warning();
	}

	public static void openForBrowsing(String target, Shell shell) {
		// alpha 52: a file that is not there (e.g. a manual moved after an import) says so, instead of nothing happening
		if (missingFile(target)) {
			Mess_.on(shell).key("general.error.filenotfound", target).warning();
			return;
		}
		try {
			if (target.contains("://"))
				Desktop.getDesktop().browse(URI.create(target));
			else
				Desktop.getDesktop().open(new File(target));
		} catch (Exception e) {
			if (!IS_LINUX || !tryToRun(new String[] {"xdg-open", "gnome-open"}, target))
				Mess_.on(shell).key("general.error.openurl", target).warning();
		}
	}

	/**
	 * alpha 52: true for a file or folder that does not exist: a path (as it is, or relative to the data folder of DBGL) or a
	 * "file:" address; web addresses and anything that cannot be read as a file count as there
	 */
	public static boolean missingFile(String target) {
		if (org.apache.commons.lang3.StringUtils.isBlank(target) || target.regionMatches(true, 0, "mailto:", 0, 7))
			return false;
		try {
			if (target.regionMatches(true, 0, "file:", 0, 5))
				return !new File(URI.create(target)).exists();
			if (target.contains("://"))
				return false;
			File file = new File(target);
			if (file.exists())
				return false;
			return file.isAbsolute()
					|| !new org.dbgl.model.FileLocation(target, org.dbgl.service.FileLocationService.getInstance().dataRelative()).getCanonicalFile().exists();
		} catch (RuntimeException e) {
			return false;
		}
	}

	/**
	 * alpha 49: the folder of a file opened in the file manager with that file marked (Windows: Explorer, macOS: Finder);
	 * where the file manager cannot be told so, or there is no such file, its folder is opened as before.
	 */
	public static void showInFolder(File file, Shell shell) {
		File dir = (file != null) && file.isDirectory() ? file: file == null ? null: file.getParentFile();
		if ((file != null) && file.exists()) {
			String[] command = showInFolderCommand(file, IS_WINDOWS, IS_OSX);
			if (command != null) {
				try {
					new ProcessBuilder(command).start();
					return;
				} catch (IOException | RuntimeException e) {
					// the folder then
				}
			}
		}
		if ((dir != null) && dir.isDirectory())
			openDirForViewing(dir, shell);
	}

	/** the command that opens the folder of a file with the file marked, or null where there is none */
	public static String[] showInFolderCommand(File file, boolean windows, boolean osx) {
		if (windows)
			return new String[] {"explorer.exe", "/select," + file.getAbsolutePath()};
		return osx ? new String[] {"open", "-R", file.getAbsolutePath()}: null;
	}

	public static void openDirForViewing(File file, Shell shell) {
		file = new File(Strings.CS.appendIfMissing(file.getPath(), File.separator + "."));
		try {
			if (Desktop.isDesktopSupported()) {
				Desktop.getDesktop().open(file);
				return;
			}
		} catch (IOException | IllegalArgumentException | UnsupportedOperationException | SecurityException e) {
			// fall through
		}
		if (!Program.launch(file.getPath()) && (!IS_LINUX || !tryToRun(new String[] {"nautilus", "dolphin", "kfmclient"}, file.getPath())))
			Mess_.on(shell).key("general.error.opendir", file.toString()).warning();
	}

	private static boolean tryToRun(String[] executables, String param) {
		for (String exe: executables) {
			try {
				Runtime.getRuntime().exec(new String[] {exe, param}, null, null);
				return true;
			} catch (Exception e) {
				// try next in line
			}
		}
		return false;
	}
}
