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
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.dbgl.util.Win3Drivers.Change;


/**
 * alpha 57: what the assistant for a new Windows 3.x takes besides the disks of Windows: the drivers for the display and the
 * sound, the joystick driver and the runtime programs many games need (Video for Windows, WinG, Win32s, QuickTime). DBGL
 * brings none of them along and downloads none: the user points at folders or at the archives as downloaded, and DBGL tells
 * by their files what they are, and by their SHA-256 whether an archive is one of those the guide recommends.
 */
public final class Win3Extras {

	private Win3Extras() {
	}

	public enum Kind {
		DISPLAY, SOUND, JOYSTICK, VFW, WING, WIN32S, QUICKTIME
	}

	/** an archive the guide recommends: its name as downloaded, its SHA-256, what it is */
	public record Known(String file, String sha256, Kind kind, String folder, String machine) {
		Known(String file, String sha256, Kind kind) {
			this(file, sha256, kind, null, null);
		}
	}

	public static final List<Known> KNOWN = List.of(new Known("s3drivers.zip", "40c0172d9f727bcfe0e6388e59bd15786d26a3712672291ee2b85657ea317318", Kind.DISPLAY, "DRIVERS/VIDEO", "svga_s3"),
		// display drivers for the other graphics cards of DOSBox: with the folder they get and the machine they are for
		new Known("paradise.zip", "67d392ec7a8ea1ef8ce5608377f30934f0829c239fb97c57b09a6858a1821bfe", Kind.DISPLAY, "DRIVERS/PARADISE", "svga_paradise"),
		new Known("ET40001.zip", "7fef5a4faa9095cc97fcfe704aecdd8962d90eb80ee4de3cd33713dae8e023ba", Kind.DISPLAY, "DRIVERS/ET4000", "svga_et4000"),
		new Known("SB16W3x.zip", "fc860c8da651f3bfd54100fac2ac52b12ec19c6f3b28a82c3f389a1db7550473", Kind.SOUND),
		new Known("IBMJOY.zip", "fd37bccce006e5ef9ca43eaa9f959e227cb0ae524ef857e15bb2e49868a20487", Kind.JOYSTICK),
		new Known("VFW11E.zip", "0f850efa3735e6e8dc83e68b4b9f2e6dd16471bd831cd0add66eb2fda3faaf5b", Kind.VFW),
		new Known("WinG.zip", "180dfba3886ca6ca67f8d345ff61fc88b2403171279048345690b46a8aae6bb8", Kind.WING),
		new Known("Win32s.zip", "70d9503719a0b0a55da3ce5bb9b02b8c630b63a8fd1f1a72d4fac51dfd36bd3a", Kind.WIN32S),
		new Known("qteasy16.exe", "48d3c9c3526e2e5f4a52cd4e42fc78b92d75e1b8681758f774283fc7331c2dfd", Kind.QUICKTIME));

	private static final long MAX_ARCHIVE = 64L * 1024 * 1024, MAX_TOTAL = 96L * 1024 * 1024;
	private static final int MAX_FILES = 3000;

	/**
	 * Something found: what it is, the folder or archive it is in, whether it is an archive, whether DBGL knows the archive by
	 * its SHA-256, and whether DBGL can read it (a known archive that is no ZIP file has to be unpacked by the user).
	 */
	public record Found(Kind kind, File source, boolean archive, boolean recognized, boolean readable) {
	}

	/** the programs by their names (they are names of products, the same in every language); null for the drivers */
	public static String title(Kind kind) {
		return switch (kind) {
			case VFW -> "Video for Windows";
			case WING -> "WinG";
			case WIN32S -> "Win32s";
			case QUICKTIME -> "QuickTime";
			default -> null;
		};
	}

	/** the folder on the new drive C, below DRIVERS (the drivers) or TOOLS (the programs) */
	public static String folder(Kind kind) {
		return switch (kind) {
			case DISPLAY -> "DRIVERS/VIDEO";
			case SOUND -> "DRIVERS/SOUND";
			case JOYSTICK -> "DRIVERS/IBMJOY";
			case VFW -> "TOOLS/VFW";
			case WING -> "TOOLS/WING";
			case WIN32S -> "TOOLS/WIN32S";
			case QUICKTIME -> "TOOLS/QT";
		};
	}

