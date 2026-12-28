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


/**
 * Alpha 59: the file in which Windows 95/98 keeps how a program for DOS is started (.pif). DBGL writes one that starts a game in
 * the MS-DOS mode, with the current configuration (that is when Windows runs DOSSTART.BAT, with the mouse driver in it) and
 * without the question whether to. The layout and its default values are those of a file a Windows 98 SE wrote (2026-12-27).
 */
public final class PifFile {

	private static final int PATH = 0x24, PATH_MAX = 62, FOLDER = 0x65, FOLDER_MAX = 63, PARAMETERS = 0xA5, PARAMETERS_386 = 0x28, PARAMETERS_MAX = 63, FIRST_HEADING = 0x171, HEADING = 0x16, SIZE = 0x3C7;
	private static final int HEAD_386 = 0x187, DATA_386 = 0x19D, LENGTH_386 = 0x68, HEAD_VMM = 0x205, DATA_VMM = 0x21B, LENGTH_VMM = 0x1AC;
	private static final int FLAGS = 0x10, DEFAULTS = 0x00021002, MSDOS_MODE = 0x00800000, NO_WARNING = 0x10000000;
	private static final String NAME_386 = "WINDOWS 386 3.0";

	private PifFile() {
	}

	/**
	 * @param program its path with short names ("C:\\GAMES\\GO.EXE")
	 * @return null if that path is none such a file can hold
	 */
	public static byte[] msdosMode(String title, String program) {
		return msdosMode(title, program, "");
	}

	/** @param parameters for the program; null comes back too if they are too long or have letters such a file cannot be trusted with */
	public static byte[] msdosMode(String title, String program, String parameters) {
		if (!parameters.matches("[\\x20-\\x7E]{0," + PARAMETERS_MAX + "}"))
			return null;
		int slash = program == null ? -1: program.lastIndexOf('\\');
		if ((slash < 2) || (program.length() > PATH_MAX) || !program.matches("[\\x21-\\x7E]+"))
			return null;
		ByteBuffer b = ByteBuffer.allocate(SIZE).order(ByteOrder.LITTLE_ENDIAN);
		b.put(1, (byte)0x78);
		put(b, 2, String.format("%-30.30s", title.replaceAll("[^\\x20-\\x7E]", " ")));
		b.putShort(0x20, (short)640);
		put(b, PATH, program);
		String folder = program.substring(0, slash == 2 ? 3: slash);
		put(b, FOLDER, folder.substring(0, Math.min(FOLDER_MAX, folder.length())));
		put(b, PARAMETERS, parameters);
		b.put(0xE6, (byte)1).put(0xE8, (byte)0xFF).put(0xE9, (byte)25).put(0xEA, (byte)80).put(0xED, (byte)7);
		heading(b, FIRST_HEADING, "MICROSOFT PIFEX", HEAD_386, 0, FIRST_HEADING);
		heading(b, HEAD_386, NAME_386, HEAD_VMM, DATA_386, LENGTH_386);
		b.putShort(DATA_386, (short)640).putShort(DATA_386 + 4, (short)100).putShort(DATA_386 + 6, (short)50).putShort(DATA_386 + 8, (short)-1).putShort(DATA_386 + 12, (short)-1);
		b.putInt(DATA_386 + FLAGS, DEFAULTS | MSDOS_MODE | NO_WARNING).putShort(DATA_386 + 0x14, (short)0x1F);
		put(b, DATA_386 + PARAMETERS_386, parameters);
		heading(b, HEAD_VMM, "WINDOWS VMM 4.0", 0xFFFF, DATA_VMM, LENGTH_VMM);
		put(b, DATA_VMM + 0x58, "PIFMGR.DLL");
		for (int[] v: new int[][] {{0xAA, 2}, {0xB6, 50}, {0xB8, 1}, {0xC4, 1}, {0xC8, 5}, {0xCA, 25}, {0xCC, 3}, {0xCE, 200}, {0xD0, 1000}, {0xD2, 2}, {0xD4, 10}, {0xD6, 1}, {0xDE, 28}, {0x12C, 3}, {0x13C, 22}, {0x1AA, 1}})
			b.putShort(DATA_VMM + v[0], (short)v[1]);
		put(b, DATA_VMM + 0xEA, "Terminal");
		put(b, DATA_VMM + 0x10A, "Lucida Console");
		return b.array();
	}

	/** the same two settings in a file Windows wrote, the rest as it is; null if it is not such a file, or has a configuration of its own */
	public static byte[] withMsdosMode(byte[] pif) {
		if (pif == null)
			return null;
		ByteBuffer b = ByteBuffer.wrap(pif.clone()).order(ByteOrder.LITTLE_ENDIAN);
		int flags = -1;
		for (int at = FIRST_HEADING, n = 0; (at != 0xFFFF) && (n < 16); n++) {
			if ((at < FIRST_HEADING) || (at + HEADING > pif.length))
				return null;
			String name = new String(pif, at, 15, StandardCharsets.ISO_8859_1);
			if (name.startsWith("CONFIG  SYS") || name.startsWith("AUTOEXECBAT"))
				return null;
			if (name.equals(NAME_386))
				flags = (b.getShort(at + 0x12) & 0xFFFF) + FLAGS;
			at = b.getShort(at + 0x10) & 0xFFFF;
		}
		if ((flags < 0) || (flags + 4 > pif.length))
			return null;
		b.putInt(flags, b.getInt(flags) | MSDOS_MODE | NO_WARNING);
		return b.array();
	}

	private static void put(ByteBuffer b, int at, String text) {
		b.put(at, text.getBytes(StandardCharsets.US_ASCII));
	}

	private static void heading(ByteBuffer b, int at, String name, int next, int data, int length) {
		put(b, at, name);
		b.putShort(at + 0x10, (short)next).putShort(at + 0x12, (short)data).putShort(at + 0x14, (short)length);
	}
}
