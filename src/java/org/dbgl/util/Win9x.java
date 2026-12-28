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
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.conf.mount.ImageMount;
import org.dbgl.model.conf.mount.Mount;
import org.dbgl.util.ProfileChecks.Problem;
import org.dbgl.util.fat.BlockDevice;
import org.dbgl.util.fat.FatFileSystem;
import org.dbgl.util.fat.FatLfnDirectory;
import org.dbgl.util.fat.FatLfnDirectoryEntry;


/**
 * Alpha 53: Windows 95/98 in the hard disk image a profile boots ("imgmount 2 ...img", "boot -l C"), read through the FAT
 * reader of DBGL without changing anything: the shortcuts (.LNK) of its Start menu, those of its startup folder, and "run=" and
 * "load=" of its WIN.INI. A shortcut that points to a missing program on drive C: is told as well.
 */
public final class Win9x {

	/** a shortcut: its name (the file name without .LNK), the folder it is in, and the program it starts ("C:\...\X.EXE") */
	public record Shortcut(String name, String folder, String target, boolean startup) {
	}

	/** what was found in the image */
	public record Report(File image, List<Shortcut> shortcuts, List<String> run) {
	}

	/** the names of the startup folder in the languages of Windows */
	static final Set<String> STARTUP = Set.of("autostart", "startup", "démarrage", "inicio", "esecuzione automatica", "opstarten", "uppstart", "käynnistys", "autostart-gruppe",
		"autorun", "автозагрузка");
	/** folders of Windows with shortcuts that are no programs (recent documents, the network, "Send To") or that are big */
	static final Set<String> SKIP = Set.of("system", "system32", "fonts", "inf", "help", "temp", "command", "sysbckup", "cursors", "media", "recent", "zuletzt verwendet", "sendto",
		"senden an", "nethood", "netzwerkumgebung", "favorites", "favoriten", "history", "verlauf", "cookies", "temporary internet files", "pif", "options", "applog", "catroot",
		"java", "driver cache", "spool", "msapps", "twain_32", "web", "shellnew");
	/** parts of a target that are programs of Windows itself */
	static final String[] WINDOWS_OWN = {"\\zubeh", "\\accessories", "\\internet explorer", "\\windows messaging", "\\microsoft exchange", "\\online services", "\\online-dienste",
		"\\outlook express", "\\netmeeting", "\\windows media player", "\\plus!", "\\access~1", "\\online~1", "\\icw-in~1", "\\internet connection wizard",
		"\\zubeh~1"};

	private Win9x() {
	}

	/** the hard disk images of a profile that boots (the files of "imgmount ... -t hdd", or of drive 2, 3 or C) */
	public static List<File> hddImages(List<Mount> mounts) {
		List<File> result = new ArrayList<>();
		for (Mount m: mounts) {
			if (!(m instanceof ImageMount im) || m.isUnmounted())
				continue;
			String as = StringUtils.defaultString(m.getMountAs()).toLowerCase(Locale.ROOT);
			char d = m.getDrive();
			if (as.equals("hdd") || (d == '2') || (d == '3') || (Character.toUpperCase(d) == 'C'))
				for (File f: im.getCanonicalImgPaths())
					// alpha 58: also a fixed VHD (the plain disk with 512 bytes after it), as "Set up Windows 95/98" creates it
					if (f.isFile() && (FilesUtils.isFatImage(f.getName()) || Win9xSetup.isFixedVhd(f)))
						result.add(f);
					// the file of a game holds only its differences: read together with the Windows it is built on (VhdDisk)
					else if (f.isFile() && Win9xSetup.isDiffVhd(f))
						result.add(f);
		}
		return result;
	}

	/** Windows 95/98 in this image: its shortcuts and WIN.INI; null if the image has no Windows 9x (no WINDOWS\SYSTEM\VMM32.VXD) */
	public static Report read(File image) {
		// alpha 55: an image looked into is remembered while it stays as it is (size and time): a big one takes seconds, and
		// the profile editor, "Check profiles" and the check before a start all ask
		String key = image.getPath() + '|' + image.length() + '|' + image.lastModified();
		java.util.Optional<Report> seen = SEEN.get(key);
		if (seen == null) {
			seen = java.util.Optional.ofNullable(readNow(image));
			if (SEEN.size() >= 32)
				SEEN.clear();
			SEEN.put(key, seen);
		}
		return seen.orElse(null);
	}

