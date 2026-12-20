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
package org.dbgl.util.fat;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * alpha 58: a VHD hard disk image, read only. A fixed one is the plain disk with a footer of 512 bytes after it. A dynamic
 * one and one that holds the differences to another image (as VHDMAKE of DOSBox-X creates for a game on a Windows 95/98)
 * keep their sectors in blocks: a table tells where each block is in the file, a bitmap before each block which of its
 * sectors are in this file; the others come from the image it is built on (or are empty in a dynamic one).
 *
 * The layout was checked against the head of a file DOSBox-X 2026.12.01 created (2026-12-20): the footer once more at the
 * start, the header "cxsparse" at 512, the table at 1536 with 1000 entries for a disk of 2 GB, blocks of 2 MB, the image
 * it is built on named twice - by its full path ("W2ku") and from the folder of the file (".\base.vhd", "W2ru").
 */
public final class VhdDisk implements BlockDevice {

	private static final int SECTOR = 512, MAX_DEPTH = 8, FREE = 0xFFFFFFFF;

	private final RandomAccessFile raf_;
	private final long size_;
	private final int[] table_;
	private final int sectorsPerBlock_, bitmapBytes_;
	private final BlockDevice parent_; // null: none (the sectors not in this file are empty)
	private final Map<Integer, byte[]> bitmaps_ = new HashMap<>();
	private boolean closed_;

