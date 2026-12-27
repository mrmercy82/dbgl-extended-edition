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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.conf.mount.DirMount;
import org.dbgl.model.conf.mount.ImageMount;
import org.dbgl.model.conf.mount.Mount;


/**
 * alpha 52: the DOS games in a folder that no profile has yet. Each folder in the chosen folder is a game (the way most keep
 * their games: D:\DOS\Doom, D:\DOS\Keen4); it counts when it holds a DOS program (an .EXE that is not a Windows program, a
 * .COM) and no profile starts a program in it, mounts it or something in it. A profile that mounts the chosen folder itself
 * (or one above it) as drive C: does not count for the folders in it. Games of GOG or Steam (with their own DOSBox) are left to
 * their own import. Nothing is changed; the profiles are made by the import window, with a start file guessed.
 */
public final class UnlinkedGames {

	/** a folder of a game: the DOS programs in it (the most likely start file first), the setup program if there is one */
	public record Game(File dir, List<File> programs, File main, File setup, String params) {
		public Game(File dir, List<File> programs, File main, File setup) {
			this(dir, programs, main, setup, "");
		}
	}

	/** what was found, and how many folders were left out: had a profile, only Windows programs, a store game's DOSBox, nothing */
	public record Result(List<Game> games, int linked, int windows, int store, int empty) {
	}

	static final int MAX_DEPTH = 4;
	static final int MAX_FILES = 20_000;

	/** programs that are not the game: installers, helpers, DOS extenders */
	static final Pattern NOT_MAIN = Pattern.compile("(?i)(setup|install|instal|config|setsound|sndsetup|soundset|sound|uninst|unins\\d*|unzip|pkunzip|lha|arj|dos4gw|dos32a|pmode\\w*|cwsdpmi|rtm|dpmi\\w*|"
			+ "readme|read|catalog|order|patch|update|chkdsk|mem|debug|edit|cmd|command|keyb|mouse|vesa\\w*|univbe|uvconfig|drvinst|ipxsetup|nullmod|serial|modem|"
			+ "smartdrv|himem|emm386|mscdex|share|doskey|setver|ramdrive|scandisk|defrag|format|fdisk|sys|attrib|xcopy|deltree|choice|mode|label|subst|append)\\.(exe|com|bat)"); // TEST26: tools of DOS, no game
	static final Pattern SETUP = Pattern.compile("(?i)(setup|install|config|setsound|sndsetup|soundset)\\w*\\.(exe|com|bat)");

	private UnlinkedGames() {
	}

	/** the folders the profiles use: where their program is, what they mount (folders, images) */
	public static List<File> usedBy(List<Profile> profiles) {
		List<File> result = new ArrayList<>();
		for (Profile p: profiles) {
			try {
				File g = p.getCombinedConfiguration().getAutoexec().getCanonicalGameDir();
				if (g != null)
					result.add(g);
				for (Mount m: p.getConfiguration().getAutoexec().getMountingpoints()) {
					if (m instanceof DirMount dm && (dm.getCanonicalPath() != null))
						result.add(dm.getCanonicalPath());
					else if (m instanceof ImageMount im && (im.getCanonicalImgPaths() != null))
						for (File img: im.getCanonicalImgPaths())
							result.add(img);
				}
			} catch (RuntimeException e) {
				// a profile without its configuration: nothing of it
			}
		}
		return result;
	}

	/** whether a profile uses this game folder: something in it, or it in a folder a profile mounts that is not the chosen one or above it */
	static boolean linked(File game, File root, List<File> used) {
		java.nio.file.Path g = game.toPath(), r = root.toPath();
		for (File u: used) {
			java.nio.file.Path p = u.toPath();
			if (p.startsWith(g))
				return true;
			if (g.startsWith(p) && !r.startsWith(p))
				return true;
		}
		return false;
	}

	public static Result find(File chosen, List<File> used, Consumer<File> progress, BooleanSupplier cancelled) {
		return find(chosen, used, List.of(), progress, cancelled);
	}

	/** DOSBox and ScummVM themselves: their programs, found anywhere in a game folder */
	static final java.util.Set<String> EMULATORS = java.util.Set.of("dosbox.exe", "dosbox-x.exe", "dosbox_with_debugger.exe", "dosbox-staging.exe", "scummvm.exe");