	private static final java.util.Map<String, java.util.Optional<Report>> SEEN = new java.util.concurrent.ConcurrentHashMap<>();

	private static Report readNow(File image) {
		try (Closer device = new Closer(org.dbgl.util.fat.VhdDisk.open(image))) { // alpha 58: also the file of a game, with the Windows it is built on
			FatLfnDirectory root = new FatFileSystem(device.device_).getRoot();
			String winDir = windowsDir(root);
			FatLfnDirectoryEntry win = find(root, winDir);
			if ((win == null) || !win.isDirectory())
				return null;
			FatLfnDirectoryEntry system = find(win.getDirectory(), "SYSTEM");
			if ((system == null) || !system.isDirectory() || (find(system.getDirectory(), "VMM32.VXD") == null))
				return null;
			List<Shortcut> shortcuts = new ArrayList<>();
			collect(win.getDirectory(), "", 0, false, shortcuts);
			List<String> run = new ArrayList<>();
			FatLfnDirectoryEntry winIni = find(win.getDirectory(), "WIN.INI");
			if ((winIni != null) && winIni.isFile()) {
				String text = new String(winIni.read(256 * 1024), Charset.forName("windows-1252"));
				String section = "";
				for (String raw: text.split("\\R")) {
					String l = raw.strip();
					if (l.startsWith("[") && l.endsWith("]"))
						section = l.substring(1, l.length() - 1).strip().toLowerCase(Locale.ROOT);
					else if (section.equals("windows") && (l.toLowerCase(Locale.ROOT).startsWith("run=") || l.toLowerCase(Locale.ROOT).startsWith("load=")))
						for (String s: l.substring(l.indexOf('=') + 1).split("[\\s,]+"))
							if (!s.isBlank())
								run.add(s);
				}
			}
			return new Report(image, shortcuts, run);
		} catch (IOException | RuntimeException e) {
			return null; // no FAT, damaged, or a partition DBGL cannot read: nothing to tell
		}
	}

	/** closes the device of an image */
	private static final class Closer implements AutoCloseable {
		private final BlockDevice device_;

		Closer(BlockDevice device) {
			device_ = device;
		}

		@Override
		public void close() throws IOException {
			device_.close();
		}
	}

	/** the folder of Windows: "WinDir=" in [Paths] of MSDOS.SYS (C:\WINDOWS when it is not set) */
	static String windowsDir(FatLfnDirectory root) throws IOException {
		FatLfnDirectoryEntry msdos = find(root, "MSDOS.SYS");
		if ((msdos != null) && msdos.isFile() && (msdos.getLength() < 64 * 1024)) {
			for (String raw: new String(msdos.read(64 * 1024), Charset.forName("windows-1252")).split("\\R")) {
				String l = raw.strip();
				if (l.toLowerCase(Locale.ROOT).startsWith("windir=")) {
					String dir = l.substring(7).strip();
					if ((dir.length() > 3) && (dir.charAt(1) == ':'))
						return dir.substring(3);
				}
			}
		}
		return "WINDOWS";
	}

	/** an entry of a directory, its long or short name in any case */
	public static FatLfnDirectoryEntry find(FatLfnDirectory dir, String name) {
		for (Iterator<FatLfnDirectoryEntry> it = dir.iterator(); it.hasNext();) {
			FatLfnDirectoryEntry e = it.next();
			if (e.isDeleted())
				continue;
			if (e.getName().equalsIgnoreCase(name) || shortName(e).equalsIgnoreCase(name))
				return e;
		}
		return null;
	}

	static String shortName(FatLfnDirectoryEntry e) {
		String n = e.getShortNameAsString();
		return n.length() > 8 ? (n.substring(0, 8).trim() + '.' + n.substring(8).trim()): n.trim();
	}

