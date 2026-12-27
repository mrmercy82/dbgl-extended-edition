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
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;


/**
 * alpha 58: the exchange drive of a Windows 95/98 game: a second hard disk DBGL creates from a folder of the host - a way
 * for files into a Windows whose hard disk file DBGL does not write into (a game that comes as a folder, savegames to bring
 * back). It lies next to the hard disk file of the game ("&lt;game&gt;-x.img") and is attached whenever the profile starts,
 * if it is there: a second hard disk takes the letter after C in Windows and moves the CD drive one on (a Windows 98 did so
 * in a trial of 2026-12-21: D the disk, E the CD). A new game gets an empty one at once, so that its CD drive is E from the
 * first start and stays there. The image is a plain one with one partition, FAT16 with long names, as FDISK and FORMAT of
 * Windows 98 lay it out; the room left free is for Windows to write to.
 */
public final class Win9xExchange {

	public static final long MAX_BYTES = 1900L << 20;
	private static final int SECTOR = 512, HIDDEN = 63, ROOT_ENTRIES = 512, MAX_DEPTH = 24;
	private static final long MB = 1L << 20;

	private Win9xExchange() {
	}

	/** the exchange drive of a game: next to its hard disk file, of its name with "-x" */
	public static File of(File game) {
		String name = game.getName();
		int dot = name.lastIndexOf('.');
		return new File(game.getParentFile(), (dot > 0 ? name.substring(0, dot): name) + "-x.img");
	}

	/** the line that attaches it as the second hard disk (the first is the one Windows starts from) */
	public static String mountLine(String image) {
		return "imgmount 3 \"" + image + "\" -t hdd -fs none -ide 1s";
	}

	private static final class Node {
		final File file;
		final String name;
		final boolean dir;
		final List<Node> children = new ArrayList<>();
		byte[] shortName;
		int cluster, clusters;
		long size;

		Node(File file, String name, boolean dir) {
			this.file = file;
			this.name = name;
			this.dir = dir;
		}
	}

	private static void scan(Node parent, int depth) throws IOException {
		File[] files = parent.file.listFiles();
		if (files == null)
			throw new IOException(parent.file.getPath());
		java.util.Arrays.sort(files, java.util.Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
		for (File f: files) {
			try {
				if (Files.isSymbolicLink(f.toPath()) || (f.getName().length() > 200))
					continue;
			} catch (java.nio.file.InvalidPathException e) {
				continue; // a name this system cannot spell: left out
			}
			if (f.isDirectory()) {
				if (depth >= MAX_DEPTH)
					continue;
				Node n = new Node(f, f.getName(), true);
				scan(n, depth + 1);
				parent.children.add(n);
			} else if (f.isFile()) {
				Node n = new Node(f, f.getName(), false);
				n.size = f.length();
				if (n.size > MAX_BYTES)
					throw new IOException(tooMuch());
				parent.children.add(n);
			}
		}
	}

	private static String tooMuch() {
		return "too much for an exchange drive";
	}

	private static String rootFull() {
		return "too many entries at the top of an exchange drive";
	}

	private static final String SHORT_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!#$%&'()-@^_`{}~";

	private static String clean(String s) {
		StringBuilder sb = new StringBuilder();
		for (char c: s.toUpperCase(Locale.ROOT).toCharArray())
			if (SHORT_CHARS.indexOf(c) >= 0)
				sb.append(c);
			else if ((c != ' ') && (c != '.'))
				sb.append('_');
		return sb.toString();
	}

	/** the short names of the entries of one folder: the name itself where it is one, else its start with ~1, ~2... */
	static void shortNames(List<Node> nodes) {
		Set<String> used = new HashSet<>();
		for (Node n: nodes) { // names that are short ones keep theirs
			String upper = n.name.toUpperCase(Locale.ROOT);
			int dot = upper.lastIndexOf('.');
			String main = dot > 0 ? upper.substring(0, dot): upper, ext = dot > 0 ? upper.substring(dot + 1): "";
			if (!main.isEmpty() && (main.length() <= 8) && (ext.length() <= 3) && clean(main).equals(main) && clean(ext).equals(ext) && !main.contains("_~") && used.add(main + '.' + ext))
				n.shortName = String.format(Locale.ROOT, "%-8s%-3s", main, ext).getBytes(StandardCharsets.US_ASCII);
		}
		for (Node n: nodes) {
			if (n.shortName != null)
				continue;
			int dot = n.name.lastIndexOf('.');
			String main = clean(dot > 0 ? n.name.substring(0, dot): n.name), ext = clean(dot > 0 ? n.name.substring(dot + 1): "");
			if (main.isEmpty())
				main = "_";
			if (ext.length() > 3)
				ext = ext.substring(0, 3);
			for (int i = 1;; i++) {
				String tail = "~" + i, candidate = main.substring(0, Math.min(main.length(), 8 - tail.length())) + tail;
				if (used.add(candidate + '.' + ext)) {
					n.shortName = String.format(Locale.ROOT, "%-8s%-3s", candidate, ext).getBytes(StandardCharsets.US_ASCII);
					break;
				}
			}
		}
	}

	private static boolean needsLong(Node n) {
		String s = new String(n.shortName, StandardCharsets.US_ASCII);
		String main = s.substring(0, 8).trim(), ext = s.substring(8).trim();
		return !n.name.equals(ext.isEmpty() ? main: main + '.' + ext);
	}

	private static int entriesOf(Node n) {
		return 1 + (needsLong(n) ? (n.name.length() + 12) / 13: 0);
	}

	private static int[] dosTime(long millis) {
		LocalDateTime t = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneId.systemDefault());
		int year = Math.max(1980, Math.min(2107, t.getYear()));
		return new int[] {(t.getHour() << 11) | (t.getMinute() << 5) | (t.getSecond() / 2), ((year - 1980) << 9) | (t.getMonthValue() << 5) | t.getDayOfMonth()};
	}

