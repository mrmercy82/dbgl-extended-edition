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
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.service.FileLocationService;


/**
 * The save states DOSBox-X keeps for a game (with "own save states" in the settings, see ExecuteUtils.savestatesDir).
 * <p>
 * Alpha 48 to 55 kept them in "savestates" in the folder of the screenshots of the profile (captures\&lt;number&gt;\savestates).
 * Alpha 56: in a folder of their own, savestates\&lt;number&gt; in the data folder, as the backups of saved games are in
 * savegames\&lt;number&gt; since alpha 52. Unlike those, they are the only copy (DOSBox-X writes them there), so the move must
 * never lose one:
 * <ul>
 * <li>never while a DOSBox runs (the caller asks {@link ExecuteUtils#dosboxRunning()});</li>
 * <li>once, before the first move, all of them in a locked ZIP file in the folder of the backups, if there is room for it;</li>
 * <li>if there is nothing at the new place yet and both are on the same drive: the folder is renamed in one step (nothing is
 * copied, it is there or not);</li>
 * <li>else file by file: copied, the copy checked (SHA-256 the same), only then the original removed; a file already at the new
 * place with the same content: the original removed; with another content: both stay as they are (a conflict, reported).</li>
 * </ul>
 * Until a profile has moved, DOSBox-X keeps using the earlier place ({@link #current}), so nothing seems lost in between.
 * Alpha 55: when a profile is deleted, its save states are a choice of their own; not deleted they are kept in savestates\deleted.
 */
public final class Savestates {

	/** the folder of DBGL for save states: one folder per profile by its number, and "deleted" */
	public static final String DIR = "savestates";
	/** in it: the save states of deleted profiles (not a number: no profile takes them over) */
	public static final String DELETED = "deleted";
	/** alpha 56: the file in savestates that says the earlier places were packed once before the first move */
	static final String BEFORE_MOVE = "before-move.txt";
	/** alpha 56: the name the locked ZIP file before the first move begins with (see BackupCatalog) */
	public static final String PACK_PREFIX = "dbgl-savestates-before-move-";
	private static final String PART = ".dbgl-part";

	/** set by the tests: copy file by file as if the new place were on another drive */
	private static boolean noRename_ = false;

	/** for the tests only: true copies file by file as if the new place were on another drive */
	public static void copyOnlyForTests(boolean copyOnly) {
		noRename_ = copyOnly;
	}

	private Savestates() {
	}

	public static File root() {
		return new File(FileLocationService.getInstance().getDataDir(), DIR);
	}

	public static File deletedRoot() {
		return new File(root(), DELETED);
	}

	/** alpha 56: the folder of the save states of this profile: savestates\<number> */
	public static File dir(Profile p) {
		return new File(root(), String.valueOf(p.getId()));
	}

	/** alpha 48 to 55: "savestates" in the folder of its screenshots */
	public static File oldDir(Profile p) {
		return new File(p.getCanonicalCaptures(), DIR);
	}

	/** a profile whose screenshots are the folder of all screenshots: its earlier place is shared with others, never moved */
	private static boolean sharedCaptures(Profile p) {
		return FileLocationService.getInstance().isCapturesDir(p.getCanonicalCaptures());
	}

	/**
	 * alpha 56: the folder DOSBox-X is given for this profile: its own one, except while its save states are still only at the
	 * earlier place (not moved yet, e.g. a DOSBox was running at the start of DBGL): then that one, so none seems lost
	 */
	public static File current(Profile p) {
		File old = oldDir(p);
		if (sharedCaptures(p))
			return old;
		File now = dir(p);
		return (!hasFiles(now) && hasFiles(old)) ? old: now;
	}

