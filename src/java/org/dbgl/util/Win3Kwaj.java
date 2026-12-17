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

import java.io.IOException;
import java.util.Arrays;


/**
 * alpha 57: files packed in the "KWAJ" way of Microsoft's COMPRESS.EXE (the later one; the files on the disks of
 * Windows 3.11 are packed so, where those of Windows 3.1 and of most driver disks are "SZDD"). After the mark come the method,
 * the place where the data starts and flags for what the header holds besides (the size unpacked, the name). The methods:
 * 0 not packed, 1 every byte inverted, 2 the LZSS of SZDD, 3 LZSS with Huffman codes, 4 MSZIP (not read here).
 */
public final class Win3Kwaj {

	private Win3Kwaj() {
	}

	private static final byte[] MARK = {'K', 'W', 'A', 'J', (byte)0x88, (byte)0xF0, 0x27, (byte)0xD1};
	private static final int LIMIT = 32 * 1024 * 1024;

	public static boolean is(byte[] head) {
		return (head.length >= MARK.length) && Arrays.equals(Arrays.copyOf(head, MARK.length), MARK);
	}

	/**
	 * @return the file unpacked
	 * @throws IOException if it is damaged, packed in a way not read here, or does not come to the size its header names
	 */
	public static byte[] expand(byte[] in, String name) throws IOException {
		if (!is(in) || (in.length < 14))
			throw new IOException("not packed (KWAJ): " + name);
		int method = u16(in, 8), data = u16(in, 10), flags = u16(in, 12);
		long size = -1;
		if (((flags & 1) != 0) && (in.length >= 18))
			size = (in[14] & 0xFFL) | ((in[15] & 0xFFL) << 8) | ((in[16] & 0xFFL) << 16) | ((in[17] & 0xFFL) << 24);
		if ((data < 14) || (data > in.length) || (size > LIMIT))
			throw new IOException("damaged: " + name);
		byte[] out;
		switch (method) {
			case 0:
				out = Arrays.copyOfRange(in, data, in.length);
				break;
			case 1:
				out = Arrays.copyOfRange(in, data, in.length);
				for (int i = 0; i < out.length; i++)
					out[i] = (byte)~out[i];
				break;
			case 2:
				out = lzss(in, data, size);
				break;
			case 3:
				out = lzh(in, data, size, name);
				break;
			default:
				throw new IOException("packed in a way DBGL does not unpack (KWAJ method " + method + "): " + name);
		}
		if ((size >= 0) && (out.length != size))
			throw new IOException("damaged (" + out.length + " of " + size + " bytes): " + name);
		return out;
	}

	private static int u16(byte[] b, int at) {
		return (b[at] & 0xFF) | ((b[at + 1] & 0xFF) << 8);
	}

	/** grows as needed, never beyond the size named or the limit */
	private static final class Out {
		byte[] data = new byte[16384];
		int length;
		final long max;

		Out(long size) {
			max = size >= 0 ? size: LIMIT;
		}

		boolean full() {
			return length >= max;
		}

		void put(byte b) {
			if (length == data.length)
				data = Arrays.copyOf(data, data.length * 2);
			data[length++] = b;
		}

		byte[] bytes() {
			return Arrays.copyOf(data, length);
		}
	}

	/** as in SZDD: a byte of flags, then for each bit a byte as it is (1) or two bytes for a piece of the window (0) */
	private static byte[] lzss(byte[] in, int i, long size) {
		Out out = new Out(size);
		byte[] window = new byte[4096];
		Arrays.fill(window, (byte)' ');
		int pos = 4096 - 16;
		while (!out.full() && (i < in.length)) {
			int flags = in[i++] & 0xFF;
			for (int bit = 0; (bit < 8) && !out.full() && (i < in.length); bit++) {
				if ((flags & (1 << bit)) != 0) {
					out.put(window[pos] = in[i++]);
					pos = (pos + 1) & 0xFFF;
				} else {
					if (i + 1 >= in.length)
						return out.bytes();
					int from = (in[i] & 0xFF) | ((in[i + 1] & 0xF0) << 4), length = (in[i + 1] & 0x0F) + 3;
					i += 2;
					for (int n = 0; (n < length) && !out.full(); n++) {
						out.put(window[pos] = window[(from + n) & 0xFFF]);
						pos = (pos + 1) & 0xFFF;
					}
				}
			}
		}
		return out.bytes();
	}

	/** the bits of the data, the highest of each byte first; -1 at the end */
	private static final class Bits {
		final byte[] in;
		int at, bit = 7;

		Bits(byte[] in, int at) {
			this.in = in;
			this.at = at;
		}

		int next() {
			if (at >= in.length)
				return -1;
			int b = (in[at] >> bit) & 1;
			if (--bit < 0) {
				bit = 7;
				at++;
			}
			return b;
		}

