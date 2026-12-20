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
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;


/**
 * Alpha 58, Windows 95/98 step 1: what DBGL is given as the source of a setup of Windows 95, 98 or 98 Second Edition - a
 * folder with the files of the CD or a CD image (ISO, CUE/BIN).
 *
 * The files of the setup (SETUP.EXE, PRECOPY1.CAB and the cabinets WIN98_nn.CAB or WIN95_nn.CAB) lie in the folder WIN98 or
 * WIN95 of the CDs sold in shops, and at the top of others (seen: an OEM CD of Windows 98 Second Edition, German). Which
 * Windows it is, is told by the names of the cabinets and by the first lines of SETUP.TXT; the files themselves are not
 * opened. MSBATCH.INF may hold the product key of the CD: DBGL only notes that the file is there and never reads it.
 *
 * Only DOSBox-X runs these (its guides; "these instructions will NOT work with other DOSBox forks"). A CD that boots (El
 * Torito) installs from its own MS-DOS; any other one by SETUP started from DOSBox-X, whose DOS then makes the first
 * folders: with a German Windows their short names get a small umlaut (ScanDisk: "ZUBEH?R"), with and without
 * [config] country=49,850 (tried 2026-12-19; with it at least the long name is right) - to be put right before the image
 * is frozen.
 */
public final class Win9xSetup {

	public enum Kind {
		/** nothing DBGL can set Windows up from */
		NONE,
		/** a folder with the files of the setup */
		FOLDER,
		/** a CD image with them */
		CD
	}

	public enum Edition {
		WINDOWS_95("Windows 95"), WINDOWS_98("Windows 98"), WINDOWS_98_SE("Windows 98 Second Edition"), WINDOWS_ME("Windows Me");

		private final String title_;

		Edition(String title) {
			title_ = title;
		}

		public String title() {
			return title_;
		}
	}

	/**
	 * @param kind     what was chosen
	 * @param file     the folder that holds the files of the setup, or the CD image
	 * @param folder   in a CD image the start of the paths of the files of the setup ("" at the top, "WIN98/"), else ""
	 * @param edition  which Windows, null if not told
	 * @param title    how the CD names it in its own language (head of SETUP.TXT or what it is called there), null if not found
	 * @param language "de", "en", "fr", "es", "it", "pt" or "pt_BR" if that file is in that language, else null
	 * @param bootable a CD image that starts by itself (El Torito); null: not known (a folder, an image that is not plain ISO)
	 * @param batch    MSBATCH.INF is there (may hold a product key: never read by DBGL)
	 */
	public record Source(Kind kind, File file, String folder, Edition edition, String title, String language, Boolean bootable, boolean batch) {

		public boolean found() {
			return kind != Kind.NONE;
		}

		/** Windows Me is told apart but not set up by DBGL (the guide of DOSBox-X: less tried, more trouble than 98 SE) */
		public boolean supported() {
			return found() && (edition != null) && (edition != Edition.WINDOWS_ME);
		}
	}

	static final Source NOTHING = new Source(Kind.NONE, null, "", null, null, null, null, false);

	/** the folders of the CDs sold in shops */
	private static final List<String> FOLDERS = List.of("WIN98", "WIN95", "WIN9X");
	private static final int MAX_CD_ENTRIES = 20000, TEXT_BYTES = 2000, MAX_TEXT_FILE = 4 * 1024 * 1024;

	private Win9xSetup() {
	}

	/**
	 * @param chosen a folder (the one with the files, or the one above WIN98 / WIN95), a CD image, or a folder that holds one
	 *               CD image
	 */
	public static Source inspect(File chosen) {
		if (chosen == null)
			return NOTHING;
		try {
			if (chosen.isDirectory()) {
				Source s = folder(chosen);
				if (s.found())
					return s;
				File[] children = chosen.listFiles();
				if (children == null)
					return NOTHING;
				java.util.Arrays.sort(children);
				for (File c: children)
					if (c.isDirectory() && FOLDERS.contains(c.getName().toUpperCase(Locale.ROOT))) {
						s = folder(c);
						if (s.found())
							return s;
					}
				// a folder with CD images: the first one that has the setup
				for (File c: children)
					if (c.isFile() && isCdName(c.getName())) {
						s = cd(c);
						if (s.found())
							return s;
					}
				return NOTHING;
			}
			return chosen.isFile() && isCdName(chosen.getName()) ? cd(chosen): NOTHING;
		} catch (IOException | RuntimeException e) {
			return NOTHING;
		}
	}

