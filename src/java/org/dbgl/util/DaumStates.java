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
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.commons.lang3.Strings;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.SettingsService;


/**
 * Alpha 58: the save states of DOSBox SVN-Daum (left Alt+F5 saves, left Alt+F9 loads, left Alt+F6 and F7 change the slot).
 *
 * Daum has no option for their folder: it writes 1.sav to 10.sav into "save" next to the folder of the screenshots (the last
 * part of "captures" replaced by "save"; seen with the build of 2015-01-25). DBGL gives each profile its own folder of
 * screenshots below one folder, so all games share these ten files, and the state of one game loaded in another one ends
 * DOSBox.
 *
 * With "own save states" in the settings DBGL therefore keeps them per profile where those of DOSBox-X are
 * (in "daum" in savestates\<number>, see {@link Savestates}): before the start the states of the profile are copied into the folder
 * of Daum, after the end they are moved back. A file in that folder names the profile they belong to and is locked while
 * the game runs: a second game of Daum started meanwhile leaves everything as it is (it shares the states of the first
 * one), and what a run left behind that did not end properly goes to its profile at the next start. States found there that
 * belong to no profile (made before alpha 58, or by a DOSBox started without DBGL) are set aside, not deleted.
 */
public final class DaumStates {

	/** the folder Daum writes its states to, next to the folder of the screenshots */
	static final String SHARED = "save";
	/** in it: the number of the profile the states belong to at the moment */
	static final String OWNER = "dbgl-owner.txt";
	/** in savestates: states that were in the folder of Daum and belong to no profile */
	public static final String BEFORE = "daum-before";
	/**
	 * in the folder of the save states of a profile: those of Daum. A folder of their own, as a profile may have been played
	 * with DOSBox-X as well, whose files may have the same names
	 */
	public static final String OWN = "daum";
	/** a state on its way in or out, not yet whole */
	private static final String PART = ".dbgl-part";
	private static final Pattern SLOT = Pattern.compile("(?i)\\d{1,2}\\.sav");

	/** the byte of the file that is locked while the game runs: far behind the number, which so stays readable for others */
	private static final long LOCK_AT = 1L << 20;