	/** the shortcuts below a folder of Windows (at most 6 folders deep), the startup folder marked */
	private static void collect(FatLfnDirectory dir, String path, int depth, boolean startup, List<Shortcut> result) throws IOException {
		if ((depth > 6) || (result.size() > 2000))
			return;
		for (Iterator<FatLfnDirectoryEntry> it = dir.iterator(); it.hasNext();) {
			FatLfnDirectoryEntry e = it.next();
			if (e.isDeleted())
				continue;
			String name = e.getName();
			if (e.isDirectory()) {
				String lower = name.toLowerCase(Locale.ROOT);
				if (name.equals(".") || name.equals("..") || ((depth == 0) && SKIP.contains(lower)) || SKIP.contains(lower) && (depth > 0) && !lower.equals("system"))
					continue;
				collect(e.getDirectory(), path.isEmpty() ? name: path + "\\" + name, depth + 1, startup || STARTUP.contains(lower), result);
			} else if (e.isFile() && name.toLowerCase(Locale.ROOT).endsWith(".lnk") && (e.getLength() < 64 * 1024)) {
				String target = linkTarget(e.read(64 * 1024));
				if (target != null)
					result.add(new Shortcut(name.substring(0, name.length() - 4), path, target, startup));
			}
		}
	}

	/**
	 * The program a shortcut (.LNK, the format of Windows 95 and later) starts: the local path of its link information, else
	 * its relative path; null if it is no shortcut or names no path
	 */
	public static String linkTarget(byte[] d) {
		Link link = link(d);
		return link == null ? null: link.target();
	}

	/** what a shortcut starts, and with which parameters ("" for none) */
	public record Link(String target, String parameters) {
	}

	/** alpha 59: {@link #linkTarget} with the parameters; null as there */
	public static Link link(byte[] d) {
		if ((d.length < 0x4C) || (u32(d, 0) != 0x4C))
			return null;
		long flags = u32(d, 0x14);
		int pos = 0x4C;
		if ((flags & 0x01) != 0) // the item list of the shell: skipped
			pos += 2 + u16(d, pos);
		String path = null;
		if ((flags & 0x02) != 0) { // the link information
			int info = pos;
			long size = u32(d, info);
			long infoFlags = u32(d, info + 8);
			if ((infoFlags & 0x01) != 0) {
				int local = info + (int)u32(d, info + 16);
				path = cString(d, local);
			}
			pos += (int)size;
		}
		boolean unicode = (flags & 0x80) != 0;
		String relative = null, parameters = "";
		for (long bit: new long[] {0x04, 0x08, 0x10, 0x20}) { // the name (description), the relative path, the folder it works in, the parameters
			if ((flags & bit) == 0)
				continue;
			if (pos + 2 > d.length)
				break;
			int count = u16(d, pos);
			pos += 2;
			int bytes = unicode ? count * 2: count;
			if (pos + bytes > d.length)
				break;
			String s = new String(d, pos, bytes, unicode ? java.nio.charset.StandardCharsets.UTF_16LE: Charset.forName("windows-1252"));
			if (bit == 0x08)
				relative = s;
			else if (bit == 0x20)
				parameters = s.strip();
			pos += bytes;
		}
		path = StringUtils.defaultIfBlank(path, relative);
		return StringUtils.isBlank(path) ? null: new Link(path, parameters);
	}

	private static long u32(byte[] d, int o) {
		return (o + 3 < d.length) && (o >= 0) ? (d[o] & 0xffL) | ((d[o + 1] & 0xffL) << 8) | ((d[o + 2] & 0xffL) << 16) | ((d[o + 3] & 0xffL) << 24): 0;
	}

	private static int u16(byte[] d, int o) {
		return (o + 1 < d.length) && (o >= 0) ? (d[o] & 0xff) | ((d[o + 1] & 0xff) << 8): 0;
	}

	private static String cString(byte[] d, int o) {
		if ((o < 0) || (o >= d.length))
			return null;
		int e = o;
		while ((e < d.length) && (d[e] != 0))
			e++;
		return new String(d, o, e - o, Charset.forName("windows-1252"));
	}

	/** true for a program of Windows itself (in its folder, or one of its accessories) */
	static boolean windowsOwn(String target, String winDir) {
		String t = target.toLowerCase(Locale.ROOT);
		if (!winDir.isEmpty() && t.startsWith("c:\\" + winDir.toLowerCase(Locale.ROOT) + "\\"))
			return true;
		for (String w: WINDOWS_OWN)
			if (t.contains(w))
				return true;
		return false;
	}

