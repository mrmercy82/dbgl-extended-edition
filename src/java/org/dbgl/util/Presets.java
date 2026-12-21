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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.dbgl.service.FileLocationService;


/**
 * Presets set a few settings of a profile or template at once, e.g. what Windows 95 needs. The built-in ones list several
 * candidate values per setting; the first one the DOSBox version accepts is used, and settings the DOSBox version does not
 * have are skipped. Own presets are saved from a profile as small configuration files in the folder 'presets'.
 */
public final class Presets {

	/** one setting of a preset; the first candidate value the DOSBox version accepts is used */
	public record Entry(String section, String item, String... candidates) {
	}

	/** @param key for the built-in ones the text key of the name, for own ones the name itself */
	public record Preset(String key, boolean builtIn, List<Entry> entries) {
	}

	private static Entry e(String section, String item, String... candidates) {
		return new Entry(section, item, candidates);
	}

	/** the first of the picture presets (DOSBox Staging 0.83), shown as a group of their own in the menus */
	public static final String FIRST_PICTURE_PRESET = "dialog.preset.crt";

	public static final List<Preset> BUILT_IN = List.of(
		// alpha 58: with DOSBox-X also what its guide for Windows 98 has in the configuration and the preset lacked: without the
		// "fake I/O" of INT 13h the disk driver of Windows does not take the controller ("Code 10" in the device manager) and
		// drive C runs in the slow MS-DOS compatibility mode (seen with Windows 98 SE, 2026-12-18; gone with these). Other DOSBox
		// versions do not have these settings: skipped there
		new Preset("dialog.preset.win9x", true, List.of(e("dosbox", "memsize", "64"), e("cpu", "cputype", "pentium_mmx", "pentium", "pentium_slow"), e("cpu", "core", "normal"),
			e("dos", "ems", "off", "false"), e(Win9x.IDE_SWITCHES[0][0], Win9x.IDE_SWITCHES[0][1], "true"), e(Win9x.IDE_SWITCHES[1][0], Win9x.IDE_SWITCHES[1][1], "true"),
			e(Win9x.IDE_SWITCHES[2][0], Win9x.IDE_SWITCHES[2][1], "true"), e(Win9x.IDE_SWITCHES[3][0], Win9x.IDE_SWITCHES[3][1], "true"),
			e(Win9x.IDE_SWITCHES[4][0], Win9x.IDE_SWITCHES[4][1], "true"), e("ide, secondary", "cd-rom insertion delay", "4000"), e("dos", "hard drive data rate limit", "0"),
			e("dos", "floppy drive data rate limit", "0"))),
		new Preset("dialog.preset.win31", true, List.of(e("dosbox", "machine", "svga_s3", "svga_s3trio64", "vesa_nolfb"), e("dosbox", "memsize", "16"),
			e("cpu", "cputype", "486", "486_slow", "486_prefetch", "auto"), e("cpu", "core", "normal"), e("dos", "ems", "off", "false"),
			// DOSBox Staging 0.83: Alt+Tab and the like go to Windows in DOSBox, not to the host (alpha 48)
			// [sdl] autolock = true (DOSBox-X has it off): with it the mouse of Windows 3.x runs well in a window and in full
			// screen, without it only in full screen (tried without remote control; in test 31 to 37 the pointer jumped over
			// remote control and the line was taken out - back in alpha 57)
			e("sdl", "keyboard_capture", "on"), e("sdl", "autolock", "true"))),
		new Preset("dialog.preset.slow", true, List.of(e("cpu", "core", "normal"), e("cpu", "cputype", "286", "386", "auto"), e("cpu", "cycles", "fixed 3000"),
			e("cpu", "cpu_cycles", "3000"), e("cpu", "cpu_cycles_protected", "3000"))),
		new Preset("dialog.preset.fast", true, List.of(e("cpu", "core", "dynamic", "auto"), e("cpu", "cputype", "auto"), e("cpu", "cycles", "max"),
			e("cpu", "cpu_cycles", "max"), e("cpu", "cpu_cycles_protected", "max"))),
		new Preset("dialog.preset.tandy", true, List.of(e("dosbox", "machine", "tandy"), e("speaker", "tandy", "on", "auto"))),
		new Preset("dialog.preset.pc98", true, List.of(e("dosbox", "machine", "pc98"))),
		// alpha 48, DOSBox Staging 0.83 only (needs its image adjustments, see REQUIRES): the settings of its release notes
		new Preset("dialog.preset.crt", true, List.of(e("render", "image_adjustments", "on"), e("render", "shader", "crt-auto"), e("render", "crt_color_profile", "auto"))),
		new Preset("dialog.preset.monogreen", true, List.of(e("render", "image_adjustments", "on"), e("render", "shader", "crt/crt-hyllian:monochrome-hires"),
			e("render", "crt_color_profile", "none"), e("render", "brightness", "45"), e("render", "contrast", "60"), e("render", "gamma", "10"),
			e("render", "color_temperature", "6500"), e("render", "red_gain", "0"), e("render", "green_gain", "125"), e("render", "blue_gain", "0"))),
		new Preset("dialog.preset.monoamber", true, List.of(e("render", "image_adjustments", "on"), e("render", "shader", "crt/crt-hyllian:monochrome-hires"),
			e("render", "crt_color_profile", "none"), e("render", "brightness", "42"), e("render", "contrast", "100"), e("render", "gamma", "15"),
			e("render", "saturation", "-50"), e("render", "color_temperature", "6500"), e("render", "red_gain", "125"), e("render", "green_gain", "70"),
			e("render", "blue_gain", "0"))),
		new Preset("dialog.preset.fmv", true, List.of(e("render", "deinterlacing", "on"))),
		new Preset("dialog.preset.ega", true, List.of(e("render", "dedithering", "on"))));

