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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.util.fat.BlockDevice;
import org.dbgl.util.fat.FatFileSystem;
import org.dbgl.util.fat.FatLfnDirectory;
import org.dbgl.util.fat.FatLfnDirectoryEntry;
import org.dbgl.util.fat.VhdDisk;


/**
 * alpha 59: what a Windows 95/98 in a hard disk file has: its version, the drivers for graphics, 3D and sound, DirectX, the
 * Scripting Host, the room left - from its registry (SYSTEM.DAT) and its files, nothing is written. As Windows left it when it
 * was shut down last. The name of the owner and the product key are in that registry too: they are not read.
 */
public final class Win9xEquipment {

	/** what is told, in this order; the names of the constants are those of the texts */
	public enum What {
		VERSION, EXPLORER, GRAPHICS, RESOLUTION, VOODOO, GLIDE, OPENGL, DIRECTX, SOUND, SCRIPTINGHOST, SETUPFILES, DBGLSET, DOSMOUSE, DOSCD, FREE
	}

	/** the notes, the names in small letters are the ends of their texts */
	public enum Hint {
		GRAPHICS, VOODOO, DIRECTX, SOUND, SCRIPTINGHOST, DBGLSET, FREE
	}

	/** "" for what is not there; "yes" for what is there and has no more to tell */
	public record Report(Map<What, String> values, List<Hint> hints) {
	}

	public static final String YES = "yes";
	private static final String CLASS = "System\\CurrentControlSet\\Services\\Class\\", CURRENT = "Software\\Microsoft\\Windows\\CurrentVersion";
	private static final int MAX_REGISTRY = 48 << 20;
	private static final long LITTLE_ROOM = 200L << 20;

	/** the versions of DirectX as the registry has them */
	private static final String[][] DIRECTX = {{"4.02", "1.0"}, {"4.03", "2.0"}, {"4.04.00.0070", "3.0a"}, {"4.04", "3.0"}, {"4.05.01", "5.2"}, {"4.05", "5.0"}, {"4.06.03", "6.1a"},
		{"4.06.02", "6.1"}, {"4.06", "6.0"}, {"4.07.01", "7.1"}, {"4.07.00.0716", "7.0a"}, {"4.07", "7.0"}, {"4.08.02", "8.2"}, {"4.08.01", "8.1"}, {"4.08", "8.0"},
		{"4.09.00.0900", "9.0"}, {"4.09.00.0901", "9.0a"}, {"4.09.00.0902", "9.0b"}, {"4.09", "9.0c"}};

	private Win9xEquipment() {
	}

	/** "4.09.00.0904": "9.0c"; what is not known as it is, "" for nothing */
	public static String directX(String version) {
		String v = StringUtils.defaultString(version).strip();
		if (v.startsWith("4.9."))
			v = "4.09." + v.substring(4);
		for (String[] d: DIRECTX)
			if (v.startsWith(d[0]))
				return d[1];
		return v;
	}

