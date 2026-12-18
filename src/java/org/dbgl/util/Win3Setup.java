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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;


/**
 * alpha 57: sets up a new Windows 3.x from the installation disks the user has (DBGL brings no Windows along): finds them in
 * what the user chose (their files in a folder, a folder for each disk, disk images whatever their names end in, ZIP files and
 * the .imz of WinImage, which are ZIP files, with files or images inside), gathers the files in one folder as the setup of
 * Windows wants them, and writes the answer file with which that setup runs without a question (SETUP /H:file; tried by the
 * maintainer with the German Windows for Workgroups 3.11: not one click).
 */
public final class Win3Setup {

	/** in the folder of the new Windows (drive C): the files of the disks, and the answer file there */
	public static final String INSTALL = "INSTALL", ANSWER = "DBGL.SHH";
	private static final long MAX_FILE = 16L * 1024 * 1024, MAX_TOTAL = 400L * 1024 * 1024;
	private static final int MAX_FILES = 5000;

	private Win3Setup() {
	}

	public enum Kind {
		/** a folder with the files of all disks */
		FILES,
		/** a folder with a folder for each disk */
		DISK_FOLDERS,
		/** disk images and/or ZIP files */
		IMAGES,
		/** alpha 57: a CD image (ISO, CUE/BIN) with a folder that holds the files of all disks */
		CD,
		/** nothing DBGL can read as disks of Windows */
		NONE
	}

	/** what was found where the user pointed: the folder or the files to take, in the order of the disks */
	public record Source(Kind kind, List<File> parts) {
	}

	/** the Windows the gathered files install, from their SETUP.INF */
	public record Windows(String name, String version, String language) {

		/** "3.11" of "3.11.050": the version as it is known, "" if SETUP.INF names none */
		public String shortVersion() {
			Matcher m = Pattern.compile("(\\d)\\.(\\d{1,2})").matcher(version);
			if (m.find())
				return m.group();
			Matcher inName = Pattern.compile("\\b3\\.\\d{1,2}\\b").matcher(name); // Windows 3.0: its SETUP.INF has the number only in the name
			return inName.find() ? inName.group(): "";
		}

		/** whether the setup takes an answer file (SETUP /H:, since Windows 3.1); the one of Windows 3.0 is done by hand */
		public boolean unattended() {
			return !shortVersion().matches("3\\.0+");
		}

		/** the year this version came out, "" if not known */
		public String year() {
			return switch (shortVersion()) {
				case "3.0", "3.00" -> "1990";
				case "3.1", "3.10" -> "1992";
				case "3.11" -> "1993";
				default -> "";
			};
		}

		/** WIN311, WIN31, ... for the folder */
		public String folder() {
			Matcher m = Pattern.compile("(\\d)\\.(\\d{1,2})").matcher(shortVersion());
			return m.find() ? "WIN" + m.group(1) + m.group(2): "WIN3X";
		}
	}

