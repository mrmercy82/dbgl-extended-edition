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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.conf.mount.DirMount;
import org.dbgl.model.conf.mount.Mount;
import org.dbgl.model.conf.mount.OverlayMount;
import org.dbgl.model.conf.mount.PhysFsMount;
import org.dbgl.model.factory.MountFactory;


/**
 * alpha 55 (W3-1): one Windows 3.x for many games. The folder with Windows is drive C: of each profile as it is, and on top of
 * it an overlay of the profile's own ("mount -t overlay C folder"): what Windows and the game write (WIN.INI, SYSTEM.INI,
 * files of the setup of the game) goes there, the shared Windows stays as it is. The game itself is drive D: (its folder),
 * unless it is in the folder of Windows. Only DOSBox Staging and DOSBox-X have overlays.
 */
public final class Win3Shared {

	/** the folder the overlays of the profiles go into, in the DOSroot */
	public static final String OVERLAYS = "WIN3OVL";

	private Win3Shared() {
	}

	/** the file is the folder or within it */
	static boolean under(File dir, File f) {
		return FilesUtils.samePath(dir, f) || FilesUtils.areRelated(dir, f);
	}

	/** the folder with WIN.COM: the one chosen, or WINDOWS in it; null if there is none */
	public static File windowsDir(File chosen) {
		if ((chosen == null) || !chosen.isDirectory())
			return null;
		if (Win3x.file(chosen, "WIN.COM") != null)
			return chosen;
		File win = Win3x.folder(chosen, "WINDOWS");
		return (win != null) && (Win3x.file(win, "WIN.COM") != null) ? win: null;
	}

	/** true if the version has overlays: DOSBox Staging, DOSBox-X since 2020 (not 0.82) */
	public static boolean supportsOverlay(DosboxVersion version) {
		if (version == null)
			return false;
		String family = StringUtils.defaultString(version.getFamily()).toLowerCase(Locale.ROOT);
		if (family.contains("staging"))
			return true;
		return family.contains("dosbox-x") && !StringUtils.defaultString(version.getVersion()).startsWith("0.82");
	}

	/** a name for a folder from the title: letters, digits, - and _, at most 40 */
	static String safe(String title) {
		String s = StringUtils.defaultString(title).strip().replaceAll("[^A-Za-z0-9_-]+", "_").replaceAll("^_+|_+$", "");
		s = s.isEmpty() ? "GAME": s;
		return s.length() > 40 ? s.substring(0, 40): s;
	}

	/** the overlay folder for a new profile: in the folder WIN3OVL, by its title, a number added if that is there already */
	public static File newOverlayDir(File overlays, String title) {
		String base = safe(title);
		File dir = new File(overlays, base);
		for (int i = 2; dir.exists(); i++)
			dir = new File(overlays, base + "_" + i);
		return dir;
	}

	/**
	 * what the profile gets: C: the folder above Windows (the drive of it), the overlay on C:, the folder of the game as D:
	 * unless it is within C:
	 */
	public record Plan(File drive, File windows, File overlay, File gameDir) {
		/** the game within the drive of Windows: no drive D: */
		public boolean gameOnC() {
			return gameDir == null;
		}
	}

	/** @return the plan, or null if there is no Windows in the folder chosen or the program is not there */
	public static Plan plan(File chosenWindows, File program, File overlay) {
		File windows = windowsDir(chosenWindows);
		if ((windows == null) || (program == null) || !program.isFile())
			return null;
		File drive = windows.getAbsoluteFile().getParentFile();
		File gameDir = program.getAbsoluteFile().getParentFile();
		boolean onC = under(drive, gameDir);
		return new Plan(drive, windows, overlay, onC ? null: gameDir);
	}

	/** the mounts of the plan, in this order: C: the drive of Windows, the overlay on C:, D: the game */
	public static List<Mount> mounts(Plan plan) {
		List<Mount> result = new ArrayList<>();
		result.add(MountFactory.createDirMount("C", plan.drive().getPath(), null, null, null, null, null));
		result.add(MountFactory.createOverlayMount("C", plan.overlay().getPath(), "overlay", null, null, null, null));
		if (!plan.gameOnC())
			result.add(MountFactory.createDirMount("D", plan.gameDir().getPath(), null, null, null, null, null));
		return result;
	}

	/** the program as Windows starts it (after WIN): its DOS path on C: or D: */
	public static String dosPath(Plan plan, File program) {
		File base = plan.gameOnC() ? plan.drive(): plan.gameDir();
		File rel = base.getAbsoluteFile().toPath().relativize(program.getAbsoluteFile().toPath()).toFile();
		// names DOS does not have (long, with spaces) as DOSBox calls them (CONGOD~1.EXE): Windows 3.x knows no other
		String dos = String.join("\\", org.dbgl.model.conf.DosboxShortNames.toDosPath(base.getAbsoluteFile(), rel));
		return (plan.gameOnC() ? "C:\\": "D:\\") + dos.toUpperCase(Locale.ROOT);
	}

