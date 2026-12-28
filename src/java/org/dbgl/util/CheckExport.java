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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.constants.Constants;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.util.ProfileFindings.Finding;


/**
 * Alpha 53: the results of "Check profiles" with the configuration files of the profiles, as one text to send to the
 * developer of DBGL, so that the checks can be improved with real collections. Left out: notes, links, own fields, play
 * times. Replaced before the text is shown: the folders of DBGL, of the games (dosroot) and of the user, the user name, the
 * name of the computer and e-mail addresses. Alpha 60: with the lines about sound in the settings of the games. The user sees the whole text before saving it.
 */
public final class CheckExport {

	private static final int MAX_CONF = 64 * 1024;
	private static final Pattern USER_DIR = Pattern.compile("(?i)(?:[A-Z]:[\\\\/](?:Users|Documents and Settings)|/home|/Users)[\\\\/](?!<)[^\\\\/\"<>|\\r\\n]+");
	private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

	/** worked out once for an export */
	private static volatile Map<String, String> replaced_;

	private CheckExport() {
	}

	/** the text, already anonymous */
	public static String text(List<Profile> profiles, ProfileFindings.Result result, List<DosboxVersion> versions) {
		return text(profiles, result, versions, new java.util.concurrent.atomic.AtomicInteger());
	}

	/** @param done counts the profiles that are through */
	public static String text(List<Profile> profiles, ProfileFindings.Result result, List<DosboxVersion> versions, java.util.concurrent.atomic.AtomicInteger done) {
		replaced_ = replacements();
		StringBuilder sb = new StringBuilder();
		sb.append("# DBGL check export (anonymous)\n");
		sb.append("# ").append(Constants.PROGRAM_NAME_SHORT).append(' ').append(Constants.PROGRAM_VERSION).append(", ").append(System.getProperty("os.name")).append(", Java ")
				.append(System.getProperty("java.version")).append('\n');
		sb.append("# profiles: ").append(profiles.size()).append("\n\n");
		sb.append("== DOSBox versions\n");
		for (DosboxVersion v: versions)
			sb.append("- ").append(v.getTitle()).append(" | ").append(v.getFamily()).append(' ').append(v.getVersion()).append(" | ").append(v.getConfigurationCanonicalFile()).append('\n');
		if (result != null)
			for (Finding f: result.versions())
				sb.append("  ! ").append(f.kind()).append(" | ").append(oneLine(f.text())).append('\n');
		List<Profile> sorted = new ArrayList<>(profiles);
		sorted.sort(Comparator.comparingInt(Profile::getId));
		for (Profile p: sorted) {
			sb.append("\n== ").append(p.getId()).append(" | ").append(p.getTitle()).append(" | ").append(p.getDosboxVersion() == null ? "-": p.getDosboxVersion().getTitle()).append('\n');
			if (p.hasSetup())
				sb.append("setup: ").append(p.getSetupString()).append('\n');
			for (String alt: p.getAltExeStrings())
				if (StringUtils.isNotBlank(alt))
					sb.append("further program: ").append(alt).append('\n');
			List<Finding> list = result == null ? null: result.profiles().get(p);
			if (list != null)
				for (Finding f: list)
					sb.append("! ").append(f.kind()).append(" | ").append(oneLine(f.text())).append(f.solution() == null ? "": " | fix: " + f.solution()).append('\n');
			File conf = p.getConfigurationCanonicalFile();
			try {
				if ((conf != null) && conf.isFile()) {
					String text = decode(Files.readAllBytes(conf.toPath())).replace("\r\n", "\n");
					if (text.length() > MAX_CONF)
						text = text.substring(0, MAX_CONF) + "\n...";
					sb.append("--- ").append(conf.getName()).append('\n').append(text.strip()).append("\n---\n");
				} else {
					sb.append("--- configuration file missing\n");
				}
			} catch (IOException e) {
				sb.append("--- configuration file not readable\n");
			}
			try {
				sb.append(soundFiles(p));
			} catch (RuntimeException e) {
				sb.append("--- game files not readable\n");
			}
			done.incrementAndGet();
		}
		return anonymous(sb.toString(), replaced_);
	}

	/** UTF-8 if it is that (as DOSBox Staging and DOSBox-X have it): else umlauts were garbled, and a folder with one not replaced */
	static String decode(byte[] bytes) {
		try {
			return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
		} catch (java.nio.charset.CharacterCodingException e) {
			return new String(bytes, StandardCharsets.ISO_8859_1);
		}
	}

