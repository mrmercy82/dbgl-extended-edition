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
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.service.SettingsService;


/**
 * Alpha 61: what a new DOSBox version takes over from the one before it: the files the user put into its folder (ROMs of the
 * MT-32, SoundFonts, shaders, plugins...), and the paths that name them. Everything is copied, the old folder stays as it is.
 */
public final class DosboxHandover {

	public enum State {
		/** the user's own, of a kind DOSBox uses, not in the new folder */
		OWN,
		/** the new folder has one of that name with another content: only replaced if the user says so */
		DIFFERENT,
		/** not known whether it is the user's or came with the old version, or nothing DOSBox uses */
		UNCLEAR,
		/** the empty dosbox-staging.conf that makes DOSBox Staging look for ROMs and shaders beside its program */
		PORTABLE
	}

	/**
	 * files of one folder (or a single one) in the same state
	 *
	 * @param target the name a single file gets in the new folder, null for its own
	 */
	public record Item(String name, State state, List<String> files, long bytes, String target) {

		/** chosen from the start */
		public boolean preselected() {
			return (state == State.OWN) || (state == State.PORTABLE);
		}

		/** of use in a DOSBox of another kind, too: ROMs and SoundFonts are, shaders and plugins are not for sure */
		public boolean forAnyDosbox() {
			return files.stream().allMatch(f -> f.toLowerCase(Locale.ROOT).matches(".*\\.(rom|sf2|sf3|dls)"));
		}
	}

	/** what was copied, and what could not be */
	public record Copied(int files, long bytes, List<String> failed) {
	}

	private static final String PORTABLE_CONF = "dosbox-staging.conf";

	/** folders of things the user adds to a DOSBox */
	private static final Pattern KNOWN_FOLDER = Pattern.compile("(mt-?32|cm-?32l?|sc-?55|sound-?canvas)?[-_ ]?roms?|mt-?32|sound-?canvas|sound-?fonts?|sf2|(gl|pixel)?shaders?|plugins|ultrasnd|mapperfiles");
	/** files DOSBox uses, wherever they lie */
	private static final Pattern KNOWN_FILE = Pattern.compile(".*\\.(rom|sf2|sf3|dls|glsl|glslp|fx|clap|map)");
	/** ROMs and SoundFonts come with no DOSBox but for its own default one */
	private static final Pattern NEVER_SHIPPED = Pattern.compile(".*\\.(rom|sf2|sf3|dls|clap)");
	private static final Pattern PROGRAM = Pattern.compile(".*\\.(exe|dll|bat|cmd|so(\\.[0-9.]+)?|dylib|pdb|appimage)");
	/** written by DOSBox or DBGL: the settings are taken over as such */
	private static final Pattern OF_NO_USE = Pattern.compile("(dosbox[^/]*\\.conf(\\..*)?|.*\\.orig|.*\\.dbglpart|[^/]*\\.conf\\.[0-9-]+\\.bak|stdout\\.txt|stderr\\.txt|[^/]*\\.log|" + Pattern.quote(DosboxPackage.LIST) + "|thumbs\\.db|desktop\\.ini|\\.ds_store)");
	/** what comes with a DOSBox to be read */
	private static final Pattern DOCUMENTS = Pattern.compile("(docs?|documentation|licenses?|manuals?|video codec)/.*|[^/]*(readme|copying|license|news|authors|install|thanks|manual|changelog)[^/]*");

	private static final int MAX_FILES = 50000;

	private DosboxHandover() {
	}

	/** is the new version the successor of the old one: of the same kind and not older? Only then its profiles go along by themselves */
	public static boolean successor(DosboxVersion old, DosboxVersion fresh) {
		return StringUtils.defaultString(old.getFamily()).equalsIgnoreCase(fresh.getFamily()) && (compare(old.getVersion(), fresh.getVersion()) <= 0);
	}

	/** the folder a DOSBox version lies in; of a program of macOS the one its "DOSBox.app" is in */
	public static File folder(DosboxVersion version) {
		File exe = version.getCanonicalExecutable();
		File dir = exe == null ? null: exe.getParentFile();
		for (File f = dir; f != null; f = f.getParentFile())
			if (f.getName().toLowerCase(Locale.ROOT).endsWith(".app"))
				return f.getParentFile();
		return dir;
	}