		int read(int n) {
			int v = 0;
			for (int i = 0; i < n; i++) {
				int b = next();
				if (b < 0)
					return -1;
				v = (v << 1) | b;
			}
			return v;
		}
	}

	/** a Huffman code given by the length of the code of each symbol (0: not used): shorter codes first, then by symbol */
	private static final class Code {
		final int[] lens, codes;
		/** the symbol of each code, looked up by its length and its bits (a search through all symbols for every bit is slow) */
		final java.util.Map<Integer, Integer> symbols = new java.util.HashMap<>();
		int max;

		Code(int[] lens) throws IOException {
			this.lens = lens;
			codes = new int[lens.length];
			for (int l: lens)
				max = Math.max(max, l);
			int code = 0;
			for (int len = 1; len <= max; len++) {
				for (int s = 0; s < lens.length; s++)
					if (lens[s] == len) {
						symbols.put((len << 20) | code, s);
						codes[s] = code++;
					}
				if (code > (1 << len))
					throw new IOException("damaged (Huffman code)");
				code <<= 1;
			}
		}

		int symbol(Bits bits) {
			int code = 0;
			for (int len = 1; len <= max; len++) {
				int b = bits.next();
				if (b < 0)
					return -1;
				code = (code << 1) | b;
				Integer s = symbols.get((len << 20) | code);
				if (s != null)
					return s;
			}
			return -1;
		}
	}

	/** the lengths of the codes of a table, written in one of four ways */
	private static Code table(Bits bits, int type, int symbols) throws IOException {
		int[] lens = new int[symbols];
		int c;
		switch (type) {
			case 0: // all the same: as many bits as the number of symbols needs
				Arrays.fill(lens, symbols == 16 ? 4: symbols == 32 ? 5: symbols == 64 ? 6: 8);
				break;
			case 1: // the same as before (0), one more (10), or a new length (11 and four bits)
				lens[0] = c = bits.read(4);
				for (int i = 1; i < symbols; i++) {
					if (bits.read(1) != 0) {
						if (bits.read(1) == 0)
							c++;
						else
							c = bits.read(4);
					}
					lens[i] = c;
				}
				break;
			case 2: // one less, the same, one more (two bits), or a new length (11 and four bits)
				lens[0] = c = bits.read(4);
				for (int i = 1; i < symbols; i++) {
					int sel = bits.read(2);
					if (sel == 3)
						c = bits.read(4);
					else
						c += sel - 1;
					lens[i] = c;
				}
				break;
			case 3: // four bits each
				for (int i = 0; i < symbols; i++)
					lens[i] = bits.read(4);
				break;
			default:
				throw new IOException("damaged (table)");
		}
		for (int l: lens)
			if ((l < 0) || (l > 16))
				throw new IOException("damaged (table)");
		return new Code(lens);
	}

	/**
	 * Method 3: six times four bits say how the five tables are written (the sixth fills the byte), then the tables: lengths of
	 * matches after a match and after literals, lengths of runs of literals, the upper part of offsets, literals. Then, until
	 * the end: a match length; more than 0 is a match of that length + 2 at an offset (a symbol and six bits) back in the
	 * window of 4096 bytes; 0 is a run of literals (a symbol + 1; a run of 32 is followed by a match length of the first table
	 * again).
	 */
	private static byte[] lzh(byte[] in, int data, long size, String name) throws IOException {
		Bits bits = new Bits(in, data);
		int[] types = new int[6];
		for (int i = 0; i < 6; i++)
			if ((types[i] = bits.read(4)) < 0)
				throw new IOException("damaged: " + name);
		Code matchLen1 = table(bits, types[0], 16), matchLen2 = table(bits, types[1], 16), litLen = table(bits, types[2], 32), offset = table(bits, types[3], 64),
				literal = table(bits, types[4], 256);
		Out out = new Out(size);
		byte[] window = new byte[4096];
		Arrays.fill(window, (byte)' ');
		int pos = 0;
		boolean litRun = false;
		while (!out.full()) {
			int len = (litRun ? matchLen2: matchLen1).symbol(bits);
			if (len < 0)
				break;
			if (len > 0) {
				len += 2;
				litRun = false;
				int high = offset.symbol(bits), low = bits.read(6);
				if ((high < 0) || (low < 0))
					break;
				int back = (high << 6) | low;
				for (int n = 0; (n < len) && !out.full(); n++) {
					out.put(window[pos] = window[(pos + 4096 - back) & 0xFFF]);
					pos = (pos + 1) & 0xFFF;
				}
			} else {
				len = litLen.symbol(bits);
				if (len < 0)
					break;
				len++;
				litRun = len != 32;
				for (int n = 0; (n < len) && !out.full(); n++) {
					int b = literal.symbol(bits);
					if (b < 0)
						return out.bytes();
					out.put(window[pos] = (byte)b);
					pos = (pos + 1) & 0xFFF;
				}
			}
		}
		return out.bytes();
	}
}
