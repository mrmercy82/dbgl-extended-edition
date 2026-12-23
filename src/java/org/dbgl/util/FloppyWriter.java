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

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;


/**
 * alpha 58: a floppy disk image written from scratch: 1.44 MB, FAT12, a few files in its root folder. For what DBGL hands
 * to a Windows 95/98 that runs from a hard disk image DBGL does not write into: the files that tell it which program to
 * start. The layout is that of a 3.5" HD disk as DOS formats it (and as IMGMAKE -t fd_1440 of DOSBox-X creates it, which
 * a Windows 98 read in a trial of 2026-12-20): 2880 sectors, 1 sector per cluster, 2 FATs of 9 sectors, 224 root entries.
 * (FloppyImage reads such images.)
 */
public final class FloppyWriter {

	private static final int SECTOR = 512, SECTORS = 2880, FAT_SECTORS = 9, ROOT_ENTRIES = 224, ROOT_AT = 1 + 2 * FAT_SECTORS, DATA_AT = ROOT_AT + ROOT_ENTRIES * 32 / SECTOR;

	private FloppyWriter() {
	}

	/** whether a name fits the root folder of the disk: 1 to 8 letters or digits, a dot, 1 to 3 */
	public static boolean isName(String name) {
		return (name != null) && name.matches("[A-Z0-9_-]{1,8}\\.[A-Z0-9]{1,3}");
	}

	/**
	 * @param files name (8.3, capital letters) to content, in the order they are to stand on the disk
	 * @param label the name of the disk, at most 11 capital letters or digits
	 * @return the image, 1474560 bytes
	 */
	public static byte[] fat12(Map<String, byte[]> files, String label) {
		return fat12(files, label, java.util.Set.of());
	}

	/**
	 * @param hidden the names among the files that are hidden ones: there for programs that open them by name, not shown in
	 *               the window of the drive (and not found by "if exist" or COPY of a batch file)
	 */
	public static byte[] fat12(Map<String, byte[]> files, String label, java.util.Set<String> hidden) {
		String volume = String.format(Locale.ROOT, "%-11s", label == null ? "": label.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9 ]", "")).substring(0, 11);
		byte[] image = new byte[SECTORS * SECTOR];
		ByteBuffer b = ByteBuffer.wrap(image).order(ByteOrder.LITTLE_ENDIAN);
		// the boot sector with the description of the disk
		b.put(new byte[] {(byte)0xEB, 0x3C, (byte)0x90}).put("MSWIN4.1".getBytes(StandardCharsets.US_ASCII));
		b.putShort((short)SECTOR).put((byte)1).putShort((short)1).put((byte)2).putShort((short)ROOT_ENTRIES).putShort((short)SECTORS).put((byte)0xF0).putShort((short)FAT_SECTORS);
		b.putShort((short)18).putShort((short)2).putInt(0).putInt(0);
		b.put((byte)0).put((byte)0).put((byte)0x29).putInt(0x4442474C).put(volume.getBytes(StandardCharsets.US_ASCII)).put("FAT12   ".getBytes(StandardCharsets.US_ASCII));
		image[62] = (byte)0xCD; // not a disk to start from: INT 18h
		image[63] = 0x18;
		image[510] = 0x55;
		image[511] = (byte)0xAA;
		int[] fat = new int[(SECTORS - DATA_AT) + 2];
		fat[0] = 0xFF0;
		fat[1] = 0xFFF;
		int entry = ROOT_AT * SECTOR, cluster = 2;
		if (!volume.isBlank()) {
			System.arraycopy(volume.getBytes(StandardCharsets.US_ASCII), 0, image, entry, 11);
			image[entry + 11] = 0x08;
			stamp(b, entry);
			entry += 32;
		}
		for (Map.Entry<String, byte[]> file: files.entrySet()) {
			String name = file.getKey();
			byte[] content = file.getValue();
			if (!isName(name))
				throw new IllegalArgumentException("not a name for a floppy disk: " + name);
			int clusters = (content.length + SECTOR - 1) / SECTOR;
			if ((cluster + clusters > fat.length) || (entry >= DATA_AT * SECTOR))
				throw new IllegalArgumentException("too much for a floppy disk: " + name);
			int dot = name.indexOf('.');
			String field = String.format(Locale.ROOT, "%-8s%-3s", name.substring(0, dot), name.substring(dot + 1));
			System.arraycopy(field.getBytes(StandardCharsets.US_ASCII), 0, image, entry, 11);
			image[entry + 11] = (byte)(hidden.contains(name) ? 0x22: 0x20);
			stamp(b, entry);
			b.putShort(entry + 26, (short)(clusters == 0 ? 0: cluster)).putInt(entry + 28, content.length);
			System.arraycopy(content, 0, image, (DATA_AT + cluster - 2) * SECTOR, content.length);
			for (int i = 0; i < clusters; i++, cluster++)
				fat[cluster] = (i == clusters - 1) ? 0xFFF: cluster + 1;
			entry += 32;
		}
		// the two tables: 12 bits for each cluster, two of them in three bytes
		for (int copy = 0; copy < 2; copy++) {
			int at = (1 + copy * FAT_SECTORS) * SECTOR;
			for (int i = 0; i + 1 < fat.length; i += 2) {
				int first = fat[i], second = fat[i + 1], p = at + (i / 2) * 3;
				image[p] = (byte)first;
				image[p + 1] = (byte)((first >> 8) | (second << 4));
				image[p + 2] = (byte)(second >> 4);
			}
		}
		return image;
	}

	/** date and time of a directory entry: now */
	private static void stamp(ByteBuffer b, int entry) {
		java.time.LocalDateTime now = java.time.LocalDateTime.now();
		int year = Math.max(1980, Math.min(2107, now.getYear()));
		short date = (short)(((year - 1980) << 9) | (now.getMonthValue() << 5) | now.getDayOfMonth());
		short time = (short)((now.getHour() << 11) | (now.getMinute() << 5) | (now.getSecond() / 2));
		b.putShort(entry + 14, time).putShort(entry + 16, date).putShort(entry + 18, date).putShort(entry + 22, time).putShort(entry + 24, date);
	}
}