	/** what the folder or file chosen holds */
	public static Source inspect(File chosen) {
		if ((chosen == null) || !chosen.exists())
			return new Source(Kind.NONE, List.of());
		if (chosen.isFile()) {
			if (isZip(chosen) || isImage(chosen))
				return isZip(chosen) ? new Source(Kind.IMAGES, List.of(chosen)): inspect(chosen.getAbsoluteFile().getParentFile());
			return isCd(chosen) ? new Source(Kind.CD, List.of(chosen)): new Source(Kind.NONE, List.of());
		}
		File[] all = chosen.listFiles();
		if (all == null)
			return new Source(Kind.NONE, List.of());
		List<File> files = new ArrayList<>(), dirs = new ArrayList<>();
		for (File f: all)
			(f.isDirectory() ? dirs: files).add(f);
		Comparator<File> order = Comparator.comparing(f -> natural(f.getName()));
		files.sort(order);
		dirs.sort(order);
		if (has(files, "SETUP.INF") && has(files, "SETUP.EXE"))
			return new Source(Kind.FILES, List.of(chosen));
		List<File> disks = new ArrayList<>();
		boolean setup = false;
		for (File d: dirs) {
			File[] inside = d.listFiles(File::isFile);
			if ((inside != null) && (inside.length > 0)) {
				disks.add(d);
				setup |= has(List.of(inside), "SETUP.INF");
			}
		}
		// one of the folders holds the files of all disks (a CD: WIN311 next to other folders): that one, not all of them as
		// disks. A folder of one disk also has SETUP.EXE and SETUP.INF, but no more than a disk holds
		for (File d: disks) {
			File[] inside = d.listFiles(File::isFile);
			long size = 0;
			for (File f: inside)
				size += f.length();
			if (has(List.of(inside), "SETUP.INF") && has(List.of(inside), "SETUP.EXE") && (size > 3L * 1024 * 1024))
				return new Source(Kind.FILES, List.of(d));
		}
		if (setup)
			return new Source(Kind.DISK_FOLDERS, disks);
		List<File> images = new ArrayList<>();
		for (File f: files)
			if (isZip(f) || isImage(f))
				images.add(f);
		if (!images.isEmpty())
			return new Source(Kind.IMAGES, images);
		for (File f: files) // a folder with a CD image of Windows in it
			if (isCd(f))
				return new Source(Kind.CD, List.of(f));
		return new Source(Kind.NONE, List.of());
	}

	/** whether the file is a CD image DBGL reads that has the setup of Windows (SETUP.EXE and SETUP.INF in one folder) */
	static boolean isCd(File f) {
		// (.toast: the images of the CD program Toast on the Mac, .cdr: those of Disk Utility - both are ISO images; IIGS_User)
		String name = f.getName().toLowerCase(java.util.Locale.ROOT);
		if (!f.isFile() || !(FilesUtils.isCdImageFile(f.getName()) || name.endsWith(".toast") || name.endsWith(".cdr")))
			return false;
		try (org.dbgl.util.iso.ISO9660FileSystem iso = new org.dbgl.util.iso.ISO9660FileSystem(f)) {
			return cdFolder(iso) != null;
		} catch (IOException | RuntimeException e) {
			return false;
		}
	}

	private static final int MAX_CD_ENTRIES = 20000;

	/**
	 * The folder of a CD that holds the setup of Windows, as the start of the paths of its files ("" the CD itself, "WIN311/"):
	 * the one nearest to the top, of several the first by name; null if there is none
	 */
	private static String cdFolder(org.dbgl.util.iso.ISO9660FileSystem iso) {
		java.util.Set<String> inf = new java.util.TreeSet<>(), exe = new java.util.TreeSet<>();
		int n = 0;
		for (org.dbgl.util.iso.ISO9660FileEntry e: iso) {
			if (++n > MAX_CD_ENTRIES)
				break;
			String path = e.getPath();
			if (e.isDirectory() || (path == null))
				continue;
			int slash = path.lastIndexOf('/');
			String name = path.substring(slash + 1), folder = path.substring(0, slash + 1);
			if (name.equalsIgnoreCase("SETUP.INF"))
				inf.add(folder);
			else if (name.equalsIgnoreCase("SETUP.EXE"))
				exe.add(folder);
		}
		inf.retainAll(exe);
		return inf.stream().min(Comparator.comparingInt((String p) -> (int)p.chars().filter(c -> c == '/').count()).thenComparing(Comparator.naturalOrder())).orElse(null);
	}

