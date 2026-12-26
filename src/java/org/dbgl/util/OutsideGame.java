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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.FileLocation;
import org.dbgl.model.Link;
import org.dbgl.model.aggregate.Profile;
import org.dbgl.model.conf.mount.DirMount;
import org.dbgl.model.conf.mount.ImageMount;
import org.dbgl.model.conf.mount.Mount;
import org.dbgl.model.entity.GamePackEntry;
import org.dbgl.model.factory.MountFactory;
import org.dbgl.model.factory.ProfileFactory;
import org.dbgl.service.FileLocationService;
import org.dbgl.service.TextService;


/**
 * alpha 59: a game outside of the DOSroot in an exported package. A package holds paths relative to the DOSroot only, so the
 * game gets a folder there, and the profile in the package (a copy; the one here stays as it is) the paths to it.
 *
 * @param path where the game folder is in the DOSroot of the package, e.g. "GAME" or, if a folder above it is mounted, "DOS/GAME"
 * @param profile the profile as it goes into the package
 * @param missing what the profile mounts that is not in the game folder, and hence not in the package
 */
public record OutsideGame(File path, Profile profile, List<File> missing) {

	/** gives each game outside of the DOSroot its place in the package; again after a change of the game folders */
	public static void place(List<GamePackEntry> entries) throws IOException {
		Set<String> used = new HashSet<>();
		for (GamePackEntry e: entries)
			if (!e.getGameDir().isAbsolute())
				used.add(e.getGameDir().toPath().getName(0).toString().toLowerCase(Locale.ROOT));
		Map<File, String> names = new HashMap<>(); // a folder mounted by several games is the same one in the package, too
		for (GamePackEntry e: entries)
			e.setOutside(e.getGameDir().isAbsolute() ? of(e.getProfile(), e.getCanonicalGameDir(), names, used): null);
	}

	/** @return null if the game could not be started from the package (no folder with it is mounted) */
	private static OutsideGame of(Profile original, File game, Map<File, String> names, Set<String> used) throws IOException {
		// the topmost mounted folder with the game: the paths in DOS stay the same then
		File root = topmost(original.getConfiguration().getAutoexec().getMountingpoints(), game);
		Mount ofVersion = null;
		if (root == null && original.getConfiguration().getAutoexec().isDos()) {
			// mounted by the configuration of the DOSBox version: elsewhere that version is another one, so the profile gets the drive
			List<Mount> mounts = original.getDosboxVersion().getConfiguration().getAutoexec().getMountingpoints();
			root = topmost(mounts, game);
			for (Mount m: mounts)
				if ((root != null) && (m instanceof DirMount dm) && FilesUtils.samePath(root, dm.getCanonicalPath()))
					ofVersion = m;
			if (ofVersion == null)
				return null;
		}
		if (root == null)
			root = game; // a disk image that is booted needs no folder

		Profile copy = ProfileFactory.createCopy(original);
		copy.setConfigurationFileLocation(original.getConfiguration().getFile().getPath());
		copy.loadConfigurationData(TextService.getInstance(), original.getConfigurationString(), original.getConfigurationCanonicalFile());
		UnknownAutoexecLines.keepOnRead(copy.getConfiguration().getAutoexec());
		copy.getConfiguration().getAutoexec().setGameMain(original.getConfiguration().getAutoexec().getGameMain());

		String name = names.get(root);
		if (name == null) {
			String base = root.getName().isEmpty() ? "GAMES": root.getName(); // a whole drive has no name
			name = base;
			for (int i = 2; !used.add(name.toLowerCase(Locale.ROOT)); i++)
				name = base + "_" + i;
			names.put(root, name);
		}

		List<Mount> mounts = new ArrayList<>(copy.getConfiguration().getAutoexec().getMountingpoints());
		if (ofVersion != null) {
			try {
				mounts.add(0, MountFactory.create("mount -u " + ofVersion.getDrive()));
				mounts.add(1, MountFactory.create("mount " + ofVersion.getDrive() + " \"" + root.getPath() + "\""));
			} catch (org.dbgl.exception.InvalidMountstringException e) {
				return null;
			}
			copy.getConfiguration().getAutoexec().setMountingpoints(mounts);
		}
		// only what is in the package gets a path in it: an image elsewhere is still found if the package is imported here again
		List<File> missing = new ArrayList<>();
		Map<Mount, String[]> stay = new HashMap<>();
		for (Mount m: mounts) {
			if (m instanceof ImageMount im) {
				List<File> outside = java.util.Arrays.stream(im.getCanonicalImgPaths()).filter(f -> !FilesUtils.areRelated(game, f)).toList();
				if (!outside.isEmpty()) {
					missing.addAll(outside);
					stay.put(m, im.getImgPathStrings().clone());
				}
			} else if (m instanceof DirMount dm) {
				File dir = dm.getCanonicalPath();
				if (!FilesUtils.samePath(dir, game) && !FilesUtils.areRelated(dir, game) && !FilesUtils.areRelated(game, dir)) {
					missing.add(dir);
					stay.put(m, new String[] {dm.getPathString()});
				}
			}
		}
		Link[] links = original.getLinks().clone();
		copy.setLinks(java.util.Arrays.stream(links).map(l -> new Link("", "")).toArray(Link[]::new)); // moved below: migrate makes them absolute
		FileLocation to = new FileLocation(name, FileLocationService.getInstance().dosrootRelative());
		for (String spelling: PortableExport.spellings(original, root))
			copy.migrate(new FileLocation(spelling, FileLocationService.standard()), to);
		for (Map.Entry<Mount, String[]> s: stay.entrySet())
			if (s.getKey() instanceof ImageMount im)
				im.setImgPaths(s.getValue());
			else if (s.getKey() instanceof DirMount dm)
				dm.setPath(s.getValue()[0]);
		if (new File(copy.getConfiguration().getAutoexec().getGameMain()).isAbsolute())
			return null;
		for (int i = 0; i < links.length; i++) {
			String target = links[i].getDestination();
			if (StringUtils.isNotBlank(target) && !target.contains("://")) {
				File file = new FileLocation(target, FileLocationService.getInstance().dataRelative()).getCanonicalFile();
				if (FilesUtils.samePath(game, file) || FilesUtils.areRelated(game, file))
					links[i] = new Link(links[i].getTitle(), FileLocationService.DOSROOT_DIR_STRING + File.separator + inPackage(name, root, file).getPath());
			}
		}
		copy.setLinks(links);
		return new OutsideGame(inPackage(name, root, game), copy, missing);
	}

	private static File inPackage(String name, File root, File file) {
		return FilesUtils.samePath(root, file) ? new File(name): new File(name, FilesUtils.makeRelativeTo(root, file).getPath());
	}

	private static File topmost(List<Mount> mounts, File game) {
		File result = null;
		for (Mount m: mounts)
			if ((m instanceof DirMount dm) && !(m instanceof org.dbgl.model.conf.mount.PhysFsMount)) {
				File dir = dm.getCanonicalPath();
				if ((FilesUtils.samePath(dir, game) || FilesUtils.areRelated(dir, game)) && ((result == null) || FilesUtils.areRelated(dir, result)))
					result = dir;
			}
		return result;
	}
}
