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
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.util.Win3Drivers.Change;


/**
 * alpha 55: the drivers a setup file of Windows 3.x offers (SETUP.INF of Windows, OEMSETUP.INF of a driver disk, OEMn.INF
 * of drivers installed) and the lines of SYSTEM.INI Windows Setup writes for one of them - read from the file of the maker
 * instead of guessed (see Win3Drivers for the guess).
 * <ul>
 * <li>[display]: name = driver, "description", "resolution", 286 grabber, logo code, VDD, 386 grabber, ega.sys, logo data,
 * work section. The fonts are those of [sysfonts], [fixedfonts] and [oemfonts] with the same resolution; the work section
 * has more files and lines (file, to, ini file, section, "old line", "new line").</li>
 * <li>[Installable.Drivers]: name = driver, "types" (Wave,MIDI,Aux,Mixer), "description", "VxDs", ...: a line of [drivers]
 * for each type, a device= of [386Enh] for each VxD.</li>
 * </ul>
 * A file is given as disk:name ("1:s3.drv"); on the disk it may be packed (S3.DR_), which only Windows Setup unpacks.
 */
public final class Win3Inf {

	private Win3Inf() {
	}

	/** a driver to choose: what it is called, the lines of SYSTEM.INI for it, the files it needs in the folder SYSTEM */
	public record Driver(String name, String description, List<Change> changes, List<String> files, File inf) {
		@Override
		public String toString() {
			return description;
		}
	}

	/** the sections of a setup file: name (lower case) and its lines, without comments and empty lines */
	static Map<String, List<String>> sections(String text) {
		Map<String, List<String>> result = new LinkedHashMap<>();
		List<String> lines = null;
		for (String raw: text.split("\\R")) {
			String l = stripComment(raw).strip();
			if (l.isEmpty())
				continue;
			if (l.startsWith("[") && l.endsWith("]")) {
				lines = result.computeIfAbsent(l.substring(1, l.length() - 1).strip().toLowerCase(Locale.ROOT), k -> new ArrayList<>());
				continue;
			}
			if (lines != null)
				lines.add(l);
		}
		return result;
	}

