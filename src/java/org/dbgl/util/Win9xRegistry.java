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
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


/**
 * alpha 59: reads the registry of a Windows 95/98 (SYSTEM.DAT, USER.DAT), nothing is written. The file has the tree of the keys
 * ("RGKN": where the parent, the first key below and the next one are) and blocks ("RGDB") with their names and values. The
 * format as described by the libcreg project (Windows 9x Registry File format); all numbers in it are taken with care, a
 * damaged file gives an IOException or less keys, never an endless search.
 */
public final class Win9xRegistry {

	private static final int TREE = 0x20, NODE = 28, BLOCK_HEADER = 0x20, KEY_HEADER = 20, VALUE_HEADER = 12, NONE = -1, MAX_KEYS = 500_000;

	private final ByteBuffer data_;
	private final Charset charset_;
	/** where the name and values of a key are, by the number of its block and its own in it */
	private final Map<Integer, Integer> entries_ = new HashMap<>();
	private final int root_;

	public Win9xRegistry(byte[] file, Charset charset) throws IOException {
		data_ = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
		charset_ = charset;
		try {
			if ((file.length < 0x60) || !sign(0, "CREG") || !sign(TREE, "RGKN"))
				throw new IOException("no registry of Windows 95/98");
			int blocks = u16(0x10), at = data_.getInt(8);
			for (int i = 0; (i < blocks) && (at > 0) && (at + BLOCK_HEADER <= file.length) && sign(at, "RGDB"); i++) {
				int size = data_.getInt(at + 4), number = u16(at + 14), end = Math.min(file.length, at + size);
				for (int pos = at + BLOCK_HEADER; pos + KEY_HEADER <= end;) {
					int length = data_.getInt(pos), id = u16(pos + 4);
					if (length < KEY_HEADER)
						break;
					if (id != 0xffff)
						entries_.putIfAbsent((number << 16) | id, pos);
					pos += length;
				}
				if (size < BLOCK_HEADER)
					break;
				at += size;
			}
			root_ = TREE + data_.getInt(TREE + 8);
		} catch (IndexOutOfBoundsException e) {
			throw new IOException("registry cut off", e);
		}
	}

	private boolean sign(int at, String sign) {
		for (int i = 0; i < sign.length(); i++)
			if (data_.get(at + i) != sign.charAt(i))
				return false;
		return true;
	}

	private int u16(int at) {
		return data_.getShort(at) & 0xffff;
	}

	private String text(int at, int length) {
		byte[] b = new byte[length];
		data_.get(at, b);
		int end = 0;
		while ((end < length) && (b[end] != 0))
			end++;
		return new String(b, 0, end, charset_);
	}

	private int entry(int node) {
		return entries_.getOrDefault((u16(node + 26) << 16) | u16(node + 24), NONE);
	}

	private String name(int node) {
		int at = entry(node);
		return at == NONE ? "": text(at + KEY_HEADER, u16(at + 12));
	}

	private List<Integer> below(int node) {
		List<Integer> result = new ArrayList<>();
		for (int next = data_.getInt(node + 16); (next != NONE) && (result.size() < MAX_KEYS); next = data_.getInt(TREE + next + 20))
			result.add(TREE + next);
		return result;
	}

	/** the key of this path ("Software\\Microsoft"), in any case; NONE if there is none */
	private int find(String path) {
		int node = root_;
		if (path.isEmpty())
			return node;
		for (String part: path.split("\\\\")) {
			int found = NONE;
			for (int child: below(node))
				if (name(child).equalsIgnoreCase(part)) {
					found = child;
					break;
				}
			if (found == NONE)
				return NONE;
			node = found;
		}
		return node;
	}

	/** the names of the keys right below this one; none if there is no such key */
	public List<String> keys(String path) {
		try {
			int node = find(path);
			return node == NONE ? List.of(): below(node).stream().map(this::name).filter(n -> !n.isEmpty()).toList();
		} catch (IndexOutOfBoundsException | NegativeArraySizeException e) {
			return List.of();
		}
	}

	/** the values with text of a key, by their names in small letters; the default one is "" */
	public Map<String, String> texts(String path) {
		Map<String, String> result = new LinkedHashMap<>();
		try {
			int node = find(path), at = node == NONE ? NONE: entry(node);
			if (at == NONE)
				return result;
			int count = u16(at + 14), pos = at + KEY_HEADER + u16(at + 12), end = at + data_.getInt(at);
			for (int i = 0; (i < count) && (pos + VALUE_HEADER <= end); i++) {
				int type = data_.getInt(pos), nameLength = u16(pos + 8), length = u16(pos + 10);
				if (type == 1)
					result.put(text(pos + VALUE_HEADER, nameLength).toLowerCase(Locale.ROOT), text(pos + VALUE_HEADER + nameLength, length));
				pos += VALUE_HEADER + nameLength + length;
			}
		} catch (IndexOutOfBoundsException | NegativeArraySizeException e) {
			// as far as it could be read
		}
		return result;
	}

	/** a text of a key, "" if it is not there */
	public String text(String path, String value) {
		return texts(path).getOrDefault(value.toLowerCase(Locale.ROOT), "").strip();
	}
}
