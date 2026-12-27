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
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;


/**
 * Alpha 59: play times that are not in the database yet. A game started by a shortcut or Steam without DBGL being open leaves the
 * database alone while it runs (only one program can have it open: DBGL could not be opened during the game, nor a second
 * game started). Its play time is noted in a file at the end and taken over by whichever DBGL gets to the database.
 */
public final class PendingPlayTime {

	private static final String NAME = "playtime-pending.txt";

	private PendingPlayTime() {
	}

	private static File file() {
		return new File(new File(FileLocationService.getInstance().getDataDir(), "db"), NAME);
	}

	/** a line of its own, written at once: several games may end together */
	public static void note(int profileId, long startedMillis, long seconds) throws IOException {
		File f = file();
		Files.createDirectories(f.getParentFile().toPath());
		Files.write(f.toPath(), (profileId + " " + startedMillis + " " + seconds + "\n").getBytes(StandardCharsets.US_ASCII), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
	}

	/**
	 * Held by a DBGL that waits for a game started from outside, as long as it runs (the system frees it, however it ends): the
	 * program must not be replaced by an update meanwhile.
	 */
	public static java.io.Closeable gameRuns() {
		try {
			Files.createDirectories(file().getParentFile().toPath());
			FileChannel channel = FileChannel.open(lockFile().toPath(), StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
			try {
				channel.tryLock(0, Long.MAX_VALUE, true); // shared: several games
			} catch (IOException | RuntimeException e) {
				// a drive without locks: as if there was none
			}
			return channel;
		} catch (IOException e) {
			return () -> {
				// the game goes on without it
			};
		}
	}

	/** whether such a DBGL is there */
	public static boolean isGameRunning() {
		if (!lockFile().isFile())
			return false;
		try (FileChannel channel = FileChannel.open(lockFile().toPath(), StandardOpenOption.READ, StandardOpenOption.WRITE); FileLock lock = channel.tryLock()) {
			return lock == null;
		} catch (OverlappingFileLockException e) {
			return true;
		} catch (IOException e) {
			return false;
		}
	}

	private static File lockFile() {
		return new File(file().getParentFile(), "game-running.lock");
	}

	public static boolean isAny() {
		return file().isFile() || new File(file().getPath() + ".work").isFile();
	}

	/**
	 * All that is noted into the database, in one go or not at all.
	 *
	 * @return the ids of the profiles played
	 */
	public static synchronized Set<Integer> takeOver() throws IOException, SQLException {
		Set<Integer> played = new LinkedHashSet<>();
		new ProfileRepository().addPlayTimes(List.of()); // fails if another DBGL has the database: the file is left to that one
		File f = file(), work = new File(f.getPath() + ".work"); // (one left by a DBGL that ended before it was done)
		for (int round = 0; round < 2; round++) {
			if (!work.isFile()) {
				if (!f.isFile())
					break;
				Files.move(f.toPath(), work.toPath(), StandardCopyOption.ATOMIC_MOVE); // what is noted from now on is in a new file
			}
			List<ProfileRepository.Session> sessions = new ArrayList<>();
			for (String line: Files.readAllLines(work.toPath(), StandardCharsets.US_ASCII)) {
				String[] p = line.strip().split(" ");
				try {
					if (p.length == 3)
						sessions.add(new ProfileRepository.Session(Integer.parseInt(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2])));
				} catch (NumberFormatException e) {
					// a line cut off
				}
			}
			new ProfileRepository().addPlayTimes(sessions);
			Files.delete(work.toPath());
			sessions.forEach(s -> played.add(s.profileId()));
		}
		return played;
	}
}