	/**
	 * the number of the profile whose game is running with Daum right now and has its states in this folder, null: none.
	 * Also seen from another DBGL (e.g. one started by a shortcut)
	 */
	public static String running(File shared) {
		File owner = (shared == null) ? null: new File(shared, OWNER);
		if ((owner == null) || !owner.isFile())
			return null;
		try (FileChannel channel = FileChannel.open(owner.toPath(), StandardOpenOption.READ, StandardOpenOption.WRITE)) {
			try {
				FileLock lock = channel.tryLock(LOCK_AT, 1, false);
				if (lock != null) {
					lock.release();
					return null; // left behind by a run that did not end properly
				}
			} catch (OverlappingFileLockException e) {
				// held by this DBGL: running
			}
			String id = read(channel);
			return id.matches("\\d+") ? id: null;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/** true while this profile runs with Daum: its states are in the folder of Daum until DOSBox ends */
	public static boolean isRunning(Profile p) {
		return String.valueOf(p.getId()).equals(running(sharedDir(p)));
	}

	/** the states of a profile brought into the folder of Daum, until {@link #takeOut} */
	public static final class Handle {
		private final File shared_;
		private final FileChannel channel_;
		private final FileLock lock_;
		private final String id_;

		private Handle(File shared, FileChannel channel, FileLock lock, String id) {
			shared_ = shared;
			channel_ = channel;
			lock_ = lock;
			id_ = id;
		}
	}

	private DaumStates() {
	}

	public static boolean is(DosboxVersion dosboxVersion) {
		return (dosboxVersion != null) && Strings.CI.equals(dosboxVersion.getFamily(), SettingsService.DAUM_DOSBOX_FAM.title_);
	}

	/** Daum, and each game is to have its own save states (Settings, the same choice as for DOSBox-X) */
	public static boolean usesOwn(DosboxVersion dosboxVersion) {
		return is(dosboxVersion) && SettingsService.getInstance().getBooleanValue("dosbox", "ownsavestates");
	}

	/**
	 * the folder Daum writes the states to when it runs this profile; null for a profile whose screenshots are the folder of
	 * all screenshots (the folder would be outside of it, shared with whatever is there: left alone)
	 */
	public static File sharedDir(Profile p) {
		File captures = p.getCanonicalCaptures();
		if ((captures == null) || FileLocationService.getInstance().isCapturesDir(captures) || (captures.getParentFile() == null))
			return null;
		return new File(captures.getParentFile(), SHARED);
	}

	/** where DBGL keeps the states of Daum of the profile of this number between its starts: savestates\<number>\daum */
	public static File dir(String id) {
		return new File(new File(Savestates.root(), id), OWN);
	}

	public static File dir(Profile p) {
		return dir(String.valueOf(p.getId()));
	}

	static List<File> slots(File dir) {
		List<File> result = new ArrayList<>();
		File[] all = dir.listFiles();
		if (all != null) {
			java.util.Arrays.sort(all);
			for (File f: all)
				if (f.isFile() && !Files.isSymbolicLink(f.toPath()) && SLOT.matcher(f.getName()).matches())
					result.add(f);
		}
		return result;
	}

	/**
	 * Before DOSBox starts: the states of the profile into the folder of Daum.
	 *
	 * @return what {@link #takeOut} needs afterwards; null if nothing was done (another game uses the folder, or it cannot be
	 *         written to): Daum then works as it does by itself
	 */
	public static Handle bringIn(Profile p) {
		File shared = sharedDir(p);
		if (shared == null)
			return null;
		FileChannel channel = null;
		try {
			Files.createDirectories(shared.toPath());
			channel = FileChannel.open(new File(shared, OWNER).toPath(), StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
			FileLock lock;
			try {
				lock = channel.tryLock(LOCK_AT, 1, false);
			} catch (OverlappingFileLockException e) {
				lock = null;
			}
			if (lock == null) { // a game of Daum is running: its states stay
				channel.close();
				return null;
			}
			String before = read(channel);
			boolean empty = before.matches("\\d+") ? moveOut(shared, before): setAside(shared);
			if (!empty) { // could not be moved: nothing is copied over them
				lock.release();
				channel.close();
				return null;
			}
			String id = String.valueOf(p.getId());
			write(channel, id);
			// each one whole or not at all (a full disk): a state cut short would otherwise replace the good one of the profile
			// when the game has ended. One that could not be brought in stays with the profile and is just not there to load
			for (File f: slots(dir(p))) {
				File part = new File(shared, f.getName() + PART);
				try {
					Files.copy(f.toPath(), part.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
					place(part, new File(shared, f.getName()));
				} catch (IOException e) {
					part.delete();
					System.err.println("Save state of DOSBox Daum not brought in (" + f.getName() + "): " + e);
				}
			}
			return new Handle(shared, channel, lock, id);
		} catch (IOException | RuntimeException e) {
			// what was copied is still in the folder of the profile too; the file names it, so the next start tidies up
			closeQuietly(channel);
			return null;
		}
	}

	/** After DOSBox has ended: the states back to the profile. Null: nothing to do. */
	public static void takeOut(Handle handle) {
		if (handle == null)
			return;
		try {
			if (moveOut(handle.shared_, handle.id_))
				write(handle.channel_, ""); // belongs to nobody now
		} catch (IOException | RuntimeException e) {
			// the file still names the profile: moved at the next start
		}
		try {
			handle.lock_.release();
		} catch (IOException | RuntimeException e) {
			// closed below
		}
		closeQuietly(handle.channel_);
		File owner = new File(handle.shared_, OWNER);
		if (owner.length() == 0L)
			owner.delete();
	}

	/** the states in the folder of Daum to the profile of this number; false if one of them could not be moved */
	private static boolean moveOut(File shared, String id) throws IOException {
		List<File> found = slots(shared);
		if (found.isEmpty())
			return true;
		File target = dir(id);
		Files.createDirectories(target.toPath());
		boolean all = true;
		for (File f: found) {
			File part = new File(target, f.getName() + PART);
			try {
				// on another drive this is a copy: whole first, then in place of the one before
				Files.move(f.toPath(), part.toPath(), StandardCopyOption.REPLACE_EXISTING);
				place(part, new File(target, f.getName()));
			} catch (IOException e) {
				if (part.isFile() && !f.exists()) {
					try {
						Files.move(part.toPath(), f.toPath()); // back where the next start finds it
					} catch (IOException e2) {
						// kept under its name of the moment
					}
				} else {
					part.delete();
				}
				all = false;
			}
		}
		return all;
	}

	private static void place(File part, File dest) throws IOException {
		try {
			Files.move(part.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (java.nio.file.AtomicMoveNotSupportedException e) {
			Files.move(part.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** states of no profile: into savestates\daum-before (a folder of its own with the time if that one has some already) */
	private static boolean setAside(File shared) throws IOException {
		List<File> found = slots(shared);
		if (found.isEmpty())
			return true;
		File target = new File(Savestates.root(), BEFORE);
		if (!slots(target).isEmpty())
			target = new File(Savestates.root(), BEFORE + "-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()));
		Files.createDirectories(target.toPath());
		boolean all = true;
		for (File f: found) {
			try {
				Files.move(f.toPath(), new File(target, f.getName()).toPath());
			} catch (IOException e) {
				all = false;
			}
		}
		return all;
	}

	private static String read(FileChannel channel) throws IOException {
		ByteBuffer buffer = ByteBuffer.allocate(32);
		channel.position(0);
		channel.read(buffer);
		buffer.flip();
		return StandardCharsets.US_ASCII.decode(buffer).toString().trim();
	}

	private static void write(FileChannel channel, String text) throws IOException {
		channel.truncate(0);
		channel.position(0);
		channel.write(ByteBuffer.wrap(text.getBytes(StandardCharsets.US_ASCII)));
		channel.force(true);
	}

	private static void closeQuietly(FileChannel channel) {
		if (channel != null) {
			try {
				channel.close();
			} catch (IOException e) {
				// nothing to be done
			}
		}
	}
}