	/**
	 * the files of the save states of this profile, at both places, in all folders below; none if there are none. Alpha 56:
	 * none for a profile whose screenshots are the folder of all screenshots: what is there belongs to all such profiles, so
	 * deleting one of them leaves it (before, it was kept in savestates\deleted and removed for all)
	 */
	public static List<File> files(Profile p) {
		List<File> result = new ArrayList<>();
		if (sharedCaptures(p))
			return result;
		collect(dir(p), result);
		collect(oldDir(p), result);
		return result;
	}

	public static long size(Profile p) {
		return files(p).stream().mapToLong(File::length).sum();
	}

	static boolean hasFiles(File dir) {
		List<File> found = new ArrayList<>();
		collect(dir, found);
		return !found.isEmpty();
	}

	public static void collect(File dir, List<File> result) {
		File[] all = dir.listFiles();
		if (all == null)
			return;
		java.util.Arrays.sort(all);
		for (File f: all) {
			if (Files.isSymbolicLink(f.toPath()))
				continue; // not followed: only what is really in the folder
			if (f.isDirectory())
				collect(f, result);
			else if (f.isFile())
				result.add(f);
		}
	}

	/** alpha 56: whether this profile has save states at the earlier place that are to move */
	public static boolean needsMove(Profile p) {
		return !sharedCaptures(p) && hasFiles(oldDir(p));
	}

	/**
	 * the result of a move: how many files moved (copied and checked, or with their folder), how many were at the new place
	 * already with the same content, and the ones that stayed at the earlier place: another file of that name at the new
	 * place (conflict), or the copy failed
	 */
	public record Moved(int moved, int same, List<File> conflicts, List<File> failed) {
		public static final Moved NOTHING = new Moved(0, 0, List.of(), List.of());

		public boolean complete() {
			return conflicts.isEmpty() && failed.isEmpty();
		}
	}