	/** the line without what follows a ";" outside quotes */
	static String stripComment(String line) {
		boolean quoted = false;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (c == '"')
				quoted = !quoted;
			else if ((c == ';') && !quoted)
				return line.substring(0, i);
		}
		return line;
	}

	/** the fields of a line, separated by commas outside quotes, without the quotes and blanks around them */
	static List<String> fields(String line) {
		List<String> result = new ArrayList<>();
		StringBuilder sb = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (c == '"')
				quoted = !quoted;
			else if ((c == ',') && !quoted) {
				result.add(sb.toString().strip());
				sb.setLength(0);
			} else
				sb.append(c);
		}
		result.add(sb.toString().strip());
		return result;
	}

	/** the file of "1:s3.drv" or "2:*vddvga": without the disk, lower case; "" for none */
	static String file(String field) {
		String f = StringUtils.defaultString(field).strip();
		int colon = f.indexOf(':');
		if ((colon >= 0) && (colon <= 2))
			f = f.substring(colon + 1);
		return f.strip().toLowerCase(Locale.ROOT);
	}

	private static String field(List<String> fields, int i) {
		return i < fields.size() ? fields.get(i): "";
	}

	private static String squeeze(String s) {
		return s.replaceAll("\\s+", "");
	}

	/** the font of the section ([sysfonts] ...) for the resolution ("100,96,96"), "" if there is none */
	static String font(Map<String, List<String>> inf, String section, String resolution) {
		for (String l: inf.getOrDefault(section, List.of())) {
			List<String> f = fields(l);
			if ((f.size() >= 3) && squeeze(f.get(2)).equals(squeeze(resolution)))
				return file(f.get(0));
		}
		return "";
	}

	/**
	 * the display drivers of the setup file; the fonts from it, or if it has none from the one of Windows (fonts, may be null)
	 */
	public static List<Driver> displays(String text, String fonts, File inf) {
		Map<String, List<String>> own = sections(text), windows = fonts == null ? Map.of(): sections(fonts);
		List<Driver> result = new ArrayList<>();
		for (String l: own.getOrDefault("display", List.of())) {
			int eq = l.indexOf('=');
			if (eq <= 0)
				continue;
			List<String> f = fields(l.substring(eq + 1));
			String driver = file(field(f, 0));
			if ((f.size() < 7) || driver.isEmpty() || !driver.endsWith(".drv"))
				continue;
			List<Change> changes = new ArrayList<>();
			Set<String> files = new LinkedHashSet<>();
			files.add(driver);
			changes.add(new Change("boot", "display.drv", driver, false));
			String grab286 = file(field(f, 3)), vdd = file(field(f, 5)), grab386 = file(field(f, 6)), resolution = field(f, 2);
			if (!grab386.isEmpty()) {
				changes.add(new Change("boot", "386grabber", grab386, false));
				files.add(grab386);
			}
			if (!grab286.isEmpty()) {
				changes.add(new Change("boot", "286grabber", grab286, false));
				files.add(grab286);
			}
			for (String[] font: new String[][] {{"sysfonts", "fonts.fon"}, {"fixedfonts", "fixedfon.fon"}, {"oemfonts", "oemfonts.fon"}}) {
				String fon = font(own, font[0], resolution);
				if (fon.isEmpty())
					fon = font(windows, font[0], resolution);
				if (!fon.isEmpty()) {
					changes.add(new Change("boot", font[1], fon, false));
					files.add(fon);
				}
			}
			if (!vdd.isEmpty()) {
				changes.add(new Change("386Enh", "display", vdd, false));
				if (!vdd.startsWith("*")) // "*vddvga" is within WIN386.EXE
					files.add(vdd);
			}
			String description = field(f, 1);
			changes.add(new Change("boot.description", "display.drv", description, false));
			// the work section: more files, and lines of SYSTEM.INI (the resolution of the driver)
			String work = field(f, 9).toLowerCase(Locale.ROOT);
			for (String w: work.isEmpty() ? List.<String>of(): own.getOrDefault(work, List.of())) {
				List<String> wf = fields(w);
				String copy = file(field(wf, 0));
				if (!copy.isEmpty())
					files.add(copy);
				String line = field(wf, 5);
				int weq = line.indexOf('=');
				if (field(wf, 2).equalsIgnoreCase("system.ini") && !field(wf, 3).isEmpty() && (weq > 0))
					changes.add(new Change(field(wf, 3), line.substring(0, weq).strip(), line.substring(weq + 1).strip(), false));
			}
			result.add(new Driver(l.substring(0, eq).strip(), description.isEmpty() ? driver: description, changes, new ArrayList<>(files), inf));
		}
		return result;
	}

	/** the sound and other drivers of [Installable.Drivers] of the setup file */
	public static List<Driver> installable(String text, File inf) {
		List<Driver> result = new ArrayList<>();
		for (String l: sections(text).getOrDefault("installable.drivers", List.of())) {
			int eq = l.indexOf('=');
			if (eq <= 0)
				continue;
			List<String> f = fields(l.substring(eq + 1));
			String driver = file(field(f, 0));
			if ((f.size() < 3) || driver.isEmpty())
				continue;
			List<Change> changes = new ArrayList<>();
			Set<String> files = new LinkedHashSet<>();
			files.add(driver);
			for (String type: field(f, 1).split(","))
				if (!type.isBlank())
					changes.add(new Change("drivers", type.strip(), driver, false));
			for (String vxd: field(f, 3).split(",")) {
				String v = file(vxd);
				if (v.isEmpty())
					continue;
				changes.add(new Change("386Enh", "device", v, true));
				if (!v.startsWith("*"))
					files.add(v);
			}
			if (changes.isEmpty())
				continue;
			result.add(new Driver(l.substring(0, eq).strip(), field(f, 2).isEmpty() ? driver: field(f, 2), changes, new ArrayList<>(files), inf));
		}
		return result;
	}

	/** the text of a setup file (the code page of Windows; these files are plain ASCII but for names) */
	public static String read(File inf) throws IOException {
		return new String(Files.readAllBytes(inf.toPath()), Charset.forName("windows-1252"));
	}

	/** the setup files of a folder: SETUP.INF, OEMSETUP.INF, OEM0.INF ..., by name */
	public static List<File> infs(File dir) {
		List<File> result = new ArrayList<>();
		String[] names = dir == null ? null: dir.list();
		if (names == null)
			return result;
		java.util.Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);
		for (String n: names) {
			String lower = n.toLowerCase(Locale.ROOT);
			if ((lower.equals("setup.inf") || lower.matches("oem[a-z0-9]*\\.inf")) && new File(dir, n).isFile())
				result.add(new File(dir, n));
		}
		return result;
	}

	/** what a driver would do here: the files it needs and where each is, or that it is not there */
	public record Files_(List<File> toCopy, List<String> missing, List<String> packed) {
		/** all there, or to be copied from the folder of the setup file */
		public boolean complete() {
			return missing.isEmpty() && packed.isEmpty();
		}
	}

	/**
	 * the files of the driver: in a folder SYSTEM of Windows (nothing to do), next to the setup file (toCopy), there only
	 * packed (S3.DR_: packed, Windows Setup unpacks them) or nowhere (missing)
	 */
	public static Files_ files(Driver driver, List<File> systemFolders) {
		List<File> toCopy = new ArrayList<>();
		List<String> missing = new ArrayList<>(), packed = new ArrayList<>();
		File source = driver.inf() == null ? null: driver.inf().getAbsoluteFile().getParentFile();
		for (String name: driver.files()) {
			if (systemFolders.stream().anyMatch(s -> Win3x.file(s, name) != null))
				continue;
			File there = source == null ? null: Win3x.file(source, name);
			if (there != null) {
				toCopy.add(there);
				continue;
			}
			File asPacked = (source == null) || name.isEmpty() ? null: Win3x.file(source, name.substring(0, name.length() - 1) + "_");
			(asPacked != null ? packed: missing).add(name.toUpperCase(Locale.ROOT));
		}
		return new Files_(toCopy, missing, packed);
	}
}
