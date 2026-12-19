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
	 * @param title    how the CD names it in its own language (first line of SETUP.TXT), null if not found
	 * @param language "de" or "en" if SETUP.TXT is in that language, else null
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
	private static final int MAX_CD_ENTRIES = 20000, TEXT_BYTES = 2000;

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
		File txt = byName.get("SETUP.TXT");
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
			org.dbgl.util.iso.ISO9660FileEntry txt = names.get("SETUP.TXT");
			byte[] text = (txt == null) ? null: iso.read(txt, TEXT_BYTES);
			return described(Kind.CD, image, folder, editionOf(names.keySet()), text, bootable(image), names.containsKey("MSBATCH.INF"));
		}
	}

	private static final Charset CP1252 = Charset.forName("windows-1252");

	private static Source described(Kind kind, File file, String folder, Edition edition, byte[] setupTxt, Boolean bootable, boolean batch) {
		String title = null, language = null;
		if (setupTxt != null) {
			String text = new String(setupTxt, CP1252);
			// its head: a line of dashes, the name of Windows, what the file is, the month
			for (String line: text.split("\\r?\\n")) {
				String t = line.strip();
				if (t.isEmpty() || t.matches("[-=_*]+"))
					continue;
				if (t.toLowerCase(Locale.ROOT).contains("windows"))
					title = t.replaceAll("\\s+", " ");
				break;
			}
			String lower = text.toLowerCase(Locale.ROOT);
			if (lower.contains("informationsdatei") || lower.contains("zweite ausgabe") || lower.contains("hinweise zur installation"))
				language = "de";
			else if (lower.contains("setup information") || lower.contains("second edition") || lower.contains("release notes"))
				language = "en";
			// the second edition has the cabinets of Windows 98; its name tells it: more than "Windows 98" in the first line
			if ((edition == Edition.WINDOWS_98) && (title != null) && title.replaceAll("(?i)^microsoft\\s+", "").replaceAll("(?i)^windows\\s+98", "").strip().length() > 2)
				edition = Edition.WINDOWS_98_SE;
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
}