	private static void entry(ByteBuffer b, byte[] shortName, int attr, int cluster, long size, long millis) {
		int[] t = dosTime(millis);
		int at = b.position();
		b.put(shortName).put((byte)attr);
		b.putShort(at + 14, (short)t[0]).putShort(at + 16, (short)t[1]).putShort(at + 18, (short)t[1]).putShort(at + 22, (short)t[0]).putShort(at + 24, (short)t[1]);
		b.putShort(at + 26, (short)cluster).putInt(at + 28, (int)size);
		b.position(at + 32);
	}

	private static void longName(ByteBuffer b, String name, byte[] shortName) {
		int sum = 0;
		for (byte x: shortName)
			sum = (((sum & 1) << 7) + (sum >> 1) + (x & 0xFF)) & 0xFF;
		int parts = (name.length() + 12) / 13;
		for (int i = parts; i >= 1; i--) {
			char[] c = new char[13];
			for (int k = 0; k < 13; k++) {
				int p = (i - 1) * 13 + k;
				c[k] = p < name.length() ? name.charAt(p): (p == name.length() ? 0: (char)0xFFFF);
			}
			b.put((byte)(i | (i == parts ? 0x40: 0)));
			for (int k = 0; k < 5; k++)
				b.putChar(c[k]);
			b.put((byte)0x0F).put((byte)0).put((byte)sum);
			for (int k = 5; k < 11; k++)
				b.putChar(c[k]);
			b.putShort((short)0);
			b.putChar(c[11]).putChar(c[12]);
		}
	}

	/** the entries of a folder as they stand on the disk */
	private static byte[] folder(Node dir, Node parent, int bytes) {
		ByteBuffer b = ByteBuffer.allocate(bytes).order(ByteOrder.LITTLE_ENDIAN);
		if (parent != null) {
			entry(b, ".          ".getBytes(StandardCharsets.US_ASCII), 0x10, dir.cluster, 0, dir.file.lastModified());
			entry(b, "..         ".getBytes(StandardCharsets.US_ASCII), 0x10, parent.cluster, 0, dir.file.lastModified());
		} else
			entry(b, "DBGL       ".getBytes(StandardCharsets.US_ASCII), 0x08, 0, 0, System.currentTimeMillis());
		for (Node n: dir.children) {
			if (needsLong(n))
				longName(b, n.name, n.shortName);
			entry(b, n.shortName, n.dir ? 0x10: 0x20, n.clusters == 0 ? 0: n.cluster, n.dir ? 0: n.size, n.file.lastModified());
		}
		return b.array();
	}

	private static long count(Node dir, int cluster, boolean root) {
		shortNames(dir.children);
		int entries = root ? 1: 2;
		long used = 0;
		for (Node n: dir.children) {
			entries += entriesOf(n);
			if (n.dir)
				used += count(n, cluster, false);
			else {
				n.clusters = (int)((n.size + cluster - 1) / cluster);
				used += n.clusters;
			}
		}
		if (root) {
			dir.size = entries; // of the root folder: how many entries it needs
		} else {
			dir.clusters = (entries * 32 + cluster - 1) / cluster;
			used += dir.clusters;
		}
		return used;
	}

	private static int place(Node dir, int next, boolean root) {
		if (!root) {
			dir.cluster = next;
			next += dir.clusters;
		}
		for (Node n: dir.children)
			if (n.dir)
				next = place(n, next, false);
			else {
				n.cluster = next;
				next += n.clusters;
			}
		return next;
	}

