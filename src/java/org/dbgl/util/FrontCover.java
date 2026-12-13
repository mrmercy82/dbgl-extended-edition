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
import java.util.Arrays;
import java.util.Locale;
import org.apache.commons.io.FilenameUtils;


/**
 * alpha 56: the front cover of a game among the pictures in its captures folder, for the page "Info" of the profile editors.
 * Only a picture that is a cover by its name, in this order: one called "cover"; one with "front" in its name; one with
 * "cover", then one with "box" in its name ("1-cover.jpg", "Boxart.png"); one fetched as cover art by the profile editor ("000-....jpg";
 * its screenshots are "000-....png"). Never one with "back", "spine" or "side" in its name. Else none: the first screenshot
 * is no cover.
 */
public final class FrontCover {

	private FrontCover() {
	}

	public static File of(File capturesDir) {
		if (capturesDir == null)
			return null;
		File[] images = capturesDir.listFiles(f -> f.isFile() && Arrays.asList("png", "jpg", "jpeg", "gif", "bmp").contains(ext(f)) && !otherSide(f));
		if ((images == null) || (images.length == 0))
			return null;
		Arrays.sort(images);
		for (File f: images)
			if (FilenameUtils.getBaseName(f.getName()).equalsIgnoreCase("cover"))
				return f;
		for (File f: images)
			if (name(f).contains("front"))
				return f;
		for (String word: new String[] {"cover", "box"})
			for (File f: images)
				if (name(f).contains(word))
					return f;
		for (File f: images)
			if (f.getName().matches("\\d{3}-.*") && (ext(f).equals("jpg") || ext(f).equals("jpeg")))
				return f;
		return null;
	}

	private static boolean otherSide(File f) {
		String n = name(f);
		return n.contains("back") || n.contains("spine") || n.contains("side");
	}

	private static String name(File f) {
		return FilenameUtils.getBaseName(f.getName()).toLowerCase(Locale.ROOT);
	}

	private static String ext(File f) {
		return FilenameUtils.getExtension(f.getName()).toLowerCase(Locale.ROOT);
	}
}
