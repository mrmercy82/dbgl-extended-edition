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
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.service.FileLocationService;


/**
 * Alpha 55: the save states DOSBox-X keeps for a game in "savestates" in its folder of screenshots (see
 * ExecuteUtils.savestatesDir). When a profile was deleted with its screenshots, the folder of the screenshots stayed with all
 * of them, as it is only removed when there is no folder in it; now the save states are a choice of their own in the dialog,
 * and not deleted they are kept in the folder savestates\deleted of DBGL, as the backups of saved games are in
 * savegames\deleted.
 */
public final class Savestates {

	/** the folder of DBGL for save states, so far only for those of deleted profiles */
	public static final String DIR = "savestates";
	/** in it: the save states of deleted profiles (not a number: no profile takes them over) */
	public static final String DELETED = "deleted";

	private Savestates() {
	}

	public static File deletedRoot() {
		return new File(new File(FileLocationService.getInstance().getDataDir(), DIR), DELETED);
	}

	/** the files of the save states of this profile, in all folders below its own; none if there is no such folder */
	public static List<File> files(Profile p) {
		List<File> result = new ArrayList<>();
		collect(ExecuteUtils.savestatesDir(p), result);
		return result;
	}

	public static long size(Profile p) {
		return files(p).stream().mapToLong(File::length).sum();
	}

	private static void collect(File dir, List<File> result) {
		File[] all = dir.listFiles();
		if (all == null)
			return;
		java.util.Arrays.sort(all);
		for (File f: all) {
			if (java.nio.file.Files.isSymbolicLink(f.toPath()))
				continue; // not followed: only what is really in the folder
			if (f.isDirectory())
				collect(f, result);
			else if (f.isFile())
				result.add(f);
		}
	}

	/**
	 * The profile is deleted with its screenshots, its save states are not: copied into savestates\deleted\<number title>
	 * (the folders below kept), each copy checked (SHA-256). Its own folder is left; the caller removes it then. A copy that
	 * failed or differs: what was copied is removed again.
	 *
	 * @return the folder they are in now, null if there were none
	 * @throws IOException a copy failed or differs: nothing is removed then
	 */
	public static File keepOfDeleted(Profile p) throws IOException {
		File source = ExecuteUtils.savestatesDir(p);
		List<File> files = files(p);
		if (files.isEmpty())
			return null;
		File root = deletedRoot();
		String base = p.getId() + " " + SecondBackupPlace.safe(p.getTitle());
		File target = new File(root, base);
		for (int i = 2; target.exists(); i++)
			target = new File(root, base + " (" + i + ")");
		Files.createDirectories(target.toPath());
		try {
			for (File f: files) {
				File dest = new File(target, source.toPath().relativize(f.toPath()).toString());
				File part = new File(dest.getPath() + ".part");
				Files.createDirectories(dest.getParentFile().toPath());
				Files.copy(f.toPath(), part.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.COPY_ATTRIBUTES);
				if (!SavegameBackup.sameContent(f, part))
					throw new IOException("copy differs: " + dest);
				Files.move(part.toPath(), dest.toPath());
				dest.setLastModified(f.lastModified());
			}
		} catch (IOException | RuntimeException e) {
			org.apache.commons.io.FileUtils.deleteQuietly(target);
			throw e;
		}
		return target;
	}
}
