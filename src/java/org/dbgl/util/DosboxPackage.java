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
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.CRC32;


/**
 * Alpha 61: what a downloaded DOSBox brought along, noted in a file beside it. With it DBGL knows later which files in that folder
 * are the user's own (ROMs, SoundFonts, shaders...), and which of the files of the package were changed.
 */
public final class DosboxPackage {

	public static final String LIST = "dbgl-package.txt";

	private DosboxPackage() {
	}

	/** a path in the folder as it is compared: with "/", in small letters */
	static String key(String relative) {
		return relative.replace('\\', '/').toLowerCase(Locale.ROOT);
	}

	/** @return the CRC-32 of the content, as 8 digits */
	static String crc(Path file) throws IOException {
		CRC32 crc = new CRC32();
		byte[] buffer = new byte[64 * 1024];
		try (InputStream in = Files.newInputStream(file)) {
			for (int n; (n = in.read(buffer)) > 0;)
				crc.update(buffer, 0, n);
		}
		return String.format("%08x", crc.getValue());
	}

	/**
	 * Note the files of a package.
	 *
	 * @param content where the package was unpacked to, before it is copied
	 * @param dir     the folder of the DOSBox; a list that is there already is added to (a newer version installed over an older one:
	 *                what only the older one brought is not the user's either)
	 */
	static void write(Path content, File dir) throws IOException {
		Map<String, String> all = new LinkedHashMap<>();
		Map<String, String> before = read(dir);
		if (before != null)
			all.putAll(before);
		try (Stream<Path> files = Files.walk(content)) {
			for (Path f: (Iterable<Path>)files.filter(Files::isRegularFile)::iterator)
				all.put(key(content.relativize(f).toString()), crc(f));
		}
		StringBuilder text = new StringBuilder("# The files this DOSBox came with, noted by DBGL (CRC-32, path): so that it knows which ones in this folder are your own\r\n");
		all.forEach((path, crc) -> text.append(crc).append(' ').append(path).append("\r\n"));
		Files.writeString(new File(dir, LIST).toPath(), text, StandardCharsets.UTF_8);
	}

	/** @return path (see {@link #key}) -> CRC-32, or null if nothing was noted for that folder */
	public static Map<String, String> read(File dir) {
		File list = new File(dir, LIST);
		if (!list.isFile())
			return null;
		try {
			Map<String, String> result = new LinkedHashMap<>();
			for (String line: Files.readString(list.toPath(), StandardCharsets.UTF_8).split("\\R"))
				if (line.matches("[0-9a-f]{8} .+"))
					result.put(line.substring(9), line.substring(0, 8));
			return result.isEmpty() ? null: result;
		} catch (IOException e) {
			return null; // as if there were none
		}
	}
}
