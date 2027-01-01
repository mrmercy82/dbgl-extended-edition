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

import org.apache.commons.lang3.StringUtils;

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
	 * @param language the language that file is in ("de", "en", "pt_BR", "zh" ... - 26 are told), else null
	 * @param bootable a CD image that starts by itself (El Torito); null: not known (a folder, an image that is not plain ISO)
	 * @param batch    MSBATCH.INF is there (may hold a product key: never read by DBGL)
	 * @param program  the program of the setup as the CD names it ("SETUP.EXE", "INSTALL.EXE" ...), null if none of the names known
	 */
	public record Source(Kind kind, File file, String folder, Edition edition, String title, String language, Boolean bootable, boolean batch, String program) {

		public boolean found() {
			return kind != Kind.NONE;
		}

		/** Windows Me is told apart but not set up by DBGL (the guide of DOSBox-X: less tried, more trouble than 98 SE) */
		public boolean supported() {
			return found() && (edition != null) && (edition != Edition.WINDOWS_ME);
		}
	}

	static final Source NOTHING = new Source(Kind.NONE, null, "", null, null, null, null, false, null);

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
		return FilesUtils.isCdImageFile(name);
	}

	/**
	 * The program of the setup by language of the CD (seen: INSTALL.EXE on a Norwegian CD of Windows 95 A, 2026-12-22; the
	 * Spanish INSTALAR.EXE on three CDs; the others after the names of the text files), then the one of the OEM setup, which
	 * every CD seen has, and last the first cabinet, which has the time of the others on the CDs seen: the time of the first
	 * one found tells the release. None of the programs is asked for: a name not thought of would hide the CD, as SETUP.EXE
	 * alone hid the Norwegian one, and the cabinets tell the setup well enough.
	 */
	static final List<String> PROGRAMS = List.of("SETUP.EXE", "INSTALL.EXE", "INSTALAR.EXE", "INSTALLA.EXE", "CONFIG.EXE", "ASENNA.EXE", "OEMSETUP.EXE", "PRECOPY1.CAB");

	/** how many of {@link #PROGRAMS} are the setup itself by one of its names (what follows only tells the time) */
	private static final int SETUP_PROGRAMS = 6;

	/** which Windows the names (in capitals) of one folder are the setup of, null: none */
	static Edition editionOf(java.util.Collection<String> names) {
		if (!names.contains("PRECOPY1.CAB"))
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
		File exe = PROGRAMS.stream().map(byName::get).filter(java.util.Objects::nonNull).findFirst().orElse(null);
		java.time.LocalTime time = (exe == null) ? null: java.time.Instant.ofEpochMilli(exe.lastModified()).atZone(java.time.ZoneId.systemDefault()).toLocalTime();
		File cab = byName.keySet().stream().filter(CABINET_95).findFirst().map(byName::get).orElse(null);
		java.time.LocalDate day = (cab == null) ? null: java.time.Instant.ofEpochMilli(cab.lastModified()).atZone(java.time.ZoneId.systemDefault()).toLocalDate();
		return described(Kind.FOLDER, dir, "", edition, text, null, byName.containsKey("MSBATCH.INF"), (time == null) ? -1: time.getHour() * 100 + time.getMinute(),
			(day == null) ? 0: day.getYear() * 10000 + day.getMonthValue() * 100 + day.getDayOfMonth(), EXPLORER_4.stream().anyMatch(byName::containsKey),
			PROGRAMS.stream().limit(SETUP_PROGRAMS).filter(byName::containsKey).findFirst().orElse(null));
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
				// (several folders with a setup - a Greek CD had WIN98 and one more with "869", the other code page of DOS there:
				// the top first, then the shortest name, which is the usual Windows of that CD)
				.min(Comparator.comparingInt((String p) -> p.isEmpty() ? 0: 1).thenComparingInt(String::length).thenComparing(Comparator.naturalOrder())).orElse(null);
			if (folder == null)
				return NOTHING;
			Map<String, org.dbgl.util.iso.ISO9660FileEntry> names = folders.get(folder);
			org.dbgl.util.iso.ISO9660FileEntry txt = ABOUT.stream().map(names::get).filter(java.util.Objects::nonNull).findFirst().orElse(null);
			// the head of the file only; the file itself is far longer (64 KB on a CD of Windows 98 Second Edition, where
			// asking for 2000 bytes at most returned nothing: no name, no language - seen 2026-12-19)
			byte[] all = (txt == null) ? null: iso.read(txt, MAX_TEXT_FILE);
			byte[] text = (all == null) ? null: java.util.Arrays.copyOf(all, Math.min(all.length, TEXT_BYTES));
			org.dbgl.util.iso.ISO9660FileEntry exe = PROGRAMS.stream().map(names::get).filter(java.util.Objects::nonNull).findFirst().orElse(null);
			return described(Kind.CD, image, folder, editionOf(names.keySet()), text, bootable(image), names.containsKey("MSBATCH.INF"),
				(exe == null) ? -1: exe.getHour() * 100 + exe.getMinute(),
				names.keySet().stream().filter(CABINET_95).findFirst().map(cabinet -> names.get(cabinet).getDate()).orElse(0),
				EXPLORER_4.stream().anyMatch(names::containsKey), PROGRAMS.stream().limit(SETUP_PROGRAMS).filter(names::containsKey).findFirst().orElse(null));
		}
	}

	private static final Charset CP1252 = Charset.forName("windows-1252");
	/**
	 * Languages told before those below: a language, the code page its Windows writes its text files in, and words of the head
	 * of the file about the setup in it (small letters; seen on CDs of Windows 98 Second Edition, 2026-12-22). Letters of one
	 * code page are other letters in another, so a word with such letters is found in its own language only.
	 */
	private static final String[][] TONGUES = {
			{"ar", "windows-1256", "\u0627\u0644\u0625\u0635\u062f\u0627\u0631", "\u0628\u0631\u0646\u0627\u0645\u062c \u0627\u0644\u0625\u0639\u062f\u0627\u062f"},
			{"he", "windows-1255", "\u05de\u05d4\u05d3\u05d5\u05e8\u05d4 \u05e9\u05e0\u05d9\u05d4", "\u05ea\u05d5\u05db\u05e0\u05d9\u05ea \u05d4\u05d4\u05ea\u05e7\u05e0\u05d4"},
			{"el", "windows-1253", "\u03b1\u03c1\u03c7\u03b5\u03af\u03bf readme", "\u03ad\u03ba\u03b4\u03bf\u03c3\u03b7\u03c2", "\u03b5\u03b3\u03ba\u03b1\u03c4\u03ac\u03c3\u03c4\u03b1\u03c3\u03b7"},
			{"ru", "windows-1251", "\u0432\u0442\u043e\u0440\u043e\u0439 \u0432\u044b\u043f\u0443\u0441\u043a", "\u0441\u0432\u0435\u0434\u0435\u043d\u0438\u044f \u043e\u0431 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0435", "\u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430 \u043e\u043f\u0435\u0440\u0430\u0446\u0438\u043e\u043d\u043d\u043e\u0439"},
			{"th", "x-windows-874", "\u0e2a\u0e33\u0e2b\u0e23\u0e31\u0e1a\u0e01\u0e32\u0e23\u0e15\u0e34\u0e14\u0e15\u0e31\u0e49\u0e07"},
			// (Chinese in the traditional script, Big5, before the simplified one; Icelandic - both alpha 58, heads of 98 SE)
			{"zh_TW", "Big5", "\u5b89\u88dd", "\u6a94\u6848"}, {"is", "windows-1252", "lesist vegna", "\u00f6nnur \u00fatg\u00e1fa", "uppsetningar"},
			{"zh", "GBK", "\u7b2c\u4e8c\u7248", "\u81ea\u8ff0\u6587\u4ef6"},
			{"ja", "windows-31j", "\u30bb\u30c3\u30c8\u30a2\u30c3\u30d7"},
			{"ko", "x-windows-949", "\uc124\uce58", "\ucd94\uac00 \uc815\ubcf4"},
			{"tr", "windows-1254", "kur i\u00e7in", "s\u00fcr\u00fcm"},
			{"pl", "windows-1250", "wydanie drugie", "plik readme", "informacje na temat"},
			{"cs", "windows-1250", "soubor readme", "druh\u00e9 vyd\u00e1n\u00ed", "pro instalaci"},
			{"sk", "windows-1250", "s\u00fabor readme", "druh\u00e9 vydanie"},
			{"sl", "windows-1250", "berime", "druga izdaja"},
			{"hu", "windows-1250", "m\u00e1sodik kiad\u00e1s", "fontos f\u00e1jl"},
			{"da", "windows-1252", "udgave", "vigtige oplysninger"},
			{"fi", "windows-1252", "lueminut", "asennuksen"},
			{"nl", "windows-1252", "leesmij", "tweede editie"},
			{"no", "windows-1252", "viktig informasjon", "installering"},
			{"sv", "windows-1252", "viktig information", "andra utg\u00e5van"}};

	/** a character set by its name, null if this Java has none of that name (the extended ones are a module of their own) */
	private static Charset charsetOrNull(String name) {
		try {
			return Charset.forName(name);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/**
	 * The file about the setup next to SETUP.EXE, by language of the CD (seen on CDs of Windows 98 Second Edition: German and
	 * English SETUP.TXT (so in most other languages), French, Danish, Norwegian and Swedish INSTALL.TXT, Finnish ASENNA.TXT, Spanish and Portuguese of Brazil INSTALAR.TXT, Italian INSTALLA.TXT, Portuguese of Portugal CONFIG.TXT)
	 */
	static final List<String> ABOUT = List.of("SETUP.TXT", "INSTALL.TXT", "INSTALAR.TXT", "INSTALLA.TXT", "CONFIG.TXT", "ASENNA.TXT");
	/** a language and words of that file in it (small letters) */
	private static final String[][] LANGUAGES = {{"de", "informationsdatei", "zweite ausgabe", "hinweise zur installation"}, {"fr", "lisez-moi", "deuxi\u00e8me \u00e9dition"},
			{"es", "l\u00e9ame", "segunda edici\u00f3n"}, {"it", "leggimi", "seconda edizione"},
			// Portuguese: the CD of Brazil keeps the English "Second Edition" in its name (so before English) and says "arquivo"
			// and "LEIAME"; the one of Portugal "Segunda edi\u00e7\u00e3o", "ficheiro" and "Programa de Configura\u00e7\u00e3o" (and, of
			// Windows 98, "LEIAME" too - so Portugal first)
			{"pt", "ficheiro", "programa de configura", "leia-me", "segunda edi\u00e7\u00e3o"}, {"pt_BR", "arquivo", "leiame"}, {"en", "readme for", "setup information", "second edition", "release notes"}};
	private static final List<String> SECOND = List.of("second edition", "zweite ausgabe", "deuxi\u00e8me \u00e9dition", "segunda edici\u00f3n", "seconda edizione", "segunda edi\u00e7\u00e3o", "\u7b2c\u4e8c\u7248", "wydanie drugie", "druh\u00e9 vyd\u00e1n\u00ed", "druh\u00e9 vydanie", "tweede editie", "andra utg\u00e5van", "2. udgave", "\u0432\u0442\u043e\u0440\u043e\u0439 \u0432\u044b\u043f\u0443\u0441\u043a", "\u05de\u05d4\u05d3\u05d5\u05e8\u05d4 \u05e9\u05e0\u05d9\u05d4", "m\u00e1sodik kiad\u00e1s", "kinci s\u00fcr\u00fcm");
	/** the name of the second edition where it stands before the name of Windows (Arabic, Greek, Slovenian) */
	private static final List<String> EDITION_FIRST = List.of("\u0627\u0644\u0625\u0635\u062f\u0627\u0631 \u0627\u0644\u062b\u0627\u0646\u064a", "\u03b4\u03b5\u03cd\u03c4\u03b5\u03c1\u03b7\u03c2 \u03ad\u03ba\u03b4\u03bf\u03c3\u03b7\u03c2", "druga izdaja", "\u00f6nnur \u00fatg\u00e1fa");
	/** country and code page for [config] country of DOSBox-X, by language of the CD (the long names of folders are right with it) */
	private static final java.util.Map<String, String> COUNTRY = java.util.Map.ofEntries(java.util.Map.entry("de", "49,850"), java.util.Map.entry("fr", "33,850"),
		java.util.Map.entry("es", "34,850"), java.util.Map.entry("it", "39,850"), java.util.Map.entry("pt_BR", "55,850"), java.util.Map.entry("pt", "351,850"),
		java.util.Map.entry("da", "45,850"), java.util.Map.entry("fi", "358,850"), java.util.Map.entry("nl", "31,850"), java.util.Map.entry("no", "47,850"),
		java.util.Map.entry("sv", "46,850"),
		// (alpha 58, before the first setups in these languages: the code page DOS has in their countries, so that the names
		// of the folders the setup makes in its DOS part are at least written in the letters of that Windows)
		java.util.Map.entry("el", "30,737"), java.util.Map.entry("ru", "7,866"), java.util.Map.entry("hu", "36,852"), java.util.Map.entry("cs", "42,852"),
		java.util.Map.entry("sk", "421,852"), java.util.Map.entry("pl", "48,852"), java.util.Map.entry("sl", "386,852"), java.util.Map.entry("tr", "90,857"), java.util.Map.entry("is", "354,861"));

	/** what [config] country of DOSBox-X is to be while SETUP runs from its DOS, null: as it is (English, or a language not known) */
	public static String country(Source source) {
		return (source == null) || (source.language() == null) ? null: COUNTRY.get(source.language());
	}

	/**
	 * Which Windows 95 it is: Microsoft stamped the files of a release with the time of its build (9:50 for 4.00.950, 11:11,
	 * 12:14, 12:16 - seen in the lists of eleven CDs, 2026-12-22), and where a CD has another time (five of them had), the
	 * year and the month in the head of the file about the setup tell it less exactly: the texts of OSR 2.1 are those of
	 * OSR 2 ("August 1996"), those of OSR 2.5 are of the end of 1997.
	 *
	 * @param time hour * 100 + minute of SETUP.EXE, -1 if not known
	 * @param head the first lines of the file about the setup, small letters, may be empty
	 * @return what follows "Windows 95" in the name, "" for the first release (and where nothing tells)
	 */
	public static String release95(int time, String head) {
		return release95(time, head, 0);
	}

	/** a cabinet of Windows 95 with a number ("WIN95_02.CAB") */
	private static final java.util.function.Predicate<String> CABINET_95 = java.util.regex.Pattern.compile("WIN95_\\d\\d\\.CAB").asMatchPredicate();

	/** the day of the cabinets of Windows 95 A (OSR 1), seen on an English and on a German CD (2026-12-22): the last of 1995 */
	private static final int CABINETS_95_A = 19951231;

	/**
	 * As above, and Windows 95 A (OSR 1) told from the first release: its text and the time of its files are those of the
	 * first release, its cabinets are of the last day of 1995 (on the German CD the files of the setup kept their day of
	 * August, on the English one they have the one of the cabinets too).
	 *
	 * @param cabinets year * 10000 + month * 100 + day of a cabinet with a number, 0 if not known
	 */
	public static String release95(int time, String head, int cabinets) {
		return release95(time, head, cabinets, false);
	}

	/**
	 * Files of Internet Explorer 4 next to the setup: only Windows 95 C (OSR 2.5) has them there (seen on a Spanish CD,
	 * 2026-12-23, whose text is the one of OSR 2 - "Agosto de 1996" - and whose files had the time of a later copy)
	 */
	static final List<String> EXPLORER_4 = List.of("SETUPW95.CAB", "NSIE4.CAB", "R32MSIE4.EXE");

	/**
	 * As above, and Windows 95 C told where neither the time nor the text tells it.
	 *
	 * @param explorer4 files of Internet Explorer 4 are next to the setup
	 */
	public static String release95(int time, String head, int cabinets, boolean explorer4) {
		String release = releaseByTime(time, head);
		if (explorer4 && !RELEASE_TIMES.contains(time))
			return "C (OSR 2.5)";
		return release.isEmpty() && (cabinets == CABINETS_95_A) ? "A (OSR 1)": release;
	}

	/** the times that tell a release by themselves */
	private static final java.util.Set<Integer> RELEASE_TIMES = java.util.Set.of(950, 1111, 1212, 1214, 1216);

	private static String releaseByTime(int time, String head) {
		switch (time) {
			case 950:
				return "";
			case 1111, 1212:
				// 12:12 on the CDs of OSR 2 in Czech, Greek, Hungarian and for all of Europe ("Pan European"), of November 1996
				return "B (OSR 2)";
			case 1214:
				return "B (OSR 2.1)";
			case 1216:
				return "C (OSR 2.5)";
			default:
		}
		if (head.contains("1997")) {
			// the month as a number where it is written so (Chinese: OSR 2.1 of the 2nd month, OSR 2.5 of the 12th)
			java.util.regex.Matcher month = java.util.regex.Pattern.compile("1997\\s*\u5e74\\s*(\\d{1,2})\\s*\u6708").matcher(head);
			return month.find() && (Integer.parseInt(month.group(1)) < 11) ? "B (OSR 2 / 2.1)": "C (OSR 2.5)";
		}
		return head.contains("1996") ? "B (OSR 2 / 2.1)": "";
	}

	private static Source described(Kind kind, File file, String folder, Edition edition, byte[] setupTxt, Boolean bootable, boolean batch, int time, int cabinets, boolean explorer4, String program) {
		String title = null, language = null;
		if (setupTxt != null) {
			String text = new String(setupTxt, CP1252);
			String lower = text.toLowerCase(Locale.ROOT);
			for (String[] t: TONGUES) {
				Charset cs = (language == null) ? charsetOrNull(t[1]): null;
				if (cs == null)
					continue;
				String in = new String(setupTxt, cs), inLower = in.toLowerCase(Locale.ROOT);
				if (java.util.Arrays.stream(t).skip(2).anyMatch(inLower::contains)) {
					language = t[0];
					text = in;
				}
			}
			for (String[] l: LANGUAGES)
				if ((language == null) && java.util.Arrays.stream(l).skip(1).anyMatch(lower::contains))
					language = l[0];
			// its head, between two lines of dashes: the name of Windows (alone in a line, or after "L\u00c9AME de", "dans" ...),
			// what the file is, the month
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?im)^([^\\r\\n]*?)(?:Microsoft\\s+)?Windows\\s+(95|98)\\b([^\\r\\n]*)$")
				.matcher(text.substring(0, Math.min(text.length(), 500)));
			if (m.find()) {
				// what follows the name of the edition in the same line is no part of it ("... Segunda edi\u00e7\u00e3o para o")
				// and without the name of an edition the rest of the line is what the file is ("Microsoft Windows 95 README for
				// Setup", so on the CDs of Windows 95 seen in 14 languages): no part of the name either
				String all = m.group(3).strip(), rest = "", restLower = all.toLowerCase(Locale.ROOT);
				for (String second: SECOND) {
					int at = restLower.indexOf(second);
					if (at >= 0)
						rest = all.substring(0, Math.min(all.length(), at + second.length()));
				}
				// the edition before the name ("the second edition of Microsoft Windows 98" - Arabic, Greek, Slovenian): the line as it is
				String line = m.group().toLowerCase(Locale.ROOT);
				title = all.isEmpty() && EDITION_FIRST.stream().anyMatch(line::contains) ? m.group().strip()
						: ("Microsoft Windows " + m.group(2) + (rest.startsWith(",") ? "": " ") + rest);
				title = title.replaceAll("\\s+", " ").strip();
				// Greek: the line is "the README file of the second edition of Microsoft Windows 98" - the name without the file
				if ("el".equals(language) && all.isEmpty() && line.contains(EDITION_FIRST.get(1)))
					title = "Microsoft Windows 98 \u0394\u03b5\u03cd\u03c4\u03b5\u03c1\u03b7 \u0388\u03ba\u03b4\u03bf\u03c3\u03b7";
			}
			// the number after the name of the edition ("Microsoft Windows m\u00e1sodik kiad\u00e1s 98" - Hungarian): the line as it is
			java.util.regex.Matcher last = java.util.regex.Pattern.compile("(?im)^[ \\t]*((?:Microsoft\\s+)?Windows[ \\t]+\\D[^\\r\\n]*?[ \\t](?:95|98))[ \\t]*$")
				.matcher(text.substring(0, Math.min(text.length(), 300)));
			if (last.find() && (!m.find(0) || (last.start() <= m.start())))
				title = last.group(1).replaceAll("\\s+", " ");
			if ((edition == Edition.WINDOWS_95) && (title != null)) {
				String release = release95(time, text.substring(0, Math.min(text.length(), 500)).toLowerCase(Locale.ROOT), cabinets, explorer4);
				if (!release.isEmpty())
					title += " " + release;
			}
			// the second edition has the cabinets of Windows 98: its name tells it (in the languages seen), or the year of its head
			if (edition == Edition.WINDOWS_98) {
				// the head as the West reads it (years, English names) and in the code page of its language (its own name of the edition)
				String head = lower.substring(0, Math.min(lower.length(), 500)) + '\n' + text.substring(0, Math.min(text.length(), 500)).toLowerCase(Locale.ROOT);
				if (SECOND.stream().anyMatch(head::contains) || (head.contains("1999") && !head.contains("1998")))
					edition = Edition.WINDOWS_98_SE;
			}
		}
		// no file about the setup: the time and the files still tell which Windows 95 it is
		if ((edition == Edition.WINDOWS_95) && (title == null)) {
			String release = release95(time, "", cabinets, explorer4);
			if (!release.isEmpty())
				title = "Microsoft Windows 95 " + release;
		}
		return new Source(kind, file, folder, edition, title, language, bootable, batch, program);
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
	public static final String HD_LABEL = "dbglhd";

	/** "WIN98SE" and the like for the folder of a new Windows */
	public static String folderName(Edition edition) {
		return edition == Edition.WINDOWS_95 ? "WIN95": edition == Edition.WINDOWS_98 ? "WIN98": edition == Edition.WINDOWS_98_SE ? "WIN98SE": "WIN9X";
	}

	/** the year the Windows came out, for the profile */
	public static String year(Edition edition) {
		return edition == Edition.WINDOWS_95 ? "1995": edition == Edition.WINDOWS_98 ? "1998": edition == Edition.WINDOWS_98_SE ? "1999": "";
	}

	/** the setting with the folder for Windows 95/98, for those who keep such things elsewhere than in dosroot; empty: dosroot/WIN9X */
	public static final String SETTING_SECTION = "win9x", SETTING_FOLDER = "folder";

	/** the folder new Windows are set up in: the one of the setting, else dosroot/WIN9X */
	public static File root(File dosroot) {
		String set;
		try {
			set = org.dbgl.service.SettingsService.getInstance().getValue(SETTING_SECTION, SETTING_FOLDER);
		} catch (RuntimeException e) {
			set = null;
		}
		return org.apache.commons.lang3.StringUtils.isBlank(set) ? new File(dosroot, FOLDER): new File(set.strip());
	}

	/** a folder that is not there yet: (folder for Windows 95/98)/name, name2, name3... */
	public static File freeFolder(File dosroot, String name) {
		File parent = root(dosroot), f = new File(parent, name);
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
		return withoutBanner("imgmake " + BASE + " -t hd -size " + megabytes);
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
		return profileLines(image, cd == null ? List.of(): List.of(cd));
	}

	/** {@link #profileLines(String, String)} for a game on several CDs: all in drive D, the first one in it, changed in DOSBox-X */
	public static List<String> profileLines(String image, List<String> cds) {
		List<String> lines = new java.util.ArrayList<>();
		lines.add("imgmount c \"" + image + "\"");
		if (!cds.isEmpty())
			lines.add("imgmount d \"" + String.join("\" \"", cds) + "\"" + (cds.get(0).toLowerCase(Locale.ROOT).matches(".*\\.(toast|cdr|game)") ? " -ide 2m -t iso": "")); // (these DOSBox-X would take for a hard disk)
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
	 * alpha 61: the lines of a profile without those of the installation ({@link #installLines}, also for a CD that does not start
	 * by itself): from the first one to their label. Lines of the user before and after them stay
	 */
	public static String withoutInstallLines(String custom, String eol) {
		List<String> lines = new java.util.ArrayList<>(List.of(org.apache.commons.lang3.StringUtils.defaultString(custom).split("\\R")));
		String first = installLines().get(0);
		int from = -1, to = -1;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i).strip();
			if ((from < 0) && line.equalsIgnoreCase(first))
				from = i;
			else if ((from >= 0) && line.equalsIgnoreCase(":" + HD_LABEL))
				to = i;
		}
		if (to < 0)
			return custom;
		lines.subList(from, to + 1).clear();
		return String.join(eol, lines);
	}

	/**
	 * alpha 61: the lines of the installation taken out of the profile of a Windows that is set up for sure (DBGLSET was run in
	 * it), as "Windows is set up" of the assistant does: its window may have been closed before that
	 *
	 * @return whether the profile was changed (and saved)
	 */
	public static boolean endInstallation(org.dbgl.model.aggregate.Profile profile) {
		File base = baseOf(profile); // (reads the configuration if that was not done yet)
		if (base == null)
			return false;
		org.dbgl.model.conf.Autoexec autoexec = profile.getConfiguration().getAutoexec();
		String custom = autoexec.getCustomSection(1), without = withoutInstallLines(custom, SystemUtils.EOLN);
		if (java.util.Objects.equals(custom, without) || !Win9xStart.isSetUp(base))
			return false;
		autoexec.setCustomSection(1, without);
		try {
			new org.dbgl.model.repository.ProfileRepository().update(profile);
			return true;
		} catch (java.sql.SQLException | RuntimeException e) {
			autoexec.setCustomSection(1, custom); // another time then: they do no harm
			return false;
		}
	}

	/** the folder on drive C the files of a CD that does not start by itself are copied to: C:\WIN95, C:\WIN98 */
	public static String diskFolder(Source source) {
		return source.edition() == Edition.WINDOWS_95 ? "WIN95": "WIN98";
	}

	/** what is typed (or run) to start the setup from the hard disk: "C:\WIN98\SETUP" */
	public static String setupCommand(Source source) {
		String program = org.apache.commons.lang3.StringUtils.defaultIfBlank(source.program(), "SETUP.EXE");
		return "C:\\" + diskFolder(source) + "\\" + program.substring(0, program.lastIndexOf('.'));
	}

	private static final String COPIED_LABEL = "dbglcopied";
	/** the script DBGL has DOSBox-X write for the setup started from its DOS (not MSBATCH.INF: that name is the one of the CD) */
	private static final String SCRIPT = "dbgl.inf";
	private static final List<String> SCRIPT_LINES = List.of("Express=1", "InstallType=0", "EBD=0", "ChangeDir=0", "PenWinWarning=0", "Uninstall=0", "ShowEula=0", "[Network]", "Display=0");
	/**
	 * The languages whose Windows gets the compact installation when its setup is started from the DOS of DOSBox-X: those in
	 * which the folder of the accessories came out wrongly there (German: "Zubeh\u00f6r", Windows 95 C and 98 SE). Greek,
	 * Hungarian, Danish and Swedish Windows 98 SE were set up that way without a fault, with the usual installation.
	 */
	private static final java.util.Set<String> COMPACT = java.util.Set.of("de");

	/** whether a setup of that CD started from the DOS of DOSBox-X installs only what is needed (the accessories are added in Windows then) */
	public static boolean compact(Source source) {
		return (source != null) && (source.language() != null) && COMPACT.contains(source.language());
	}

	/**
	 * {@link #installLines()} for a CD that does not start the computer by itself. In both ways DOSBox-X first copies the files
	 * of the setup from the CD to the hard disk (once; its own COPY, from its own DOS, where both drives are there): the setup
	 * then runs from drive C, whether the DOS it runs in has a driver for the CD or not (a boot floppy of Windows 95 has none),
	 * and Windows finds its files there later.
	 *
	 * @param source     the CD
	 * @param bootFloppy the image of a boot floppy of the user: it starts the computer, the user starts the setup at its prompt
	 *                   ({@link #setupCommand}); null: the setup is started from the DOS of DOSBox-X (skipping its ScanDisk, which
	 *                   does not run there), in some languages as a compact installation - see below
	 */
	public static List<String> installLines(Source source, File bootFloppy) {
		if (!Boolean.FALSE.equals(source.bootable()))
			return installLines();
		String disk = "c:\\" + diskFolder(source).toLowerCase(Locale.ROOT), from = "d:\\" + source.folder().replace('/', '\\').toLowerCase(Locale.ROOT);
		List<String> lines = new java.util.ArrayList<>(List.of("if exist c:\\command.com goto " + HD_LABEL, "if exist c:\\io.sys goto " + HD_LABEL, "if exist c:\\windows\\win.com goto " + HD_LABEL,
			"if exist " + disk + "\\precopy1.cab goto " + COPIED_LABEL, "md " + disk, "copy " + from + "*.* " + disk,
			// nothing copied (the CD not in drive D, its folder not found - seen with a Hungarian CD, 2026-12-24): stop here and
			// say so (with what DOSBox-X sees at the top of the CD: that tells why), instead of going on to a setup that is not there and to a hard disk that cannot start
			"if exist " + disk + "\\precopy1.cab goto " + COPIED_LABEL, "echo.", "dir d:\\ /w", "echo DBGL: The files of the setup could not be copied from the CD (" + from + ").",
			// (an image made by hand whose names were in small letters: DBGL found its folder, DOSBox-X did not; made anew with
			// names in capitals it was read - a Hungarian Windows 98 SE, 2026-12-25)
			"echo DBGL: Is the folder missing in the list above? DOSBox-X does not find names in small", "echo DBGL: letters in a CD image: create the image anew with ISO 9660 names in capitals.",
			"echo DBGL: Nothing was installed. DOSBox-X closes after a key.", "pause", "exit", ":" + COPIED_LABEL));
		if (bootFloppy != null)
			lines.addAll(List.of("imgmount a \"" + bootFloppy.getAbsolutePath() + "\" -t floppy", "boot a:"));
		else {
			// a script for the setup, written by DOSBox-X next to the files. In the languages of COMPACT the compact installation, which has none of the
			// accessories. Their folder is the one the DOS of DOSBox-X writes wrongly ("Zubeh\u00f6r": there, not to be opened
			// until ScanDisk has mended it, its programs put into another folder - a German Windows 95 C, 2026-12-23); added in
			// Windows afterwards they were right. With "Express" the setup asks as little as it can: no choice of the type and
			// of the folder, no startup disk, no pages for the network. The name and the product key it goes on asking for
			// (a key is nothing DBGL holds); entries a Windows does not know it leaves out
			String script = disk + "\\" + SCRIPT;
			lines.add("echo [Setup]> " + script);
			for (String entry: SCRIPT_LINES)
				lines.add("echo " + (entry.startsWith("InstallType=") ? "InstallType=" + (compact(source) ? 0: 1): entry) + ">> " + script);
			lines.addAll(List.of("c:", "cd \\" + diskFolder(source).toLowerCase(Locale.ROOT),
				org.apache.commons.lang3.StringUtils.defaultIfBlank(source.program(), "SETUP.EXE").toLowerCase(Locale.ROOT).replace(".exe", "") + " /is " + script));
		}
		lines.add(":" + HD_LABEL);
		return lines;
	}

	/**
	 * For the setup started from the DOS of DOSBox-X: that DOS as the one of Windows 98 (version 7.1, long file names) and
	 * in the country of the CD where DBGL knows it, so that the long names the setup writes come out right ("Zubeh\u00f6r")
	 */
	public static void applyDosSetup(org.dbgl.model.entity.TemplateProfileBase profile, Source source) {
		profile.getConfiguration().setValue("dos", "ver", "7.1");
		profile.getConfiguration().setValue("dos", "lfn", "true");
		String country = country(source);
		if (country != null)
			profile.getConfiguration().setValue("config", "country", country);
	}

	/** the image of a floppy disk that starts a computer: one of the sizes of a floppy, the mark of a boot sector at its end */
	public static boolean isBootFloppy(File file) {
		if ((file == null) || !file.isFile() || !List.of(1474560L, 1720320L, 1228800L, 737280L, 2949120L).contains(file.length()))
			return false;
		try (java.io.RandomAccessFile in = new java.io.RandomAccessFile(file, "r")) {
			byte[] sector = new byte[512];
			in.readFully(sector);
			return ((sector[510] & 0xff) == 0x55) && ((sector[511] & 0xff) == 0xaa);
		} catch (IOException e) {
			return false;
		}
	}

	/**
	 * What a boot floppy is: whether its files could be read (a FAT floppy), whether it has the files of a system to start
	 * from, the name of that system ("Windows 98", "MS-DOS", ...; "" if not told) and its language ("de", ...; "" if not told)
	 */
	public record Floppy(boolean readable, boolean system, String name, String language) {
	}

	private static final Floppy UNREAD = new Floppy(false, false, "", "");
	/** the file a floppy starts with, and whose system that is */
	private static final String[][] SYSTEM_FILES = {{"IO.SYS", "MS-DOS"}, {"IBMBIO.COM", "PC DOS"}, {"KERNEL.SYS", "FreeDOS"}, {"DRBIOS.SYS", "DR-DOS"}};
	/** how the files of the system name the Windows they are of, and the name DBGL has for it */
	private static final String[][] FLOPPY_WINDOWS = {{"Windows 98", "Windows 98"}, {"Windows Millennium", "Windows Me"}, {"Windows 95", "Windows 95"}};
	/** a part of the message of COMMAND.COM for a command it does not know, by language (in small letters) */
	private static final String[][] FLOPPY_TONGUES = {{"de", "befehl oder dateiname"}, {"en", "bad command or file name"}, {"fr", "commande ou nom de fichier"},
		{"es", "comando o nombre de archivo"}, {"it", "comando o nome file"}, {"nl", "opdracht of bestandsnaam"}, {"sv", "kommando eller filnamn"},
		{"da", "kommando eller filnavn"}, {"pt", "comando ou nome de arquivo"}};

	/**
	 * Looks into the image of a boot floppy: which system it starts and in which language, from the files IO.SYS and
	 * COMMAND.COM (read only, nothing of them is kept). A floppy that is not FAT is not read (it may start all the same).
	 */
	public static Floppy floppy(File image) {
		if (!isBootFloppy(image))
			return UNREAD;
		try {
			org.dbgl.util.fat.BlockDevice disk = org.dbgl.util.fat.VhdDisk.open(image);
			try {
				org.dbgl.util.fat.FatLfnDirectory root = new org.dbgl.util.fat.FatFileSystem(disk).getRoot();
				String name = "";
				StringBuilder text = new StringBuilder();
				for (String[] s: SYSTEM_FILES) {
					org.dbgl.util.fat.FatLfnDirectoryEntry e = Win9x.find(root, s[0]);
					if ((e != null) && e.isFile()) {
						name = s[1];
						text.append(new String(e.read(512 * 1024), java.nio.charset.StandardCharsets.ISO_8859_1));
						break;
					}
				}
				if (name.isEmpty())
					return new Floppy(true, false, "", "");
				String language = "";
				org.dbgl.util.fat.FatLfnDirectoryEntry shell = Win9x.find(root, "COMMAND.COM");
				if ((shell != null) && shell.isFile()) {
					String told = new String(shell.read(512 * 1024), java.nio.charset.StandardCharsets.ISO_8859_1);
					text.append(told);
					String lower = told.toLowerCase(Locale.ROOT);
					for (String[] t: FLOPPY_TONGUES)
						if (lower.contains(t[1])) {
							language = t[0];
							break;
						}
				}
				for (String[] w: FLOPPY_WINDOWS)
					if (text.indexOf(w[0]) >= 0) {
						name = w[1];
						break;
					}
				return new Floppy(true, true, name, language);
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			return UNREAD;
		}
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

	/**
	 * The settings for a game on a Windows that is set up already: those of {@link #applySettings}, with the dynamic core. The
	 * guide of DOSBox-X has the normal core for the setup of Windows only and "dynamic_x86" from then on (tried with a game
	 * 2026-12-25). That core needs an x86 processor: elsewhere (a Mac with an Apple chip) the normal one stays.
	 *
	 * @param arch the processor, as Java names it ("os.arch")
	 */
	public static void applyGameSettings(org.dbgl.model.entity.TemplateProfileBase profile, String arch) {
		applySettings(profile);
		if (isDosboxX(profile.getDosboxVersion()) && (arch != null) && arch.toLowerCase(Locale.ROOT).matches("amd64|x86_64|x86|i[3-6]86"))
			Presets.setFirstSupported(profile, "cpu", "core", "dynamic_x86");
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

	// ---- steps 3 and 4: the Windows write-protected, and games on it, each with a hard disk file of its differences ----

	/** next to the image of a Windows: its SHA-256 from when it was write-protected */
	public static final String CHECKSUM = "base.sha256";
	/** the configuration DOSBox-X creates the file of a game with; removed afterwards */
	public static final String GAME_CONF = "dbgl-vhdmake.conf";

	/** the image file drive C of a profile is attached from, null if it is none */
	public static File driveC(org.dbgl.model.aggregate.Profile profile) {
		try {
			if (profile.getConfiguration().getAutoexec().getMountingpoints().isEmpty()) // not read yet (a profile of the list)
				profile.resetAndLoadConfiguration();
			for (org.dbgl.model.conf.mount.Mount m: profile.getNettoMountingPoints())
				if ((m instanceof org.dbgl.model.conf.mount.ImageMount im) && !m.isUnmounted() && (Character.toUpperCase(m.getDrive()) == 'C'))
					for (File f: im.getCanonicalImgPaths())
						if (f.isFile())
							return f;
		} catch (IOException | RuntimeException e) {
			// not to be read: none
		}
		return null;
	}

	/** the image of a Windows as "Set up Windows 95/98" creates it: base.vhd, a fixed VHD */
	public static boolean isBase(File file) {
		return (file != null) && file.getName().equalsIgnoreCase(BASE) && isFixedVhd(file);
	}

	/** a VHD that only holds the differences to another one (type 4 in its footer) */
	public static boolean isDiffVhd(File file) {
		if (!isVhd(file, 0))
			return false;
		try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
			in.seek(in.length() - 512 + 60);
			return in.readInt() == 4;
		} catch (IOException e) {
			return false;
		}
	}

	/** the image of the Windows a profile starts directly, null if it does not */
	public static File baseOf(org.dbgl.model.aggregate.Profile profile) {
		File c = driveC(profile);
		return isBase(c) ? c: null;
	}

	/** the hard disk file of a game on a Windows (a file of differences next to a base.vhd), null if the profile has none */
	public static File gameOf(org.dbgl.model.aggregate.Profile profile) {
		File c = driveC(profile);
		return (c != null) && isDiffVhd(c) && isBase(new File(c.getParentFile(), BASE)) ? c: null;
	}

	/** write-protected: games are (or may be) built on it */
	public static boolean isFrozen(File base) {
		// a Windows with its checksum noted was frozen; a copy of it (to a stick, from a backup) may have lost the mark of the
		// file, which is set again then (unlocking takes the checksum away)
		if (new File(base.getParentFile(), CHECKSUM).isFile()) {
			if (base.canWrite())
				base.setReadOnly();
			return true;
		}
		// by the mark of the file itself (read-only in Windows, no write permission for its owner elsewhere), not by whether
		// this process could write all the same (an administrator can)
		try {
			java.nio.file.Path path = base.toPath();
			if (SystemUtils.IS_WINDOWS)
				return Boolean.TRUE.equals(java.nio.file.Files.getAttribute(path, "dos:readonly"));
			return !java.nio.file.Files.getPosixFilePermissions(path).contains(java.nio.file.attribute.PosixFilePermission.OWNER_WRITE);
		} catch (IOException | UnsupportedOperationException | IllegalArgumentException e) {
			return !base.canWrite();
		}
	}

	/** the Windows in dosroot/WIN9X, each by its base.vhd, by name */
	public static List<File> bases(File dosroot) {
		List<File> result = new java.util.ArrayList<>();
		// in the folder of the setting, and in dosroot/WIN9X too if that is another one (Windows set up before it was changed)
		java.util.Set<File> roots = new java.util.LinkedHashSet<>(List.of(root(dosroot).getAbsoluteFile(), new File(dosroot, FOLDER).getAbsoluteFile()));
		for (File root: roots) {
			File[] folders = root.listFiles(File::isDirectory);
			if (folders != null)
				for (File folder: folders)
					if (isBase(new File(folder, BASE)))
						result.add(new File(folder, BASE));
		}
		result.sort(java.util.Comparator.comparing(f -> f.getParentFile().getName().toLowerCase(Locale.ROOT)));
		return result;
	}

	/** the setting with the Windows that are in other folders than the two DBGL looks into (their base.vhd, one per line part) */
	public static final String SETTING_KNOWN = "known";

	private static List<File> known() {
		List<File> result = new java.util.ArrayList<>();
		try {
			String set = org.dbgl.service.SettingsService.getInstance().getValue(SETTING_SECTION, SETTING_KNOWN);
			if (!org.apache.commons.lang3.StringUtils.isBlank(set))
				for (String path: set.split("\\|"))
					if (!path.isBlank() && isBase(new File(path.strip())))
						result.add(new File(path.strip()));
		} catch (RuntimeException e) {
			// none known then
		}
		return result;
	}

	/**
	 * all Windows DBGL knows: those of {@link #bases(File)} and those noted from elsewhere ({@link #note(File)}) - set up
	 * while the setting of the folder was another one, or put somewhere by the user
	 */
	public static List<File> allBases(File dosroot) {
		List<File> result = new java.util.ArrayList<>(bases(dosroot));
		java.util.Set<File> seen = new java.util.HashSet<>();
		for (File b: result)
			seen.add(b.getAbsoluteFile());
		for (File b: known())
			if (seen.add(b.getAbsoluteFile()))
				result.add(b);
		return result;
	}

	/** a Windows that is not in the folders DBGL looks into is noted, so that games can be added to it; @return whether it was new */
	public static boolean note(File base) {
		if (!isBase(base))
			return false;
		try {
			org.dbgl.service.SettingsService settings = org.dbgl.service.SettingsService.getInstance();
			File dosroot = org.dbgl.service.FileLocationService.getInstance().getDosroot();
			if (allBases(dosroot).stream().anyMatch(b -> b.getAbsoluteFile().equals(base.getAbsoluteFile())))
				return false;
			List<String> paths = new java.util.ArrayList<>();
			known().forEach(b -> paths.add(b.getPath())); // (those that are gone are dropped here)
			paths.add(base.getAbsolutePath());
			settings.setValue(SETTING_SECTION, SETTING_KNOWN, String.join("|", paths));
			return true;
		} catch (RuntimeException e) {
			return false;
		}
	}

	/**
	 * What these profiles use that a profile to be deleted might want to take along: the hard disk file drive C of each is
	 * attached from (a game on a Windows 95/98, or a Windows itself) and its folders for changes of a Windows 3.x - each with
	 * the title of one profile that uses it. A copy of a profile ("duplicate") uses the same ones as its original.
	 */
	public static java.util.Map<File, String> usedBy(java.util.Collection<org.dbgl.model.aggregate.Profile> profiles, File overlaysDir) {
		java.util.Map<File, String> result = new java.util.HashMap<>();
		for (org.dbgl.model.aggregate.Profile p: profiles) {
			File c = driveC(p);
			if (c != null)
				result.putIfAbsent(canonical(c), p.getTitle());
			for (File dir: Win3Shared.ownOverlays(p, overlaysDir))
				result.putIfAbsent(canonical(dir), p.getTitle());
		}
		return result;
	}

	/** the file by its one true path, for comparing */
	public static File canonical(File f) {
		try {
			return f.getCanonicalFile();
		} catch (IOException e) {
			return f.getAbsoluteFile();
		}
	}

	/** the Windows of these profiles (their own, or the one their game is built on) are noted where DBGL would not find them */
	public static void learn(java.util.Collection<org.dbgl.model.aggregate.Profile> profiles) {
		for (org.dbgl.model.aggregate.Profile p: profiles) {
			File c = driveC(p);
			if (c == null)
				continue;
			if (isBase(c))
				note(c);
			else if (isDiffVhd(c))
				note(new File(c.getParentFile(), BASE));
		}
	}

	/** alpha 59: a profile on a Windows (or the one of the Windows itself) and its hard disk file; profile null: no profile uses the file */
	public record Linked(org.dbgl.model.aggregate.Profile profile, File file, boolean windows) {
	}

	/** alpha 59: whether the hard disk file of a game still fits the Windows it was made on; UNSURE: made by an older DBGL, and the times do not tell */
	public enum Fit {
		YES, NO, UNSURE
	}

	private static final long ZONES = 14 * 3600 * 1000L;

	/** the checksum noted when a Windows was write-protected, null if there is none */
	public static String notedChecksum(File base) {
		try {
			String[] parts = new String(java.nio.file.Files.readAllBytes(new File(base.getParentFile(), CHECKSUM).toPath()), StandardCharsets.US_ASCII).strip().split("\\s+");
			return parts[0].length() == 64 ? parts[0].toLowerCase(Locale.ROOT): null;
		} catch (IOException e) {
			return null;
		}
	}

	/**
	 * alpha 59: the file of a game holds only what differs from its Windows: once that Windows is another one, the two no longer
	 * fit. Told without reading the 2 GB of the Windows: by the checksum noted for the game against the one the Windows has
	 * now; while the Windows is unlocked (it has none then) by whether it was written to since. A game of an older DBGL has
	 * nothing noted: there by whether the Windows was written to after the game was made.
	 */
	public static Fit fits(File base, File game) {
		String now = notedChecksum(base), then = Win9xStart.windowsOf(game);
		if ((now != null) && (then != null))
			return now.equals(then) ? Fit.YES: Fit.NO;
		long written = base.lastModified(), noted = Win9xStart.windowsTimeOf(game);
		if (noted != 0)
			return Math.abs(written - noted) <= 2000 ? Fit.YES: Fit.NO;
		// when it was made stands in the file itself (in seconds since 2000; whether in the time of the place or that of
		// Greenwich is not certain) and in the folder (exact, but new for a copy): the latter if the two are about the same
		long made = 0, inFolder = 0;
		try (RandomAccessFile in = new RandomAccessFile(game, "r")) {
			in.seek(in.length() - 512 + 24);
			long seconds = in.readInt() & 0xFFFFFFFFL;
			made = seconds == 0 ? 0: (seconds + 946684800L) * 1000;
			inFolder = java.nio.file.Files.readAttributes(game.toPath(), java.nio.file.attribute.BasicFileAttributes.class).creationTime().toMillis();
		} catch (IOException e) {
			return Fit.UNSURE;
		}
		if (made == 0)
			return Fit.UNSURE;
		if (Math.abs(inFolder - made) <= ZONES + 60000)
			return written > inFolder + 5000 ? Fit.NO: Fit.YES;
		return written > made + ZONES ? Fit.NO: written < made - ZONES ? Fit.YES: Fit.UNSURE;
	}

	/** alpha 59: the bytes of the hard disk file of a game (or of a Windows) and of what DBGL keeps next to it: floppy disk, exchange drive, notes */
	public static long bytesOf(File file) {
		return file.length() + Win9xStart.floppyOf(file).length() + Win9xExchange.of(file).length() + Win9xStart.notesOf(file).length();
	}

	/**
	 * alpha 59: the profiles that belong to a Windows: first those that start it itself, then those of its games, by title; last
	 * the hard disk files of games in its folder no profile uses (any more)
	 */
	public static List<Linked> linked(File base, java.util.Collection<org.dbgl.model.aggregate.Profile> profiles) {
		File windows = canonical(base);
		List<Linked> result = new java.util.ArrayList<>();
		java.util.Set<File> used = new java.util.HashSet<>();
		for (org.dbgl.model.aggregate.Profile p: profiles) {
			if (!namesVhd(p)) // without reading and combining the settings of each of maybe thousands of profiles
				continue;
			File c = driveC(p);
			if (c == null)
				continue;
			File file = canonical(c);
			if (file.equals(windows))
				result.add(new Linked(p, file, true));
			else if (windows.getParentFile().equals(file.getParentFile()) && isDiffVhd(file))
				result.add(new Linked(p, file, false));
			else
				continue;
			used.add(file);
		}
		result.sort(java.util.Comparator.comparing((Linked l) -> !l.windows()).thenComparing(l -> l.profile().getTitle(), String.CASE_INSENSITIVE_ORDER));
		for (File f: games(windows))
			if (isDiffVhd(f) && !used.contains(canonical(f)))
				result.add(new Linked(null, f, false));
		return result;
	}

	/** the text of an entry without the "Windows 95/98: " it starts with, as in the menu of that name */
	public static String menuLabel(org.dbgl.service.ITextService text, String key) {
		String label = text.get(key).replaceFirst("^Windows 95/98\\s*[:\uFF1A]\\s*", "");
		return label.isEmpty() ? label: label.substring(0, 1).toUpperCase() + label.substring(1);
	}

	/** alpha 59: the games built on a Windows as a list to show: by the titles of their profiles, disabled ones told; a file without a profile by its name */
	public static List<String> gamesOn(File base, java.util.Collection<org.dbgl.model.aggregate.Profile> profiles, org.dbgl.service.ITextService text) {
		return gamesOn(base, profiles, text, java.util.Set.of());
	}

	/** @param without files that are not told */
	public static List<String> gamesOn(File base, java.util.Collection<org.dbgl.model.aggregate.Profile> profiles, org.dbgl.service.ITextService text, java.util.Set<File> without) {
		return linked(base, profiles).stream().filter(l -> !l.windows() && !without.contains(canonical(l.file())))
				.map(l -> "- " + (l.profile() == null ? l.file().getName() + " (" + text.get("dialog.win9xlinked.noprofile") + ")"
						: l.profile().getTitle() + (l.profile().isDisabled() ? " (" + text.get("dialog.win9xlinked.disabled") + ")": "")))
				.toList();
	}

	private static boolean namesVhd(org.dbgl.model.aggregate.Profile p) {
		try {
			return new String(java.nio.file.Files.readAllBytes(p.getConfigurationCanonicalFile().toPath()), java.nio.charset.StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT)
					.contains(".vhd");
		} catch (IOException e) {
			return false;
		}
	}

	/** the hard disk files of the games built on a Windows: the other VHDs in its folder, by name */
	public static List<File> games(File base) {
		List<File> result = new java.util.ArrayList<>();
		File[] files = base.getParentFile().listFiles(f -> f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".vhd") && !f.getName().equalsIgnoreCase(BASE));
		if (files != null)
			for (File f: files)
				if (isVhd(f, 0))
					result.add(f);
		result.sort(java.util.Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
		return result;
	}

	/**
	 * The Windows gets its checksum noted (SHA-256, in base.sha256 next to it, in the form sha256sum checks) and is
	 * write-protected: what its games are built on must not change any more.
	 *
	 * @return the checksum
	 */
	public static String freeze(File base) throws IOException {
		String sum = checksum(base);
		java.nio.file.Files.write(new File(base.getParentFile(), CHECKSUM).toPath(), (sum + " *" + base.getName() + "\n").getBytes(StandardCharsets.US_ASCII));
		if (!base.setReadOnly())
			throw new IOException(base.getPath());
		return sum;
	}

	/** alpha 59: whether the Windows of a hard disk file was shut down when it ran last; true if that cannot be told */
	public static boolean wasShutDown(File image) {
		try {
			org.dbgl.util.fat.BlockDevice disk = org.dbgl.util.fat.VhdDisk.open(image);
			try {
				return new org.dbgl.util.fat.FatFileSystem(disk).isCleanlyShutDown();
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			return true;
		}
	}

	/** the SHA-256 of a file, in small hexadecimal digits */
	public static String checksum(File file) throws IOException {
		return checksum(file, null);
	}

	/** @param megabytes counts up as the file is read (for a progress bar), may be null */
	public static String checksum(File file, java.util.concurrent.atomic.AtomicInteger megabytes) throws IOException {
		try (java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(file), 1 << 20)) {
			java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
			byte[] buffer = new byte[1 << 20];
			long read = 0;
			for (int n; (n = in.read(buffer)) > 0;) {
				digest.update(buffer, 0, n);
				read += n;
				if (megabytes != null)
					megabytes.set((int)(read >> 20));
			}
			return java.util.HexFormat.of().formatHex(digest.digest());
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IOException(e);
		}
	}

	/**
	 * Whether a Windows is still as it was when it was frozen: its checksum against the one noted then.
	 *
	 * @return null if none is noted (not frozen), else whether they are the same
	 */
	public static Boolean verify(File base) throws IOException {
		return verify(base, null);
	}

	public static Boolean verify(File base, java.util.concurrent.atomic.AtomicInteger megabytes) throws IOException {
		File noted = new File(base.getParentFile(), CHECKSUM);
		if (!noted.isFile())
			return null;
		String[] parts = new String(java.nio.file.Files.readAllBytes(noted.toPath()), StandardCharsets.US_ASCII).strip().split("\\s+");
		if ((parts.length == 0) || (parts[0].length() != 64))
			return null;
		return parts[0].equalsIgnoreCase(checksum(base, megabytes));
	}

	/**
	 * What checking a Windows found.
	 *
	 * @param same     null if no checksum is noted (not frozen), else whether the one of the file is the one noted
	 * @param noted    the checksum noted when it was frozen, null if none
	 * @param now      the checksum of the file, null if none is noted (not worked out then)
	 * @param frozenAt when it was noted (milliseconds), 0 if not
	 */
	public record Verified(Boolean same, String noted, String now, long frozenAt) {
	}

	public static Verified verifyDetails(File base, java.util.concurrent.atomic.AtomicInteger megabytes) throws IOException {
		File noted = new File(base.getParentFile(), CHECKSUM);
		if (!noted.isFile())
			return new Verified(null, null, null, 0);
		String[] parts = new String(java.nio.file.Files.readAllBytes(noted.toPath()), StandardCharsets.US_ASCII).strip().split("\\s+");
		if ((parts.length == 0) || (parts[0].length() != 64))
			return new Verified(null, null, null, 0);
		String now = checksum(base, megabytes);
		return new Verified(parts[0].equalsIgnoreCase(now), parts[0].toLowerCase(Locale.ROOT), now, noted.lastModified());
	}

	/** whether a path has only characters every DOSBox reads the same in a configuration file, whatever its charset (ASCII) */
	public static boolean isPlainPath(File f) {
		return f.getPath().chars().allMatch(c -> (c >= 32) && (c < 127));
	}

	/**
	 * A game as when it was added: its hard disk file created anew on its Windows (VHDMAKE of DOSBox-X, as when it was
	 * added), what was noted of its Windows (the program to start) forgotten. The file there is put aside for it and comes
	 * back if no new one came about.
	 *
	 * @return whether the game has a new file now
	 */
	public static boolean resetGame(org.dbgl.model.aggregate.DosboxVersion dosbox, File game) throws IOException {
		File folder = game.getParentFile(), aside = new File(folder, game.getName() + ".old"), conf = new File(folder, GAME_CONF);
		java.nio.file.Files.move(game.toPath(), aside.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		try {
			java.nio.file.Files.write(conf.toPath(), (String.join(SystemUtils.EOLN, gameConf(game.getName())) + SystemUtils.EOLN).getBytes(StandardCharsets.UTF_8));
			ExecuteUtils.runDosboxWithConf(dosbox, conf, folder);
		} finally {
			conf.delete();
			if (!isDiffVhd(game)) {
				game.delete();
				java.nio.file.Files.move(aside.toPath(), game.toPath());
			}
		}
		if (!aside.exists())
			return false;
		aside.delete();
		Win9xStart.forgetAutostart(game);
		Win9xStart.noteWindows(game, new File(folder, BASE));
		return true;
	}

	/** the write protection off again (the checksum no longer holds and goes): for a Windows that is to be changed */
	public static void unlock(File base) throws IOException {
		// alpha 59: noted first with each game that fits it now, so that it can be told later whether it still does
		for (File game: games(base))
			if (isDiffVhd(game) && (fits(base, game) == Fit.YES))
				try {
					Win9xStart.noteWindows(game, base);
				} catch (IOException e) {
					// told by the times then
				}
		if (!base.setWritable(true))
			throw new IOException(base.getPath());
		new File(base.getParentFile(), CHECKSUM).delete();
	}

	/** a file for a new game in the folder of a Windows, named after its title: plain letters and digits, not there yet */
	public static File freeGame(File folder, String title) {
		String plain = java.text.Normalizer.normalize(org.apache.commons.lang3.StringUtils.defaultString(title), java.text.Normalizer.Form.NFD).replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
		if (plain.length() > 24)
			plain = plain.substring(0, 24);
		if (plain.isEmpty() || plain.equals("base"))
			plain = "game";
		File f = new File(folder, plain + ".vhd");
		for (int i = 2; f.exists(); i++)
			f = new File(folder, plain + i + ".vhd");
		return f;
	}

	/**
	 * The configuration DOSBox-X is started with in the folder of the Windows to create the file of a game: VHDMAKE as tried
	 * by hand (2026-12-19; also with the base write-protected). The file names the base as ".\base.vhd", so the folder can
	 * be moved as a whole.
	 */
	/**
	 * One command for DOSBox-X and nothing else to see: without these settings its welcome text stood in the window for
	 * seconds while the image was made (seen 2026-12-23), as it did at the start of the profiles before
	 */
	private static List<String> withoutBanner(String command) {
		return List.of("[dosbox]", "startbanner=false", "fastbioslogo=true", "[autoexec]", command, "exit");
	}

	public static List<String> gameConf(String file) {
		return withoutBanner("vhdmake -l " + BASE + " " + file);
	}

	/** next to the image of a Windows: what was found on its CD when it was set up (name and language), for the windows that show it */
	public static final String INFO = "base.info";

	/** notes name and language of the Windows next to its image; not being able to is no fault */
	public static void noteInfo(File base, String title, String language) {
		java.util.Properties p = new java.util.Properties();
		p.setProperty("title", org.apache.commons.lang3.StringUtils.defaultString(title));
		p.setProperty("language", org.apache.commons.lang3.StringUtils.defaultString(language));
		try (java.io.Writer out = Files.newBufferedWriter(new File(base.getParentFile(), INFO).toPath(), StandardCharsets.UTF_8)) {
			p.store(out, null);
		} catch (IOException e) {
			// shown without them then
		}
	}

	/** name and language of a Windows as noted when it was set up: {title, language}, each "" if not known */
	public static String[] info(File base) {
		java.util.Properties p = new java.util.Properties();
		File f = new File(base.getParentFile(), INFO);
		if (f.isFile())
			try (java.io.Reader in = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
				p.load(in);
			} catch (IOException | IllegalArgumentException e) {
				// not known
			}
		return new String[] {p.getProperty("title", ""), p.getProperty("language", "")};
	}

	/**
	 * The files a CD image refers to that are not there: the track files of a .cue (FILE lines; a missing one and DOSBox-X
	 * does not attach the CD, or it has no music), the .mdf of an .mds, the .img of a .ccd. Names as the image has them.
	 */
	public static List<String> missingCdFiles(File cd) {
		List<String> missing = new java.util.ArrayList<>();
		if ((cd == null) || !cd.isFile())
			return missing;
		String name = cd.getName(), lower = name.toLowerCase(Locale.ROOT);
		File dir = cd.getAbsoluteFile().getParentFile();
		List<String> wanted = new java.util.ArrayList<>();
		if (lower.endsWith(".mds"))
			wanted.add(name.substring(0, name.length() - 4) + ".mdf");
		else if (lower.endsWith(".ccd"))
			wanted.add(name.substring(0, name.length() - 4) + ".img");
		else if (lower.endsWith(".cue") && (cd.length() < (1 << 20)))
			try {
				java.util.regex.Pattern file = java.util.regex.Pattern.compile("^\\s*FILE\\s+(?:\"([^\"]+)\"|(\\S+))", java.util.regex.Pattern.CASE_INSENSITIVE);
				for (String line: new String(Files.readAllBytes(cd.toPath()), StandardCharsets.ISO_8859_1).split("\\R")) {
					java.util.regex.Matcher m = file.matcher(line);
					if (m.find())
						wanted.add(m.group(1) != null ? m.group(1): m.group(2));
				}
			} catch (IOException e) {
				return missing;
			}
		String[] there = dir.list();
		for (String w: wanted) {
			File f = new File(w.replace('\\', File.separatorChar));
			if (!f.isAbsolute())
				f = new File(dir, f.getPath());
			boolean found = f.isFile();
			if (!found && (there != null) && (f.getParentFile() != null) && f.getParentFile().equals(dir)) // another case of letters: DOSBox-X finds it too
				for (String t: there)
					found |= t.equalsIgnoreCase(f.getName());
			if (!found && !missing.contains(w))
				missing.add(w);
		}
		return missing;
	}

	/** what stands between the CDs of a game in the field of the window */
	public static final String CD_SEPARATOR = ";";

	/** whether what was chosen for a game is its files (a folder or a ZIP file, for its exchange drive) and not a CD */
	public static boolean isFiles(File chosen) {
		return chosen.isDirectory() || chosen.getName().toLowerCase(Locale.ROOT).endsWith(".zip");
	}

	/** the CDs named in the field, each as DOSBox-X is to get it ({@link #cdOf}), in their order */
	public static List<File> cdsOf(String field) {
		List<File> result = new java.util.ArrayList<>();
		for (String part: org.apache.commons.lang3.StringUtils.defaultString(field).split(CD_SEPARATOR))
			if (!part.isBlank())
				result.add(cdOf(new File(part.strip())));
		return result;
	}

	/** the CD of a game as DOSBox-X is to get it: the .cue next to an .iso if there is one (only it tells the audio tracks) */
	public static File cdOf(File chosen) {
		if ((chosen == null) || !chosen.getName().toLowerCase(Locale.ROOT).matches(".*\\.(iso|toast|cdr)"))
			return chosen;
		String stem = chosen.getName().substring(0, chosen.getName().lastIndexOf('.'));
		File[] cues = chosen.getAbsoluteFile().getParentFile().listFiles(f -> f.isFile() && f.getName().equalsIgnoreCase(stem + ".cue"));
		return (cues != null) && (cues.length > 0) ? cues[0]: chosen;
	}
}
