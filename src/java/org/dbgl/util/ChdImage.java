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


/**
 * alpha 56: what a CHD file (MAME) holds, read from its header and the tags of its metadata only, never from its content.
 * DOSBox-X mounts a CHD only as a CD, and only one whose tracks are told in the newer way (tag CHT2).
 */
public final class ChdImage {

	public enum Kind {
		/** a CD that DOSBox-X reads */
		CD,
		/** a CD in an older way (CHTR, CHCD): DOSBox-X finds no track in it; chdman can pack it anew */
		OLD_CD,
		/** a hard disk (GDDD, or a CHD of version 1 or 2) */
		HARDDISK,
		/** a DVD (chdman createdvd) */
		DVD,
		/** a GD-ROM (Dreamcast, arcade) */
		GDROM,
		/** something else, no CHD, or not readable */
		OTHER
	}

	private static final byte[] SIGNATURE = "MComprHD".getBytes(StandardCharsets.US_ASCII);
	private static final int MAX_ENTRIES = 1000;

	private ChdImage() {
	}

	public static Kind kindOf(File file) {
		try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
			byte[] header = new byte[64];
			if (in.length() < header.length)
				return Kind.OTHER;
			in.readFully(header);
			for (int i = 0; i < SIGNATURE.length; i++)
				if (header[i] != SIGNATURE[i])
					return Kind.OTHER;
			long version = u32(header, 12);
			long metaOffset;
			if ((version == 1) || (version == 2))
				return Kind.HARDDISK; // these knew only hard disks, their size is in the header
			else if ((version == 3) || (version == 4))
				metaOffset = u64(header, 36);
			else if (version == 5)
				metaOffset = u64(header, 48);
			else
				return Kind.OTHER;
			boolean cd2 = false, oldCd = false, hardDisk = false, dvd = false, gdrom = false;
			byte[] entry = new byte[16];
			for (int n = 0; (metaOffset != 0) && (n < MAX_ENTRIES); n++) {
				if ((metaOffset < 0) || (metaOffset + entry.length > in.length()))
					break;
				in.seek(metaOffset);
				in.readFully(entry);
				String tag = new String(entry, 0, 4, StandardCharsets.US_ASCII);
				switch (tag) {
					case "CHT2" -> cd2 = true;
					case "CHTR", "CHCD" -> oldCd = true;
					case "GDDD" -> hardDisk = true;
					case "DVD " -> dvd = true;
					case "CHGT", "CHGD" -> gdrom = true;
					default -> {
						// other tags (e.g. of a hard disk's identity) say nothing here
					}
				}
				metaOffset = u64(entry, 8);
			}
			if (gdrom)
				return Kind.GDROM;
			if (cd2)
				return Kind.CD;
			if (oldCd)
				return Kind.OLD_CD;
			if (hardDisk)
				return Kind.HARDDISK;
			if (dvd)
				return Kind.DVD;
			return Kind.OTHER;
		} catch (IOException | RuntimeException e) {
			return Kind.OTHER;
		}
	}

	/** the key of the text in "Profile prüfen" (dialog.checkprofiles.*) for a CHD that DOSBox-X does not mount, or null */
	public static String problemKey(Kind kind) {
		return switch (kind) {
			case CD -> null;
			case OLD_CD -> "chdoldcd";
			case HARDDISK -> "chdharddisk";
			case DVD -> "chddvd";
			case GDROM -> "chdgdrom";
			case OTHER -> "chdnotcd";
		};
	}

	private static long u32(byte[] b, int at) {
		return ((b[at] & 0xffL) << 24) | ((b[at + 1] & 0xffL) << 16) | ((b[at + 2] & 0xffL) << 8) | (b[at + 3] & 0xffL);
	}

	private static long u64(byte[] b, int at) {
		return (u32(b, at) << 32) | u32(b, at + 4);
	}
}
