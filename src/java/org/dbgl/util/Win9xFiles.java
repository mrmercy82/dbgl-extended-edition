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
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.dbgl.util.fat.BlockDevice;
import org.dbgl.util.fat.FatFileSystem;
import org.dbgl.util.fat.FatLfnDirectory;
import org.dbgl.util.fat.FatLfnDirectoryEntry;
import org.dbgl.util.fat.VhdDisk;


/**
 * alpha 58: the files of a Windows 95/98 game: what the hard disk file of the game holds that the Windows it is built on does
 * not - files the game added (its program, its savegames) and files it changed - and copying them out to a folder of the
 * host. Reading only: neither file is written to. A file counts as changed if its entry in its folder differs from the one
 * in the Windows below (size, place or time of the last writing).
 */
public final class Win9xFiles {

	private static final int MAX_DEPTH = 24, MAX_FILES = 200000, MAX_FOLDERS = 50000;
	private static final String SWAP = "win386.swp";

	/**
	 * @param path      in the image, with backslashes and the long names, without the drive ("GAMES\\Game\\SAVE1.DAT")
	 * @param time      of the last writing, null if the image notes none that is a date
	 * @param added     not in the Windows below at all (else: changed)
	 * @param inWindows in the folder of Windows itself
	 */
	public record Entry(String path, long size, LocalDateTime time, boolean added, boolean inWindows) {

		public String name() {
			return path.substring(path.lastIndexOf('\\') + 1);
		}

		public String folder() {
			int i = path.lastIndexOf('\\');
			return i < 0 ? "": path.substring(0, i);
		}
	}

	private Win9xFiles() {
	}

	public static LocalDateTime time(long dos) {
		int date = (int)(dos >>> 16), time = (int)(dos & 0xFFFF);
		try {
			return LocalDateTime.of(1980 + (date >>> 9), (date >>> 5) & 15, date & 31, time >>> 11, (time >>> 5) & 63, Math.min(59, (time & 31) * 2));
		} catch (DateTimeException e) {
			return null;
		}
	}

	/** the name of an entry: its long one, else its short one as DOS shows it ("README.TXT") */
	public static String name(FatLfnDirectoryEntry e) {
		String raw = e.getName(), plain = e.getShortNameAsString();
		if (!raw.equals(plain))
			return raw;
		String main = (plain.length() > 8 ? plain.substring(0, 8): plain).trim(), ext = plain.length() > 8 ? plain.substring(8).trim(): "";
		return ext.isEmpty() ? main: main + '.' + ext;
	}

	private static String key(FatLfnDirectoryEntry e) {
		return name(e).toLowerCase(Locale.ROOT);
	}

	private static boolean dots(FatLfnDirectoryEntry e) {
		String n = e.getShortNameAsString().trim();
		return n.equals(".") || n.equals("..");
	}

	private static Map<String, FatLfnDirectoryEntry> entries(FatLfnDirectory dir) {
		Map<String, FatLfnDirectoryEntry> result = new HashMap<>();
		if (dir != null)
			for (Iterator<FatLfnDirectoryEntry> it = dir.iterator(); it.hasNext();) {
				FatLfnDirectoryEntry e = it.next();
				if (!e.isDeleted() && !dots(e) && (e.isFile() || e.isDirectory()))
					result.putIfAbsent(key(e), e);
			}
		return result;
	}