	/** the file that tells where in a folder tree the thing is: the setup program, or the setup file of a driver */
	public static String marker(Kind kind) {
		return switch (kind) {
			case DISPLAY, JOYSTICK -> "OEMSETUP.INF";
			case SOUND -> "INSTALL.EXE";
			case VFW, WIN32S -> "SETUP.EXE";
			case WING -> "WSETUP.EXE";
			case QUICKTIME -> "QTINSTAL.EXE";
		};
	}

	/** what the drivers window lists as installed or not, in the order the assistant sets them up */
	public static final List<Kind> PROGRAMS = List.of(Kind.VFW, Kind.JOYSTICK, Kind.WING, Kind.WIN32S, Kind.QUICKTIME);

	/** whether this Windows has it: the programs by a file in its folder SYSTEM, the joystick driver by its line in SYSTEM.INI */
	public static boolean installed(Kind kind, File windows) {
		if (kind == Kind.JOYSTICK)
			return java.util.regex.Pattern.compile("(?im)^[ \\t]*joystick[ \\t]*=[ \\t]*\\S").matcher(section(systemIni(windows), "drivers")).find();
		String name = installedFile(kind);
		File system = Win3x.folder(windows, "SYSTEM");
		return (name != null) && (system != null) && (Win3x.file(system, name) != null);
	}

	/**
	 * The version a program or driver file of Windows names for itself ("FileVersion" of its version resource, as text of one
	 * byte or of two bytes a character); "" if it names none.
	 */
	public static String fileVersion(File file) {
		try {
			if ((file == null) || !file.isFile() || (file.length() > 16L * 1024 * 1024))
				return "";
			return fileVersion(Files.readAllBytes(file.toPath()));
		} catch (IOException e) {
			return "";
		}
	}

	public static String fileVersion(byte[] data) {
		String text = new String(data, java.nio.charset.StandardCharsets.ISO_8859_1);
		for (String key: new String[] {"FileVersion\0", "F\0i\0l\0e\0V\0e\0r\0s\0i\0o\0n\0\0\0"}) {
			boolean wide = key.length() > 12;
			for (int at = text.indexOf(key); at >= 0; at = text.indexOf(key, at + 1)) {
				int i = at + key.length();
				while ((i < text.length()) && (text.charAt(i) == 0) && (i < at + key.length() + 8))
					i++;
				StringBuilder sb = new StringBuilder();
				for (; (i < text.length()) && (text.charAt(i) != 0) && (sb.length() < 24); i += wide ? 2: 1)
					sb.append(text.charAt(i));
				String v = sb.toString().strip();
				if (v.matches("[0-9][0-9A-Za-z .,()-]{0,22}"))
					return v.replaceAll("\\s*,\\s*", ".");
			}
		}
		return "";
	}

	/** the version of what is installed: of its file in the folder SYSTEM; "" if not installed or the file names none */
	public static String installedVersion(Kind kind, File windows) {
		String name = kind == Kind.JOYSTICK ? "IBMJOY.DRV": installedFile(kind);
		File system = Win3x.folder(windows, "SYSTEM");
		return (name == null) || (system == null) ? "": fileVersion(Win3x.file(system, name));
	}

	/**
	 * Whether this Windows is version 3.0: its folder SYSTEM has USER.EXE but not VER.DLL, which every Windows since 3.1 has
	 * there. Drivers and programs for 3.1 mostly keep a Windows 3.0 from starting.
	 */
	public static boolean windows30(File windows) {
		File system = Win3x.folder(windows, "SYSTEM");
		return (system != null) && (Win3x.file(system, "USER.EXE") != null) && (Win3x.file(system, "VER.DLL") == null);
	}

	/** the driver for audio CDs: its line in SYSTEM.INI and its file MCICDA.DRV in the folder SYSTEM (a line alone plays nothing) */
	public static boolean cdAudioInstalled(File windows) {
		File system = Win3x.folder(windows, "SYSTEM");
		return hasCdAudio(systemIni(windows)) && (system != null) && (Win3x.file(system, "MCICDA.DRV") != null);
	}

	/** the graphics card of DOSBox (machine=) a display driver is for by its description, null if DBGL cannot tell */
	public static String machineOf(String description) {
		for (String m: new String[] {"svga_s3", "svga_et4000", "svga_paradise"})
			if (Win3Inf.card(m).matcher(description).find())
				return m;
		return null;
	}