	private static void write(RandomAccessFile out, Node dir, Node parent, long dataAt, int cluster, short[] fat) throws IOException {
		if (parent != null) {
			out.seek(dataAt + (long)(dir.cluster - 2) * cluster);
			out.write(folder(dir, parent, dir.clusters * cluster));
			chain(fat, dir);
		}
		byte[] piece = new byte[1 << 20];
		for (Node n: dir.children) {
			if (n.dir) {
				write(out, n, dir, dataAt, cluster, fat);
				continue;
			}
			chain(fat, n);
			out.seek(dataAt + (long)(n.cluster - 2) * cluster);
			long left = n.size;
			try (InputStream in = Files.newInputStream(n.file.toPath())) {
				while (left > 0) {
					int len = in.read(piece, 0, (int)Math.min(left, piece.length));
					if (len < 0)
						break; // shorter than it was: the rest stays zero
					out.write(piece, 0, len);
					left -= len;
				}
			}
		}
	}

	private static void chain(short[] fat, Node n) {
		for (int i = 0; i < n.clusters; i++)
			fat[n.cluster + i] = (short)(i == n.clusters - 1 ? 0xFFFF: n.cluster + i + 1);
	}

	/**
	 * Creates the image from a folder of the host: all its files and folders, with their long names and times, and room
	 * left free (a quarter more, at least 16 MB).
	 *
	 * @return the number of files on it
	 * @throws IOException if the folder cannot be read, holds too much (MAX_BYTES)
	 *                     or the image cannot be written; an image that was there stays then
	 */
	public static int create(File folder, File image) throws IOException {
		Node root = new Node(folder, "", true);
		scan(root, 0);
		int cluster = 0;
		long used = 0, total = 0;
		for (int c: new int[] {2048, 4096, 8192, 16384, 32768}) {
			used = count(root, c, true);
			// the root folder of FAT16 is of a fixed size, 512 entries as FORMAT makes it. A larger one is allowed by the
			// description of the drive, and DBGL read all of it back - a Windows 98 showed only what is in the first 512
			// entries (237 of more than 600 files with long names, seen 2026-12-25). So no more than fit: told, not cut off
			if (root.size > ROOT_ENTRIES)
				throw new IOException(rootFull());
			total = Math.max(32 * MB, ((used * c * 5 / 4 + 16 * MB) + MB - 1) / MB * MB);
			if (total <= (long)c * 64000) {
				cluster = c;
				break;
			}
		}
		if ((cluster == 0) || (total > MAX_BYTES + 100 * MB))
			throw new IOException(tooMuch());
		int heads = total <= 500 * MB ? 16: 64, spt = 63;
		long cylinders = Math.max(2, total / ((long)heads * spt * SECTOR));
		long sectors = cylinders * heads * spt, volume = sectors - HIDDEN;
		int rootEntries = ROOT_ENTRIES;
		int perCluster = cluster / SECTOR, rootSectors = rootEntries * 32 / SECTOR, fatSectors = 1;
		long clusters;
		while (true) {
			clusters = (volume - 1 - rootSectors - 2L * fatSectors) / perCluster;
			int needed = (int)(((clusters + 2) * 2 + SECTOR - 1) / SECTOR);
			if (needed <= fatSectors)
				break;
			fatSectors = needed;
		}
		if ((clusters < 4085) || (clusters >= 65525) || (used > clusters))
			throw new IOException(tooMuch());
		int last = place(root, 2, true);
		short[] fat = new short[(int)clusters + 2];
		fat[0] = (short)0xFFF8;
		fat[1] = (short)0xFFFF;
		long volumeAt = (long)HIDDEN * SECTOR, fatAt = volumeAt + SECTOR, rootAt = fatAt + 2L * fatSectors * SECTOR, dataAt = rootAt + (long)rootSectors * SECTOR;

		File part = new File(image.getPath() + ".part");
		try (RandomAccessFile out = new RandomAccessFile(part, "rw")) {
			out.setLength(0);
			out.setLength(sectors * SECTOR);
			// the partition table: one partition, all of the disk after the first track
			ByteBuffer mbr = ByteBuffer.allocate(SECTOR).order(ByteOrder.LITTLE_ENDIAN);
			mbr.put(0, (byte)0xCD).put(1, (byte)0x18); // not a disk to start from
			long endCyl = Math.min(1023, cylinders - 1);
			mbr.position(446);
			mbr.put((byte)0).put((byte)1).put((byte)1).put((byte)0);
			mbr.put((byte)(volume < 65536 ? 0x04: 0x06)).put((byte)(heads - 1)).put((byte)(spt | ((endCyl >> 2) & 0xC0))).put((byte)endCyl);
			mbr.putInt(HIDDEN).putInt((int)volume);
			mbr.put(510, (byte)0x55).put(511, (byte)0xAA);
			out.seek(0);
			out.write(mbr.array());
			// the boot sector of the partition with its description
			ByteBuffer bs = ByteBuffer.allocate(SECTOR).order(ByteOrder.LITTLE_ENDIAN);
			bs.put(new byte[] {(byte)0xEB, 0x3C, (byte)0x90}).put("MSWIN4.1".getBytes(StandardCharsets.US_ASCII));
			bs.putShort((short)SECTOR).put((byte)perCluster).putShort((short)1).put((byte)2).putShort((short)rootEntries);
			bs.putShort((short)(volume < 65536 ? volume: 0)).put((byte)0xF8).putShort((short)fatSectors).putShort((short)spt).putShort((short)heads);
			bs.putInt(HIDDEN).putInt(volume < 65536 ? 0: (int)volume);
			bs.put((byte)0x80).put((byte)0).put((byte)0x29).putInt((int)System.currentTimeMillis()).put("DBGL       ".getBytes(StandardCharsets.US_ASCII)).put("FAT16   ".getBytes(StandardCharsets.US_ASCII));
			bs.put(62, (byte)0xCD).put(63, (byte)0x18).put(510, (byte)0x55).put(511, (byte)0xAA);
			out.seek(volumeAt);
			out.write(bs.array());
			out.seek(rootAt);
			out.write(folder(root, null, rootSectors * SECTOR));
			write(out, root, null, dataAt, cluster, fat);
			ByteBuffer table = ByteBuffer.allocate(fatSectors * SECTOR).order(ByteOrder.LITTLE_ENDIAN);
			for (int i = 0; i < Math.min(fat.length, last); i++)
				table.putShort(i * 2, fat[i]);
			out.seek(fatAt);
			out.write(table.array());
			out.write(table.array());
		} catch (IOException | RuntimeException e) {
			Files.deleteIfExists(part.toPath());
			throw (e instanceof IOException io) ? io: new IOException(e);
		}
		Files.move(part.toPath(), image.toPath(), StandardCopyOption.REPLACE_EXISTING);
		return files(root);
	}

