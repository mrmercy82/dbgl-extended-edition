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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.dbgl.model.conf.Configuration;


/**
 * alpha 55 (W3-3): the drivers of a Windows 3.x (display and sound) and the changes of SYSTEM.INI to fit them to DOSBox, as
 * the window "Drivers of Windows" shows and writes them. Here only worked out, not written:
 * <ul>
 * <li>sound: the values of the Sound Blaster driver there ([sndblst.drv] port, int, dmachannel, hdmachannel) to those of DOSBox
 * ([sblaster] sbbase, irq, dma, hdma), only where the driver and the value are there already - safe</li>
 * <li>experimental: the S3 display driver or the SB16 sound driver entered, when their files are in the folder SYSTEM. Windows
 * needs several lines for them that differ by the version of the driver; a wrong one and it does not start, so the file as it
 * was is kept next to it (SYSTEM.INI.dbgl-bak)</li>
 * </ul>
 */
public final class Win3Drivers {

	private Win3Drivers() {
	}

	/** a line of an INI file to set: in the section, the key with the value; add: one more line (device= in [386Enh]) */
	public record Change(String section, String key, String value, boolean add) {
		@Override
		public String toString() {
			return "[" + section + "] " + key + "=" + value;
		}
	}

	/** DOSBox to Windows: [sblaster] of DOSBox and [sndblst.drv] of SYSTEM.INI */
	static final String[][] SOUND = {{"sbbase", "port"}, {"irq", "int"}, {"dma", "dmachannel"}, {"hdma", "hdmachannel"}};

	/** the values of the Sound Blaster of DOSBox in the profile, by the keys of Win3x.sound (sbbase, irq, dma, hdma) */
	public static Map<String, String> dosboxSound(Configuration applies) {
		Map<String, String> result = new LinkedHashMap<>();
		String base = applies.hasValue("sblaster", "sbbase") ? "sbbase": "base"; // "base" in some versions
		String[][] from = {{"sbbase", base}, {"irq", "irq"}, {"dma", "dma"}, {"hdma", "hdma"}};
		for (String[] f: from) {
			String v = StringUtils.trimToEmpty(applies.getValue("sblaster", f[1]));
			if (!v.isEmpty())
				result.put(f[0], v.toLowerCase(Locale.ROOT));
		}
		return result;
	}

	/** the type of Sound Blaster of DOSBox (sb16, sbpro2, none, ...), lower case */
	public static String dosboxSbtype(Configuration applies) {
		return StringUtils.trimToEmpty(applies.getValue("sblaster", "sbtype")).toLowerCase(Locale.ROOT);
	}

	/** safe: the values of the Sound Blaster driver of Windows set to those of DOSBox, where both are there and differ */
	public static List<Change> soundToDosbox(Win3x.Install in, Map<String, String> dosbox) {
		List<Change> result = new ArrayList<>();
		Map<String, String> windows = Win3x.sound(in);
		for (String[] k: SOUND) {
			String w = windows.get(k[0]), d = dosbox.get(k[0]);
			if ((w != null) && (d != null) && !w.equalsIgnoreCase(d))
				result.add(new Change("sndblst.drv", k[1], d, false));
		}
		return result;
	}

	/** alpha 55: the values of the Sound Blaster of DOSBox as lines of [sndblst.drv], for a Sound Blaster driver just entered */
	public static List<Change> soundValues(Map<String, String> dosbox) {
		List<Change> result = new ArrayList<>();
		for (String[] k: SOUND)
			if (dosbox.containsKey(k[0]))
				result.add(new Change("sndblst.drv", k[1], dosbox.get(k[0]), false));
		return result;
	}