	/**
	 * The DOSBox versions to take over from, the likely one first: those of the same kind, the newest of them that is older than the
	 * new one, then the other ones. ScummVM is none.
	 */
	public static List<DosboxVersion> sources(String family, String version, Integer id, List<DosboxVersion> all) {
		List<DosboxVersion> older = new ArrayList<>(), same = new ArrayList<>(), others = new ArrayList<>();
		for (DosboxVersion v: all) {
			if (Scummvm.is(v) || ((id != null) && (v.getId() == id)))
				continue;
			if (!StringUtils.defaultString(v.getFamily()).equalsIgnoreCase(family))
				others.add(v);
			else
				(compare(v.getVersion(), version) < 0 ? older: same).add(v);
		}
		older.sort((a, b) -> compare(b.getVersion(), a.getVersion()));
		same.sort((a, b) -> compare(b.getVersion(), a.getVersion()));
		older.addAll(same);
		older.addAll(others);
		return older;
	}

	private static int compare(String a, String b) {
		try {
			return DosboxUpdateChecker.compareVersions(StringUtils.defaultString(a), StringUtils.defaultString(b));
		} catch (NumberFormatException e) {
			return StringUtils.defaultString(a).compareToIgnoreCase(StringUtils.defaultString(b));
		}
	}

	/**
	 * What the user has in the folder of the old version and not in that of the new one.
	 *
	 * @param without folders not looked into although they lie in the old one (other DOSBox versions, the games, DBGL itself)
	 * @param mappers the key mapping file of the old version and that of the new one as their configurations name them, or null: each
	 *                DOSBox Staging has its version in that name
	 */
	public static List<Item> files(File oldDir, File newDir, boolean staging, Collection<File> without, String[] mappers) throws IOException {
		Path from = oldDir.getCanonicalFile().toPath(), to = newDir.getCanonicalFile().toPath();
		if (from.equals(to) || !Files.isDirectory(from))
			return List.of();
		Set<Path> skipped = new java.util.HashSet<>();
		skipped.add(to);
		for (File f: without) {
			Path p = f.getCanonicalFile().toPath();
			if (!from.equals(p) && !from.startsWith(p))
				skipped.add(p);
		}
		Map<String, String> shipped = DosboxPackage.read(oldDir);
		Map<String, List<String>> files = new java.util.TreeMap<>();
		Map<String, Long> bytes = new java.util.HashMap<>();
		int[] count = {0};
		Files.walkFileTree(from, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
				return skipped.contains(dir) || dir.getFileName().toString().endsWith(".app") ? FileVisitResult.SKIP_SUBTREE: FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
				if (++count[0] > MAX_FILES)
					return FileVisitResult.TERMINATE;
				if (!attrs.isRegularFile()) { // (a link to a folder is not entered by itself)
					if (Files.isDirectory(file) && file.getParent().equals(from) && KNOWN_FOLDER.matcher(file.getFileName().toString().toLowerCase(Locale.ROOT)).matches())
						try (java.util.stream.Stream<Path> linked = Files.walk(file, 6, java.nio.file.FileVisitOption.FOLLOW_LINKS)) {
							for (Path f: (Iterable<Path>)linked.filter(Files::isRegularFile)::iterator)
								visitFile(f, Files.readAttributes(f, BasicFileAttributes.class));
						} catch (java.io.UncheckedIOException e) {
							return FileVisitResult.CONTINUE; // not readable, or a link in a circle
						}
					if (!Files.isRegularFile(file))
						return FileVisitResult.CONTINUE;
				}
				String relative = from.relativize(file).toString().replace('\\', '/');
				State state = stateOf(file, relative, to.resolve(from.relativize(file)), to, shipped);
				if (state != null) {
					String group = state.ordinal() + "|" + groupOf(relative, state);
					files.computeIfAbsent(group, k -> new ArrayList<>()).add(relative);
					bytes.merge(group, Files.size(file), Long::sum);
				}
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(Path file, IOException e) {
				return FileVisitResult.CONTINUE; // not readable: not copied
			}
		});
		List<Item> result = new ArrayList<>();
		if (staging && Files.isRegularFile(from.resolve(PORTABLE_CONF)) && !Files.exists(to.resolve(PORTABLE_CONF)))
			result.add(new Item(PORTABLE_CONF, State.PORTABLE, List.of(PORTABLE_CONF), 0, null));
		files.forEach((group, names) -> {
			int bar = group.indexOf('|');
			State state = State.values()[Integer.parseInt(group.substring(0, bar))];
			String target = names.size() == 1 ? mapperName(names.get(0), mappers): null;
			if ((target == null) || !Files.exists(to.resolve(target)))
				result.add(new Item(group.substring(bar + 1), state, List.copyOf(names), bytes.get(group), target));
		});
		return result;
	}

	/** "mapper-sdl2-0.83.0.map" for a DOSBox that wants "mapper-sdl2-0.83.1.map": under that name; null for any other file */
	private static String mapperName(String relative, String[] mappers) {
		if ((mappers == null) || StringUtils.isAnyBlank(mappers) || !relative.equalsIgnoreCase(mappers[0]) || mappers[0].equalsIgnoreCase(mappers[1]) || mappers[1].matches(".*[\\\\/].*"))
			return null;
		String digits = "\\d+(\\.\\d+)+"; // of the same kind: the files of SDL 1 and SDL 2 are not
		return mappers[0].replaceAll(digits, "*").equalsIgnoreCase(mappers[1].replaceAll(digits, "*")) ? mappers[1]: null;
	}

	/** @return null for a file that is not to be taken over */
	private static State stateOf(Path file, String relative, Path counterpart, Path to, Map<String, String> shipped) throws IOException {
		String key = DosboxPackage.key(relative), top = key.contains("/") ? key.substring(0, key.indexOf('/')): "";
		if (OF_NO_USE.matcher(key).matches())
			return null;
		boolean there = Files.exists(counterpart);
		boolean known = KNOWN_FOLDER.matcher(top).matches() || KNOWN_FILE.matcher(key).matches();
		boolean program = PROGRAM.matcher(key).matches() && !top.equals("plugins");
		if (shipped != null) {
			String crc = shipped.get(key);
			if ((crc != null) && crc.equals(DosboxPackage.crc(file)))
				return null; // as it came
			if (there)
				return sameContent(file, counterpart) || (program && (crc == null)) ? null: State.DIFFERENT;
			return known && !program ? State.OWN: State.UNCLEAR;
		}
		// nothing noted for that folder: what the new version has too came with both, unless it is of a kind that never does
		if (there)
			return NEVER_SHIPPED.matcher(key).matches() && !sameContent(file, counterpart) ? State.DIFFERENT: null;
		if (program || DOCUMENTS.matcher(key).matches())
			return null;
		// a folder the new version has as well (shaders of DOSBox-X): a file missing there may be one it no longer brings
		boolean sharedFolder = !top.isEmpty() && Files.isDirectory(to.resolve(relative.substring(0, relative.indexOf('/')))) && !NEVER_SHIPPED.matcher(key).matches();
		return known && !sharedFolder ? State.OWN: State.UNCLEAR;
	}

	/** how files are listed: by their folder (that of the resources of DOSBox Staging two deep), those that differ each by itself */
	private static String groupOf(String relative, State state) {
		int slash = relative.indexOf('/');
		if ((slash < 0) || (state == State.DIFFERENT))
			return relative;
		int second = relative.indexOf('/', slash + 1);
		return relative.substring(0, relative.toLowerCase(Locale.ROOT).startsWith("resources/") && (second > 0) ? second: slash);
	}

	private static boolean sameContent(Path a, Path b) throws IOException {
		return Files.isRegularFile(b) && (Files.size(a) == Files.size(b)) && (Files.mismatch(a, b) == -1);
	}

	/**
	 * Copy the files chosen. One that replaces another keeps that beside it ("name.orig"). A file that fails is named, the others
	 * are copied all the same.
	 *
	 * @param kilobytes counts up as they are copied
	 */
	public static Copied copy(File oldDir, File newDir, List<Item> chosen, AtomicInteger kilobytes, BooleanSupplier cancelled) {
		int files = 0;
		long bytes = 0;
		List<String> failed = new ArrayList<>();
		for (Item item: chosen)
			for (String name: item.files()) {
				if (cancelled.getAsBoolean())
					return new Copied(files, bytes, failed);
				Path from = oldDir.toPath().resolve(name), to = newDir.toPath().resolve(item.target() != null ? item.target(): name);
				try {
					if (item.state() == State.PORTABLE) {
						Files.writeString(to, "# Written by DBGL: with this file DOSBox Staging looks for ROMs, SoundFonts and shaders in this folder\r\n", StandardCharsets.UTF_8);
						files++;
						continue;
					}
					Files.createDirectories(to.getParent());
					Path part = to.resolveSibling(to.getFileName() + ".dbglpart");
					try {
						Files.copy(from, part, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
						if (Files.exists(to)) {
							Path kept = to.resolveSibling(to.getFileName() + ".orig");
							if (!Files.exists(kept))
								Files.move(to, kept);
						}
						Files.move(part, to, StandardCopyOption.REPLACE_EXISTING);
					} finally {
						Files.deleteIfExists(part);
					}
					files++;
					bytes += Files.size(to);
					kilobytes.set((int)Math.min(Integer.MAX_VALUE, bytes >> 10));
				} catch (IOException | RuntimeException e) {
					failed.add(name);
				}
			}
		return new Copied(files, bytes, failed);
	}

	/**
	 * Paths into the folder of the old version, in the text of a configuration: into the new one, where the file or folder is there.
	 * Others stay (they still work as long as the old folder is there). The folder itself, without anything behind it, stays too.
	 *
	 * @param text    as read byte by byte ({@link ConfTakeover#read})
	 * @param dosroot paths may be written relative to it
	 */
	public static String movePaths(String text, File oldDir, File newDir, File dosroot) {
		Map<String, String> forms = new LinkedHashMap<>();
		String from = oldDir.getPath(), to = newDir.getPath();
		forms.put(from, to);
		String relativeFrom = relative(dosroot, oldDir), relativeTo = relative(dosroot, newDir);
		if (relativeFrom != null)
			forms.put(relativeFrom, relativeTo != null ? relativeTo: to);
		String result = text;
		for (Map.Entry<String, String> form: forms.entrySet())
			for (boolean utf8: new boolean[] {false, true}) {
				String written = utf8 ? bytewise(form.getKey()): form.getKey();
				if (utf8 && written.equals(form.getKey()))
					continue;
				result = movePaths(result, written, utf8 ? bytewise(form.getValue()): form.getValue(), newDir, utf8);
			}
		return result;
	}

	/** a text as it looks when its UTF-8 is read byte by byte */
	private static String bytewise(String s) {
		return new String(s.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
	}

	private static String movePaths(String text, String from, String to, File newDir, boolean utf8) {
		String separated = java.util.Arrays.stream(from.split("[\\\\/]", -1)).map(Pattern::quote).collect(java.util.stream.Collectors.joining("[\\\\/]"));
		Matcher m = Pattern.compile("(?<=^|[\\s\"'=])" + separated + "([\\\\/][^\"'\\r\\n;|<>*?]+)", Pattern.MULTILINE | (SystemUtils.IS_WINDOWS ? Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE: 0)).matcher(text);
		StringBuilder out = new StringBuilder();
		int at = 0;
		while (m.find(at)) {
			// the path may be followed by more on its line ("soundfont = ...\\name.sf2 50", "mount u ...\\ULTRASND -t dir"): the longest
			// part of it that is there
			String behind = m.group(1);
			String there = null;
			for (String tried = behind.stripTrailing(); !tried.isEmpty() && (there == null);) {
				String name = utf8 ? new String(tried.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8): tried;
				if ((name.length() > 1) && new File(newDir, name.substring(1).replace('\\', '/')).exists())
					there = tried;
				int space = tried.lastIndexOf(' ');
				tried = space < 0 ? "": tried.substring(0, space).stripTrailing();
			}
			int end = there == null ? m.start(1): m.start(1) + there.length();
			out.append(text, at, m.start()).append(there == null ? text.substring(m.start(), m.start(1)): to + there);
			at = end;
		}
		return out.append(text.substring(at)).toString();
	}

	private static String relative(File dosroot, File dir) {
		try {
			String r = dosroot.getCanonicalFile().toPath().relativize(dir.getCanonicalFile().toPath()).toString();
			return r.isEmpty() ? null: r;
		} catch (IOException | IllegalArgumentException e) {
			return null; // on another drive
		}
	}

	public static boolean isStaging(DosboxVersion v) {
		return SettingsService.STAGING_DOSBOX_FAM.title_.equalsIgnoreCase(v.getFamily());
	}
}