	/** the type of a VHD by its footer (2 fixed, 3 dynamic, 4 differences), 0 if the file is none */
	public static int type(File file) {
		try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
			if (in.length() < 2 * SECTOR)
				return 0;
			byte[] footer = new byte[SECTOR];
			in.seek(in.length() - SECTOR);
			in.readFully(footer);
			return "conectix".equals(new String(footer, 0, 8, StandardCharsets.US_ASCII)) ? ByteBuffer.wrap(footer).getInt(60): 0;
		} catch (IOException e) {
			return 0;
		}
	}

	/** the disk of an image file: a VHD of any of the three kinds, else the file as it is */
	public static BlockDevice open(File file) throws IOException {
		return open(file, 0);
	}

	private static BlockDevice open(File file, int depth) throws IOException {
		int type = type(file);
		if ((type != 3) && (type != 4))
			return new FileDisk(file);
		if (depth > MAX_DEPTH)
			throw new IOException("too many images built on one another: " + file);
		return new VhdDisk(file, type, depth);
	}

	private VhdDisk(File file, int type, int depth) throws IOException {
		raf_ = new RandomAccessFile(file, "r");
		BlockDevice parent = null;
		try {
			byte[] footer = new byte[SECTOR];
			raf_.seek(raf_.length() - SECTOR);
			raf_.readFully(footer);
			ByteBuffer f = ByteBuffer.wrap(footer);
			size_ = f.getLong(48);
			long headerAt = f.getLong(16);
			byte[] header = new byte[1024];
			raf_.seek(headerAt);
			raf_.readFully(header);
			ByteBuffer h = ByteBuffer.wrap(header);
			if (!"cxsparse".equals(new String(header, 0, 8, StandardCharsets.US_ASCII)))
				throw new IOException("no header of a dynamic VHD: " + file);
			long tableAt = h.getLong(16);
			int entries = h.getInt(28), blockSize = h.getInt(32);
			if ((entries < 0) || (entries > (1 << 22)) || (blockSize < SECTOR) || ((blockSize % SECTOR) != 0) || (size_ < 0) || (size_ > (long)entries * blockSize))
				throw new IOException("not a VHD DBGL can read: " + file);
			sectorsPerBlock_ = blockSize / SECTOR;
			bitmapBytes_ = (((sectorsPerBlock_ + 7) / 8 + SECTOR - 1) / SECTOR) * SECTOR;
			byte[] table = new byte[entries * 4];
			raf_.seek(tableAt);
			raf_.readFully(table);
			table_ = new int[entries];
			ByteBuffer.wrap(table).asIntBuffer().get(table_);
			if (type == 4) {
				File found = null;
				for (File candidate: parents(file, h))
					if (candidate.isFile() && !candidate.getCanonicalFile().equals(file.getCanonicalFile())) {
						found = candidate;
						break;
					}
				if (found == null)
					throw new IOException("the image this one is built on was not found: " + file);
				parent = open(found, depth + 1);
				if (parent.getSize() < size_)
					throw new IOException("the image this one is built on is smaller: " + file);
			}
			parent_ = parent;
		} catch (IOException | RuntimeException e) {
			raf_.close();
			if (parent != null)
				parent.close();
			throw e instanceof IOException io ? io: new IOException(e);
		}
	}

	/**
	 * Where the image this one is built on may be: as named from the folder of the file, then by the name of its full path
	 * in that folder (so that a folder that was moved as a whole is still read), then at its full path.
	 */
	private List<File> parents(File file, ByteBuffer header) throws IOException {
		File dir = file.getAbsoluteFile().getParentFile();
		String relative = null, absolute = null;
		for (int i = 0; i < 8; i++) {
			int at = 576 + i * 24;
			String code = new String(header.array(), at, 4, StandardCharsets.US_ASCII);
			int length = header.getInt(at + 8);
			long dataAt = header.getLong(at + 16);
			if ((length <= 0) || (length > 4096) || (dataAt <= 0) || !(code.equals("W2ru") || code.equals("W2ku")))
				continue;
			byte[] name = new byte[length];
			raf_.seek(dataAt);
			raf_.readFully(name);
			String path = new String(name, StandardCharsets.UTF_16LE).replace("\0", "");
			if (code.equals("W2ru"))
				relative = path;
			else
				absolute = path;
		}
		List<File> result = new ArrayList<>();
		if (relative != null) {
			String r = relative.replace('\\', '/');
			while (r.startsWith("./"))
				r = r.substring(2);
			result.add(new File(dir, r.replace('/', File.separatorChar)));
		}
		if (absolute != null) {
			String a = absolute.replace('\\', '/');
			result.add(new File(dir, a.substring(a.lastIndexOf('/') + 1)));
			result.add(new File(absolute));
		}
		return result;
	}

	@Override
	public long getSize() {
		return size_;
	}

	@Override
	public int getSectorSize() {
		return SECTOR;
	}

	@Override
	public void read(long devOffset, ByteBuffer dest) throws IOException {
		if (closed_)
			throw new IllegalStateException("device already closed");
		if ((devOffset < 0) || ((devOffset + dest.remaining()) > size_))
			throw new IOException("reading past end of device");
		while (dest.hasRemaining()) {
			long sector = devOffset / SECTOR;
			int inSector = (int)(devOffset % SECTOR), chunk = Math.min(dest.remaining(), SECTOR - inSector);
			int block = (int)(sector / sectorsPerBlock_), index = (int)(sector % sectorsPerBlock_);
			int at = table_[block];
			if ((at != FREE) && ((bitmap(block, at)[index / 8] & (0x80 >> (index % 8))) != 0)) {
				byte[] data = new byte[chunk];
				raf_.seek(((at & 0xFFFFFFFFL) * SECTOR) + bitmapBytes_ + ((long)index * SECTOR) + inSector);
				raf_.readFully(data);
				dest.put(data);
			} else if (parent_ != null) {
				ByteBuffer part = dest.slice();
				part.limit(chunk);
				parent_.read(devOffset, part);
				dest.position(dest.position() + chunk);
			} else
				dest.put(new byte[chunk]);
			devOffset += chunk;
		}
	}

	private byte[] bitmap(int block, int at) throws IOException {
		byte[] bitmap = bitmaps_.get(block);
		if (bitmap == null) {
			bitmap = new byte[bitmapBytes_];
			raf_.seek((at & 0xFFFFFFFFL) * SECTOR);
			raf_.readFully(bitmap);
			bitmaps_.put(block, bitmap);
		}
		return bitmap;
	}

	@Override
	public void close() throws IOException {
		if (closed_)
			return;
		closed_ = true;
		try {
			raf_.close();
		} finally {
			if (parent_ != null)
				parent_.close();
		}
	}

	@Override
	public boolean isClosed() {
		return closed_;
	}
}