	private static final Pattern SOUND_LINE = Pattern.compile("(?i)sound|snd|sfx|\\bdigi(?!t)|digital(?!axes)|music|midi|mpu|blaster|adlib|\\bopl|roland|mt-?32|gravis|ultra|\\bgus|\\birq|\\bdma|interrupt|speech|voice|fxdevice"
			+ "|\\b(?:0x)?(?:2[2468]0|3[03]0)h?\\b|\\bA2[2468]0\\b");
	/** files that are read by people or made by others than the setup of a game */
	private static final java.util.Set<String> NO_SETTINGS = java.util.Set.of("txt", "doc", "diz", "nfo", "me", "1st", "hlp", "htm", "html", "pdf", "log", "conf", "map", "url", "lst", "for", "wri", "rtf",
		"exe", "com", "dll", "ovl", "drv", "adv", "mdi", "dig", "bnk", "snd", "tab", "voc", "wav", "mid", "xmi", "hmi", "hmp", "raw", "cmd");
	/** files with much about sound in them that say nothing about the settings of the game: patch lists, those of Windows */
	private static final Pattern NOISE = Pattern.compile("(?i)ultramid\\.ini|patches\\.ini|um20.*\\.ini|(?:system|win|control|progman|winfile|mplayer|qtw)\\.ini|readme|read|help|quotes");
	private static final java.util.Set<String> SETTINGS = java.util.Set.of("cfg", "ini", "set", "cnf", "inf", "opt", "prf", "bat");
	private static final Pattern SETTINGS_NAME = Pattern.compile("(?i).*(?:sound|snd|setup|config|cfg|midi|music|blaster).*");
	private static final int MAX_FILE = 16 * 1024, MAX_LINES = 30, MAX_FILES = 12, MAX_LINE = 120, MAX_BINARY = 256, MAX_HEX = 96;

	/**
	 * Alpha 60: what the small files of settings of a game say about sound, so that DBGL can learn the formats of more games:
	 * of files of text only the lines that look like sound, of short binary ones the first bytes. Only names, no paths; what
	 * DBGL understands of them already comes first.
	 */
	private static String soundFiles(Profile p) {
		if (!p.getConfiguration().getAutoexec().isDos())
			return "";
		File main = ProfileChecks.gameMain(p.getConfiguration().getAutoexec());
		if (main == null)
			main = ProfileChecks.imageMain(p.getConfiguration().getAutoexec());
		return main == null ? "": soundFiles(main, GameHints.overlaysOf(main, p.getNettoMountingPoints()));
	}

	static String soundFiles(File main, List<File> overlays) {
		StringBuilder sb = new StringBuilder();
		List<GameHints.GameFile> all = GameHints.files(main, overlays);
		for (GameHints.Sound s: GameHints.soundOf(main, all, true))
			sb.append("sound understood: ").append(oneLine(s.file())).append(" = ").append((s.device() + " " + s.blaster()).strip()).append('\n');
		int files = 0;
		for (GameHints.GameFile gf: all) {
			String ext = org.apache.commons.io.FilenameUtils.getExtension(gf.name()).toLowerCase(Locale.ROOT);
			if (NO_SETTINGS.contains(ext) || (ext.equals("bat") && !gf.name().equalsIgnoreCase(main.getName())) || NOISE.matcher(gf.name()).matches())
				continue;
			boolean settings = SETTINGS.contains(ext) || SETTINGS_NAME.matcher(gf.name()).matches();
			if (!settings && !ext.isEmpty() && !ext.equals("dat"))
				continue;
			long size = gf.length();
			if ((size == 0) || (size > MAX_FILE))
				continue;
			byte[] bytes = gf.bytes();
			if (bytes == null)
				continue;
			String content = isText(bytes) ? soundLines(new String(bytes, StandardCharsets.ISO_8859_1)): settings && (size <= MAX_BINARY) && hasSound(bytes) ? hex(bytes): "";
			if (content.isEmpty())
				continue;
			if (++files > MAX_FILES) {
				sb.append("sound file: ...\n");
				break;
			}
			sb.append("sound file: ").append(gf.shown()).append(" (").append(size).append(")\n").append(content);
		}
		return sb.toString();
	}

	/** a file of numbers: with the port of a sound card or an MPU-401 in it, a number of HMI, or the name of a driver */
	private static boolean hasSound(byte[] b) {
		for (int i = 0; i + 1 < b.length; i++) {
			int v = (b[i] & 0xFF) | ((b[i + 1] & 0xFF) << 8);
			if ((v == 0x220) || (v == 0x240) || (v == 0x330) || (v == 0x300) || (v == 0x388) || ((v >= 0xE000) && (v <= 0xE02A)) || ((v >= 0xA001) && (v <= 0xA00A)))
				return true;
		}
		return new String(b, StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT).matches("(?s).*\\.(?:adv|dll|dig|mdi|sdr|drv).*");
	}