	/** true if a path on drive C: of the image is there (a path on another drive, e.g. the CD, counts as there) */
	static boolean there(FatLfnDirectory root, String target) {
		String t = target.replace('/', '\\');
		if ((t.length() < 3) || (Character.toUpperCase(t.charAt(0)) != 'C') || (t.charAt(1) != ':'))
			return true;
		FatLfnDirectory dir = root;
		String[] parts = t.substring(3).split("\\\\");
		try {
			for (int i = 0; i < parts.length; i++) {
				if (parts[i].isEmpty())
					continue;
				FatLfnDirectoryEntry e = find(dir, parts[i]);
				if (e == null)
					return false;
				if (i == parts.length - 1)
					return true;
				if (!e.isDirectory())
					return false;
				dir = e.getDirectory();
			}
		} catch (IOException e) {
			return true;
		}
		return true;
	}

	/**
	 * alpha 55 (W3-2 for Windows 95/98): the programs the Windows in the image starts by itself and where that is set: kind
	 * "startup" (a shortcut in its startup folder, the folder in group) or "winini" (run= or load= of its WIN.INI). What its
	 * registry starts (Run) is not read.
	 */
	public static List<Win3x.From> startedFrom(Report r) {
		List<Win3x.From> result = new ArrayList<>();
		for (Shortcut s: r.shortcuts()) {
			String lower = s.target().toLowerCase(Locale.ROOT);
			if (s.startup() && (lower.endsWith(".exe") || lower.endsWith(".com") || lower.endsWith(".bat") || lower.endsWith(".pif")))
				result.add(new Win3x.From(s.target(), "startup", s.name()));
		}
		for (String s: r.run())
			result.add(new Win3x.From(s, "winini", null));
		return result;
	}

	/** the notes of "Check profiles" for a profile that boots Windows 9x from this image */
	public static void check(Report r, List<Problem> result) {
		List<String> programs = new ArrayList<>(), startup = new ArrayList<>(), gone = new ArrayList<>();
		Set<String> seen = new java.util.HashSet<>();
		try (Closer device = new Closer(org.dbgl.util.fat.VhdDisk.open(r.image()))) {
			FatLfnDirectory root = new FatFileSystem(device.device_).getRoot();
			String winDir = windowsDir(root);
			for (Shortcut s: r.shortcuts()) {
				String lower = s.target().toLowerCase(Locale.ROOT);
				if (!(lower.endsWith(".exe") || lower.endsWith(".com") || lower.endsWith(".bat") || lower.endsWith(".pif")))
					continue; // a document or a folder
				String shown = s.name() + " (" + s.target() + ")";
				if (s.startup())
					startup.add(shown);
				if (windowsOwn(s.target(), winDir) || windowsOwn("\\" + s.folder(), "") || !seen.add(lower))
					continue;
				(there(root, s.target()) ? programs: gone).add(shown);
			}
		} catch (IOException | RuntimeException e) {
			return;
		}
		startup.addAll(r.run());
		if (!startup.isEmpty())
			result.add(new Problem("win9xstartup", Win3x.shortList(startup)));
		if (!programs.isEmpty())
			result.add(new Problem("win9xprograms", Win3x.shortList(programs)));
		if (!gone.isEmpty())
			result.add(new Problem("win9xgone", Win3x.shortList(gone)));
	}

	/**
	 * alpha 58: the settings of DOSBox-X (section, item) that have to be "true" for the disk driver of Windows 95/98: INT 13h
	 * then also does the I/O on the IDE and floppy controller that the driver looks for when Windows starts. Without them
	 * (the default) Windows marks the controller as not working and uses the MS-DOS compatibility mode for the drive
	 */
	public static final String[][] IDE_SWITCHES = {{"ide, primary", "int13fakeio"}, {"ide, primary", "int13fakev86io"}, {"ide, secondary", "int13fakeio"},
			{"ide, secondary", "int13fakev86io"}, {"fdc, primary", "int13fakev86io"}};

	/** alpha 55 (W9-2): the most memory Windows 95/98 starts with as it was sold (more: "insufficient memory", it hangs) */
	static final int MAX_MEMORY = 512, MIN_MEMORY = 16;

