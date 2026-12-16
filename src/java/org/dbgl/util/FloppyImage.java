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
import java.util.ArrayList;
import java.util.List;


/**
 * alpha 57: reads the files of a floppy disk image (FAT12, or FAT16 for the rare larger ones), as the disks of Windows 3.x are
 * mostly kept (.ima, .img, .dsk, .flp, .vfd: all the same, the bare sectors of the disk). Read only; an image is taken for one
 * by what its first sector says, not by its name. Nothing in it is trusted: every number is checked against the size of the image.
 */
public final class FloppyImage {

	/** the largest image read: a 2.88 MB disk, with some room */
	public static final int MAX_SIZE = 4 * 1024 * 1024;
	private static final int MAX_ENTRIES = 4096, MAX_DEPTH = 8;

	/** a file in the image: its path with "/" between folders (as on the disk, in capitals), where it starts and its size */
	public record Entry(String path, int cluster, int size, int year, int minute) {
	}

	private final byte[] d_;
	private final int bytesPerSector_, sectorsPerCluster_, fatStart_, rootStart_, rootEntries_, dataStart_, clusters_;
	private final boolean fat16_;

	private FloppyImage(byte[] d) throws IOException {
		d_ = d;
		bytesPerSector_ = u16(11);
		sectorsPerCluster_ = d[13] & 0xFF;
		int reserved = u16(14), fats = d[16] & 0xFF, sectorsPerFat = u16(22);
		rootEntries_ = u16(17);
		int total = u16(19) != 0 ? u16(19): (int)Math.min(Integer.MAX_VALUE, u32(32));
		if (!plausible(d, d.length))
			throw new IOException("not a floppy disk image");
		fatStart_ = reserved * bytesPerSector_;
		rootStart_ = fatStart_ + fats * sectorsPerFat * bytesPerSector_;
		dataStart_ = rootStart_ + ((rootEntries_ * 32 + bytesPerSector_ - 1) / bytesPerSector_) * bytesPerSector_;
		int dataSectors = Math.min(total, d.length / bytesPerSector_) - dataStart_ / bytesPerSector_;
		if ((dataStart_ > d.length) || (dataSectors <= 0))
			throw new IOException("not a floppy disk image");
		clusters_ = dataSectors / sectorsPerCluster_;
		fat16_ = clusters_ >= 4085;
	}

	/** whether these bytes (at least the first sector) of a file of this size look like a floppy disk with a FAT file system */
	public static boolean plausible(byte[] head, long size) {
		if ((head == null) || (head.length < 512) || (size < 160 * 1024) || (size > MAX_SIZE))
			return false;
		int bps = (head[11] & 0xFF) | ((head[12] & 0xFF) << 8), spc = head[13] & 0xFF, reserved = (head[14] & 0xFF) | ((head[15] & 0xFF) << 8);
		int fats = head[16] & 0xFF, root = (head[17] & 0xFF) | ((head[18] & 0xFF) << 8), spf = (head[22] & 0xFF) | ((head[23] & 0xFF) << 8);
		int media = head[21] & 0xFF;
		return ((bps == 512) || (bps == 1024) || (bps == 2048)) && (spc > 0) && (Integer.bitCount(spc) == 1) && (reserved > 0) && (fats >= 1) && (fats <= 2)
				&& (root > 0) && (root <= 1024) && (spf > 0) && (spf <= 64) && (media >= 0xF0);
	}

	public static FloppyImage of(byte[] image) throws IOException {
		if ((image == null) || (image.length < 512) || (image.length > MAX_SIZE))
			throw new IOException("not a floppy disk image");
		return new FloppyImage(image);
	}

	public static FloppyImage open(File file) throws IOException {
		if (file.length() > MAX_SIZE)
			throw new IOException("not a floppy disk image: " + file.getName());
		return of(java.nio.file.Files.readAllBytes(file.toPath()));
	}

	/** every file of the disk, those in folders too */
	public List<Entry> files() {
		List<Entry> found = new ArrayList<>();
		directory(rootStart_, rootEntries_, -1, "", 0, found);
		return found;
	}