	private static boolean isText(byte[] bytes) {
		int other = 0;
		for (byte b: bytes) {
			if (b == 0)
				return false;
			if (((b & 0xFF) < 32) && (b != '\n') && (b != '\r') && (b != '\t') && (b != 26))
				other++;
		}
		return other * 20 <= bytes.length;
	}

	private static String soundLines(String text) {
		StringBuilder sb = new StringBuilder();
		int n = 0;
		String section = null;
		boolean shown = false, sound = false;
		for (String raw: text.split("\\R|\\x1A")) {
			String line = raw.strip().replaceAll("\\p{Cntrl}+", " ");
			if (line.startsWith("[") && line.endsWith("]")) {
				section = line;
				shown = false;
				sound = SOUND_LINE.matcher(line).find();
			} else if (SOUND_LINE.matcher(line).find() || (sound && line.contains("="))) {
				if (++n > MAX_LINES)
					return sb.append("  ...\n").toString();
				if ((section != null) && !shown)
					sb.append("  ").append(section).append('\n');
				shown = true;
				sb.append("  ").append(StringUtils.abbreviate(line, MAX_LINE)).append('\n');
			}
		}
		return sb.toString();
	}

	/** the first bytes as numbers; nothing where a name of this computer or its user is in them (it could not be replaced) */
	private static String hex(byte[] bytes) {
		String text = new String(bytes, StandardCharsets.ISO_8859_1);
		if (!anonymous(text, replaced_ == null ? replacements(): replaced_).equals(text))
			return "";
		StringBuilder sb = new StringBuilder("  hex");
		for (int i = 0; i < Math.min(bytes.length, MAX_HEX); i++)
			sb.append(String.format(" %02x", bytes[i] & 0xFF));
		// and as text, so that whoever sends it sees what is in it
		return sb.append(bytes.length > MAX_HEX ? " ...": "").append("\n  text |").append(StringUtils.left(text, MAX_HEX).replaceAll("[^\\x20-\\x7E]", ".")).append("|\n").toString();
	}

	private static String oneLine(String s) {
		return StringUtils.defaultString(s).replaceAll("\\R", " / ");
	}

	/** what is replaced by what: the folders of this computer and the names that tell who uses it */
	static Map<String, String> replacements() {
		Map<String, String> r = new LinkedHashMap<>();
		org.dbgl.service.FileLocationService fl = org.dbgl.service.FileLocationService.getInstance();
		r.put(path(fl.getDosroot()), "<DOSROOT>");
		r.put(path(fl.getDataDir()), "<DBGL>");
		r.put(System.getProperty("user.home"), "<HOME>");
		r.put(System.getProperty("user.name"), "<USER>");
		r.put(System.getenv("COMPUTERNAME"), "<PC>");
		r.put(System.getenv("HOSTNAME"), "<PC>");
		return r;
	}

	private static String path(File f) {
		try {
			return f == null ? null: f.getCanonicalPath();
		} catch (IOException e) {
			return f.getAbsolutePath();
		}
	}

	/**
	 * the text with e-mail addresses and these replaced, the longest first: paths with \ and / and in any case (Windows), names
	 * only as whole words
	 */
	static String anonymous(String text, Map<String, String> replacements) {
		List<Map.Entry<String, String>> list = new ArrayList<>();
		for (Map.Entry<String, String> e: replacements.entrySet())
			if ((e.getKey() != null) && (e.getKey().strip().length() >= 3))
				list.add(Map.entry(e.getKey().strip(), e.getValue()));
		list.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
		String result = EMAIL.matcher(text).replaceAll("<EMAIL>"); // first: a name in it would be replaced alone
		for (Map.Entry<String, String> e: list) {
			String key = e.getKey();
			boolean isPath = key.contains("/") || key.contains("\\");
			if (isPath) {
				// the separators either way, and the case as Windows ignores it
				StringBuilder rx = new StringBuilder("(?i)");
				for (char c: key.toCharArray())
					rx.append(((c == '/') || (c == '\\')) ? "[\\\\/]": Pattern.quote(String.valueOf(c)));
				result = result.replaceAll(rx.toString(), Matcher.quoteReplacement(e.getValue()));
			} else {
				result = result.replaceAll("(?i)(?<![\\p{L}\\p{N}])" + Pattern.quote(key) + "(?![\\p{L}\\p{N}])", Matcher.quoteReplacement(e.getValue()));
			}
		}
		// the folder of another user of this or another computer (an old path in a configuration): its name as well
		return USER_DIR.matcher(result).replaceAll("<HOME>");
	}

	/** the name suggested for the file */
	public static String fileName() {
		return "dbgl-check-export-" + java.time.LocalDate.now().toString().toLowerCase(Locale.ROOT) + ".txt";
	}
}
