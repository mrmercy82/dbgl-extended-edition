/*
 *  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
 *  Part of a modified version of DBGL, Copyright (C) 2006-2025  Ronald Blankendaal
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

import java.io.File;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * Alpha 61: DOSBox-X as an AppImage for Linux (since 2027.01.01: "dosbox-x_2027.01.01_amd64.AppImage" in a ZIP): one file with
 * everything in it, that starts like any program. Its launcher hands all parameters on and keeps the working directory.
 */
public final class AppImages {

	private static final Pattern DOSBOX_X_PATRN = Pattern.compile("^dosbox-x[_-].*\\.appimage$");
	private static final Pattern VERSION_PATRN = Pattern.compile("[_-]v?(20\\d\\d\\.[01]\\d\\.[0-3]\\d)[_-]");

	private AppImages() {
	}

	public static boolean is(String fileName) {
		return fileName.toLowerCase(Locale.ROOT).endsWith(".appimage");
	}

	public static boolean isDosboxX(String fileName) {
		return DOSBOX_X_PATRN.matcher(fileName.toLowerCase(Locale.ROOT)).matches();
	}

	/** @return the version in the name of an AppImage of DOSBox-X (what is in the file is compressed), or null */
	public static String dosboxXVersion(String fileName) {
		Matcher m = VERSION_PATRN.matcher(fileName);
		return isDosboxX(fileName) && m.find() ? m.group(1): null;
	}

	/**
	 * An AppImage mounts itself with FUSE. Where that is missing it would only end with an error; told to, it unpacks itself
	 * into the folder for temporary files instead (slower, but it starts). A value of the user stays.
	 */
	public static void prepare(String program, Map<String, String> environment) {
		prepare(program, environment, new File("/dev/fuse").exists() && hasFusermount(environment.get("PATH")));
	}

	static void prepare(String program, Map<String, String> environment, boolean fuse) {
		if (is(program) && !fuse)
			environment.putIfAbsent("APPIMAGE_EXTRACT_AND_RUN", "1");
	}

	private static boolean hasFusermount(String path) {
		if (path != null)
			for (String dir: path.split(File.pathSeparator))
				if (!dir.isBlank() && (new File(dir, "fusermount3").canExecute() || new File(dir, "fusermount").canExecute()))
					return true;
		return false;
	}
}
