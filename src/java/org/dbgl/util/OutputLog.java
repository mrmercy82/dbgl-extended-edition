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
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import org.dbgl.constants.Constants;


/**
 * alpha 54: what DBGL writes to its console (messages, errors with their details) also goes into logs/dbgl-output.txt, the
 * one of the run before into dbgl-output-previous.txt. On macOS and Windows DBGL is not started from a console, so this was
 * lost; now a tester sends the file (File > Manage log files) instead of starting DBGL from a terminal. At most MAX bytes a run.
 */
public final class OutputLog {

	public static final String NAME = "dbgl-output.txt", PREVIOUS = "dbgl-output-previous.txt";
	public static final long MAX = 5L * 1024 * 1024;

	private static File current_;
	private static OutputStream file_;
	private static PrintStream out_, err_;

	private OutputLog() {
	}

	/** the file written now (it is not deleted in Manage log files: Windows keeps it locked, elsewhere the output would be lost) */
	public static synchronized boolean isCurrent(File f) {
		return (current_ != null) && (f != null) && current_.getAbsoluteFile().equals(f.getAbsoluteFile());
	}

	/**
	 * the console alone again and the file closed: before DBGL starts itself anew (another theme or language, an update), whose
	 * start moves this file to dbgl-output-previous.txt (on Windows impossible while it is open)
	 */
	public static synchronized void stop() {
		if (file_ == null)
			return;
		System.out.flush();
		System.err.flush();
		System.setOut(out_);
		System.setErr(err_);
		try {
			file_.close();
		} catch (IOException e) {
			// gone anyway
		}
		file_ = null;
		current_ = null;
	}

	/** alpha 55: the output of "dbgl --run <id>" without a DBGL running (a shortcut, Steam): there is no console to read it from */
	public static final String RUN_NAME = "dbgl-run-output.txt";

	/** from now on into the file too; does nothing when the folder logs cannot be written (DBGL runs as before) */
	public static synchronized void start() {
		start(NAME);
	}

	/** @param name NAME (the one of the run before is kept as PREVIOUS), or another file that is written anew */
	public static synchronized void start(String name) {
		if (file_ != null)
			return;
		try {
			File logs = DosboxLog.logsDir();
			if (!logs.isDirectory() && !logs.mkdirs())
				return;
			File file = new File(logs, name);
			if (file.isFile() && NAME.equals(name))
				Files.move(file.toPath(), new File(logs, PREVIOUS).toPath(), StandardCopyOption.REPLACE_EXISTING);
			OutputStream out = new FileOutputStream(file);
			Limited limited = new Limited(out);
			file_ = out;
			current_ = file;
			out_ = System.out;
			err_ = System.err;
			System.setOut(new PrintStream(new Tee(System.out, limited), true, System.out.charset()));
			System.setErr(new PrintStream(new Tee(System.err, limited), true, System.err.charset()));
			System.out.println("DBGL " + Constants.PROGRAM_VERSION + ", started " + java.time.LocalDateTime.now().withNano(0) + ", output also in " + file);
		} catch (IOException | RuntimeException e) {
			System.err.println("No output log: " + e);
		}
	}

	/** the bytes to the console as before and to the file */
	public static final class Tee extends OutputStream {
		private final OutputStream console_, file_;

		public Tee(OutputStream console, OutputStream file) {
			console_ = console;
			file_ = file;
		}

		@Override
		public void write(int b) throws IOException {
			console_.write(b);
			file_.write(b);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException {
			console_.write(b, off, len);
			file_.write(b, off, len);
		}

		@Override
		public void flush() throws IOException {
			console_.flush();
			file_.flush();
		}
	}

	/** a file that takes at most MAX bytes; what comes after is left out (with a line saying so); never fails the console */
	public static final class Limited extends OutputStream {
		private final OutputStream out_;
		private long written_;
		private boolean broken_;

		public Limited(OutputStream out) {
			out_ = out;
		}

		@Override
		public synchronized void write(int b) {
			write(new byte[] {(byte)b}, 0, 1);
		}

		@Override
		public synchronized void write(byte[] b, int off, int len) {
			if (broken_ || written_ >= MAX)
				return;
			try {
				int n = (int)Math.min(len, MAX - written_);
				out_.write(b, off, n);
				written_ += n;
				if (written_ >= MAX)
					out_.write("\n[DBGL: the output log is full, the rest of this run is only on the console]\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
			} catch (IOException e) {
				broken_ = true;
			}
		}

		@Override
		public synchronized void flush() {
			try {
				if (!broken_)
					out_.flush();
			} catch (IOException e) {
				broken_ = true;
			}
		}
	}
}
