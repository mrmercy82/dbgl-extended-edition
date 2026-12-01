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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.aggregate.DosboxVersion;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.conf.mount.DirMount;
import org.dbgl.model.conf.mount.Mount;
import org.dbgl.model.conf.mount.OverlayMount;
import org.dbgl.model.conf.mount.PhysFsMount;
import org.dbgl.model.factory.MountFactory;


/**
 * alpha 55 (W3-1): one Windows 3.x for many games. The folder with Windows is drive C: of each profile as it is, and on top of
 * it an overlay of the profile's own ("mount -t overlay C folder"): what Windows and the game write (WIN.INI, SYSTEM.INI,
 * files of the setup of the game) goes there, the shared Windows stays as it is. The game itself is drive D: (its folder),
 * unless it is in the folder of Windows. Only DOSBox Staging and DOSBox-X have overlays (DOSBox-X keeps them in folder\C_DRIVE).
 */
public final class Win3Shared {

	/** the folder the overlays of the profiles go into, in the DOSroot */
	public static final String OVERLAYS = "WIN3OVL";

	private Win3Shared() {
	}

	/** the file is the folder or within it */
	static boolean under(File dir, File f) {
		return FilesUtils.samePath(dir, f) || FilesUtils.areRelated(dir, f);
	}

	/** the folder with WIN.COM: the one chosen, or WINDOWS in it; null if there is none */
	public static File windowsDir(File chosen) {
		if ((chosen == null) || !chosen.isDirectory())
			return null;
		if (Win3x.file(chosen, "WIN.COM") != null)
			return chosen;
		File win = Win3x.folder(chosen, "WINDOWS");
		return (win != null) && (Win3x.file(win, "WIN.COM") != null) ? win: null;
	}

	/** true if the version has overlays: DOSBox Staging, DOSBox-X since 2020 (not 0.82) */
	public static boolean supportsOverlay(DosboxVersion version) {
		if (version == null)
			return false;
		String family = StringUtils.defaultString(version.getFamily()).toLowerCase(Locale.ROOT);
		if (family.contains("staging"))
			return true;
		return family.contains("dosbox-x") && !StringUtils.defaultString(version.getVersion()).startsWith("0.82");
	}

	/** a name for a folder from the title: letters, digits, - and _, at most 40 */
	static String safe(String title) {
		String s = StringUtils.defaultString(title).strip().replaceAll("[^A-Za-z0-9_-]+", "_").replaceAll("^_+|_+$", "");
		s = s.isEmpty() ? "GAME": s;
		return s.length() > 40 ? s.substring(0, 40): s;
	}

	/** the overlay folder for a new profile: in the folder WIN3OVL, by its title, a number added if that is there already */
	public static File newOverlayDir(File overlays, String title) {
		String base = safe(title);
		File dir = new File(overlays, base);
		for (int i = 2; dir.exists(); i++)
			dir = new File(overlays, base + "_" + i);
		return dir;
	}

	/**
	 * what the profile gets: C: the folder above Windows (the drive of it), the overlay on C:, the folder of the game as D:
	 * unless it is within C:
	 */
	public record Plan(File drive, File windows, File overlay, File gameDir) {
		/** the game within the drive of Windows: no drive D: */
		public boolean gameOnC() {
			return gameDir == null;
		}
	}

	/** @return the plan, or null if there is no Windows in the folder chosen or the program is not there */
	public static Plan plan(File chosenWindows, File program, File overlay) {
		File windows = windowsDir(chosenWindows);
		if ((windows == null) || (program == null) || !program.isFile())
			return null;
		File drive = windows.getAbsoluteFile().getParentFile();
		File gameDir = program.getAbsoluteFile().getParentFile();
		boolean onC = under(drive, gameDir);
		return new Plan(drive, windows, overlay, onC ? null: gameDir);
	}

	/** the mounts of the plan, in this order: C: the drive of Windows, the overlay on C:, D: the game */
	public static List<Mount> mounts(Plan plan) {
		List<Mount> result = new ArrayList<>();
		result.add(MountFactory.createDirMount("C", plan.drive().getPath(), null, null, null, null, null));
		result.add(MountFactory.createOverlayMount("C", plan.overlay().getPath(), "overlay", null, null, null, null));
		if (!plan.gameOnC())
			result.add(MountFactory.createDirMount("D", plan.gameDir().getPath(), null, null, null, null, null));
		return result;
	}

	/** the program as Windows starts it (after WIN): its DOS path on C: or D: */
	public static String dosPath(Plan plan, File program) {
		File base = plan.gameOnC() ? plan.drive(): plan.gameDir();
		File rel = base.getAbsoluteFile().toPath().relativize(program.getAbsoluteFile().toPath()).toFile();
		// names DOS does not have (long, with spaces) as DOSBox calls them (CONGOD~1.EXE): Windows 3.x knows no other
		String dos = String.join("\\", org.dbgl.model.conf.DosboxShortNames.toDosPath(base.getAbsoluteFile(), rel));
		return (plan.gameOnC() ? "C:\\": "D:\\") + dos.toUpperCase(Locale.ROOT);
	}

	/**
	 * the folders for changes DBGL made for the profile (overlays of it within the folder WIN3OVL of the DOSroot; another
	 * overlay is the user's own and not touched), to delete with the profile if wanted
	 */
	public static List<File> ownOverlays(Profile prof, File overlays) {
		List<File> result = new ArrayList<>();
		try {
			if (prof.getConfiguration().getAutoexec().getMountingpoints().isEmpty())
				prof.resetAndLoadConfiguration();
			for (Mount m: prof.getNettoMountingPoints())
				if ((m instanceof OverlayMount om) && !m.isUnmounted()) {
					File dir = om.getCanonicalPath();
					if (dir.isDirectory() && FilesUtils.areRelated(overlays, dir) && !result.contains(dir))
						result.add(dir);
				}
		} catch (java.io.IOException | RuntimeException e) {
			// not to be read: none
		}
		return result;
	}

	/** the folder WIN3OVL of the DOSroot */
	public static File overlaysDir() {
		return new File(org.dbgl.service.FileLocationService.getInstance().getDosroot(), OVERLAYS);
	}

	/** the overlay of a profile that uses a shared Windows: the drive of Windows and its overlay folder */
	public record Shared(File drive, File overlay) {
	}

	/** the overlay of the profile on the drive its Windows is on, null if it has none (Windows of its own) */
	public static Shared of(Profile prof) {
		try {
			Win3x.Started started = Win3x.of(prof);
			if (started == null)
				return null;
			File win = started.install().dir().getAbsoluteFile();
			List<Mount> mounts = prof.getNettoMountingPoints();
			for (Mount m: mounts) {
				if (!(m instanceof DirMount dm) || (m instanceof OverlayMount) || (m instanceof PhysFsMount) || m.isUnmounted())
					continue;
				File drive = dm.getCanonicalPath();
				if (!under(drive, win))
					continue;
				for (Mount o: mounts)
					if ((o instanceof OverlayMount om) && !o.isUnmounted() && (Character.toUpperCase(o.getDrive()) == Character.toUpperCase(m.getDrive())))
						return new Shared(drive, om.getCanonicalPath());
			}
		} catch (RuntimeException e) {
			// not to be read: as without
		}
		return null;
	}
}