	private static boolean isCdName(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		return FilesUtils.isCdImageFile(name) || n.endsWith(".toast") || n.endsWith(".cdr");
	}

	/** which Windows the names (in capitals) of one folder are the setup of, null: none */
	static Edition editionOf(java.util.Collection<String> names) {
		if (!names.contains("SETUP.EXE") || !names.contains("PRECOPY1.CAB"))
			return null;
		if (names.stream().anyMatch(n -> n.matches("WIN98_\\d+\\.CAB")))
			return Edition.WINDOWS_98;
		if (names.stream().anyMatch(n -> n.matches("WIN95_\\d+\\.CAB")))
			return Edition.WINDOWS_95;
		if (names.stream().anyMatch(n -> n.matches("WIN_\\d+\\.CAB")))
			return Edition.WINDOWS_ME;
		return null;
	}

	private static Source folder(File dir) throws IOException {
		Map<String, File> byName = new TreeMap<>();
		File[] files = dir.listFiles(File::isFile);
		if (files == null)
			return NOTHING;
		for (File f: files)
			byName.putIfAbsent(f.getName().toUpperCase(Locale.ROOT), f);
		Edition edition = editionOf(byName.keySet());
		if (edition == null)
			return NOTHING;
		byte[] text = null;
		File txt = ABOUT.stream().map(byName::get).filter(java.util.Objects::nonNull).findFirst().orElse(null);
		if (txt != null) {
			try (java.io.InputStream in = Files.newInputStream(txt.toPath())) {
				text = in.readNBytes(TEXT_BYTES);
			}
		}
		return described(Kind.FOLDER, dir, "", edition, text, null, byName.containsKey("MSBATCH.INF"));
	}

	private static Source cd(File image) throws IOException {
		try (org.dbgl.util.iso.ISO9660FileSystem iso = new org.dbgl.util.iso.ISO9660FileSystem(image)) {
			// per folder of the CD the names of its files
			Map<String, Map<String, org.dbgl.util.iso.ISO9660FileEntry>> folders = new TreeMap<>();
			int n = 0;
			for (org.dbgl.util.iso.ISO9660FileEntry e: iso) {
				if (++n > MAX_CD_ENTRIES)
					break;
				String path = e.getPath();
				if (e.isDirectory() || (path == null))
					continue;
				int slash = path.lastIndexOf('/');
				// only the top and the folders right below it: the setup is nowhere deeper
				if (path.indexOf('/') != slash)
					continue;
				folders.computeIfAbsent(path.substring(0, slash + 1), k -> new TreeMap<>()).putIfAbsent(path.substring(slash + 1).toUpperCase(Locale.ROOT), e);
			}
			String folder = folders.keySet().stream().filter(f -> editionOf(folders.get(f).keySet()) != null)
				.min(Comparator.comparingInt((String p) -> p.isEmpty() ? 0: 1).thenComparing(Comparator.naturalOrder())).orElse(null);
			if (folder == null)
				return NOTHING;
			Map<String, org.dbgl.util.iso.ISO9660FileEntry> names = folders.get(folder);
			org.dbgl.util.iso.ISO9660FileEntry txt = ABOUT.stream().map(names::get).filter(java.util.Objects::nonNull).findFirst().orElse(null);
			// the head of the file only; the file itself is far longer (64 KB on a CD of Windows 98 Second Edition, where
			// asking for 2000 bytes at most returned nothing: no name, no language - seen 2026-12-19)
			byte[] all = (txt == null) ? null: iso.read(txt, MAX_TEXT_FILE);
			byte[] text = (all == null) ? null: java.util.Arrays.copyOf(all, Math.min(all.length, TEXT_BYTES));
			return described(Kind.CD, image, folder, editionOf(names.keySet()), text, bootable(image), names.containsKey("MSBATCH.INF"));
		}
	}

	private static final Charset CP1252 = Charset.forName("windows-1252");