	/**
	 * alpha 55 (W9-2): the settings of DOSBox a Windows 95/98 booted from a hard disk image needs (args: the setting, the value
	 * for Windows, the one of the profile): at least 16 MB and at most 512 MB, a CPU of at least a 486 (pentium as in the preset),
	 * the S3 card (Windows 98 has no driver for the ET3000, ET4000 and Paradise cards of DOSBox), and with DOSBox Staging the
	 * dynamic core (its guide for Windows 9x: "any other cores will cause errors"; "auto" is the dynamic one there). The core
	 * of other versions is not judged: the guide of DOSBox-X has the normal core for installing and its dynamic one after.
	 */
	public static void checkSettings(org.dbgl.model.conf.Configuration applies, org.dbgl.model.aggregate.DosboxVersion version, List<Problem> result) {
		String memsize = StringUtils.trimToEmpty(applies.getValue("dosbox", "memsize"));
		if (memsize.matches("\\d{1,5}")) {
			int mb = Integer.parseInt(memsize);
			if (mb < MIN_MEMORY)
				result.add(new Problem("win9xmemory", "[dosbox] memsize", supported(version, "dosbox", "memsize", "64"), memsize));
			else if (mb > MAX_MEMORY)
				result.add(new Problem("win9xmemorylarge", "[dosbox] memsize", supported(version, "dosbox", "memsize", String.valueOf(MAX_MEMORY)), memsize));
		}
		String cputype = StringUtils.trimToEmpty(applies.getValue("cpu", "cputype")).toLowerCase(Locale.ROOT);
		if (cputype.matches("8086.*|80186.*|186.*|286.*|386.*")) {
			String to = supported(version, "cpu", "cputype", "pentium_mmx", "pentium", "pentium_slow", "486");
			if (to != null)
				result.add(new Problem("win9xcpu", "[cpu] cputype", to, cputype));
		}
		String machine = StringUtils.trimToEmpty(applies.getValue("dosbox", "machine")).toLowerCase(Locale.ROOT);
		boolean noDriver = machine.startsWith("svga_et") || machine.startsWith("svga_paradise");
		if (!machine.isEmpty() && (noDriver || (!machine.startsWith("svga") && !machine.startsWith("vesa") && !machine.startsWith("pc98") && !machine.startsWith("pc-98")))) {
			String to = supported(version, "dosbox", "machine", "svga_s3", "svga_s3trio64");
			if (to != null)
				result.add(new Problem("win9xmachine", "[dosbox] machine", to, machine));
		}
		// alpha 58: DOSBox-X without the switches for the disk driver of Windows (one finding for all of them, named by the first
		// one that is not set; the value that counts is the one of the profile, else the one of the DOSBox version)
		if (version != null) {
			for (String[] s: IDE_SWITCHES) {
				String standard;
				try {
					// DOSBox-X has the switches (off) also where its configuration file does not list them
					if (version.getConfiguration().hasValue(s[0], s[1]))
						standard = version.getConfiguration().getValue(s[0], s[1]);
					else if (Win9xSetup.isDosboxX(version))
						standard = "false";
					else
						continue;
				} catch (RuntimeException e) {
					continue;
				}
				String now = StringUtils.trimToEmpty(applies.getValue(s[0], s[1]));
				if (now.isEmpty())
					now = StringUtils.trimToEmpty(standard);
				if (!now.equalsIgnoreCase("true")) {
					result.add(new Problem("win9xide", "[" + s[0] + "] " + s[1], "true", now));
					break;
				}
			}
		}
		String core = StringUtils.trimToEmpty(applies.getValue("cpu", "core")).toLowerCase(Locale.ROOT);
		boolean staging = (version != null) && StringUtils.defaultString(version.getFamily()).toLowerCase(Locale.ROOT).contains("staging");
		// its own guide: Windows 9x is outside the scope of DOSBox Staging and may corrupt the image - a note, with DOSBox-X named
		if (staging)
			result.add(new Problem("win9xstaging", version.getTitle()));
		if (staging && (core.equals("normal") || core.equals("simple") || core.equals("full"))) {
			String to = supported(version, "cpu", "core", "dynamic");
			if (to != null)
				result.add(new Problem("win9xcore", "[cpu] core", to, core));
		}
	}

	/** the first value the DOSBox version takes for the setting (all if it does not say), null if none */
	static String supported(org.dbgl.model.aggregate.DosboxVersion version, String section, String item, String... candidates) {
		org.dbgl.model.conf.ConfValueOptions.Options options = null;
		try {
			options = version == null ? null: version.getConfValueOptions().get(section, item);
		} catch (RuntimeException e) {
			// not known: any
		}
		for (String c: candidates)
			if ((options == null) || options.isFreeForm() || options.getValues().stream().anyMatch(v -> v.equalsIgnoreCase(c)))
				return c;
		return null;
	}
}
