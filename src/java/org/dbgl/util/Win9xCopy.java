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
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.repository.ProfileRepository;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.TextService;


/**
 * Alpha 61: a second Windows 95/98 from one that is there, in a folder of its own with a profile of its own. A Windows games are
 * built on must not change any more; in its copy, which has no games yet and is not write-protected, drivers and the like can be
 * added for the games to come. The games there stay with the old one: their files name it from their own folder (".\\base.vhd").
 */
public final class Win9xCopy {

	private static final Pattern FOLDER = Pattern.compile("(?i)(WIN95|WIN98SE|WIN98|WIN9X)\\d*");
	private static final Pattern NUMBERED = Pattern.compile("(.*\\S) \\((\\d{1,3})\\)");

	private Win9xCopy() {
	}

	/** a folder that is not there yet, beside the one of the Windows: WIN98SE2, WIN98SE3... */
	public static File freeFolder(File base) {
		return freeFolder(base, base.getAbsoluteFile().getParentFile().getParentFile());
	}

	/** the same in another folder (on another drive, say) */
	public static File freeFolder(File base, File parent) {
		File folder = base.getAbsoluteFile().getParentFile();
		Matcher m = FOLDER.matcher(folder.getName());
		String name = m.matches() ? m.group(1): folder.getName();
		File f;
		int i = 2;
		do
			f = new File(parent, name + i++);
		while (f.exists());
		return f;
	}

	/** "Windows 98 SE (2)": a title no profile has yet */
	public static String freeTitle(String title, Collection<String> taken) {
		Matcher m = NUMBERED.matcher(title);
		String plain = m.matches() ? m.group(1): title;
		for (int i = 2;; i++) {
			String t = plain + " (" + i + ")";
			if (taken.stream().noneMatch(t::equalsIgnoreCase))
				return t;
		}
	}

	/**
	 * The hard disk file of a Windows and what was noted of it, into a new folder; without its checksum (the copy is not
	 * write-protected) and its exchange drive. Stopped or failed, nothing of it stays.
	 *
	 * @param megabytes counts up as the file is copied
	 * @return the hard disk file of the copy
	 */
	public static File copy(File base, File folder, AtomicInteger megabytes, BooleanSupplier cancelled) throws IOException {
		if (folder.exists())
			throw new IOException(folder.getPath());
		Files.createDirectories(folder.toPath());
		File target = new File(folder, Win9xSetup.BASE), part = new File(folder, Win9xSetup.BASE + ".part"), info = new File(base.getParentFile(), Win9xSetup.INFO);
		boolean done = false;
		try {
			// (read and written anew, not as a copy of the file: that would be write-protected as the original is)
			try (FileChannel in = FileChannel.open(base.toPath(), StandardOpenOption.READ);
					FileChannel out = FileChannel.open(part.toPath(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
				long size = in.size();
				for (long at = 0; at < size;) {
					if (cancelled.getAsBoolean())
						throw new IOException("cancelled");
					long n = in.transferTo(at, Math.min(8L << 20, size - at), out);
					if (n <= 0)
						throw new IOException(base.getPath());
					at += n;
					megabytes.set((int)(at >> 20));
				}
				out.force(true);
			}
			if (part.length() != base.length())
				throw new IOException(part.getPath());
			if (info.isFile())
				Files.copy(info.toPath(), new File(folder, Win9xSetup.INFO).toPath(), StandardCopyOption.REPLACE_EXISTING);
			Files.move(part.toPath(), target.toPath());
			done = true;
			return target;
		} finally {
			if (!done)
				delete(folder);
		}
	}

	/** the folder of a copy that came to nothing: only the files a copy has */
	public static void delete(File folder) {
		for (String name: new String[] {Win9xSetup.BASE + ".part", Win9xSetup.BASE, Win9xSetup.INFO})
			new File(folder, name).delete();
		folder.delete();
	}

	/**
	 * The profile of the copy: as "Duplicate" makes it, with the hard disk file of the copy and a title of its own.
	 *
	 * @param profile the one of the Windows copied, with its configuration read
	 */
	public static Profile profile(Profile profile, File base, File copy, String title) throws IOException, SQLException {
		ProfileRepository repository = new ProfileRepository();
		Profile result = repository.duplicate(profile);
		try {
			String updated = PathRelocation.replaceInConfiguration(result.getConfigurationString(), Map.of(base.getPath(), copy.getPath()), FileLocationService.getInstance().getDosroot());
			result.replaceConfigurationData(TextService.getInstance(), updated, result.getConfigurationCanonicalFile());
			result.setTitle(title);
			repository.update(result);
			result.resetAndLoadConfiguration(); // as it stands in its file now
			File starts = Win9xSetup.baseOf(result);
			if ((starts == null) || !starts.getCanonicalFile().equals(copy.getCanonicalFile()))
				throw new IOException(TextService.getInstance().get("general.error.openfile", new Object[] {copy.getPath()}));
			Win9xSetup.note(copy); // in another folder than those DBGL looks into: so that games can be added to it
			return result;
		} catch (IOException | SQLException | RuntimeException e) {
			try {
				repository.remove(result, true, false, false);
			} catch (SQLException | RuntimeException ex) {
				// told is the first one
			}
			throw e;
		}
	}
}