	/**
	 * The file about the setup next to SETUP.EXE, by language of the CD (seen on CDs of Windows 98 Second Edition: German and
	 * English SETUP.TXT, French INSTALL.TXT, Spanish and Portuguese of Brazil INSTALAR.TXT, Italian INSTALLA.TXT, Portuguese of Portugal CONFIG.TXT)
	 */
	static final List<String> ABOUT = List.of("SETUP.TXT", "INSTALL.TXT", "INSTALAR.TXT", "INSTALLA.TXT", "CONFIG.TXT");
	/** a language and words of that file in it (small letters) */
	private static final String[][] LANGUAGES = {{"de", "informationsdatei", "zweite ausgabe", "hinweise zur installation"}, {"fr", "lisez-moi", "deuxi\u00e8me \u00e9dition"},
			{"es", "l\u00e9ame", "segunda edici\u00f3n"}, {"it", "leggimi", "seconda edizione"},
			// Portuguese: the CD of Brazil keeps the English "Second Edition" in its name (so before English) and says "arquivo",
			// the one of Portugal "Segunda edi\u00e7\u00e3o" and "ficheiro"
			{"pt_BR", "arquivo"}, {"pt", "leiame", "leia-me", "segunda edi\u00e7\u00e3o", "ficheiro"}, {"en", "readme for", "setup information", "second edition", "release notes"}};
	private static final List<String> SECOND = List.of("second edition", "zweite ausgabe", "deuxi\u00e8me \u00e9dition", "segunda edici\u00f3n", "seconda edizione", "segunda edi\u00e7\u00e3o");
	/** country and code page for [config] country of DOSBox-X, by language of the CD (the long names of folders are right with it) */
	private static final java.util.Map<String, String> COUNTRY = java.util.Map.of("de", "49,850", "fr", "33,850", "es", "34,850", "it", "39,850", "pt_BR", "55,850", "pt", "351,850");

	/** what [config] country of DOSBox-X is to be while SETUP runs from its DOS, null: as it is (English, or a language not known) */
	public static String country(Source source) {
		return (source == null) || (source.language() == null) ? null: COUNTRY.get(source.language());
	}