	private static String systemIni(File windows) {
		File f = Win3x.file(windows, "SYSTEM.INI");
		try {
			return f == null ? "": new String(Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.ISO_8859_1);
		} catch (IOException e) {
			return "";
		}
	}

	/** a file in the folder SYSTEM of Windows that is there once the program is installed; null where DBGL knows none */
	public static String installedFile(Kind kind) {
		return switch (kind) {
			case VFW -> "MSVIDEO.DLL";
			case WING -> "WING.DLL";
			case WIN32S -> "W32SYS.DLL";
			case QUICKTIME -> "MCIQTW.DRV";
			default -> null;
		};
	}

	/** what the files of one folder are (their names, any case), null if nothing DBGL knows */
	public static Kind kindOf(Set<String> names) {
		Set<String> n = new TreeSet<>();
		for (String s: names)
			n.add(s.toUpperCase(Locale.ROOT));
		if (n.contains("QTINSTAL.EXE"))
			return Kind.QUICKTIME;
		if (n.contains("WSETUP.EXE") && (n.contains("WING.DL_") || n.contains("WING.DLL")))
			return Kind.WING;
		if (n.contains("SETUP.EXE") && n.contains("W32S.386"))
			return Kind.WIN32S;
		if (n.contains("SETUP.EXE") && (n.contains("MSVIDEO.DL_") || n.contains("MSVIDEO.DLL")))
			return Kind.VFW;
		if (n.contains("IBMJOY.DRV") && n.contains("OEMSETUP.INF"))
			return Kind.JOYSTICK;
		if (n.contains("INSTALL.EXE") && n.contains("INSTALL.PVL"))
			return Kind.SOUND;
		if (n.contains("OEMSETUP.INF") && n.stream().anyMatch(x -> x.endsWith(".DRV") || x.endsWith(".DR_")))
			return Kind.DISPLAY;
		return null;
	}

	public static String sha256(File file) throws IOException {
		try (InputStream in = Files.newInputStream(file.toPath())) {
			java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
			byte[] buffer = new byte[1 << 16];
			for (int n; (n = in.read(buffer)) > 0;)
				md.update(buffer, 0, n);
			return java.util.HexFormat.of().formatHex(md.digest());
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IOException(e);
		}
	}

	/** the recommended archive this file is, by its SHA-256 (its name counts for nothing); null if none */
	public static Known known(File file) {
		if ((file == null) || !file.isFile() || (file.length() > MAX_ARCHIVE))
			return null;
		try {
			// each file is read once: asked again (which card, which folder), the answer is kept while the file is unchanged
			String key = file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
			String sha;
			synchronized (HASHES) {
				sha = HASHES.get(key);
			}
			if (sha == null) {
				sha = sha256(file);
				synchronized (HASHES) {
					if (HASHES.size() > 200)
						HASHES.clear();
					HASHES.put(key, sha);
				}
			}
			String found = sha;
			return KNOWN.stream().filter(k -> k.sha256().equals(found)).findFirst().orElse(null);
		} catch (IOException e) {
			return null;
		}
	}

	private static final Map<String, String> HASHES = new java.util.HashMap<>();