	/** a preset that only makes sense as a whole: nothing of it is set if the DOSBox version does not have this setting */
	static final java.util.Map<String, String> REQUIRES = java.util.Map.of("dialog.preset.crt", "render/crt_color_profile", "dialog.preset.monogreen", "render/image_adjustments",
		"dialog.preset.monoamber", "render/image_adjustments", "dialog.preset.fmv", "render/deinterlacing", "dialog.preset.ega", "render/dedithering");

	private Presets() {
	}

	/** the picture presets need DOSBox Staging 0.83 at least (image adjustments, deinterlacing, dedithering) */
	static final String PICTURE_MIN = "0.83";

	/**
	 * alpha 53: the version of DOSBox Staging named at the picture presets: the newest one set up in DBGL if it has them (e.g.
	 * "0.83.1"), else the first one that has them
	 */
	public static String stagingVersionForPictures() {
		try {
			return newestStaging(new org.dbgl.model.repository.DosboxVersionRepository().listAll());
		} catch (java.sql.SQLException | RuntimeException e) {
			return PICTURE_MIN;
		}
	}

	public static String newestStaging(List<org.dbgl.model.aggregate.DosboxVersion> versions) {
		String best = null;
		for (org.dbgl.model.aggregate.DosboxVersion db: versions) {
			if (!StagingPrimaryConf.isStaging(db))
				continue;
			String release = ProfileChecks.releaseOf(db.getVersion());
			if (release.matches("\\d+\\.\\d+(\\.\\d+)*") && (DosboxUpdateChecker.compareVersions(release, PICTURE_MIN) >= 0)
					&& ((best == null) || (DosboxUpdateChecker.compareVersions(release, best) > 0)))
				best = release;
		}
		return best != null ? best: PICTURE_MIN;
	}

	public static File dir() {
		return new File(FileLocationService.getInstance().getProfilesDir().getParentFile(), "presets");
	}