	/** alpha 56: the save states of this profile from the earlier place to its own folder (see the description of the class) */
	public static Moved moveToNewPlace(Profile p) {
		if (sharedCaptures(p))
			return Moved.NOTHING;
		File old = oldDir(p), now = dir(p);
		List<File> files = new ArrayList<>();
		collect(old, files);
		if (files.isEmpty()) {
			removeEmptyFolders(old);
			return Moved.NOTHING;
		}
		// in one step: a folder that is not there yet (or holds nothing but empty folders) takes the place of the earlier one
		if (!noRename_ && !hasFiles(now) && removeEmptyFolders(now)) {
			try {
				Files.createDirectories(now.getParentFile().toPath());
				Files.move(old.toPath(), now.toPath(), StandardCopyOption.ATOMIC_MOVE);
				return new Moved(files.size(), 0, List.of(), List.of());
			} catch (AtomicMoveNotSupportedException e) {
				// another drive: file by file below
			} catch (IOException | RuntimeException e) {
				// e.g. a file in use: file by file below, each one as far as it goes
			}
			if (!old.isDirectory() && now.isDirectory()) // moved after all (a rename reported as failed): nothing more to do
				return new Moved(files.size(), 0, List.of(), List.of());
		}
		int moved = 0, same = 0;
		List<File> conflicts = new ArrayList<>(), failed = new ArrayList<>();
		for (File f: files) {
			File target = new File(now, old.toPath().relativize(f.toPath()).toString());
			if (target.exists()) {
				if (target.isFile() && SavegameBackup.sameContent(f, target)) {
					if (f.delete()) // the same bytes are at the new place: nothing is lost
						same++;
					else
						failed.add(f);
				} else {
					conflicts.add(f); // another file of that name there: both stay as they are
				}
				continue;
			}
			File part = new File(target.getPath() + PART);
			try {
				Files.createDirectories(target.getParentFile().toPath());
				Files.copy(f.toPath(), part.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
				if (!SavegameBackup.sameContent(f, part))
					throw new IOException("copy differs: " + part);
				Files.move(part.toPath(), target.toPath()); // never over a file that came meanwhile
				target.setLastModified(f.lastModified());
				if (!SavegameBackup.sameContent(f, target))
					throw new IOException("copy differs: " + target); // checked once more where it stays, before the original goes
				Files.delete(f.toPath());
				moved++;
			} catch (IOException | RuntimeException e) {
				try {
					Files.deleteIfExists(part.toPath());
				} catch (IOException e2) {
					// a part file left: never read as a save state (its name)
				}
				if (f.isFile() && target.isFile() && !SavegameBackup.sameContent(f, target))
					target.delete(); // a copy that is not right goes; the original stays
				failed.add(f);
			}
		}
		removeEmptyFolders(old);
		return new Moved(moved, same, conflicts, failed);
	}

	/**
	 * removes the folder and the folders below it if there is no file in any of them (only folders, nothing else is removed)
	 *
	 * @return true if it is not there (any more)
	 */
	static boolean removeEmptyFolders(File dir) {
		if (!dir.exists())
			return true;
		if (!dir.isDirectory() || Files.isSymbolicLink(dir.toPath()))
			return false;
		File[] all = dir.listFiles();
		if (all == null)
			return false;
		boolean empty = true;
		for (File f: all)
			if (!f.isDirectory() || !removeEmptyFolders(f))
				empty = false;
		return empty && dir.delete();
	}

	/**
	 * alpha 56: the empty folders "savestates" left at the earlier place (alpha 55 made one before each start, also when
	 * nothing was saved): removed, only if there is no file in them
	 *
	 * @return how many were removed
	 */
	public static int removeEmptyEarlierFolders(List<Profile> profiles) {
		int removed = 0;
		for (Profile p: profiles) {
			File old = oldDir(p);
			if (!sharedCaptures(p) && old.isDirectory() && !hasFiles(old) && removeEmptyFolders(old))
				removed++;
		}
		return removed;
	}

	/** what is about to move: the profiles with save states at the earlier place, the number of files and their size */
	public record ToMove(List<Profile> profiles, int files, long size) {
	}

	public static ToMove toMove(List<Profile> profiles) {
		List<Profile> list = new ArrayList<>();
		int count = 0;
		long size = 0;
		// a folder of screenshots that two profiles have (e.g. set so in an import): whose save states are they? they stay
		// where they are, and both profiles keep using them there (see current)
		Map<String, Integer> users = new java.util.HashMap<>();
		for (Profile p: profiles)
			users.merge(oldDir(p).getAbsolutePath(), 1, Integer::sum);
		for (Profile p: profiles) {
			if (!needsMove(p) || (users.get(oldDir(p).getAbsolutePath()) > 1))
				continue;
			List<File> files = new ArrayList<>();
			collect(oldDir(p), files);
			list.add(p);
			count += files.size();
			size += files.stream().mapToLong(File::length).sum();
		}
		return new ToMove(list, count, size);
	}

	/** whether the ZIP file before the first move was made (or skipped for want of room) already */
	public static boolean packedBefore() {
		return new File(root(), BEFORE_MOVE).isFile();
	}

	/** room needed on the drive of the backups besides the size of the save states (they hardly get smaller in a ZIP file) */
	static final long ROOM_SPARE = 512L * 1024 * 1024;

	/** alpha 56: whether there is room for the ZIP file before the first move in this folder (made if not there yet) */
	public static boolean roomToPack(File backupsDir, long size) {
		try {
			Files.createDirectories(backupsDir.toPath());
		} catch (IOException e) {
			return false;
		}
		return backupsDir.getUsableSpace() >= size + ROOM_SPARE;
	}

	/**
	 * alpha 56: once, before the first move: the save states at the earlier places in one ZIP file in the folder of the
	 * backups, locked, the folders by the number of the profile; checked (every entry there with its size) before it counts
	 *
	 * @return the ZIP file; null if it was made before, there is nothing to pack, or there is not enough room (then
	 *         {@link #packedBefore()} stays false and the next start tries again only if asked: see the caller)
	 */
	public static File packEarlierPlaces(List<Profile> profiles, File backupsDir) throws IOException {
		if (packedBefore())
			return null;
		Map<String, File> entries = new LinkedHashMap<>();
		long size = 0;
		for (Profile p: profiles) {
			if (!needsMove(p))
				continue;
			File old = oldDir(p);
			List<File> files = new ArrayList<>();
			collect(old, files);
			for (File f: files) {
				entries.put(p.getId() + "/" + old.toPath().relativize(f.toPath()).toString().replace(File.separatorChar, '/'), f);
				size += f.length();
			}
		}
		if (entries.isEmpty())
			return null;
		if (!roomToPack(backupsDir, size))
			return null;
		File zip = SavegameBackup.packLocked(entries, backupsDir, PACK_PREFIX,
				"DBGL Extended Edition: the save states of DOSBox-X before they moved to the folder savestates (alpha 56)");
		try (java.util.zip.ZipFile check = new java.util.zip.ZipFile(zip)) {
			for (Map.Entry<String, File> e: entries.entrySet()) {
				java.util.zip.ZipEntry entry = check.getEntry(e.getKey());
				if ((entry == null) || (entry.getSize() != e.getValue().length()))
					throw new IOException("not complete: " + zip + " (" + e.getKey() + ")");
			}
		}
		markPacked(zip.getAbsolutePath());
		return zip;
	}

	/** alpha 56: the ZIP file before the first move made (its path), or skipped as the user wanted */
	public static void markPacked(String what) throws IOException {
		Files.createDirectories(root().toPath());
		Files.writeString(new File(root(), BEFORE_MOVE).toPath(), what + System.lineSeparator());
	}

	/**
	 * The profile is deleted, its save states are not: copied into savestates\deleted\<number title> (the folders below kept;
	 * those still at the earlier place in "earlier" below it), each copy checked (SHA-256). The places of the profile are left;
	 * the caller removes them then. A copy that failed or differs: what was copied is removed again.
	 *
	 * @return the folder they are in now, null if there were none
	 * @throws IOException a copy failed or differs: nothing is removed then
	 */
	public static File keepOfDeleted(Profile p) throws IOException {
		if (files(p).isEmpty())
			return null;
		File root = deletedRoot();
		String base = p.getId() + " " + SecondBackupPlace.safe(p.getTitle());
		File target = new File(root, base);
		for (int i = 2; target.exists(); i++)
			target = new File(root, base + " (" + i + ")");
		Files.createDirectories(target.toPath());
		try {
			boolean both = !sharedCaptures(p) && hasFiles(dir(p)) && hasFiles(oldDir(p));
			File[][] places = sharedCaptures(p) ? new File[][] {{oldDir(p), target}}
					: new File[][] {{dir(p), target}, {oldDir(p), both ? new File(target, "earlier"): target}};
			for (File[] place: places) {
				List<File> files = new ArrayList<>();
				collect(place[0], files);
				for (File f: files) {
					File dest = new File(place[1], place[0].toPath().relativize(f.toPath()).toString());
					File part = new File(dest.getPath() + PART);
					Files.createDirectories(dest.getParentFile().toPath());
					Files.copy(f.toPath(), part.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
					if (!SavegameBackup.sameContent(f, part))
						throw new IOException("copy differs: " + dest);
					Files.move(part.toPath(), dest.toPath());
					dest.setLastModified(f.lastModified());
				}
			}
		} catch (IOException | RuntimeException e) {
			org.apache.commons.io.FileUtils.deleteQuietly(target);
			throw e;
		}
		return target;
	}

	/** alpha 56: removes the save states of the profile at both places (asked for when it is deleted, or kept before) */
	public static void deleteAll(Profile p) {
		if (sharedCaptures(p))
			return; // those of all profiles with the folder of all screenshots: left (see files)
		org.apache.commons.io.FileUtils.deleteQuietly(dir(p));
		org.apache.commons.io.FileUtils.deleteQuietly(oldDir(p));
	}
}