	/** the files of an archive by folder ("" the top one): their names without the path; null if it is no ZIP file DBGL can read */
	static Map<String, Set<String>> names(File archive) {
		if ((archive == null) || !archive.isFile() || (archive.length() > MAX_ARCHIVE))
			return null;
		Map<String, Set<String>> result = new LinkedHashMap<>();
		Map<String, String> spelled = new java.util.HashMap<>(); // (alpha 58: "Disk1" and "DISK1" are one folder, as when unpacked)
		try (ZipFile zip = new ZipFile(archive)) {
			int n = 0;
			for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements();) {
				ZipEntry entry = e.nextElement();
				if (entry.isDirectory() || (++n > MAX_FILES))
					continue;
				String name = entry.getName().replace('\\', '/');
				int slash = name.lastIndexOf('/');
				String folder = slash < 0 ? "": name.substring(0, slash);
				folder = spelled.computeIfAbsent(folder.toUpperCase(Locale.ROOT), k -> name.substring(0, Math.max(slash, 0)));
				result.computeIfAbsent(folder, k -> new TreeSet<>()).add(name.substring(slash + 1));
			}
			return result;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	private static boolean archiveName(File f) {
		String n = f.getName().toLowerCase(Locale.ROOT);
		return f.isFile() && (n.endsWith(".zip") || n.endsWith(".exe"));
	}

	/**
	 * What a folder or an archive is: by its own files, else by those of a folder in it (two levels down at most); null if
	 * nothing DBGL knows. An archive DBGL knows by its SHA-256 is what the list says, also if DBGL cannot read it.
	 */
	public static Found inspect(File chosen) {
		if (chosen == null)
			return null;
		if (chosen.isDirectory()) {
			Kind kind = inFolder(chosen, 0);
			return kind == null ? null: new Found(kind, chosen, false, false, true);
		}
		if (!archiveName(chosen))
			return null;
		// read as an archive first: that is quick, and a folder of downloads may hold many large programs that are none
		Map<String, Set<String>> names = names(chosen);
		Known known = (names != null) || chosen.getName().toLowerCase(Locale.ROOT).endsWith(".zip") || KNOWN.stream().anyMatch(k -> k.file().equalsIgnoreCase(chosen.getName()))
				? known(chosen): null;
		if (names == null)
			return known == null ? null: new Found(known.kind(), chosen, true, true, false);
		Kind kind = null;
		for (Set<String> folder: names.values())
			if (kind == null)
				kind = kindOf(folder);
		if ((kind == null) && (known == null))
			return null;
		return new Found(known != null ? known.kind(): kind, chosen, true, known != null, kind != null);
	}

	private static Kind inFolder(File dir, int depth) {
		File[] all = dir.listFiles();
		if (all == null)
			return null;
		Set<String> names = new TreeSet<>();
		for (File f: all)
			if (f.isFile())
				names.add(f.getName());
		Kind kind = kindOf(names);
		if ((kind != null) || (depth >= 2))
			return kind;
		java.util.Arrays.sort(all, Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
		for (File f: all)
			if (f.isDirectory() && ((kind = inFolder(f, depth + 1)) != null))
				return kind;
		return null;
	}

	/**
	 * All a folder holds, one of each kind: the folder itself, the folders in it and the archives in it (.zip, .exe). Of two of
	 * a kind the one DBGL knows by its SHA-256 stays, else a folder rather than an archive, else the first by name.
	 */
	public static List<Found> scan(File folder) {
		Map<Kind, Found> result = new java.util.EnumMap<>(Kind.class);
		List<Found> displays = new ArrayList<>(); // all of them: a Windows can have the drivers of several graphics cards to choose from
		if ((folder == null) || !folder.isDirectory())
			return List.of();
		File[] all = folder.listFiles();
		if (all == null)
			return List.of();
		Set<String> own = new TreeSet<>();
		for (File f: all)
			if (f.isFile())
				own.add(f.getName());
		Kind self = kindOf(own);
		if (self == Kind.DISPLAY)
			displays.add(new Found(self, folder, false, false, true));
		else if (self != null)
			result.put(self, new Found(self, folder, false, false, true));
		java.util.Arrays.sort(all, Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
		for (File f: all) {
			Found found = f.isDirectory() || archiveName(f) ? inspect(f): null;
			if (found == null)
				continue;
			if (found.kind() == Kind.DISPLAY) {
				if (found.readable())
					displays.add(found);
				continue;
			}
			Found was = result.get(found.kind());
			if ((was == null) || (rank(found) > rank(was)))
				result.put(found.kind(), found);
		}
		displays.sort(Comparator.comparing((Found f) -> -rank(f)));
		List<Found> list = new ArrayList<>(displays);
		list.addAll(result.values());
		return list;
	}

	/**
	 * The folder on the new drive C for a display driver: the one of the archive DBGL knows, else DRIVERS/VIDEO for the first
	 * and DRIVERS/VIDEO2, ... for further ones.
	 */
	public static String displayFolder(Found found, int nth) {
		Known known = found.archive() ? known(found.source()): null;
		return (known != null) && (known.folder() != null) ? known.folder(): nth == 0 ? "DRIVERS/VIDEO": "DRIVERS/VIDEO" + (nth + 1);
	}

	/**
	 * The graphics card of DOSBox (machine=) a display driver is for: the one of the archive DBGL knows, else svga_s3 if its
	 * setup file names S3 cards; null if DBGL cannot tell.
	 */
	public static String machine(Found found) {
		Known known = found.archive() ? known(found.source()): null;
		if (known != null)
			return known.machine();
		return java.util.regex.Pattern.compile("(?i)\\bS3\\b|\\bTrio|\\bViRGE").matcher(setupFile(found)).find() ? "svga_s3": null;
	}

	/** OEMSETUP.INF of a display driver, from its folder or its archive; "" if it cannot be read */
	private static String setupFile(Found found) {
		try {
			if (!found.archive()) {
				File dir = holding(found.source(), "OEMSETUP.INF", 0), inf = dir == null ? null: Win3x.file(dir, "OEMSETUP.INF");
				return (inf == null) || (inf.length() > 1024 * 1024) ? "": new String(Files.readAllBytes(inf.toPath()), java.nio.charset.StandardCharsets.ISO_8859_1);
			}
			try (ZipFile zip = new ZipFile(found.source())) {
				for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements();) {
					ZipEntry entry = e.nextElement();
					String name = entry.getName().replace('\\', '/');
					if (!entry.isDirectory() && name.substring(name.lastIndexOf('/') + 1).equalsIgnoreCase("OEMSETUP.INF"))
						try (InputStream in = zip.getInputStream(entry)) {
							return new String(in.readNBytes(1024 * 1024), java.nio.charset.StandardCharsets.ISO_8859_1);
						}
				}
			}
		} catch (IOException | RuntimeException e) {
			// as not readable
		}
		return "";
	}

	private static int rank(Found f) {
		return !f.readable() ? 0: f.recognized() ? 3: f.archive() ? 1: 2;
	}

	/**
	 * The folder or the archive into the target folder (made new), then the folder in it that holds the marker file of the
	 * kind: what DOSBox has to see. Names of an archive are taken part by part, never outside the target.
	 *
	 * @return the folder with the marker file, null if there is none after all
	 */
	public static File place(Found found, File target) throws IOException {
		if (!found.readable())
			throw new IOException("not a ZIP file: " + found.source().getName());
		Files.createDirectories(target.toPath());
		if (found.archive())
			unpack(found.source(), target);
		else
			copy(found.source(), target);
		return holding(target, marker(found.kind()), 0);
	}

	private static void copy(File from, File to) throws IOException {
		long[] sum = new long[2];
		try (java.util.stream.Stream<java.nio.file.Path> walk = Files.walk(from.toPath(), 6)) {
			walk.filter(Files::isRegularFile).forEach(p -> {
				sum[0]++;
				sum[1] += p.toFile().length();
			});
		}
		if ((sum[0] > MAX_FILES) || (sum[1] > MAX_TOTAL)) // a driver or a program, not a whole drive chosen by mistake
			throw new IOException("too many or too large files: " + from.getPath());
		org.apache.commons.io.FileUtils.copyDirectory(from, to);
	}

	/** where a file of an archive goes below the target, null if its name is none DBGL writes (it is left out) */
	private static File safeTarget(File target, String name) {
		File out = target;
		for (String part: name.replace('\\', '/').split("/")) {
			if (part.isEmpty() || part.equals("."))
				continue;
			if (!part.matches("[A-Za-z0-9!#$%&'()@^_`{}~+,;=\\[\\] .\\-]{1,64}") || part.matches("\\.+") || part.endsWith(".") || part.endsWith(" ")
					|| part.toUpperCase(Locale.ROOT).matches("(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?")) // (a device on Windows, not a file)
				return null;
			out = child(out, part);
		}
		return out.equals(target) ? null: out;
	}

	/**
	 * alpha 58: the file or folder of that name in the folder, also if it is there in other capitals - an archive may name
	 * one folder "Disk1" and "DISK1". Windows and macOS put both into one; Linux made two of them, and a setup then missed
	 * a part of its files.
	 */
	private static File child(File folder, String name) {
		File plain = new File(folder, name);
		if (plain.exists())
			return plain;
		String[] there = folder.list();
		if (there != null)
			for (String t: there)
				if (t.equalsIgnoreCase(name))
					return new File(folder, t);
		return plain;
	}

	/** how many files of the archive are left out when it is unpacked, for their names (0 also for what is no archive) */
	public static int skipped(File archive) {
		if ((archive == null) || !archive.isFile() || (archive.length() > MAX_ARCHIVE))
			return 0;
		File root = new File("x");
		int n = 0;
		try (ZipFile zip = new ZipFile(archive)) {
			for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements();) {
				ZipEntry entry = e.nextElement();
				if (!entry.isDirectory() && (safeTarget(root, entry.getName()) == null))
					n++;
			}
		} catch (IOException | RuntimeException e) {
			return 0;
		}
		return n;
	}

	private static void unpack(File archive, File target) throws IOException {
		try (ZipFile zip = new ZipFile(archive)) {
			int n = 0;
			long total = 0;
			for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements();) {
				ZipEntry entry = e.nextElement();
				if (entry.isDirectory())
					continue;
				File out = safeTarget(target, entry.getName());
				if (out == null)
					continue;
				if (++n > MAX_FILES)
					throw new IOException("too many files in " + archive.getName());
				Files.createDirectories(out.getParentFile().toPath());
				try (InputStream in = zip.getInputStream(entry)) {
					byte[] data = in.readNBytes((int)Math.min(Integer.MAX_VALUE - 8, MAX_TOTAL - total + 1));
					total += data.length;
					if (total > MAX_TOTAL)
						throw new IOException("too large: " + archive.getName());
					Files.write(out.toPath(), data);
				}
			}
		}
	}