	/** the own presets, sorted by name */
	public static List<Preset> listOwn() {
		List<Preset> result = new ArrayList<>();
		File[] files = dir().listFiles((d, n) -> n.toLowerCase().endsWith(".conf"));
		if (files == null)
			return result;
		Arrays.sort(files, Comparator.comparing(f -> f.getName().toLowerCase()));
		for (File f: files) {
			try {
				String name = f.getName().substring(0, f.getName().length() - 5);
				List<Entry> entries = new ArrayList<>();
				parse(Files.readString(f.toPath(), StandardCharsets.UTF_8)).forEach((section, items) -> items.forEach((item, value) -> entries.add(e(section, item, value))));
				result.add(new Preset(name, false, entries));
			} catch (IOException ex) {
				// skip unreadable files
			}
		}
		return result;
	}

	/** a plain configuration: [section] and item = value lines */
	public static Map<String, Map<String, String>> parse(String text) {
		Map<String, Map<String, String>> result = new LinkedHashMap<>();
		String section = null;
		for (String raw: text.split("\\R")) {
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#"))
				continue;
			if (line.startsWith("[") && line.endsWith("]")) {
				section = line.substring(1, line.length() - 1).strip().toLowerCase();
				continue;
			}
			int eq = line.indexOf('=');
			if ((section != null) && (eq > 0))
				result.computeIfAbsent(section, k -> new LinkedHashMap<>()).put(line.substring(0, eq).strip(), line.substring(eq + 1).strip());
		}
		return result;
	}

	/** file names may not contain characters that are not allowed on Windows */
	public static String safeName(String name) {
		return name.strip().replaceAll("[\\\\/:*?\"<>|]", "_");
	}

	public static File save(String name, Map<String, Map<String, String>> values) throws IOException {
		File dir = dir();
		dir.mkdirs();
		StringBuilder sb = new StringBuilder("# DBGL preset\n");
		values.forEach((section, items) -> {
			sb.append('\n').append('[').append(section).append(']').append('\n');
			items.forEach((item, value) -> sb.append(item).append('=').append(value).append('\n'));
		});
		File file = new File(dir, safeName(name) + ".conf");
		Files.writeString(file.toPath(), sb.toString(), StandardCharsets.UTF_8);
		return file;
	}

	/**
	 * set the values of a preset, as far as the DOSBox version has the settings and accepts the values
	 *
	 * @return the number of settings that were set
	 */
	public static int apply(org.dbgl.model.entity.TemplateProfileBase configurable, Preset given) {
		Preset preset = forVersion(given, configurable.getDosboxVersion());
		String needs = REQUIRES.get(preset.key());
		if ((needs != null) && ((configurable.getDosboxVersion() == null)
				|| !configurable.getDosboxVersion().getConfiguration().hasValue(needs.substring(0, needs.indexOf('/')), needs.substring(needs.indexOf('/') + 1))))
			return 0;
		int applied = 0;
		for (Entry entry: preset.entries())
			if (setFirstSupported(configurable, entry.section(), entry.item(), entry.candidates()))
				applied++;
		// alpha 58: Windows 95/98 with DOSBox-X: the switches of the disk controllers also where the configuration of the
		// version does not list their sections (the dosbox-x.conf that comes with DOSBox-X does not; without them the
		// hard disk runs in the MS-DOS compatibility mode)
		if ("dialog.preset.win9x".equals(preset.key()) && Win9xSetup.isDosboxX(configurable.getDosboxVersion()))
			for (String[] s: Win9xSetup.FORCED)
				if (s[0].startsWith("ide,") || s[0].startsWith("fdc,")) {
					String now = configurable.getCombinedConfigurationForReading().getValue(s[0], s[1]);
					if (!s[2].equalsIgnoreCase(org.apache.commons.lang3.StringUtils.trimToEmpty(now))) {
						configurable.getConfiguration().setValue(s[0], s[1], s[2]);
						applied++;
					}
				}
		return applied;
	}