	/**
	 * The files of the disks into the folder (made if needed), flat as the setup of Windows wants them (folders on a disk are
	 * kept); of two files with the same name the first stays (each disk has a file that names it, e.g. DISK1).
	 *
	 * @return how many files were written
	 */
	public static int gather(Source source, File install, Runnable step) throws IOException {
		Files.createDirectories(install.toPath());
		Sink sink = new Sink(install, step);
		switch (source.kind()) {
			case FILES -> copyTree(source.parts().get(0), "", sink, 0);
			case DISK_FOLDERS -> {
				for (File d: source.parts())
					copyTree(d, "", sink, 0);
			}
			case IMAGES -> {
				for (File f: source.parts())
					if (isZip(f))
						try (InputStream in = Files.newInputStream(f.toPath())) {
							zip(in, sink, 0);
						}
					else
						image(Files.readAllBytes(f.toPath()), sink);
			}
			case CD -> {
				try (org.dbgl.util.iso.ISO9660FileSystem iso = new org.dbgl.util.iso.ISO9660FileSystem(source.parts().get(0))) {
					String folder = cdFolder(iso);
					if (folder == null)
						break;
					// first which files, then their content: reading moves in the image the listing goes through
					List<org.dbgl.util.iso.ISO9660FileEntry> entries = new ArrayList<>();
					int n = 0;
					for (org.dbgl.util.iso.ISO9660FileEntry e: iso) {
						if (++n > MAX_CD_ENTRIES)
							break;
						if (!e.isDirectory() && (e.getPath() != null) && e.getPath().regionMatches(true, 0, folder, 0, folder.length()))
							entries.add(e);
					}
					for (org.dbgl.util.iso.ISO9660FileEntry e: entries) {
						byte[] data = iso.read(e, MAX_FILE);
						if (data != null)
							sink.put(e.getPath().substring(folder.length()), data);
					}
				}
			}
			default -> {
			}
		}
		return sink.count;
	}

	/** the languages of Windows 3.x as SETUP.INF names them (deflang), with their code of ISO 639-1 */
	private static final java.util.Map<String, String> LANGUAGES = java.util.Map.ofEntries(java.util.Map.entry("dan", "da"), java.util.Map.entry("deu", "de"),
		java.util.Map.entry("enu", "en"), java.util.Map.entry("eng", "en"), java.util.Map.entry("fin", "fi"), java.util.Map.entry("fra", "fr"), java.util.Map.entry("frc", "fr"),
		java.util.Map.entry("nld", "nl"), java.util.Map.entry("isl", "is"), java.util.Map.entry("ita", "it"), java.util.Map.entry("nor", "no"), java.util.Map.entry("ptg", "pt"),
		java.util.Map.entry("ptb", "pt"), java.util.Map.entry("esp", "es"), java.util.Map.entry("esn", "es"), java.util.Map.entry("sve", "sv"), java.util.Map.entry("plk", "pl"),
		java.util.Map.entry("csy", "cs"), java.util.Map.entry("hun", "hu"), java.util.Map.entry("rus", "ru"), java.util.Map.entry("trk", "tr"), java.util.Map.entry("ell", "el"),
		// Windows 3.0 names them differently
		java.util.Map.entry("ger", "de"), java.util.Map.entry("usa", "en"), java.util.Map.entry("frn", "fr"), java.util.Map.entry("fcf", "fr"), java.util.Map.entry("dut", "nl"),
		java.util.Map.entry("ice", "is"), java.util.Map.entry("itn", "it"), java.util.Map.entry("por", "pt"), java.util.Map.entry("spa", "es"), java.util.Map.entry("swe", "sv"));

	/** the Windows whose setup is in the folder, null if there is none (no SETUP.EXE and SETUP.INF with a start program) */
	public static Windows windows(File install) {
		File inf = Win3x.file(install, "SETUP.INF");
		if ((inf == null) || (Win3x.file(install, "SETUP.EXE") == null))
			return null;
		try {
			return windows(new Stamped(Files.readAllBytes(inf.toPath()), inf.lastModified()));
		} catch (IOException e) {
			return null;
		}
	}