	/**
	 * alpha 53: also with the folders of the DOSBox versions entered in DBGL (programs): such a folder, one in it or one with it
	 * inside is left out without being counted, as is a folder with a DOSBox or ScummVM program at its top (a DOSBox installation,
	 * not a game: games of GOG and Steam have their DOSBox in a folder below and are counted as such).
	 */
	public static Result find(File chosen, List<File> used, List<File> programs, Consumer<File> progress, BooleanSupplier cancelled) {
		return find(chosen, used, programs, progress, cancelled, false);
	}

	/**
	 * TEST a55-6: the chosen folder itself as the one game folder ("Import games from folder" on the folder of a game): the
	 * folders in it are parts of the game (WINDOWS, CD, SB16 ...), not games of their own
	 */
	public static Result findSingle(File chosen, List<File> used, List<File> programs) {
		return find(chosen, used, programs, null, null, true);
	}

	/**
	 * TEST a55-6: the chosen folder looks like one game rather than a folder of games: programs right in it, a Windows in a folder
	 * right in it (WIN.COM with its SYSTEM.INI), or an image of a CD right in it or in a folder right in it. Asked then
	 */
	public static boolean looksLikeOneGame(File dir) {
		File[] files = dir == null ? null: dir.listFiles();
		if (files == null)
			return false;
		for (File f: files) {
			String name = f.getName().toLowerCase(java.util.Locale.ROOT);
			if (f.isFile() && (name.matches(".*\\.(exe|com|bat)") || name.matches(".*\\.(iso|cue|chd|toast|cdr)"))) // alpha 56: .chd
				return true;
			if (f.isDirectory()) {
				File winCom = Win3x.file(f, "WIN.COM"), systemIni = Win3x.file(f, "SYSTEM.INI");
				if ((winCom != null) && winCom.isFile() && (systemIni != null) && systemIni.isFile())
					return true;
				File[] in = f.listFiles(g -> g.isFile() && g.getName().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(iso|cue|chd|toast|cdr)"));
				if ((in != null) && (in.length > 0))
					return true;
			}
		}
		return false;
	}

	private static Result find(File chosen, List<File> used, List<File> programs, Consumer<File> progress, BooleanSupplier cancelled, boolean single) {
		File root;
		try {
			root = chosen.getCanonicalFile();
		} catch (IOException e) {
			root = chosen.getAbsoluteFile();
		}
		List<File> canonicalUsed = new ArrayList<>();
		for (File u: used)
			try {
				canonicalUsed.add(u.getCanonicalFile());
			} catch (IOException e) {
				canonicalUsed.add(u.getAbsoluteFile());
			}
		List<java.nio.file.Path> emulators = new ArrayList<>();
		for (File p: programs) {
			if (p == null)
				continue;
			java.nio.file.Path e;
			try {
				e = p.getCanonicalFile().toPath();
			} catch (IOException x) {
				e = p.getAbsoluteFile().toPath();
			}
			if (!root.toPath().startsWith(e)) // a DOSBox in the chosen folder or above it (e.g. DBGL's own folder): not for all
				emulators.add(e);
		}
		List<Game> games = new ArrayList<>();
		int linked = 0, windows = 0, store = 0, empty = 0;
		File[] dirs = single ? new File[] {root}: root.listFiles(f -> f.isDirectory() && !f.getName().startsWith(".") && !Files.isSymbolicLink(f.toPath()));
		File top = single && (root.getParentFile() != null) ? root.getParentFile(): root; // the folder the game folders are in
		if (dirs == null)
			return new Result(games, 0, 0, 0, 0);
		java.util.Arrays.sort(dirs, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
		for (File dir: dirs) {
			if ((cancelled != null) && cancelled.getAsBoolean())
				break;
			if (progress != null)
				progress.accept(dir);
			java.nio.file.Path d = dir.toPath();
			if (emulators.stream().anyMatch(p -> p.startsWith(d) || d.startsWith(p)) || emulatorAtTop(dir))
				continue;
			if (linked(dir, top, canonicalUsed)) {
				linked++;
				continue;
			}
			List<File> dos = new ArrayList<>();
			int[] count = {0, 0}; // files looked at, Windows programs
			boolean[] dosbox = {false};
			collect(dir, 0, dos, count, dosbox);
			if (dosbox[0]) {
				store++;
				continue;
			}
			if (dos.isEmpty()) {
				if (count[1] > 0)
					windows++;
				else
					empty++;
				continue;
			}
			dos.sort(order(dir));
			File setup = dos.stream().filter(f -> SETUP.matcher(f.getName()).matches()).findFirst().orElse(null);
			// TEST26: a Windows in the game folder (WIN.COM with its SYSTEM.INI): the game runs in it, Windows starts it
			String[] win = windowsStart(dir, dos);
			if (win != null) {
				File winCom = new File(win[0]);
				games.add(new Game(dir, dos, winCom, setup == winCom ? null: setup, win[1]));
				continue;
			}
			games.add(new Game(dir, dos, dos.get(0), setup == dos.get(0) ? null: setup));
		}
		return new Result(games, linked, windows, store, empty);
	}

	/**
	 * TEST26: a game folder with Windows in it (a WIN.COM among the DOS programs, its SYSTEM.INI next to it): {WIN.COM, what to
	 * give it}. If Windows starts a program itself (after WIN, "run=", "load=", the shell of SYSTEM.INI), WIN.COM alone; else the
	 * one program of the groups of the Program Manager outside the folder of Windows, if there is exactly one. Null without Windows.
	 */
	static String[] windowsStart(File dir, List<File> dos) {
		for (File f: dos) {
			if (!f.getName().equalsIgnoreCase("win.com"))
				continue;
			Win3x.Install in = Win3x.of(f);
			if (in == null)
				continue;
			if (startsItself(in, dir)) // alpha 55: also the startup group
				return new String[] {f.getPath(), ""};
			List<Win3x.GroupItem> own = Win3x.ownPrograms(in, Win3x.groups(in, List.of()), List.of());
			return new String[] {f.getPath(), own.size() == 1 ? own.get(0).program(): ""};
		}
		return null;
	}

	/**
	 * alpha 55: for a game of Windows 3.x recognized in a folder (see OwnKnownGames): the WIN.COM of the Windows among its
	 * programs, and what to give it so that it starts that program: nothing if Windows starts a program itself (after WIN,
	 * "run=", "load=", the shell of SYSTEM.INI), else the path of the program learned on drive C:, which is the folder of the
	 * game. Null without Windows
	 */
	public static String[] windowsStarting(File dir, File program) {
		List<File> winComs = new ArrayList<>(); // any case of the name (the list of programs of the import has upper case only)
		try (java.util.stream.Stream<java.nio.file.Path> walk = Files.walk(dir.toPath(), MAX_DEPTH)) {
			walk.filter(f -> f.getFileName().toString().equalsIgnoreCase("win.com") && Files.isRegularFile(f)).limit(10).forEach(f -> winComs.add(f.toFile()));
		} catch (IOException | java.io.UncheckedIOException e) {
			return null;
		}
		String[] win = windowsStart(dir, winComs);
		if (win == null)
			return null;
		if (win[1].isEmpty() && startsItself(Win3x.of(new File(win[0])), dir)) // as the import of games without profile has it
			return new String[] {win[0], ""};
		java.nio.file.Path rel;
		try {
			rel = dir.toPath().toAbsolutePath().normalize().relativize(program.toPath().toAbsolutePath().normalize());
		} catch (IllegalArgumentException e) {
			return null;
		}
		if (rel.startsWith(".."))
			return null;
		return new String[] {win[0], "C:\\" + rel.toString().replace('/', '\\')};
	}

	/**
	 * alpha 55: Windows starts a program by itself: run=, load=, a shell of its own, the startup group (its group file found with
	 * the folder of the game as C:, as the import mounts it)
	 */
	static boolean startsItself(Win3x.Install in, File gameDir) {
		if (in == null)
			return false;
		if (!Win3x.started(in, "").isEmpty())
			return true;
		List<Mount> mounts = new ArrayList<>();
		try {
			mounts.add(org.dbgl.model.factory.MountFactory.create("mount C \"" + gameDir.getPath() + "\""));
		} catch (RuntimeException | org.dbgl.exception.InvalidMountstringException e) {
			// the groups found without drives only
		}
		return !Win3x.startupPrograms(in, mounts).isEmpty();
	}

	/**
	 * alpha 55: as above for a program on the CD of the game (drive D:, an image in its folder): {WIN.COM, nothing if Windows
	 * starts a program itself, else "D:\\" and the path in the image}; null without Windows in the folder
	 */
	public static String[] windowsStartingFromCd(File dir, String pathInImage) {
		String[] win = windowsStarting(dir, new File(dir, "-"));
		if (win == null)
			return null;
		return new String[] {win[0], win[1].isEmpty() ? "": "D:\\" + pathInImage.replace('/', '\\')};
	}

	/** a DOSBox or ScummVM program right in the folder, and it is no game of GOG (which has its info file there) */
	static boolean emulatorAtTop(File dir) {
		File[] list = dir.listFiles(File::isFile);
		if (list == null)
			return false;
		boolean emulator = false;
		for (File f: list) {
			String n = f.getName().toLowerCase(Locale.ROOT);
			if (n.startsWith("goggame-") && n.endsWith(".info"))
				return false;
			emulator |= EMULATORS.contains(n);
		}
		return emulator;
	}

	private static void collect(File dir, int depth, List<File> dos, int[] count, boolean[] dosbox) {
		File[] list = dir.listFiles();
		if ((list == null) || dosbox[0])
			return;
		for (File f: list) {
			if (count[0]++ > MAX_FILES)
				return;
			String n = f.getName().toLowerCase(Locale.ROOT);
			if (f.isFile()) {
				if (EMULATORS.contains(n) || n.startsWith("goggame-") && n.endsWith(".info")) {
					dosbox[0] = true; // GOG, Steam: their own import knows how the game starts
					return;
				}
				if (n.endsWith(".com") && (f.length() > 0) && (f.length() <= 65280))
					dos.add(f);
				else if (n.endsWith(".exe") && isMz(f)) {
					if (ProfileChecks.programKind(f) == null)
						dos.add(f);
					else
						count[1]++;
				}
			}
		}
		if (depth >= MAX_DEPTH)
			return;
		for (File f: list)
			if (f.isDirectory() && !f.getName().startsWith(".") && !Files.isSymbolicLink(f.toPath()))
				collect(f, depth + 1, dos, count, dosbox);
	}

	static boolean isMz(File f) {
		try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
			int b0 = r.read(), b1 = r.read();
			return ((b0 == 'M') && (b1 == 'Z')) || ((b0 == 'Z') && (b1 == 'M'));
		} catch (IOException e) {
			return false;
		}
	}

	/**
	 * the most likely start file first: not an installer or helper, named like the folder ("DOOM" in Doom), at the top of the
	 * folder, then the bigger one
	 */
	static Comparator<File> order(File dir) {
		String folder = dir.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
		return Comparator.<File, Integer> comparing(f -> NOT_MAIN.matcher(f.getName()).matches() ? 1: 0)
				.thenComparing(f -> like(folder, StringUtils.substringBeforeLast(f.getName(), ".").toLowerCase(Locale.ROOT)) ? 0: 1)
				.thenComparing(f -> dir.toPath().relativize(f.toPath()).getNameCount())
				.thenComparing(f -> f.getName().toLowerCase(Locale.ROOT).endsWith(".exe") ? 0: 1)
				.thenComparing(Comparator.comparingLong(File::length).reversed())
				.thenComparing(File::getName, String.CASE_INSENSITIVE_ORDER);
	}

	/** "doom" for Doom, "keen4e" for Keen4, "wolf3d" for "Wolfenstein 3D": the first letters fit */
	static boolean like(String folder, String program) {
		String p = program.replaceAll("[^a-z0-9]", "");
		if (p.isEmpty() || folder.isEmpty())
			return false;
		int n = Math.min(4, Math.min(p.length(), folder.length()));
		return folder.startsWith(p.substring(0, n)) || p.startsWith(folder.substring(0, Math.min(folder.length(), p.length())));
	}

	/** the title from the folder's name: "monkey_island_2" -> "Monkey Island 2", "KEEN4" stays as it is */
	public static String titleOf(File dir) {
		String n = dir.getName().replace('_', ' ').replaceAll("\\s+", " ").trim();
		if (n.equals(n.toLowerCase(Locale.ROOT)))
			n = org.apache.commons.text.WordUtils.capitalize(n);
		return n;
	}

	/** the import entry for a game: its own dosbox.conf (if it has one) without its [autoexec], the folder as C:, the start file */
	public static StoreGameImport.Found toFound(Game g, File work, String label) throws IOException {
		File own = new File(g.dir(), "dosbox.conf");
		String conf = LaunchBoxImport.confFor(own.isFile() && (own.length() < 1_000_000) ? StoreGameImport.read(own): null, g.dir(), g.main(), "");
		File made = File.createTempFile("dbgl-folder-", ".conf", work);
		Files.write(made.toPath(), conf.getBytes(StandardCharsets.ISO_8859_1));
		made.deleteOnExit();
		StoreGameImport.Meta meta = new StoreGameImport.Meta("", "", "", "", "", () -> null, List::of, List.of(), null, g.setup());
		return new StoreGameImport.Found(titleOf(g.dir()), g.dir(), List.of(made), g.dir(), label, meta);
	}
}