	/**
	 * alpha 55: the preset as it is right for the DOSBox version. Windows 95/98: the guide of DOSBox-X says the normal core (at
	 * least for installing), the one of DOSBox Staging the dynamic core ("any other cores will cause errors") - so with DOSBox
	 * Staging the core is "dynamic", else as the preset says
	 */
	public static Preset forVersion(Preset preset, org.dbgl.model.aggregate.DosboxVersion version) {
		if (!"dialog.preset.win9x".equals(preset.key()) || (version == null)
				|| !org.apache.commons.lang3.StringUtils.defaultString(version.getFamily()).toLowerCase(java.util.Locale.ROOT).contains("staging"))
			return preset;
		List<Entry> entries = new ArrayList<>();
		for (Entry entry: preset.entries())
			entries.add("cpu".equals(entry.section()) && "core".equals(entry.item()) ? new Entry("cpu", "core", "dynamic"): entry);
		return new Preset(preset.key(), preset.builtIn(), entries);
	}

	/**
	 * alpha 55: what applying the preset would change, without changing anything: for each setting that gets another value
	 * than the one that counts now, "[section] item", the value now and the new one
	 */
	public static List<String[]> preview(org.dbgl.model.entity.TemplateProfileBase configurable, Preset given) {
		Preset preset = forVersion(given, configurable.getDosboxVersion());
		List<String[]> result = new ArrayList<>();
		String needs = REQUIRES.get(preset.key());
		if ((needs != null) && ((configurable.getDosboxVersion() == null)
				|| !configurable.getDosboxVersion().getConfiguration().hasValue(needs.substring(0, needs.indexOf('/')), needs.substring(needs.indexOf('/') + 1))))
			return result;
		for (Entry entry: preset.entries()) {
			String to = firstSupported(configurable, entry.section(), entry.item(), entry.candidates());
			if (to == null)
				continue;
			String now = org.apache.commons.lang3.StringUtils.trimToEmpty(configurable.getCombinedConfigurationForReading().getValue(entry.section(), entry.item()));
			if (!now.equalsIgnoreCase(to))
				result.add(new String[] {"[" + entry.section() + "] " + entry.item(), now, to});
		}
		return result;
	}

	/** @return true if one of the values was set */
	static boolean setFirstSupported(org.dbgl.model.entity.TemplateProfileBase configurable, String section, String item, String... candidates) {
		String candidate = firstSupported(configurable, section, item, candidates);
		if (candidate == null)
			return false;
		configurable.setValue(section, item, candidate);
		return true;
	}

	/** the first of the values the DOSBox version of the profile or template takes for the setting, null if none or it has no such setting */
	static String firstSupported(org.dbgl.model.entity.TemplateProfileBase configurable, String section, String item, String... candidates) {
		if (configurable.getDosboxVersion() == null)
			return null;
		org.dbgl.model.conf.Configuration dosboxConf = configurable.getDosboxVersion().getConfiguration();
		if (!dosboxConf.hasValue(section, item))
			return null;
		org.dbgl.model.conf.ConfValueOptions.Options options = configurable.getDosboxVersion().getConfValueOptions().get(section, item);
		for (String candidate: candidates) {
			// a shader file of DOSBox Staging ("crt/crt-hyllian:monochrome-hires"): its configuration lists only the built-in ones
			boolean shaderFile = "render".equals(section) && "shader".equals(item) && candidate.contains("/");
			if ((options == null) || options.isFreeForm() || shaderFile || options.getValues().stream().anyMatch(v -> v.equalsIgnoreCase(candidate)))
				return candidate;
		}
		return null;
	}

	/** @return the file of an own preset as text, for editing */
	public static String read(String name) throws IOException {
		return Files.readString(new File(dir(), safeName(name) + ".conf").toPath(), StandardCharsets.UTF_8);
	}

	/** replace an own preset by the edited text, possibly under a new name; lines that are no settings are kept as they are */
	public static void update(String oldName, String newName, String text) throws IOException {
		if (parse(text).isEmpty())
			throw new IOException("no [section] with item=value lines");
		File dir = dir();
		dir.mkdirs();
		Files.writeString(new File(dir, safeName(newName) + ".conf").toPath(), text.endsWith("\n") ? text: text + '\n', StandardCharsets.UTF_8);
		if (!safeName(oldName).equalsIgnoreCase(safeName(newName)))
			delete(oldName);
	}

	public static void delete(String name) throws IOException {
		Files.deleteIfExists(new File(dir(), safeName(name) + ".conf").toPath());
	}
}
