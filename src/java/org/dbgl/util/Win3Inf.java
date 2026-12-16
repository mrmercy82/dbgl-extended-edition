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
	public record Driver(String name, String description, List<Change> changes, List<String> files, File inf, Set<String> toWindows, Map<String, String> optional) {
		/** a driver whose files all go into the folder SYSTEM and are all needed */
		public Driver(String name, String description, List<Change> changes, List<String> files, File inf) {
			this(name, description, changes, files, inf, Set.of(), Map.of());
		}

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
			// alpha 55 (with a real driver disk and the Windows it was installed in): files for the folder of Windows itself
			// ("1:x.ini, 0:"), and files a Windows may do without: the grabber for standard mode (Windows for Workgroups 3.11
			// has none) and the fonts (a Windows in another language has its own, e.g. VGA850.FON) - their lines stay then
			Set<String> toWindows = new java.util.HashSet<>();
			Map<String, String> optional = new java.util.HashMap<>();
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
				optional.put(grab286, "286grabber");
			}
			for (String[] font: new String[][] {{"sysfonts", "fonts.fon"}, {"fixedfonts", "fixedfon.fon"}, {"oemfonts", "oemfonts.fon"}}) {
				String fon = font(own, font[0], resolution);
				if (fon.isEmpty())
					fon = font(windows, font[0], resolution);
				if (!fon.isEmpty()) {
					changes.add(new Change("boot", font[1], fon, false));
					files.add(fon);
					optional.put(fon, font[1]);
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
				if (!copy.isEmpty()) {
					files.add(copy);
					String to = field(wf, 1).strip();
					if (to.endsWith(":")) // "0:" the folder of Windows, "0:system" its folder SYSTEM
						toWindows.add(copy);
				}
				String line = field(wf, 5);
				int weq = line.indexOf('=');
				if (field(wf, 2).equalsIgnoreCase("system.ini") && !field(wf, 3).isEmpty() && (weq > 0))
					changes.add(new Change(field(wf, 3), line.substring(0, weq).strip(), line.substring(weq + 1).strip(), false));
			}
			optional.keySet().removeIf(f0 -> f0.equals(driver) || f0.equals(grab386) || f0.equals(vdd));
			result.add(new Driver(l.substring(0, eq).strip(), description.isEmpty() ? driver: description, changes, new ArrayList<>(files), inf, toWindows, optional));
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
			// alpha 57: the drivers of the Media Control Interface ("[MCI] CD Audio") have their lines in [mci], not in [drivers]
			String section = field(f, 2).strip().toUpperCase(Locale.ROOT).startsWith("[MCI]") ? "mci": "drivers";
			for (String type: field(f, 1).split(","))
				if (!type.isBlank())
					changes.add(new Change(section, type.strip(), driver, false));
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
	/**
	 * alpha 57: the display driver to suggest of those a folder brings, for the assistant that sets up a new Windows; -1 if
	 * the folder has none.
	 */
	public static int suggest(List<Driver> displays, File folder) {
		return suggest(displays, d -> (d.inf() != null) && (folder != null) && folder.equals(d.inf().getParentFile()));
	}

	/**
	 * The display driver to suggest of those that count: one with 256 colours or more if there is any (most games for
	 * Windows 3.x need them), then the resolution nearest to 1024 x 768 from below, then rather 64K colours than 256, then
	 * rather small fonts; -1 if none counts.
	 */
	public static int suggest(List<Driver> displays, java.util.function.Predicate<Driver> counts) {
		int best = -1, bestScore = -1;
		for (int i = 0; i < displays.size(); i++) {
			Driver d = displays.get(i);
			if (!counts.test(d))
				continue;
			String s = d.description().toLowerCase(java.util.Locale.ROOT);
			int colours = s.matches(".*(64k|65k|65535|65536|hi-?colou?r).*") ? 3: s.matches(".*(32768|32k).*") ? 2: s.matches(".*\\b256\\b.*") ? 1: 0;
			int size = s.matches(".*1024\\s*x\\s*768.*") ? 3: s.matches(".*800\\s*x\\s*600.*") ? 2: s.matches(".*640\\s*x\\s*480.*") ? 1: 0;
			int score = (colours > 0 ? 1000: 0) + size * 100 + colours * 10 + (s.matches(".*(\\bsf\\b|small|klein).*") ? 1: 0);
			if (score > bestScore) {
				bestScore = score;
				best = i;
			}
		}
		return best;
	}

	/**
	 * What the descriptions of display drivers for a graphics card of DOSBox (machine=) have in common; null for a machine
	 * the plain VGA driver of Windows is right for, or one DBGL knows no driver of.
	 */
	public static java.util.regex.Pattern card(String machine) {
		String m = machine == null ? "": machine.strip().toLowerCase(java.util.Locale.ROOT);
		String regex = m.startsWith("svga_s3") ? "\\bS3\\b|\\bTrio|\\bViRGE"
				: m.equals("svga_et4000") ? "ET4000|ET4TURBO|Tseng" : m.equals("svga_et3000") ? "ET3000" : m.equals("svga_paradise") ? "Paradise|PVGA": null;
		return regex == null ? null: java.util.regex.Pattern.compile(regex, java.util.regex.Pattern.CASE_INSENSITIVE);
	}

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

	/**
	 * what a driver would do here: the files it needs and where each is, or that it is not there. toExpand: the name of the
	 * file with the packed file DBGL unpacks; packed: packed in another way (only Windows Setup unpacks those)
	 */
	public record Files_(List<File> toCopy, List<String> missing, List<String> packed, java.util.Map<String, File> toExpand, List<String> skipped) {
		/** all there, or to be copied or unpacked from the folder of the setup file */
		public boolean complete() {
			return missing.isEmpty() && packed.isEmpty();
		}
	}

	private static final byte[] SZDD = {'S', 'Z', 'D', 'D', (byte)0x88, (byte)0xF0, 0x27, 0x33};
	/** the size a file may unpack to: a driver of Windows 3.x is far smaller, a damaged file must not fill the memory */
	private static final int EXPAND_LIMIT = 32 * 1024 * 1024;

	/** true for a file packed with COMPRESS.EXE of Microsoft (the "SZDD" kind, as on the disks of Windows 3.x and of drivers) */
	public static boolean isPacked(File f) {
		byte[] head = new byte[SZDD.length];
		try (java.io.InputStream in = java.nio.file.Files.newInputStream(f.toPath())) {
			// alpha 57: also the later way of COMPRESS.EXE ("KWAJ"), as on the disks of Windows 3.11
			return (in.readNBytes(head, 0, head.length) == head.length) && (java.util.Arrays.equals(head, SZDD) || Win3Kwaj.is(head));
		} catch (IOException e) {
			return false;
		}
	}

	/**
	 * alpha 55: a file packed with COMPRESS.EXE (S3TRIO.DR_), unpacked as EXPAND.EXE and Windows Setup do: after the header
	 * (the mark, the kind 'A', the last character of the name, the size) an LZSS stream with a window of 4096 bytes that
	 * starts filled with blanks at 4096-16; a flag byte, then for each of its bits (the lowest first) a byte as it is (1) or
	 * two bytes for a piece of the window (0: position 12 bits, length 4 bits + 3).
	 *
	 * @return the file unpacked
	 * @throws IOException if it is not packed that way or damaged
	 */
	public static byte[] expand(File f) throws IOException {
		byte[] in = java.nio.file.Files.readAllBytes(f.toPath());
		if (Win3Kwaj.is(in)) {
			byte[] unpacked = Win3Kwaj.expand(in, f.getName());
			// a program or driver file starts with "MZ": anything else is not what Windows could load
			String n = f.getName().toUpperCase(Locale.ROOT);
			if ((n.matches(".*\\.(DR_|DL_|EX_|38_|DRV|DLL|EXE|386)")) && ((unpacked.length < 2) || (unpacked[0] != 'M') || (unpacked[1] != 'Z')))
				throw new IOException("unpacked wrongly (KWAJ): " + f.getName());
			return unpacked;
		}
		if ((in.length < 14) || !java.util.Arrays.equals(java.util.Arrays.copyOf(in, SZDD.length), SZDD) || (in[8] != 'A'))
			throw new IOException("not packed with COMPRESS.EXE (SZDD): " + f.getName());
		long size = (in[10] & 0xFFL) | ((in[11] & 0xFFL) << 8) | ((in[12] & 0xFFL) << 16) | ((in[13] & 0xFFL) << 24);
		if (size > EXPAND_LIMIT)
			throw new IOException("too large to unpack: " + f.getName());
		byte[] out = new byte[(int)size], window = new byte[4096];
		java.util.Arrays.fill(window, (byte)' ');
		int pos = 4096 - 16, o = 0, i = 14;
		while ((o < out.length) && (i < in.length)) {
			int flags = in[i++] & 0xFF;
			for (int bit = 0; (bit < 8) && (o < out.length) && (i < in.length); bit++) {
				if ((flags & (1 << bit)) != 0) {
					out[o++] = window[pos] = in[i++];
					pos = (pos + 1) & 0xFFF;
				} else {
					if (i + 1 >= in.length)
						throw new IOException("damaged: " + f.getName());
					int from = (in[i] & 0xFF) | ((in[i + 1] & 0xF0) << 4), length = (in[i + 1] & 0x0F) + 3;
					i += 2;
					for (int n = 0; (n < length) && (o < out.length); n++) {
						out[o++] = window[pos] = window[(from + n) & 0xFFF];
						pos = (pos + 1) & 0xFFF;
					}
				}
			}
		}
		if (o != out.length)
			throw new IOException("damaged (ends too early): " + f.getName());
		return out;
	}

	/**
	 * the files of the driver: in a folder SYSTEM of Windows (nothing to do), next to the setup file (toCopy), there packed
	 * (S3.DR_: toExpand, or packed if in a way DBGL does not unpack) or nowhere (missing)
	 */
	public static Files_ files(Driver driver, List<File> systemFolders) {
		return files(driver, systemFolders, List.of());
	}

	/**
	 * @param windowsFolders the folders of Windows itself (and its overlay): where the files for it are looked for
	 * @return skipped: files not there that this Windows does without (see displays); their lines of SYSTEM.INI stay
	 */
	public static Files_ files(Driver driver, List<File> systemFolders, List<File> windowsFolders) {
		return files(driver, systemFolders, windowsFolders, List.of());
	}

	/**
	 * @param more further folders to take the files from if they are not next to the setup file: the files of the disks of
	 *             Windows (C:\\INSTALL), for the drivers its own SETUP.INF lists
	 */
	public static Files_ files(Driver driver, List<File> systemFolders, List<File> windowsFolders, List<File> more) {
		List<File> toCopy = new ArrayList<>();
		List<String> missing = new ArrayList<>(), packed = new ArrayList<>(), skipped = new ArrayList<>();
		java.util.Map<String, File> toExpand = new java.util.LinkedHashMap<>();
		File source = driver.inf() == null ? null: driver.inf().getAbsoluteFile().getParentFile();
		for (String name: driver.files()) {
			if ((driver.toWindows().contains(name) ? windowsFolders: systemFolders).stream().anyMatch(s -> Win3x.file(s, name) != null))
				continue;
			File there = source == null ? null: Win3x.file(source, name);
			if (there != null) {
				// alpha 57: some driver disks pack their files without changing the name (the ET4000 driver): copied as they
				// are, Windows would not start
				if (isPacked(there))
					toExpand.put(name.toUpperCase(Locale.ROOT), there);
				else
					toCopy.add(there);
				continue;
			}
			File asPacked = (source == null) || name.isEmpty() ? null: Win3x.file(source, name.substring(0, name.length() - 1) + "_");
			for (File m: more) {
				if ((asPacked != null) || name.isEmpty())
					break;
				File plain = Win3x.file(m, name);
				if ((plain != null) && !isPacked(plain)) {
					toCopy.add(plain);
					break;
				}
				asPacked = plain != null ? plain: Win3x.file(m, name.substring(0, name.length() - 1) + "_");
			}
			if (toCopy.stream().anyMatch(x -> x.getName().equalsIgnoreCase(name)))
				continue;
			if ((asPacked != null) && isPacked(asPacked))
				toExpand.put(name.toUpperCase(Locale.ROOT), asPacked);
			else if ((asPacked == null) && driver.optional().containsKey(name))
				skipped.add(name.toUpperCase(Locale.ROOT));
			else
				(asPacked != null ? packed: missing).add(name.toUpperCase(Locale.ROOT));
		}
		return new Files_(toCopy, missing, packed, toExpand, skipped);
	}

	/** the lines of the driver for SYSTEM.INI, without those of the files skipped (what Windows has there stays) */
	public static List<Change> changes(Driver driver, Files_ files) {
		Set<String> keys = new java.util.HashSet<>();
		for (String s: files.skipped())
			keys.add(String.valueOf(driver.optional().get(s.toLowerCase(Locale.ROOT))));
		return driver.changes().stream().filter(c -> !(c.section().equalsIgnoreCase("boot") && keys.contains(c.key()))).toList();
	}
}