	/**
	 * The exchange drive of a game created anew with what is on it now and, over that, a folder or a ZIP file: what was
	 * there stays, files of the same name are replaced. (The image is written from scratch, DBGL does not write into one:
	 * what is there is read out, the new put over it, and all of it written.)
	 *
	 * @return the number of files on it afterwards
	 */
	public static int createAdding(File game, File source) throws IOException {
		java.nio.file.Path temp = Files.createTempDirectory("dbgl-x");
		try {
			File all = new File(temp.toFile(), "D");
			Files.createDirectories(all.toPath());
			List<Win9xFiles.Entry> there = Win9xFiles.readExchange(game);
			if (!there.isEmpty())
				Win9xFiles.copy(game, there, temp.toFile()); // into the folder "D" (Win9xFiles.target)
			if (source.isDirectory())
				copyTree(source.toPath(), all.toPath());
			else
				EditionUpdater.unzip(source, all);
			return create(all, of(game));
		} finally {
			try (java.util.stream.Stream<java.nio.file.Path> walk = Files.walk(temp)) {
				walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
			}
		}
	}

	private static void copyTree(java.nio.file.Path from, java.nio.file.Path to) throws IOException {
		try (java.util.stream.Stream<java.nio.file.Path> walk = Files.walk(from)) {
			for (java.nio.file.Path p: (Iterable<java.nio.file.Path>)walk::iterator) {
				java.nio.file.Path target = to.resolve(from.relativize(p).toString());
				if (Files.isDirectory(p))
					Files.createDirectories(target);
				else if (Files.isRegularFile(p)) {
					Files.createDirectories(target.getParent());
					Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.COPY_ATTRIBUTES);
				}
			}
		}
	}

	/** an exchange drive with nothing on it yet (of the smallest size) */
	public static void createEmpty(File image) throws IOException {
		java.nio.file.Path temp = Files.createTempDirectory("dbgl-x");
		try {
			create(temp.toFile(), image);
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	/** {@link #create(File, File)} with the content of a ZIP file, unpacked for it into a folder for the moment */
	public static int createFromZip(File zip, File image) throws IOException {
		java.nio.file.Path temp = Files.createTempDirectory("dbgl-x");
		try {
			EditionUpdater.unzip(zip, temp.toFile());
			return create(temp.toFile(), image);
		} finally {
			try (java.util.stream.Stream<java.nio.file.Path> all = Files.walk(temp)) {
				all.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
			}
		}
	}

	private static int files(Node dir) {
		int n = 0;
		for (Node c: dir.children)
			n += c.dir ? files(c): 1;
		return n;
	}

	/** whether the message of an IOException of create says that the folder holds too much */
	public static boolean isTooMuch(IOException e) {
		return tooMuch().equals(e.getMessage());
	}

	/** whether it says that the top folder has more files and folders than the root of the drive holds (long names take several entries) */
	public static boolean isRootFull(IOException e) {
		return rootFull().equals(e.getMessage());
	}
}