	/** the folder nearest to the top that has the file (any case), null if none down to three levels */
	public static File holding(File dir, String name, int depth) {
		File[] all = dir.listFiles();
		if (all == null)
			return null;
		for (File f: all)
			if (f.isFile() && f.getName().equalsIgnoreCase(name))
				return dir;
		if (depth >= 3)
			return null;
		java.util.Arrays.sort(all, Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
		for (File f: all) {
			File in = f.isDirectory() ? holding(f, name, depth + 1): null;
			if (in != null)
				return in;
		}
		return null;
	}

	/** a folder of the new drive C as DOSBox names it: C:\TOOLS\VFW; null if a name in it is none of DOS (8.3) */
	public static String dosPath(File drive, File file) {
		String rel = drive.toPath().relativize(file.toPath()).toString().replace('\\', '/');
		StringBuilder sb = new StringBuilder("C:");
		for (String part: rel.split("/")) {
			if (!part.matches("[A-Za-z0-9!#$%&'()@^_`{}~\\-]{1,8}(\\.[A-Za-z0-9!#$%&'()@^_`{}~\\-]{1,3})?"))
				return null;
			sb.append('\\').append(part.toUpperCase(Locale.ROOT));
		}
		return sb.toString();
	}

	/**
	 * The joystick driver of IBM as the Control Panel enters it (Drivers, Add, "Driver for Joystick", one or two joysticks with
	 * two axes): SYSTEM.INI, then CONTROL.INI. Its file IBMJOY.DRV has to be in the folder SYSTEM.
	 */
	public static String joystickSystem(String systemIni) {
		return Win3Drivers.apply(systemIni, List.of(new Change("drivers", "joystick", "ibmjoy.drv", false), new Change("ibmjoy.drv", "Axes", "2", false)));
	}

	public static String joystickControl(String controlIni) {
		return Win3Drivers.apply(controlIni, List.of(new Change("drivers.desc", "ibmjoy.drv", "Driver for Joystick", false),
			new Change("Userinstallable.drivers", "joystick", "ibmjoy.drv", false), new Change("related.desc", "joystick", "", false)));
	}

	/** whether SYSTEM.INI has the driver that plays audio CDs ([mci] CDAudio=mcicda.drv; Windows Setup enters it in most versions) */
	public static boolean hasCdAudio(String systemIni) {
		return java.util.regex.Pattern.compile("(?im)^[ \\t]*cdaudio[ \\t]*=[ \\t]*\\S").matcher(section(systemIni, "mci")).find();
	}

	public static String cdAudio(String systemIni) {
		return Win3Drivers.apply(systemIni, List.of(new Change("mci", "CDAudio", "mcicda.drv", false)));
	}

	private static String section(String ini, String name) {
		StringBuilder sb = new StringBuilder();
		boolean in = false;
		for (String line: ini.split("\r?\n")) {
			String t = line.strip();
			if (t.startsWith("[") && t.endsWith("]"))
				in = t.substring(1, t.length() - 1).strip().equalsIgnoreCase(name);
			else if (in)
				sb.append(line).append('\n');
		}
		return sb.toString();
	}
}