	/** the file in the folder SYSTEM of that Windows whose name fits (any case), or null */
	static File systemFile(Win3x.Install in, String regex) {
		for (File system: Win3x.folders(in, "SYSTEM")) { // alpha 55: the overlay of the profile first (a shared Windows)
			String[] names = system.list();
			if (names == null)
				continue;
			java.util.Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);
			for (String n: names)
				if (n.toLowerCase(Locale.ROOT).matches(regex) && new File(system, n).isFile())
					return new File(system, n);
		}
		return null;
	}

	/**
	 * experimental: the S3 display driver of the folder SYSTEM entered (display.drv, its grabber for programs of DOS and the
	 * driver for the 386 enhanced mode, where there); null if there is no S3 driver or Windows has one already
	 */
	public static List<Change> s3(Win3x.Install in) {
		if (Win3x.s3Display(in))
			return null;
		File drv = systemFile(in, "s3[a-z0-9_]*\\.drv");
		if (drv == null)
			return null;
		List<Change> result = new ArrayList<>();
		result.add(new Change("boot", "display.drv", drv.getName().toLowerCase(Locale.ROOT), false));
		File grabber = systemFile(in, "s3[a-z0-9_]*\\.3gr");
		if (grabber != null)
			result.add(new Change("boot", "386grabber", grabber.getName().toLowerCase(Locale.ROOT), false));
		File vdd = systemFile(in, "vdds3[a-z0-9_]*\\.386");
		if (vdd != null)
			result.add(new Change("386Enh", "display", vdd.getName().toLowerCase(Locale.ROOT), false));
		result.add(new Change("boot.description", "display.drv", "S3 (DBGL, " + drv.getName().toLowerCase(Locale.ROOT) + ")", false));
		return result;
	}

	/**
	 * experimental: the driver of the Sound Blaster 16 of the folder SYSTEM entered (wave, midi if there, its values from DOSBox
	 * and the driver for the 386 enhanced mode if there); null if it is not there, Windows has a Sound Blaster driver already,
	 * or DOSBox has no Sound Blaster 16
	 */
	public static List<Change> sb16(Win3x.Install in, String sbtype, Map<String, String> dosbox) {
		String wave = StringUtils.defaultString(in.system().get("drivers", "wave")).toLowerCase(Locale.ROOT);
		if (wave.contains("sndblst") || wave.startsWith("sb") || !"sb16".equals(sbtype))
			return null;
		File drv = systemFile(in, "sb16snd\\.drv");
		if (drv == null)
			return null;
		List<Change> result = new ArrayList<>();
		result.add(new Change("drivers", "wave", drv.getName().toLowerCase(Locale.ROOT), false));
		File fm = systemFile(in, "sb16fm\\.drv");
		if (fm != null)
			result.add(new Change("drivers", "midi", fm.getName().toLowerCase(Locale.ROOT), false));
		for (String[] k: SOUND)
			if (dosbox.containsKey(k[0]))
				result.add(new Change("sndblst.drv", k[1], dosbox.get(k[0]), false));
		File vxd = systemFile(in, "vsbpd\\.386");
		if (vxd != null)
			result.add(new Change("386Enh", "device", vxd.getName().toLowerCase(Locale.ROOT), true));
		return result;
	}

	/**
	 * the text of an INI file with the changes, else as it was (line ends, order, comments): a key set where it is in its
	 * section (the first, any case), else added at the end of the section; a section not there added at the end; "add" adds
	 * a line unless that very line is in the section
	 */
	public static String apply(String ini, List<Change> changes) {
		String text = ini;
		for (Change c: changes)
			text = apply(text, c);
		return text;
	}

	static String apply(String ini, Change c) {
		String nl = ini.contains("\r\n") || !ini.contains("\n") ? "\r\n": "\n";
		List<String> lines = new ArrayList<>(List.of(ini.split("\r?\n", -1)));
		boolean endsWithNl = !lines.isEmpty() && lines.get(lines.size() - 1).isEmpty();
		if (endsWithNl)
			lines.remove(lines.size() - 1);
		int start = -1, end = lines.size(); // the lines of the section: start+1 .. end-1
		for (int i = 0; i < lines.size(); i++) {
			String t = lines.get(i).strip();
			if (t.startsWith("[") && t.endsWith("]")) {
				if (start >= 0) {
					end = i;
					break;
				}
				if (t.substring(1, t.length() - 1).strip().equalsIgnoreCase(c.section()))
					start = i;
			}
		}
		String line = c.key() + "=" + c.value();
		if (start < 0) {
			if (!lines.isEmpty() && !lines.get(lines.size() - 1).isBlank())
				lines.add("");
			lines.add("[" + c.section() + "]");
			lines.add(line);
		} else {
			int last = start; // the last line with something in the section, to add after
			for (int i = start + 1; i < end; i++) {
				String t = lines.get(i).strip();
				if (!t.isEmpty())
					last = i;
				int eq = t.indexOf('=');
				if (t.startsWith(";") || (eq < 0) || !t.substring(0, eq).strip().equalsIgnoreCase(c.key()))
					continue;
				if (c.add()) {
					if (t.substring(eq + 1).strip().equalsIgnoreCase(c.value()))
						return ini; // that very line is there
					continue;
				}
				String raw = lines.get(i);
				lines.set(i, raw.substring(0, raw.indexOf('=') + 1) + c.value());
				return String.join(nl, lines) + (endsWithNl ? nl: "");
			}
			lines.add(last + 1, line);
		}
		return String.join(nl, lines) + (endsWithNl ? nl: "");
	}
}