	/** the bytes of a file; shorter than its size says if the disk ends before */
	public byte[] read(Entry e) {
		byte[] out = new byte[Math.max(0, Math.min(e.size(), d_.length))];
		int done = 0, cluster = e.cluster(), bytes = sectorsPerCluster_ * bytesPerSector_;
		for (int n = 0; (done < out.length) && valid(cluster) && (n <= clusters_); n++) {
			int from = dataStart_ + (cluster - 2) * bytes, len = Math.min(bytes, out.length - done);
			if ((from < 0) || (from + len > d_.length))
				break;
			System.arraycopy(d_, from, out, done, len);
			done += len;
			cluster = next(cluster);
		}
		return done == out.length ? out: java.util.Arrays.copyOf(out, done);
	}

	private boolean valid(int cluster) {
		return (cluster >= 2) && (cluster < clusters_ + 2);
	}

	private int next(int cluster) {
		if (fat16_) {
			int at = fatStart_ + cluster * 2;
			return at + 1 < d_.length ? u16(at): 0;
		}
		int at = fatStart_ + cluster * 3 / 2;
		if (at + 1 >= d_.length)
			return 0;
		int v = u16(at);
		return (cluster & 1) == 1 ? v >> 4: v & 0xFFF;
	}

	/** the entries of the root (a fixed area) or of a folder (a chain of clusters) */
	private void directory(int rootAt, int rootCount, int cluster, String prefix, int depth, List<Entry> found) {
		if (depth > MAX_DEPTH)
			return;
		int bytes = sectorsPerCluster_ * bytesPerSector_;
		List<int[]> areas = new ArrayList<>(); // {offset, entries}
		if (cluster < 0)
			areas.add(new int[] {rootAt, rootCount});
		else
			for (int n = 0, c = cluster; valid(c) && (n <= clusters_); n++, c = next(c))
				areas.add(new int[] {dataStart_ + (c - 2) * bytes, bytes / 32});
		for (int[] area: areas)
			for (int i = 0; i < area[1]; i++) {
				int at = area[0] + i * 32;
				if ((at < 0) || (at + 32 > d_.length) || (found.size() >= MAX_ENTRIES))
					return;
				int first = d_[at] & 0xFF, attr = d_[at + 11] & 0xFF;
				if (first == 0)
					return; // the end of this directory
				if ((first == 0xE5) || ((attr & 0x0F) == 0x0F) || ((attr & 0x08) != 0) || (first == '.'))
					continue; // deleted, a long name, the label of the disk, "." and ".."
				String name = name(at);
				if (name.isEmpty())
					continue;
				int start = u16(at + 26);
				if ((attr & 0x10) != 0)
					directory(0, 0, start, prefix + name + "/", depth + 1, found);
				else
					found.add(new Entry(prefix + name, start, (int)Math.min(Integer.MAX_VALUE, u32(at + 28)), 1980 + ((u16(at + 24) >> 9) & 0x7F), (u16(at + 22) >> 5) & 0x3F));
			}
	}

	/** NAME.EXT of an entry, only what a name on a DOS disk may have (anything else: the entry is left out) */
	private String name(int at) {
		String base = new String(d_, at, 8, StandardCharsets.ISO_8859_1).stripTrailing(), ext = new String(d_, at + 8, 3, StandardCharsets.ISO_8859_1).stripTrailing();
		String name = ext.isEmpty() ? base: base + "." + ext;
		return name.matches("[A-Za-z0-9!#$%&'()@^_`{}~\\-\\u0080-\\u00FF]{1,8}(\\.[A-Za-z0-9!#$%&'()@^_`{}~\\-\\u0080-\\u00FF]{1,3})?") ? name.toUpperCase(java.util.Locale.ROOT): "";
	}

	private int u16(int at) {
		return (d_[at] & 0xFF) | ((d_[at + 1] & 0xFF) << 8);
	}

	private long u32(int at) {
		return (u16(at) & 0xFFFFL) | ((u16(at + 2) & 0xFFFFL) << 16);
	}
}