	/**
	 * @param voodoo whether the profile has the 3dfx Voodoo card of DOSBox-X
	 * @return null if there is no Windows 95/98 in that file or it cannot be read
	 */
	public static Report read(File image, String language, boolean voodoo) {
		try {
			BlockDevice disk = VhdDisk.open(image);
			try {
				FatFileSystem fs = new FatFileSystem(disk);
				FatLfnDirectory root = fs.getRoot();
				FatLfnDirectoryEntry win = Win9x.find(root, Win9x.windowsDir(root));
				if ((win == null) || !win.isDirectory())
					return null;
				FatLfnDirectory windows = win.getDirectory();
				FatLfnDirectoryEntry system = Win9x.find(windows, "SYSTEM"), dat = Win9x.find(windows, "SYSTEM.DAT");
				if ((system == null) || !system.isDirectory() || (dat == null) || !dat.isFile() || (dat.getLength() > MAX_REGISTRY))
					return null;
				Win9xRegistry registry = new Win9xRegistry(dat.read(MAX_REGISTRY), Win9xStart.charset(language));
				return of(registry, windows, system.getDirectory(), root, fs.getFreeSpace(), fs.getTotalSpace(), voodoo);
			} finally {
				disk.close();
			}
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	private static boolean has(FatLfnDirectory dir, String name) {
		FatLfnDirectoryEntry e = dir == null ? null: Win9x.find(dir, name);
		return (e != null) && e.isFile();
	}

	private static Report of(Win9xRegistry r, FatLfnDirectory windows, FatLfnDirectory system, FatLfnDirectory root, long free, long total, boolean voodoo) throws IOException {
		Map<What, String> v = ofRegistry(r);
		v.put(What.GLIDE, String.join(", ", java.util.stream.Stream.of(has(system, "GLIDE2X.DLL") ? "2.x": "", has(system, "GLIDE3X.DLL") ? "3.x": "").filter(s -> !s.isEmpty()).toList()));
		v.put(What.OPENGL, has(system, "OPENGL32.DLL") ? YES: "");
		v.put(What.SCRIPTINGHOST, has(windows, "WSCRIPT.EXE") ? YES: "");
		String files = "";
		for (String folder: List.of("WIN98", "WIN95")) {
			FatLfnDirectoryEntry e = Win9x.find(root, folder);
			if ((e != null) && e.isDirectory() && has(e.getDirectory(), "PRECOPY1.CAB"))
				files = "C:\\" + folder;
		}
		v.put(What.SETUPFILES, files);
		v.put(What.DOSMOUSE, has(windows, Win9xStart.MOUSE) ? YES: "");
		// (only a game with a CD and a program for DOS gets it, and the letter comes from the MSCDEX of Windows)
		FatLfnDirectoryEntry command = Win9x.find(windows, "COMMAND");
		v.put(What.DOSCD, has(windows, Win9xStart.CD_DRIVER) && has(windows, Win9xStart.CD_LOADER) && (command != null) && command.isDirectory() && has(command.getDirectory(), "MSCDEX.EXE") ? YES: "");
		v.put(What.DBGLSET, has(windows, Win9xStart.STUB) || has(windows, Win9xStart.STUB_BAT) ? YES: "");
		v.put(What.FREE, free + "/" + total);

		List<Hint> hints = new ArrayList<>();
		String graphics = v.get(What.GRAPHICS), mode = v.get(What.RESOLUTION);
		if (graphics.isEmpty() || standardVga(r) || mode.endsWith(", 4") || mode.endsWith(", 1"))
			hints.add(Hint.GRAPHICS);
		if (voodoo && v.get(What.VOODOO).isEmpty() && v.get(What.GLIDE).isEmpty())
			hints.add(Hint.VOODOO);
		String directx = v.get(What.DIRECTX);
		if (directx.isEmpty() || (directx.charAt(0) < '7'))
			hints.add(Hint.DIRECTX);
		if (v.get(What.SOUND).isEmpty())
			hints.add(Hint.SOUND);
		if (v.get(What.SCRIPTINGHOST).isEmpty())
			hints.add(Hint.SCRIPTINGHOST);
		if (v.get(What.DBGLSET).isEmpty())
			hints.add(Hint.DBGLSET);
		if (free < LITTLE_ROOM)
			hints.add(Hint.FREE);
		return new Report(v, hints);
	}

	/** what the registry tells; also for a registry alone */
	public static Map<What, String> ofRegistry(Win9xRegistry r) {
		Map<What, String> v = new LinkedHashMap<>();
		for (What w: What.values())
			v.put(w, "");
		v.put(What.VERSION, String.join(" ", java.util.stream.Stream.of(r.text(CURRENT, "Version"), r.text(CURRENT, "VersionNumber"), r.text(CURRENT, "SubVersionNumber")).filter(s -> !s.isBlank()).toList()));
		v.put(What.EXPLORER, r.text("Software\\Microsoft\\Internet Explorer", "Version"));
		List<String> graphics = new ArrayList<>(), sound = new ArrayList<>(), voodoo = new ArrayList<>();
		for (String c: List.of("Display", "MEDIA"))
			for (String key: r.keys(CLASS + c)) {
				Map<String, String> d = r.texts(CLASS + c + "\\" + key);
				String name = d.getOrDefault("driverdesc", "").strip(), id = d.getOrDefault("matchingdeviceid", "").toUpperCase(Locale.ROOT);
				// parts of Windows for its sound (SW\...), no cards
				if (name.isEmpty() || id.startsWith("SW\\"))
					continue;
				String more = String.join(", ", java.util.stream.Stream.of(d.getOrDefault("providername", ""), day(d.getOrDefault("driverdate", ""))).filter(s -> !s.isBlank()).toList());
				String text = more.isEmpty() ? name: name + " (" + more + ")";
				List<String> into = (name.toLowerCase(Locale.ROOT).matches(".*(3dfx|voodoo).*") || id.contains("VEN_121A")) ? voodoo: c.equals("Display") ? graphics: sound;
				if (!into.contains(text))
					into.add(text);
			}
		v.put(What.GRAPHICS, String.join("; ", graphics));
		v.put(What.SOUND, String.join("; ", sound));
		v.put(What.VOODOO, String.join("; ", voodoo));
		String size = r.text("Config\\0001\\Display\\Settings", "Resolution"), bits = r.text("Config\\0001\\Display\\Settings", "BitsPerPixel");
		v.put(What.RESOLUTION, size.isEmpty() ? "": size.replace(",", " x ") + (bits.isEmpty() ? "": ", " + bits));
		v.put(What.DIRECTX, directX(r.text("Software\\Microsoft\\DirectX", "Version")));
		return v;
	}

	/** the driver of Windows for any VGA card, 16 colors only */
	private static boolean standardVga(Win9xRegistry r) {
		List<String> cards = r.keys(CLASS + "Display");
		return !cards.isEmpty() && cards.stream().allMatch(k -> r.text(CLASS + "Display\\" + k + "\\DEFAULT", "drv").equalsIgnoreCase("vga.drv"));
	}

	/** " 4-23-1999", "10/21/2008": the day as everybody reads it, 1999-04-23 */
	static String day(String date) {
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\s*(\\d{1,2})[-/](\\d{1,2})[-/](\\d{4})\\s*").matcher(date);
		return m.matches() ? String.format(Locale.ROOT, "%s-%02d-%02d", m.group(3), Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))): date.strip();
	}
}