	private static Source described(Kind kind, File file, String folder, Edition edition, byte[] setupTxt, Boolean bootable, boolean batch) {
		String title = null, language = null;
		if (setupTxt != null) {
			String text = new String(setupTxt, CP1252);
			// its head, between two lines of dashes: the name of Windows (alone in a line, or after "LÉAME de", "dans" ...),
			// what the file is, the month
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)(?:Microsoft\\s+)?Windows\\s+(95|98)\\b([^\\r\\n]*)").matcher(text.substring(0, Math.min(text.length(), 500)));
			if (m.find()) {
				// what follows the name of the edition in the same line is no part of it ("... Segunda edi\u00e7\u00e3o para o")
				String rest = m.group(2).strip(), restLower = rest.toLowerCase(Locale.ROOT);
				for (String second: SECOND) {
					int at = restLower.indexOf(second);
					if (at >= 0)
						rest = rest.substring(0, at + second.length());
				}
				title = ("Microsoft Windows " + m.group(1) + " " + rest).replaceAll("\\s+", " ").strip();
			}
			String lower = text.toLowerCase(Locale.ROOT);
			for (String[] l: LANGUAGES)
				if ((language == null) && java.util.Arrays.stream(l).skip(1).anyMatch(lower::contains))
					language = l[0];
			// the second edition has the cabinets of Windows 98: its name tells it (in the languages seen), or the year of its head
			if (edition == Edition.WINDOWS_98) {
				String head = lower.substring(0, Math.min(lower.length(), 500));
				if (SECOND.stream().anyMatch(head::contains) || (head.contains("1999") && !head.contains("1998")))
					edition = Edition.WINDOWS_98_SE;
			}
		}
		return new Source(kind, file, folder, edition, title, language, bootable, batch);
	}

	/**
	 * Whether a CD image starts by itself: the boot record of El Torito in sector 17. Told for plain images of 2048 bytes a
	 * sector only (.iso and the like); null for others
	 */
	static Boolean bootable(File image) {
		String n = image.getName().toLowerCase(Locale.ROOT);
		if (!(n.endsWith(".iso") || n.endsWith(".toast") || n.endsWith(".cdr")))
			return null;
		try (RandomAccessFile in = new RandomAccessFile(image, "r")) {
			byte[] sector = new byte[64];
			if (in.length() < 18L * 2048)
				return null;
			in.seek(16L * 2048);
			in.readFully(sector);
			if (!"CD001".equals(new String(sector, 1, 5, StandardCharsets.US_ASCII)))
				return null; // not 2048 bytes a sector after all
			in.seek(17L * 2048);
			in.readFully(sector);
			return (sector[0] == 0) && "CD001".equals(new String(sector, 1, 5, StandardCharsets.US_ASCII))
					&& new String(sector, 7, 23, StandardCharsets.US_ASCII).equals("EL TORITO SPECIFICATION");
		} catch (IOException e) {
			return null;
		}
	}

	// ---- step 2: the hard disk image and the profile that installs from a CD that starts by itself ----

	/** the folder in dosroot with a folder for each Windows, and the name of the image in it */
	public static final String FOLDER = "WIN9X", BASE = "base.vhd";
	/** the configuration DOSBox-X creates the image with; removed afterwards */
	public static final String IMAGE_CONF = "dbgl-imgmake.conf";
	/** megabytes for IMGMAKE: 2000 as tried (2026-12-18/19, Windows 98 SE on it, ScanDisk without errors), 1000 as the small one */
	public static final int[] SIZES = {2000, 1000};
	/** in the profile: where the lines end that start the CD while Windows is not on the hard disk yet */
	static final String HD_LABEL = "dbglhd";

	/** "WIN98SE" and the like for the folder of a new Windows */
	public static String folderName(Edition edition) {
		return edition == Edition.WINDOWS_95 ? "WIN95": edition == Edition.WINDOWS_98 ? "WIN98": edition == Edition.WINDOWS_98_SE ? "WIN98SE": "WIN9X";
	}

	/** the year the Windows came out, for the profile */
	public static String year(Edition edition) {
		return edition == Edition.WINDOWS_95 ? "1995": edition == Edition.WINDOWS_98 ? "1998": edition == Edition.WINDOWS_98_SE ? "1999": "";
	}

	/** a folder that is not there yet: dosroot/WIN9X/name, name2, name3... */
	public static File freeFolder(File dosroot, String name) {
		File parent = new File(dosroot, FOLDER), f = new File(parent, name);
		for (int i = 2; f.exists(); i++)
			f = new File(parent, name + i);
		return f;
	}

	/** the bytes the image takes on the disk of the host (IMGMAKE counts megabytes of 1024 * 1024 bytes at most; one more for what it adds) */
	public static long bytes(int megabytes) {
		return (megabytes + 1L) * 1024 * 1024;
	}

	/**
	 * The configuration DOSBox-X is started with in the new folder to create the image: IMGMAKE as tried by hand, a fixed VHD
	 * with its partition, formatted. (DBGL does not write the image itself: this one the setup of Windows took without a
	 * question.)
	 */
	public static List<String> imageConf(int megabytes) {
		return List.of("[autoexec]", "imgmake " + BASE + " -t hd -size " + megabytes, "exit");
	}

	/** whether the file is a VHD of at least this size: "conectix" at the start of its last 512 bytes */
	public static boolean isVhd(File file, long atLeast) {
		if ((file == null) || !file.isFile() || (file.length() < Math.max(atLeast, 1024)))
			return false;
		try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
			byte[] cookie = new byte[8];
			in.seek(in.length() - 512);
			in.readFully(cookie);
			return "conectix".equals(new String(cookie, StandardCharsets.US_ASCII));
		} catch (IOException e) {
			return false;
		}
	}

	/**
	 * A VHD that holds the whole disk as it is (type 2 in its footer), so that it reads like a plain image; not one that
	 * grows or one that only holds the differences to another
	 */
	public static boolean isFixedVhd(File file) {
		if (!isVhd(file, 0))
			return false;
		try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
			in.seek(in.length() - 512 + 60);
			return in.readInt() == 2;
		} catch (IOException e) {
			return false;
		}
	}

	/**
	 * The lines of the profile: the image as drive C, the CD as drive D, and the hard disk started ("boot c:", DOSBox-X).
	 *
	 * @param image as the profile names it (below dosroot: from there)
	 * @param cd    the CD image, null for none
	 */
	public static List<String> profileLines(String image, String cd) {
		List<String> lines = new java.util.ArrayList<>();
		lines.add("imgmount c \"" + image + "\"");
		if (cd != null)
			lines.add("imgmount d \"" + cd + "\"");
		lines.add("boot c:");
		return lines;
	}

	/**
	 * What comes before "boot c:" while Windows is being installed: as long as the hard disk has no COMMAND.COM or IO.SYS (the
	 * setup of Windows writes them, the system files, before its first restart; IO.SYS is hidden and may not be seen), the CD starts the computer; from then on the hard
	 * disk does. So the same profile goes on after each restart of the setup, whether DOSBox-X runs these lines again by
	 * itself or was closed and started anew.
	 */
	public static List<String> installLines() {
		return List.of("if exist c:\\command.com goto " + HD_LABEL, "if exist c:\\io.sys goto " + HD_LABEL, "if exist c:\\windows\\win.com goto " + HD_LABEL, "imgmount a -bootcd d", "boot a:",
			":" + HD_LABEL);
	}

	/**
	 * What the profile gets besides the preset for Windows 95/98, as in the configuration the installation was tried with:
	 * memory, the mouse caught by the window, video memory, and the Sound Blaster 16 Windows finds by itself (Plug and Play)
	 */
	static final String[][] SETTINGS = {{"dosbox", "memsize", "128"}, {"sdl", "autolock", "true"}, {"video", "vmemsize", "8"}, {"dosbox", "vmemsize", "8"},
		{"sblaster", "sbtype", "sb16vibra"},
		// no welcome text of DOSBox-X and no wait at its logo: the profile starts Windows at once, and a part of that text
		// stayed on the screen for seconds while the CD started
		{"dosbox", "startbanner", "false"}, {"dosbox", "fastbioslogo", "true"}};

	/**
	 * For DOSBox-X in any case: the switches the disk driver of Windows needs, the time a CD takes to be there, and no picture
	 * of DOSBox-X at the start (a part of it stayed on the screen while the CD started)
	 */
	static final String[][] FORCED = {{"ide, primary", "int13fakeio", "true"}, {"ide, primary", "int13fakev86io", "true"}, {"ide, secondary", "int13fakeio", "true"},
		{"ide, secondary", "int13fakev86io", "true"}, {"fdc, primary", "int13fakev86io", "true"}, {"ide, secondary", "cd-rom insertion delay", "4000"},
		{"dosbox", "disable graphical splash", "true"}};

	/** the preset for Windows 95/98 and {@link #SETTINGS}, each where the DOSBox version of the profile has the setting */
	public static void applySettings(org.dbgl.model.entity.TemplateProfileBase profile) {
		Presets.BUILT_IN.stream().filter(x -> x.key().equals("dialog.preset.win9x")).findFirst().ifPresent(x -> Presets.apply(profile, x));
		for (String[] s: SETTINGS)
			Presets.setFirstSupported(profile, s[0], s[1], s[2]);
		// DOSBox-X has these settings whether its configuration file lists them or not - the file that comes with DOSBox-X
		// does not (only "dosbox-x.reference.full.conf" does), and what the preset sets where the file has it was left out:
		// drive C in the MS-DOS compatibility mode after the setup (seen 2026-12-20). Written into the profile in any case
		if (isDosboxX(profile.getDosboxVersion()))
			for (String[] s: FORCED)
				profile.getConfiguration().setValue(s[0], s[1], s[2]);
		// the text output with TrueType fonts (output = ttf, as in the dosbox-x.conf that comes with DOSBox-X) is for the DOS of
		// DOSBox-X: with it the CD of Windows 98 did not start (black screen, "Illegal Unhandled Interrupt Called 6" without
		// end; without that file it started - seen 2026-12-19). Any other output is left as it is
		if ("ttf".equalsIgnoreCase(org.apache.commons.lang3.StringUtils.trimToEmpty(profile.getCombinedConfigurationForReading().getValue("sdl", "output"))))
			Presets.setFirstSupported(profile, "sdl", "output", "default", "surface");
	}

	/** DOSBox-X: the only DOSBox Windows 95/98 is set up with */
	public static boolean isDosboxX(org.dbgl.model.aggregate.DosboxVersion version) {
		return (version != null) && org.dbgl.service.SettingsService.DOSBOX_X_DOSBOX_FAM.title_.equals(version.getFamily());
	}

	public enum State {
		/** nothing of Windows on the hard disk yet */
		EMPTY,
		/** the setup has put Windows there (whether it has finished, the image does not tell) */
		WINDOWS,
		/** DBGL cannot read the image */
		UNKNOWN
	}

	/** what is on the hard disk image, read without changing it (a fixed VHD is the plain disk with 512 bytes after it) */
	public static State state(File image) {
		try {
			org.dbgl.util.fat.FileDisk disk = new org.dbgl.util.fat.FileDisk(image);
			try {
				org.dbgl.util.fat.FatLfnDirectory root = new org.dbgl.util.fat.FatFileSystem(disk).getRoot();
				for (String system: List.of("COMMAND.COM", "IO.SYS", "MSDOS.SYS")) // the system files the setup writes to make the disk startable
					if (Win9x.find(root, system) != null)
						return State.WINDOWS;
				org.dbgl.util.fat.FatLfnDirectoryEntry windows = Win9x.find(root, "WINDOWS");
				return (windows != null) && windows.isDirectory() && (Win9x.find(windows.getDirectory(), "WIN.COM") != null) ? State.WINDOWS: State.EMPTY;
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			return State.UNKNOWN;
		}
	}
}