	/** a SETUP.INF with the year and the minute of its date: Microsoft set the time of the files of a version to its number */
	private record Stamped(byte[] data, int year, int minute) {
		Stamped(byte[] data, long millis) {
			this(data, java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).getYear(),
					java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).getMinute());
		}
	}

	private static Windows windows(Stamped inf) {
		return inf == null ? null: refine(windows(inf.data()), inf.year(), inf.minute());
	}

	/**
	 * Windows 3.11 (without "for Workgroups") has the SETUP.INF of Windows 3.1 word for word; what tells them apart is the
	 * time of its files, 3:11 (from the end of 1993) instead of 3:10. Files that kept their date are told by that; files
	 * copied without it stay "3.1".
	 */
	public static Windows refine(Windows w, int year, int minute) {
		if ((w == null) || (minute != 11) || (year < 1993) || (year > 1995) || w.name().toLowerCase(java.util.Locale.ROOT).contains("workgroup")
				|| !(w.shortVersion().equals("3.1") || w.shortVersion().equals("3.10")))
			return w;
		return new Windows(w.name().replaceFirst("3\\.10?(?!\\d)", "3.11"), "3.11", w.language());
	}

	/**
	 * The Windows of the disks before anything is copied, so the window can name it at once: from the SETUP.INF in the folder,
	 * in one of the folders of the disks, or on one of the disk images (also in ZIP files); null if none is found.
	 */
	public static Windows peek(Source source) {
		try {
			switch (source.kind()) {
				case FILES:
					return windows(source.parts().get(0));
				case DISK_FOLDERS:
					for (File d: source.parts()) {
						File inf = Win3x.file(d, "SETUP.INF");
						if ((inf != null) && (inf.length() <= MAX_FILE))
							return windows(new Stamped(Files.readAllBytes(inf.toPath()), inf.lastModified()));
					}
					return null;
				case IMAGES:
					for (File f: source.parts()) {
						Stamped inf = null;
						if (isZip(f))
							try (InputStream in = Files.newInputStream(f.toPath())) {
								inf = infInZip(in, 0);
							}
						else if (f.length() <= FloppyImage.MAX_SIZE)
							inf = infOnImage(Files.readAllBytes(f.toPath()));
						if (inf != null)
							return windows(inf);
					}
					return null;
				case CD:
					try (org.dbgl.util.iso.ISO9660FileSystem iso = new org.dbgl.util.iso.ISO9660FileSystem(source.parts().get(0))) {
						String folder = cdFolder(iso);
						org.dbgl.util.iso.ISO9660FileEntry inf = null;
						int n = 0;
						if (folder != null)
							for (org.dbgl.util.iso.ISO9660FileEntry e: iso) {
								if (++n > MAX_CD_ENTRIES)
									break;
								if (!e.isDirectory() && (folder + "SETUP.INF").equalsIgnoreCase(e.getPath()))
									inf = e;
							}
						byte[] data = inf == null ? null: iso.read(inf, MAX_FILE);
						return data == null ? null: windows(new Stamped(data, inf.getYear(), inf.getMinute()));
					}
				default:
					return null;
			}
		} catch (IOException | RuntimeException e) {
			return null; // not readable: the name shows after the files are copied
		}
	}

	private static Stamped infOnImage(byte[] data) throws IOException {
		FloppyImage image = FloppyImage.of(data);
		for (FloppyImage.Entry e: image.files())
			if (e.path().equalsIgnoreCase("SETUP.INF") && (e.size() <= MAX_FILE))
				return new Stamped(image.read(e), e.year(), e.minute());
		return null;
	}

	private static Stamped infInZip(InputStream in, int depth) throws IOException {
		ZipInputStream z = new ZipInputStream(in);
		long sum = 0;
		int n = 0;
		for (ZipEntry e; (e = z.getNextEntry()) != null;) {
			if (e.isDirectory())
				continue;
			byte[] data = z.readNBytes((int)MAX_FILE + 1);
			sum += data.length;
			if ((data.length > MAX_FILE) || (++n > MAX_FILES) || (sum > MAX_TOTAL))
				return null;
			String name = e.getName().replace('\\', '/');
			Stamped inf = null;
			if (FloppyImage.plausible(data, data.length))
				inf = infOnImage(data);
			else if ((depth == 0) && (data.length > 4) && (data[0] == 'P') && (data[1] == 'K') && (data[2] == 3) && (data[3] == 4))
				inf = infInZip(new java.io.ByteArrayInputStream(data), depth + 1);
			else if (name.substring(name.lastIndexOf('/') + 1).equalsIgnoreCase("SETUP.INF"))
				inf = e.getTime() < 0 ? new Stamped(data, 0, 0): new Stamped(data, e.getTime());
			if (inf != null)
				return inf;
		}
		return null;
	}

	/** the Windows a SETUP.INF describes, null if it is not one of Windows (no start program WIN.COM) */
	static Windows windows(byte[] inf) {
		String text = text(inf);
		{
			if (!Pattern.compile("(?im)^\\s*startup\\s*=\\s*WIN\\.COM").matcher(text).find())
				return null;
			Matcher name = Pattern.compile("(?im)^\\s*welcome\\s*=\\s*\"([^\"]{1,80})\"").matcher(text);
			Matcher version = Pattern.compile("(?im)^\\s*Version\\s*=\\s*\"?(\\d\\.\\d{1,2}(?:\\.\\d{1,4})?)").matcher(text);
			String n = name.find() ? name.group(1).replaceFirst("^Microsoft\\s+", "").strip(): "Windows 3.x";
			// alpha 58: the SETUP.INF of Windows 3.0 says "Windows Version 3.00" - everywhere else it is Windows 3.0
			n = n.replaceFirst("(?i)^Windows\\s+Version\\s+3\\.00?$", "Windows 3.0");
			Matcher language = Pattern.compile("(?im)^\\s*deflang\\s*=\\s*([a-z]{3})\\b").matcher(text);
			String l = language.find() ? LANGUAGES.getOrDefault(language.group(1).toLowerCase(java.util.Locale.ROOT), ""): "";
			return new Windows(n, version.find() ? version.group(1): "", l);
		}
	}

	/**
	 * The answers to the questions of the setup of Windows (Express Setup, the usual PC, VGA for now, into C:\WINDOWS, no
	 * printer, no network, nothing set up for programs found, back to DOS at the end). Mouse, keyboard and language are left
	 * to the setup, which takes what it finds and what its language version has.
	 */
	public static String answer() {
		return String.join("\r\n", "[sysinfo]", "showsysinfo=no", "", "[configuration]", "machine = ibm_compatible", "display = vga", "", "[windir]", "c:\\windows", "",
			"[userinfo]", "\"DBGL\"", "", "[dontinstall]", "", "[options]", "", "[printers]", "", "[endinstall]", "configfiles = save", "endopt      = exit", "");
	}

	public static File writeAnswer(File install) throws IOException {
		File f = new File(install, ANSWER);
		Files.write(f.toPath(), answer().getBytes(StandardCharsets.US_ASCII));
		return f;
	}

	/** the parameter of SETUP.EXE with drive C the folder that holds INSTALL */
	public static String setupParameter() {
		return "/H:C:\\" + INSTALL + "\\" + ANSWER;
	}

	/** what the setup of Windows would put into AUTOEXEC.BAT: before Windows starts, in the profile */
	public static List<String> prelaunch() {
		return prelaunch("C:\\WINDOWS");
	}

	/** the same for a Windows in another folder of drive C (a setup by hand lets the user choose it) */
	public static List<String> prelaunch(String windows) {
		return List.of("SET PATH=%PATH%;" + windows, "SET TEMP=" + windows + "\\TEMP");
	}

	/** the folder of Windows as DOSBox names it (C:\WINDOWS, also where the name is none of DOS) */
	public static String dosPath(File drive, File windows) {
		String path = Win3Extras.dosPath(drive, windows);
		return path != null ? path: "C:\\WINDOWS";
	}

	/**
	 * PROGMAN.INI with the Program Manager opening maximized (the fifth number of Window= in [Settings]: 1 as a window, 2 as an
	 * icon, 3 maximized; any other value leaves the screen empty, so only these are written).
	 */
	public static String maximizeProgman(String ini) {
		Matcher m = Pattern.compile("(?im)^[ \\t]*Window[ \\t]*=[ \\t]*(-?\\d+)[ \\t]+(-?\\d+)[ \\t]+(-?\\d+)[ \\t]+(-?\\d+)[ \\t]+\\d+[ \\t]*$").matcher(ini);
		String value = m.find() ? m.group(1) + " " + m.group(2) + " " + m.group(3) + " " + m.group(4) + " 3": "0 0 640 480 3";
		return Win3Drivers.apply(ini, List.of(new Win3Drivers.Change("Settings", "Window", value, false)));
	}

	/**
	 * WIN.INI without the sounds at the start and the end of Windows: the file name before the comma taken out, as the Control
	 * Panel writes it for "none" (the description after the comma stays).
	 */
	public static String silence(String winIni) {
		List<Win3Drivers.Change> changes = new ArrayList<>();
		for (String[] k: new String[][] {{"SystemStart", "Windows Start"}, {"SystemExit", "Windows Exit"}}) {
			Matcher m = Pattern.compile("(?im)^[ \\t]*" + k[0] + "[ \\t]*=[^,\\r\\n]*,[ \\t]*([^\\r\\n]*)$").matcher(winIni);
			changes.add(new Win3Drivers.Change("Sounds", k[0], "," + (m.find() ? m.group(1).strip(): k[1]), false));
		}
		return Win3Drivers.apply(winIni, changes);
	}

	/** WIN.COM of the Windows the setup installed on this drive C, null while there is none (with its SYSTEM.INI) */
	public static File installed(File drive) {
		File winCom = winCom(Win3x.folder(drive, "WINDOWS"));
		if (winCom != null)
			return winCom;
		// a setup by hand (Windows 3.0) lets the user choose the folder: any folder of the drive, or one in a folder of it
		File[] folders = drive.listFiles(File::isDirectory);
		if (folders == null)
			return null;
		java.util.Arrays.sort(folders);
		for (File f: folders)
			if (!f.getName().equalsIgnoreCase(INSTALL) && ((winCom = winCom(f)) != null))
				return winCom;
		for (File f: folders) {
			File[] inner = f.getName().equalsIgnoreCase(INSTALL) ? null: f.listFiles(File::isDirectory);
			if (inner == null)
				continue;
			java.util.Arrays.sort(inner);
			for (File g: inner)
				if ((winCom = winCom(g)) != null)
					return winCom;
		}
		return null;
	}

	private static File winCom(File windows) {
		if (windows == null)
			return null;
		File winCom = Win3x.file(windows, "WIN.COM");
		return (winCom != null) && (Win3x.file(windows, "SYSTEM.INI") != null) ? winCom: null;
	}

	/** a folder in dosroot not there yet: WIN311, then WIN311_2, ... */
	public static File freeFolder(File dosroot, String name) {
		File f = new File(dosroot, name);
		for (int i = 2; f.exists() && (i < 1000); i++)
			f = new File(dosroot, name + "_" + i);
		return f;
	}

	private static final class Sink {

		final File dir;
		final Runnable step;
		int count;
		long total;

		Sink(File dir, Runnable step) {
			this.dir = dir;
			this.step = step;
		}

		/** a file by its path on the disk ("/" between folders); only names a DOS disk can have, never outside the folder */
		void put(String path, byte[] data) throws IOException {
			File target = dir;
			for (String part: path.split("/")) {
				if (!part.matches("[A-Za-z0-9!#$%&'()@^_`{}~\\-]{1,8}(\\.[A-Za-z0-9!#$%&'()@^_`{}~\\-]{0,3})?"))
					return;
				target = new File(target, part.toUpperCase(Locale.ROOT));
			}
			if (target.equals(dir) || target.exists())
				return;
			total += data.length;
			if ((++count > MAX_FILES) || (total > MAX_TOTAL))
				throw new IOException("too many or too large files for disks of Windows 3.x");
			Files.createDirectories(target.getParentFile().toPath());
			Files.write(target.toPath(), data);
			if (step != null)
				step.run();
		}
	}

	private static void copyTree(File dir, String prefix, Sink sink, int depth) throws IOException {
		File[] all = dir.listFiles();
		if ((all == null) || (depth > 6))
			return;
		java.util.Arrays.sort(all, Comparator.comparing(f -> natural(f.getName())));
		for (File f: all)
			if (f.isDirectory())
				copyTree(f, prefix + f.getName() + "/", sink, depth + 1);
			else if (f.isFile() && (f.length() <= MAX_FILE))
				sink.put(prefix + f.getName(), Files.readAllBytes(f.toPath()));
	}

	/** the files of a ZIP file: disk images in it are read as disks, ZIP files in it as such (one level), the rest by their names */
	private static void zip(InputStream in, Sink sink, int depth) throws IOException {
		ZipInputStream z = new ZipInputStream(in);
		List<String> names = new ArrayList<>();
		List<byte[]> datas = new ArrayList<>();
		long sum = 0;
		for (ZipEntry e; (e = z.getNextEntry()) != null;) {
			if (e.isDirectory())
				continue;
			byte[] data = z.readNBytes((int)MAX_FILE + 1);
			sum += data.length;
			if ((data.length > MAX_FILE) || (names.size() >= MAX_FILES) || (sum > MAX_TOTAL))
				throw new IOException("too many or too large files in the ZIP file");
			names.add(e.getName().replace('\\', '/'));
			datas.add(data);
		}
		Integer[] order = new Integer[names.size()];
		for (int i = 0; i < order.length; i++)
			order[i] = i;
		java.util.Arrays.sort(order, Comparator.comparing(i -> natural(names.get(i))));
		for (int i: order) {
			byte[] data = datas.get(i);
			String name = names.get(i), base = name.substring(name.lastIndexOf('/') + 1);
			if (FloppyImage.plausible(data, data.length))
				image(data, sink);
			else if ((depth == 0) && (data.length > 4) && (data[0] == 'P') && (data[1] == 'K') && (data[2] == 3) && (data[3] == 4))
				zip(new java.io.ByteArrayInputStream(data), sink, depth + 1);
			else
				sink.put(base, data); // a folder for each disk in the ZIP file: flat, as the setup wants the files
		}
	}

	private static void image(byte[] data, Sink sink) throws IOException {
		FloppyImage image = FloppyImage.of(data);
		for (FloppyImage.Entry e: image.files())
			if (e.size() <= MAX_FILE)
				sink.put(e.path(), image.read(e));
	}

	private static boolean has(List<File> files, String name) {
		return files.stream().anyMatch(f -> f.getName().equalsIgnoreCase(name));
	}

	private static byte[] head(File f, int n) {
		try (InputStream in = Files.newInputStream(f.toPath())) {
			return in.readNBytes(n);
		} catch (IOException e) {
			return new byte[0];
		}
	}

	static boolean isZip(File f) {
		byte[] h = head(f, 4);
		return (h.length == 4) && (h[0] == 'P') && (h[1] == 'K') && (h[2] == 3) && (h[3] == 4);
	}

	static boolean isImage(File f) {
		return FloppyImage.plausible(head(f, 512), f.length());
	}

	/** names in the order of their numbers: DISK2 before DISK10 */
	static String natural(String name) {
		Matcher m = Pattern.compile("\\d+").matcher(name.toLowerCase(Locale.ROOT));
		StringBuilder sb = new StringBuilder();
		while (m.find())
			m.appendReplacement(sb, String.format("%010d", Long.parseLong(m.group().length() > 9 ? m.group().substring(0, 9): m.group())));
		m.appendTail(sb);
		return sb.toString();
	}

	/** the text of a setup file: UTF-8 if it is that, else the ANSI of Windows */
	private static String text(byte[] b) {
		try {
			return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString();
		} catch (java.nio.charset.CharacterCodingException e) {
			return new String(b, java.nio.charset.Charset.forName("windows-1252"));
		}
	}
}