	private static void walk(FatLfnDirectory mine, FatLfnDirectory below, String path, int depth, String windir, List<Entry> result, int[] folders) throws IOException {
		// (the number of folders: on a damaged disk a folder can lead back into one above it)
		if ((depth > MAX_DEPTH) || (folders[0]++ > MAX_FOLDERS) || (result.size() >= MAX_FILES))
			return;
		Map<String, FatLfnDirectoryEntry> known = entries(below);
		for (Iterator<FatLfnDirectoryEntry> it = mine.iterator(); it.hasNext();) {
			FatLfnDirectoryEntry e = it.next();
			if (e.isDeleted() || dots(e))
				continue;
			String full = path.isEmpty() ? name(e): path + '\\' + name(e);
			FatLfnDirectoryEntry was = known.get(key(e));
			if (e.isDirectory()) {
				FatLfnDirectory sub;
				try {
					sub = e.getDirectory();
				} catch (IOException | RuntimeException ex) {
					continue; // a folder that cannot be read: left out
				}
				FatLfnDirectory subBelow = null;
				if ((was != null) && was.isDirectory())
					try {
						subBelow = was.getDirectory();
					} catch (IOException | RuntimeException ex) {
						// as if it was not there
					}
				walk(sub, subBelow, full, depth + 1, windir, result, folders);
			} else if (e.isFile()) {
				if ((depth == 0) && name(e).equalsIgnoreCase(SWAP))
					continue;
				boolean added = (was == null) || !was.isFile();
				if (added || (was.getLength() != e.getLength()) || (was.getStartCluster() != e.getStartCluster()) || (was.getDosTime() != e.getDosTime())) {
					String lower = full.toLowerCase(Locale.ROOT), win = windir.toLowerCase(Locale.ROOT);
					if (lower.equals(win + '\\' + SWAP))
						continue; // the swap file of Windows
					result.add(new Entry(full, e.getLength(), time(e.getDosTime()), added, lower.startsWith(win + '\\')));
				}
			}
		}
	}

	/**
	 * The files the game added or changed, in the order of the image.
	 *
	 * @param game its hard disk file; next to it the one of its Windows (Win9xSetup.BASE)
	 * @throws IOException if one of the two cannot be read
	 */
	public static List<Entry> own(File game) throws IOException {
		File base = new File(game.getParentFile(), Win9xSetup.BASE);
		List<Entry> result = new ArrayList<>();
		BlockDevice mine = VhdDisk.open(game);
		try {
			BlockDevice below = VhdDisk.open(base);
			try {
				FatLfnDirectory root = new FatFileSystem(mine).getRoot();
				walk(root, new FatFileSystem(below).getRoot(), "", 0, Win9x.windowsDir(root), result, new int[1]);
			} catch (RuntimeException e) {
				throw new IOException(e);
			} finally {
				below.close();
			}
		} finally {
			mine.close();
		}
		return result;
	}

	/** in the notes of a game: the paths of the files to back up before each start, with "|" between them */
	static final String PICKED = "savegames";

	/** the folder next to the hard disk file of a game that holds a copy of those files: what the savegame backup works on */
	public static File mirrorOf(File game) {
		String name = game.getName();
		int dot = name.lastIndexOf('.');
		return new File(game.getParentFile(), (dot > 0 ? name.substring(0, dot): name) + "-saves");
	}

	/** the paths of the files picked for the backup of a game, in small letters; none: empty */
	public static java.util.Set<String> picked(File game) {
		java.util.Set<String> paths = new java.util.HashSet<>();
		String picked = Win9xStart.note(game, PICKED);
		if (!org.apache.commons.lang3.StringUtils.isBlank(picked))
			for (String path: picked.split("\\|"))
				paths.add(path.toLowerCase(Locale.ROOT));
		return paths;
	}

	/** that folder if files were picked for the game, else null */
	public static File mirror(File game) {
		return org.apache.commons.lang3.StringUtils.isBlank(Win9xStart.note(game, PICKED)) ? null: mirrorOf(game);
	}

	/** notes the files to back up before each start (none: the backup of the game is off again) and brings their copies up to date */
	public static void pick(File game, List<Entry> files) throws IOException {
		Win9xStart.setNote(game, PICKED, files.stream().map(Entry::path).distinct().collect(java.util.stream.Collectors.joining("|")));
		refreshPicked(game);
	}

	/**
	 * Copies the picked files of a game that are new or changed into its folder for the backup (see mirrorOf), from its hard
	 * disk file and its exchange drive. Before a backup; a file that is gone from the game stays as it was copied last.
	 *
	 * @return the number of files copied
	 */
	public static int refreshPicked(File game) throws IOException {
		java.util.Set<String> paths = picked(game);
		if (paths.isEmpty())
			return 0;
		File dir = mirrorOf(game);
		Files.createDirectories(dir.toPath());
		List<Entry> all = new ArrayList<>(own(game));
		all.addAll(exchange(game));
		List<Entry> todo = all.stream().filter(e -> paths.contains(e.path().toLowerCase(Locale.ROOT)) && (state(dir, e) != 2)).toList();
		try {
			return todo.isEmpty() ? 0: copy(game, todo, dir);
		} catch (PartlyCopied e) { // the others are worth a backup all the same
			System.err.println("Savegame backup of " + game.getName() + ": " + e.getMessage());
			return e.copied();
		}
	}