	/**
	 * the folders for changes DBGL made for the profile (overlays of it within the folder WIN3OVL of the DOSroot; another
	 * overlay is the user's own and not touched), to delete with the profile if wanted
	 */
	public static List<File> ownOverlays(Profile prof, File overlays) {
		List<File> result = new ArrayList<>();
		try {
			if (prof.getConfiguration().getAutoexec().getMountingpoints().isEmpty())
				prof.resetAndLoadConfiguration();
			for (Mount m: prof.getNettoMountingPoints())
				if ((m instanceof OverlayMount om) && !m.isUnmounted()) {
					File dir = om.getCanonicalPath();
					if (dir.isDirectory() && FilesUtils.areRelated(overlays, dir) && !result.contains(dir))
						result.add(dir);
				}
		} catch (java.io.IOException | RuntimeException e) {
			// not to be read: none
		}
		return result;
	}

	// ---- alpha 55: installing a game under the shared Windows -----------------------------------------------------------
	// The setup of a game cannot be relied on to work through the overlay (CivNet with DOSBox Staging 0.83.1: its setup stopped
	// after the first file; without the overlay it ran). So it runs on the shared Windows itself, and DBGL moves what it left
	// there into the overlay of the profile afterwards: before, the Windows folder and the files in the root of its drive are
	// copied (backup) and every file of the drive listed with size and time (snapshot); after, what is new or changed goes
	// into the overlay, and what was changed or deleted comes back from the backup.

	/** the folder with backup and snapshot while a game is being installed: next to the overlay, "name.install" */
	public static final String INSTALL_SUFFIX = ".install";
	private static final String SNAPSHOT = "snapshot.txt", BACKUP = "backup", STATE = "install.properties", CHOOSING = "choose", WRITTEN = "written.txt", FRESH = "new", PROGRAMS = "programs.txt",
			RUNNING = "running.txt";
	/** root files larger than this are not copied (a permanent swap file) */
	private static final long ROOT_FILE_LIMIT = 8L * 1024 * 1024;
	/** files of Windows that come and go by themselves */
	private static final java.util.Set<String> VOLATILE = java.util.Set.of("386SPART.PAR", "WIN386.SWP");

	public static File installDir(File overlay) {
		return new File(overlay.getAbsoluteFile().getParentFile(), overlay.getName() + INSTALL_SUFFIX);
	}

	/**
	 * where the files of the overlay lie: in the folder itself, with DOSBox Staging and with DOSBox-X. (Until test 30 DBGL took
	 * folder\C_DRIVE for DOSBox-X: that is where DOSBox-X keeps what is written to a ZIP archive mounted as a drive, not the
	 * overlay of a folder - a game installed with DOSBox-X was not found by its Windows.)
	 */
	public static File overlayRoot(File overlay, boolean dosboxX) {
		return overlay;
	}

	/**
	 * an installation begun and not finished: its folder, the profile, the drive of Windows, Windows, where the overlay keeps
	 * its files, when it was begun.
	 *
	 * @param choosing the setup was taken over already (the shared Windows is as before); only the program of the game was
	 *                 not chosen and confirmed yet - the installation is not finished before that
	 * @param programs the new programs to choose from then (DOS paths)
	 * @param fresh    the profile was made for an installation that was never begun: nothing was done to the shared Windows
	 */
	public record Pending(File dir, int profileId, File drive, File windows, File overlayRoot, long begun, boolean choosing, List<String> programs, boolean fresh) {
		/** the folder of the overlays (the installation's folder is in it): not part of the drive of Windows */
		File overlays() {
			return dir.getAbsoluteFile().getParentFile();
		}
	}

	private static String rel(File base, File f) {
		return base.toPath().relativize(f.toPath()).toString().replace(File.separatorChar, '/');
	}

	/** @param skip a folder left out with all in it: the one of the overlays, if Windows is in the DOSroot itself (it is on the drive then) */
	private static void walk(File dir, File skip, java.util.function.Consumer<File> each) {
		File[] list = dir.listFiles();
		if (list == null)
			return;
		java.util.Arrays.sort(list);
		for (File f: list) {
			if (f.equals(skip))
				continue;
			each.accept(f);
			if (f.isDirectory() && !java.nio.file.Files.isSymbolicLink(f.toPath()))
				walk(f, skip, each);
		}
	}

	private static void copy(File from, File to) throws java.io.IOException {
		java.nio.file.Files.createDirectories(to.getParentFile().toPath());
		java.nio.file.Files.copy(from.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.COPY_ATTRIBUTES);
	}

	/**
	 * Before the setup of the game runs on the shared Windows: the backup and the snapshot (see above). The state file is
	 * written last: a folder without it is no installation begun.
	 *
	 * @param step called now and then (for a progress bar), may be null
	 */
	public static Pending beginInstall(Plan plan, int profileId, boolean dosboxX, Runnable step) throws java.io.IOException {
		File drive = plan.drive().getAbsoluteFile(), windows = plan.windows().getAbsoluteFile();
		File dir = installDir(plan.overlay());
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
		File backup = new File(dir, BACKUP);
		java.nio.file.Files.createDirectories(backup.toPath());
		List<String> lines = new ArrayList<>();
		java.io.IOException[] failed = {null};
		int[] n = {0};
		walk(drive, dir.getAbsoluteFile().getParentFile(), f -> {
			try {
				String r = rel(drive, f);
				if (f.isDirectory()) {
					lines.add("D\t" + r);
					if (under(windows, f))
						java.nio.file.Files.createDirectories(new File(backup, r).toPath());
				} else {
					lines.add("F\t" + r + "\t" + f.length() + "\t" + f.lastModified());
					boolean rootFile = drive.equals(f.getParentFile()) && (f.length() <= ROOT_FILE_LIMIT);
					if ((under(windows, f) || rootFile) && !VOLATILE.contains(f.getName().toUpperCase(Locale.ROOT)))
						copy(f, new File(backup, r));
				}
				if ((++n[0] % 50 == 0) && (step != null))
					step.run();
			} catch (java.io.IOException e) {
				if (failed[0] == null)
					failed[0] = e;
			}
		});
		if (failed[0] != null) {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
			throw failed[0];
		}
		java.nio.file.Files.write(new File(dir, SNAPSHOT).toPath(), lines, java.nio.charset.StandardCharsets.UTF_8);
		java.util.Properties state = new java.util.Properties();
		state.setProperty("profile", String.valueOf(profileId));
		state.setProperty("drive", drive.getPath());
		state.setProperty("windows", windows.getPath());
		state.setProperty("overlayroot", overlayRoot(plan.overlay().getAbsoluteFile(), dosboxX).getPath());
		state.setProperty("begun", String.valueOf(System.currentTimeMillis()));
		state.setProperty("owner", owner());
		try (java.io.Writer w = java.nio.file.Files.newBufferedWriter(new File(dir, STATE).toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
			state.store(w, "DBGL: a game is being installed under a shared Windows 3.x");
		}
		return pending(dir);
	}

	/** the installation begun in this folder, null if it is none */
	public static Pending pending(File dir) {
		File stateFile = new File(dir, STATE);
		if (!stateFile.isFile())
			return null;
		java.util.Properties state = new java.util.Properties();
		try (java.io.Reader r = java.nio.file.Files.newBufferedReader(stateFile.toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
			state.load(r);
			// of another DBGL that uses the same DOSroot (a copy on a stick, a second installation): none of ours - its number
			// of the profile means another profile here, which must not be asked about, held back or removed for it
			String owner = state.getProperty("owner");
			if ((owner != null) && !owner.equals(owner()))
				return null;
			boolean choosing = CHOOSING.equals(state.getProperty("stage")), fresh = FRESH.equals(state.getProperty("stage"));
			if (!choosing && !fresh && !new File(dir, SNAPSHOT).isFile())
				return null;
			String programs = state.getProperty("programs", "");
			long begun = stateFile.lastModified();
			try {
				begun = Long.parseLong(state.getProperty("begun", ""));
			} catch (NumberFormatException e) {
				// begun with an earlier test build: the time of the file
			}
			return new Pending(dir, Integer.parseInt(state.getProperty("profile", "-1")), new File(state.getProperty("drive")), new File(state.getProperty("windows")),
				new File(state.getProperty("overlayroot")), begun, choosing, programs.isEmpty() ? List.of(): List.of(programs.split("\n")), fresh);
		} catch (java.io.IOException | RuntimeException e) {
			return null;
		}
	}

	/** the overlay folder of the profile an installation belongs to ("Game.install" is next to "Game") */
	public static File overlayOf(Pending p) {
		String name = p.dir().getName();
		return new File(p.dir().getAbsoluteFile().getParentFile(), name.substring(0, name.length() - INSTALL_SUFFIX.length()));
	}

	/** the installations begun and not finished, in the folder of the overlays */
	public static List<Pending> pendingIn(File overlays) {
		List<Pending> result = new ArrayList<>();
		File[] list = overlays.listFiles((d, name) -> name.endsWith(INSTALL_SUFFIX));
		if (list != null)
			for (File dir: list) {
				Pending p = pending(dir);
				if (p != null)
					result.add(p);
			}
		return result;
	}

	/**
	 * What finishing did: files moved into the overlay (new ones and the changed ones of Windows), files of Windows brought
	 * back, files the setup deleted (brought back, the profile still sees them), files changed elsewhere on the drive (left as
	 * they are now), and the new programs as DOS paths on C:, those outside Windows first.
	 */
	public record Installed(int moved, int restored, List<String> deleted, List<String> changedElsewhere, List<String> programs) {
	}

	private static boolean sameContent(File a, File b) throws java.io.IOException {
		return (a.length() == b.length()) && (java.nio.file.Files.mismatch(a.toPath(), b.toPath()) == -1);
	}

	private static void move(File from, File to) throws java.io.IOException {
		java.nio.file.Files.createDirectories(to.getParentFile().toPath());
		try {
			java.nio.file.Files.move(from.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (java.io.IOException e) { // another volume
			java.nio.file.Files.copy(from.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.COPY_ATTRIBUTES);
			java.nio.file.Files.delete(from.toPath());
		}
	}

	/**
	 * After the setup: what is new or changed on the drive of Windows goes into the overlay of the profile, the shared Windows
	 * is as before again (see above). The folder of the installation stays, without backup and snapshot: it says that the
	 * program of the game is still to be chosen (see Pending.choosing), until {@link #forget} - before test 33 it was deleted
	 * here, and an installation whose window was closed then counted as finished with no program chosen.
	 */
	public static Installed finishInstall(Pending p, Runnable step) throws java.io.IOException {
		return endInstall(p, step, true);
	}

	/**
	 * An installation begun is given up: what the setup wrote on the drive of Windows is deleted (not kept in the overlay),
	 * the shared Windows is as before again; the folder of the installation is deleted. Files changed elsewhere on the drive
	 * stay as they are now (told).
	 */
	public static Installed abortInstall(Pending p, Runnable step) throws java.io.IOException {
		if (p.choosing() || p.fresh()) { // taken over already, or never begun: nothing of it is on the shared Windows
			forget(p);
			return new Installed(0, 0, List.of(), List.of(), List.of());
		}
		return endInstall(p, step, false);
	}

	/**
	 * alpha 55: the installation not finished that holds a profile back: the profile is the one being installed, or it starts
	 * the Windows the installation is for (also when only the program is not chosen yet). Null if there is none.
	 *
	 * @param windows the folder of the Windows 3.x the profile starts
	 */
	public static Pending holdingBack(int profileId, File windows) {
		for (Pending pending: pendingIn(overlaysDir()))
			if (!pending.fresh() && ((pending.profileId() == profileId) || ((windows != null) && FilesUtils.samePath(pending.windows(), windows))))
				return pending;
		return null;
	}

	/** the setup is started again: the note of the files it had written is not complete any more (every new file is taken) */
	public static void forgetSetupEnded(Pending p) throws java.io.IOException {
		java.nio.file.Files.deleteIfExists(new File(p.dir(), WRITTEN).toPath());
	}

	/**
	 * A profile was made for a game that has to be installed first; until the installation is begun, a note says so (stage
	 * "new"): closed before, the profile only starts Windows, and DBGL can tell why and offer to install or to delete it.
	 */
	public static void notePlanned(Plan plan, int profileId, boolean dosboxX) throws java.io.IOException {
		File dir = installDir(plan.overlay());
		java.nio.file.Files.createDirectories(dir.toPath());
		java.util.Properties state = new java.util.Properties();
		state.setProperty("profile", String.valueOf(profileId));
		state.setProperty("drive", plan.drive().getAbsolutePath());
		state.setProperty("windows", plan.windows().getAbsolutePath());
		state.setProperty("overlayroot", overlayRoot(plan.overlay().getAbsoluteFile(), dosboxX).getPath());
		state.setProperty("begun", String.valueOf(System.currentTimeMillis()));
		state.setProperty("owner", owner());
		state.setProperty("stage", FRESH);
		try (java.io.Writer w = java.nio.file.Files.newBufferedWriter(new File(dir, STATE).toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
			state.store(w, "DBGL: a profile for a game to be installed under a shared Windows 3.x, the installation not begun");
		}
	}

	/** the plan of an installation noted (to begin it later) */
	public static Plan planOf(Pending p) {
		return new Plan(p.drive(), p.windows(), overlayOf(p), null);
	}

	/**
	 * DOSBox runs the setup: its process is noted, with the time it was started (a number alone may be another process
	 * later). If DBGL ends meanwhile, the next one can tell that Windows is still running and not finish under it.
	 */
	public static void noteRunning(Pending p, long pid) throws java.io.IOException {
		long started = ProcessHandle.of(pid).flatMap(h -> h.info().startInstant()).map(java.time.Instant::toEpochMilli).orElse(0L);
		java.nio.file.Files.writeString(new File(p.dir(), RUNNING).toPath(), pid + "\n" + started + "\n");
	}

	public static void noteNotRunning(Pending p) {
		try {
			java.nio.file.Files.deleteIfExists(new File(p.dir(), RUNNING).toPath());
		} catch (java.io.IOException e) {
			// asked again then; the process is gone
		}
	}

	/** true if the DOSBox noted for the setup of this installation still runs */
	public static boolean setupRunning(Pending p) {
		File note = new File(p.dir(), RUNNING);
		if (!note.isFile())
			return false;
		try {
			List<String> lines = java.nio.file.Files.readAllLines(note.toPath());
			long pid = Long.parseLong(lines.get(0).strip()), started = lines.size() > 1 ? Long.parseLong(lines.get(1).strip()): 0;
			java.util.Optional<ProcessHandle> handle = ProcessHandle.of(pid);
			if (handle.isEmpty() || !handle.get().isAlive())
				return false;
			long now = handle.get().info().startInstant().map(java.time.Instant::toEpochMilli).orElse(0L);
			return (started == 0) || (now == 0) || (Math.abs(now - started) < 2000);
		} catch (java.io.IOException | RuntimeException e) {
			return false;
		}
	}

	/** the Windows folder a lasting backup was made of (the comment of the archive), null if it does not say */
	public static File restoreTarget(File zip) {
		try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(zip)) {
			String comment = z.getComment();
			return (comment == null) || comment.isBlank() ? null: new File(comment.strip());
		} catch (java.io.IOException | RuntimeException e) {
			return null;
		}
	}

	/** where the present Windows folder is kept when a backup is put back: next to it, "NAME.before-restore-STAMP" */
	public static File restoreAside(File target, String stamp) {
		return new File(target.getAbsoluteFile().getParentFile(), target.getName() + ".before-restore-" + stamp);
	}

	/**
	 * alpha 55: a lasting backup of a Windows folder put back. The folder there now is not deleted but renamed (see
	 * restoreAside); nothing is unpacked outside the folder.
	 *
	 * @return the folder the present one was renamed to, null if there was none
	 */
	public static File restoreWindows(File zip, File target, String stamp, Runnable step) throws java.io.IOException {
		File parent = target.getAbsoluteFile().getParentFile(), aside = null;
		if (target.exists()) {
			aside = restoreAside(target, stamp);
			java.nio.file.Files.move(target.toPath(), aside.toPath());
		}
		java.nio.file.Path root = target.getAbsoluteFile().toPath().normalize();
		try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(zip)) {
			int n = 0;
			for (java.util.Enumeration<? extends java.util.zip.ZipEntry> e = z.entries(); e.hasMoreElements();) {
				java.util.zip.ZipEntry entry = e.nextElement();
				String name = entry.getName().replace('\\', '/');
				int slash = name.indexOf('/');
				if (slash < 0)
					continue;
				// the folder in the archive has the name Windows had then; it goes into the folder asked for
				java.nio.file.Path to = root.resolve(name.substring(slash + 1)).normalize();
				if (!to.startsWith(root))
					continue;
				if (entry.isDirectory())
					java.nio.file.Files.createDirectories(to);
				else {
					java.nio.file.Files.createDirectories(to.getParent());
					try (java.io.InputStream in = z.getInputStream(entry)) {
						java.nio.file.Files.copy(in, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					}
					if (entry.getTime() > 0)
						to.toFile().setLastModified(entry.getTime());
					if ((++n % 50 == 0) && (step != null))
						step.run();
				}
			}
		} catch (java.io.IOException | RuntimeException e) {
			// not put back: the folder that was there comes back
			org.apache.commons.io.FileUtils.deleteDirectory(target);
			if (aside != null)
				java.nio.file.Files.move(aside.toPath(), target.toPath());
			throw e;
		}
		return aside;
	}

	/** the installation is finished (the program was chosen) or given up: its folder goes */
	public static void forget(Pending p) throws java.io.IOException {
		org.apache.commons.io.FileUtils.deleteDirectory(p.dir());
	}

	/**
	 * how many files are on the drive of Windows that were not there when the installation was begun: none means the setup
	 * has not written anything yet (told when the window of an installation is opened again)
	 */
	public static int newFiles(Pending p) {
		return p.choosing() || p.fresh() ? 0: newSince(p).size();
	}

	/** the files on the drive of Windows that were not there when the installation was begun (swap files left out) */
	private static List<String> newSince(Pending p) {
		List<String> result = new ArrayList<>();
		java.util.Set<String> were = new java.util.HashSet<>();
		try {
			for (String line: java.nio.file.Files.readAllLines(new File(p.dir(), SNAPSHOT).toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
				String[] c = line.split("\t");
				if (c[0].equals("F") && (c.length >= 2))
					were.add(c[1]);
			}
		} catch (java.io.IOException e) {
			return result;
		}
		File drive = p.drive();
		walk(drive, p.overlays(), f -> {
			if (!f.isDirectory() && !VOLATILE.contains(f.getName().toUpperCase(Locale.ROOT)) && !were.contains(rel(drive, f)))
				result.add(rel(drive, f));
		});
		return result;
	}

	/**
	 * DOSBox with the setup has ended: the new files on the drive are noted as the ones of the setup. The installation may be
	 * finished much later, and the drive of Windows may be a whole DOSroot: a saved game another profile writes there in
	 * between is a new file too, and must not be moved into the overlay of this game. With this note, only the files in it
	 * (and whatever is new or changed in the folder of Windows) are taken; without it (DBGL was not there when DOSBox ended)
	 * every new file is, as before.
	 */
	public static void noteSetupEnded(Pending p) throws java.io.IOException {
		if (!p.choosing() && !p.fresh())
			java.nio.file.Files.write(new File(p.dir(), WRITTEN).toPath(), newSince(p), java.nio.charset.StandardCharsets.UTF_8);
	}

	private static final java.time.format.DateTimeFormatter BACKUP_STAMP = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
	/** the name of a lasting backup of a Windows folder begins with this (a kind of its own in the window of the backups) */
	public static final String BACKUP_PREFIX = "dbgl-windows3x-";

	/** where lasting backups of a shared Windows go: the folder of DBGL's backups (until test 37 a folder "windows3x" in it) */
	public static File windowsBackupsDir(File backups) {
		return backups;
	}

	private static String backupName(File windows) {
		return BACKUP_PREFIX + windows.getName().replaceAll("[^A-Za-z0-9_-]", "_") + "-";
	}

	/** the newest lasting backup of this Windows folder (by its name), or null */
	public static File lastWindowsBackup(File windows, File backups) {
		String start = backupName(windows);
		File[] list = windowsBackupsDir(backups).listFiles((d, name) -> name.startsWith(start) && name.endsWith(".zip"));
		if ((list == null) || (list.length == 0))
			return null;
		java.util.Arrays.sort(list);
		return list[list.length - 1];
	}

	/**
	 * alpha 55: a lasting backup of the Windows folder before a game is installed on it, a ZIP archive DBGL never deletes
	 * (the backup of beginInstall is gone when the installation is finished). Swap files are left out.
	 */
	public static File backupWindows(File windows, File backups, Runnable step) throws java.io.IOException {
		File dir = windowsBackupsDir(backups);
		java.nio.file.Files.createDirectories(dir.toPath());
		File zip = new File(dir, backupName(windows) + java.time.LocalDateTime.now().format(BACKUP_STAMP) + ".zip");
		File part = new File(zip.getPath() + ".part");
		List<File> all = new ArrayList<>();
		walk(windows, null, all::add);
		try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.BufferedOutputStream(java.nio.file.Files.newOutputStream(part.toPath())))) {
			out.setComment(windows.getAbsolutePath()); // where it is from: the window of the backups can put it back there
			int n = 0;
			for (File f: all) {
				String name = windows.getName() + "/" + rel(windows, f);
				if (f.isDirectory()) {
					out.putNextEntry(new java.util.zip.ZipEntry(name + "/"));
					out.closeEntry();
					continue;
				}
				if (VOLATILE.contains(f.getName().toUpperCase(Locale.ROOT)))
					continue;
				java.util.zip.ZipEntry entry = new java.util.zip.ZipEntry(name);
				entry.setTime(f.lastModified());
				out.putNextEntry(entry);
				java.nio.file.Files.copy(f.toPath(), out);
				out.closeEntry();
				if ((++n % 50 == 0) && (step != null))
					step.run();
			}
		} catch (java.io.IOException | RuntimeException e) {
			java.nio.file.Files.deleteIfExists(part.toPath());
			throw e;
		}
		java.nio.file.Files.move(part.toPath(), zip.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		try {
			BackupCatalog.setLocked(zip, true); // listed in the window of the backups, and not deleted there by accident
		} catch (java.io.IOException e) {
			// not locked: DBGL deletes none of this kind by itself anyway
		}
		return zip;
	}

	private static void keepOrDrop(File f, File inOverlay, boolean keep) throws java.io.IOException {
		if (keep)
			move(f, inOverlay);
		else
			java.nio.file.Files.delete(f.toPath());
	}

	private static Installed endInstall(Pending p, Runnable step, boolean keep) throws java.io.IOException {
		File drive = p.drive(), backup = new File(p.dir(), BACKUP), over = p.overlayRoot();
		java.util.Map<String, long[]> files = new java.util.HashMap<>();
		java.util.Set<String> dirs = new java.util.HashSet<>();
		for (String line: java.nio.file.Files.readAllLines(new File(p.dir(), SNAPSHOT).toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
			String[] c = line.split("\t");
			if (c[0].equals("D") && (c.length >= 2))
				dirs.add(c[1]);
			else if (c[0].equals("F") && (c.length >= 4))
				files.put(c[1], new long[] {Long.parseLong(c[2]), Long.parseLong(c[3])});
		}
		List<File> now = new ArrayList<>();
		walk(drive, p.overlays(), now::add);
		// the files noted when DOSBox with the setup ended (see noteSetupEnded): other new ones outside Windows are not its
		File writtenFile = new File(p.dir(), WRITTEN);
		java.util.Set<String> written = writtenFile.isFile()
				? new java.util.HashSet<>(java.nio.file.Files.readAllLines(writtenFile.toPath(), java.nio.charset.StandardCharsets.UTF_8)): null;
		int moved = 0, restored = 0, n = 0;
		List<String> deleted = new ArrayList<>(), elsewhere = new ArrayList<>(), programs = new ArrayList<>(), newDirs = new ArrayList<>();
		// the programs a finish that stopped halfway had taken over already (a file in use, the disk full): they are not new
		// on the drive any more when it is tried again, and were missing in the list to choose from
		File programsFile = new File(p.dir(), PROGRAMS);
		if (keep && programsFile.isFile())
			programs.addAll(java.nio.file.Files.readAllLines(programsFile.toPath(), java.nio.charset.StandardCharsets.UTF_8));
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (File f: now) {
			String r = rel(drive, f);
			if (f.isDirectory()) {
				if (!dirs.contains(r))
					newDirs.add(r);
				continue;
			}
			seen.add(r);
			if ((++n % 50 == 0) && (step != null))
				step.run();
			if (VOLATILE.contains(f.getName().toUpperCase(Locale.ROOT)))
				continue;
			long[] was = files.get(r);
			File saved = new File(backup, r);
			if (was == null) { // new
				if ((written != null) && !written.contains(r) && !under(p.windows(), f)) {
					elsewhere.add(r); // came later, from something else: left where it is, and told
					continue;
				}
				keepOrDrop(f, new File(over, r), keep);
				moved++;
				if (f.getName().toUpperCase(Locale.ROOT).endsWith(".EXE") && !programs.contains(r)) {
					programs.add(r);
					if (keep)
						java.nio.file.Files.writeString(programsFile.toPath(), r + "\n", java.nio.charset.StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE,
							java.nio.file.StandardOpenOption.APPEND);
				}
			} else if (saved.isFile()) { // of Windows (or in the root): changed?
				if (!sameContent(f, saved)) {
					keepOrDrop(f, new File(over, r), keep);
					copy(saved, f);
					moved++;
					restored++;
				}
			} else if ((was[0] != f.length()) || (was[1] != f.lastModified()))
				elsewhere.add(r);
		}
		for (String r: files.keySet())
			if (!seen.contains(r) && !VOLATILE.contains(new File(r).getName().toUpperCase(Locale.ROOT))) {
				File saved = new File(backup, r);
				if (saved.isFile()) {
					copy(saved, new File(drive, r));
					restored++;
				}
				deleted.add(r);
			}
		// new folders: there in the overlay too (also the empty ones), gone from the shared drive (the deepest first)
		newDirs.sort(java.util.Comparator.comparingInt(String::length).reversed());
		for (String r: newDirs) {
			if (keep)
				java.nio.file.Files.createDirectories(new File(over, r).toPath());
			File d = new File(drive, r);
			String[] left = d.list();
			if ((left != null) && (left.length == 0))
				java.nio.file.Files.delete(d.toPath());
		}
		String win = rel(drive, p.windows()) + "/";
		programs.sort(java.util.Comparator.<String, Boolean> comparing(r -> r.startsWith(win)).thenComparing(java.util.Comparator.naturalOrder()));
		List<String> dos = programs.stream().map(r -> "C:\\" + r.replace('/', '\\').toUpperCase(Locale.ROOT)).toList();
		java.util.Collections.sort(deleted);
		java.util.Collections.sort(elsewhere);
		if (keep) {
			// taken over; what is left is choosing the program: the folder stays as the note of that, without what is not needed any more
			org.apache.commons.io.FileUtils.deleteDirectory(backup);
			java.nio.file.Files.deleteIfExists(new File(p.dir(), SNAPSHOT).toPath());
			java.nio.file.Files.deleteIfExists(writtenFile.toPath());
			java.nio.file.Files.deleteIfExists(programsFile.toPath());
			java.util.Properties state = new java.util.Properties();
			state.setProperty("profile", String.valueOf(p.profileId()));
			state.setProperty("drive", p.drive().getPath());
			state.setProperty("windows", p.windows().getPath());
			state.setProperty("overlayroot", p.overlayRoot().getPath());
			state.setProperty("begun", String.valueOf(p.begun()));
			state.setProperty("owner", owner());
			state.setProperty("stage", CHOOSING);
			state.setProperty("programs", String.join("\n", dos));
			try (java.io.Writer w = java.nio.file.Files.newBufferedWriter(new File(p.dir(), STATE).toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
				state.store(w, "DBGL: a game was installed under a shared Windows 3.x, its program is not chosen yet");
			}
		} else
			org.apache.commons.io.FileUtils.deleteDirectory(p.dir());
		return new Installed(moved, restored, deleted, elsewhere, dos);
	}

	/**
	 * the mounts while the setup runs: C: the drive of Windows as it is (no overlay), and what the game is installed from
	 * (a CD image or a folder, may be null) as the next drive
	 */
	public static List<Mount> installMounts(Plan plan, Mount media) {
		List<Mount> result = new ArrayList<>();
		result.add(MountFactory.createDirMount("C", plan.drive().getPath(), null, null, null, null, null));
		if (media != null)
			result.add(media);
		return result;
	}

	/** the mounts of the profile afterwards: C:, its overlay, and what the game was installed from */
	public static List<Mount> installedMounts(Plan plan, Mount media) {
		List<Mount> result = new ArrayList<>();
		result.add(MountFactory.createDirMount("C", plan.drive().getPath(), null, null, null, null, null));
		result.add(MountFactory.createOverlayMount("C", plan.overlay().getPath(), "overlay", null, null, null, null));
		if (media != null)
			result.add(media);
		return result;
	}

	/** a plan without a program: Windows, its drive and the overlay (the game is installed first) */
	public static Plan planToInstall(File chosenWindows, File overlay) {
		File windows = windowsDir(chosenWindows);
		return windows == null ? null: new Plan(windows.getAbsoluteFile().getParentFile(), windows, overlay, null);
	}

	/** the folder WIN3OVL of the DOSroot */
	/** which DBGL an installation belongs to: the folder of its data (the profiles are numbered per database) */
	static String owner() {
		try {
			return org.dbgl.service.FileLocationService.getInstance().getDataDir().getCanonicalPath();
		} catch (java.io.IOException | RuntimeException e) {
			return "";
		}
	}

	public static File overlaysDir() {
		return new File(org.dbgl.service.FileLocationService.getInstance().getDosroot(), OVERLAYS);
	}

	private static final java.util.regex.Pattern NAMES_WIN = java.util.regex.Pattern.compile("(?i)\\bwin(\\.com|\\.exe|\\.bat)?\\b");

	/**
	 * alpha 59: the profiles that belong to a Windows 3.x: first those that start just it, then those of its games, by title.
	 * Each with the folder it writes to: its own folder for changes, or that of the Windows itself if it has none
	 */
	public static List<Win9xSetup.Linked> linked(File windows, java.util.Collection<Profile> profiles) {
		File dir = Win9xSetup.canonical(windows);
		List<Win9xSetup.Linked> result = new ArrayList<>();
		for (Profile p: profiles) {
			try {
				// (without reading and combining the settings of each of maybe thousands of profiles)
				if (!NAMES_WIN.matcher(new String(java.nio.file.Files.readAllBytes(p.getConfigurationCanonicalFile().toPath()), java.nio.charset.StandardCharsets.ISO_8859_1)).find())
					continue;
				p.resetAndLoadConfiguration();
				Win3x.Started started = Win3x.of(p);
				if ((started == null) || !Win9xSetup.canonical(started.install().dir()).equals(dir))
					continue;
				Shared shared = of(p);
				result.add(new Win9xSetup.Linked(p, shared == null ? dir: Win9xSetup.canonical(shared.overlay()), (shared == null) && Win3x.programAfter(started.params()).isEmpty()));
			} catch (java.io.IOException | RuntimeException e) {
				// not to be read: not told
			}
		}
		result.sort(java.util.Comparator.comparing((Win9xSetup.Linked l) -> !l.windows()).thenComparing(l -> l.profile().getTitle(), String.CASE_INSENSITIVE_ORDER));
		return result;
	}

	/** the overlay of a profile that uses a shared Windows: the drive of Windows and its overlay folder */
	public record Shared(File drive, File overlay) {
	}

	/** the overlay of the profile on the drive its Windows is on, null if it has none (Windows of its own) */
	public static Shared of(Profile prof) {
		try {
			Win3x.Started started = Win3x.of(prof);
			if (started == null)
				return null;
			File win = started.install().dir().getAbsoluteFile();
			List<Mount> mounts = prof.getNettoMountingPoints();
			for (Mount m: mounts) {
				if (!(m instanceof DirMount dm) || (m instanceof OverlayMount) || (m instanceof PhysFsMount) || m.isUnmounted())
					continue;
				File drive = dm.getCanonicalPath();
				if (!under(drive, win))
					continue;
				for (Mount o: mounts)
					if ((o instanceof OverlayMount om) && !o.isUnmounted() && (Character.toUpperCase(o.getDrive()) == Character.toUpperCase(m.getDrive())))
						return new Shared(drive, om.getCanonicalPath());
			}
		} catch (RuntimeException e) {
			// not to be read: as without
		}
		return null;
	}
}