	/** how the path of a file on the exchange drive of a game starts (the other paths are of its hard disk file) */
	public static final String EXCHANGE = "D:\\";

	/**
	 * The files on the exchange drive of a game (what Windows was told to put there, e.g. savegames, and what DBGL put
	 * there), each with a path that starts with EXCHANGE; none if the game has no such drive or it cannot be read.
	 */
	public static List<Entry> exchange(File game) {
		try {
			return readExchange(game);
		} catch (IOException e) {
			return new ArrayList<>();
		}
	}

	/** alpha 59: the same, but a drive that is there and cannot be read is told: it was taken for an empty one and replaced */
	public static List<Entry> readExchange(File game) throws IOException {
		List<Entry> result = new ArrayList<>();
		File image = Win9xExchange.of(game);
		if (!image.isFile())
			return result;
		BlockDevice disk = VhdDisk.open(image);
		try {
			walk(new FatFileSystem(disk).getRoot(), null, EXCHANGE.substring(0, 2), 0, "\u0000", result, new int[1]);
		} catch (RuntimeException e) {
			throw new IOException(image.getPath() + ": " + e.getMessage(), e);
		} finally {
			disk.close();
		}
		return result;
	}

	/**
	 * The start of a file in the hard disk file of a game.
	 *
	 * @param path as in Entry, without the drive
	 * @return at most max bytes, null if there is no such file or it cannot be read
	 */
	public static byte[] head(File game, String path, int max) {
		try {
			BlockDevice disk = VhdDisk.open(game);
			try {
				FatLfnDirectory at = new FatFileSystem(disk).getRoot();
				FatLfnDirectoryEntry found = null;
				String[] parts = path.split("\\\\");
				for (int i = 0; (i < parts.length) && (at != null); i++) {
					found = null;
					for (Iterator<FatLfnDirectoryEntry> it = at.iterator(); it.hasNext();) {
						FatLfnDirectoryEntry e = it.next();
						if (!e.isDeleted() && (name(e).equalsIgnoreCase(parts[i]) || Win9x.shortName(e).equalsIgnoreCase(parts[i]))) { // (a shortcut may name the short one)
							found = e;
							break;
						}
					}
					at = ((found != null) && found.isDirectory() && (i < parts.length - 1)) ? found.getDirectory(): null;
				}
				if ((found == null) || !found.isFile())
					return null;
				java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
				try {
					found.copyTo(new OutputStream() {
						@Override
						public void write(int b) throws IOException {
							if (out.size() >= max)
								throw new java.io.EOFException(); // enough
							out.write(b);
						}
					});
				} catch (java.io.EOFException e) {
					// the start of it is there
				}
				return out.toByteArray();
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/** a name of the image as a name of the host: without what a host does not take in names */
	public static String hostName(String name) {
		String n = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").replaceAll("[. ]+$", "");
		return (n.isEmpty() || n.equals(".") || n.equals("..")) ? "_": n;
	}

	public static File target(File dir, String path) {
		File f = dir;
		for (String part: path.split("\\\\"))
			f = new File(f, part.equals(EXCHANGE.substring(0, 2)) ? "D": hostName(part)); // those of the exchange drive in a folder "D"
		return f;
	}

	/**
	 * A file of the game against a folder files were copied to.
	 *
	 * @return 0 if it is not there, 1 if the one there is of another size or time, 2 if it is there as it is in the game
	 */
	public static int state(File dir, Entry entry) {
		File f = target(dir, entry.path());
		if (!f.isFile())
			return 0;
		if (f.length() != entry.size())
			return 1;
		if (entry.time() == null)
			return 2;
		long diff = Math.abs(f.lastModified() - entry.time().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
		return diff <= 2000 ? 2: 1; // DOS notes times in steps of two seconds
	}

	/**
	 * Copies files of the game into a folder of the host, each under its folders of the image; files already there are
	 * replaced.
	 *
	 * @return the number of files copied (a file no longer in the image is left out)
	 * @throws PartlyCopied if some could not be read; the others are copied then
	 */
	public static int copy(File game, List<Entry> files, File dir) throws IOException {
		// first those of the hard disk file, then those of the exchange drive
		List<Entry> onExchange = files.stream().filter(e -> e.path().startsWith(EXCHANGE)).toList();
		List<String> failed = new ArrayList<>();
		int done = copy(game, files.stream().filter(e -> !e.path().startsWith(EXCHANGE)).toList(), dir, 0, failed);
		if (!onExchange.isEmpty())
			done += copy(Win9xExchange.of(game), onExchange, dir, EXCHANGE.length(), failed);
		if (!failed.isEmpty())
			throw new PartlyCopied(done, failed);
		return done;
	}

	/** a failure to write, told apart from one to read the image */
	private static final class WriteFailed extends RuntimeException {
		private static final long serialVersionUID = 1L;

		private WriteFailed(IOException cause) {
			super(cause);
		}
	}

	private static OutputStream checked(OutputStream out) {
		return new java.io.FilterOutputStream(out) {
			@Override
			public void write(byte[] b, int off, int len) {
				try {
					out.write(b, off, len);
				} catch (IOException e) {
					throw new WriteFailed(e);
				}
			}

			@Override
			public void write(int b) {
				write(new byte[] {(byte)b}, 0, 1);
			}
		};
	}

	private static FatLfnDirectoryEntry find(FatLfnDirectory root, String path) throws IOException {
		FatLfnDirectory at = root;
		FatLfnDirectoryEntry found = null;
		String[] parts = path.split("\\\\");
		for (int i = 0; (i < parts.length) && (at != null); i++) {
			found = null;
			for (Iterator<FatLfnDirectoryEntry> it = at.iterator(); it.hasNext();) {
				FatLfnDirectoryEntry e = it.next();
				if (!e.isDeleted() && name(e).equalsIgnoreCase(parts[i])) {
					found = e;
					break;
				}
			}
			at = ((found != null) && found.isDirectory() && (i < parts.length - 1)) ? found.getDirectory(): null;
		}
		return found;
	}

	/** alpha 59: some files could not be read (a damaged disk); all others were copied */
	public static final class PartlyCopied extends IOException {
		private static final long serialVersionUID = 1L;
		private final int copied_;
		private final List<String> failed_;

		PartlyCopied(int copied, List<String> failed) {
			super("not to be read: " + String.join(", ", failed));
			copied_ = copied;
			failed_ = List.copyOf(failed);
		}

		public int copied() {
			return copied_;
		}

		public List<String> failed() {
			return failed_;
		}
	}

	private static int copy(File image, List<Entry> files, File dir, int skip, List<String> failed) throws IOException {
		int done = 0;
		if (files.isEmpty())
			return done;
		BlockDevice disk = VhdDisk.open(image);
		try {
			FatLfnDirectory root = new FatFileSystem(disk).getRoot();
			for (Entry entry: files) {
				FatLfnDirectoryEntry found;
				try {
					found = find(root, entry.path().substring(skip));
				} catch (IOException | RuntimeException e) {
					failed.add(entry.path());
					continue;
				}
				if ((found == null) || !found.isFile())
					continue;
				File out = target(dir, entry.path());
				Files.createDirectories(out.getParentFile().toPath());
				File part = new File(out.getPath() + ".part");
				OutputStream to = checked(Files.newOutputStream(part.toPath())); // (not to be opened: told as it is)
				try (OutputStream os = to) {
					found.copyTo(os);
				} catch (WriteFailed e) { // the disk of the host is full: no use in going on
					Files.deleteIfExists(part.toPath());
					throw (IOException)e.getCause();
				} catch (IOException | RuntimeException e) {
					Files.deleteIfExists(part.toPath());
					failed.add(entry.path());
					continue;
				}
				Files.move(part.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				if (entry.time() != null)
					Files.setLastModifiedTime(out.toPath(), FileTime.from(entry.time().atZone(ZoneId.systemDefault()).toInstant()));
				done++;
			}
		} catch (RuntimeException e) {
			throw new IOException(e);
		} finally {
			disk.close();
		}
		return done;
	}
}
