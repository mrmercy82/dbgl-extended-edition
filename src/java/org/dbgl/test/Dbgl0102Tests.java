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
package org.dbgl.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.dbgl.gui.dialog.SwitchDosboxVersionDialog;
import org.dbgl.model.conf.ConfValueOptions;
import org.dbgl.model.conf.Configuration;
import org.dbgl.model.conf.DosboxShortNames;
import org.dbgl.model.entity.GenerationAwareConfigurable;
import org.dbgl.model.entity.GenerationAwareConfigurable.Generation;
import org.dbgl.model.factory.DosboxVersionFactory;
import org.dbgl.service.GenericTextService;
import org.dbgl.service.SettingsService;
import org.dbgl.util.DosboxVersionDetector;
import org.junit.Test;


/**
 * DBGL 0.102: documented setting values, version detection, version to generation mapping, switch report.
 */
public class Dbgl0102Tests {

	private static final String DATA_DIR = System.getProperty("dbgl.testdata", "src/java/org/dbgl/test/data");
	private static final String OFFICIAL_CONF = System.getProperty("dbgl.officialconf", System.getProperty("dbgl.officialconf", "src/dist/winshared/DOSBox-0.74-3/dosbox.conf"));

	private static ConfValueOptions parse(File file) throws IOException {
		return ConfValueOptions.parse(Files.readString(file.toPath(), StandardCharsets.ISO_8859_1));
	}

	private static void assertValues(ConfValueOptions o, String section, String item, boolean freeForm, String... expected) {
		ConfValueOptions.Options v = o.get(section, item);
		assertTrue("[" + section + "] " + item + " should be documented", v != null);
		assertEquals("[" + section + "] " + item, Arrays.asList(expected), v.getValues());
		assertEquals("[" + section + "] " + item + " free form", freeForm, v.isFreeForm());
	}

	@Test
	public void testDocumentedValuesStaging083() throws IOException {
		ConfValueOptions o = parse(new File(DATA_DIR, "dosbox-staging-0.83.0.conf"));
		assertValues(o, "sdl", "vsync", false, "off", "on", "fullscreen-only");
		assertValues(o, "sdl", "presentation_mode", false, "auto", "dos-rate", "host-rate");
		assertValues(o, "dos", "locale_period", false, "historic", "modern", "native");
		assertValues(o, "sblaster", "oplmode", false, "auto", "opl2", "dualopl2", "opl3", "opl3gold", "esfm", "none", "off"); // "none/off"
		assertValues(o, "sdl", "window_size", true, "default"); // WxH and "small, medium, large (s, m, l)" are placeholders
		assertValues(o, "cpu", "cpu_cycles", true, "max");
		assertNull("not documented as a list", o.get("dos", "ems"));
		assertNull(o.get("nosuchsection", "nosuchitem"));
	}

	@Test
	public void testDocumentedValuesOfficialFormat() throws IOException {
		ConfValueOptions o = parse(new File(OFFICIAL_CONF));
		assertValues(o, "sdl", "output", false, "surface", "overlay", "opengl", "openglnb", "ddraw");
		assertValues(o, "cpu", "core", false, "auto", "dynamic", "normal", "simple");
		assertValues(o, "cpu", "cputype", false, "auto", "386", "386_slow", "486_slow", "pentium_slow", "386_prefetch");
		assertNull("cycleup documents no values", o.get("cpu", "cycleup"));
	}

	@Test
	public void testDocumentedValuesOldFormatWithNestedHelp() {
		// DOSBox Staging up to 0.82 and DOSBox-X: help texts may contain "name:" lines of their own, which are not settings
		String conf = String.join("\n",
			"[sdl]",
			"#              output: Rendering backend to use for graphics output ('opengl' by default).",
			"#                        opengl:     OpenGL backend with shader support (default).",
			"#                        texture:    SDL's texture backend with bilinear interpolation.",
			"#                      Possible values: opengl, texture, texturenb.",
			"#",
			"#    texture_renderer: Render driver to use in 'texture' output mode ('auto' by default).",
			"#                      Possible values: auto, opengl, opengles2, software.",
			"#",
			"#    windowresolution: Set intial window size for windowed mode.",
			"#                        WxH:       Specify window size in WxH format.",
			"",
			"output           = opengl",
			"texture_renderer = auto",
			"windowresolution = default",
			"[cpu]",
			"# core: CPU Core used in emulation.",
			"#       Possible values: auto, dynamic, normal, simple.",
			"core=auto");
		ConfValueOptions o = ConfValueOptions.parse(conf);
		assertValues(o, "sdl", "output", false, "opengl", "texture", "texturenb");
		assertValues(o, "sdl", "texture_renderer", false, "auto", "opengl", "opengles2", "software");
		assertNull(o.get("sdl", "windowresolution"));
		assertNull("not a setting, part of a help text", o.get("sdl", "opengl"));
		assertValues(o, "cpu", "core", false, "auto", "dynamic", "normal", "simple");
	}

	@Test
	public void testDocumentedValuesStaging082() throws IOException {
		File conf = new File(DATA_DIR, "dosbox-staging-0.82.2.conf");
		ConfValueOptions o = parse(conf);
		assertValues(o, "sdl", "output", false, "opengl", "texture", "texturenb");
		assertValues(o, "sdl", "texture_renderer", false, "auto", "opengl", "opengles2", "software");
		// every documented list contains the default DOSBox writes, otherwise the dialog would offer wrong values
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), Files.readString(conf.toPath(), StandardCharsets.UTF_8), conf, null);
		for (String section: c.getSectionNames())
			for (String item: c.getItemNames(section)) {
				ConfValueOptions.Options v = o.get(section, item);
				if ((v != null) && !v.isFreeForm() && !item.equals("priority")) // priority holds two values
					assertTrue("[" + section + "] " + item + "=" + c.getValue(section, item) + " in " + v.getValues(), v.getValues().contains(c.getValue(section, item).toLowerCase()));
			}
	}

	@Test
	public void testVersionDetectionParsing() {
		DosboxVersionDetector.Result r = DosboxVersionDetector.parse("dosbox-staging, version 0.83.0 (7b400)\n\nCopyright (C) 2020-2026 The DOSBox Staging Team");
		assertEquals(SettingsService.STAGING_DOSBOX_FAM.title_, r.family_);
		assertEquals("0.83.0", r.version_);
		r = DosboxVersionDetector.parse("DOSBox-X version 2026.10.01 SDL2, 64-bit");
		assertEquals(SettingsService.DOSBOX_X_DOSBOX_FAM.title_, r.family_);
		assertEquals("2026.10.01", r.version_);
		r = DosboxVersionDetector.parse("DOSBox version 0.74-3, copyright 2002-2019 DOSBox Team.");
		assertEquals(SettingsService.OFFICIAL_DOSBOX_FAM.title_, r.family_);
		assertEquals("0.74-3", r.version_);
		r = DosboxVersionDetector.parse("DOSBox version SVN, copyright 2002-2021 DOSBox Team.");
		assertEquals(SettingsService.SVN_DOSBOX_FAM.title_, r.family_);
		assertEquals("r4494", r.version_); // no revision named: the newest one DBGL knows (alpha 49: r4494)
		r = DosboxVersionDetector.parse("DOSBox version 0.74-SVN-r4483, copyright 2002-2021 DOSBox Team.");
		assertEquals(SettingsService.SVN_DOSBOX_FAM.title_, r.family_);
		assertEquals("r4483", r.version_);
		assertEquals("r4494", DosboxVersionDetector.parse("DOSBox version 0.74-SVN-r4494, copyright 2002-2021 DOSBox Team.").version_);
		r = DosboxVersionDetector.parse("DOSBox ECE version r4482, copyright 2002-2021 DOSBox Team.");
		assertEquals(SettingsService.ECE_DOSBOX_FAM.title_, r.family_);
		assertEquals("r4482", r.version_);
		r = DosboxVersionDetector.parse("DOSBox version SVN-Daum, copyright 2002-2015 DOSBox Team.");
		assertEquals(SettingsService.DAUM_DOSBOX_FAM.title_, r.family_);
		assertEquals("2015.01.25", r.version_);
		assertNull(DosboxVersionDetector.parse("something else"));
		assertTrue(DosboxVersionDetector.isStaging083OrNewer("0.83.0"));
		assertTrue(DosboxVersionDetector.isStaging083OrNewer("0.84.1"));
		assertTrue(DosboxVersionDetector.isStaging083OrNewer("1.0.0"));
		assertFalse(DosboxVersionDetector.isStaging083OrNewer("0.82.2"));
		assertFalse(DosboxVersionDetector.isStaging083OrNewer(null));
		assertNull(DosboxVersionDetector.parse(null));
	}

	private static Generation gen(String family, String version) {
		return GenerationAwareConfigurable.determineGen(DosboxVersionFactory.create("t", family, version, false, false, false, null, "x", "", "", "x/dosbox.conf"));
	}

	@Test
	public void testUnlistedVersionsUseNearestGeneration() {
		String staging = SettingsService.STAGING_DOSBOX_FAM.title_;
		String x = SettingsService.DOSBOX_X_DOSBOX_FAM.title_;
		assertEquals(Generation.staging_0830, gen(staging, "0.83.1"));
		assertEquals(Generation.staging_0830, gen(staging, "0.84.0"));
		assertEquals(Generation.staging_0820, gen(staging, "0.82.3"));
		assertEquals(Generation.staging_0810, gen(staging, "0.80.1"));
		assertEquals(Generation.x_20241001, gen(x, "2026.10.01"));
		assertEquals(Generation.x_20241001, gen(x, "2027.01.01"));
		assertEquals(Generation.x_20240301, gen(x, "2024.05.01"));
		// alpha 53: the releases of 2020 to 2024.02 have the settings of 2024.03.01 (compared with their reference configurations)
		assertEquals(Generation.x_20240301, gen(x, "2023.09.01"));
		assertEquals(Generation.x_20240301, gen(x, "2022.08.0"));
		assertEquals(Generation.x_20240301, gen(x, "0.84.1"));
		assertEquals(Generation.x_20240301, gen(x, "0.83.25"));
		assertEquals(Generation.x_08220, gen(x, "0.82.26"));
		assertEquals(Generation.x_08220, gen(x, "0.82.20"));
		assertTrue(SettingsService.DOSBOX_X_DOSBOX_FAM.versions_.contains("2026.10.01"));
		// alpha 55: DOSBox-X 2026.12.01 (new: monitor socket, enable sse2, background throttle, utf8 file names, cputype
		// pentium_4; gone: use dynamic core with fpu, which stays in the list for the releases before)
		assertTrue(SettingsService.DOSBOX_X_DOSBOX_FAM.versions_.contains("2026.12.01"));
		assertEquals(Generation.x_20241001, gen(x, "2026.12.01"));
		java.util.Map<String, String> shippedX = org.dbgl.util.ConfTakeover.shipped("dosbox-x");
		assertEquals("", shippedX.get("dosbox\nmonitor socket"));
		assertEquals(org.dbgl.gui.abstractdialog.SettingPlacement.DOSBOX, org.dbgl.gui.abstractdialog.SettingPlacement.pageFor("dosbox", "monitor socket"));
		assertEquals("false", shippedX.get("cpu\nenable sse2"));
		assertEquals("true", shippedX.get("cpu\nbackground throttle"));
		assertEquals("false", shippedX.get("dos\nutf8 file names"));
		assertEquals("auto", shippedX.get("cpu\nuse dynamic core with fpu"));
		// a file of DOSBox-X in German: the values come from the list of DBGL
		org.dbgl.model.conf.ConfValueOptions germanX = org.dbgl.model.conf.ConfValueOptions.parse(
			"# Dies ist die Konfig-Datei fuer DOSBox-X 2026.12.01. (Verwende bitte die neuste Version von DOSBox-X)\n[cpu]\ncputype = auto\n");
		assertTrue(germanX.get("cpu", "cputype").getValues().contains("pentium_4"));
	}

	@Test
	public void testDosboxShortNames() throws IOException {
		assertTrue(DosboxShortNames.needsShortName("M&M 3"));
		assertTrue(DosboxShortNames.needsShortName("MM 3.EXE"));
		assertTrue(DosboxShortNames.needsShortName("LONGFILENAME.EXE"));
		assertTrue(DosboxShortNames.needsShortName("GAME.EXE1"));
		assertFalse(DosboxShortNames.needsShortName("M&M"));
		assertFalse(DosboxShortNames.needsShortName("mm3.exe"));

		File root = Files.createTempDirectory("dbgl short names").toFile();
		try {
			File game = new File(root, "M & M" + File.separator + "M&M 3");
			assertTrue(game.mkdirs());
			File exe = new File(game, "MM 3.EXE");
			assertTrue(exe.createNewFile());
			assertTrue(new File(game, "Setup Program.exe").createNewFile());

			List<String> dos = DosboxShortNames.toDosPath(root, new File("M & M" + File.separator + "M&M 3" + File.separator + "MM 3.EXE"));
			assertEquals(Arrays.asList("M&M~1", "M&M3~1", "MM3~1.EXE"), dos);
			assertEquals("SETUPP~1.EXE", DosboxShortNames.toDosName(game, "Setup Program.exe"));
			assertEquals("plain.exe", DosboxShortNames.toDosName(game, "plain.exe")); // valid 8.3 names stay as they are

			// and back, as when reading an autoexec
			assertEquals(exe.getCanonicalFile(), DosboxShortNames.toHostPath(root, "M&M~1\\m&m3~1\\MM3~1.EXE").getCanonicalFile());
			assertEquals(exe.getCanonicalFile(), DosboxShortNames.toHostPath(root, "M & M/M&M 3/MM 3.EXE").getCanonicalFile());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(root);
		}
	}

	private static File unzipToTemp(String name) throws IOException {
		File result = File.createTempFile("dbgl", name.substring(name.lastIndexOf('.', name.length() - 4), name.length() - 3));
		result.deleteOnExit();
		try (java.io.InputStream in = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(new File(DATA_DIR, name)))) {
			Files.copy(in, result.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}
		return result;
	}

	@Test
	public void testPc98HdiImages() throws IOException {
		// built with make_pc98_hdi.py: 4096 byte header, IPL1 partition table, FAT12 with 1024 bytes per sector
		for (String[] t: new String[][] {{"pc98-512.hdi.gz", "512", "139264"}, {"pc98-256.hdi.gz", "256", "72960"}}) {
			File hdi = unzipToTemp(t[0]);
			org.dbgl.util.fat.FileDisk disk = new org.dbgl.util.fat.FileDisk(hdi);
			org.dbgl.util.fat.Pc98HdiImage.Info info = org.dbgl.util.fat.Pc98HdiImage.readInfo(disk);
			disk.close();
			assertEquals(4096, info.base());
			assertEquals(Integer.parseInt(t[1]), info.sectorSize());
			assertTrue(info.ipl1());
			assertEquals(1, info.partitions().size());
			assertEquals("MS-DOS", org.dbgl.util.fat.Pc98HdiImage.chooseFatPartition(info).name());
			assertEquals(Long.parseLong(t[2]), org.dbgl.util.fat.Pc98HdiImage.chooseFatPartition(info).byteOffset());
			assertEquals(Arrays.asList("AUTOEXEC.BAT", "GAME/GAME.EXE", "GAME/SETUP.COM", "GAME/DATA/INSTALL.EXE"),
				Arrays.stream(org.dbgl.util.FilesUtils.listExecutablesInZipOrIsoOrFat(hdi.getPath())).map(x -> x.replace(File.separatorChar, '/')).toList());
		}
	}

	@Test
	public void testSwitchReportDiff() {
		String before = "[sdl]\nwindowresolution=1024x768\nfullscreen=true\n[dos]\nxms=false\n";
		String after = "[sdl]\nfullscreen=true\nwindow_size=1024x768\n[dos]\nxms=off\n";
		List<String> diff = SwitchDosboxVersionDialog.diff(before, after);
		assertEquals(Arrays.asList("- [sdl] windowresolution=1024x768", "- [dos] xms=false", "+ [sdl] window_size=1024x768", "+ [dos] xms=off"), diff);
		assertFalse(diff.stream().anyMatch(l -> l.contains("fullscreen")));
		assertTrue(SwitchDosboxVersionDialog.diff(before, before).isEmpty());
	}
	@Test
	public void testPc98OtherImageFormats() throws IOException {
		// built with make_pc98_floppy.py: .NHD (from an .HDI), .FDI and .D88 floppies with 1024 byte sectors
		File nhd = unzipToTemp("pc98-512.nhd.gz");
		org.dbgl.util.fat.FileDisk disk = new org.dbgl.util.fat.FileDisk(nhd);
		org.dbgl.util.fat.Pc98HdiImage.Info info = org.dbgl.util.fat.Pc98HdiImage.readInfo(disk);
		disk.close();
		assertEquals(512, info.base());
		assertEquals(512, info.sectorSize());
		assertTrue(info.ipl1());
		assertTrue(org.dbgl.util.FilesUtils.isPc98HdImage(nhd.getPath()));
		assertTrue(org.dbgl.util.FilesUtils.listExecutablesInZipOrIsoOrFat(nhd.getPath()).length > 0);

		for (String name: new String[] {"pc98-floppy.fdi.gz", "pc98-floppy.d88.gz"}) {
			File floppy = unzipToTemp(name);
			assertTrue(name, org.dbgl.util.FilesUtils.isPc98Image(floppy.getPath()));
			assertFalse(name, org.dbgl.util.FilesUtils.isPc98HdImage(floppy.getPath()));
			assertEquals(name, Arrays.asList("GAME.EXE", "UTIL/SETUP.COM"),
				Arrays.stream(org.dbgl.util.FilesUtils.listExecutablesInZipOrIsoOrFat(floppy.getPath())).map(x -> x.replace(File.separatorChar, '/')).toList());
		}
	}

	@Test
	public void testDosboxXExecutableScan() throws IOException {
		File exe = File.createTempFile("dbgl-dosbox-x-", ".exe");
		exe.deleteOnExit();
		Files.write(exe.toPath(), ("\0\0MZ...DOSBox-X\0built 2024.03.01\0" + "DOSBox-X 2026.05.02\0OS-Free build\0").getBytes(StandardCharsets.ISO_8859_1));
		DosboxVersionDetector.Result r = DosboxVersionDetector.scanDosboxXExecutable(exe);
		assertEquals(SettingsService.DOSBOX_X_DOSBOX_FAM.title_, r.family_);
		assertEquals("2026.05.02", r.version_);
		assertEquals(java.util.EnumSet.of(DosboxVersionDetector.XBuild.OSFREE), DosboxVersionDetector.dosboxXBuild(exe));

		// alpha 53: older releases without a full date
		Files.write(exe.toPath(), "DOSBox-X\0libFLAC 0.83.25 20190804\0/INIT\0SDL1\u00000.83.25\0COMMAND\0".getBytes(StandardCharsets.ISO_8859_1));
		assertEquals("0.83.25", DosboxVersionDetector.scanDosboxXExecutable(exe).version_);
		Files.write(exe.toPath(), "DOSBox-X\0SHELL_CMD_VER_VER\0SDL2\u00002022.08.0\0Aug 1, 2022".getBytes(StandardCharsets.ISO_8859_1));
		assertEquals("2022.08.0", DosboxVersionDetector.scanDosboxXExecutable(exe).version_);
		Files.write(exe.toPath(), "DOSBox-X\0vm86 mode\0dosbox-x 0.82.20 (C) 2002-2019".getBytes(StandardCharsets.ISO_8859_1));
		assertEquals("0.82.20", DosboxVersionDetector.scanDosboxXExecutable(exe).version_);

		Files.write(exe.toPath(), "DOSBox Staging 0.83.0".getBytes(StandardCharsets.ISO_8859_1));
		assertNull(DosboxVersionDetector.scanDosboxXExecutable(exe));
		assertTrue(DosboxVersionDetector.dosboxXBuild(exe).isEmpty());
	}

	/**
	 * Lines of the [autoexec] added by hand were lost when switching a profile to another DOSBox version (DBGL writes the
	 * [autoexec] again from what it understood). They are now listed, and kept lines go into the own sections.
	 */
	@Test
	public void testUnknownAutoexecLinesAndSwitchChoices() throws IOException {
		org.dbgl.model.conf.Autoexec autoexec = new org.dbgl.model.conf.Autoexec();
		autoexec.load(List.of("set BLASTER=A220 I7 D1 T6", "mount c \"games\"", "c:", "cd \\keen", "mouse.com", "rem my own note", "keen1.exe -nojoy", "cls", "exit", "echo never shown"), null, null);
		List<org.dbgl.model.conf.Autoexec.UnknownLine> unknown = autoexec.getUnknownLines();
		assertEquals(List.of(new org.dbgl.model.conf.Autoexec.UnknownLine("set BLASTER=A220 I7 D1 T6", 0, false), new org.dbgl.model.conf.Autoexec.UnknownLine("mouse.com", 1, false),
			new org.dbgl.model.conf.Autoexec.UnknownLine("rem my own note", 1, false), new org.dbgl.model.conf.Autoexec.UnknownLine("cls", 2, false),
			new org.dbgl.model.conf.Autoexec.UnknownLine("echo never shown", 3, true)), unknown);
		assertEquals("-nojoy", autoexec.getParameters());

		// kept lines are written into the own sections, and read again from there they are known
		for (org.dbgl.model.conf.Autoexec.UnknownLine l: unknown.subList(0, 4))
			autoexec.keepUnknownLine(l);
		String eol = org.dbgl.util.SystemUtils.EOLN;
		assertEquals("set BLASTER=A220 I7 D1 T6" + eol, autoexec.getCustomSection(0));
		assertEquals("mouse.com" + eol + "rem my own note" + eol, autoexec.getCustomSection(1));
		assertEquals("cls" + eol, autoexec.getCustomSection(2));
		String written = autoexec.toString(false, null);
		assertTrue(written, written.contains("mouse.com") && written.contains("keen1.exe -nojoy") && written.contains("set BLASTER"));
		org.dbgl.model.conf.Autoexec again = new org.dbgl.model.conf.Autoexec();
		List<String> writtenLines = Arrays.asList(written.split("\\R"));
		assertEquals("[autoexec]", writtenLines.get(0));
		again.load(writtenLines.subList(1, writtenLines.size()), null, null); // without the section header, as when reading a file
		assertTrue(again.getUnknownLines().toString(), again.getUnknownLines().isEmpty());
		assertEquals(autoexec.getCustomSection(1), again.getCustomSection(1));

		// a game without own program line: the last line is the game, nothing is lost
		org.dbgl.model.conf.Autoexec noExe = new org.dbgl.model.conf.Autoexec();
		noExe.load(List.of("mount c \"games\"", "c:", "cd \\doom", "doom -nomonsters"), null, null);
		assertTrue(noExe.getUnknownLines().isEmpty());

		// settings: a dropped value can be kept
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		v083.loadConfigurationData(GenericTextService.getInstance(), Files.readString(dosboxConfFile.toPath(), StandardCharsets.UTF_8), dosboxConfFile);
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		profile.getConfiguration().setValue("sdl", "output", "opengl");
		org.dbgl.util.SwitchChoices.Snapshot snapshot = org.dbgl.util.SwitchChoices.before(profile);
		profile.getConfiguration().removeValue("sdl", "output"); // as a switch to a version without this value would do
		List<org.dbgl.util.SwitchChoices.Choice> choices = org.dbgl.util.SwitchChoices.after(snapshot, profile);
		org.dbgl.util.SwitchChoices.Choice output = choices.stream().filter(c -> "output".equals(c.item())).findFirst().orElseThrow();
		assertNull(output.newText());
		assertFalse(output.defaultKeep());
		org.dbgl.util.SwitchChoices.apply(profile, choices, c -> c == output, true, true);
		assertEquals("opengl", profile.getConfiguration().getValue("sdl", "output"));
	}

	/**
	 * Lines DBGL does not know are kept whenever a profile is read: into the own sections with marker lines, at the same
	 * place without them, or until the user decides; a line after "exit" stays there.
	 */
	@Test
	public void testUnknownAutoexecLinesKeptOnRead() {
		SettingsService settings = SettingsService.getInstance();
		String mode = settings.getValue("autoexec", "unknownlines");
		boolean noMarkers = settings.getBooleanValue("autoexec", "nomarkers");
		List<String> lines = List.of("mount c \"games\"", "c:", "cd \\keen", "mouse.com", "keen1.exe", "exit", "rem never run");
		String eol = org.dbgl.util.SystemUtils.EOLN;
		try {
			// automatic, with marker lines
			settings.setValue("autoexec", "unknownlines", "auto");
			settings.setBooleanValue("autoexec", "nomarkers", false);
			org.dbgl.model.conf.Autoexec a = new org.dbgl.model.conf.Autoexec();
			a.load(lines, null, null);
			org.dbgl.util.UnknownAutoexecLines.keepOnRead(a);
			String written = a.toString(false, null);
			assertTrue(written, written.contains("@REM PRE-LAUNCH" + eol + "mouse.com" + eol + "@REM /PRE-LAUNCH" + eol + "keen1.exe"));
			assertTrue(written, written.endsWith("exit" + eol + "rem never run" + eol));

			// automatic, without marker lines: in place, and the same again after reading what was written
			settings.setBooleanValue("autoexec", "nomarkers", true);
			a = new org.dbgl.model.conf.Autoexec();
			a.load(lines, null, null);
			org.dbgl.util.UnknownAutoexecLines.keepOnRead(a);
			written = a.toString(false, null);
			assertFalse(written, written.contains("@REM"));
			assertTrue(written, written.contains("cd \\keen" + eol + "mouse.com" + eol + "keen1.exe"));
			org.dbgl.model.conf.Autoexec b = new org.dbgl.model.conf.Autoexec();
			List<String> writtenLines = Arrays.asList(written.split("\\R"));
			b.load(writtenLines.subList(1, writtenLines.size()), null, null);
			org.dbgl.util.UnknownAutoexecLines.keepOnRead(b);
			assertEquals(written, b.toString(false, null));

			// ask: kept in place until decided, then as chosen
			settings.setValue("autoexec", "unknownlines", "ask");
			assertFalse(org.dbgl.util.UnknownAutoexecLines.withoutMarkers());
			a = new org.dbgl.model.conf.Autoexec();
			a.load(lines, null, null);
			org.dbgl.util.UnknownAutoexecLines.keepOnRead(a);
			assertFalse(a.toString(false, null).contains("@REM"));
			org.dbgl.model.conf.Autoexec.UnknownLine mouse = a.getUnknownLines().get(0);
			assertEquals("mouse.com", mouse.text());
			a.removePlacedLine(mouse);
			a.placeLine(new org.dbgl.model.conf.Autoexec.UnknownLine("mouse.com", 0, false), true); // chosen: At Start, with marker lines
			written = a.toString(false, null);
			assertTrue(written, written.startsWith("[autoexec]" + eol + "@REM START" + eol + "mouse.com" + eol + "@REM /START" + eol));
			assertEquals(1, written.split("mouse\\.com", -1).length - 1);
		} finally {
			settings.setValue("autoexec", "unknownlines", mode);
			settings.setBooleanValue("autoexec", "nomarkers", noMarkers);
		}
	}

	/**
	 * Mount commands added by hand: "mount" with CD images (as DOSBox Staging 0.83 does it, IMGMOUNT is only an alias there) is
	 * an image mount now, shown in the profile dialog and written again with "mount". A mount command DBGL cannot read at all
	 * was dropped without a word when the profile was saved (already in 0.100 beta 17); it is a line DBGL does not know now,
	 * and kept.
	 */
	@Test
	public void testMountLinesAddedByHand() {
		SettingsService settings = SettingsService.getInstance();
		String mode = settings.getValue("autoexec", "unknownlines");
		try {
			settings.setValue("autoexec", "unknownlines", "ask"); // kept in place until the user decides
			String cd = "mount D \"D:\\Games\\DOS\\MEGA2\\iso\\Mega2_DEU1.iso\" \"D:\\Games\\DOS\\MEGA2\\iso\\Mega2_DEU2.iso\" -t cdrom";
			String odd = "mount E"; // no folder or image: DBGL cannot read it
			// the game folder relative, as the test also runs on Linux
			List<String> lines = List.of("@echo off", "mount C \"games\\MEGA2\"", cd, odd, "C:", "cd \\", "cls", "MEGARACE.EXE", "exit");
			org.dbgl.model.conf.Autoexec a = new org.dbgl.model.conf.Autoexec();
			a.load(lines, null, null);
			assertEquals(2, a.getMountingpoints().size());
			org.dbgl.model.conf.mount.ImageMount images = (org.dbgl.model.conf.mount.ImageMount)a.getMountingpoints().get(1);
			assertEquals(2, images.getImgPathStrings().length);
			assertEquals("mount", images.getCommand());
			assertTrue(a.getUnknownLines().toString(), a.getUnknownLines().stream().anyMatch(l -> l.text().equals(odd)));
			assertFalse(a.getUnknownLines().toString(), a.getUnknownLines().stream().anyMatch(l -> l.text().equals(cd)));
			org.dbgl.util.UnknownAutoexecLines.keepOnRead(a);
			String written = a.toString(false, null);
			assertTrue(written, written.contains(odd));
			assertTrue(written, written.contains("Mega2_DEU2.iso\" -t cdrom"));
			assertFalse(written, written.contains("imgmount"));
			assertTrue(written, written.contains("MEGARACE.EXE"));
			// read again: the same
			org.dbgl.model.conf.Autoexec b = new org.dbgl.model.conf.Autoexec();
			List<String> again = Arrays.asList(written.split("\\R"));
			b.load(again.subList(1, again.size()), null, null);
			org.dbgl.util.UnknownAutoexecLines.keepOnRead(b);
			assertEquals(written, b.toString(false, null));
			// plain imgmount stays imgmount
			org.dbgl.model.conf.Autoexec c = new org.dbgl.model.conf.Autoexec();
			c.load(List.of("imgmount D \"games\\cd.iso\" -t iso"), null, null);
			assertTrue(c.toString(false, null), c.toString(false, null).contains("imgmount D"));
		} finally {
			settings.setValue("autoexec", "unknownlines", mode);
		}
	}

	/**
	 * The configuration of the DOSBox version mounts C, the profile mounts C too (another folder, with the game): DOSBox keeps
	 * its own C, so DBGL did not find the game through the drives that count and dropped the lines starting it on every save.
	 * They are kept now, written through the profile's own mount, as they were.
	 */
	@Test
	public void testProfileDriveAlsoInDosboxConf() throws IOException {
		File dosboxC = java.nio.file.Files.createTempDirectory("dbgldosboxc").toFile(), gameDir = java.nio.file.Files.createTempDirectory("dbglgame").toFile();
		java.nio.file.Files.writeString(new File(gameDir, "GAME.EXE").toPath(), "MZ");
		Configuration dosbox = new Configuration();
		dosbox.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + dosboxC.getPath() + "\"\n", null, null);
		List<org.dbgl.model.conf.mount.Mount> dbMounts = dosbox.getAutoexec().getMountingpoints();
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + gameDir.getPath() + "\"\nC:\ncd \\\nGAME.EXE\nexit\n", null, dbMounts);
		assertTrue(c.getAutoexec().getMain(), c.getAutoexec().getMain().endsWith("GAME.EXE"));
		String written = c.toString(dbMounts); // as saved: through the drives that count, the DOSBox version's C
		assertTrue(written, written.contains("GAME.EXE"));
		assertTrue(written, written.contains("C:"));
		// read with that DOSBox version, written for one without its "mount C" (switched): the game stays (alpha 46, profile 54
		// lost its start lines so); where DOSBox looks is still told
		assertEquals(new File(gameDir, "GAME.EXE").getPath(), c.getAutoexec().getMain());
		assertEquals(new File(dosboxC, "GAME.EXE").getPath(), c.getAutoexec().getMainWhereDosboxLooks());
		String switched = c.toString(List.of());
		assertTrue(switched, switched.contains("GAME.EXE") && switched.contains("C:"));
		org.apache.commons.io.FileUtils.deleteDirectory(dosboxC);
		org.apache.commons.io.FileUtils.deleteDirectory(gameDir);
	}

	/**
	 * Comments and lines DBGL cannot read (alpha 46): before, saving a profile dropped them without a word. They stay where they
	 * were; DBGL's own marker and custom section are not kept twice; a section that is gone comes back with just them.
	 */
	@Test
	public void testForeignLinesKeptOnSave() {
		String before = "# Kopf\n[sdl]\n# zum Vollbild\nfullscreen true\noutput=opengl\n[cpu]\ncycles=max\n[autoexec]\n# erst einbinden\nmount C .\nC:\nGAME.EXE\n# Ende\n";
		String after = "[sdl]\noutput=opengl\n\n[autoexec]\nmount C \".\"\nC:\nGAME.EXE\n";
		String kept = org.dbgl.model.conf.ForeignLines.keep(before, after);
		assertEquals("# Kopf\n[sdl]\n# zum Vollbild\nfullscreen true\noutput=opengl\n\n[autoexec]\n# erst einbinden\nmount C \".\"\nC:\nGAME.EXE\n# Ende\n", kept);
		assertEquals(kept, org.dbgl.model.conf.ForeignLines.keep(kept, kept)); // nothing twice
		String own = org.dbgl.model.conf.Configuration.ALL_SETTINGS_MARKER + "\n\n[sdl]\nfullscreen=true\n";
		assertEquals("[sdl]\nfullscreen=true\n", org.dbgl.model.conf.ForeignLines.keep(own, "[sdl]\nfullscreen=true\n")); // the marker is DBGL's
		assertEquals("[render]\naspect=true\n[sdl]\n# nur ein Kommentar\n\n", org.dbgl.model.conf.ForeignLines.keep("[sdl]\n# nur ein Kommentar\nfullscreen=false\n", "[render]\naspect=true\n"));
		assertEquals(after, org.dbgl.model.conf.ForeignLines.keep("\uFEFF[sdl]\noutput=opengl\n", after)); // a byte order mark is no line of its own
	}

	/**
	 * Alpha 47: a mount added to a profile whose [autoexec] DBGL would write in another order (a start script with "win" at its
	 * end): only the mount line is added, after the other ones, everything else stays as written. Removed again: as before.
	 */
	@Test
	public void testOnlyMountLineAdded() throws IOException {
		String before = "[cpu]\ncputype = pentium\n\n[autoexec]\n@ECHO OFF\ncls\nmount c .\n\nSET PATH=Z:\\;C:\\;C:\\WINDOWS;\nC:\\WINDOWS\\SMARTDRV.EXE\n\nc:\ncd\\\ncd windows\ncls\nwin\nexit\n";
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), before, null, null);
		org.dbgl.util.UnknownAutoexecLines.keepOnRead(c.getAutoexec());
		c.getAutoexec().addMount("mount E \"other\"");
		String saved = c.textToSave(before, false, List.of()).replace("\r\n", "\n");
		assertEquals(before.replace("mount c .\n", "mount c .\nmount E \"other\"\n"), saved);
		assertEquals("mount d x", org.dbgl.model.conf.MountLines.patch("[autoexec]\nmount d x\nmount e y", "[autoexec]\nmount D \"x\"\nmount E \"y\"", "[autoexec]\nmount D \"x\"").replace("\r\n", "\n").substring(11));
		assertNull(org.dbgl.model.conf.MountLines.patch("[autoexec]\nmount d x", "[autoexec]\nmount D \"x\"\nC:", "[autoexec]\nmount D \"x\"\nD:")); // more than a mount
	}

	/** Alpha 47: a line put after a section from the profile dialog (no line break at its end) stays a line of its own */
	@Test
	public void testPlacedLineAfterDialogSection() {
		org.dbgl.model.conf.Autoexec a = new org.dbgl.model.conf.Autoexec();
		a.setCustomSection(1, "SET PATH=Z:\\;C:\\");
		a.placeLine(new org.dbgl.model.conf.Autoexec.UnknownLine("cls", 1, false), true);
		assertEquals(List.of("SET PATH=Z:\\;C:\\", "cls"), List.of(a.getCustomSection(1).split("\\R")));
	}

	/**
	 * Alpha 47: saving keeps the order of the sections and settings, the empty lines and settings as written ("fullscreen =
	 * true"); a changed value is written as DBGL writes it, a new setting after the others of its section. An [autoexec] DBGL
	 * would write as it reads it stays as written (a menu with CHOICE and GOTO stays in its order, "c:" stays "c:").
	 */
	@Test
	public void testLayoutKeptOnSave() throws IOException {
		String before = "[cpu]\ncycles=max\n\n\n[sdl]\nfullscreen = true\n\n# Ausgabe\noutput=opengl\n\n[autoexec]\n@echo off\nchoice /c:12\nif errorlevel 2 goto b\nmount c .\nc:\ngame.exe\ngoto end\n:b\nmount c .\nc:\nsetup.exe\n:end\n";
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), before, null, null);
		org.dbgl.util.UnknownAutoexecLines.keepOnRead(c.getAutoexec());
		assertEquals(before, c.textToSave(before, false, List.of()).replace("\r\n", "\n")); // nothing changed: the same
		c.setValue("cpu", "cycles", "auto");
		c.setValue("sdl", "autolock", "true");
		c.setValue("render", "aspect", "true");
		String saved = c.textToSave(before, false, List.of()).replace("\r\n", "\n");
		assertEquals("[cpu]\ncycles=auto\n\n\n[sdl]\nfullscreen = true\n\n# Ausgabe\noutput=opengl\nautolock=true\n\n[render]\naspect=true\n\n[autoexec]" + before.substring(before.indexOf("[autoexec]") + 10), saved);
		Configuration again = new Configuration();
		again.loadDataWithAutoexec(GenericTextService.getInstance(), saved, null, null);
		org.dbgl.util.UnknownAutoexecLines.keepOnRead(again.getAutoexec());
		assertEquals(saved, again.textToSave(saved, false, List.of()).replace("\r\n", "\n")); // saving twice: the same
	}

	/**
	 * Found with configurations from the internet (alpha 46): DOSBox reads "[SDL]" and "[Autoexec]" as [sdl] and [autoexec].
	 * DBGL did not: the value of "[SDL]" was not shown, and the lines of "[Autoexec]" were gone after saving.
	 */
	@Test
	public void testSectionNamesInAnyCase() throws IOException {
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[SDL]\nFullScreen=True\n[Autoexec]\nmount C \".\"\nC:\nGAME.EXE\n", null, null);
		assertEquals("True", c.getValue("sdl", "fullscreen"));
		assertEquals(1, c.getAutoexec().getMountingpoints().size());
		String written = c.toString(List.of());
		assertTrue(written, written.contains("[autoexec]") && written.contains("GAME.EXE"));
	}

	/**
	 * Found by the round trip test (alpha 46): a game on a drive mounted only by the configuration of the DOSBox version
	 * ("mount Y" there, "Y:", "cd \", "GAME.EXE" in the profile). Switched to a DOSBox version without that drive, the lines
	 * that start it were left out without a word, and switching back did not bring the game back.
	 */
	@Test
	public void testStartLinesKeptWithoutTheDriveOfTheDosboxConf() throws IOException {
		File gameDir = java.nio.file.Files.createTempDirectory("dbglgame").toFile();
		java.nio.file.Files.writeString(new File(gameDir, "GAME.EXE").toPath(), "MZ");
		Configuration dosbox = new Configuration();
		dosbox.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount Y \"" + gameDir.getPath() + "\"\n", null, null);
		List<org.dbgl.model.conf.mount.Mount> withY = dosbox.getAutoexec().getMountingpoints();
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nY:\ncd \\\nGAME.EXE\nexit\n", null, withY);
		assertEquals(new File(gameDir, "GAME.EXE").getPath(), c.getAutoexec().getMain());
		String switched = c.toString(List.of()); // written for a DOSBox version without "mount Y"
		assertTrue(switched, switched.contains("Y:") && switched.contains("GAME.EXE"));
		Configuration without = new Configuration();
		without.loadDataWithAutoexec(GenericTextService.getInstance(), switched, null, List.of());
		for (org.dbgl.model.conf.Autoexec.UnknownLine l: without.getAutoexec().getUnknownLines())
			without.getAutoexec().placeLine(l, true); // also when kept with marker lines: the start lines stay where they were
		String again = without.toString(List.of());
		assertFalse(again, again.contains("@REM"));
		Configuration back = new Configuration();
		back.loadDataWithAutoexec(GenericTextService.getInstance(), again, null, withY); // and switched back
		assertEquals(new File(gameDir, "GAME.EXE").getPath(), back.getAutoexec().getMain());
		org.apache.commons.io.FileUtils.deleteDirectory(gameDir);
	}

	/**
	 * Found by the cross test of "Check profiles" (alpha 46), all three in the reading of a configuration:
	 * a byte order mark (Notepad) hid the first section, and saving wrote an empty profile; the game was looked for in the
	 * last mount of its drive (also an overlay), DOSBox uses the first; lines to start a game on a drive that is not mounted
	 * were dropped on the next save.
	 */
	@Test
	public void testReadingFoundByCrossTest() throws IOException {
		File game = java.nio.file.Files.createTempDirectory("dbglgame").toFile(), other = java.nio.file.Files.createTempDirectory("dbglother").toFile();
		java.nio.file.Files.writeString(new File(game, "GAME.EXE").toPath(), "MZ");
		String g = "mount C \"" + game.getPath() + "\"";

		File conf = new File(game, "bom.conf");
		java.nio.file.Files.write(conf.toPath(), ("\uFEFF[sdl]\r\nfullscreen=true\r\n[autoexec]\r\n" + g + "\r\nC:\r\nGAME.EXE\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
		Configuration c = new Configuration();
		c.setFileLocation(new org.dbgl.model.FileLocation(conf.getPath()));
		String warnings = c.loadWithAutoexec(GenericTextService.getInstance(), null, null);
		assertEquals(warnings, "true", c.getValue("sdl", "fullscreen"));
		assertEquals(new File(game, "GAME.EXE").getPath(), c.getAutoexec().getMain());
		java.nio.file.Files.write(conf.toPath(), ("\u00EF\u00BB\u00BF[autoexec]\n" + g + "\nC:\nGAME.EXE\n").getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)); // as Windows-1252 reads it
		c = new Configuration();
		c.setFileLocation(new org.dbgl.model.FileLocation(conf.getPath()));
		c.loadWithAutoexec(GenericTextService.getInstance(), null, null);
		assertTrue(c.getAutoexec().getMain().endsWith("GAME.EXE"));

		for (String second: new String[] {"mount C \"" + other.getPath() + "\" -t overlay", "mount C \"" + other.getPath() + "\""}) {
			c = new Configuration();
			c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\n" + g + "\n" + second + "\nC:\nGAME.EXE\n", null, null);
			assertEquals(second, new File(game, "GAME.EXE").getPath(), c.getAutoexec().getMain());
		}
		c = new Configuration(); // unmounted first: the second one counts
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + other.getPath() + "\"\nmount -u C\n" + g + "\nC:\nGAME.EXE\n", null, null);
		assertEquals(new File(game, "GAME.EXE").getPath(), c.getAutoexec().getMain());

		c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\n" + g + "\nY:\ncd \\GAMES\nOTHER.EXE -x\nexit\n", null, null);
		org.dbgl.util.UnknownAutoexecLines.keepOnRead(c.getAutoexec());
		String written = c.toString(null);
		assertTrue(written, written.contains("Y:") && written.contains("cd \\GAMES") && written.contains("OTHER.EXE -x"));
		org.apache.commons.io.FileUtils.deleteDirectory(game);
		org.apache.commons.io.FileUtils.deleteDirectory(other);
	}

	/** GOG's CD images: game.gog (an ISO or BIN) with game.ins (a cue sheet), mounted as images and checked like .iso and .cue */
	@Test
	public void testGogImages() throws IOException {
		assertTrue(org.dbgl.util.FilesUtils.isCdImageFile("Game.GOG"));
		assertTrue(org.dbgl.util.FilesUtils.isCdImageFile("game.ins"));
		assertTrue(org.dbgl.util.FilesUtils.isCueSheet("GAME.INS"));
		assertFalse(org.dbgl.util.FilesUtils.isCueSheet("game.gog"));
		assertTrue(org.dbgl.util.FilesUtils.isDiskImage("game.gog"));
		assertTrue(org.dbgl.util.FilesUtils.isDiskImage("GAME.GAME")); // alpha 46: GOG's .game (an ISO) and .inst
		assertTrue(org.dbgl.util.FilesUtils.isCueSheet("game.inst"));
		assertTrue(org.dbgl.util.FilesUtils.isCdImageFile("Lure.game"));
		File dir = java.nio.file.Files.createTempDirectory("dbglgog").toFile();
		File gog = new File(dir, "game.gog"), ins = new File(dir, "game.ins");
		java.nio.file.Files.writeString(gog.toPath(), "x");
		java.nio.file.Files.writeString(ins.toPath(), "FILE \"game.gog\" BINARY\r\n  TRACK 01 MODE1/2352\r\nFILE \"track02.ogg\" OGG\r\n");
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount D \"" + gog.getPath() + "\" -t cdrom\nimgmount E \"" + ins.getPath() + "\" -t iso\n", null, null);
		List<org.dbgl.model.conf.mount.Mount> mounts = c.getAutoexec().getMountingpoints();
		assertEquals(2, mounts.size());
		assertTrue(mounts.get(0).toString(), mounts.get(0) instanceof org.dbgl.model.conf.mount.ImageMount); // not a folder mount
		assertTrue(mounts.get(1).toString(), mounts.get(1) instanceof org.dbgl.model.conf.mount.ImageMount);
		assertEquals(List.of("track02.ogg"), org.dbgl.util.ProfileChecks.missingCueFiles(ins));

		// an image by its options, whatever its name (GOG's "gog.game"); -size alone is also there for a folder
		File game = new File(dir, "gog.game");
		java.nio.file.Files.writeString(game.toPath(), "x");
		c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount D \"" + game.getPath() + "\" -t iso -fs iso\nmount E \"" + game.getPath() + "\" -t cdrom\nmount C \"" + dir.getPath() + "\" -size 512,127,16383,4000\nmount F \"" + dir.getPath() + "\" -t cdrom\n", null, null);
		mounts = c.getAutoexec().getMountingpoints();
		assertTrue(mounts.get(0).toString(), mounts.get(0) instanceof org.dbgl.model.conf.mount.ImageMount);
		assertTrue(mounts.get(1).toString(), mounts.get(1) instanceof org.dbgl.model.conf.mount.ImageMount);
		assertFalse(mounts.get(2).toString(), mounts.get(2) instanceof org.dbgl.model.conf.mount.ImageMount);
		assertFalse(mounts.get(3).toString(), mounts.get(3) instanceof org.dbgl.model.conf.mount.ImageMount);
		assertTrue(c.toString(null), c.toString(null).contains("mount D \"" + game.getPath() + "\" -t iso -fs iso")); // written again as it was
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/**
	 * " - " in the name of an image ("Werewolf vs. Comanche 2.0 - Comanche 2.0 (deutsch).iso"): "mount D ... -t cdrom" was read
	 * as a folder (the path was cut at " -"), and a "boot" line with such an image was not read at all and dropped on saving.
	 */
	@Test
	public void testDashInImageNames() throws IOException {
		File dir = java.nio.file.Files.createTempDirectory("dbgldash").toFile();
		File iso = new File(dir, "Werewolf vs. Comanche 2.0 - Comanche 2.0 (deutsch).iso"), img = new File(dir, "Game - Disk 1.img"), folder = new File(dir, "Ordner - mit Strich");
		java.nio.file.Files.writeString(iso.toPath(), "x");
		java.nio.file.Files.writeString(img.toPath(), "x");
		folder.mkdir();
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount D \"" + iso.getPath() + "\" -t cdrom\nmount C \"" + folder.getPath() + "\"\n", null, null);
		List<org.dbgl.model.conf.mount.Mount> mounts = c.getAutoexec().getMountingpoints();
		assertTrue(mounts.get(0).toString(), mounts.get(0) instanceof org.dbgl.model.conf.mount.ImageMount);
		assertEquals(iso.getName(), ((org.dbgl.model.conf.mount.ImageMount)mounts.get(0)).getCanonicalImgPaths()[0].getName());
		assertFalse(mounts.get(1).toString(), mounts.get(1) instanceof org.dbgl.model.conf.mount.ImageMount);
		c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nboot \"" + img.getPath() + "\" -l a\n", null, null);
		assertTrue(c.getAutoexec().isBooter());
		assertEquals(img.getPath(), c.getAutoexec().getImg(0));
		assertTrue(c.toString(null), c.toString(null).contains("boot \"" + img.getPath() + "\""));
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/**
	 * A mount that fails (its image is not there) leaves the drive free: the next line for it is the one that works. It was
	 * told as "DOSBox skips this line" (the working one), and the game looked for on the failing one.
	 */
	@Test
	public void testFailingMountLeavesDriveFree() throws IOException {
		File dir = java.nio.file.Files.createTempDirectory("dbglfail").toFile();
		File iso = new File(dir, "GAME.ISO"), game = new File(dir, "game");
		java.nio.file.Files.writeString(iso.toPath(), "x");
		game.mkdir();
		java.nio.file.Files.writeString(new File(game, "GAME.EXE").toPath(), "MZ");
		String gone = new File(dir, "gone.iso").getPath(), here = iso.getPath();
		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + new File(dir, "nothere").getPath() + "\"\nmount C \"" + game.getPath() + "\"\nmount D \"" + gone
			+ "\" -t cdrom\nmount D \"" + here + "\" -t cdrom\nmount D \"" + here + "\" -t cdrom\nC:\nGAME.EXE\n", null, null);
		org.dbgl.model.conf.Autoexec a = c.getAutoexec();
		assertEquals(new File(game, "GAME.EXE").getPath(), a.getMain()); // the C that works
		assertEquals(0, a.mountsOfDrivesMountedAlready().size()); // nothing "skipped" that works
		assertEquals(1, a.repeatedMounts().size()); // the second line with GAME.ISO
		assertEquals(2, a.deadMounts().size()); // "nothere" and gone.iso: later lines for C and D work
		assertEquals(3, a.removeRepeatedMounts());
		assertEquals(2, a.getMountingpoints().size());
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/**
	 * Cases like Death Gate: "cd \\DEATHGATE" (DOS does not find a name longer than 8.3, written again with DOSBox's short name),
	 * a path with spaces without quotes (DOSBox reads several paths), "-pr" (relative to the configuration file read last).
	 */
	@Test
	public void testDeathGateLikeCases() throws IOException {
		File dir = java.nio.file.Files.createTempDirectory("dbgldg").toFile();
		File games = new File(dir, "GAMES"), longDir = new File(games, "DEATHGATE"), shortDir = new File(games, "DGATE"), spaces = new File(dir, "Games DOS"), cds = new File(dir, "CD Images");
		longDir.mkdirs();
		shortDir.mkdirs();
		spaces.mkdirs();
		cds.mkdirs();
		java.nio.file.Files.writeString(new File(longDir, "GAME.EXE").toPath(), "MZ");
		java.nio.file.Files.writeString(new File(shortDir, "DGATE.EXE").toPath(), "MZ");
		java.nio.file.Files.writeString(new File(cds, "dgate.iso").toPath(), "x");

		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + games.getPath() + "\"\nC:\ncd \\DEATHGATE\nGAME.EXE\n", null, null);
		org.dbgl.model.conf.Autoexec a = c.getAutoexec();
		assertTrue(a.hasLongNamesWithSpaces());
		assertEquals("DEATHGATE → DEATHG~1", org.dbgl.util.ProfileChecks.longDosNames(new File(a.getMain()), a.getMountingpoints()));
		assertTrue(c.toString(null), c.toString(null).contains("cd \\DEATHG~1"));
		c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + games.getPath() + "\"\nC:\ncd \\DGATE\nDGATE.EXE\n", null, null);
		assertFalse(c.getAutoexec().hasLongNamesWithSpaces());

		assertEquals("mount C \"" + spaces.getPath() + "\"", org.dbgl.util.ProfileChecks.withQuotes("mount C " + spaces.getPath()));
		assertEquals("imgmount D \"" + new File(cds, "dgate.iso").getPath() + "\" -t iso", org.dbgl.util.ProfileChecks.withQuotes("imgmount D " + new File(cds, "dgate.iso").getPath() + " -t iso"));
		assertNull(org.dbgl.util.ProfileChecks.withQuotes("mount C " + new File(dir, "Gibt es nicht").getPath()));
		assertNull(org.dbgl.util.ProfileChecks.withQuotes("mount C \"" + spaces.getPath() + "\""));

		c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount c GAMES -pr\nmount d \"" + games.getPath() + "\" -pr\nmount e GAMES\n", null, null);
		List<org.dbgl.model.conf.mount.Mount> mounts = c.getAutoexec().getMountingpoints();
		assertTrue(mounts.get(0).toString(), org.dbgl.util.ProfileChecks.relativeToConf(mounts.get(0)));
		assertFalse(mounts.get(1).toString(), org.dbgl.util.ProfileChecks.relativeToConf(mounts.get(1))); // absolute: -pr does nothing
		assertFalse(mounts.get(2).toString(), org.dbgl.util.ProfileChecks.relativeToConf(mounts.get(2)));
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/**
	 * The lines of [autoexec] as DOSBox runs them (with DBGL's own section markers), programs a DOSBox configuration starts before
	 * every game, and programs a batch file starts that are not in its folder.
	 */
	@Test
	public void testAutoexecRunLikeDosbox() throws IOException {
		File dir = java.nio.file.Files.createTempDirectory("dbglrun").toFile();
		File conf = new File(dir, "x.conf");
		java.nio.file.Files.writeString(conf.toPath(), "\uFEFF[sdl]\r\nfullscreen=false\r\n[autoexec]\r\n@echo off\r\nrem a remark\r\n@REM START\r\nC:\r\n@REM /START\r\nmount C .\r\n[next]\r\nx=1\r\n",
			java.nio.charset.StandardCharsets.UTF_8);
		assertEquals(List.of("echo off", "REM START", "C:", "REM /START", "mount C ."), org.dbgl.util.ProfileChecks.autoexecLines(conf));

		assertTrue(org.dbgl.util.ProfileChecks.isProgramCall("C:\\TOOLS\\MENU.EXE"));
		assertTrue(org.dbgl.util.ProfileChecks.isProgramCall("ctmouse"));
		assertTrue(org.dbgl.util.ProfileChecks.isProgramCall("call C:\\DOS\\START.BAT"));
		assertTrue(org.dbgl.util.ProfileChecks.isProgramCall("lh c:\\dos\\mouse"));
		for (String not: new String[] {"echo off", "keyb gr", "set BLASTER=A220", "path=Z:\\", "cls", "mount c .", "imgmount d x.iso -t iso", "Z:\\MIXER.COM", "config -set x", "C:", "REM START"})
			assertFalse(not, org.dbgl.util.ProfileChecks.isProgramCall(not));

		java.nio.file.Files.writeString(new File(dir, "GAME.EXE").toPath(), "MZ");
		java.nio.file.Files.writeString(new File(dir, "Lange Datei.exe").toPath(), "MZ");
		File bat = new File(dir, "START.BAT");
		java.nio.file.Files.writeString(bat.toPath(), "@echo off\r\nrem x\r\nGAME.EXE -fast\r\ngame.exe\r\nLANGED~1.EXE\r\nMISSING.EXE\r\nmem\r\nif exist X.EXE X.EXE\r\ncd SUB\r\nOTHER.EXE\r\n");
		List<String[]> missing = org.dbgl.util.ProfileChecks.batMissing(bat);
		assertEquals(1, missing.size()); // OTHER.EXE comes after "cd": another folder, not checked
		assertEquals("MISSING.EXE", missing.get(0)[0]);
		// alpha 50: an installer and launcher in one (a mod of Duke Nukem 3D): what it makes itself and what it asks for before
		// is not missing; a program that is missing is told once
		java.nio.file.Files.writeString(bat.toPath(), "@echo off\r\nif exist sst_full.ins goto menu\r\ncopy sst_full.dat sst_full.exe >nul\r\nsst_full.exe\r\ndel sst_full.exe\r\n"
				+ "copy /y sst_atom.dat SST_ATOM.EXE\r\nsst_atom\r\nif not exist ump.bat goto noump\r\ncall ump.bat /tcdetect\r\n:noump\r\nren old.dat NEW.COM\r\nnew.com\r\n"
				+ "echo x >made.bat\r\ncall made.bat\r\ngone.exe\r\ngone.exe /again\r\n:menu\r\ngame.exe\r\n");
		missing = org.dbgl.util.ProfileChecks.batMissing(bat);
		assertEquals("GONE.EXE", missing.stream().map(m -> m[0]).collect(java.util.stream.Collectors.joining(",")));
		// the program that starts the game: not one for Windows, if there is one for DOS (SST_TC.EXE next to SST_TC.BAT)
		byte[] pe = new byte[0x100];
		pe[0] = 'M';
		pe[1] = 'Z';
		pe[0x3c] = (byte)0x80;
		System.arraycopy("This program cannot be run in DOS mode.".getBytes(StandardCharsets.ISO_8859_1), 0, pe, 0x4e, 39);
		pe[0x80] = 'P';
		pe[0x81] = 'E';
		File winLauncher = new File(dir, "SST_TC.EXE"), dosLauncher = new File(dir, "SST_TC.BAT"), engine = new File(dir, "DUKE3D.EXE");
		java.nio.file.Files.write(winLauncher.toPath(), pe);
		java.nio.file.Files.writeString(dosLauncher.toPath(), "duke3d.exe\r\n");
		java.nio.file.Files.writeString(engine.toPath(), "MZ");
		assertEquals("pe", org.dbgl.util.ProfileChecks.programKind(winLauncher));
		assertEquals(1, org.dbgl.util.DosGameUtils.findMostLikelyMainIndex("SST TC", List.of(winLauncher, dosLauncher, engine)));
		assertEquals(0, org.dbgl.util.DosGameUtils.findMostLikelyMainIndex("SST TC", List.of(winLauncher))); // nothing else: taken, and told as a Windows program
		// as found in a collection of games: a program is called without its ending, and it is there or not; a line of plain
		// words is no call; a setup program is known by its name (GAMESET.EXE, SETMUSE.EXE), not one for Windows or a network
		java.nio.file.Files.writeString(new File(dir, "WRMS.EXE").toPath(), "MZ");
		java.nio.file.Files.writeString(new File(dir, "U8.COM").toPath(), "MZ");
		java.nio.file.Files.writeString(bat.toPath(), "@echo off\r\nblack\r\nwrms\r\nu8 -demo\r\ncls\r\npause >nul\r\nmode co80\r\ntype read.me | more\r\nloadfix -32 WRMS.EXE\r\nmoins d'avoir\r\n"
				+ "nouveau SOUNDSET.\r\ncopy a.dat tool.exe\r\ntool\r\nif not exist extra.bat goto x\r\ncall extra\r\n:x\r\n");
		assertEquals("BLACK", org.dbgl.util.ProfileChecks.batMissing(bat).stream().map(m -> m[0]).collect(java.util.stream.Collectors.joining(",")));
		// a "goto" that is sure is followed: the first start unpacks with programs that are gone afterwards (King's Quest VI);
		// IPXNET is a command of DOSBox, SMARTDRV one of DOS that DOSBox passes over
		java.nio.file.Files.writeString(bat.toPath(), "echo off\r\nif not exist seq.exe goto continue\r\nseq.exe >nul\r\ndel seq.exe\r\nsync.exe >nul\r\n:continue\r\nsmartdrv /Q\r\nIPXNET CONNECT %1\r\nwrms\r\n"
				+ "if exist wrms.exe goto done\r\nneverrun\r\n:done\r\nif \"%1\"==\"x\" goto other\r\nmaybe\r\n:other\r\ngoto end\r\nskipped\r\n:end\r\nlast\r\ngoto continue\r\nafter\r\n");
		assertEquals("MAYBE,LAST", org.dbgl.util.ProfileChecks.batMissing(bat).stream().map(m -> m[0]).collect(java.util.stream.Collectors.joining(",")));
		java.util.function.Function<String, String> setupOf = names -> {
			List<File> fl = java.util.Arrays.stream(names.split(",")).map(n -> new File(dir, n)).toList();
			int i = org.dbgl.util.DosGameUtils.findSetupIndex(fl);
			return i < 0 ? "-": fl.get(i).getName();
		};
		assertEquals("GAMESET.EXE", setupOf.apply("C.BAT,COMANCHE.EXE,GAMESET.EXE"));
		assertEquals("SETMUSE.EXE", setupOf.apply("BWING.EXE,INSTALL.EXE,SETMUSE.EXE,XWINGCD.BAT"));
		assertEquals("SBSETUP.EXE", setupOf.apply("GAME.EXE,SBSETUP.EXE,V2INTRO.EXE"));
		assertEquals("SETUP.EXE", setupOf.apply("GAMESET.EXE,INSTALL.EXE,SETUP.EXE"));
		assertEquals("-", setupOf.apply("DEVICE.COM,DIAGNOSE.EXE,MIXERSET.EXE,WINSETUP.EXE"));
		assertEquals("-", setupOf.apply("DOOM.EXE,IPXSETUP.EXE,SERSETUP.EXE"));
		assertEquals(1, org.dbgl.util.DosGameUtils.findMostLikelyMainIndex("Comanche", List.of(new File(dir, "C.BAT"), new File(dir, "COMANCHE.EXE"), new File(dir, "GAMESET.EXE"))));
		// which program starts the game, as its owner says: WG.EXE (it has its settings in WG.CFG), WOLF3D.EXE, ACES.COM
		java.util.function.BiFunction<String, String, String> mainOf = (title, names) -> {
			List<File> fl = java.util.Arrays.stream(names.split(",")).map(n -> new File(dir, n)).toList();
			return fl.get(org.dbgl.util.DosGameUtils.findMostLikelyMainIndex(title, fl)).getName();
		};
		java.nio.file.Files.writeString(new File(dir, "WG.CFG").toPath(), "-ds271\r\n");
		assertEquals("WG.EXE", mainOf.apply("Wings of Glory", "GLORY.EXE,INSTALL.EXE,RUNTEST.EXE,SNDTEST.EXE,WG.EXE,WINGS_OF.EXE"));
		assertEquals("WOLF3D.EXE", mainOf.apply("Wolfenstein 3D", "WOLF3D.EXE,WOLFEN.EXE"));
		assertEquals("DUKE3D.EXE", mainOf.apply("Duke Nukem 3D", "COMMIT.EXE,DUKE3D.EXE,NUKEM.EXE,SETUP.EXE"));
		assertEquals("ACES.COM", mainOf.apply("Aces of the Pacific", "ACES.COM,AP.EXE,INSTALL.EXE,INTRO.EXE,PS.EXE"));
		assertEquals("COLONIZE.BAT", mainOf.apply("Colonization", "CLOSING.EXE,COLDEMO.BAT,COLONIZE.BAT,INSTALL.EXE,MAPEDIT.EXE,OPENING.EXE,VICEROY.EXE"));
		assertEquals("JP.BAT", mainOf.apply("Jurassic Park", "INSTALL.BAT,JP.BAT,UNISOUND.COM"));
		assertEquals("DARK.EXE", mainOf.apply("Star Wars: Dark Forces", "BOOTMKR.EXE,DARK.EXE,DOS4GW.EXE,IMUSE.EXE,SETUP.EXE"));
		assertEquals("HMISETUP.EXE", setupOf.apply("DOS4GW.EXE,HMISETUP.EXE,INSTALL.EXE,RAN2.BAT"));
		assertEquals("SIERRA.COM", mainOf.apply("Space Quest III", "EXISTS.COM,INSTALL.EXE,SCIV.EXE,SIERRA.COM,__INSTH.BAT"));
		assertEquals("SQ4.BAT", mainOf.apply("Space Quest IV", "INSTALL.EXE,SIERRA.EXE,SQ4.BAT"));
		assertEquals("TV.EXE", mainOf.apply("Terminal Velocity", "ARIA.COM,COMMIT.EXE,GAME.EXE,GF166.COM,INSTALL.EXE,NOSOUND.COM,SB16.COM,SETUP.EXE,TV.EXE"));
		java.nio.file.Files.writeString(new File(dir, "U7.CFG").toPath(), "x");
		assertEquals("ULTIMA7.COM", mainOf.apply("Ultima VII: The Black Gate", "ENDGAME.EXE,INSTALL.EXE,INTRO.EXE,MAINMENU.EXE,U7.BAT,U7.EXE,ULTIMA7.COM")); // not U7.EXE for its U7.CFG
		// the sound settings other games write, as found: HMI (Dynamix), the switches of Origin, Build, the batch file of Arena
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.hmiCfg("RESOURCE.CFG", " soundDrv  = ADL.DRV\r\n[SoundFX]\r\nDriver#=E015\r\nDMA=1\r\nIRQ=7\r\nPortAddress=220\r\n[Music]\r\nDriver#=A001\r\nPortAddress=330\r\n").blaster());
		assertNull(org.dbgl.util.GameHints.hmiCfg("RESOURCE.CFG", "[SoundFX]\r\nDriver#=E023\r\nDMA=1\r\nIRQ=7\r\nPortAddress=220\r\n")); // another card
		assertNull(org.dbgl.util.GameHints.hmiCfg("RESOURCE.CFG", " soundDrv  = ADL.DRV\r\n"));
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.hmiSet("HMISET.CFG", "\r\n[DIGITAL]\r\nDeviceName  = Sound Blaster AWE32          \r\nDeviceIRQ   = 7\r\nDeviceDMA   = 1\r\nDevicePort  = 0x220\r\nDeviceID    = 0xe016\r\n\r\n[MIDI]\r\nDeviceName  = MPU-401\r\nDevicePort  = 0x330\r\nDeviceID    = 0xa001\r\n").blaster());
		assertEquals("A220 I7 H5", org.dbgl.util.GameHints.hmiSet("MAX.INI", "[MODEM]\r\nmodem_irq=4\r\n[DIGITAL]\r\nDevice_Name=Sound Blaster 16/AWE32\r\nDevice_IRQ=7\r\nDevice_DMA=5\r\nDevice_Port=0x220\r\nDevice_ID=0xe018\r\n").blaster());
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.hmiSet("CONFIG.INI", "CDTransferRate=3236\r\nSoundCard=0xe016\r\nSoundPort=0x220\r\nSoundIRQ=7\r\nSoundDMA=1\r\nMusicCard=0xa001\r\nMusicPort=0x330\r\n").blaster());
		assertNull(org.dbgl.util.GameHints.hmiSet("HMISET.CFG", "[DIGITAL]\r\nDeviceIRQ = 11\r\nDeviceDMA = 1\r\nDevicePort = 0x220\r\nDeviceID = 0xe023\r\n")); // a Gravis Ultrasound
		assertNull(org.dbgl.util.GameHints.hmiSet("WIN.INI", "[windows]\r\nload=\r\nirq=5\r\n"));
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.otherCfg("FB.CFG", "*  Einstellung Flashback PC  V 1.1 \r\nSFX = 0 \r\nBLASTER = A220 I7 D1\r\nMUSIC = 2 \r\n").blaster());
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.otherCfg("SC2000.CFG", "MUSICDRIVER=A32MT32.DLL\r\nMUSICIRQ=*\r\n[Sound Effekte]\r\nSFXNAME=Sound Blaster 16\r\nSFXDRIVER=A32SBPDG.DLL\r\nSFXADDRESS=220\r\nSFXIRQ=7\r\nSFXDMA=1\r\nSFXDRQ=*\r\n").blaster());
		assertEquals("A220", org.dbgl.util.GameHints.otherCfg("SC2000.CFG", "SFXDRIVER=A32SBDG.DLL\r\nSFXADDRESS=220\r\nSFXIRQ=*\r\nSFXDMA=*\r\n").blaster());
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.otherCfg("TURRICAN.CFG", "CardName=Creative Labs SoundBlaster PRO\r\nSoundDriver=SBPRO.MSD\r\nPort=544\r\nInterrupt=7\r\nDMAChannel=1\r\n").blaster());
		assertNull(org.dbgl.util.GameHints.otherCfg("GAME.CFG", "Port=544\r\nInterrupt=7\r\n"));
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.originCfg("armada.cfg", "-w\r\n=data.tre\r\n-mg330\r\n-ds271\r\n").blaster());
		assertEquals("A240 I10 D3", org.dbgl.util.GameHints.originCfg("x.cfg", "-ds4103\n").blaster());
		assertNull(org.dbgl.util.GameHints.originCfg("WG.CFG", "#so, -ds251 means: address 220, IRQ 5, DMAchannel 1\r\n-d6271\r\n")); // a comment, and another switch
		assertEquals("sb ", org.dbgl.util.GameHints.buildCfg("BLOOD.CFG", "[Sound Setup]\r\nFXDevice = 0\r\nMusicDevice = 4\r\nBlasterInterrupt = 5\r\n").device() + " "
				+ org.dbgl.util.GameHints.buildCfg("BLOOD.CFG", "[Sound Setup]\r\nFXDevice = 0\r\nBlasterInterrupt = 5\r\n").blaster());
		assertNull(org.dbgl.util.GameHints.buildCfg("BLOOD.CFG", "[Sound Setup]\r\nFXDevice = 13\r\n"));
		assertNull(org.dbgl.util.GameHints.buildCfg("OTHER.CFG", "FXDevice = 0\r\n"));
		assertEquals("A220 I7 D1", org.dbgl.util.GameHints.switchesLine("ARENA.BAT", "A -sa:220 -si:7 -sd:1 -ma:330 -mq:2 -md:1 -ssbdig.adv -mgenmidi.adv").blaster());
		assertNull(org.dbgl.util.GameHints.switchesLine("ARENA.BAT", "A -sa:220 -si:7 -sd:1 -sgusdig.adv")); // not a Sound Blaster
		assertNull(org.dbgl.util.GameHints.switchesLine("ARENA.BAT", "rem A -sa:220 -si:5 -sd:1 -ssbdig.adv"));
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/**
	 * "Check profiles", the preview: settings compared as "[section] item=value" (a setting moved to another section is one
	 * gone, one new), [autoexec] line by line; the key to hide one message for good stays the same while its line does.
	 */
	/**
	 * A file written on Windows with umlauts (Windows-1252), read where the system uses UTF-8: saved in Windows-1252 again (read
	 * as UTF-8 before, "Ä" became U+FFFD and was saved as EF BF BD); a UTF-8 file and an ASCII file stay as they are.
	 */
	@Test
	public void testCharsetKeptOnSave() throws IOException {
		org.junit.Assume.assumeTrue(java.nio.charset.Charset.defaultCharset().equals(StandardCharsets.UTF_8));
		File dir = java.nio.file.Files.createTempDirectory("dbglcharset").toFile();
		String text = "[sdl]\r\nfullscreen=true\r\n[dosbox]\r\ncaptures=Aufnahmen \u00C4\r\n";
		java.nio.charset.Charset cp1252 = java.nio.charset.Charset.forName("windows-1252");
		Object[][] cases = {{cp1252, cp1252}, {StandardCharsets.UTF_8, null}, {StandardCharsets.US_ASCII, null}};
		for (Object[] cs: cases) {
			String content = cs[0] == StandardCharsets.US_ASCII ? text.replace("\u00C4", "A"): text;
			File conf = new File(dir, "test.conf");
			byte[] bytes = content.getBytes((java.nio.charset.Charset)cs[0]);
			java.nio.file.Files.write(conf.toPath(), bytes);
			Configuration c = new Configuration();
			c.setFileLocation(new org.dbgl.model.FileLocation(conf.getPath()));
			c.loadWithAutoexec(GenericTextService.getInstance(), null, null);
			assertEquals(cs[1], c.getCharset());
			assertEquals(content.contains("\u00C4") ? "Aufnahmen \u00C4": "Aufnahmen A", c.getValue("dosbox", "captures"));
			Configuration copy = new Configuration(c);
			assertEquals(cs[1], copy.getCharset()); // a copy (e.g. the temporary file for starting) is written the same way
			c.save(false, null);
			String saved = new String(java.nio.file.Files.readAllBytes(conf.toPath()), (java.nio.charset.Charset)cs[0]);
			assertTrue(saved, saved.contains("captures=" + (content.contains("\u00C4") ? "Aufnahmen \u00C4": "Aufnahmen A")));
			assertFalse(new String(java.nio.file.Files.readAllBytes(conf.toPath()), StandardCharsets.ISO_8859_1).contains("\u00EF\u00BF\u00BD"));
		}
		// converted on request: UTF-8
		File conf = new File(dir, "test.conf");
		java.nio.file.Files.write(conf.toPath(), text.getBytes(cp1252));
		Configuration c = new Configuration();
		c.setFileLocation(new org.dbgl.model.FileLocation(conf.getPath()));
		c.loadWithAutoexec(GenericTextService.getInstance(), null, null);
		c.setCharset(null);
		c.save(false, null);
		assertTrue(java.nio.file.Files.readString(conf.toPath(), StandardCharsets.UTF_8).contains("captures=Aufnahmen \u00C4"));
		// a character Windows-1252 does not have: the whole file in UTF-8, nothing lost
		java.nio.file.Files.write(conf.toPath(), text.getBytes(cp1252));
		c = new Configuration();
		c.setFileLocation(new org.dbgl.model.FileLocation(conf.getPath()));
		c.loadWithAutoexec(GenericTextService.getInstance(), null, null);
		c.setValue("dosbox", "captures", "\u00C4 \u0141");
		c.save(false, null);
		assertTrue(java.nio.file.Files.readString(conf.toPath(), StandardCharsets.UTF_8).contains("captures=\u00C4 \u0141"));

		// only the lines concerned: a value set in the charset of the file
		org.dbgl.util.ProfileFindings.ConfText t = org.dbgl.util.ProfileFindings.ConfText.of(new String(text.getBytes(cp1252), StandardCharsets.ISO_8859_1), cp1252);
		t.set("sdl", "output", "\u00D6");
		org.junit.Assert.assertArrayEquals(("[sdl]\r\nfullscreen=true\r\noutput=\u00D6\r\n[dosbox]\r\ncaptures=Aufnahmen \u00C4\r\n").getBytes(cp1252), t.text().getBytes(StandardCharsets.ISO_8859_1));
		t = org.dbgl.util.ProfileFindings.ConfText.of(new String(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
		t.set("sdl", "output", "\u00D6");
		assertEquals("[sdl]\r\nfullscreen=true\r\noutput=\u00D6\r\n[dosbox]\r\ncaptures=Aufnahmen \u00C4\r\n", new String(t.text().getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));

		// the comment lines writing as a whole drops: told in the preview
		List<org.dbgl.util.ProfileFindings.DiffLine> d = org.dbgl.util.ProfileFindings.diff("# mine\n[sdl]\n# fast\nfullscreen=true\n", "[sdl]\nfullscreen=true\n");
		assertEquals(List.of("-# mine", " [sdl]", "-# fast"), d.stream().map(l -> l.kind() + l.text()).toList());
	}

	@Test
	public void testFindingsDiffAndDismissKey() {
		String before = "[sblaster]\r\noplemu=fast\r\nsbtype=sb16\r\n[dos]\r\nmemsize=16\r\n\r\n[autoexec]\r\nmount C \"x\"\r\nC:\r\ncd \\DEATHGATE\r\nGAME.EXE\r\n";
		String after = "[sblaster]\r\nsbtype=sb16\r\n[dosbox]\r\nmemsize=16\r\n\r\n[autoexec]\r\nmount C \"x\"\r\nC:\r\ncd \\DEATHG~1\r\nGAME.EXE\r\n";
		List<org.dbgl.util.ProfileFindings.DiffLine> d = org.dbgl.util.ProfileFindings.diff(before, after);
		// [sblaster] stays (sbtype), [dos] is gone, [dosbox] is new
		// [autoexec]: with up to two lines around a change, so that it can be told where it is
		assertEquals(List.of(" [sblaster]", "-oplemu=fast", "-[dos]", "-memsize=16", "+[dosbox]", "+memsize=16", " [autoexec]", " mount C \"x\"", " C:", "-cd \\DEATHGATE", "+cd \\DEATHG~1",
			" GAME.EXE"), d.stream().map(l -> l.kind() + l.text()).toList());
		// far apart: the lines between left out, told once
		List<String> a = List.of("E:", "1", "2", "3", "4", "5", "6", "7"), b = List.of("1", "2", "3", "4", "5", "6", "E:", "7");
		assertEquals(List.of("-E:", " 1", " 2", " " + org.dbgl.util.ProfileFindings.GAP, " 5", " 6", "+E:", " 7"),
			org.dbgl.util.ProfileFindings.diffLines(a, b).stream().map(l -> l.kind() + l.text()).toList());
		assertTrue(org.dbgl.util.ProfileFindings.diff(before, before).isEmpty());
		// all of the file: the lines that stay too, in their place
		assertEquals(List.of(" [sblaster]", "-oplemu=fast", " sbtype=sb16", "-[dos]", "-memsize=16", "+[dosbox]", "+memsize=16", " [autoexec]", " mount C \"x\"", " C:", "-cd \\DEATHGATE",
			"+cd \\DEATHG~1", " GAME.EXE"), org.dbgl.util.ProfileFindings.diff(before, after, null, true).stream().map(l -> l.kind() + l.text()).toList());
		assertTrue(org.dbgl.util.ProfileFindings.diff(before, before.replace("\r\n\r\n", "\r\n")).isEmpty()); // empty lines do not count

		// only the lines concerned: a section left empty goes, the rest stays as it was (line ends too)
		org.dbgl.util.ProfileFindings.ConfText t = org.dbgl.util.ProfileFindings.ConfText.of(before);
		t.remove("sblaster", "oplemu");
		t.remove("dos", "memsize");
		t.set("dosbox", "memsize", "16");
		assertEquals("[sblaster]\r\nsbtype=sb16\r\n\r\n[dosbox]\r\nmemsize=16\r\n\r\n[autoexec]\r\nmount C \"x\"\r\nC:\r\ncd \\DEATHGATE\r\nGAME.EXE\r\n", t.text());
		org.junit.Assert.assertArrayEquals(new String[] {"sblaster", "oplemu"}, org.dbgl.util.ProfileFindings.setting("[sblaster] oplemu"));
		assertNull(org.dbgl.util.ProfileFindings.setting("oplemu"));
		org.junit.Assert.assertArrayEquals(new String[] {"dos", "minimum mcb free"}, org.dbgl.util.ProfileFindings.setting("[dos] minimum mcb free"));
		org.junit.Assert.assertArrayEquals(new String[] {"ide, secondary", "enable"}, org.dbgl.util.ProfileFindings.setting("[ide, secondary] enable = true"));

		String k1 = org.dbgl.util.ProfileFindings.dismissKey(null, null, "dosboxconfprogram", new Object[] {"C:\\TOOLS\\MENU.EXE"});
		assertEquals(k1, org.dbgl.util.ProfileFindings.dismissKey(null, null, "dosboxconfprogram", new Object[] {"C:\\TOOLS\\MENU.EXE"}));
		org.junit.Assert.assertNotEquals(k1, org.dbgl.util.ProfileFindings.dismissKey(null, null, "dosboxconfprogram", new Object[] {"C:\\TOOLS\\MENU.EXE /fast"}));
		org.junit.Assert.assertNotEquals(k1, org.dbgl.util.ProfileFindings.dismissKey(null, null, "batmissing", new Object[] {"C:\\TOOLS\\MENU.EXE"}));
		java.util.Set<String> keys = java.util.Set.of(k1), none = java.util.Set.of();
		assertTrue(org.dbgl.util.ProfileFindings.isDismissed(null, null, "dosboxconfprogram", new Object[] {"C:\\TOOLS\\MENU.EXE"}, keys, none));
		assertTrue(org.dbgl.util.ProfileFindings.isDismissed(null, null, "batmissing", new Object[] {"X"}, none, java.util.Set.of("batmissing")));
		assertFalse(org.dbgl.util.ProfileFindings.isDismissed(null, null, "batmissing", new Object[] {"X"}, keys, none));
	}

	/** the "cd" told when the game is on the profile's drive that DOSBox skips: "\DGATE" only for names DOS takes as they are */
	@Test
	public void testCdForHiddenDrive() {
		assertEquals("\\", org.dbgl.util.ProfileChecks.dosDir(""));
		assertEquals("\\GAMES\\DGATE", org.dbgl.util.ProfileChecks.dosDir("GAMES/DGATE/"));
		assertTrue(org.dbgl.util.ProfileChecks.isDosName("DGATE"));
		assertTrue(org.dbgl.util.ProfileChecks.isDosName("GAMES/C&C"));
		assertFalse(org.dbgl.util.ProfileChecks.isDosName("Death Gate"));
		assertFalse(org.dbgl.util.ProfileChecks.isDosName("DEATHGATE1"));
		String base = File.separator + "games" + File.separator + "GAMES";
		assertEquals("DGATE", org.dbgl.util.ProfileChecks.subPathIgnoringCase(base, base + File.separator + "DGATE"));
		assertNull(org.dbgl.util.ProfileChecks.subPathIgnoringCase(base, base + "X" + File.separator + "DGATE"));
		assertNull(org.dbgl.util.ProfileChecks.subPathIgnoringCase(base, base));
	}

	/** "Check profiles": Windows programs told from DOS programs by their header, files a cue sheet names that are missing */
	@Test
	public void testProfileChecksFiles() throws IOException {
		File dir = java.nio.file.Files.createTempDirectory("dbglchecks").toFile();
		java.util.function.BiFunction<String, byte[], File> exe = (name, sig) -> {
			byte[] b = new byte[0x100];
			b[0] = 'M';
			b[1] = 'Z';
			if (sig != null) {
				b[0x3C] = (byte)0x80;
				System.arraycopy(sig, 0, b, 0x80, Math.min(sig.length, 0x40));
				if (sig.length > 0x40) // a DOS extender's name in the DOS part
					System.arraycopy(sig, 0x40, b, 0x40, sig.length - 0x40);
			}
			File f = new File(dir, name);
			try {
				java.nio.file.Files.write(f.toPath(), b);
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
			return f;
		};
		assertNull(org.dbgl.util.ProfileChecks.programKind(exe.apply("DOS.EXE", null)));
		assertNull(org.dbgl.util.ProfileChecks.programKind(exe.apply("DOS4GW.EXE", new byte[] {'L', 'E', 0, 0}))); // DOS extender
		assertEquals("pe", org.dbgl.util.ProfileChecks.programKind(exe.apply("WIN.EXE", new byte[] {'P', 'E', 0, 0})));
		byte[] ne = new byte[0x40];
		ne[0] = 'N';
		ne[1] = 'E';
		ne[0x36] = 2; // for Windows
		assertEquals("ne", org.dbgl.util.ProfileChecks.programKind(exe.apply("WIN16.EXE", ne)));
		byte[] neDos = ne.clone();
		neDos[0x36] = 1; // OS/2 or none: a 16 bit DOS extender (Phar Lap 286, Borland RTM)
		assertNull(org.dbgl.util.ProfileChecks.programKind(exe.apply("PHAR.EXE", neDos)));
		byte[] dos16m = java.util.Arrays.copyOf(ne, 0x40 + 8); // Windows by its header, but DOS/16M in its DOS part (e.g. Ultima VIII)
		System.arraycopy("DOS/16M ".getBytes(), 0, dos16m, 0x40, 8);
		assertNull(org.dbgl.util.ProfileChecks.programKind(exe.apply("U8.EXE", dos16m)));
		byte[] wdosx = java.util.Arrays.copyOf(new byte[] {'P', 'E', 0, 0}, 0x40 + 5);
		System.arraycopy("WDOSX".getBytes(), 0, wdosx, 0x40, 5);
		assertNull(org.dbgl.util.ProfileChecks.programKind(exe.apply("WDOSX.EXE", wdosx)));

		// "dual mode" (setup programs of Westwood, Cryo): a Windows header, but the DOS part is a whole DOS program
		java.util.function.BiFunction<String, String, File> dual = (name, stubText) -> {
			byte[] b = new byte[48 * 1024];
			b[0] = 'M';
			b[1] = 'Z';
			b[4] = 80; // 80 pages of 512 bytes: 40 KB DOS program
			b[8] = 2; // header of 2 paragraphs
			System.arraycopy(stubText.getBytes(), 0, b, 0x40, stubText.length());
			int at = 41 * 1024;
			b[0x3C] = (byte)(at & 0xFF);
			b[0x3D] = (byte)(at >> 8);
			b[at] = 'N';
			b[at + 1] = 'E';
			b[at + 0x36] = 2;
			File f = new File(dir, name);
			try {
				java.nio.file.Files.write(f.toPath(), b);
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
			return f;
		};
		assertNull(org.dbgl.util.ProfileChecks.programKind(dual.apply("SETUP.EXE", "Westwood setup program")));
		assertEquals("ne", org.dbgl.util.ProfileChecks.programKind(dual.apply("WINONLY.EXE", "This program requires Microsoft Windows.")));

		// a small DOS part that starts the DOS version next to it (Lost Eden's INSTALL.EXE: 666 bytes, runs INSTDOS.EXE)
		byte[] starter = new byte[0x500];
		starter[0] = 'M';
		starter[1] = 'Z';
		starter[2] = (byte)154; // last page: 154 bytes
		starter[4] = 3; // 3 pages
		starter[8] = 32; // header of 32 paragraphs (512 bytes): 666 bytes of DOS program
		System.arraycopy("INSTDOS.EXE WINPATH=\0Cannot execute INSTDOS.EXE!".getBytes(), 0, starter, 0x300, 47);
		starter[0x3C] = 0x00;
		starter[0x3D] = 0x04; // NE header at 0x400
		starter[0x400] = 'N';
		starter[0x401] = 'E';
		starter[0x436] = 2;
		File starterFile = new File(dir, "INSTALL.EXE");
		java.nio.file.Files.write(starterFile.toPath(), starter);
		assertNull(org.dbgl.util.ProfileChecks.programKind(starterFile));
		System.arraycopy("This program requires Microsoft Windows.$".getBytes(), 0, starter, 0x300, 41); // the same size, Windows only
		java.nio.file.Files.write(starterFile.toPath(), starter);
		assertEquals("ne", org.dbgl.util.ProfileChecks.programKind(starterFile));
		File txt = new File(dir, "README.TXT");
		java.nio.file.Files.writeString(txt.toPath(), "PE".repeat(100));
		assertNull(org.dbgl.util.ProfileChecks.programKind(txt));

		File cue = new File(dir, "game.cue");
		java.nio.file.Files.writeString(cue.toPath(), "FILE \"GAME.BIN\" BINARY\r\n  TRACK 01 MODE1/2352\r\nFILE track02.wav WAVE\r\nFILE \"sub\\Track 03.ogg\" OGG\r\n");
		java.nio.file.Files.writeString(new File(dir, "game.bin").toPath(), "x"); // other case: DOSBox finds it too
		assertEquals(List.of("track02.wav", "sub\\Track 03.ogg"), org.dbgl.util.ProfileChecks.missingCueFiles(cue));
		new File(dir, "sub").mkdir();
		java.nio.file.Files.writeString(new File(dir, "sub/Track 03.ogg").toPath(), "x");
		java.nio.file.Files.writeString(new File(dir, "TRACK02.WAV").toPath(), "x");
		assertEquals(List.of(), org.dbgl.util.ProfileChecks.missingCueFiles(cue));
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/**
	 * "Check profiles", repair missing paths, read the changed configuration on top of the loaded one: every mount came twice,
	 * and once more on every repair. Now it replaces the configuration, and mount lines repeated by that are removed.
	 */
	@Test
	public void testRelocationDoesNotRepeatMounts() throws IOException {
		java.util.function.Function<List<String>, String> conf = l -> "[capture]\ncapture_dir=..\\captures\\151\n\n[autoexec]\n" + String.join("\n", l) + "\n";
		String cMount = "mount C \"games\\DGATE\"", oldCd = "mount D \"iso\\death_~1.iso\" -t cdrom", newCd = "mount D \"games\\DGATE\\iso\\DEATH_GATE.ISO\" -t cdrom";
		List<String> start = List.of(cMount, oldCd, "C:", "cd \\", "DGATE.EXE", "exit");
		java.util.Map<String, String> moves = java.util.Map.of("iso\\death_~1.iso", "games\\DGATE\\iso\\DEATH_GATE.ISO");
		File dosroot = new File(".").getAbsoluteFile();

		Configuration c = new Configuration();
		c.loadDataWithAutoexec(GenericTextService.getInstance(), conf.apply(start), null, null);
		for (int i = 0; i < 3; i++) { // repaired three times
			String updated = org.dbgl.util.PathRelocation.replaceInConfiguration(c.toString(null), moves, dosroot);
			c.replaceDataWithAutoexec(GenericTextService.getInstance(), updated, null, null);
			c.getAutoexec().removeRepeatedMounts();
		}
		String written = c.toString(null);
		assertEquals(written, 2, c.getAutoexec().getMountingpoints().size());
		assertEquals(written, 1, written.split("DEATH_GATE.ISO", -1).length - 1);
		assertFalse(written, written.contains("death_~1"));
		assertEquals(written, 1, written.split("DGATE.EXE", -1).length - 1);
		assertTrue(written, written.contains("capture_dir"));

		// a profile already spoiled that way: repaired once more, it is clean again
		List<String> spoiled = List.of(cMount, oldCd, cMount, newCd, cMount, newCd, cMount, newCd, "C:", "cd \\", "DGATE.EXE", "exit");
		Configuration s = new Configuration();
		s.loadDataWithAutoexec(GenericTextService.getInstance(), conf.apply(spoiled), null, null);
		// "Check profiles" reports them: C 3 and the new D 2 more times (removable), the new D skipped by DOSBox as the old D comes first
		assertEquals(5, s.getAutoexec().repeatedMounts().size());
		// none of the images is there in this test: no line takes drive D, so DOSBox skips none (a failing mount leaves the
		// drive free, see testFailingMountLeavesDriveFree)
		assertEquals(0, s.getAutoexec().mountsOfDrivesMountedAlready().size());
		// unmounted in between: mounting again is fine
		org.dbgl.model.conf.Autoexec u = new org.dbgl.model.conf.Autoexec();
		u.load(List.of(cMount, oldCd, "mount -u D", oldCd, "mount -u D", newCd), null, null);
		assertEquals(u.getMountingpoints().toString(), 0, u.repeatedMounts().size() + u.mountsOfDrivesMountedAlready().size());
		String updated = org.dbgl.util.PathRelocation.replaceInConfiguration(s.toString(null), moves, dosroot);
		s.replaceDataWithAutoexec(GenericTextService.getInstance(), updated, null, null);
		s.getAutoexec().removeRepeatedMounts();
		assertEquals(s.toString(null), 2, s.getAutoexec().getMountingpoints().size());
	}

	/**
	 * Writing the configuration of a DOSBox again (after an update) replaced the whole file, and with it a "mount C ..." in its
	 * [autoexec] that all profiles relied on: every profile lost its drive C and its game. The [autoexec] and the user's values
	 * are taken over now; new settings and comments come from the new file.
	 */
	@Test
	public void testRewrittenDosboxConfKeepsAutoexecAndValues() throws IOException {
		File dir = Files.createTempDirectory("dbgl-merge").toFile();
		File previous = new File(dir, "dosbox-x.conf.bak"), fresh = new File(dir, "dosbox-x.conf");
		String old = Files.readString(new File(DATA_DIR, "dosbox-x-2026.10.01.conf").toPath(), StandardCharsets.ISO_8859_1)
				.replaceFirst("(?m)^(\\s*fullscreen\\s*=\\s*).*$", "$1true")
				.replace("[autoexec]", "[autoexec]\r\nmount C \"/Volumes/Games/DOS\"\r\nimgmount D \"/Volumes/Games/CDs/game.cue\" -t iso");
		Files.writeString(previous.toPath(), old, StandardCharsets.ISO_8859_1);
		String newer = Files.readString(new File(DATA_DIR, "dosbox-x-2026.10.01.conf").toPath(), StandardCharsets.ISO_8859_1) + "\r\n[brandnew]\r\nsetting = 1\r\n";
		Files.writeString(fresh.toPath(), newer, StandardCharsets.ISO_8859_1);
		org.dbgl.util.ConfMerge.keepPrevious(previous, fresh);
		String merged = Files.readString(fresh.toPath(), StandardCharsets.ISO_8859_1);
		assertTrue(merged.contains("mount C \"/Volumes/Games/DOS\""));
		assertTrue(merged.contains("imgmount D \"/Volumes/Games/CDs/game.cue\" -t iso"));
		assertTrue(java.util.regex.Pattern.compile("(?m)^\\s*fullscreen\\s*=\\s*true\\s*$").matcher(merged).find());
		assertTrue(merged.contains("[brandnew]") && merged.contains("setting = 1"));
		assertEquals(1, java.util.regex.Pattern.compile("(?m)^\\[autoexec\\]\\s*$").matcher(merged).results().count());
		org.apache.commons.io.FileUtils.deleteQuietly(dir);
	}

	/** mount lines are written again exactly as long as they are not changed; parameters DBGL does not know are kept */
	@Test
	public void testMountLinesKeptExactly() throws Exception {
		// written exactly as read, whatever the spelling
		for (String line: new String[] {"MOUNT c games\\KEEN -freesize 1024", "mount C \"games\" -t dir", "imgmount d \"cd\\game.cue\" -t cdrom",
			"mount D \"a.iso\" \"b.iso\" -t cdrom", "mount -u d"})
			assertEquals(line, org.dbgl.model.factory.MountFactory.create(line).toString());

		// parameters DBGL does not know: read without them, kept as further parameters
		org.dbgl.model.conf.mount.Mount m = org.dbgl.model.factory.MountFactory.create("mount C \"games\\KEEN\" -ro -label KEEN");
		assertTrue(m instanceof org.dbgl.model.conf.mount.DirMount);
		assertEquals("KEEN", m.getLabel());
		assertEquals("-ro", m.getExtraOptions());
		assertEquals("mount C \"games\\KEEN\" -ro -label KEEN", m.toString());
		m = org.dbgl.model.factory.MountFactory.create("mount D \"a.iso\" \"b.iso\" -t cdrom -nosuchoption 42");
		assertTrue(m instanceof org.dbgl.model.conf.mount.ImageMount);
		assertEquals("-nosuchoption 42", m.getExtraOptions());
		m = org.dbgl.model.factory.MountFactory.create("mount E \"games\" -t hdd");
		assertEquals("-t hdd", m.getExtraOptions());

		// changed: written by DBGL, with the further parameters
		org.dbgl.model.conf.mount.DirMount d = (org.dbgl.model.conf.mount.DirMount)org.dbgl.model.factory.MountFactory.create("mount C \"games\\KEEN\" -ro -label KEEN");
		d.setLabel("KEEN2");
		String changed = d.toString();
		assertTrue(changed, changed.contains("-label KEEN2") && changed.contains("-ro"));

		// as the mount dialog does it: a new object, unchanged -> the line stays exactly
		org.dbgl.model.conf.mount.Mount previous = org.dbgl.model.factory.MountFactory.create("MOUNT c games -ro");
		org.dbgl.model.conf.mount.Mount edited = org.dbgl.model.factory.MountFactory.createDirMount("C", "games", "", "", null, null, null);
		edited.setExtraOptions("-ro");
		edited.takeOverFrom(previous);
		assertEquals("MOUNT c games -ro", edited.toString());

		// a whole profile: nothing of the [autoexec] mounts is lost
		org.dbgl.model.conf.Autoexec a = new org.dbgl.model.conf.Autoexec();
		a.load(List.of("mount C \"games\\KEEN\" -ro", "imgmount D \"cd\\game.cue\" -t iso -nosuchoption", "c:", "keen1.exe"), null, null);
		assertEquals(2, a.getMountingpoints().size());
		assertTrue(a.getUnknownLines().isEmpty());
		String written = a.toString(false, null);
		assertTrue(written, written.contains("mount C \"games\\KEEN\" -ro") && written.contains("imgmount D \"cd\\game.cue\" -t iso -nosuchoption"));
	}

	/**
	 * Warning signs with the tooltip "null": the check read configurations again while the window used the same DOSBox
	 * versions. Checks now use their own copies, and a failure while checking is never shown as a problem.
	 */
	@Test
	public void testProfileWarningsWhileDosboxVersionReloads() throws Exception {
		File dir = Files.createTempDirectory("dbgl-warnings").toFile();
		File dosboxConf = new File(dir, "dosbox.conf");
		Files.copy(new File(DATA_DIR, "dosbox-staging-0.83.0.conf").toPath(), dosboxConf.toPath());
		org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9000, "Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
			dosboxConf.getPath(), null, null, null, 0);
		dbv.resetAndLoadConfiguration();
		List<org.dbgl.model.aggregate.Profile> profiles = new java.util.ArrayList<>();
		java.util.Map<Integer, List<String>> expected = new java.util.HashMap<>();
		for (int i = 0; i < 6; i++) {
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
			p.setId(9000 + i);
			p.setConfigurationFileLocation(new File(dir, i + ".conf").getPath());
			if (i % 2 == 0)
				p.getConfiguration().setValue("sdl", "output", "overlay"); // invalid in Staging 0.83
			p.saveConfiguration();
			profiles.add(p);
			org.dbgl.util.ProfileWarnings.forget(p.getId());
			expected.put(p.getId(), org.dbgl.util.ProfileWarnings.check(p));
		}
		assertFalse(expected.get(9000).isEmpty());
		java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
		Thread window = new Thread(() -> {
			while (!stop.get()) {
				try {
					dbv.resetAndLoadConfiguration();
					dbv.getConfigurationString();
				} catch (Exception e) {
					// only the checks matter here
				}
			}
		});
		window.start();
		try {
			for (int round = 0; round < 20; round++) {
				for (org.dbgl.model.aggregate.Profile p: profiles) {
					org.dbgl.util.ProfileWarnings.forget(p.getId());
					List<String> problems = org.dbgl.util.ProfileWarnings.check(p);
					assertFalse(problems.contains("null"));
					assertEquals(expected.get(p.getId()), problems);
				}
			}
		} finally {
			stop.set(true);
			window.join();
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** the update check of the Extended Edition: version order, pre-releases (GitHub "latest" would leave them out), drafts */
	@Test
	public void testEditionUpdateCheck() {
		java.util.function.BiFunction<String, String, Integer> cmp = org.dbgl.util.EditionUpdateChecker::compare;
		assertTrue(cmp.apply("v0.101-alpha31", "0.101alpha30") > 0);
		assertTrue(cmp.apply("v0.101-alpha30", "0.101alpha30") == 0);
		assertTrue(cmp.apply("v0.101-alpha9", "0.101alpha30") < 0); // 9 < 30, not compared as text
		assertTrue(cmp.apply("v0.101-beta1", "0.101alpha30") > 0);
		assertTrue(cmp.apply("v0.101-rc1", "0.101beta5") > 0);
		assertTrue(cmp.apply("v0.101", "0.101rc2") > 0);
		assertTrue(cmp.apply("v0.101.1", "0.101") > 0);
		assertTrue(cmp.apply("v0.102-alpha1", "0.101.1") > 0);
		assertTrue(cmp.apply("0.101 alpha 31", "0.101alpha30") > 0);
		assertEquals("0.101 alpha 31", org.dbgl.util.EditionUpdateChecker.readable("v0.101-alpha31"));
		assertEquals("0.101 alpha 30", org.dbgl.util.EditionUpdateChecker.readable("0.101alpha30"));
		// alpha 48: a test build with its number, in the title of the main window; it counts as that version
		assertEquals("0.101 alpha 48 TEST 9", org.dbgl.util.EditionUpdateChecker.readable("0.101alpha48-test9"));
		assertEquals("0.101 alpha 48 test", org.dbgl.util.EditionUpdateChecker.readable("0.101alpha48-test"));
		assertEquals(0, org.dbgl.util.EditionUpdateChecker.compare("0.101alpha48-test9", "0.101alpha48"));

		String json = "[{\"tag_name\":\"v0.101-alpha32\",\"draft\":true,\"prerelease\":true,\"html_url\":\"u32\"},"
				+ "{\"tag_name\":\"v0.101-alpha31\",\"draft\":false,\"prerelease\":true,\"html_url\":\"u31\"},"
				+ "{\"tag_name\":\"v0.100-final\",\"draft\":false,\"prerelease\":false,\"html_url\":\"x\"},"
				+ "{\"tag_name\":\"v0.101-alpha30\",\"draft\":false,\"prerelease\":true,\"html_url\":\"u30\"}]";
		org.dbgl.util.EditionUpdateChecker.Release r = org.dbgl.util.EditionUpdateChecker.newest(json, "0.101alpha30", true);
		assertEquals("0.101 alpha 31", r.version()); // the draft is left out, an odd tag is skipped
		assertEquals("u31", r.url());
		assertTrue(r.prerelease());
		assertNull(org.dbgl.util.EditionUpdateChecker.newest(json, "0.101alpha30", false)); // without pre-releases: nothing newer
		assertNull(org.dbgl.util.EditionUpdateChecker.newest(json, "0.101alpha31", true));
		String withFinal = json.replace("v0.100-final", "v0.101");
		assertEquals("0.101", org.dbgl.util.EditionUpdateChecker.newest(withFinal, "0.101alpha30", false).version());
		assertEquals("0.101", org.dbgl.util.EditionUpdateChecker.newest(withFinal, "0.101alpha30", true).version());
	}

	/** alpha 49: headings shown in red, and the name suggested for an exported list of profiles */
	@Test
	public void testImportantHeadingAndListExportName() {
		assertTrue(org.dbgl.gui.dialog.DocumentDialog.important("Wichtig"));
		assertTrue(org.dbgl.gui.dialog.DocumentDialog.important("IMPORTANT: JAVA 21 IS NEEDED NOW"));
		assertTrue(org.dbgl.gui.dialog.DocumentDialog.important("  WICHTIG: JAVA 21 IST JETZT NÖTIG"));
		assertFalse(org.dbgl.gui.dialog.DocumentDialog.important("Neu"));
		assertFalse(org.dbgl.gui.dialog.DocumentDialog.important("Fixed"));
		// the changelog of this version starts with such a heading, and names the page Java 21 comes from
		// alpha 55: the new features do without that note (the packages say what they need), and name the thread on VOGONS
		for (String doc: new String[] {"changelog_de.txt", "changelog_en.txt", "whatsnew_de.txt", "whatsnew_en.txt"}) {
			String text;
			try (java.io.InputStream in = org.dbgl.gui.dialog.DocumentDialog.class.getResourceAsStream("/doc/" + doc)) {
				text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
			} catch (java.io.IOException e) {
				throw new IllegalStateException(e);
			}
			if (doc.startsWith("whatsnew")) {
				assertTrue(doc, text.contains("https://www.vogons.org/viewtopic.php?t=113077"));
				continue;
			}
			assertTrue(doc, org.dbgl.gui.dialog.DocumentDialog.blocks(text).stream().anyMatch(b -> (b.kind() != org.dbgl.gui.dialog.DocumentDialog.Kind.BULLET)
					&& (b.kind() != org.dbgl.gui.dialog.DocumentDialog.Kind.PARAGRAPH) && org.dbgl.gui.dialog.DocumentDialog.important(b.text())));
			assertTrue(doc, text.contains("https://adoptium.net/temurin/releases/?version=21"));
		}

		assertEquals("html", org.dbgl.gui.dialog.MainWindow.listExportEnding("fancy_html"));
		assertEquals("csv", org.dbgl.gui.dialog.MainWindow.listExportEnding("simple_CSV"));
		assertEquals("txt", org.dbgl.gui.dialog.MainWindow.listExportEnding("txt"));
		assertEquals("dbgllist-2026-11-04_09-05.html", org.dbgl.gui.dialog.MainWindow.listExportName("html", java.time.LocalDateTime.of(2026, 11, 4, 9, 5, 59)));
	}

	/** alpha 49: the quick search above the list: every word must be found, in the title or the other columns, in any case */
	@Test
	public void testQuickSearch() {
		String[][] games = {{"Commander Keen 4", "id Software", "Action", "1991", ""}, {"Wing Commander", "Origin", "Simulation", "1990", "Wing Commander"},
				{"Ultima VIII: Pagan", "Origin", "Role-Playing (RPG)", "1994", "Ultima"}, {"Doom", "id Software", "Action", "1993", ""}};
		List<org.dbgl.model.aggregate.Profile> all = new java.util.ArrayList<>();
		for (int i = 0; i < games.length; i++) {
			org.dbgl.model.aggregate.Profile p = new org.dbgl.model.aggregate.Profile();
			p.setId(i);
			p.setTitle(games[i][0]);
			p.setDeveloper(games[i][1]);
			p.setGenre(games[i][2]);
			p.setYear(games[i][3]);
			p.setSeries(games[i][4], 0);
			all.add(p);
		}
		java.util.function.Function<String, String> ids = s -> org.dbgl.gui.dialog.MainWindow.quickSearched(all, s).stream().map(p -> String.valueOf(p.getId())).collect(java.util.stream.Collectors.joining(","));
		assertEquals("0,1,2,3", ids.apply(""));
		assertEquals("0,1,2,3", ids.apply("   "));
		assertEquals("0,1", ids.apply("commander"));
		assertEquals("0", ids.apply("KEEN  comm"));
		assertEquals("1,2", ids.apply("origin"));
		assertEquals("2", ids.apply("origin 1994"));
		assertEquals("0,3", ids.apply("action id"));
		assertEquals("2", ids.apply("ultima")); // title and series
		assertEquals("", ids.apply("keen 1993"));
	}

	/** alpha 49: libraries replaced by a newer version are found in the lib folder; others stay */
	@Test
	public void testSupersededLibraries() {
		List<String> wanted = List.of("commons-io-2.20.0.jar", "json-20260814.jar", "gallery_1.0.0.202509131601.jar", "hsqldb-2.7.4.jar", "swtwin64.jar", "jersey-2.48.jar");
		List<String> present = List.of("commons-io-2.20.0.jar", "json-20250517.jar", "json-20260814.jar", "gallery_1.0.0.202001010000.jar", "gallery_1.0.0.202509131601.jar", "hsqldb-2.7.4.jar",
			"swtwin64.jar", "swtlin64.jar", "jersey-2.47.jar", "jersey-2.48.jar", "my-own-1.0.jar", "jsoup-1.21.2.jar", "commons-io-extra.txt", "JSON-20240303.JAR");
		assertEquals("[JSON-20240303.JAR, gallery_1.0.0.202001010000.jar, jersey-2.47.jar, json-20250517.jar]", org.dbgl.util.EditionUpdater.supersededLibraries(wanted, present).toString());
		// nothing wanted with a version: nothing to remove, whatever is there
		assertEquals("[]", org.dbgl.util.EditionUpdater.supersededLibraries(List.of("swtwin64.jar"), present).toString());
	}

	/** alpha 49: the series IGDB names goes into a profile without one; the part comes from the title */
	@Test
	public void testSeriesFromOnlineSource() {
		org.dbgl.model.WebProfile w = new org.dbgl.model.WebProfile();
		org.dbgl.util.searchengine.IgdbSearchEngine.parseDetails(w,
			new org.json.JSONObject("{\"name\":\"Space Quest III\",\"collections\":[{\"id\":5,\"name\":\"Space Quest\"}],\"franchises\":[{\"id\":9,\"name\":\"Sierra\"}]}"));
		assertEquals("Space Quest", w.getSeries());
		org.dbgl.util.searchengine.IgdbSearchEngine.parseDetails(w, new org.json.JSONObject("{\"name\":\"X\",\"franchises\":[{\"name\":\"Star Wars\"}]}"));
		assertEquals("Star Wars", w.getSeries());
		org.dbgl.util.searchengine.IgdbSearchEngine.parseDetails(w, new org.json.JSONObject("{\"name\":\"X\",\"collections\":[7]}"));
		assertEquals("", w.getSeries());

		org.dbgl.model.aggregate.Profile p = new org.dbgl.model.aggregate.Profile();
		p.adoptSeries("Space Quest", "Space Quest III: The Pirates of Pestulon");
		assertEquals("Space Quest 3", p.getSeriesLabel());
		p.adoptSeries("Other", "Other 5");
		assertEquals("Space Quest 3", p.getSeriesLabel());
		org.dbgl.model.aggregate.Profile q = new org.dbgl.model.aggregate.Profile();
		q.adoptSeries("  ", "Doom II");
		assertEquals("", q.getSeriesLabel());
		q.adoptSeries("Doom", "Doom");
		assertEquals("Doom", q.getSeriesLabel());
	}

	/** alpha 49: game series suggested from the titles */
	@Test
	public void testSeriesSuggester() {
		java.util.function.Function<String, String> parse = t -> {
			org.dbgl.util.SeriesSuggester.Parsed p = org.dbgl.util.SeriesSuggester.parse(t);
			return p.base() + "|" + p.part();
		};
		assertEquals("Commander Keen|4", parse.apply("Commander Keen 4: Secret of the Oracle"));
		assertEquals("Space Quest|3", parse.apply("Space Quest III: The Pirates of Pestulon"));
		assertEquals("King's Quest|6", parse.apply("King's Quest VI - Heir Today, Gone Tomorrow"));
		assertEquals("Commander Keen|5", parse.apply("Commander Keen Episode 5"));
		assertEquals("Doom|2", parse.apply("Doom II (v1.9) [Floppy]"));
		assertEquals("Doom|0", parse.apply("Doom"));
		assertEquals("SimCity 2000|0", parse.apply("SimCity 2000")); // not a part
		assertEquals("FIFA 96|0", parse.apply("FIFA 96"));
		assertEquals("1942|0", parse.apply("1942"));
		assertEquals("Wing Commander|0", parse.apply("Wing Commander: Privateer"));
		assertEquals("Ultima|7", parse.apply("Ultima VII"));
		assertEquals("Lemmings|0", parse.apply("Lemmings"));

		String[] titles = {"Doom", "Doom II", "Commander Keen 4: Secret of the Oracle", "Commander Keen 5", "commander keen 6", "Lemmings", "SimCity 2000", "Wing Commander: Privateer",
				"Wing Commander: Armada", "Wing Commander 2", "The Secret of Monkey Island", "Monkey Island 2: LeChuck's Revenge", "Tetris", "Tetris", "Ultima VII", "Ultima 8", "Ultima Underworld"};
		List<org.dbgl.model.aggregate.Profile> profiles = new java.util.ArrayList<>();
		for (int i = 0; i < titles.length; i++) {
			org.dbgl.model.aggregate.Profile p = new org.dbgl.model.aggregate.Profile();
			p.setId(i);
			p.setTitle(titles[i]);
			p.setSeries("", 0);
			profiles.add(p);
		}
		java.util.function.Function<List<org.dbgl.model.aggregate.Profile>, String> show = list -> org.dbgl.util.SeriesSuggester.suggest(list).stream().map(
			s -> s.series() + "=" + s.members().stream().map(m -> m.profile().getId() + ":" + m.part()).collect(java.util.stream.Collectors.joining(","))).collect(
				java.util.stream.Collectors.joining(" | "));
		// Doom is part 1; the two Tetris are duplicates, no series; the Wing Commanders without a number keep 0; Monkey Island
		// alone ("The Secret of ..." has another name) is none; a title starting with the name of a series joins it
		assertEquals("Commander Keen=2:4,3:5,4:6 | Doom=0:1,1:2 | Ultima=14:7,15:8,16:0 | Wing Commander=9:2,8:0,7:0", show.apply(profiles));

		// the number later in the title, as a word, as "2.0" or raised; the series named after a subtitle
		assertEquals("Star Wars: Rebel Assault|2", parse.apply("Star Wars: Rebel Assault II - The Hidden Empire (CD)"));
		assertEquals("Might and Magic|1", parse.apply("Might and Magic: Book One - Secret of the Inner Sanctum"));
		assertEquals("The Elder Scrolls|2", parse.apply("The Elder Scrolls: Chapter II - Daggerfall"));
		assertEquals("Comanche|2", parse.apply("Comanche 2.0"));
		assertEquals("Vision|2", parse.apply("Vision\u00b2: Aufbruch ins Weltall"));
		assertEquals("Area One|0", parse.apply("Area One")); // a number as a word only after "Book", "Part", ...
		String[] more = {"Pagan: Ultima VIII: Gold Edition", "Ultima IV: Quest of the Avatar", "Star Wars: Rebel Assault", "Star Wars: Rebel Assault II - The Hidden Empire", "Star Wars: Dark Forces",
				"Star Wars: X-Wing (CD)", "Pro Pinball: The Web", "Pro Pinball: Timeshock!", "Wing Commander", "Wing Commander II: Vengeance of the Kilrathi", "Wing Commander Academy",
				"Wing Commander: Armada", "Ishar: Legend of the Fortress", "Ishar 2: Messengers of Doom", "Red Baron", "Red Baron: Mission Builder", "Sid Meier's Civilization",
				"Sid Meier's Colonization", "Prince of Persia", "Prince of Destiny", "Master of Magic", "Master of Orion", "Jurassic Park", "Jurassic Park (CD-ROM)", "Dark Seed", "Dark Universe"};
		List<org.dbgl.model.aggregate.Profile> others = new java.util.ArrayList<>();
		for (int i = 0; i < more.length; i++) {
			org.dbgl.model.aggregate.Profile p = new org.dbgl.model.aggregate.Profile();
			p.setId(i);
			p.setTitle(more[i]);
			p.setSeries("", 0);
			others.add(p);
		}
		assertEquals("Ishar=12:1,13:2 | Pro Pinball=6:0,7:0 | Star Wars=4:0,5:0 | Star Wars: Rebel Assault=2:1,3:2 | Ultima=1:4,0:8 | Wing Commander=8:1,9:2,10:0,11:0 | Red Baron=14:0,15:0"
				+ " | Sid Meier's=16:0,17:0",
			show.apply(others));
		// sure: the first six; found by the first words alone: the last two, not ticked in the window
		assertEquals("[true, true, true, true, true, true, false, false]", org.dbgl.util.SeriesSuggester.suggest(others).stream().map(s -> s.sure()).toList().toString());

		// no numbers in the titles: the parts by year, if the years differ and the genre is shared
		String[][] dated = {{"Ravenloft: Stone Prophet", "1995", "Role-Playing (RPG)"}, {"Ravenloft: Strahd's Possession", "1994", "Role-Playing (RPG)"}, {"Star Wars: Dark Forces", "1995", "Action"},
				{"Star Wars: TIE Fighter", "1994", "Simulation"}, {"X-COM: UFO Defense", "1994", "Strategy"}, {"X-COM: Terror from the Deep", "", "Strategy"},
				{"Pro Pinball: The Web", "1995", "Simulation, Pinball"}, {"Pro Pinball: Timeshock!", "1997", "Pinball"}, {"Wizardry: A", "1990", "RPG"}, {"Wizardry: B", "1990", "RPG"}};
		List<org.dbgl.model.aggregate.Profile> datedProfiles = new java.util.ArrayList<>();
		for (int i = 0; i < dated.length; i++) {
			org.dbgl.model.aggregate.Profile p = new org.dbgl.model.aggregate.Profile();
			p.setId(i);
			p.setTitle(dated[i][0]);
			p.setYear(dated[i][1]);
			p.setGenre(dated[i][2]);
			p.setSeries("", 0);
			datedProfiles.add(p);
		}
		assertEquals("Pro Pinball=6:1,7:2 | Ravenloft=1:1,0:2 | Star Wars=2:0,3:0 | Wizardry=8:0,9:0 | X-COM=5:0,4:0", show.apply(datedProfiles));

		// a series there is takes one more part, and keeps its name; its profiles are not suggested again
		profiles.get(2).setSeries("Commander Keen", 4);
		profiles.get(3).setSeries("Commander Keen", 5);
		assertTrue(show.apply(profiles), show.apply(profiles).startsWith("Commander Keen=4:6 | Doom="));
	}

	/** alpha 48: the order of the toolbar chosen by the user, made whole against what DBGL builds */
	@Test
	public void testToolbarLayout() {
		java.util.function.Function<String, List<String>> t = org.dbgl.gui.controls.ToolbarCustomizer::tokens;
		java.util.function.BiFunction<List<String>, List<String>, String> n = (c, d) -> String.join(",", org.dbgl.gui.controls.ToolbarCustomizer.normalize(c, d));
		List<String> def = t.apply("add,edit,|,run,|,wizard,usb,>,list,tiles,|,settings");
		assertNull(t.apply(""));
		assertNull(t.apply(null));
		assertEquals("add,edit,|,run,|,wizard,usb,>,list,tiles,|,settings", n.apply(null, def));
		// moved, a line more, one less, a button into the second bar
		assertEquals("run,|,add,edit,wizard,>,usb,list,|,tiles,settings", n.apply(t.apply("run,|,add,edit,wizard,|,>,usb,list,|,tiles,settings"), def));
		// lines at the start, at the end, twice, before the second bar: gone
		assertEquals("add,|,edit,run,wizard,usb,>,list,tiles,settings", n.apply(t.apply("|,add,|,|,edit,run,wizard,usb,|,>,|,list,tiles,settings,|"), def));
		// a button of an older version left out, a new one after the one it follows as built, the second bar added if missing
		assertEquals("edit,add,run,wizard,usb,>,list,tiles,settings", n.apply(t.apply("edit,add,old,run,wizard,list,tiles,settings"), t.apply("add,edit,run,wizard,usb,>,list,tiles,settings")));
		assertEquals("usb,add,>,list", n.apply(t.apply("usb,add,>"), t.apply("add,usb,>,list")));
		assertEquals("add,usb,>,tv,list", n.apply(t.apply("add,usb,>"), t.apply("add,usb,>,tv,list")));
	}

	/** alpha 48: the changelog and "What is new" in parts for their window (headings, parts, entries, paragraphs) */
	@Test
	public void testDocumentBlocks() throws Exception {
		String doc = "DBGL Extended Edition - Changes\r\n===============\r\n\r\nBased on DBGL 0.100 beta 17\r\nby Ronald.\r\n\r\n\r\n0.101 alpha 48 (2026-11-11)\r\n------\r\n"
				+ "Fixed\r\n- Saving leaves a file\r\n  as it was.\r\n- Second & last\r\nNew\r\n- A thing:\r\n    - nested entry\r\n\r\nWHAT IS NEW\r\n-----\r\n  - indented entry\r\n    continued\r\n\r\nAll details: Help.\r\n";
		List<org.dbgl.gui.dialog.DocumentDialog.Block> b = org.dbgl.gui.dialog.DocumentDialog.blocks(doc);
		String shown = b.stream().map(x -> x.kind() + (x.level() > 0 ? "" + x.level(): "") + ":" + x.text()).collect(java.util.stream.Collectors.joining("|"));
		assertEquals("TITLE:DBGL Extended Edition - Changes|PARAGRAPH:Based on DBGL 0.100 beta 17 by Ronald.|SECTION:0.101 alpha 48 (2026-11-11)|SUB:Fixed"
				+ "|BULLET:Saving leaves a file as it was.|BULLET:Second & last|SUB:New|BULLET:A thing:|BULLET1:nested entry|SECTION:WHAT IS NEW"
				+ "|BULLET:indented entry continued|PARAGRAPH:All details: Help.", shown);
		// the real documents: every line of text ends up in a part, nothing is lost
		for (String name: new String[] {"changelog_de", "changelog_en", "whatsnew_de", "whatsnew_en", "win3guide_de", "win3guide_en", "win9xguide_de", "win9xguide_en"}) {
			String text;
			try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("doc/" + name + ".txt")) {
				text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
			}
			String joined = org.dbgl.gui.dialog.DocumentDialog.blocks(text).stream().map(org.dbgl.gui.dialog.DocumentDialog.Block::text).collect(java.util.stream.Collectors.joining(" "));
			String words = text.replaceAll("(?m)^\\s*[-=]{3,}\\s*$", "").replaceAll("(?m)^\\s*[-*] ", "").replaceAll("\\s+", " ").trim();
			assertEquals(name, words, joined.replaceAll("\\s+", " ").trim());
		}
	}

	/** alpha 60: the help: the same topics in both languages, each with a title and parts, nothing lost, no line too long */
	@Test
	public void testHelpTopics() throws Exception {
		List<String> ids = null;
		for (String language: "de en ar da el es fi fr it ko nl pl pt_BR ru sk sl sv zh zh_TW".split(" ")) {
			String text;
			try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("doc/help_" + language + ".txt")) {
				text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			}
			for (String line: text.split("\\R"))
				assertTrue(line, line.length() <= 80);
			List<org.dbgl.gui.dialog.HelpDialog.Topic> topics = org.dbgl.gui.dialog.HelpDialog.topics(text);
			assertEquals(text.lines().filter(l -> l.startsWith("[")).count(), topics.size());
			for (org.dbgl.gui.dialog.HelpDialog.Topic t: topics) {
				List<org.dbgl.gui.dialog.DocumentDialog.Block> blocks = org.dbgl.gui.dialog.DocumentDialog.blocks(t.text());
				assertEquals(t.id(), org.dbgl.gui.dialog.DocumentDialog.Kind.TITLE, blocks.get(0).kind());
				assertEquals(t.title(), blocks.get(0).text());
				assertTrue(t.id(), blocks.stream().filter(b -> b.kind() == org.dbgl.gui.dialog.DocumentDialog.Kind.SECTION).count() >= 1);
				boolean spaces = !language.startsWith("zh");
				assertEquals(t.text().replaceAll("(?m)^\\s*[-=]{3,}\\s*$", "").replaceAll("(?m)^\\s*[-*] ", "").replaceAll("\\s+", spaces ? " ": "").trim(),
					blocks.stream().map(org.dbgl.gui.dialog.DocumentDialog.Block::text).collect(java.util.stream.Collectors.joining(" ")).replaceAll("\\s+", spaces ? " ": ""));
				if (!language.equals("en"))
					assertTrue(language + ' ' + t.id(), blocks.stream().noneMatch(b -> b.kind() == org.dbgl.gui.dialog.DocumentDialog.Kind.SUB));
			}
			List<String> here = topics.stream().map(org.dbgl.gui.dialog.HelpDialog.Topic::id).toList();
			assertEquals(ids == null ? here: ids, here);
			ids = here;
		}
		// in the language of DBGL, in English where there is none (the guides of Windows, a language without a help)
		assertTrue(org.dbgl.gui.dialog.HelpDialog.topics("pt", "BR").stream().anyMatch(t -> t.title().equals("Verificar perfis")));
		assertFalse(org.dbgl.gui.dialog.HelpDialog.topics("zh", "TW").stream().map(t -> t.id() + t.title()).toList().equals(org.dbgl.gui.dialog.HelpDialog.topics("zh", "").stream().map(t -> t.id() + t.title()).toList()));
		assertEquals(java.util.Set.copyOf(org.dbgl.gui.dialog.HelpDialog.topics("en", "")), java.util.Set.copyOf(org.dbgl.gui.dialog.HelpDialog.topics("cs", null)));
		assertEquals(36, org.dbgl.gui.dialog.HelpDialog.topics("fr", "").stream().filter(t -> !t.text().isEmpty()).count());
		// what the windows ask for
		assertTrue(ids.toString(), ids.containsAll(List.of("backups", "checkprofiles", "complete", "conftakeover", "controller", "covers", "databasecleanup", "dbconf", "duplicates",
			"exodos", "extras", "knowngames", "launchbox", "launchboxexport", "portable", "replacevalues", "savegames", "scummvm", "series", "soundfiles", "stores", "switchdosbox",
			"win3drivers", "win3ini", "win3programs", "win3shared", "addgame", "profileeditor", "mounts", "settings", "dosboxversions", "templates", "steam", "startproblem")));
	}

	/** alpha 60: "Show" in the window of what is new: one target for each point in every language, each target there */
	@Test
	public void testWhatsNewTargets() throws Exception {
		java.util.Properties english = new java.util.Properties();
		List<String> topics = org.dbgl.gui.dialog.HelpDialog.topics("en", "").stream().map(org.dbgl.gui.dialog.HelpDialog.Topic::id).toList();
		for (String language: ",_de,_ar,_da,_el,_es,_fi,_fr,_it,_ko,_nl,_pl,_pt_BR,_ru,_sk,_sl,_sv,_zh,_zh_TW".split(",")) {
			java.util.Properties texts = new java.util.Properties();
			try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("i18n/MessagesBundle" + language + ".properties")) {
				texts.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
			}
			if (language.isEmpty())
				english = texts;
			assertEquals(language, org.dbgl.gui.dialog.WhatsNewDialog.TARGETS.size(), texts.getProperty("dialog.whatsnew.items").lines().filter(l -> !l.isBlank()).count());
		}
		for (String targets: org.dbgl.gui.dialog.WhatsNewDialog.TARGETS)
			for (String target: targets.split("\\|"))
				if (target.startsWith("menu:"))
					assertNotNull(target, english.getProperty(target.substring(5)));
				else if (!target.isEmpty())
					assertTrue(target, target.startsWith("help:") && topics.contains(target.substring(5)));
	}

	/** alpha 60: what the end of DOSBox means, for "Why does my game not start?" */
	@Test
	public void testStartProblems() throws Exception {
		java.util.function.BiFunction<org.dbgl.util.StartProblems.Start, String, List<String>> keys = (s, p) -> org.dbgl.util.StartProblems.causes(s, p).stream().map(org.dbgl.util.StartProblems.Cause::key).toList();
		assertEquals(List.of("endedatonce", "type"), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of("LOG: fine"), 0, 900), "GAME.EXE -x"));
		assertEquals(List.of("endedatonce"), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), 0, 900), ""));
		assertEquals(List.of(), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), 0, 900), null));
		assertEquals(List.of("inside"), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), 0, 90_000), "GAME.EXE"));
		assertEquals(List.of("missingdll"), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), -1073741515, 300), "GAME.EXE"));
		assertEquals(List.of("wrongbits"), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), -1073741701, 300), "GAME.EXE"));
		assertEquals(List.of("crash"), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), -1073741819, 60_000), "GAME.EXE"));
		assertEquals(List.of("crash"), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), 139, 60_000), null));
		assertEquals("0xC0000005", org.dbgl.util.StartProblems.readable(-1073741819));
		assertEquals("1", org.dbgl.util.StartProblems.readable(1));
		assertEquals(List.of(), keys.apply(new org.dbgl.util.StartProblems.Start("", List.of(), 1, 900), "GAME.EXE"));
		List<org.dbgl.util.StartProblems.Cause> told = org.dbgl.util.StartProblems.causes(new org.dbgl.util.StartProblems.Start("", List.of("Exit to error: DRC64:Unhandled memory reference",
			"dosbox: error while loading shared libraries: libSDL2-2.0.so.0: cannot open shared object file: No such file or directory"), 1, 900), null);
		assertEquals(List.of("DRC64:Unhandled memory reference"), told.get(0).args());
		assertEquals(List.of("libSDL2-2.0.so.0"), told.get(1).args());
		// the window could not be opened: only of a start that failed
		List<String> noWindow = List.of("ERROR: SDL: Failed to create window: no OpenGL support");
		assertEquals(List.of("nowindow"), keys.apply(new org.dbgl.util.StartProblems.Start("", noWindow, 1, 900), null));
		assertEquals(List.of("inside"), keys.apply(new org.dbgl.util.StartProblems.Start("", noWindow, 0, 900_000), null));
		// the lines worth reading, similar ones once, the harmless ones not
		assertEquals(List.of("WARNING: channel 1 unknown", "ERROR: x"), org.dbgl.util.StartProblems.strikingLines(List.of("LOG: a", "WARNING: channel 1 unknown", "WARNING: channel 2 unknown",
			"ERROR: Write 12 to rom at 34", "ERROR: x"), 12));
		// kept by profile, only the last start of each
		org.dbgl.util.StartProblems.remember(987654, new org.dbgl.util.StartProblems.Start("a", List.of(), 0, 1));
		org.dbgl.util.StartProblems.remember(987654, new org.dbgl.util.StartProblems.Start("b", List.of(), 0, 1));
		assertEquals("b", org.dbgl.util.StartProblems.last(987654).commandLine());
		assertNull(org.dbgl.util.StartProblems.last(987655));
	}

	/** alpha 48: the text of a release (Markdown) as plain text in the changelog window, problems with GitHub in words */
	@Test
	public void testEditionReleaseNotesAndProblems() throws Exception {
		org.dbgl.service.ITextService text = org.dbgl.service.TextService.getInstance();
		String md = "**DBGL Extended Edition 0.101 alpha 47** \u2013 by Ronald ([dbgl.org](https://dbgl.org), [Vogons](https://www.vogons.org/x?p=1#p1)).\r\n\r\n"
				+ "> [!WARNING]\r\n> **This is an alpha. Back up** \u2013 copy it.\r\n>\r\n> *Deutsch:* **Sichern**\r\n\r\n"
				+ "### Changes in this version (2026-11-11)\r\n**Fixed**\r\n- Saving leaves `[autoexec]` as it was; a very long line that goes on and on and on, well past the width of one hundred characters of the window\r\n"
				+ "  continued line\r\n- writes slow-&lt;date&gt;.txt\r\n\r\n<details>\r\n<summary>Earlier versions</summary>\r\n\r\n#### 0.101 alpha 46\r\n- _old_ entry\r\n</details>\r\n\r\n---\r\n```\r\nsha256  file\r\n```\r\n";
		String plain = org.dbgl.util.EditionUpdateChecker.plainNotes(md);
		for (String mark: new String[] {"**", "###", "](", "> ", "[!WARNING]", "&lt;", "<details>", "<summary>", "`", "```", "_old_", "\r"})
			assertFalse(mark + " in: " + plain, plain.contains(mark));
		assertTrue(plain, plain.replaceAll("\n(?!\n)", " ").startsWith("DBGL Extended Edition 0.101 alpha 47 \u2013 by Ronald (dbgl.org (https://dbgl.org), Vogons (https://www.vogons.org/x?p=1#p1))."));
		assertTrue(plain, plain.contains("\n\n" + text.get("dialog.main.editionupdate.notes.warning") + ":\nThis is an alpha. Back up \u2013 copy it.\n\nDeutsch: Sichern\n"));
		assertTrue(plain, plain.contains("\n\nChanges in this version (2026-11-11)\nFixed\n\u2022 Saving leaves [autoexec] as it was;"));
		assertTrue(plain, plain.contains("\n  continued line\n\u2022 writes slow-<date>.txt\n"));
		assertTrue(plain, plain.contains("Earlier versions\n\n0.101 alpha 46\n\u2022 old entry"));
		assertTrue(plain, plain.contains("    sha256  file"));
		for (String line: plain.split("\n"))
			assertTrue(line, line.length() <= 80);
		assertTrue(plain, plain.contains("\n  ")); // the wrapped part of a bullet is indented like its text
		assertEquals("", org.dbgl.util.EditionUpdateChecker.plainNotes(null));

		assertEquals(text.get("dialog.main.editionupdate.problem.offline"), org.dbgl.util.EditionUpdateChecker.describe(new java.io.IOException(new java.net.ConnectException())));
		assertEquals(text.get("dialog.main.editionupdate.problem.offline"), org.dbgl.util.EditionUpdateChecker.describe(new java.net.UnknownHostException("api.github.com")));
		assertEquals(text.get("dialog.main.editionupdate.problem.timeout"), org.dbgl.util.EditionUpdateChecker.describe(new java.net.http.HttpConnectTimeoutException("x")));
		assertEquals(text.get("dialog.main.editionupdate.problem.certificate"), org.dbgl.util.EditionUpdateChecker.describe(new javax.net.ssl.SSLHandshakeException("PKIX")));
		assertEquals(text.get("dialog.main.editionupdate.problem.checksum"), org.dbgl.util.EditionUpdateChecker.describe(new org.dbgl.util.EditionUpdater.ChecksumMismatch("SHA-256")));
		assertEquals("something else", org.dbgl.util.EditionUpdateChecker.describe(new java.io.IOException("something else")));
		assertEquals(text.get("dialog.main.editionupdate.problem.ratelimit"), org.dbgl.util.EditionUpdateChecker.httpProblem(403));
		assertTrue(org.dbgl.util.EditionUpdateChecker.httpProblem(500).contains("500"));
	}

	/** alpha 45: one-click update (files of a release, sums, safe unpacking), statistics as web page and CSV, DOSBox-X advice */
	@Test
	public void testAlpha45() throws Exception {
		String json = "[{\"tag_name\":\"v0.101-alpha46\",\"draft\":false,\"prerelease\":true,\"html_url\":\"u46\",\"assets\":["
				+ "{\"name\":\"DBGL-Extended-Edition-0.101alpha46.zip\",\"browser_download_url\":\"https://x/full.zip\"},"
				+ "{\"name\":\"dbgl-0.101alpha46-update.zip\",\"browser_download_url\":\"https://x/dbgl-0.101alpha46-update.zip\"},"
				+ "{\"name\":\"SHA256SUMS.txt\",\"browser_download_url\":\"https://x/SHA256SUMS.txt\"}]},"
				+ "{\"tag_name\":\"v0.101-alpha45\",\"draft\":false,\"prerelease\":true,\"html_url\":\"u45\"}]";
		org.dbgl.util.EditionUpdateChecker.Release r = org.dbgl.util.EditionUpdateChecker.newest(json, "0.101alpha45", true);
		assertEquals("0.101 alpha 46", r.version());
		assertTrue(r.installable());
		assertEquals("https://x/dbgl-0.101alpha46-update.zip", r.updateZip());
		assertEquals("https://x/SHA256SUMS.txt", r.sums());
		assertFalse(org.dbgl.util.EditionUpdateChecker.newest(json.replace("SHA256SUMS.txt", "other.txt"), "0.101alpha45", true).installable());

		String hash = "ab".repeat(32);
		String sums = "cd".repeat(32) + "  dbgl.jar\n" + hash + "  dbgl-0.101alpha46-update.zip\n";
		assertEquals(hash, org.dbgl.util.EditionUpdater.sumOf(sums, "dbgl-0.101alpha46-update.zip"));
		assertNull(org.dbgl.util.EditionUpdater.sumOf(sums, "missing.zip"));

		File dir = Files.createTempDirectory("dbgl-upd").toFile();
		try {
			File zip = new File(dir, "u.zip");
			try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(Files.newOutputStream(zip.toPath()))) {
				out.putNextEntry(new java.util.zip.ZipEntry("dbgl.jar"));
				out.write("jar".getBytes(StandardCharsets.UTF_8));
				out.putNextEntry(new java.util.zip.ZipEntry("plugins/i18n/MessagesBundle.properties"));
				out.write("a=b".getBytes(StandardCharsets.UTF_8));
			}
			assertEquals(List.of("dbgl.jar", "plugins/i18n/MessagesBundle.properties"), org.dbgl.util.EditionUpdater.unzip(zip, new File(dir, "files")));
			assertEquals(64, org.dbgl.util.EditionUpdater.sha256(zip).length());
			File evil = new File(dir, "evil.zip");
			try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(Files.newOutputStream(evil.toPath()))) {
				out.putNextEntry(new java.util.zip.ZipEntry("../outside.txt"));
				out.write(1);
			}
			try {
				org.dbgl.util.EditionUpdater.unzip(evil, new File(dir, "files2"));
				fail("an entry outside of the folder must be refused");
			} catch (IOException e) {
				assertFalse(new File(dir, "outside.txt").exists());
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}

		// D-Fend Reloaded import: which DOSBox wrote the .conf (DFendX can write them for DOSBox-X and Staging)
		java.util.Map<String, org.dbgl.model.entity.GenerationAwareConfigurable.Generation> gens = new java.util.LinkedHashMap<>();
		org.dbgl.model.aggregate.DosboxVersion vGen = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, "staging083", "", "", "staging083/dosbox.conf");
		gens.put("dosbox-x-2026.10.01.conf", org.dbgl.model.entity.GenerationAwareConfigurable.Generation.x_20241001);
		gens.put("dosbox-staging-0.83.0.conf", org.dbgl.model.entity.GenerationAwareConfigurable.Generation.staging_0830);
		gens.put("dosbox-staging-0.82.2.conf", org.dbgl.model.entity.GenerationAwareConfigurable.Generation.staging_0820);
		gens.put("dosbox-daum-2015.01.25.conf", org.dbgl.model.entity.GenerationAwareConfigurable.Generation.official_073);
		gens.put("dosbox-ece-r4482.conf", org.dbgl.model.entity.GenerationAwareConfigurable.Generation.official_073);
		for (java.util.Map.Entry<String, org.dbgl.model.entity.GenerationAwareConfigurable.Generation> g: gens.entrySet()) {
			File f = new File(DATA_DIR, g.getKey());
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(vGen, null);
			p.loadConfigurationData(GenericTextService.getInstance(), Files.readString(f.toPath(), StandardCharsets.ISO_8859_1), f);
			assertEquals(g.getKey(), g.getValue(), p.determineGenByConf());
		}
		String[][] partial = {{"[sdl]\nfullscreen=false\n[dosbox]\nmachine=pc98\nmemsize=16\n[cpu]\ncputype=auto\n[autoexec]\nmount c .\n", "x_20241001"},
				{"[sdl]\nfullscreen=false\n[capture]\ncapture_dir=capture\n[cpu]\ncputype=auto\n[autoexec]\nmount c .\n", "staging_0820"},
				{"[sdl]\nwindow_size=default\n[cpu]\ncputype=auto\n[autoexec]\nmount c .\n", "staging_0830"}};
		for (String[] c: partial) {
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(vGen, null);
			p.loadConfigurationData(GenericTextService.getInstance(), c[0], new File("dfendx.conf"));
			assertEquals(c[0], c[1], String.valueOf(p.determineGenByConf()));
		}

		// from the stress test: file names that are too long, or that Windows keeps for devices
		assertEquals(100, org.dbgl.util.FilesUtils.toSafeFilenameForWebImages("x".repeat(400)).length());
		assertTrue(org.dbgl.util.DosboxLog.folderOf(999901, "AUX.txt").getName().startsWith("_AUX.txt"));
		assertTrue(org.dbgl.util.DosboxLog.folderOf(999902, "CON").getName().startsWith("_CON"));
		assertEquals("Doom (999903)", org.dbgl.util.DosboxLog.folderOf(999903, "Doom").getName());

		// DOSBox-X advice from the [autoexec], for profiles too
		assertEquals("ide", org.dbgl.util.StoreGameImport.dosboxXReason("[autoexec]\nimgmount d cd.iso -t iso -ide 2m\n"));
		assertEquals("pc98", org.dbgl.util.StoreGameImport.dosboxXReason("[autoexec]\nimgmount c game.hdi\nboot -l c\n"));
		assertEquals("boot", org.dbgl.util.StoreGameImport.dosboxXReason("[autoexec]\nmount 2 win95.img -t hdd -fs none\nboot -l c\n"));
		assertNull(org.dbgl.util.StoreGameImport.dosboxXReason("[autoexec]\nmount c .\nboot disk1.img\n"));
		// alpha 56: a CD image in CHD format: only DOSBox-X mounts it (also as Staging's MOUNT ... -t cdrom); mounted like an ISO
		assertEquals("chd", org.dbgl.util.StoreGameImport.dosboxXReason("[autoexec]\nmount c .\nimgmount d \"cd\\game.chd\" -t iso\ngame\n"));
		assertEquals("chd", org.dbgl.util.StoreGameImport.dosboxXReason("[autoexec]\nmount d \"game.CHD\" -t cdrom\n"));
		assertNull(org.dbgl.util.StoreGameImport.dosboxXReason("[autoexec]\nmount c chd\ngame.chd.exe\n"));
		assertTrue(org.dbgl.util.FilesUtils.isMountableCdImage("Game.CHD"));
		assertTrue(org.dbgl.util.FilesUtils.isMountableCdImage("game.iso"));
		assertFalse(org.dbgl.util.FilesUtils.isCdImageFile("game.chd")); // DBGL does not look into it
		assertTrue(org.dbgl.util.FilesUtils.isDiskImage("game.chd"));
		assertTrue(org.dbgl.util.FilesUtils.CDI_FILTER.contains("*.chd"));

		// statistics as a web page (with bars, nothing from the internet) and as CSV
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		org.dbgl.model.aggregate.Profile a = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		a.setTitle("Tom & <Jerry>");
		org.dbgl.model.aggregate.Profile b = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		b.setTitle("Doom; \"II\"");
		List<org.dbgl.model.aggregate.Profile> profiles = List.of(a, b);
		java.util.Date now = new java.util.Date();
		String html = org.dbgl.util.ProfileReports.statisticsHtml(profiles, List.of(), GenericTextService.getInstance(), java.util.Locale.ENGLISH, now);
		assertTrue(html.startsWith("<!DOCTYPE html>"));
		assertTrue(html, html.contains("Tom &amp; &lt;Jerry&gt;") && !html.contains("<Jerry>") && !html.contains("http://") && html.trim().endsWith("</html>"));
		String text = org.dbgl.util.ProfileReports.statistics(profiles, List.of(), GenericTextService.getInstance(), java.util.Locale.ENGLISH, now);
		assertTrue(text.contains("Tom & <Jerry>"));
		// alpha 61: a long date (English, two digits for day and hour) does not touch the title, the titles stay in line
		a.setStats(new org.dbgl.model.GenericStats(new java.util.GregorianCalendar(2026, 11, 19, 23, 42).getTime(), null, null, 0));
		b.setStats(new org.dbgl.model.GenericStats(new java.util.GregorianCalendar(2026, 11, 2, 18, 48).getTime(), null, null, 0));
		List<String> dated = org.dbgl.util.ProfileReports.statistics(profiles, List.of(), GenericTextService.getInstance(), java.util.Locale.US, now).lines().filter(l -> l.startsWith("Dec ") && l.contains("PM")).toList();
		assertEquals(dated.toString(), 2, dated.size());
		assertTrue(dated.get(0), dated.get(0).endsWith("PM  Tom & <Jerry>"));
		assertEquals(dated.get(0).indexOf("Tom"), dated.get(1).indexOf("Doom"));
		String csv = org.dbgl.util.ProfileReports.statisticsCsv(profiles, List.of(), GenericTextService.getInstance(), java.util.Locale.GERMAN, now);
		assertTrue(csv.startsWith("\uFEFF"));
		assertTrue(csv, csv.contains(";\"Doom; \"\"II\"\"\"\r\n")); // ; in German (the comma is the decimal sign), the title quoted
	}

	/** alpha 46: D-Fend Reloaded profiles (.prof, real templates of D-Fend Reloaded) converted without an exported .conf */
	@Test
	public void testDFendProf() throws Exception {
		File dir = new File(DATA_DIR, "dfend");
		File dfend = new File("C:\\Games\\D-Fend Reloaded");

		org.dbgl.model.conf.Settings game = new org.dbgl.model.conf.Settings();
		game.setFileLocation(new org.dbgl.model.FileLocation(new File(dir, "game.prof").getPath()));
		game.loadDetectingCharset(GenericTextService.getInstance());
		assertEquals("Ärger im Weltall", game.getValue("ExtraInfo", "name")); // written in ANSI (Windows-1252) like D-Fend does
		org.dbgl.model.conf.dfend.DFendProfConverter.Result r = org.dbgl.model.conf.dfend.DFendProfConverter.convert(game, dfend);
		String c = r.conf();
		assertTrue(c, c.contains("[cpu]\ncore=dynamic\ncputype=auto\ncycles=45000\ncycleup=500\ncycledown=20\n"));
		assertTrue(c, c.contains("[dosbox]\nmachine=svga_s3\nmemsize=63\n"));
		assertTrue(c, c.contains("[midi]\nmpu401=intelligent\nmididevice=default\n"));
		assertTrue(c, c.contains("[gus]\ngus=true\ngusrate=22050\ngusbase=240\ngusirq=5\ngusdma=1\nultradir=C:\\ULTRASND\n"));
		assertTrue(c, c.contains("sbmixer=true") && c.contains("[dos]\nxms=true\nems=true\numb=true\n") && c.contains("fullscreen=true") && c.contains("aspect=false"));
		assertFalse(c, c.contains("keyboardlayout=default") || c.contains("DOSBoxlanguage") || c.contains("Volume"));
		String root = new File(dfend, "VirtualHD").getPath();
		assertTrue(c, c.contains("mount C \"" + root + "\"\n"));
		assertTrue(c, c.contains("imgmount D \"" + new File(new File(dfend, "VirtualHD"), "CD" + File.separator + "game.iso").getPath() + "\" -t iso\n"));
		assertTrue(c, c.contains("@REM PRE-LAUNCH\nset BLASTER=A220 I7 D1 T6\n@REM /PRE-LAUNCH\nC:\ncd \\SPACE\nSPACE.EXE -nosound\nexit\n"));
		assertTrue(r.notes().toString(), r.notes().isEmpty());

		// the whole way: a DBGL profile on DOSBox Staging 0.83, from 0.74 settings
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			new File(DATA_DIR).getAbsolutePath(), "", "", new File(DATA_DIR, "dosbox-staging-0.83.0.conf").getAbsolutePath());
		org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		p.loadConfigurationData(GenericTextService.getInstance(), c, new File("game.conf"));
		p.alterToDosboxVersionGeneration(org.dbgl.model.entity.GenerationAwareConfigurable.Generation.official_073, v083);
		assertEquals("SPACE.EXE", new File(p.getConfiguration().getAutoexec().getGameMain()).getName().toUpperCase());
		assertTrue(p.getConfigurationString(), p.getConfigurationString().contains("set BLASTER=A220 I7 D1 T6")); // D-Fend's own autoexec lines are kept

		// the templates: CGA without sound, and a booter (BootImage noted, not guessed)
		org.dbgl.model.conf.Settings cga = new org.dbgl.model.conf.Settings();
		cga.setFileLocation(new org.dbgl.model.FileLocation(new File(dir, "template-early-cga.prof").getPath()));
		cga.loadDetectingCharset(GenericTextService.getInstance());
		String cc = org.dbgl.model.conf.dfend.DFendProfConverter.convert(cga, dfend).conf();
		assertTrue(cc, cc.contains("machine=cga") && cc.contains("cycles=500") && cc.contains("sbtype=none") && cc.contains("mpu401=none") && cc.contains("joysticktype=2axis")
				&& cc.contains("xms=false"));
		org.dbgl.model.conf.Settings boot = new org.dbgl.model.conf.Settings();
		boot.setFileLocation(new org.dbgl.model.FileLocation(new File(dir, "template-boot.prof").getPath()));
		boot.loadDetectingCharset(GenericTextService.getInstance());
		assertTrue(org.dbgl.model.conf.dfend.DFendProfConverter.convert(boot, dfend).notes().contains("BootImage=2 (no image)"));
		String bootConf = org.dbgl.model.conf.dfend.DFendProfConverter.convert(boot, dfend).conf();
		assertTrue(bootConf, bootConf.contains("boot -l c\n") && !bootConf.contains("exit"));

		// real example profiles of D-Fend Reloaded
		java.util.function.Function<String, org.dbgl.model.conf.dfend.DFendProfConverter.Result> conv = name -> {
			try {
				org.dbgl.model.conf.Settings s = new org.dbgl.model.conf.Settings();
				s.setFileLocation(new org.dbgl.model.FileLocation(new File(dir, name).getPath()));
				s.loadDetectingCharset(GenericTextService.getInstance());
				return org.dbgl.model.conf.dfend.DFendProfConverter.convert(s, dfend);
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		};
		String hd = new File(dfend, "VirtualHD").getPath();
		// FreeDOS: two hard disk images with geometry on drive numbers 2 and 3, a floppy image on 0, booted from 2 (C:)
		org.dbgl.model.conf.dfend.DFendProfConverter.Result freedos = conv.apply("freedos.prof");
		String fd = freedos.conf();
		String fdboot = new File(hd, "FDBOOT").getPath();
		assertTrue(fd, fd.contains("imgmount 2 \"" + new File(fdboot, "c.img").getPath() + "\" -t hdd -size 512,63,16,30\n"));
		assertTrue(fd, fd.contains("imgmount 3 \"" + new File(fdboot, "d.img").getPath() + "\" -t hdd -size 512,63,16,30\n"));
		assertTrue(fd, fd.contains("imgmount 0 \"" + new File(fdboot, "A.IMG").getPath() + "\" -t floppy\n"));
		assertTrue(fd, fd.endsWith("boot -l c\n"));
		assertTrue(freedos.notes().toString(), freedos.notes().isEmpty());
		// 4DOS: its own PATH, a drive label; NDN: PATH with C:\NDN and C: in the autoexec
		String fourdos = conv.apply("4dos.prof").conf();
		assertTrue(fourdos, fourdos.contains("mount C \"" + hd + "\" -label test\n") && fourdos.contains("@REM PRE-LAUNCH\nset PATH=C:\\4DOS\n@REM /PRE-LAUNCH\n")
				&& fourdos.contains("cd \\4DOS\n4DOS.COM\nexit\n") && fourdos.contains("cyclesdown") == false && fourdos.contains("cycledown=500"));
		String ndn = conv.apply("ndn.prof").conf();
		assertTrue(ndn, ndn.contains("set PATH=Z:\\;C:\\NDN\nC:\n@REM /PRE-LAUNCH\nC:\ncd \\NDN\nNDN.COM\nexit\n") && ndn.contains("usescancodes=true"));
		// VGA Copy: written in ANSI with an umlaut, parameters, both D-Fend names of the cycle steps
		org.dbgl.model.conf.Settings vga = new org.dbgl.model.conf.Settings();
		vga.setFileLocation(new org.dbgl.model.FileLocation(new File(dir, "vgacopy.prof").getPath()));
		vga.loadDetectingCharset(GenericTextService.getInstance());
		assertEquals("Thomas Mönkemeier", vga.getValue("ExtraInfo", "developer"));
		String vgac = org.dbgl.model.conf.dfend.DFendProfConverter.convert(vga, dfend).conf();
		assertTrue(vgac, vgac.contains("vgacopy.exe /B\n") && vgac.contains("memsize=16") && (vgac.split("cycleup=", -1).length == 2));
		// OpenGEM and DB-Info: a .BAT as the program, and no 'exit' when D-Fend keeps DOSBox open
		assertTrue(conv.apply("opengem.prof").conf().contains("cd \\GEMAPPS\nGEM.BAT\nexit\n"));
		String dbinfo = conv.apply("dbinfo.prof").conf();
		assertTrue(dbinfo, dbinfo.contains("cd \\DB-INFO\ndb-info.bat\n") && !dbinfo.contains("exit"));
		// two CD images on D: (one line each in D-Fend) become one imgmount to swap them; the program on E:, a folder outside of D-Fend
		org.dbgl.model.conf.dfend.DFendProfConverter.Result cds = conv.apply("cdimages.prof");
		String isoDir = new File("D:\\Games\\DOS\\C&C\\iso".replace('\\', File.separatorChar)).getPath();
		assertTrue(cds.conf(), cds.conf().contains("imgmount D \"" + new File(isoDir, "GDI.iso").getPath() + "\" \"" + new File(isoDir, "NOD.iso").getPath() + "\" -t iso\n"));
		assertEquals(cds.conf(), 1, cds.conf().split("imgmount D", -1).length - 1);
		assertTrue(cds.conf(), cds.conf().contains("mount E \"" + new File("D:\\Games\\DOS\\AODCD".replace('\\', File.separatorChar)).getPath() + "\"\n")
				&& cds.conf().contains("E:\ncd \\\nAODCD.EXE\nexit\n"));
		assertTrue(cds.notes().toString(), cds.notes().isEmpty());
		// DOSBox DOS: no program, a batch file in the autoexec (labels, goto, if exist), DOSBox stays open
		String dd = conv.apply("dosboxdos.prof").conf();
		assertTrue(dd, dd.contains("@REM PRE-LAUNCH\nC:\necho.\nIf exist C:\\FREEDOS\\COMMAND.COM goto AddFreeDos\n") && dd.contains(":Next6\n@REM /PRE-LAUNCH\n")
				&& !dd.contains("exit"));
	}

	/**
	 * Which version wrote a DOSBox configuration file: a file written by the new version already is kept when DBGL corrects
	 * the version of a DOSBox at startup (e.g. DBGL 0.100 beta 17 ran Staging 0.83 under the last version it knew).
	 */
	@Test
	public void testVersionOfConf() throws IOException {
		assertEquals("0.83.0", DosboxVersionDetector.versionOfConf(new File(DATA_DIR, "dosbox-staging-0.83.0.conf")));
		assertEquals("0.82.2", DosboxVersionDetector.versionOfConf(new File(DATA_DIR, "dosbox-staging-0.82.2.conf")));
		assertEquals("2026.10.01", DosboxVersionDetector.versionOfConf(new File(DATA_DIR, "dosbox-x-2026.10.01.conf")));
		assertEquals("0.74-3", DosboxVersionDetector.versionOfConf(new File(OFFICIAL_CONF)));
		// Staging writes the first line in its language: "# Dies ist die Konfigurationsdatei für dosbox-staging (0.83.0)."
		assertEquals("0.83.0", DosboxVersionDetector.versionOfConf(new File(DATA_DIR, "dosbox-staging-0.83.0-de.conf")));
		assertNull(DosboxVersionDetector.versionOfConf(new File(DATA_DIR, "dosbox-daum-2015.01.25.conf"))); // "SVN-Daum": no version
		assertEquals("0.82.2", DosboxVersionDetector.versionOfConf(new File(DATA_DIR, "dosbox-staging-0.82.2-subset.conf"))); // "# DOSBox Staging 0.82.2 settings ..." 
		assertNull(DosboxVersionDetector.versionOfConf(new File(DATA_DIR, "does-not-exist.conf")));
		File old = Files.createTempFile("dbgl", ".conf").toFile();
		Files.writeString(old.toPath(), "# This is the configuration file for dosbox-staging (0.81.2).\n[sdl]\n");
		assertEquals("0.81.2", DosboxVersionDetector.versionOfConf(old));
		old.delete();
	}

	@Test
	public void testInvalidValues() throws IOException {
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		v083.loadConfigurationData(GenericTextService.getInstance(), Files.readString(dosboxConfFile.toPath(), StandardCharsets.UTF_8), dosboxConfFile);
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		Configuration c = profile.getConfiguration();
		c.setValue("dos", "xms", "on");
		c.setValue("dos", "ems", "true");
		c.setValue("sdl", "output", "overlay");
		c.setValue("cpu", "cpu_cycles", "40000");
		c.setValue("render", "shader", "scaler/advinterp2x"); // a shader file of Staging, not listed in the help text
		List<String[]> invalid = profile.listInvalidValues();
		assertEquals(1, invalid.size());
		assertEquals("output", invalid.get(0)[1]);
		assertEquals("overlay", invalid.get(0)[2]);
	}
	/**
	 * Found with configurations from the internet (alpha 46): a command before the game on another drive or in another folder
	 * ran in the game's folder after saving; "C:" of a profile without a game was gone; "[sdl] ; Video" lost its comment.
	 */
	@Test
	public void testLinesRunWhereTheyRan() throws IOException {
		String[][] cases = {
			{"[autoexec]\nmount c /games\nmount m /mdf\nm:\nCALL SC55.BAT\nc:\ncd game\ngame.exe\n", "M:\ncd \\\nCALL SC55.BAT\nC:\ncd \\game\n"},
			{"[autoexec]\nmount c /games\nc:\ncd util\nmouse.com\ncd \\game\ngame.exe\n", "cd \\util\nmouse.com\ncd \\game\n"},
			{"[autoexec]\nmount c /games\nc:\ncd game\n", "c:\ncd game\n"},
			// alpha 54: lines of one folder share one "cd" there and back, a line with full paths needs none
			{"[autoexec]\nmount c /games\nc:\ncd util\nmouse.com\nset X=1\nsbfix 220\ncd \\game\ngame.exe\n", "cd \\util\nmouse.com\nset X=1\nsbfix 220\ncd \\game\ngame.exe\n"},
			{"[autoexec]\nmount c /games\nc:\nC:\\SB16\\DIAGNOSE /S\nC:\\SB16\\DEVICE.COM C:\\WINDOWS\\IFSHLP.SYS\ncd game\ngame.exe\n", "cd \\game\nC:\\SB16\\DIAGNOSE /S\nC:\\SB16\\DEVICE.COM C:\\WINDOWS\\IFSHLP.SYS\ngame.exe\n"},
			{"[sdl] ; Video\nfullscreen=true\n[autoexec]\nmount c /games\n", "[sdl] ; Video\n"}};
		for (String[] c: cases) {
			String text = c[0];
			for (int round = 0; round < 3; round++) {
				Configuration conf = new Configuration();
				conf.loadDataWithAutoexec(GenericTextService.getInstance(), text, null, null);
				org.dbgl.util.UnknownAutoexecLines.keepOnRead(conf.getAutoexec()); // as a profile does after reading
				String written = ForeignLinesAccess.keep(text, conf.toString(List.of()));
				assertTrue(written, written.replace("\r\n", "\n").contains(c[1]));
				if (round > 0)
					assertEquals(text, written);
				text = written;
			}
		}
	}

	/** alpha 54: which commands do the same in every folder */
	@Test
	public void testRunsAnywhere() {
		assertTrue(org.dbgl.model.conf.Autoexec.runsAnywhere("C:\\SB16\\DEVICE.COM C:\\WINDOWS\\IFSHLP.SYS"));
		assertTrue(org.dbgl.model.conf.Autoexec.runsAnywhere("C:\\SB16\\MIXERSET /P /Q"));
		assertFalse(org.dbgl.model.conf.Autoexec.runsAnywhere("C:\\UTIL\\SB.EXE sound.cfg"));
		assertFalse(org.dbgl.model.conf.Autoexec.runsAnywhere("mouse.com"));
		assertFalse(org.dbgl.model.conf.Autoexec.runsAnywhere("C"));
	}

	private static String saved(String text) throws IOException {
		Configuration conf = new Configuration();
		conf.loadDataWithAutoexec(GenericTextService.getInstance(), text, null, null);
		org.dbgl.util.UnknownAutoexecLines.keepOnRead(conf.getAutoexec());
		return ForeignLinesAccess.keep(text, conf.toString(List.of())).replace("\r\n", "\n");
	}

	/** found by the independent review (alpha 46): each case lost or changed something on saving */
	@Test
	public void testFoundByReview() throws IOException {
		// the way back after a line that ran elsewhere follows a game changed later
		Configuration conf = new Configuration();
		conf.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount c .\nmount m util\nm:\ncall sc55.bat\nc:\ncd game\ngame.exe\n", null, null);
		org.dbgl.util.UnknownAutoexecLines.keepOnRead(conf.getAutoexec());
		conf.getAutoexec().setMain(new File("GAME2", "START.EXE").getPath());
		String w = conf.toString(List.of()).replace("\r\n", "\n");
		assertTrue(w, w.contains("call sc55.bat\nC:\ncd \\GAME2\n") && !w.contains("cd \\game\n"));
		// repeated comments all stay
		String text = "[sdl]\n# ----\nfullscreen=false\n[cpu]\n# ----\ncycles=max\n[autoexec]\n# ----\nmount c .\n";
		assertEquals(3, saved(text).split("# ----", -1).length - 1);
		// "@pause" after boot without "exit" stays
		assertTrue(saved("[autoexec]\nmount a game\nboot a:\\disk1.img\n@pause\n").contains("pause"));
		// lines after "exit" stay when "exit" is unticked
		conf = new Configuration();
		conf.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount c .\nc:\ngame.exe\nexit\necho after\n", null, null);
		org.dbgl.util.UnknownAutoexecLines.keepOnRead(conf.getAutoexec());
		conf.getAutoexec().setExit(false);
		assertTrue(conf.toString(List.of()).contains("echo after"));
		// a fix acts on the setting that counts: the last one
		org.dbgl.util.ProfileFindings.ConfText t = org.dbgl.util.ProfileFindings.ConfText.of("[sdl]\noutput=opengl\nfullscreen=true\noutput=bogus\n");
		t.remove("sdl", "output");
		assertEquals("opengl", t.get("sdl", "output"));
		// "]" in the comment after a header
		Configuration c2 = new Configuration();
		c2.loadDataWithAutoexec(GenericTextService.getInstance(), "[SDL] ; see [docs]\nfullscreen=true\n[autoexec]\n", null, null);
		assertEquals("true", c2.getValue("sdl", "fullscreen"));
		// back on a drive: in its folder; "cd \\" after the game is not where the game is
		assertTrue(saved("[autoexec]\nmount c .\nmount m util\nc:\ncd \\game\nm:\n@rem x\nc:\ngame.exe\n").contains("cd \\game\n"));
		String after = saved("[autoexec]\nmount c .\nc:\ncd game\ngame.exe\ncd \\\nexit\n");
		assertTrue(after, after.contains("cd \\game\ngame.exe\ncd \\\n"));
		// a line of the user that starts like a marker of DBGL
		assertTrue(saved("[autoexec]\n@REM STARTUP of my game\nmount c .\nc:\ngame.exe\n").contains("game.exe"));
		// "boot C:\\x.img" without a drive C: the path as written
		assertTrue(saved("[autoexec]\nboot C:\\Users\\me\\boot.img\n").contains("boot C:\\Users\\me\\boot.img"));
	}

	/** found with a real collection (alpha 46): the parameters of an earlier program went to the game */
	@Test
	public void testParametersOfTheGameOnly() throws IOException {
		Configuration conf = new Configuration();
		conf.loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nmount c .\nC:\\SB16\\DEVICE.COM C:\\WINDOWS\\IFSHLP.SYS\nC:\\WINDOWS\\SMARTDRV.EXE\n", null, null);
		assertEquals("", conf.getAutoexec().getParameters());
	}

	/** ForeignLines as Configuration.save uses it */
	private static final class ForeignLinesAccess {
		static String keep(String before, String after) {
			return org.dbgl.model.conf.ForeignLines.keep(before, after);
		}
	}

	/**
	 * Found with the shared configurations of DBConfWS (alpha 46): lines DBGL cannot give a DOS path for were lost or grew
	 * with each saving. They are written as they were read.
	 */
	@Test
	public void testStartAndBootLinesKeptAsRead() throws IOException {
		String[] cases = {
			"[autoexec]\nimgmount D \"D:\\3DFX\\bat\\Toshinden.img\" -t iso\nmount D \".\"\nD:\ncd \\\nbat.exe\nexit\n", "bat.exe",
			"[autoexec]\nmount C \"~/.dosbox/drive_c\"\nC:\ncd \\CC\nC&C.EXE\nexit\n", "cd \\CC\n",
			"[autoexec]\nmount A \"C:\\Users\\x\\Downloads\"\nboot A:\\Caveland.img\nexit\n", "boot A:\\Caveland.img"};
		for (int i = 0; i < cases.length; i += 2) {
			String text = cases[i];
			for (int round = 0; round < 3; round++) {
				Configuration c = new Configuration();
				c.loadDataWithAutoexec(GenericTextService.getInstance(), text, null, null);
				String written = c.toString(List.of()).replace("\r\n", "\n"); // on Windows written with CRLF
				assertTrue(written, written.contains(cases[i + 1]));
				if (round > 0)
					assertEquals(text, written); // the same with each saving
				text = written;
			}
		}
	}

	/**
	 * Found with configurations from the internet (alpha 46): "imgmount A disk1 disk2 -t floppy" (no image extension) was
	 * written as MOUNT for Staging 0.83 and then read as a folder. It stays IMGMOUNT; images with an extension become MOUNT.
	 */
	@Test
	public void testImagesWithoutExtensionStayImgmountForStaging083() throws IOException {
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		v083.loadConfigurationData(GenericTextService.getInstance(), Files.readString(dosboxConfFile.toPath(), StandardCharsets.UTF_8), dosboxConfFile);
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		profile.getConfiguration().loadDataWithAutoexec(GenericTextService.getInstance(), "[autoexec]\nimgmount A disk1 disk2 -t floppy\nimgmount D game.iso -t iso\n", null, null);
		profile.adaptImageMountsToDosbox();
		List<org.dbgl.model.conf.mount.Mount> mounts = profile.getConfiguration().getAutoexec().getMountingpoints();
		assertEquals("imgmount", ((org.dbgl.model.conf.mount.ImageMount)mounts.get(0)).getCommand());
		assertEquals("mount", ((org.dbgl.model.conf.mount.ImageMount)mounts.get(1)).getCommand());
	}

	/** found with configurations from the internet (alpha 46): told as invalid, and the solution removed them */
	@Test
	public void testValuesWithParametersAreValid() throws IOException {
		org.dbgl.model.aggregate.DosboxVersion v074 = DosboxVersionFactory.create("DOSBox 0.74-3", "DOSBox", "0.74-3", false, true, false, null, "official074", "", "",
			"official074/dosbox.conf");
		File dosboxConfFile = new File(System.getProperty("dbgl.officialconf"));
		v074.loadConfigurationData(GenericTextService.getInstance(), Files.readString(dosboxConfFile.toPath(), StandardCharsets.ISO_8859_1), dosboxConfFile);
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v074, null);
		Configuration c = profile.getConfiguration();
		for (String cycles: new String[] {"fixed 3000", "3000", "max 80%", "auto 3000 90% limit 50000", "max limit 60000"}) {
			c.setValue("cpu", "cycles", cycles);
			c.setValue("render", "scaler", "hq2x forced");
			c.setValue("serial", "serial1", "modem listenport:5000");
			assertEquals(cycles, 0, profile.listInvalidValues().size());
		}
		c.setValue("cpu", "cycles", "fast");
		assertEquals(1, profile.listInvalidValues().size());
	}

	@Test
	public void testSettingPlacement() {
		String[][] cases = {
			{"sblaster", "adlib pcm boost", org.dbgl.gui.abstractdialog.SettingPlacement.SOUNDBLASTER},
			{"sblaster2", "adlib pcm boost", org.dbgl.gui.abstractdialog.SettingPlacement.SOUNDBLASTER2},
			{"emu8k", "rompath", org.dbgl.gui.abstractdialog.SettingPlacement.SOUNDBLASTER},
			{"dosbox", "acpi", org.dbgl.gui.abstractdialog.SettingPlacement.MAINBOARD},
			{"dosbox", "memsizekb", org.dbgl.gui.abstractdialog.SettingPlacement.MEMORY},
			{"dosbox", "keyboard hook", org.dbgl.gui.abstractdialog.SettingPlacement.KEYBOARD},
			{"dosbox", "video debug at startup", org.dbgl.gui.abstractdialog.SettingPlacement.LOGGING},
			{"dos", "int33 max x", org.dbgl.gui.abstractdialog.SettingPlacement.MOUSE},
			{"dos", "ems frame", org.dbgl.gui.abstractdialog.SettingPlacement.MEMORY},
			{"dos", "drive z hide files", org.dbgl.gui.abstractdialog.SettingPlacement.MOUNTING},
			{"dos", "badcommandhandler", org.dbgl.gui.abstractdialog.SettingPlacement.DOS},
			{"cpu", "apmbios version", org.dbgl.gui.abstractdialog.SettingPlacement.MAINBOARD},
			{"cpu", "enable msr", org.dbgl.gui.abstractdialog.SettingPlacement.CPU},
			{"video", "vesa modelist cap", org.dbgl.gui.abstractdialog.SettingPlacement.VESA},
			{"video", "cgasnow", org.dbgl.gui.abstractdialog.SettingPlacement.CGACOMPOSITE},
			{"video", "sierra ramdac", org.dbgl.gui.abstractdialog.SettingPlacement.VIDEO},
			{"ide, secondary", "irq", org.dbgl.gui.abstractdialog.SettingPlacement.CONTROLLERS},
			{"fdc, primary", "chip", org.dbgl.gui.abstractdialog.SettingPlacement.CONTROLLERS},
			{"pc98", "pc-98 fm board irq", org.dbgl.gui.abstractdialog.SettingPlacement.PC98},
			{"midi", "fluid.reverb", org.dbgl.gui.abstractdialog.SettingPlacement.FLUIDSYNTH},
			{"midi", "mt32.engage.channel1", org.dbgl.gui.abstractdialog.SettingPlacement.MT32},
			{"midi", "roland gs sysex", org.dbgl.gui.abstractdialog.SettingPlacement.MIDI},
			{"speaker", "initial frequency", org.dbgl.gui.abstractdialog.SettingPlacement.PCSPEAKER},
			{"wss", "wssbase", org.dbgl.gui.abstractdialog.SettingPlacement.WSS},
			{"ethernet, slirp", "mtu", org.dbgl.gui.abstractdialog.SettingPlacement.NE2000},
			{"webserver", "webserver_port", org.dbgl.gui.abstractdialog.SettingPlacement.NETWORK},
			{"soundcanvas", "soundcanvas_filter", org.dbgl.gui.abstractdialog.SettingPlacement.MIDI},
			{"log", "int21", org.dbgl.gui.abstractdialog.SettingPlacement.LOGGING}};
		for (String[] c: cases)
			assertEquals(c[0] + "/" + c[1], c[2], org.dbgl.gui.abstractdialog.SettingPlacement.pageFor(c[0], c[1]));
		assertNull(org.dbgl.gui.abstractdialog.SettingPlacement.pageFor("sdl", "forcesquarecorner")); // decided by where the [sdl] fields are
	}
	@Test
	public void testSettingSummaryAndPlacementOfOtherFamilies() {
		assertEquals("Amount of memory DOSBox has in megabytes.", org.dbgl.gui.abstractdialog.SettingPlacement.summary("Amount of memory DOSBox has in megabytes.\n  This value is best left at its default.", 90));
		assertEquals("", org.dbgl.gui.abstractdialog.SettingPlacement.summary(null, 90));
		String longText = "This is a very long description without any full stop that goes on and on about the setting and what it does";
		String sum = org.dbgl.gui.abstractdialog.SettingPlacement.summary(longText, 40);
		assertTrue(sum, sum.endsWith("\u2026") && (sum.length() <= 41));
		// sections of DOSBox ECE, Daum and SVN builds
		assertEquals(org.dbgl.gui.abstractdialog.SettingPlacement.VOODOO, org.dbgl.gui.abstractdialog.SettingPlacement.pageFor("glide", "glide"));
		assertEquals(org.dbgl.gui.abstractdialog.SettingPlacement.VOODOO, org.dbgl.gui.abstractdialog.SettingPlacement.pageFor("pci", "voodoo"));
		assertEquals(org.dbgl.gui.abstractdialog.SettingPlacement.NE2000, org.dbgl.gui.abstractdialog.SettingPlacement.pageFor("ne2000", "nicirq"));
		assertEquals(org.dbgl.gui.abstractdialog.SettingPlacement.PRINTER, org.dbgl.gui.abstractdialog.SettingPlacement.pageFor("printer", "dpi"));
		assertEquals(org.dbgl.gui.abstractdialog.SettingPlacement.MODEM, org.dbgl.gui.abstractdialog.SettingPlacement.pageFor("serial", "serial1"));
	}

	@Test
	public void testPathRelocation() {
		String sep = File.separator;
		String oldPath = sep + "old" + sep + "Games" + sep + "Doom";
		String newPath = sep + "new" + sep + "stuff" + sep + "Games" + sep + "Doom";
		String[] prefixes = org.dbgl.util.PathRelocation.changedPrefixes(oldPath, newPath);
		assertEquals(sep + "old", prefixes[0]);
		assertEquals(sep + "new" + sep + "stuff", prefixes[1]);
		assertEquals(sep + "new" + sep + "stuff" + sep + "Games" + sep + "Keen", org.dbgl.util.PathRelocation.relocate(sep + "old" + sep + "Games" + sep + "Keen", prefixes[0], prefixes[1]));
		assertNull(org.dbgl.util.PathRelocation.relocate(sep + "older" + sep + "Games", prefixes[0], prefixes[1]));

		File dosroot = new File(sep + "dbgl" + sep + "dosroot");
		String conf = "[autoexec]\nmount C \"" + sep + "old" + sep + "Games" + sep + "Doom\"\nmount D \"games" + sep + "Keen\"\nimgmount E \"" + sep + "old" + sep + "Games" + sep + "Doomed.iso\" -t iso\n";
		java.util.Map<String, String> moves = new java.util.LinkedHashMap<>();
		moves.put(sep + "old" + sep + "Games" + sep + "Doom", sep + "new" + sep + "Games" + sep + "Doom");
		moves.put(dosroot + sep + "games" + sep + "Keen", dosroot + sep + "dos" + sep + "Keen");
		String result = org.dbgl.util.PathRelocation.replaceInConfiguration(conf, moves, dosroot);
		assertTrue(result, result.contains("mount C \"" + sep + "new" + sep + "Games" + sep + "Doom\""));
		assertTrue(result, result.contains("mount D \"dos" + sep + "Keen\""));
		assertTrue(result, result.contains(sep + "old" + sep + "Games" + sep + "Doomed.iso")); // a different file, untouched
	}

	/** alpha 61: DOSBox-X for Linux as an AppImage in a ZIP */
	@Test
	public void testDosboxXAppImage() throws Exception {
		List<String[]> files = new java.util.ArrayList<>();
		for (String n: new String[] {"dosbox-x-hx-dos-2027.01.01.zip", "dosbox-x-macosx-x86_64-2027.01.01.zip", "dosbox-x-mingw32_lowend-2027.01.01-portable.zip", "dosbox-x_2027.01.01_amd64.AppImage.zip"})
			files.add(new String[] {n, n});
		assertEquals("dosbox-x_2027.01.01_amd64.AppImage.zip", org.dbgl.util.DosboxInstaller.chooseAsset(files, false, true, false)[1]);
		assertNull(org.dbgl.util.DosboxInstaller.chooseAsset(files, false, true, true)); // Linux on ARM
		assertNull(org.dbgl.util.DosboxInstaller.chooseAsset(files, false, false, false)); // macOS
		assertEquals(1, org.dbgl.util.DosboxInstaller.candidates(files, true, false, false).size()); // Windows: not the AppImage

		assertEquals("2027.01.01", org.dbgl.util.AppImages.dosboxXVersion("dosbox-x_2027.01.01_amd64.AppImage"));
		assertNull(org.dbgl.util.AppImages.dosboxXVersion("dosbox-x_20270101nightly_amd64.AppImage"));
		assertNull(org.dbgl.util.AppImages.dosboxXVersion("DBGL_2027.01.01_x86_64.AppImage"));

		File dir = Files.createTempDirectory("dbgl-appimage").toFile();
		File zip = new File(dir, "build.zip"), target = new File(dir, "out");
		try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(Files.newOutputStream(zip.toPath()))) {
			out.putNextEntry(new java.util.zip.ZipEntry("instructions_appimage.md"));
			out.write(1);
			out.putNextEntry(new java.util.zip.ZipEntry("dosbox-x_2027.01.01_amd64.AppImage"));
			out.write(new byte[] {0x7f, 'E', 'L', 'F'});
		}
		org.dbgl.util.DosboxInstaller.unpack(zip, target, false);
		File exe = org.dbgl.util.DosboxInstaller.findExecutable(target, org.dbgl.util.DosboxInstaller.executableNames("DOSBox-X"));
		assertEquals("dosbox-x_2027.01.01_amd64.AppImage", exe.getName());
		assertTrue(exe.canExecute());
		assertNull(org.dbgl.util.DosboxInstaller.findExecutable(target, org.dbgl.util.DosboxInstaller.executableNames("DOSBox Staging")));
		assertEquals("DOSBox-X 2027.01.01", org.dbgl.util.DosboxVersionDetector.detect(exe, target, false).toString());
		org.apache.commons.io.FileUtils.deleteDirectory(dir);

		// without FUSE it unpacks itself; nothing of this for other programs
		java.lang.reflect.Method prepare = org.dbgl.util.AppImages.class.getDeclaredMethod("prepare", String.class, java.util.Map.class, boolean.class);
		prepare.setAccessible(true);
		java.util.Map<String, String> env = new java.util.HashMap<>();
		prepare.invoke(null, "/opt/dosbox-x", env, false);
		prepare.invoke(null, "/opt/dosbox-x_2027.01.01_amd64.AppImage", env, true);
		assertTrue(env.isEmpty());
		prepare.invoke(null, "/opt/dosbox-x_2027.01.01_amd64.AppImage", env, false);
		assertEquals("1", env.get("APPIMAGE_EXTRACT_AND_RUN"));
	}

	@Test
	public void testDosboxUpdateCheckerParsing() {
		assertEquals("0.83.0", org.dbgl.util.DosboxUpdateChecker.versionOfTag(SettingsService.STAGING_DOSBOX_FAM.title_, "v0.83.0"));
		assertEquals("2026.10.01", org.dbgl.util.DosboxUpdateChecker.versionOfTag(SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "dosbox-x-v2026.10.01"));
		// alpha 61: the normal edition of DOSBox-X, not the one marked as latest (first in the list); with its files for Windows
		String asset = "{\"name\":\"dosbox-x-vsbuild-win64-%s-portable.zip\",\"browser_download_url\":\"u\",\"digest\":\"\"}", tag = "{\"tag_name\":\"dosbox-x-v%s\",\"html_url\":\"p\",\"assets\":[%s]}";
		java.time.Instant now = java.time.Instant.parse("2027-01-01T12:00:00Z");
		String ai = String.format(tag, "2027.01.01-ai", String.format(asset, "2027.01.01")), free = String.format(tag, "2027.01.01-osfree", String.format(asset, "2027.01.01"));
		String old = String.format(tag, "2026.12.01", String.format(asset, "2026.12.01"));
		org.json.JSONArray uploading = new org.json.JSONArray("[" + ai + "," + free + "," + String.format(tag, "2027.01.01", "") + "," + old + "]");
		assertEquals("2026.12.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(uploading, "", true, false, false, now).version());
		assertEquals("2027.01.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(uploading, "", false, false, false, now).version());
		org.json.JSONArray complete = new org.json.JSONArray("[" + ai + "," + old + "," + String.format(tag, "2027.01.01", String.format(asset, "2027.01.01")) + "]");
		assertEquals("2027.01.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(complete, "", true, false, false, now).version());
		assertNull(org.dbgl.util.DosboxUpdateChecker.newestDosboxX(new org.json.JSONArray("[" + ai + "]"), "", true, false, false, now));
		// while the files are being added: the one for old computers and the one for ARM came first
		String part = "{\"name\":\"dosbox-x-mingw32_lowend-2027.01.01-portable.zip\"},{\"name\":\"dosbox-x-vsbuild-arm32-2027.01.01-portable.zip\"},{\"name\":\"dosbox-x_2027.01.01_amd64.AppImage.zip\"}";
		org.json.JSONArray partly = new org.json.JSONArray("[" + String.format(tag, "2027.01.01", part) + "," + old + "]");
		partly.getJSONObject(0).put("published_at", "2027-01-01T08:00:00Z");
		assertEquals("2026.12.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(partly, "", true, false, false, now).version());
		assertEquals("2027.01.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(partly, "", false, false, false, now).version());
		assertEquals("2027.01.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(partly, "", false, true, false, now).version()); // Linux: its AppImage is there
		org.json.JSONArray next = new org.json.JSONArray("[" + String.format(tag, "2027.02.01", "") + "," + partly.getJSONObject(0) + "]");
		next.getJSONObject(0).put("published_at", "2027-02-01T08:00:00Z");
		java.time.Instant then = java.time.Instant.parse("2027-02-01T12:00:00Z");
		assertEquals("2027.01.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(next, "", false, true, false, then).version());
		assertEquals("2027.02.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(next, "", false, true, false, then.plus(java.time.Duration.ofDays(4))).version());
		assertEquals("2027.01.01", org.dbgl.util.DosboxUpdateChecker.newestDosboxX(partly, "", true, false, false, now.plus(java.time.Duration.ofDays(4))).version());
		assertTrue(org.dbgl.util.DosboxUpdateChecker.compareVersions("0.83.1", "0.83.0") > 0);
		assertTrue(org.dbgl.util.DosboxUpdateChecker.compareVersions("0.84", "0.83.9") > 0);
		assertEquals(0, org.dbgl.util.DosboxUpdateChecker.compareVersions("0.83.0", "0.83"));
		assertTrue(org.dbgl.util.DosboxUpdateChecker.compareVersions("2026.05.02", "2026.10.01") < 0);
		assertEquals("", org.dbgl.model.ProfileStats.formatPlayTime(0));
		assertEquals("1:01", org.dbgl.model.ProfileStats.formatPlayTime(3660));
		assertEquals("0:05", org.dbgl.model.ProfileStats.formatPlayTime(300));
	}
	@Test
	public void testStatusWindowSettingLinks() {
		assertEquals("cpu_cycles", org.dbgl.gui.DosboxStatusWindow.settingIn("2026-11-01 12:00:00.000 | CONFIG: Invalid [color=light-green]'cpu_cycles'[reset] setting: [color=white]'fast'[reset];"));
		assertEquals("glshader", org.dbgl.gui.DosboxStatusWindow.settingIn("Deprecated 'glshader' setting: 'sharp'; using 'interpolation/sharp'"));
		assertEquals("aspect", org.dbgl.gui.DosboxStatusWindow.settingIn("Deprecated setting 'aspect'"));
		assertEquals("output", org.dbgl.gui.DosboxStatusWindow.settingIn("\"overlay\" is not a valid value for variable: output."));
		assertEquals("foo bar", org.dbgl.gui.DosboxStatusWindow.settingIn("CONFIG: Unknown option foo bar."));
		assertNull(org.dbgl.gui.DosboxStatusWindow.settingIn("DOSBox Staging 0.83.0 started"));
	}

	@Test
	public void testAutoBackupDue() {
		java.time.LocalDate today = java.time.LocalDate.of(2026, 11, 1);
		assertFalse(org.dbgl.service.BackupService.isAutoBackupDue("never", "", today));
		assertTrue(org.dbgl.service.BackupService.isAutoBackupDue("daily", "", today));
		assertFalse(org.dbgl.service.BackupService.isAutoBackupDue("daily", "2026-11-01", today));
		assertTrue(org.dbgl.service.BackupService.isAutoBackupDue("daily", "2026-10-31", today));
		assertFalse(org.dbgl.service.BackupService.isAutoBackupDue("weekly", "2026-10-28", today));
		assertTrue(org.dbgl.service.BackupService.isAutoBackupDue("weekly", "2026-10-25", today));
		assertTrue(org.dbgl.service.BackupService.isAutoBackupDue("weekly", "garbage", today));
	}

	@Test
	public void testPresetsAndConfImport() throws IOException {
		assertEquals("a_b_c", org.dbgl.util.Presets.safeName(" a/b:c "));
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		v083.loadConfigurationData(GenericTextService.getInstance(), Files.readString(dosboxConfFile.toPath(), StandardCharsets.UTF_8), dosboxConfFile);
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		profile.setTitle("Import");
		String conf = "[sdl]\nfullscreen = on\noutput = opengl\n\n[cpu]\ncpu_cycles = 12000\n[dosbox]\nmemsize = 32\nnotasetting = 1\n[autoexec]\nmount c .\n";
		org.dbgl.util.ProfileReports.ImportPlan plan = org.dbgl.util.ProfileReports.planImport(profile, conf);
		// output=opengl is the default already, so it does not change anything
		assertEquals(3, plan.count());
		assertEquals("12000", plan.values().get("cpu").get("cpu_cycles"));
		assertEquals(List.of("[dosbox] notasetting=1"), plan.unknown());
		org.dbgl.util.ProfileReports.applyImport(profile, plan);
		assertEquals("32", profile.getConfiguration().getValue("dosbox", "memsize"));

		org.dbgl.model.aggregate.Profile other = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		other.setTitle("Other");
		String report = org.dbgl.util.ProfileReports.compare(profile, other, GenericTextService.getInstance());
		assertTrue(report, report.contains("[dosbox] memsize") && report.contains("[cpu] cpu_cycles") && !report.contains("[sdl] output"));
	}
	@Test
	public void testStagingExecutableScan() throws IOException {
		File exe = File.createTempFile("dbgl-staging-", ".exe");
		exe.deleteOnExit();
		// Staging also contains "DOSBox-X" (a CD-ROM name) and dates; it must not be taken for DOSBox-X
		Files.write(exe.toPath(), "MZ..DOSBox Staging version %s | DOSBox-X Virtual CD-ROM | 2024.03.01 | 0.83.0 (7b400) |".getBytes(StandardCharsets.ISO_8859_1));
		DosboxVersionDetector.Result r = DosboxVersionDetector.detect(exe, null, false);
		assertEquals(SettingsService.STAGING_DOSBOX_FAM.title_, r.family_);
		assertEquals("0.83.0", r.version_);
		Files.write(exe.toPath(), "MZ..DOSBox version 0.74-3 |".getBytes(StandardCharsets.ISO_8859_1));
		assertNull(DosboxVersionDetector.detect(exe, null, false)); // not run, so unknown
	}

	@Test
	public void testClassicExecutableScan() throws IOException {
		File exe = File.createTempFile("dbgl-classic-", ".exe");
		exe.deleteOnExit();
		String[][] cases = {
			{"MZ..DOSBox ECE r4482 compiled..\0mapper-ECE.map\0", SettingsService.ECE_DOSBOX_FAM.title_, "r4482"},
			{"MZ..DOSBox version %s\0mapper-SVN-Daum.map\0", SettingsService.DAUM_DOSBOX_FAM.title_, "2015.01.25"},
			{"MZ..DOSBox version %s\0mapper-SVN.map\0", SettingsService.SVN_DOSBOX_FAM.title_, "r4494"},
			{"MZ..DOSBox version %s\0mapper-0.74-3.map\0", SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-3"}};
		for (String[] c: cases) {
			Files.write(exe.toPath(), c[0].getBytes(StandardCharsets.ISO_8859_1));
			DosboxVersionDetector.Result r = DosboxVersionDetector.detect(exe, null, false);
			assertEquals(c[0], c[1], r.family_);
			assertEquals(c[0], c[2], r.version_);
		}
		Files.write(exe.toPath(), "MZ..some other program\0mapper-0.74-3.map\0".getBytes(StandardCharsets.ISO_8859_1));
		assertNull(DosboxVersionDetector.detect(exe, null, false));
	}

	@Test
	public void testPageTreeCacheFormat() {
		java.util.Map<String, List<String[]>> extras = new java.util.HashMap<>();
		extras.put("dialog.template.tab.vesa", List.of(new String[] {"dosbox", "allow tty vesa modes"}, new String[] {"dosbox", "vesa lfb base scanline adjust"}));
		org.dbgl.gui.abstractdialog.PageTreeCache.Info info = new org.dbgl.gui.abstractdialog.PageTreeCache.Info(new java.util.LinkedHashSet<>(List.of("dialog.template.tab.cpu", "dialog.template.tab.vesa")), extras);
		String text = org.dbgl.gui.abstractdialog.PageTreeCache.serialize("key|1", info);
		org.dbgl.gui.abstractdialog.PageTreeCache.Info back = org.dbgl.gui.abstractdialog.PageTreeCache.deserialize("key|1", text);
		assertEquals(info.shownPages(), back.shownPages());
		assertEquals(2, back.extrasByPage().get("dialog.template.tab.vesa").size());
		assertEquals("allow tty vesa modes", back.extrasByPage().get("dialog.template.tab.vesa").get(0)[1]);
		assertNull(org.dbgl.gui.abstractdialog.PageTreeCache.deserialize("key|2", text)); // written for another key
		assertNull(org.dbgl.gui.abstractdialog.PageTreeCache.deserialize("key|1", text + "garbage\n"));
	}

	@Test
	public void testPagesKnownWithoutDosboxVersion() {
		// alpha 55: a profile without a DOSBox version has nothing to prepare beforehand
		assertTrue(org.dbgl.gui.abstractdialog.EditConfigurableDialog.pagesKnown(org.dbgl.gui.dialog.EditSingleProfileDialog.class, null));
	}

	@Test
	public void testPlacementOfDaumAndEceSettings() throws IOException {
		String[][] cases = {
			{"dosbox", "allow 32bpp vesa modes", org.dbgl.gui.abstractdialog.SettingPlacement.VESA},
			{"dosbox", "vesa lfb base scanline adjust", org.dbgl.gui.abstractdialog.SettingPlacement.VESA},
			{"dosbox", "cgasnow", org.dbgl.gui.abstractdialog.SettingPlacement.CGACOMPOSITE},
			{"dosbox", "sierra ramdac lock 565", org.dbgl.gui.abstractdialog.SettingPlacement.VIDEO},
			{"dosbox", "shell environment size", org.dbgl.gui.abstractdialog.SettingPlacement.DOS},
			{"glide", "lfb", org.dbgl.gui.abstractdialog.SettingPlacement.VOODOO},
			{"log", "vgagfx", org.dbgl.gui.abstractdialog.SettingPlacement.LOGGING}};
		for (String[] c: cases)
			assertEquals(c[0] + "/" + c[1], c[2], org.dbgl.gui.abstractdialog.SettingPlacement.pageFor(c[0], c[1]));
		// the real configuration files of both builds load, with the help texts for the tooltips of the additional fields
		for (String[] f: new String[][] {{"dosbox-daum-2015.01.25.conf", "DOSBox Daum", "2015.01.25", "sierra ramdac"}, {"dosbox-ece-r4482.conf", "DOSBox ECE", "r4482", "fmstrength"}}) {
			org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create(f[1] + " " + f[2], f[1], f[2], false, true, false, null, "x", "", "", "x/dosbox.conf");
			File conf = new File(DATA_DIR, f[0]);
			v.loadConfigurationData(GenericTextService.getInstance(), Files.readString(conf.toPath(), StandardCharsets.UTF_8), conf);
			assertTrue(f[0], v.getConfiguration().getSectionNames().length >= 14);
			assertTrue(f[0] + " " + f[3], v.getConfValueOptions() != null);
		}
	}

	@Test
	public void testDosboxInstallerAssetChoice() throws Exception {
		List<String[]> staging = List.of(new String[] {"dosbox-staging-windows-x64-v0.83.0.zip", "a"}, new String[] {"dosbox-staging-windows-x64-v0.83.0-setup.exe", "b"},
			new String[] {"dosbox-staging-linux-x86_64-v0.83.0.tar.xz", "c"}, new String[] {"dosbox-staging-macOS-universal-v0.83.0.dmg", "d"},
			new String[] {"dosbox-staging-v0.83.0-source.tar.xz", "e"}, new String[] {"dosbox-staging-windows-arm64-v0.83.0.zip", "f"});
		assertEquals("a", org.dbgl.util.DosboxInstaller.chooseAsset(staging, true, false, false)[1]);
		assertEquals("f", org.dbgl.util.DosboxInstaller.chooseAsset(staging, true, false, true)[1]);
		assertEquals("c", org.dbgl.util.DosboxInstaller.chooseAsset(staging, false, true, false)[1]);
		assertNull(org.dbgl.util.DosboxInstaller.chooseAsset(staging, false, false, false)); // macOS: only a disk image
		List<String[]> x = List.of(new String[] {"dosbox-x-mingw-win64-20261001153012.zip", "m"}, new String[] {"dosbox-x-vsbuild-win64-20261001153012.zip", "v"},
			new String[] {"dosbox-x-vsbuild-win32-20261001153012.zip", "w"}, new String[] {"dosbox-x-macosx-x86_64-20261001153012.zip", "o"});
		assertEquals("v", org.dbgl.util.DosboxInstaller.chooseAsset(x, true, false, false)[1]);
		assertNull(org.dbgl.util.DosboxInstaller.chooseAsset(x, false, true, false));
		// alpha 55: the files of DOSBox-X 2026.12.01: Windows on ARM gets the Visual Studio build for ARM64 (no "win" in its name),
		// Windows on x64 the one of 64 bits as before and never one for ARM
		List<String[]> x1201 = new java.util.ArrayList<>();
		for (String n: new String[] {"dosbox-x-hx-dos-2026.12.01.zip", "dosbox-x-macosx-arm64-2026.12.01.zip", "dosbox-x-macosx-x86_64-2026.12.01.zip", "dosbox-x-mingw32-2026.12.01-portable.zip",
				"dosbox-x-mingw32_lowend-2026.12.01-portable.zip", "dosbox-x-mingw32_lowend9x-2026.12.01-portable.zip", "dosbox-x-mingw64-2026.12.01-portable.zip",
				"dosbox-x-vsbuild-arm32-2026.12.01-portable.zip", "dosbox-x-vsbuild-arm64-2026.12.01-portable.zip", "dosbox-x-vsbuild-win32-2026.12.01-portable.zip",
				"dosbox-x-vsbuild-win64-2026.12.01-portable.zip", "dosbox-x-windows-2026.12.01-setup.exe", "dosbox-x-winXP-2026.12.01-portable.zip", "dosbox-x-winXP-2026.12.01-setup.exe"})
			x1201.add(new String[] {n, n});
		assertEquals("dosbox-x-vsbuild-win64-2026.12.01-portable.zip", org.dbgl.util.DosboxInstaller.chooseAsset(x1201, true, false, false)[1]);
		assertEquals("dosbox-x-vsbuild-arm64-2026.12.01-portable.zip", org.dbgl.util.DosboxInstaller.chooseAsset(x1201, true, false, true)[1]);
		assertNull(org.dbgl.util.DosboxInstaller.chooseAsset(x1201, false, true, false));
		assertTrue(org.dbgl.util.DosboxInstaller.candidates(x1201, true, false, false).stream().noneMatch(c -> c[0].contains("arm") || c[0].contains("macosx") || c[0].contains("hx-dos")));
		assertEquals(List.of("dosbox-x-vsbuild-arm64-2026.12.01-portable.zip", "dosbox-x-vsbuild-arm32-2026.12.01-portable.zip"),
			org.dbgl.util.DosboxInstaller.candidates(x1201, true, false, true).stream().map(c -> c[0]).toList());
		// TEST32: the names of DOSBox-X 2026.08.31: MinGW without "win" in the name, offered after the Visual Studio build of 64 bits
		List<String[]> x2 = List.of(new String[] {"dosbox-x-mingw32-2026.08.31-portable.zip", "m32"}, new String[] {"dosbox-x-mingw32_lowend-2026.08.31-portable.zip", "low"},
			new String[] {"dosbox-x-mingw32_lowend9x-2026.08.31-portable.zip", "9x"}, new String[] {"dosbox-x-mingw64-2026.08.31-portable.zip", "m64"},
			new String[] {"dosbox-x-vsbuild-arm64-2026.08.31-portable.zip", "arm"}, new String[] {"dosbox-x-vsbuild-win32-2026.08.31-portable.zip", "v32"},
			new String[] {"dosbox-x-vsbuild-win64-2026.08.31-portable.zip", "v64"}, new String[] {"dosbox-x-macosx-x86_64-2026.08.31.zip", "mac"});
		List<String> order = org.dbgl.util.DosboxInstaller.candidates(x2, true, false, false).stream().map(a -> a[1]).toList();
		assertEquals(List.of("v64", "m64"), order.subList(0, 2));
		assertTrue(order.indexOf("m32") < order.indexOf("low"));
		assertFalse(order.contains("arm") || order.contains("mac"));
		assertEquals("mingw", org.dbgl.util.DosboxInstaller.buildKind("dosbox-x-mingw64-2026.08.31-portable.zip"));
		// TEST33: the name proposed for the folder: by build, and a free one when it is there with files
		org.dbgl.util.DosboxUpdateChecker.Release rx = new org.dbgl.util.DosboxUpdateChecker.Release("DOSBox-X", "2026.08.31", "u", List.of());
		assertEquals("dosbox-x-2026.08.31", org.dbgl.gui.controls.DosboxDownload.defaultFolderName(rx, "dosbox-x-vsbuild-win64-2026.08.31-portable.zip"));
		assertEquals("dosbox-x-2026.08.31-mingw", org.dbgl.gui.controls.DosboxDownload.defaultFolderName(rx, "dosbox-x-mingw64-2026.08.31-portable.zip"));
		assertEquals("dosbox-x-2026.08.31-mingw-lowend-32bit", org.dbgl.gui.controls.DosboxDownload.defaultFolderName(rx, "dosbox-x-mingw32_lowend-2026.08.31-portable.zip"));
		File base = Files.createTempDirectory("dbgl-dlname").toFile();
		assertEquals("dosbox-x-2026.08.31", org.dbgl.gui.controls.DosboxDownload.freeFolderName(base, "dosbox-x-2026.08.31"));
		new File(base, "dosbox-x-2026.08.31").mkdirs();
		Files.writeString(new File(base, "dosbox-x-2026.08.31/dosbox-x.exe").toPath(), "x");
		assertEquals("dosbox-x-2026.08.31-2", org.dbgl.gui.controls.DosboxDownload.freeFolderName(base, "dosbox-x-2026.08.31"));
		org.apache.commons.io.FileUtils.deleteDirectory(base);
		assertEquals("dosbox-staging-0.83.0", org.dbgl.util.DosboxInstaller.folderName("DOSBox Staging", "0.83.0"));

		// unpacking a zip and finding the executable in a sub folder
		File dir = Files.createTempDirectory("dbgl-install").toFile();
		File zip = new File(dir, "build.zip");
		try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(Files.newOutputStream(zip.toPath()))) {
			out.putNextEntry(new java.util.zip.ZipEntry("dosbox-staging-v0.83.0/resources/shaders/x.glsl"));
			out.write(1);
			out.putNextEntry(new java.util.zip.ZipEntry("dosbox-staging-v0.83.0/dosbox.exe"));
			out.write(new byte[] {'M', 'Z'});
		}
		File target = new File(dir, "out");
		org.dbgl.util.DosboxInstaller.unpack(zip, target, false);
		assertEquals("dosbox.exe", org.dbgl.util.DosboxInstaller.findExecutable(target).getName());
		// existing files stay unless overwriting was confirmed, configuration files always stay
		// alpha 49: the one folder all of the archive is in is left out
		File exe = new File(target, "dosbox.exe");
		assertTrue(exe.isFile());
		assertTrue(new File(target, "resources/shaders/x.glsl").isFile());
		assertFalse(new File(target, "dosbox-staging-v0.83.0").exists());
		File conf = new File(target, "dosbox.conf");
		Files.writeString(exe.toPath(), "old");
		Files.writeString(conf.toPath(), "[cpu]\ncycles=max\n");
		assertEquals(2, org.dbgl.util.DosboxInstaller.unpack(zip, target, false)); // dosbox.exe and the shader stay
		assertEquals("old", Files.readString(exe.toPath()));
		org.dbgl.util.DosboxInstaller.unpack(zip, target, true);
		assertEquals("MZ", Files.readString(exe.toPath()));
		assertTrue(org.dbgl.util.DosboxInstaller.hasContent(target));
		assertEquals("dosbox-x.conf", org.dbgl.util.DosboxInstaller.configurationName("DOSBox-X"));
		assertEquals("dosbox.conf", org.dbgl.util.DosboxInstaller.configurationName("DOSBox Staging"));
		assertEquals("dosbox-x.exe", org.dbgl.util.DosboxInstaller.executableNames("DOSBox-X").get(0));
		File evil = new File(dir, "evil.zip");
		try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(Files.newOutputStream(evil.toPath()))) {
			out.putNextEntry(new java.util.zip.ZipEntry("../escaped.txt"));
			out.write(1);
		}
		try {
			org.dbgl.util.DosboxInstaller.unpack(evil, new File(dir, "out2"), false);
			assertTrue("an entry outside the folder must be refused", false);
		} catch (IOException expected) {
			assertFalse(new File(dir, "escaped.txt").exists());
		}
	}

	@Test
	public void testNewerVersionsAndDocumentedValues() throws IOException {
		org.dbgl.model.aggregate.DosboxVersion x = DosboxVersionFactory.create("DOSBox-X 2027.02.01", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2027.02.01", false, true, false, null, "x", "", "", "x/dosbox.conf");
		assertEquals(Generation.x_20241001, GenerationAwareConfigurable.determineGen(x));
		org.dbgl.model.aggregate.DosboxVersion s = DosboxVersionFactory.create("DOSBox Staging 0.84.1", SettingsService.STAGING_DOSBOX_FAM.title_, "0.84.1", false, true, false, null, "x", "", "", "x/dosbox.conf");
		assertEquals(Generation.staging_0830, GenerationAwareConfigurable.determineGen(s));
		// the long, right aligned help texts of DOSBox-X document all values of sbtype on one line
		File conf = new File(DATA_DIR, "dosbox-x-2026.10.01.conf");
		if (conf.isFile()) {
			ConfValueOptions o = ConfValueOptions.parse(Files.readString(conf.toPath(), StandardCharsets.UTF_8));
			assertTrue(o.get("sblaster", "sbtype").getValues().containsAll(List.of("sb16", "awe32", "pas16", "none")));
			assertFalse(o.get("sblaster", "sbtype").getValues().contains("sb99"));
		}
	}

	@Test
	public void testOwnPresetText() {
		java.util.Map<String, java.util.Map<String, String>> v = org.dbgl.util.Presets.parse("# my preset\n[cpu]\ncycles = max\n\n[DOSBOX]\nmemsize=32\nnot a setting\n");
		assertEquals("max", v.get("cpu").get("cycles"));
		assertEquals("32", v.get("dosbox").get("memsize"));
		assertEquals(2, v.size());
	}

	@Test
	public void testDownloadChecksumAndFolderRemoval() throws Exception {
		File dir = Files.createTempDirectory("dbgl-a21").toFile();
		File f = new File(dir, "x.zip");
		Files.writeString(f.toPath(), "abc");
		// sha256("abc")
		assertTrue(org.dbgl.util.DosboxInstaller.verify(f, "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
		assertFalse(org.dbgl.util.DosboxInstaller.verify(f, ""));
		try {
			org.dbgl.util.DosboxInstaller.verify(f, "sha256:0000");
			assertTrue("a wrong checksum must be refused", false);
		} catch (IOException expected) {
			// ok
		}
		List<String[]> x = List.of(new String[] {"dosbox-x-mingw-win64-20261001.zip", "m", ""}, new String[] {"dosbox-x-vsbuild-win64-20261001.zip", "v", ""},
			new String[] {"dosbox-x-macosx-x86_64-20261001.zip", "o", ""});
		List<String[]> c = org.dbgl.util.DosboxInstaller.candidates(x, true, false, false);
		assertEquals(2, c.size());
		assertEquals("v", c.get(0)[1]);
		// alpha 53: the kind in front and what tells it apart (DOSBox-X: Visual Studio or MinGW)
		org.dbgl.service.ITextService text = org.dbgl.service.TextService.getInstance();
		assertEquals("Visual Studio – dosbox-x-vsbuild-win64-20261001.zip   (" + text.get("dialog.main.notice.recommended") + ")",
			org.dbgl.gui.controls.DosboxDownload.buildLabel(c.get(0), true, text));
		assertEquals("MinGW – dosbox-x-mingw-win64-20261001.zip", org.dbgl.gui.controls.DosboxDownload.buildLabel(c.get(1), false, text));
		assertEquals(text.get("dialog.dosboxdownload.hint.mingw"), org.dbgl.gui.controls.DosboxDownload.buildHint(c.get(1), text));
		assertEquals("", org.dbgl.gui.controls.DosboxDownload.buildHint(new String[] {"dosbox-staging-windows-x64-v0.83.1.zip"}, text));
		assertNull(org.dbgl.util.DosboxInstaller.buildKind("dosbox-staging-linux-x86_64-v0.83.1.tar.xz"));

		File dbgl = new File(dir, "dbgl"), dosbox = new File(dbgl, "dosbox"), staging = new File(dosbox, "staging-0.83"), other = new File(dosbox, "x-2026");
		staging.mkdirs();
		other.mkdirs();
		Files.writeString(new File(staging, "dosbox.exe").toPath(), "MZ");
		List<File> protectedDirs = List.of(dbgl, new File(dbgl, "profiles"), dosbox);
		assertEquals(org.dbgl.util.DosboxFolderRemoval.Verdict.OK, org.dbgl.util.DosboxFolderRemoval.check(staging, protectedDirs, List.of(other)));
		assertEquals(org.dbgl.util.DosboxFolderRemoval.Verdict.DBGL, org.dbgl.util.DosboxFolderRemoval.check(dosbox, protectedDirs, List.of(other)));
		assertEquals(org.dbgl.util.DosboxFolderRemoval.Verdict.SHARED, org.dbgl.util.DosboxFolderRemoval.check(staging, protectedDirs, List.of(staging)));
		assertEquals(org.dbgl.util.DosboxFolderRemoval.Verdict.MISSING, org.dbgl.util.DosboxFolderRemoval.check(new File(dosbox, "gone"), protectedDirs, List.of()));
		assertEquals(org.dbgl.util.DosboxFolderRemoval.Verdict.ROOT, org.dbgl.util.DosboxFolderRemoval.check(File.listRoots()[0], protectedDirs, List.of()));
		assertEquals(1, org.dbgl.util.DosboxFolderRemoval.countFiles(staging));
		org.dbgl.util.DosboxFolderRemoval.delete(staging);
		assertFalse(staging.exists());
		assertTrue(other.exists());
	}
	@Test
	public void testExistsAsDosProgram() throws IOException {
		// "ran2.exe" is missing, but "RAN2.BAT" is there: DOS starts it when "ran2" is called, so no warning
		File dir = Files.createTempDirectory("dbgl-prog").toFile();
		Files.writeString(new File(dir, "RAN2.BAT").toPath(), "@echo off");
		Files.writeString(new File(dir, "readme.txt").toPath(), "x");
		assertTrue(org.dbgl.util.FilesUtils.existsAsDosProgram(new File(dir, "ran2.exe")));
		assertTrue(org.dbgl.util.FilesUtils.existsAsDosProgram(new File(dir, "ran2")));
		assertTrue(org.dbgl.util.FilesUtils.existsAsDosProgram(new File(dir, "Ran2.Bat")));
		assertFalse(org.dbgl.util.FilesUtils.existsAsDosProgram(new File(dir, "ran3.exe")));
		assertFalse(org.dbgl.util.FilesUtils.existsAsDosProgram(new File(dir, "readme.exe")));
		assertFalse(org.dbgl.util.FilesUtils.existsAsDosProgram(new File(dir, "ran2.txt")));
		assertFalse(org.dbgl.util.FilesUtils.existsAsDosProgram(new File(new File(dir, "gone"), "ran2.exe")));
		assertTrue(org.dbgl.util.EditionUpdateChecker.readable("0.101alpha42").equals("0.101 alpha 42"));
	}
	@Test
	public void testStagingShaderPresetsAndRefresh() throws IOException {
		// Staging 0.83 looks for presets as shader-presets/<shader>/<preset>.preset next to its shaders
		File dir = Files.createTempDirectory("dbgl-shaders").toFile();
		File exe = new File(dir, "dosbox.exe");
		Files.writeString(exe.toPath(), "MZ");
		File crt = new File(dir, "resources/shaders/crt");
		crt.mkdirs();
		Files.writeString(new File(crt, "crt-hyllian.glsl").toPath(), "//");
		File presets = new File(dir, "resources/shader-presets/crt/crt-hyllian");
		presets.mkdirs();
		Files.writeString(new File(presets, "vga-4k.preset").toPath(), "[settings]");
		Files.writeString(new File(dir, "resources/shader-presets/readme.preset").toPath(), "x"); // belongs to no shader
		List<String> found = DosboxVersionDetector.listShadersCached(exe, dir, true);
		assertTrue(found.toString(), found.contains("crt/crt-hyllian"));
		assertTrue(found.toString(), found.contains("crt/crt-hyllian:vga-4k"));
		assertFalse(found.toString(), found.stream().anyMatch(x -> x.contains("readme")));
		assertFalse(DosboxVersionDetector.listShadersCached(exe, dir, false).contains("crt/crt-hyllian:vga-4k")); // 0.81/0.82 have no presets

		// a shader pack copied there while DBGL runs: found after the caches are cleared (button "Refresh")
		Files.writeString(new File(crt, "crt-new.glsl").toPath(), "//");
		assertFalse(DosboxVersionDetector.listShadersCached(exe, dir, true).contains("crt/crt-new"));
		DosboxVersionDetector.clearShaderCaches();
		assertTrue(DosboxVersionDetector.listShadersCached(exe, dir, true).contains("crt/crt-new"));
	}
	@Test
	public void testImageSeries() throws IOException {
		// CD1.ISO chosen: CD2 and CD3 are offered too, sorted by number; other files and other games are not
		File dir = Files.createTempDirectory("dbgl-cds").toFile();
		for (String n: new String[] {"GAME_CD1.ISO", "game_cd3.iso", "GAME_CD2.ISO", "GAME_CD2.CUE", "OTHER_CD1.ISO", "readme.txt"})
			Files.writeString(new File(dir, n).toPath(), "x");
		List<File> series = org.dbgl.util.FilesUtils.findImageSeries(new File(dir, "GAME_CD1.ISO"));
		assertEquals(List.of("GAME_CD1.ISO", "GAME_CD2.ISO", "game_cd3.iso"), series.stream().map(File::getName).toList());
		assertEquals(1, org.dbgl.util.FilesUtils.findImageSeries(new File(dir, "OTHER_CD1.ISO")).size());
		assertEquals(1, org.dbgl.util.FilesUtils.findImageSeries(new File(dir, "readme.txt")).size());
	}

	@Test
	public void testSearchEngineErrorsExplained() {
		// a user gets told what happened, not a stack trace
		assertTrue(org.dbgl.util.searchengine.SearchEngineException.explain("MobyGames", new java.net.SocketTimeoutException("Read timed out")).getMessage().contains("MobyGames"));
		String blocked = org.dbgl.util.searchengine.SearchEngineException.explain("MobyGames", new org.jsoup.HttpStatusException("x", 429, "u")).getMessage();
		assertTrue(blocked, blocked.contains("429"));
		assertFalse(blocked.equals(org.dbgl.util.searchengine.SearchEngineException.explain("MobyGames", new org.jsoup.HttpStatusException("x", 500, "u")).getMessage()));
		assertTrue(org.dbgl.util.searchengine.SearchEngineException.explain("X", new java.net.UnknownHostException("h")).getMessage().length() > 10);
		assertEquals(org.dbgl.util.searchengine.SearchEngineException.changed("X", null).getMessage(),
			org.dbgl.util.searchengine.SearchEngineException.explain("X", new NullPointerException()).getMessage());
		assertTrue(org.dbgl.util.searchengine.SearchEngineException.explain("X", new java.io.IOException("wrapped", new java.net.SocketTimeoutException())).getMessage()
				.equals(org.dbgl.util.searchengine.SearchEngineException.explain("X", new java.net.SocketTimeoutException()).getMessage()));
	}
	@Test
	public void testExtrasFinder() throws IOException {
		File game = Files.createTempDirectory("dbgl-extras").toFile();
		File docs = new File(game, "DOCS");
		File music = new File(game, "Soundtrack");
		File sounds = new File(game, "SOUND");
		docs.mkdirs();
		music.mkdirs();
		sounds.mkdirs();
		for (String n: new String[] {"GAME.EXE", "README.TXT", "setup.txt", "DOCS/Manual.pdf", "DOCS/walkthrough.txt", "DOCS/Karte.jpg", "DOCS/cover.jpg", "Soundtrack/01 Intro.mp3",
				"SOUND/explode.wav", "SOUND/shot.voc", "reference card.pdf", "DOCS/Codewheel.jpg", "Kopierschutz.txt"})
			Files.writeString(new File(game, n).toPath(), "x");
		List<org.dbgl.util.ExtrasFinder.Extra> found = org.dbgl.util.ExtrasFinder.find(game);
		java.util.Map<String, org.dbgl.util.ExtrasFinder.Kind> byName = new java.util.HashMap<>();
		found.forEach(e -> byName.put(e.file().getName(), e.kind()));
		assertEquals(byName.toString(), org.dbgl.util.ExtrasFinder.Kind.MANUAL, byName.get("Manual.pdf"));
		assertEquals(org.dbgl.util.ExtrasFinder.Kind.REFERENCE, byName.get("reference card.pdf"));
		assertEquals(org.dbgl.util.ExtrasFinder.Kind.WALKTHROUGH, byName.get("walkthrough.txt"));
		assertEquals(org.dbgl.util.ExtrasFinder.Kind.COPYPROTECTION, byName.get("Codewheel.jpg"));
		assertEquals(org.dbgl.util.ExtrasFinder.Kind.COPYPROTECTION, byName.get("Kopierschutz.txt"));
		assertEquals(org.dbgl.util.ExtrasFinder.Kind.MAP, byName.get("Karte.jpg"));
		assertEquals(org.dbgl.util.ExtrasFinder.Kind.SOUNDTRACK, byName.get("Soundtrack")); // the folder, named so
		// not extras: the program, a readme, other pictures, sound effects of the game
		for (String n: new String[] {"GAME.EXE", "README.TXT", "setup.txt", "cover.jpg", "SOUND", "explode.wav", "01 Intro.mp3"})
			assertFalse(n, byName.containsKey(n));
	}
	@Test
	public void testExtrasFinderCollectionFolder() throws IOException {
		// SMARTDRV.EXE as main program in the folder of all games: not the manuals of all the games
		File games = Files.createTempDirectory("dbgl-games").toFile();
		Files.writeString(new File(games, "SMARTDRV.EXE").toPath(), "x");
		Files.writeString(new File(games, "games-list.pdf").toPath(), "x");
		for (int i = 0; i < 6; i++) {
			File g = new File(games, "GAME" + i);
			g.mkdirs();
			Files.writeString(new File(g, "GAME.EXE").toPath(), "x");
			Files.writeString(new File(g, "manual.pdf").toPath(), "x");
		}
		// the folders of the other games (they have profiles of their own) are left out
		java.util.Set<File> others = new java.util.HashSet<>();
		for (int i = 0; i < 6; i++)
			others.add(new File(games, "GAME" + i));
		List<org.dbgl.util.ExtrasFinder.Extra> found = org.dbgl.util.ExtrasFinder.find(games, others);
		assertEquals(found.toString(), 1, found.size());
		assertEquals("games-list.pdf", found.get(0).file().getName());
		// a game whose parts lie in subfolders without profiles of their own (like DSA): all of it is searched
		assertEquals(7, org.dbgl.util.ExtrasFinder.find(games).size());
		assertEquals(1, org.dbgl.util.ExtrasFinder.find(new File(games, "GAME0")).size());
	}

	@Test
	public void testStagingCdMountForOtherDosbox() throws Exception {
		// "mount d x.cue -t cdrom" (DOSBox Staging 0.83) under DOSBox-X: becomes "imgmount d x.cue -t iso"
		org.dbgl.model.conf.mount.Mount m = org.dbgl.model.factory.MountFactory.create("mount D \"JP CD-ROM.CUE\" -t cdrom");
		assertTrue(m instanceof org.dbgl.model.conf.mount.ImageMount);
		org.dbgl.model.conf.mount.ImageMount im = (org.dbgl.model.conf.mount.ImageMount)m;
		assertTrue(im.toString(false).toLowerCase().startsWith("mount d"));
		assertTrue(im.toString(false).contains("-t cdrom"));
		im.setCommand("imgmount");
		assertTrue(im.toString(false).toLowerCase().startsWith("imgmount d"));
		assertTrue(im.toString(false).contains("-t iso"));
	}

	@Test
	public void testExtraIcons() {
		assertEquals("extra_web.png", org.dbgl.util.ExtrasFinder.iconOf("MobyGames", "https://www.mobygames.com/game/1"));
		assertEquals("extra_manual.png", org.dbgl.util.ExtrasFinder.iconOf("x", "docs/Handbuch.pdf"));
		assertEquals("extra_copyprotection.png", org.dbgl.util.ExtrasFinder.iconOf("", "Codewheel.jpg"));
		assertEquals("extra_other.png", org.dbgl.util.ExtrasFinder.iconOf("", "readme.txt"));
		for (org.dbgl.util.ExtrasFinder.Kind k: org.dbgl.util.ExtrasFinder.Kind.values())
			assertNotNull(k.name(), getClass().getResource("/img/extra_" + k.name().toLowerCase() + ".png"));
		assertNotNull(getClass().getResource("/img/profile_conf.png"));
	}

	@Test
	public void testDocumentedValuesStaging083German() throws IOException {
		// written in the language of the system: no "Possible values:", but the list looks the same
		ConfValueOptions o = parse(new File(DATA_DIR, "dosbox-staging-0.83.0-de.conf"));
		assertValues(o, "cpu", "core", false, "auto", "normal", "simple", "dynamic");
		assertValues(o, "sblaster", "sbtype", false, "gb", "sb1", "sb2", "sbpro1", "sbpro2", "sb16", "ess", "none", "off");
		assertTrue(o.get("dosbox", "machine").getValues().contains("svga_s3"));
		assertTrue(o.get("sdl", "output").getValues().contains("opengl"));
	}

	@Test
	public void testShaderFiles() throws IOException {
		// a Staging 0.83 folder with one shader file of its own: that one is valid, one that is not there is reported
		File dir = Files.createTempDirectory("dbgl-staging").toFile();
		new File(dir, org.dbgl.service.FileLocationService.DOSBOX_EXE_STRING).createNewFile();
		File shader = new File(dir, "resources/shaders/scaler/advinterp2x.glsl");
		shader.getParentFile().mkdirs();
		Files.writeString(shader.toPath(), "// shader");
		org.dbgl.util.DosboxVersionDetector.clearShaderCaches();
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			dir.getAbsolutePath(), "", "", new File(dir, "dosbox.conf").getAbsolutePath());
		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		v083.loadConfigurationData(GenericTextService.getInstance(), Files.readString(dosboxConfFile.toPath(), StandardCharsets.UTF_8), dosboxConfFile);
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		Configuration c = profile.getConfiguration();
		c.setValue("render", "shader", "scaler/advinterp2x");
		assertEquals(0, profile.listInvalidValues().size());
		c.setValue("render", "shader", "crt-auto");
		assertEquals(0, profile.listInvalidValues().size());
		c.setValue("render", "shader", shader.getAbsolutePath());
		assertEquals(0, profile.listInvalidValues().size());
		c.setValue("render", "shader", "scaler/notthere");
		List<String[]> invalid = profile.listInvalidValues();
		assertEquals(1, invalid.size());
		assertEquals("shader", invalid.get(0)[4]);
		org.apache.commons.io.FileUtils.deleteQuietly(dir);
		org.dbgl.util.DosboxVersionDetector.clearShaderCaches();
	}

	private static org.json.JSONObject savedAnswer(String name) throws IOException {
		return new org.json.JSONObject(Files.readString(new File(DATA_DIR, "online/" + name).toPath(), StandardCharsets.UTF_8));
	}

	@Test
	public void testMobyGamesApiAnswers() throws IOException {
		// saved answers of the MobyGames API (https://www.mobygames.com/info/api): a change there shows up here
		assertEquals(List.of(2, 3), org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.platformIds(new String[] {"DOS", "Windows", "Amiga 500"}));
		List<org.dbgl.model.WebProfile> entries = org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.parseEntries(savedAnswer("mobygames-games.json"), List.of(2));
		assertEquals(2, entries.size()); // the Amiga and Windows versions are not wanted
		org.dbgl.model.WebProfile e = entries.get(0);
		assertEquals("The Secret of Monkey Island", e.getTitle());
		assertEquals("DOS", e.getPlatform());
		assertEquals("1990", e.getYear());
		assertEquals("Adventure", e.getGenre()); // only the basic genres
		assertEquals(1, e.getGameId());
		assertEquals(4, org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.parseEntries(savedAnswer("mobygames-games.json"), List.of()).size()); // every platform
		org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.Entry entry = (org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.Entry)e;
		org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.parseDetails(entry, savedAnswer("mobygames-platform.json"));
		assertEquals("Lucasfilm Games LLC", entry.getDeveloperName());
		assertEquals("Lucasfilm Games LLC, Softgold", entry.getPublisherName());
		assertEquals(86, entry.getRank());
		assertTrue(entry.getNotes().contains("pirate & more"));
		assertFalse(entry.getNotes().contains("<"));
		// a game without description and score
		org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.Entry second = (org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.Entry)entries.get(1);
		org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.parseDetails(second, new org.json.JSONObject("{}"));
		assertEquals("", second.getNotes());
		assertEquals(0, second.getRank());
		var covers = org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.parseCovers(savedAnswer("mobygames-covers.json"), 2);
		assertEquals(2, covers.size());
		assertEquals("https://cdn.mobygames.com/covers/front.jpg", covers.get(0).getUrl());
		assertEquals("Front Cover", covers.get(0).getDescription());
		var shots = org.dbgl.util.searchengine.MobyGamesSearchEngine.Api.parseScreenshots(savedAnswer("mobygames-screenshots.json"), 10);
		assertEquals(3, shots.size());
		assertEquals("Screenshot 2", shots.get(1).getDescription()); // no caption
	}

	@Test
	public void testIgdbAnswers() throws IOException {
		org.json.JSONArray search = new org.json.JSONArray(Files.readString(new File(DATA_DIR, "online/igdb-search.json").toPath(), StandardCharsets.UTF_8));
		List<org.dbgl.model.WebProfile> entries = org.dbgl.util.searchengine.IgdbSearchEngine.parseEntries(search);
		assertEquals(2, entries.size());
		assertEquals("The Secret of Monkey Island", entries.get(0).getTitle());
		assertEquals("1990", entries.get(0).getYear());
		assertEquals("DOS, Amiga", entries.get(0).getPlatform());
		assertEquals("", entries.get(1).getYear()); // no date
		org.dbgl.model.WebProfile e = entries.get(0);
		org.dbgl.util.searchengine.IgdbSearchEngine.parseDetails(e, savedAnswer("igdb-details.json"));
		assertEquals("Lucasfilm Games", e.getDeveloperName());
		assertEquals("Lucasfilm Games, U.S. Gold", e.getPublisherName());
		assertEquals("Adventure, Puzzle", e.getGenre());
		assertEquals(88, e.getRank());
		var images = org.dbgl.util.searchengine.IgdbSearchEngine.parseImages(savedAnswer("igdb-images.json"), 1, 2);
		assertEquals(3, images.size());
		assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big/co1abc.jpg", images.get(0).getUrl());
		assertEquals("https://images.igdb.com/igdb/image/upload/t_screenshot_big/sc2.jpg", images.get(2).getUrl());
	}

	@Test
	public void testMissingLinks() throws IOException {
		org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v, null);
		File manual = Files.createTempFile("dbgl-manual", ".pdf").toFile();
		profile.setLinkDestination(0, manual.getAbsolutePath());
		profile.setLinkDestination(1, new File(manual.getParentFile(), "moved-away.pdf").getAbsolutePath());
		profile.setLinkDestination(2, "https://www.mobygames.com/game/1");
		profile.setLinkDestination(3, "file://" + new File(manual.getParentFile(), "gone.txt").getAbsolutePath());
		assertEquals(List.of(1, 3), profile.listMissingLinks()); // web pages and empty links are not checked
		assertNull(org.dbgl.model.aggregate.Profile.linkFile(profile.getLinks()[2]));
		manual.delete();
		assertEquals(List.of(0, 1, 3), profile.listMissingLinks());
	}

	@Test
	public void testScreenScraperAnswers() throws IOException {
		// saved answer of jeuRecherche.php (ScreenScraper API v2); [{}] at the end is how it says "nothing more found"
		org.json.JSONObject response = savedAnswer("screenscraper-search.json").getJSONObject("response");
		List<org.dbgl.model.WebProfile> entries = org.dbgl.util.searchengine.ScreenScraperSearchEngine.parseEntries(response);
		assertEquals(1, entries.size());
		org.dbgl.util.searchengine.ScreenScraperSearchEngine.Entry e = (org.dbgl.util.searchengine.ScreenScraperSearchEngine.Entry)entries.get(0);
		assertEquals("The Secret of Monkey Island", e.getTitle()); // the name for the whole world
		assertEquals("PC Dos", e.getPlatform());
		assertEquals("1990", e.getYear()); // the US date before the European one
		assertEquals(18471, e.getGameId());
		org.dbgl.util.searchengine.ScreenScraperSearchEngine.parseDetails(e, "de");
		assertEquals("Lucasfilm Games", e.getDeveloperName());
		assertEquals("Abenteuer, Point and Click", e.getGenre()); // German where there is, else English
		assertEquals("Guybrush will Pirat werden.", e.getNotes());
		assertEquals(85, e.getRank()); // 17 of 20
		org.dbgl.util.searchengine.ScreenScraperSearchEngine.parseDetails(e, "ko");
		assertEquals("Guybrush wants to be a pirate.", e.getNotes());
		var images = org.dbgl.util.searchengine.ScreenScraperSearchEngine.parseImages(e, 1, 5);
		assertEquals(3, images.size());
		assertTrue(images.get(0).getUrl().endsWith("box-2D(us)")); // US box before the European one
		assertTrue(images.get(1).getUrl().endsWith("sstitle")); // title screen first
		assertEquals(List.of(135, 138), org.dbgl.util.searchengine.ScreenScraperSearchEngine.systemIds(new String[] {"DOS", "Windows", "Atari"}));
		assertEquals(List.of(135), org.dbgl.util.searchengine.ScreenScraperSearchEngine.systemIds(new String[0]));
		assertEquals(Integer.valueOf(430), org.dbgl.util.searchengine.ScreenScraperSearchEngine.statusIn("ScreenScraper refused the request (HTTP 430)."));
		assertNull(org.dbgl.util.searchengine.ScreenScraperSearchEngine.statusIn("no connection"));
		assertTrue(org.dbgl.util.searchengine.ScreenScraperSearchEngine.getInstance().available()); // DBGL has a developer access since alpha 45
		assertEquals("DBGL-EE", org.dbgl.util.searchengine.ScreenScraperSearchEngine.reveal(java.util.Base64.getEncoder().encodeToString(new byte[7]))); // xor with the key
	}

	/** a GOG game as GOG installs it, and a Steam game with one dosbox.conf */
	private static File storeGames() throws IOException {
		File root = Files.createTempDirectory("dbgl-store").toFile();
		File duke = new File(root, "Duke Nukem 3D");
		new File(duke, "DOSBOX").mkdirs();
		new File(duke, "DUKE3D").mkdirs();
		new File(duke, "DOSBOX/DOSBox.exe").createNewFile();
		new File(duke, "DUKE3D/DUKE3D.EXE").createNewFile();
		new File(duke, "game.ins").createNewFile();
		Files.writeString(new File(duke, "goggame-1207658730.info").toPath(), "{\"gameId\":\"1207658730\",\"name\":\"Duke Nukem 3D: Atomic Edition\",\"playTasks\":[{\"isPrimary\":true,"
			+ "\"type\":\"FileTask\",\"path\":\"DOSBOX\\\\dosbox.exe\",\"workingDir\":\"DOSBOX\",\"arguments\":\"-conf \\\"..\\\\dosboxDUKE3D.conf\\\" -conf \\\"..\\\\dosboxDUKE3D_single.conf\\\" -noconsole -c \\\"exit\\\"\"}]}");
		Files.writeString(new File(duke, "dosboxDUKE3D.conf").toPath(), "[sdl]\nfullscreen=true\noutput=overlay\n[cpu]\ncore=auto\ncycles=fixed 30000\n[sblaster]\nsbtype=sb16\n[autoexec]\n");
		Files.writeString(new File(duke, "dosboxDUKE3D_single.conf").toPath(), "[autoexec]\n@echo off\ncls\nmount C \"..\"\nmount C \"..\\cloud_saves\" -t overlay\nimgmount d \"..\\game.ins\" -t iso -fs iso\nc:\ncd DUKE3D\nDUKE3D.EXE\nexit\n");
		File quake = new File(root, "steamapps/common/Quake");
		quake.mkdirs();
		new File(quake, "QUAKE.EXE").createNewFile();
		Files.writeString(new File(quake, "dosbox_quake.conf").toPath(), "[cpu]\ncycles=max\n[autoexec]\nmount c .\nc:\nQUAKE.EXE\nexit\n");
		new File(root, "other").mkdirs();
		Files.writeString(new File(root, "other/dosbox-x.conf").toPath(), "[sdl]\nfullscreen=false\n[autoexec]\n"); // a DOSBox, not a game
		return root;
	}

	@Test
	public void testStoreGameImport() throws IOException {
		File root = storeGames();
		List<org.dbgl.util.StoreGameImport.Found> found = org.dbgl.util.StoreGameImport.find(root);
		assertEquals(found.toString(), 2, found.size());
		org.dbgl.util.StoreGameImport.Found duke = found.stream().filter(f -> f.store().equals("GOG")).findFirst().orElseThrow();
		assertEquals("Duke Nukem 3D: Atomic Edition", duke.title());
		assertEquals(2, duke.confs().size());
		assertEquals("DOSBOX", duke.workingDir().getName());
		org.dbgl.util.StoreGameImport.Found quake = found.stream().filter(f -> f.store().equals("Steam")).findFirst().orElseThrow();
		assertEquals("Quake", quake.title());

		String combined = org.dbgl.util.StoreGameImport.combined(duke);
		assertFalse(combined, combined.contains("fullscreen")); // the screen is DBGL's business
		assertTrue(combined.contains("sbtype=sb16"));
		assertFalse(combined.contains("overlay"));
		assertFalse(combined.toLowerCase().contains("echo"));

		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", dosboxConfFile.getAbsolutePath());
		v083.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.Profile p = org.dbgl.util.StoreGameImport.toProfile(duke, v083, GenericTextService.getInstance());
		assertEquals("Duke Nukem 3D: Atomic Edition", p.getTitle());
		var mounts = p.getConfiguration().getAutoexec().getMountingpoints();
		assertEquals(mounts.toString(), 2, mounts.size());
		assertTrue(mounts.get(1) instanceof org.dbgl.model.conf.mount.ImageMount);
		assertEquals(new File(duke.gameDir(), "game.ins").getCanonicalFile(), ((org.dbgl.model.conf.mount.ImageMount)mounts.get(1)).getCanonicalImgPaths()[0].getCanonicalFile());
		assertEquals(new File(duke.gameDir(), "DUKE3D/DUKE3D.EXE").getCanonicalFile(), new File(p.getConfiguration().getAutoexec().getMain()).getCanonicalFile());
		assertFalse(p.getConfiguration().hasValue("sblaster", "sbtype")); // sb16 is what Staging uses anyway: not written twice
		org.dbgl.model.aggregate.Profile q = org.dbgl.util.StoreGameImport.toProfile(quake, v083, GenericTextService.getInstance());
		assertEquals(new File(quake.gameDir(), "QUAKE.EXE").getCanonicalFile(), new File(q.getConfiguration().getAutoexec().getMain()).getCanonicalFile());
		// Steam's X-COM: dosbox.exe and a DOSBox 0.72 dosbox.conf in the game folder, a "dosbox" folder with only the documentation
		File xcom = new File(root, "steamapps/common/xcom ufo defense");
		new File(xcom, "dosbox").mkdirs();
		new File(xcom, "XCOM").mkdirs();
		new File(xcom, "dosbox.exe").createNewFile();
		new File(xcom, "dosbox/README.txt").createNewFile();
		new File(xcom, "XCOM/UFOCD.BAT").createNewFile();
		Files.writeString(new File(xcom, "dosbox.conf").toPath(), "# This is the configurationfile for DOSBox 0.72.\n[sdl]\nfullscreen=true\n[dosbox]\nmachine=vga\nmemsize=16\n[cpu]\ncore=normal\ncycles=max\n"
			+ "[sblaster]\nsbtype=sb16\nmixer=true\n[speaker]\npcspeaker=true\n[autoexec]\n# Lines in this section will be run at startup.\n@echo off\nmount c XCOM -freesize 1024\nc:\ncd XCOM\ncall ufocd.bat\nexit\n");
		org.dbgl.util.StoreGameImport.Found x = org.dbgl.util.StoreGameImport.find(root).stream().filter(f -> f.gameDir().getName().equals("xcom ufo defense")).findFirst().orElseThrow();
		assertEquals(xcom.getCanonicalFile(), x.workingDir().getCanonicalFile()); // not the "dosbox" folder
		org.dbgl.model.aggregate.Profile xp = org.dbgl.util.StoreGameImport.toProfile(x, v083, GenericTextService.getInstance());
		var xm = xp.getConfiguration().getAutoexec().getMountingpoints();
		assertEquals(xm.toString(), 1, xm.size());
		assertTrue(xm.get(0).toString(), xm.get(0).toString().contains("XCOM"));
		// "cd XCOM" on C: (which is ...\XCOM already) fails in DOSBox, so UFOCD.BAT is started from C:\
		assertEquals(new File(xcom, "XCOM/UFOCD.BAT").getCanonicalPath().toLowerCase(), new File(xp.getConfiguration().getAutoexec().getMain()).getCanonicalPath().toLowerCase());
		assertFalse(xp.getConfiguration().hasValue("sblaster", "mixer")); // unknown to Staging 0.83
		assertFalse(xp.getConfiguration().hasValue("cpu", "cycles")); // converted for Staging
		assertTrue(xp.listInvalidValues().isEmpty());
		System.out.println("X-COM for Staging 0.83: " + xp.getConfiguration().getSectionNames() + " " + xm);
		// GOG's World of Xeen: its own menu (choice, goto) -> the game is the program, the settings program the setup
		File xeen = new File(root, "World of Xeen");
		new File(xeen, "DOSBOX").mkdirs();
		new File(xeen, "DOSBOX/DOSBox.exe").createNewFile();
		new File(xeen, "XEEN.EXE").createNewFile();
		new File(xeen, "INSTALL.EXE").createNewFile();
		Files.writeString(new File(xeen, "dosboxMM4-5.conf").toPath(), "# This is the configuration file for DOSBox 0.74-2.\n[dosbox]\nmemsize=16\n[cpu]\ncycles=fixed 20000\n");
		Files.writeString(new File(xeen, "dosboxMM4-5_single.conf").toPath(), "[autoexec]\n# Lines in this section will be run at startup.\n\n@ECHO OFF\nmount C \"..\"\nmount C \"..\\cloud_saves\" -t overlay\n"
			+ "c:\ngoto launcher\n\n:launcher\ncls\nECHO  1) World of Xeen\nECHO  2) Game DOS Settings\n\nchoice /c123 /s Which program do you want to run? [1-3]: /n\nif errorlevel 3 goto exit\n"
			+ "if errorlevel 2 goto setup\nif errorlevel 1 goto game\n\n:game\ncls\nxeen.exe\ngoto exit\n\n:setup\ncls\ninstall.exe\ngoto launcher\n\n:exit\nexit\n");
		org.dbgl.util.StoreGameImport.Found w = org.dbgl.util.StoreGameImport.find(root).stream().filter(f -> f.gameDir().getName().equals("World of Xeen")).findFirst().orElseThrow();
		String wc = org.dbgl.util.StoreGameImport.combined(w);
		assertFalse(wc, wc.toLowerCase().contains("choice"));
		assertFalse(wc, wc.toLowerCase().contains("goto"));
		org.dbgl.model.aggregate.Profile wp = org.dbgl.util.StoreGameImport.toProfile(w, v083, GenericTextService.getInstance());
		assertEquals(new File(xeen, "XEEN.EXE").getCanonicalPath().toLowerCase(), new File(wp.getConfiguration().getAutoexec().getMain()).getCanonicalPath().toLowerCase());
		assertEquals(new File(xeen, "INSTALL.EXE").getCanonicalFile(), new File(wp.getSetupString()).getCanonicalFile());
		assertEquals(1, wp.getConfiguration().getAutoexec().getMountingpoints().size());
		// a DOSBox SVN-Daum bundle: Windows 95 booted from a hard disk image, the CD on the IDE bus, "imgmount d:" with a colon
		File es = new File(root, "store game ii");
		new File(es, "CD").mkdirs();
		for (String n: new String[] {"dosbox.exe", "250.img", "CD/track01.cue"})
			new File(es, n).createNewFile();
		Files.writeString(new File(es, "dosbox.conf").toPath(), "# This is the configuration file for DOSBox SVN-Daum.\n[cpu]\ncore=dynamic\ncycles=max 105%\n[autoexec]\nlgdfxrom 86c764x1.bin\n"
			+ "imgmount 2 250.img -size 512,63,16,520 -t hdd -fs none\nimgmount d: \"CD\\track01.cue\" -t iso -fs iso -ide 2m\nboot -l c\n");
		org.dbgl.util.StoreGameImport.Found e = org.dbgl.util.StoreGameImport.find(root).stream().filter(f -> f.gameDir().getName().equals("store game ii")).findFirst().orElseThrow();
		org.dbgl.model.aggregate.Profile ep = org.dbgl.util.StoreGameImport.toProfile(e, v083, GenericTextService.getInstance());
		var em = ep.getConfiguration().getAutoexec().getMountingpoints();
		assertEquals(em.toString(), 2, em.size()); // the CD is there (before, "d:" made it an invalid mount and it was left out)
		assertTrue(em.get(1).toString(), em.get(1).toString().contains("track01.cue"));
		assertFalse(em.get(1).toString(), em.get(1).toString().contains("-ide")); // Staging has no IDE bus
		assertEquals("max", ep.getConfiguration().getValue("cpu", "cpu_cycles"));
		assertFalse(String.valueOf(ep.getConfiguration().getValue("cpu", "cpu_cycles_protected")).contains("%"));
		assertEquals("ide", org.dbgl.util.StoreGameImport.needsDosboxX(e)); // the import recommends DOSBox-X for it
		assertTrue(ep.getConfiguration().getAutoexec().toString(), ep.getConfiguration().getAutoexec().toString().contains("boot -l C")); // the hard disk by its drive, not the file again
		assertNull(org.dbgl.util.StoreGameImport.needsDosboxX(duke));
		// alpha 49: what DOSBox-X has elsewhere than Daum and ECE (video memory, 3dfx card), if the game changed it
		String daum = "# This is the configuration file for DOSBox SVN-Daum. (Please use the latest version of DOSBox)";
		assertEquals("{video|vmemsize=4, voodoo|voodoo_card=opengl}", org.dbgl.util.StoreGameImport.forDosboxX(daum,
			"[dosbox]\nvmemsize=4\nmemsize=512\n\n[pci]\nvoodoo=OpenGL\n\n[glide]\nglide=emu\nlfb=full\nsplash=true\n\n[autoexec]\nvmemsize=9\n").toString());
		assertEquals("{voodoo|lfb=none}", org.dbgl.util.StoreGameImport.forDosboxX(daum, "[dosbox]\r\nvmemsize = 2\r\n[pci]\r\nvoodoo=auto\r\n[glide]\r\nglide=true\r\nlfb=none\r\n").toString());
		assertEquals("{voodoo|voodoo_card=false}", org.dbgl.util.StoreGameImport.forDosboxX("# This is the configuration file for DOSBox ECE r4482. (Please use the latest version of DOSBox)",
			"[pci]\nvoodoo=false\n[glide]\nlfb=full_noaux\n").toString());
		assertTrue(org.dbgl.util.StoreGameImport.forDosboxX("# This is the configurationfile for DOSBox 0.74. (Please use the latest version of DOSBox)", "[dosbox]\nvmemsize=4\n").isEmpty());
		assertTrue(org.dbgl.util.StoreGameImport.forDosboxX(null, "[pci]\nvoodoo=opengl\n").isEmpty());
		// for Staging 0.83: the CD image and the hard disk image for booting both become MOUNT
		ep.adaptImageMountsToDosbox();
		assertEquals("mount", ((org.dbgl.model.conf.mount.ImageMount)em.get(0)).getCommand().toLowerCase());
		assertEquals("mount", ((org.dbgl.model.conf.mount.ImageMount)em.get(1)).getCommand().toLowerCase());
		String auto = ep.getConfiguration().getAutoexec().toString();
		assertTrue(auto, auto.contains("-size 512,63,16,520") && auto.contains("-fs none") && auto.contains("boot -l C")); // nothing of the booter lost
		// and back: switched to DOSBox-X, both are IMGMOUNT again, with everything the hard disk image needs
		org.dbgl.model.aggregate.DosboxVersion vx = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2025.10.07", false, true, false, null,
			"dosboxx", "", "", "dosboxx/dosbox-x.conf");
		// alpha 49: for Staging nothing about the mouse is said (it is DOSBox-X that passes the mouse on only when captured)
		assertFalse(org.dbgl.util.ProfileChecks.bootWithoutMouseCapture(ep));
		ep.setDosboxVersion(vx);
		assertTrue(ep.adaptImageMountsToDosbox());
		// alpha 49: DOSBox-X boots Windows 95 and does not capture the mouse on its own: said, until one of the two is set
		assertTrue(org.dbgl.util.ProfileChecks.bootWithoutMouseCapture(ep));
		ep.getConfiguration().setValue("sdl", "mouse_emulation", "always");
		assertFalse(org.dbgl.util.ProfileChecks.bootWithoutMouseCapture(ep));
		ep.getConfiguration().setValue("sdl", "mouse_emulation", "locked");
		assertTrue(org.dbgl.util.ProfileChecks.bootWithoutMouseCapture(ep));
		ep.getConfiguration().setValue("sdl", "autolock", "true");
		assertFalse(org.dbgl.util.ProfileChecks.bootWithoutMouseCapture(ep));
		ep.getConfiguration().removeValue("sdl", "autolock");
		ep.getConfiguration().removeValue("sdl", "mouse_emulation");
		// alpha 56: the network card of DOSBox-X without a connection (loading a save state ends DOSBox-X): said only then
		assertFalse(org.dbgl.util.ProfileChecks.ne2000WithoutConnection(ep, true, false)); // not on
		ep.getConfiguration().setValue("ne2000", "ne2000", "true");
		assertTrue(org.dbgl.util.ProfileChecks.ne2000WithoutConnection(ep, true, false)); // Windows without WinPcap/Npcap, backend auto
		assertFalse(org.dbgl.util.ProfileChecks.ne2000WithoutConnection(ep, true, true)); // with one of them
		assertFalse(org.dbgl.util.ProfileChecks.ne2000WithoutConnection(ep, false, false)); // not known elsewhere
		ep.getConfiguration().setValue("ne2000", "backend", "slirp");
		assertFalse(org.dbgl.util.ProfileChecks.ne2000WithoutConnection(ep, true, false)); // needs no pcap
		ep.getConfiguration().setValue("ne2000", "backend", "none");
		assertTrue(org.dbgl.util.ProfileChecks.ne2000WithoutConnection(ep, false, true)); // no connection anywhere
		ep.getConfiguration().removeValue("ne2000", "backend");
		ep.getConfiguration().removeValue("ne2000", "ne2000");
		assertEquals("imgmount", ((org.dbgl.model.conf.mount.ImageMount)em.get(0)).getCommand().toLowerCase());
		assertEquals("imgmount", ((org.dbgl.model.conf.mount.ImageMount)em.get(1)).getCommand().toLowerCase());
		auto = ep.getConfiguration().getAutoexec().toString();
		assertTrue(auto, auto.contains("-size 512,63,16,520") && auto.contains("-fs none") && auto.contains("boot -l C"));
		// a PC-98 image (.hdi): only DOSBox-X can mount it, a warning for any other DOSBox, and the import recommends DOSBox-X
		org.dbgl.model.aggregate.Profile hp = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		hp.addMount("imgmount 2 \"" + new File(root, "win95.hdi").getPath() + "\" -t hdd");
		assertTrue(hp.needsDosboxXForPc98());
		hp.setDosboxVersion(vx);
		assertFalse(hp.needsDosboxXForPc98());
		File pc = new File(root, "pc98 game");
		pc.mkdirs();
		new File(pc, "dosbox.exe").createNewFile();
		new File(pc, "game.hdi").createNewFile();
		Files.writeString(new File(pc, "dosbox.conf").toPath(), "[autoexec]\nimgmount 2 game.hdi\nboot -l c\n");
		org.dbgl.util.StoreGameImport.Found pf = org.dbgl.util.StoreGameImport.find(root).stream().filter(f -> f.gameDir().getName().equals("pc98 game")).findFirst().orElseThrow();
		assertEquals("pc98", org.dbgl.util.StoreGameImport.needsDosboxX(pf));
		org.apache.commons.io.FileUtils.deleteQuietly(root);
	}

	@Test
	public void testDuplicateProfiles() {
		org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		java.util.function.Function<String[], org.dbgl.model.aggregate.Profile> make = a -> {
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(v, null);
			p.setTitle(a[0]); p.setDeveloper(a[2]); p.setPublisher(""); p.setGenre(""); p.setYear(a[3]); p.setStatus(""); p.setNotes(a[4]);
			p.getConfiguration().getAutoexec().setMain(a[1]);
			return p;
		};
		org.dbgl.model.aggregate.Profile doom = make.apply(new String[] {"Doom", "GAMES/DOOM/DOOM.EXE", "id Software", "", ""});
		org.dbgl.model.aggregate.Profile doom2 = make.apply(new String[] {"DOOM (GOG)", "games/doom/doom.exe", "", "1993", "GOG: C:\\GOG Games\\DOOM"});
		org.dbgl.model.aggregate.Profile setup = make.apply(new String[] {"Doom Setup", "GAMES/DOOM/SETUP.EXE", "", "", ""});
		org.dbgl.model.aggregate.Profile none = make.apply(new String[] {"Empty", "", "", "", ""});
		doom2.setLinkDestination(0, "https://www.mobygames.com/game/1069/doom/");
		doom2.setLinkTitle(0, "MobyGames");
		List<org.dbgl.util.DuplicateProfiles.Group> groups = org.dbgl.util.DuplicateProfiles.findLoaded(List.of(doom, doom2, setup, none));
		assertEquals(1, groups.size()); // the setup starts another program, the empty one none
		assertEquals(2, groups.get(0).profiles().size());
		org.dbgl.model.aggregate.Profile keep = groups.get(0).profiles().get(0); // the one with more information
		org.dbgl.model.aggregate.Profile other = groups.get(0).profiles().get(1);
		org.dbgl.util.DuplicateProfiles.merge(keep, List.of(other));
		assertEquals("id Software", keep.getDeveloper());
		assertEquals("1993", keep.getYear());
		assertTrue(keep.getNotes().contains("GOG"));
		assertTrue(java.util.Arrays.stream(keep.getLinks()).anyMatch(l -> l != null && "https://www.mobygames.com/game/1069/doom/".equals(l.getDestination())));
		org.dbgl.util.DuplicateProfiles.merge(keep, List.of(other)); // twice: nothing doubled
		assertEquals(1, java.util.Arrays.stream(keep.getLinks()).filter(l -> l != null && "https://www.mobygames.com/game/1069/doom/".equals(l.getDestination())).count());
		assertEquals(1, keep.getNotes().split("GOG:").length - 1);
	}

	/** alpha 46: a value of DOSBox 0.74 that DOSBox Staging knows under a shorter name is set to it, not removed (cputype=386_slow) */
	@Test
	public void testNearValueInsteadOfRemoving() {
		String staging = "auto, 386, 386_fast, 386_prefetch, 486, pentium, pentium_mmx";
		assertEquals("386", org.dbgl.util.ProfileFindings.nearValue("386_slow", staging));
		assertEquals("486", org.dbgl.util.ProfileFindings.nearValue("486_SLOW", staging));
		assertEquals("pentium", org.dbgl.util.ProfileFindings.nearValue("pentium_slow", staging));
		assertNull(org.dbgl.util.ProfileFindings.nearValue("286", staging)); // nothing near: removed as before
		assertNull(org.dbgl.util.ProfileFindings.nearValue("386_slow", "auto, 486")); // the shorter one not there either
	}

	/** alpha 46: "cd" lines before the drive change act on Z:; moved behind it, also once their quote was removed */
	@Test
	public void testCdLinesMovedBehindTheDriveChange() {
		String conf = "[cpu]\ncycles=5000\n\n[autoexec]\n@echo off\ncd \\DSA\ncd DSA1\"\nmount D \"x.cue\" -t cdrom\nC:\ncls\ncall SCHICK.BAT\nexit\n";
		org.dbgl.util.ProfileFindings.ConfText t = org.dbgl.util.ProfileFindings.ConfText.of(conf);
		t.moveBehind(List.of("cd \\DSA", "cd DSA1\""), "C:");
		assertEquals("[cpu]\ncycles=5000\n\n[autoexec]\n@echo off\nmount D \"x.cue\" -t cdrom\nC:\ncd \\DSA\ncd DSA1\"\ncls\ncall SCHICK.BAT\nexit\n", t.text());
		t = org.dbgl.util.ProfileFindings.ConfText.of(conf);
		assertTrue(t.replaceLine("cd DSA1\"", "cd DSA1"));
		t.moveBehind(List.of("cd \\DSA", "cd DSA1\""), "C:");
		assertEquals("[cpu]\ncycles=5000\n\n[autoexec]\n@echo off\nmount D \"x.cue\" -t cdrom\nC:\ncd \\DSA\ncd DSA1\ncls\ncall SCHICK.BAT\nexit\n", t.text());
		t = org.dbgl.util.ProfileFindings.ConfText.of(conf); // the drive change not there: nothing moved
		t.moveBehind(List.of("cd \\DSA"), "E:");
		assertEquals(conf, t.text());
	}

	/** alpha 46: Caesar starts Cohort II if it is installed in its folder: a hint, not a missing program */
	@Test
	public void testCaesarStartsCohortIfThere() {
		assertTrue(org.dbgl.util.ProfileChecks.isCompanion(new File("/games/CAESAR/CAESAR.BAT"), "COHORT2.EXE"));
		assertTrue(org.dbgl.util.ProfileChecks.isCompanion(new File("/games/Caesar I/START.BAT"), "cohort"));
		assertFalse(org.dbgl.util.ProfileChecks.isCompanion(new File("/games/CAESAR/CAESAR.BAT"), "CAESAR.EXE"));
		assertFalse(org.dbgl.util.ProfileChecks.isCompanion(new File("/games/OTHER/GO.BAT"), "COHORT2.EXE"));
	}

	/** alpha 46: the version of the GUS patch library from the head of its ULTRASND.INI */
	@Test
	public void testGusPatchVersion() throws IOException {
		File dir = java.nio.file.Files.createTempDirectory("dbglgus").toFile();
		java.nio.file.Files.writeString(new File(dir, "ULTRASND.INI").toPath(), "#==============================\r\n# Ver:     2.1\r\n# Title:   ULTRASOUND Patch Library for Windows\r\n[Ultrasound]\r\nPatchDir=C:\\ULTRASND\\MIDI\\\r\n");
		assertEquals("2.1", org.dbgl.util.MidiRoms.patchVersion(dir));
		java.nio.file.Files.writeString(new File(dir, "ULTRASND.INI").toPath(), "[Ultrasound]\r\n# Ver: 9.9\r\n");
		assertNull(org.dbgl.util.MidiRoms.patchVersion(dir)); // not in its head: no version
	}

	/** alpha 47: MT-32 ROMs recognised by their checksums, as DOSBox does it (Munt): a model needs its control and its PCM ROM */
	@Test
	public void testMt32RomsByChecksum() {
		String ctrl107 = "b083518fffb7f66b03c23b7eb4f868e62dc5a987", ctrlCm102 = "a439fbb390da38cada95a7cbb1d6ca199cd66ef8";
		String pcmMt32 = "f6b1eebc4b2d200ec6d3d21d51325d5b48c60252", pcmCm32l = "289cc298ad532b702461bfc738009d9ebe8025ea", pcmCm32lHigh = "3ad889fde5db5b6437cbc2eb6e305312fec3df93";
		assertEquals(java.util.Set.of("MT-32 v1.07"), org.dbgl.util.MidiRoms.mt32ModelsOfSums(List.of(ctrl107, pcmMt32)));
		assertEquals(java.util.Set.of("CM-32L v1.02"), org.dbgl.util.MidiRoms.mt32ModelsOfSums(List.of(ctrlCm102, pcmCm32l)));
		assertEquals(java.util.Set.of("CM-32L v1.02", "MT-32 v1.07"), org.dbgl.util.MidiRoms.mt32ModelsOfSums(List.of(ctrl107, ctrlCm102, pcmMt32, pcmCm32lHigh)));
		assertEquals(java.util.Set.of(), org.dbgl.util.MidiRoms.mt32ModelsOfSums(List.of(ctrl107))); // no PCM ROM: nothing whole
		assertEquals(java.util.Set.of(), org.dbgl.util.MidiRoms.mt32ModelsOfSums(List.of(ctrlCm102, pcmMt32))); // the PCM ROM of the MT-32 alone is not the one of the CM-32L
		assertEquals(java.util.Set.of("MT-32 v1.07"), org.dbgl.util.MidiRoms.mt32ModelsOfSums(List.of("13f06b38f0d9e0fc050b6503ab777bb938603260", "c55e165487d71fa88bd8c5e9c083bc456c1a89aa", pcmMt32))); // halves
	}

	private static File image(long size, java.util.function.Consumer<byte[]> first, byte[] footer) throws IOException {
		File f = File.createTempFile("dbgl-geometry-", ".img");
		f.deleteOnExit();
		try (java.io.RandomAccessFile r = new java.io.RandomAccessFile(f, "rw")) {
			r.setLength(size);
			byte[] s = new byte[512];
			first.accept(s);
			r.write(s);
			if (footer != null) {
				r.seek(size - 512);
				r.write(footer);
			}
		}
		return f;
	}

	/** alpha 48: the geometry for "-size" from a partition table, a boot sector or a VHD footer; nothing from other files */
	@Test
	public void testDiskGeometry() throws IOException {
		long size = 20L * 1024 * 1024;
		File mbr = image(size, s -> {
			s[510] = 0x55;
			s[511] = (byte)0xaa;
			s[446] = (byte)0x80;
			s[446 + 4] = 0x06; // FAT16
			s[446 + 5] = 15; // end head: 16 heads
			s[446 + 6] = 63; // end sector: 63
		}, null);
		org.dbgl.util.DiskGeometry.Result r = org.dbgl.util.DiskGeometry.of(mbr);
		assertNotNull(r);
		assertEquals("mbr", r.source());
		assertEquals("512,63,16,40", r.size().toString());

		File bpb = image(size, s -> {
			s[0] = (byte)0xeb;
			s[0x0b] = 0;
			s[0x0c] = 2; // 512 bytes per sector
			s[0x18] = 32; // sectors per track
			s[0x1a] = 64; // heads
			s[510] = 0x55;
			s[511] = (byte)0xaa;
		}, null);
		assertEquals("512,32,64,20", org.dbgl.util.DiskGeometry.of(bpb).size().toString());

		byte[] footer = new byte[512];
		System.arraycopy("conectix".getBytes(StandardCharsets.ISO_8859_1), 0, footer, 0, 8);
		footer[0x38] = 0x01;
		footer[0x39] = 0x2c; // 300 cylinders
		footer[0x3a] = 4;
		footer[0x3b] = 17;
		footer[0x3f] = 2; // fixed
		r = org.dbgl.util.DiskGeometry.of(image(size + 512, s -> {}, footer));
		assertEquals("vhd", r.source());
		assertEquals("512,17,4,300", r.size().toString());
		footer[0x3f] = 3; // dynamic: not usable as it is
		assertNull(org.dbgl.util.DiskGeometry.of(image(size + 512, s -> {}, footer)));

		assertNull(org.dbgl.util.DiskGeometry.of(image(size, s -> {}, null))); // nothing in it
		assertNull(org.dbgl.util.DiskGeometry.of(image(1474560, s -> {
			s[510] = 0x55;
			s[511] = (byte)0xaa;
		}, null))); // a floppy: DOSBox knows it by its size
		assertNull(org.dbgl.util.DiskGeometry.of(new File("does-not-exist.img")));
	}

	/** alpha 48: the controller assistant changes only the lines of the binds it assigns, the others stay as DOSBox wrote them */
	@Test
	public void testMapperFileAssign() {
		String text = "hand_shutdown \"key 66 mod1\" \"stick_0 button 7 mod3\" \r\nkey_esc \"key 41\"\r\nkey_space \"key 44\" \r\nkey_lctrl \"key 224\" \r\n"
				+ "key_up \"key 82\" \r\njbutton_0_0 \"stick_0 button 0\" \r\njhat_0_0_0 \"stick_0 hat 0 1\" \r\n";
		org.dbgl.util.MapperFile m = new org.dbgl.util.MapperFile(text);
		assertEquals(List.of("key_esc", "key_space", "key_lctrl", "key_up"), m.keyEvents());
		assertNull(m.keyOf("stick_0 button 0"));
		m.assign("stick_0 button 0", "key_space");
		m.assign("stick_0 hat 0 1", "key_up");
		m.assign("stick_0 button 7", "key_esc");
		assertEquals("key_space", m.keyOf("stick_0 button 0"));
		String out = m.text();
		assertTrue(out, out.contains("\r\nkey_space \"key 44\" \"stick_0 button 0\" \r\n"));
		assertTrue(out, out.contains("\r\njbutton_0_0 \"stick_0 button 0\" \r\n")); // the emulated joystick keeps it (joysticktype=hidden)
		assertTrue(out, out.startsWith("hand_shutdown \"key 66 mod1\" \"stick_0 button 7 mod3\" \r\n")); // with Ctrl: a bind of its own
		assertTrue(out, out.contains("\r\nkey_lctrl \"key 224\" \r\n"));
		m.assign("stick_0 button 0", "key_lctrl"); // moved
		assertEquals("key_lctrl", m.keyOf("stick_0 button 0"));
		assertTrue(m.text().contains("\r\nkey_space \"key 44\" \r\n"));
		m.assign("stick_0 button 0", null); // removed
		assertNull(m.keyOf("stick_0 button 0"));
		assertEquals(7, m.eventCount());
		assertEquals(text.split("\r\n", -1).length, m.text().split("\r\n", -1).length);
		// unchanged: exactly as read
		assertEquals(text, new org.dbgl.util.MapperFile(text).text());
	}

	/** alpha 48: a changed value in the way the line was written; the end of the file as it was (no line end after "exit") */
	@Test
	public void testChangedValueKeepsItsSpacing() {
		String before = "[dos]\r\nems = false\r\nxms =true\r\n\r\n[autoexec]\r\nexit";
		String after = "[dos]\r\nems=off\r\nxms=on\r\n\r\n[autoexec]\r\nexit\r\n";
		assertEquals("[dos]\r\nems = off\r\nxms =on\r\n\r\n[autoexec]\r\nexit", org.dbgl.model.conf.ConfLayout.keep(before, after));
		assertEquals("[dos]\r\nems = off\r\nxms =on\r\n\r\n[autoexec]\r\nexit\r\n", org.dbgl.model.conf.ConfLayout.keep(before + "\r\n", after));
	}

	/** alpha 48: an eXoDOS collection: installed games with LaunchBox's data and cover, the others counted; paths from its folder */
	@Test
	public void testExoImport() throws IOException {
		File root = Files.createTempDirectory("dbgl-exo-").toFile();
		File bang = new File(root, "eXo/eXoDOS/!dos/1942");
		bang.mkdirs();
		Files.writeString(new File(bang, "1942 - The Pacific Air War (1994).bat").toPath(), "@echo off\r\n");
		Files.writeString(new File(bang, "dosbox.conf").toPath(), "[sdl]\r\nfullscreen=true\r\n\r\n[cpu]\r\ncycles=fixed 15000\r\n\r\n[dos]\r\nxms=false\r\n\r\n"
				+ "[autoexec]\r\n@echo off\r\nmount c .\\eXo\\eXoDOS\\1942\\\r\nc:\r\ncls\r\ncd 1942\r\n1942.EXE\r\nexit\r\n");
		File game = new File(root, "eXo/eXoDOS/1942/1942");
		game.mkdirs();
		Files.writeString(new File(game, "1942.EXE").toPath(), "MZ");
		File other = new File(root, "eXo/eXoDOS/!dos/keen1");
		other.mkdirs();
		Files.writeString(new File(other, "dosbox.conf").toPath(), "[autoexec]\r\nmount c .\\eXo\\eXoDOS\\keen1\\\r\n");
		File platforms = new File(root, "Data/Platforms");
		platforms.mkdirs();
		Files.writeString(new File(platforms, "MS-DOS.xml").toPath(), "<?xml version=\"1.0\" standalone=\"yes\"?>\r\n<LaunchBox>\r\n  <Game>\r\n"
				+ "    <ApplicationPath>eXo\\eXoDOS\\!dos\\1942\\1942 - The Pacific Air War (1994).bat</ApplicationPath>\r\n    <Title>1942: The Pacific Air War</Title>\r\n"
				+ "    <Developer>MicroProse</Developer>\r\n    <Publisher>MicroProse Software, Inc.</Publisher>\r\n    <ReleaseDate>1994-01-01T00:00:00-08:00</ReleaseDate>\r\n"
				+ "    <Genre>Simulation; Flight</Genre>\r\n    <Notes>A flight simulator &amp; more.</Notes>\r\n  </Game>\r\n</LaunchBox>\r\n");
		File covers = new File(root, "Images/MS-DOS/Box - Front/North America");
		covers.mkdirs();
		Files.write(new File(covers, "1942_ The Pacific Air War-01.jpg").toPath(), new byte[] {1, 2, 3});

		org.dbgl.util.ExoImport.Result r = org.dbgl.util.ExoImport.find(new File(root, "eXo/eXoDOS")); // a folder below is fine
		assertNotNull(r);
		assertEquals(root.getCanonicalFile(), r.root().getCanonicalFile());
		assertEquals(1, r.games().size());
		assertEquals(1, r.notInstalled());
		org.dbgl.util.StoreGameImport.Found f = r.games().get(0);
		assertEquals("1942: The Pacific Air War", f.title());
		assertEquals("eXoDOS", f.store());
		assertEquals("1994", f.meta().year());
		assertEquals("MicroProse", f.meta().developer());
		assertEquals("A flight simulator & more.", f.meta().notes());
		assertEquals("1942_ The Pacific Air War-01.jpg", f.meta().cover().get().getName());

		File dosboxConf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, "staging083", "", "",
			dosboxConf.getAbsolutePath());
		v.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.Profile p = org.dbgl.util.StoreGameImport.toProfile(f, v, GenericTextService.getInstance());
		assertEquals("MicroProse Software, Inc.", p.getPublisher());
		assertEquals("Simulation; Flight", p.getGenre());
		assertTrue(p.getNotes(), p.getNotes().endsWith("eXoDOS: " + f.gameDir().getPath()));
		assertEquals("1942.EXE", new File(p.getConfiguration().getAutoexec().getMain()).getName());
		assertTrue(p.getConfiguration().getAutoexec().getMountingpoints().get(0).toString(), p.getConfiguration().getAutoexec().getMountingpoints().get(0).toString().contains(new File(root, "eXo").getPath()));
		assertEquals("off", p.getConfiguration().getValue("dos", "xms")); // converted for Staging 0.83

		// alpha 53: the collection as a comparison for "Check profiles": by the exact title, the speed left out for Staging
		org.dbgl.util.ExoAdvice.setRoot(root);
		try {
			org.dbgl.util.ExoAdvice.Game g = org.dbgl.util.ExoAdvice.gameFor("1942 - The Pacific Air War");
			assertNotNull(g);
			assertEquals("1942: The Pacific Air War", g.title());
			assertNull(org.dbgl.util.ExoAdvice.gameFor("1942"));
			assertNotNull(org.dbgl.util.ExoAdvice.gameFor("keen1")); // not installed, without LaunchBox data: its folder
			List<org.dbgl.util.DBConfAdvice.Difference> diffs = org.dbgl.util.ExoAdvice.differences(g, v, v.getConfiguration());
			assertTrue(diffs.stream().anyMatch(d -> d.item().equals("xms")));
			assertFalse(diffs.stream().anyMatch(d -> d.item().equals("cycles")));
		} finally {
			org.dbgl.util.ExoAdvice.setRoot(null);
		}

		assertNull(org.dbgl.util.ExoImport.find(game)); // no collection: nothing
	}

	/**
	 * alpha 52: an own LaunchBox collection: a game with DOSBox and its own configuration (settings kept, an [autoexec] that mounts
	 * its folder), one that starts with a configuration of its own (taken as it is), eXoDOS left out, a Windows game counted
	 */
	@Test
	public void testLaunchBoxImport() throws IOException {
		File root = Files.createTempDirectory("dbgl-lb-").toFile();
		File game = new File(root, "Games/MS-DOS/Doom/BIN");
		game.mkdirs();
		Files.writeString(new File(game, "DOOM.EXE").toPath(), "MZ");
		File ownConf = new File(root, "Games/MS-DOS/Doom/doom.conf");
		Files.writeString(ownConf.toPath(), "# This is the configuration file for DOSBox 0.74-3.\r\n[sdl]\r\nfullscreen=true\r\n\r\n[cpu]\r\ncycles=fixed 20000\r\n\r\n"
				+ "[autoexec]\r\n@echo off\r\n");
		File keen = new File(root, "Games/MS-DOS/Keen");
		keen.mkdirs();
		Files.writeString(new File(keen, "KEEN1.EXE").toPath(), "MZ");
		File keenConf = new File(keen, "keen.conf");
		Files.writeString(keenConf.toPath(), "[cpu]\r\ncycles=auto\r\n\r\n[autoexec]\r\nmount c \"" + keen.getPath() + "\"\r\nc:\r\nKEEN1.EXE\r\n");
		File manual = new File(root, "Manuals/MS-DOS/Doom.pdf");
		manual.getParentFile().mkdirs();
		Files.write(manual.toPath(), new byte[] {1});
		File platforms = new File(root, "Data/Platforms");
		platforms.mkdirs();
		Files.writeString(new File(root, "Data/Emulators.xml").toPath(), "<?xml version=\"1.0\" standalone=\"yes\"?>\r\n<LaunchBox>\r\n  <Emulator>\r\n"
				+ "    <ID>11111111-2222-3333-4444-555555555555</ID>\r\n    <Title>DOSBox Staging</Title>\r\n    <ApplicationPath>Emulators\\DOSBox Staging\\dosbox.exe</ApplicationPath>\r\n"
				+ "  </Emulator>\r\n</LaunchBox>\r\n");
		Files.writeString(new File(platforms, "MS-DOS.xml").toPath(), "<?xml version=\"1.0\" standalone=\"yes\"?>\r\n<LaunchBox>\r\n"
				+ "  <Game>\r\n    <ApplicationPath>Games\\MS-DOS\\Doom\\BIN\\DOOM.EXE</ApplicationPath>\r\n    <CommandLine>-warp 1 1</CommandLine>\r\n"
				+ "    <RootFolder>Games\\MS-DOS\\Doom</RootFolder>\r\n    <DosBoxConfigurationPath>Games\\MS-DOS\\Doom\\doom.conf</DosBoxConfigurationPath>\r\n"
				+ "    <UseDosBox>true</UseDosBox>\r\n    <Title>Doom</Title>\r\n    <Developer>id Software</Developer>\r\n    <ReleaseDate>1993-12-10T00:00:00+01:00</ReleaseDate>\r\n"
				+ "    <ManualPath>Manuals\\MS-DOS\\Doom.pdf</ManualPath>\r\n    <Platform>MS-DOS</Platform>\r\n"
				+ "    <Favorite>true</Favorite>\r\n    <PlayCount>12</PlayCount>\r\n    <PlayTime>7200</PlayTime>\r\n    <Completed>true</Completed>\r\n"
				+ "    <StarRating>4</StarRating>\r\n    <LastPlayedDate>2025-03-01T20:00:00.0000000+01:00</LastPlayedDate>\r\n  </Game>\r\n"
				+ "  <Game>\r\n    <ApplicationPath>" + keenConf.getPath() + "</ApplicationPath>\r\n    <Emulator>11111111-2222-3333-4444-555555555555</Emulator>\r\n"
				+ "    <UseDosBox>false</UseDosBox>\r\n    <Title>Commander Keen</Title>\r\n    <Platform>MS-DOS</Platform>\r\n  </Game>\r\n"
				+ "  <Game>\r\n    <ApplicationPath>eXo\\eXoDOS\\!dos\\1942\\1942.bat</ApplicationPath>\r\n    <Title>1942</Title>\r\n    <Platform>MS-DOS</Platform>\r\n  </Game>\r\n"
				+ "  <Game>\r\n    <ApplicationPath>Games\\Windows\\game.exe</ApplicationPath>\r\n    <UseDosBox>false</UseDosBox>\r\n    <Title>Windows game</Title>\r\n"
				+ "    <Platform>MS-DOS</Platform>\r\n  </Game>\r\n</LaunchBox>\r\n");
		File covers = new File(root, "Images/MS-DOS/Box - Front/Europe");
		covers.mkdirs();
		Files.write(new File(covers, "Doom-01.jpg").toPath(), new byte[] {1, 2, 3});
		File work = Files.createTempDirectory("dbgl-lbwork-").toFile();

		org.dbgl.util.LaunchBoxImport.Result r = org.dbgl.util.LaunchBoxImport.find(platforms, work); // a folder below is fine
		assertNotNull(r);
		assertEquals(root.getCanonicalFile(), r.root().getCanonicalFile());
		assertEquals(2, r.games().size());
		assertEquals(1, r.exo());
		assertEquals(1, r.skipped());
		org.dbgl.util.StoreGameImport.Found k = r.games().get(0), d = r.games().get(1);
		assertEquals("Commander Keen", k.title());
		assertEquals(keenConf.getCanonicalFile(), k.confs().get(0)); // mounts by itself: as it is
		assertEquals("Doom", d.title());
		assertEquals("LaunchBox", d.store());
		assertEquals("1993", d.meta().year());
		assertEquals("id Software", d.meta().developer());
		assertEquals("Doom-01.jpg", d.meta().cover().get().getName());
		assertEquals(1, d.meta().extras().size());
		assertEquals(new File(root, "Games/MS-DOS/Doom").getCanonicalFile(), d.gameDir());
		String made = Files.readString(d.confs().get(0).toPath(), java.nio.charset.StandardCharsets.ISO_8859_1);
		assertTrue(made, made.startsWith("# This is the configuration file for DOSBox 0.74-3."));
		assertTrue(made, made.contains("cycles=fixed 20000"));
		assertFalse(made, made.contains("@echo off"));
		assertTrue(made, made.contains("mount c \"" + d.gameDir().getPath() + "\"\nc:\ncd \\BIN\nDOOM.EXE -warp 1 1\n"));

		File dosboxConf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, "staging083", "", "",
			dosboxConf.getAbsolutePath());
		v.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.Profile p = org.dbgl.util.StoreGameImport.toProfile(d, v, GenericTextService.getInstance());
		assertEquals("DOOM.EXE", new File(p.getConfiguration().getAutoexec().getMain()).getName());
		assertEquals("-warp 1 1", p.getConfiguration().getAutoexec().getParameters());
		assertTrue(p.getNotes(), p.getNotes().endsWith("LaunchBox: " + d.gameDir().getPath()));
		// what LaunchBox knew of playing it
		org.dbgl.util.StoreGameImport.Stats s = d.meta().stats();
		assertTrue(s.favorite());
		assertEquals(12, s.runs());
		assertEquals(7200, s.playSeconds());
		assertTrue(s.completed());
		assertEquals(80, s.rating());
		assertEquals(java.time.OffsetDateTime.parse("2025-03-01T20:00:00+01:00").toInstant().toEpochMilli(), s.lastPlayedMillis());
		assertTrue(p.isFavorite());
		assertEquals("80", p.getCustomInt(0));
		assertFalse(p.getStatus().isEmpty());
		assertFalse(k.meta().stats().favorite()); // none in LaunchBox
		assertEquals(-1, k.meta().stats().rating());

		assertNull(org.dbgl.util.LaunchBoxImport.find(game, work)); // no collection: nothing
	}

	/**
	 * alpha 52: profiles into LaunchBox: appended at the end, what was there stays byte for byte (with its BOM), a copy of the file
	 * before, a game there already left alone, the pictures named as LaunchBox does and not over pictures it has; read back by
	 * the import
	 */
	@Test
	public void testLaunchBoxExport() throws IOException, javax.xml.stream.XMLStreamException {
		File root = Files.createTempDirectory("dbgl-lbx-").toFile();
		File platforms = new File(root, "Data/Platforms");
		platforms.mkdirs();
		assertNull(org.dbgl.util.LaunchBoxExport.platformFile(root));
		String before = "<?xml version=\"1.0\" standalone=\"yes\"?>\r\n<LaunchBox>\r\n  <Game>\r\n    <ApplicationPath>C:\\Games\\old.exe</ApplicationPath>\r\n"
				+ "    <Title>Altes Spiel &amp; mehr</Title>\r\n    <Unknown>bleibt</Unknown>\r\n  </Game>\r\n</LaunchBox>";
		File xml = new File(platforms, "MS-DOS.xml");
		byte[] bom = {(byte)0xEF, (byte)0xBB, (byte)0xBF};
		Files.write(xml.toPath(), org.apache.commons.lang3.ArrayUtils.addAll(bom, before.getBytes(StandardCharsets.UTF_8)));
		assertEquals(xml, org.dbgl.util.LaunchBoxExport.platformFile(root));
		assertEquals(root.getCanonicalFile(), org.dbgl.util.LaunchBoxExport.rootOf(platforms).getCanonicalFile());

		File pics = Files.createTempDirectory("dbgl-lbxpic-").toFile();
		File cover = new File(pics, "cover.jpg"), shot1 = new File(pics, "a.png"), shot2 = new File(pics, "b.png");
		for (File f: new File[] {cover, shot1, shot2})
			Files.write(f.toPath(), new byte[] {1});
		File had = new File(root, "Images/MS-DOS/Box - Front/North America/Monkey Island 2_ LeChuck_s Revenge-01.jpg");
		had.getParentFile().mkdirs();
		Files.write(had.toPath(), new byte[] {9});
		java.util.List<org.dbgl.util.LaunchBoxExport.Entry> entries = java.util.List.of(
			new org.dbgl.util.LaunchBoxExport.Entry("Doom: \"Ultimate\" <1>", new File("C:\\DBGL\\launch.exe"), new File("C:\\DBGL"), "--run 7", "id Software", "GT", "1995", "Shooter",
					"Zeile 1\nZeile 2 & \u0001", null, cover, java.util.List.of(shot1, shot2)),
			new org.dbgl.util.LaunchBoxExport.Entry("Monkey Island 2: LeChuck's Revenge", new File("C:\\DBGL\\launch.exe"), new File("C:\\DBGL"), "--run 8", null, null, "", null, null, null, cover,
					java.util.List.of()));
		org.dbgl.util.LaunchBoxExport.Result r = org.dbgl.util.LaunchBoxExport.add(root, entries, true);
		assertEquals(2, r.added());
		assertEquals(0, r.already());
		org.junit.Assert.assertArrayEquals(org.apache.commons.lang3.ArrayUtils.addAll(bom, before.getBytes(StandardCharsets.UTF_8)), Files.readAllBytes(r.backup().toPath()));
		byte[] after = Files.readAllBytes(xml.toPath());
		String text = new String(after, 3, after.length - 3, StandardCharsets.UTF_8);
		assertEquals((byte)0xEF, after[0]);
		assertTrue(text.startsWith(before.substring(0, before.indexOf("</LaunchBox>"))));
		assertTrue(text.endsWith("</LaunchBox>"));
		assertFalse(text.contains("\u0001"));
		assertFalse(text.replace("\r\n", "").contains("\n"));
		java.util.List<java.util.Map<String, String>> games = new java.util.ArrayList<>();
		try (java.io.InputStream in = new java.io.FileInputStream(xml)) {
			org.dbgl.util.LaunchBoxImport.readElements(in, "Game", games::add);
		}
		assertEquals(3, games.size());
		assertEquals("bleibt", games.get(0).get("Unknown"));
		assertEquals("Doom: \"Ultimate\" <1>", games.get(1).get("Title"));
		assertEquals("--run 7", games.get(1).get("CommandLine"));
		assertEquals("Zeile 1\nZeile 2 & ", games.get(1).get("Notes").replace("\r\n", "\n"));
		assertTrue(games.get(1).get("ReleaseDate").startsWith("1995-01-01T00:00:00"));
		assertEquals("MS-DOS", games.get(1).get("Platform"));
		assertEquals("false", games.get(1).get("UseDosBox"));
		assertEquals(36, games.get(1).get("ID").length());
		assertNull(games.get(2).get("ReleaseDate"));
		File front = new File(root, "Images/MS-DOS/Box - Front");
		assertTrue(new File(front, "Doom_ _Ultimate_ _1_-01.jpg").isFile());
		assertTrue(new File(root, "Images/MS-DOS/Screenshot - Gameplay/Doom_ _Ultimate_ _1_-02.png").isFile());
		assertFalse(new File(front, "Monkey Island 2_ LeChuck_s Revenge-01.jpg").exists()); // LaunchBox has one (in a region folder)

		r = org.dbgl.util.LaunchBoxExport.add(root, entries, true); // again: nothing new
		assertEquals(0, r.added());
		assertEquals(2, r.already());
		org.junit.Assert.assertArrayEquals(after, Files.readAllBytes(xml.toPath()));

		Files.writeString(xml.toPath(), "<?xml version=\"1.0\"?>\n<LaunchBox />\n"); // an empty platform
		assertEquals(2, org.dbgl.util.LaunchBoxExport.add(root, entries, false).added());
		games.clear();
		try (java.io.InputStream in = new java.io.FileInputStream(xml)) {
			org.dbgl.util.LaunchBoxImport.readElements(in, "Game", games::add);
		}
		assertEquals(2, games.size());

		assertEquals("Ein Spiel.", org.dbgl.util.LaunchBoxExport.notesFor("Ein Spiel.\n\nGOG: C:\\GOG Games\\Doom"));
		assertEquals("", org.dbgl.util.LaunchBoxExport.notesFor("LaunchBox: /games/doom"));
		assertEquals("Hinweis: siehe Handbuch", org.dbgl.util.LaunchBoxExport.notesFor("Hinweis: siehe Handbuch"));
	}

	/** alpha 52: the games in scummvm.ini (not ScummVM itself), their titles, the command line for ScummVM, the target read back */
	@Test
	public void testScummvm() throws IOException {
		File dir = Files.createTempDirectory("dbgl-svm-").toFile();
		File ini = new File(dir, "scummvm.ini");
		Files.writeString(ini.toPath(), "[scummvm]\r\nlastselectedgame=monkey2\r\nversioninfo=2.9.1\r\n\r\n[monkey2]\r\ndescription=Monkey Island 2: LeChuck\u2019s Revenge (DOS/Deutsch)\r\n"
				+ "path=C:\\Games\\Monkey2\r\nengineid=scumm\r\ngameid=monkey2\r\nlanguage=de\r\nplatform=pc\r\n\r\n# a comment\r\n[sky]\r\ngameid=sky\r\npath=sky\r\n"
				+ "description=Beneath a Steel Sky (v0.0372 CD/DOS)\r\n\r\n[keymapper]\r\nkeymap_global_MENU=F5\r\n\r\n[bad target]\r\ngameid=x\r\n\r\n[nogame]\r\npath=x\r\n",
				StandardCharsets.UTF_8);
		java.util.List<org.dbgl.util.Scummvm.Game> games = org.dbgl.util.Scummvm.readIni(ini);
		assertEquals(2, games.size());
		assertEquals("monkey2", games.get(0).target());
		assertEquals("Monkey Island 2: LeChuck\u2019s Revenge", games.get(0).title());
		assertEquals("pc", games.get(0).platform());
		assertEquals("Beneath a Steel Sky", games.get(1).title());
		assertEquals(new File(dir, "sky"), games.get(1).path()); // relative to the file
		assertFalse(org.dbgl.util.Scummvm.returnsToLauncher(ini));
		File ini2 = new File(dir, "scummvm2.ini");
		Files.writeString(ini2.toPath(), "[monkey2]\ngui_return_to_launcher_at_exit=true\n[scummvm]\ngui_return_to_launcher_at_exit=true\n");
		assertTrue(org.dbgl.util.Scummvm.returnsToLauncher(ini2));

		String conf = org.dbgl.util.Scummvm.confOf(games.get(0), ini);
		assertEquals("monkey2", org.dbgl.util.Scummvm.valueInConf("[sdl]\r\nfullscreen=true\r\n" + conf, "target"));
		assertNull(org.dbgl.util.Scummvm.valueInConf("[dosbox]\ntarget=x\n", "target"));

		File exe = new File(dir, "scummvm");
		Files.writeString(exe.toPath(), "");
		org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("ScummVM", org.dbgl.util.Scummvm.FAMILY, "", false, false, false, null, dir.getPath(), exe.getPath(), "-f", ini.getPath());
		assertTrue(org.dbgl.util.Scummvm.is(v));
		assertTrue(org.dbgl.util.Scummvm.isExecutable(new File("ScummVM", "scummvm.exe")));
		assertFalse(org.dbgl.util.Scummvm.isExecutable(new File("dosbox.exe")));
		org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(v, null);
		p.loadConfigurationData(GenericTextService.getInstance(), conf, ini, dir);
		assertEquals("monkey2", org.dbgl.util.Scummvm.targetOf(p));
		assertEquals(java.util.List.of("--config=" + ini.getAbsolutePath(), "-f", "monkey2"), org.dbgl.util.Scummvm.arguments(p, v));
		assertNull(org.dbgl.util.DosboxVersionDetector.detect(exe, dir)); // not started to ask it
		// two profiles of the same game of ScummVM are duplicates, of another game not
		org.dbgl.model.aggregate.Profile p2 = org.dbgl.model.factory.ProfileFactory.create(v, null);
		p2.loadConfigurationData(GenericTextService.getInstance(), conf, ini, dir);
		org.dbgl.model.aggregate.Profile p3 = org.dbgl.model.factory.ProfileFactory.create(v, null);
		p3.loadConfigurationData(GenericTextService.getInstance(), org.dbgl.util.Scummvm.confOf(games.get(1), ini), ini, dir);
		assertEquals(1, org.dbgl.util.DuplicateProfiles.findLoaded(java.util.List.of(p, p2, p3)).size());

		// the update check: the version installed from scummvm.ini next to the program, the newest from the tags
		assertEquals("2.9.1", org.dbgl.util.Scummvm.installedVersion(v));
		org.json.JSONArray tags = new org.json.JSONArray("[{\"name\":\"desc/2.9.1\"},{\"name\":\"v2.9.1\"},{\"name\":\"v2026.3.0\"},{\"name\":\"v2026.4.0git\"},{\"name\":\"v2.10.0\"}]");
		org.dbgl.util.DosboxUpdateChecker.Release newest = org.dbgl.util.DosboxUpdateChecker.newestScummvmTag(tags);
		assertEquals("2026.3.0", newest.version());
		assertEquals(org.dbgl.util.Scummvm.FAMILY, newest.family());
		assertTrue(newest.assets().isEmpty()); // only its page, nothing set up
		assertTrue(org.dbgl.util.DosboxUpdateChecker.compareVersions("2026.3.0", "2.9.1") > 0);

		// the screenshots of the game: from the folder of scummvm.ini (screenshotpath), copied, only new ones of ScummVM or the game
		File portable = Files.createTempDirectory("dbgl-svmp-").toFile(), shots = new File(portable, "shots"), captures = new File(portable, "captures");
		shots.mkdirs();
		File portableExe = new File(portable, "scummvm.exe");
		Files.writeString(portableExe.toPath(), "");
		Files.writeString(new File(portable, "scummvm.ini").toPath(), "[scummvm]\nscreenshotpath=" + shots.getPath() + "\n");
		assertEquals(shots, org.dbgl.util.Scummvm.screenshotDir(portableExe));
		long start = System.currentTimeMillis();
		File old = new File(shots, "scummvm-lol-cd-00000.png"), fresh = new File(shots, "scummvm-lol-cd-00001.png"), other = new File(shots, "holiday.png"), text = new File(shots, "scummvm-log.txt");
		File otherGame = new File(shots, "scummvm-sky-00000.png"); // another game, started from ScummVM's list meanwhile
		for (File f: new File[] {old, fresh, other, text, otherGame})
			Files.write(f.toPath(), new byte[] {1});
		old.setLastModified(start - 60_000);
		assertEquals(1, org.dbgl.util.Scummvm.copyScreenshots(shots, "lol-cd", start, captures));
		assertTrue(new File(captures, fresh.getName()).isFile());
		assertTrue(fresh.isFile()); // copied, not moved
		assertEquals(0, org.dbgl.util.Scummvm.copyScreenshots(shots, "lol-cd", start, captures)); // there already
	}

	/** alpha 52: RAWG: the answers as its API gives them (search, game, screenshots), the platform filter, the source among the others */
	@Test
	public void testRawg() {
		org.json.JSONObject search = new org.json.JSONObject("{\"count\":2,\"results\":[{\"id\":53551,\"slug\":\"the-secret-of-monkey-island\",\"name\":\"The Secret of Monkey Island\","
				+ "\"released\":\"1990-10-01\",\"platforms\":[{\"platform\":{\"id\":4,\"name\":\"PC\"}},{\"platform\":{\"id\":166,\"name\":\"Commodore / Amiga\"}}]},"
				+ "{\"id\":2,\"slug\":\"x\",\"name\":\"Monkey Island 2\",\"released\":null,\"platforms\":null}]}");
		java.util.List<org.dbgl.model.WebProfile> found = org.dbgl.util.searchengine.RawgSearchEngine.parseEntries(search);
		assertEquals(2, found.size());
		assertEquals("The Secret of Monkey Island", found.get(0).getTitle());
		assertEquals("1990", found.get(0).getYear());
		assertEquals("PC, Commodore / Amiga", found.get(0).getPlatform());
		assertEquals("https://rawg.io/games/the-secret-of-monkey-island", found.get(0).getUrl());
		assertEquals("", found.get(1).getYear());

		org.dbgl.model.WebProfile game = found.get(0);
		org.dbgl.util.searchengine.RawgSearchEngine.parseDetails(game, new org.json.JSONObject("{\"id\":53551,\"slug\":\"the-secret-of-monkey-island\",\"name\":\"The Secret of Monkey Island\","
				+ "\"released\":\"1990-10-01\",\"description_raw\":\"Guybrush wants to be a pirate.\",\"rating\":4.3,\"background_image\":\"https://media.rawg.io/media/games/a/b.jpg\","
				+ "\"genres\":[{\"name\":\"Adventure\"}],\"developers\":[{\"name\":\"Lucasfilm Games\"}],\"publishers\":[{\"name\":\"Lucasfilm Games\"},{\"name\":\"U.S. Gold\"}]}"));
		assertEquals("Guybrush wants to be a pirate.", game.getNotes());
		assertEquals("Adventure", game.getGenre());
		assertEquals("Lucasfilm Games", game.getDeveloperName());
		assertEquals("Lucasfilm Games, U.S. Gold", game.getPublisherName());
		assertEquals(86, game.getRank());
		assertEquals("https://media.rawg.io/media/games/a/b.jpg", game.getCoreGameCoverUrl());

		java.util.List<org.dbgl.model.SearchEngineImageInformation> shots = org.dbgl.util.searchengine.RawgSearchEngine.parseScreenshots(new org.json.JSONObject(
			"{\"results\":[{\"id\":1,\"image\":\"https://media.rawg.io/1.jpg\"},{\"id\":2,\"image\":\"\"},{\"id\":3,\"image\":\"https://media.rawg.io/3.jpg\"},{\"id\":4,\"image\":\"https://media.rawg.io/4.jpg\"}]}"), 2);
		assertEquals(2, shots.size());
		assertEquals("https://media.rawg.io/3.jpg", shots.get(1).getUrl());

		assertEquals(java.util.Set.of(4), org.dbgl.util.searchengine.RawgSearchEngine.platformIds(new String[] {"PC DOS", "Windows"}));
		assertEquals(java.util.Set.of(166), org.dbgl.util.searchengine.RawgSearchEngine.platformIds(new String[] {"166"}));
		assertNotNull(org.dbgl.util.searchengine.WebSearchEngine.getBySimpleName("rawg"));
		assertTrue(SettingsService.availableWebSearchEngines().indexOf(org.dbgl.util.searchengine.WebSearchEngine.getBySimpleName("rawg"))
				< SettingsService.availableWebSearchEngines().indexOf(org.dbgl.util.searchengine.WebSearchEngine.getBySimpleName("mobygames"))); // MobyGames stays last
	}

	/** alpha 52: the backups of saved games move from next to the screenshots to savegames\<number>: nothing may get lost */
	@Test
	public void testSavegamesMove() throws Exception {
		File dir = Files.createTempDirectory("dbgl-sgmove").toFile();
		org.dbgl.model.aggregate.Profile p = null;
		File kept = null;
		try {
			File game = new File(dir, "game");
			game.mkdirs();
			File conf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
			org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9400, "Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
				conf.getPath(), null, null, null, 0);
			p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
			p.setId(9400);
			p.setConfigurationFileLocation(new File(dir, "9400.conf").getPath());
			p.getConfiguration().getAutoexec().addMount("mount C \"" + game.getPath() + "\"");
			p.setCapturesById();
			org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures());
			org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.SavegameBackup.dir(p));
			// as an earlier alpha left them: two backups and the settings next to the screenshots
			File old = org.dbgl.util.SavegameBackup.oldDir(p);
			old.mkdirs();
			Files.writeString(new File(old, "savegames.properties").toPath(), "enabled=true\npatterns=*.SAV\nkeep=1\n");
			for (String n: new String[] {"20261101-100000.zip", "20261102-100000.zip"})
				try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(new File(old, n).toPath()))) {
					z.putNextEntry(new java.util.zip.ZipEntry("SAVE1.SAV"));
					z.write(n.getBytes());
					z.closeEntry();
				}
			assertTrue(org.dbgl.util.SavegameBackup.needsMove(p));
			assertEquals(2, org.dbgl.util.SavegameBackup.backups(p).size()); // shown from the earlier place before the move
			assertTrue(org.dbgl.util.SavegameBackup.load(p).enabled()); // and its settings count
			// packed once before the first move, locked
			File root = org.dbgl.util.SavegameBackup.dir(p).getParentFile();
			new File(root, "before-move.txt").delete();
			File packs = new File(dir, "backups");
			File pack = org.dbgl.util.SavegameBackup.packEarlierPlaces(java.util.List.of(p), packs);
			assertNotNull(pack);
			assertEquals(3, org.dbgl.util.archive.ZipUtils.readEntriesInZip(pack).size());
			assertTrue(org.dbgl.util.BackupCatalog.isLocked(pack));
			assertNull(org.dbgl.util.SavegameBackup.packEarlierPlaces(java.util.List.of(p), packs)); // only once
			new File(root, "before-move.txt").delete();
			// copied and checked, the earlier ones untouched
			org.dbgl.util.SavegameBackup.Moved moved = org.dbgl.util.SavegameBackup.moveToNewPlace(p);
			assertEquals(3, moved.copied());
			assertEquals(0, moved.failed());
			assertFalse(org.dbgl.util.SavegameBackup.needsMove(p));
			assertEquals(3, old.list().length);
			assertEquals(2, org.dbgl.util.SavegameBackup.backups(p).size()); // each once
			File newPlace = org.dbgl.util.SavegameBackup.dir(p);
			assertTrue(org.dbgl.util.SavegameBackup.backups(p).stream().allMatch(f -> f.getParentFile().equals(newPlace)));
			assertEquals(0, org.dbgl.util.SavegameBackup.moveToNewPlace(p).copied()); // again: nothing to do
			// a new backup with keep 1 removes only at the new place; what was moved does not come back from the earlier place
			Files.writeString(new File(game, "SAVE1.SAV").toPath(), "now");
			assertNotNull(org.dbgl.util.SavegameBackup.backup(p, null));
			assertEquals(3, old.list().length);
			assertEquals(1, org.dbgl.util.SavegameBackup.backups(p).size());
			// alpha 56: all profiles set up at once: unchanged is not made again, a change is
			assertEquals(1, org.dbgl.util.SavegameBackup.setUp(java.util.List.of(p)).size());
			org.dbgl.util.SavegameBackup.AllResult all = org.dbgl.util.SavegameBackup.backupAll(java.util.List.of(p), null);
			assertEquals(1, all.unchanged().size());
			assertTrue(all.made().isEmpty() && all.failed().isEmpty());
			Files.writeString(new File(game, "SAVE1.SAV").toPath(), "later");
			all = org.dbgl.util.SavegameBackup.backupAll(java.util.List.of(p), null);
			assertEquals(1, all.made().size());
			assertEquals(1, org.dbgl.util.SavegameBackup.backups(p).size()); // keeps its number
			// back on an earlier alpha: it makes one at the earlier place; shown, and moved the next time
			try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(new File(old, "20261120-100000.zip").toPath()))) {
				z.putNextEntry(new java.util.zip.ZipEntry("SAVE1.SAV"));
				z.write("old alpha".getBytes());
				z.closeEntry();
			}
			assertTrue(org.dbgl.util.SavegameBackup.needsMove(p));
			assertEquals(2, org.dbgl.util.SavegameBackup.backups(p).size());
			assertEquals(1, org.dbgl.util.SavegameBackup.moveToNewPlace(p).copied());
			// deleted by hand: at both places
			File oldOne = new File(org.dbgl.util.SavegameBackup.dir(p), "20261120-100000.zip");
			org.dbgl.util.SavegameBackup.delete(p, oldOne);
			assertFalse(oldOne.exists());
			assertFalse(new File(old, "20261120-100000.zip").exists());
			// the list of the page: everything read at once, the same backups
			assertEquals(org.dbgl.util.SavegameBackup.backups(p).size(), org.dbgl.util.SavegameBackup.list(p).size());
			// before deleting the profile (with its screenshots): its backups counted, and packed at both places in a locked ZIP file
			org.dbgl.util.SavegameBackup.WithBackups with = org.dbgl.util.SavegameBackup.withBackups(java.util.List.of(p));
			assertEquals(1, with.profiles().size());
			assertEquals(org.dbgl.util.SavegameBackup.backups(p).size(), with.count());
			assertTrue(with.size() > 0);
			File deleted = org.dbgl.util.SavegameBackup.packBeforeDelete(with.profiles(), packs);
			assertNotNull(deleted);
			assertTrue(deleted.getName().startsWith("dbgl-savegames-deleted-profiles-"));
			assertTrue(org.dbgl.util.BackupCatalog.isLocked(deleted));
			java.util.List<String> names = org.dbgl.util.archive.ZipUtils.readEntriesInZip(deleted).stream().map(Object::toString).toList();
			assertTrue(names.toString(), names.stream().allMatch(n -> n.startsWith("9400 ")));
			assertTrue(names.toString(), names.stream().anyMatch(n -> n.contains("/earlier/")));
			assertEquals(newPlace.list().length + old.list().length, names.size());
			assertNull(org.dbgl.util.SavegameBackup.packBeforeDelete(java.util.List.of(), packs)); // none: no file
			// the profile deleted, its backups kept: copied into savegames\deleted (not a number), its own folder gone
			java.util.Set<String> expected = new java.util.TreeSet<>(java.util.Arrays.asList(newPlace.list()));
			expected.addAll(java.util.Arrays.asList(old.list()));
			int oldCount = old.list().length;
			kept = org.dbgl.util.SavegameBackup.keepOfDeleted(p);
			assertNotNull(kept);
			assertEquals(org.dbgl.util.SavegameBackup.DELETED, kept.getParentFile().getName());
			assertTrue(kept.getName().startsWith("9400 "));
			assertEquals(expected, new java.util.TreeSet<>(java.util.Arrays.asList(kept.list())));
			assertFalse(newPlace.exists());
			assertEquals(oldCount, old.list().length); // the earlier place only goes with the screenshots
			// in the window of the backups: the ZIP file of the deleted profiles and the kept folder, which can be deleted there
			assertEquals(org.dbgl.util.BackupCatalog.Kind.SAVEGAMES, org.dbgl.util.BackupCatalog.kindOf(deleted.getName()));
			File keptNow = kept;
			java.util.List<org.dbgl.util.BackupCatalog.Backup> listed = org.dbgl.util.BackupCatalog.list(java.util.List.of(kept.getParentFile()));
			assertTrue(listed.toString(), listed.stream().anyMatch(b -> b.file().equals(keptNow) && (b.kind() == org.dbgl.util.BackupCatalog.Kind.DELETED_SAVEGAMES)));
			File other = new File(kept.getParentFile(), "not one");
			other.mkdirs();
			assertFalse(org.dbgl.util.BackupCatalog.delete(other)); // a folder of another name stays
			org.apache.commons.io.FileUtils.deleteQuietly(other);
			assertTrue(org.dbgl.util.BackupCatalog.delete(keptNow));
			assertFalse(keptNow.exists());
		} finally {
			if (p != null) {
				org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures());
				org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.SavegameBackup.dir(p));
			}
			if (kept != null)
				org.apache.commons.io.FileUtils.deleteQuietly(kept);
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 56: the save states of DOSBox-X from the folder of the screenshots into savestates\<number>: never one lost */
	@Test
	public void testSavestatesMove() throws Exception {
		File dir = Files.createTempDirectory("dbgl-ssmove").toFile();
		File backups = new File(dir, "backups");
		java.util.List<org.dbgl.model.aggregate.Profile> profiles = new java.util.ArrayList<>();
		File packed = new File(org.dbgl.util.Savestates.root(), "before-move.txt");
		org.apache.commons.io.FileUtils.deleteQuietly(packed);
		try {
			File conf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
			org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9402, "Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
				conf.getPath(), null, null, null, 0);
			for (int id: new int[] {9402, 9403}) {
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
				p.setId(id);
				p.setTitle("Game " + id);
				p.setConfigurationFileLocation(new File(dir, id + ".conf").getPath());
				p.setCapturesById();
				org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures());
				org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.Savestates.dir(p));
				profiles.add(p);
			}
			org.dbgl.model.aggregate.Profile a = profiles.get(0), b = profiles.get(1);
			File oldA = org.dbgl.util.Savestates.oldDir(a), oldB = org.dbgl.util.Savestates.oldDir(b);
			assertEquals(new File(a.getCanonicalCaptures(), "savestates"), oldA);
			assertEquals(new File(org.dbgl.util.Savestates.root(), "9402"), org.dbgl.util.Savestates.dir(a));
			// nothing anywhere: DOSBox-X gets the new place
			assertEquals(org.dbgl.util.Savestates.dir(a), org.dbgl.util.ExecuteUtils.savestatesDir(a));
			assertFalse(org.dbgl.util.Savestates.needsMove(a));
			assertEquals(org.dbgl.util.Savestates.Moved.NOTHING, org.dbgl.util.Savestates.moveToNewPlace(a));
			// A: two states, one in a folder below; B: three, one of them at the new place already (same), one there different
			new File(oldA, "slot").mkdirs();
			Files.writeString(new File(oldA, "1.sav").toPath(), "state A1");
			Files.writeString(new File(oldA, "slot/2.sav").toPath(), "state A2, longer");
			new File(oldA, "empty").mkdirs();
			new File(oldB, "sub").mkdirs();
			Files.writeString(new File(oldB, "same.sav").toPath(), "same");
			Files.writeString(new File(oldB, "other.sav").toPath(), "old one");
			Files.writeString(new File(oldB, "sub/new.sav").toPath(), "to copy");
			// a third profile with the folder of screenshots of A (e.g. from an import): A's save states stay where they are, for both
			org.dbgl.model.aggregate.Profile c = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
			c.setId(9404);
			c.setTitle("Game 9404");
			c.setCapturesFileLocation(a.getCapturesString());
			assertEquals(oldA, org.dbgl.util.Savestates.oldDir(c));
			assertEquals(java.util.List.of(), org.dbgl.util.Savestates.toMove(java.util.List.of(a, c)).profiles());
			assertEquals(java.util.List.of(a), org.dbgl.util.Savestates.toMove(java.util.List.of(a)).profiles());
			File nowB = org.dbgl.util.Savestates.dir(b);
			nowB.mkdirs();
			Files.writeString(new File(nowB, "same.sav").toPath(), "same");
			Files.writeString(new File(nowB, "other.sav").toPath(), "new one");
			new File(oldA, "1.sav").setLastModified(1_700_000_000_000L);
			// not moved yet: DOSBox-X keeps the earlier place of A (none seems lost); B has states at the new place, that one
			assertEquals(oldA, org.dbgl.util.ExecuteUtils.savestatesDir(a));
			assertEquals(nowB, org.dbgl.util.ExecuteUtils.savestatesDir(b));
			assertEquals(5, org.dbgl.util.Savestates.files(b).size()); // both places
			org.dbgl.util.Savestates.ToMove todo = org.dbgl.util.Savestates.toMove(profiles);
			assertEquals(2, todo.profiles().size());
			assertEquals(5, todo.files());
			// once before the first move: all of them in a locked ZIP file, checked
			assertFalse(org.dbgl.util.Savestates.packedBefore());
			File zip = org.dbgl.util.Savestates.packEarlierPlaces(profiles, backups);
			assertNotNull(zip);
			assertTrue(zip.getName(), zip.getName().startsWith(org.dbgl.util.Savestates.PACK_PREFIX));
			assertEquals(org.dbgl.util.BackupCatalog.Kind.SAVESTATES, org.dbgl.util.BackupCatalog.kindOf(zip.getName()));
			assertTrue(org.dbgl.util.BackupCatalog.isLocked(zip));
			try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(zip)) {
				assertEquals("state A2, longer", new String(z.getInputStream(z.getEntry("9402/slot/2.sav")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
				assertNotNull(z.getEntry("9403/sub/new.sav"));
				assertEquals(5, z.size());
			}
			assertTrue(org.dbgl.util.Savestates.packedBefore());
			assertNull(org.dbgl.util.Savestates.packEarlierPlaces(profiles, backups)); // only once
			// A: nothing at the new place, the same drive: the folder in one step
			org.dbgl.util.Savestates.Moved movedA = org.dbgl.util.Savestates.moveToNewPlace(a);
			assertEquals(2, movedA.moved());
			assertTrue(movedA.complete());
			File nowA = org.dbgl.util.Savestates.dir(a);
			assertEquals("state A1", Files.readString(new File(nowA, "1.sav").toPath()));
			assertEquals("state A2, longer", Files.readString(new File(nowA, "slot/2.sav").toPath()));
			assertEquals(1_700_000_000_000L, new File(nowA, "1.sav").lastModified());
			assertFalse(oldA.exists());
			assertTrue(a.getCanonicalCaptures().isDirectory()); // the screenshots stay where they are
			assertEquals(nowA, org.dbgl.util.ExecuteUtils.savestatesDir(a));
			assertFalse(org.dbgl.util.Savestates.needsMove(a));
			// B: file by file; the same one: the original goes; another one of that name: both stay; the new one: copied
			org.dbgl.util.Savestates.Moved movedB = org.dbgl.util.Savestates.moveToNewPlace(b);
			assertEquals(1, movedB.moved());
			assertEquals(1, movedB.same());
			assertEquals(java.util.List.of(new File(oldB, "other.sav")), movedB.conflicts());
			assertTrue(movedB.failed().isEmpty());
			assertEquals("to copy", Files.readString(new File(nowB, "sub/new.sav").toPath()));
			assertEquals("new one", Files.readString(new File(nowB, "other.sav").toPath())); // never replaced
			assertEquals("old one", Files.readString(new File(oldB, "other.sav").toPath())); // never removed
			assertFalse(new File(oldB, "same.sav").exists());
			assertFalse(new File(oldB, "sub").exists()); // empty folders go, nothing else
			assertTrue(org.dbgl.util.Savestates.needsMove(b)); // tried again next time, and told while it stays
			// copy only (another drive): a leftover that came later (e.g. an earlier version was started again)
			org.dbgl.util.Savestates.copyOnlyForTests(true);
			try {
				Files.createDirectories(oldA.toPath());
				Files.writeString(new File(oldA, "3.sav").toPath(), "later");
				org.dbgl.util.Savestates.Moved later = org.dbgl.util.Savestates.moveToNewPlace(a);
				assertEquals(1, later.moved());
				assertEquals("later", Files.readString(new File(nowA, "3.sav").toPath()));
				assertFalse(oldA.exists());
				for (File f: org.apache.commons.io.FileUtils.listFiles(org.dbgl.util.Savestates.root(), null, true))
					assertFalse(f.getPath(), f.getName().endsWith(".dbgl-part"));
				// alpha 56: an empty folder left at the earlier place (alpha 55 made one before each start) goes, one with a file stays
				new File(oldA, "slot").mkdirs();
				assertEquals(1, org.dbgl.util.Savestates.removeEmptyEarlierFolders(java.util.List.of(a)));
				assertFalse(oldA.exists());
				new File(oldA, "slot").mkdirs();
				Files.writeString(new File(oldA, "slot/4.sav").toPath(), "keep");
				assertEquals(0, org.dbgl.util.Savestates.removeEmptyEarlierFolders(java.util.List.of(a)));
				assertTrue(new File(oldA, "slot/4.sav").isFile());
				org.apache.commons.io.FileUtils.deleteQuietly(oldA);
			} finally {
				org.dbgl.util.Savestates.copyOnlyForTests(false);
			}
			// deleted: kept with both places (the earlier one in "earlier"), then gone from both
			File kept = org.dbgl.util.Savestates.keepOfDeleted(b);
			try {
				assertEquals("new one", Files.readString(new File(kept, "other.sav").toPath()));
				assertEquals("old one", Files.readString(new File(kept, "earlier/other.sav").toPath()));
				assertEquals("to copy", Files.readString(new File(kept, "sub/new.sav").toPath()));
				java.util.List<org.dbgl.util.BackupCatalog.Backup> listed = org.dbgl.util.BackupCatalog.list(org.dbgl.util.BackupCatalog.folders());
				assertTrue(listed.toString(), listed.stream().anyMatch(x -> x.file().getName().equals(kept.getName()) && (x.kind() == org.dbgl.util.BackupCatalog.Kind.DELETED_SAVESTATES)));
				org.dbgl.util.Savestates.deleteAll(b);
				assertFalse(nowB.exists());
				assertFalse(oldB.exists());
				assertTrue(org.dbgl.util.Savestates.files(b).isEmpty());
			} finally {
				org.apache.commons.io.FileUtils.deleteQuietly(kept);
			}
		} finally {
			for (org.dbgl.model.aggregate.Profile p: profiles) {
				org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures());
				org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.Savestates.dir(p));
			}
			org.apache.commons.io.FileUtils.deleteQuietly(packed);
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 56: the automatic backup takes the save states in their own folder if wanted (as the screenshots, unless set) */
	@Test
	public void testLastLogWithoutStatusWindow() {
		// alpha 58: a DOSBox without the status window of DBGL (official, SVN, Daum, ECE): its output is kept for "Last DOSBox log"
		org.dbgl.gui.DosboxStatusWindow.rememberLast("dosbox -conf a.conf", java.util.List.of("DOSBox version SVN-Daum", "Save failed! - x"), 3);
		String kept = org.dbgl.gui.DosboxStatusWindow.lastPlain();
		assertNotNull(kept);
		assertTrue(kept, kept.contains("dosbox -conf a.conf"));
		assertTrue(kept, kept.contains("DOSBox version SVN-Daum" + System.lineSeparator() + "Save failed! - x"));
		assertTrue(kept, kept.contains("(exit code 3)"));
	}

	/** alpha 58: a small CD image (2048 bytes a sector): the files at the top, or in one folder below it */
	static byte[] smallCd(String folder, java.util.Map<String, byte[]> files, boolean bootable) {
		final int S = 2048;
		int first = 20, sectors = first + files.size() + 1;
		byte[] img = new byte[sectors * S];
		java.util.function.BiConsumer<Integer, Integer> both32 = (at, v) -> {
			for (int i = 0; i < 4; i++) {
				img[at + i] = (byte)(v >> (8 * i));
				img[at + 7 - i] = (byte)(v >> (8 * i));
			}
		};
		java.util.function.Function<Object[], Integer> record = r -> {
			int at = (Integer)r[0];
			byte[] id = (byte[])r[4];
			int len = 33 + id.length + ((id.length % 2 == 0) ? 1: 0);
			img[at] = (byte)len;
			both32.accept(at + 2, (Integer)r[1]);
			both32.accept(at + 10, (Integer)r[2]);
			img[at + 18] = 99;
			img[at + 19] = 4;
			img[at + 20] = 23;
			img[at + 25] = (byte)(int)(Integer)r[3];
			img[at + 28] = 1;
			img[at + 31] = 1;
			img[at + 32] = (byte)id.length;
			java.lang.System.arraycopy(id, 0, img, at + 33, id.length);
			return len;
		};
		int pvd = 16 * S;
		img[pvd] = 1;
		java.lang.System.arraycopy("CD001".getBytes(StandardCharsets.US_ASCII), 0, img, pvd + 1, 5);
		img[pvd + 6] = 1;
		both32.accept(pvd + 80, sectors);
		img[pvd + 129] = 8;
		img[pvd + 130] = 8;
		record.apply(new Object[] {pvd + 156, 18, S, 2, new byte[] {0}});
		// sector 17: the boot record of El Torito, or the end of the descriptors
		img[17 * S] = (byte)(bootable ? 0: 255);
		java.lang.System.arraycopy("CD001".getBytes(StandardCharsets.US_ASCII), 0, img, 17 * S + 1, 5);
		img[17 * S + 6] = 1;
		if (bootable)
			java.lang.System.arraycopy("EL TORITO SPECIFICATION".getBytes(StandardCharsets.US_ASCII), 0, img, 17 * S + 7, 23);
		int root = 18 * S, sub = 19 * S;
		int at = root;
		at += record.apply(new Object[] {at, 18, S, 2, new byte[] {0}});
		at += record.apply(new Object[] {at, 18, S, 2, new byte[] {1}});
		int dir = root;
		if (folder != null) {
			record.apply(new Object[] {at, 19, S, 2, folder.getBytes(StandardCharsets.US_ASCII)});
			at = sub;
			at += record.apply(new Object[] {at, 19, S, 2, new byte[] {0}});
			at += record.apply(new Object[] {at, 18, S, 2, new byte[] {1}});
			dir = sub;
		}
		int sector = first;
		for (java.util.Map.Entry<String, byte[]> f: files.entrySet()) {
			at += record.apply(new Object[] {at, sector, f.getValue().length, 0, (f.getKey() + ";1").getBytes(StandardCharsets.US_ASCII)});
			java.lang.System.arraycopy(f.getValue(), 0, img, sector * S, f.getValue().length);
			sector++;
		}
		assertTrue(at - dir < S);
		return img;
	}

	/**
	 * A VHD of the kind DOSBox-X writes with VHDMAKE: the footer, the header "cxsparse", the table, the two names of the
	 * image it is built on (full path and from its own folder), then a block with its bitmap for each block that has a
	 * sector differing from the base, and the footer again. Type 4 (differences) or 3 (dynamic, base all zeros).
	 */
	private static byte[] vhdOfBlocks(byte[] base, byte[] disk, int type, String absoluteParent, String relativeParent) throws IOException {
		int blockSize = 2 * 1024 * 1024, spb = blockSize / 512, bitmapBytes = 512, blocks = (disk.length + blockSize - 1) / blockSize;
		int tableBytes = ((blocks * 4 + 511) / 512) * 512;
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		java.nio.ByteBuffer footer = java.nio.ByteBuffer.allocate(512);
		footer.put("conectix".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(2).putInt(0x10000).putLong(512);
		footer.putLong(48, disk.length).putLong(40, disk.length).putInt(60, type);
		java.nio.ByteBuffer header = java.nio.ByteBuffer.allocate(1024);
		header.put("cxsparse".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putLong(-1L).putLong(1536).putInt(0x10000).putInt(blocks).putInt(blockSize);
		int namesAt = 1536 + tableBytes, firstBlockAt = namesAt + 1024;
		byte[] abs = absoluteParent == null ? new byte[0]: absoluteParent.getBytes(java.nio.charset.StandardCharsets.UTF_16LE);
		byte[] rel = relativeParent == null ? new byte[0]: relativeParent.getBytes(java.nio.charset.StandardCharsets.UTF_16LE);
		if (abs.length > 0)
			header.position(576).put("W2ku".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(512).putInt(abs.length).putInt(0).putLong(namesAt);
		if (rel.length > 0)
			header.position(600).put("W2ru".getBytes(java.nio.charset.StandardCharsets.US_ASCII)).putInt(512).putInt(rel.length).putInt(0).putLong(namesAt + 512);
		java.nio.ByteBuffer table = java.nio.ByteBuffer.allocate(tableBytes);
		java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
		for (int b = 0; b < blocks; b++) {
			byte[] bitmap = new byte[bitmapBytes], block = new byte[blockSize];
			boolean any = false;
			for (int i = 0; i < spb; i++) {
				int at = b * blockSize + i * 512;
				if (at >= disk.length)
					break;
				byte[] now = Arrays.copyOfRange(disk, at, at + 512), was = base == null ? new byte[512]: Arrays.copyOfRange(base, at, at + 512);
				if (!Arrays.equals(now, was)) {
					bitmap[i / 8] |= (byte)(0x80 >> (i % 8));
					System.arraycopy(now, 0, block, i * 512, 512);
					any = true;
				}
			}
			if (any) {
				table.putInt((firstBlockAt + data.size()) / 512);
				data.write(bitmap);
				data.write(block);
			} else
				table.putInt(0xFFFFFFFF);
		}
		while (table.hasRemaining())
			table.putInt(0xFFFFFFFF);
		out.write(footer.array());
		out.write(header.array());
		out.write(table.array());
		out.write(Arrays.copyOf(abs, 512));
		out.write(Arrays.copyOf(rel, 512));
		out.write(data.toByteArray());
		out.write(footer.array());
		return out.toByteArray();
	}

	private static byte[] readAll(org.dbgl.util.fat.BlockDevice d, int step) throws IOException {
		byte[] all = new byte[(int)d.getSize()];
		for (int at = 0; at < all.length; at += step) {
			java.nio.ByteBuffer part = java.nio.ByteBuffer.wrap(all, at, Math.min(step, all.length - at));
			d.read(at, part);
		}
		return all;
	}

	@Test
	public void testVhdDisk() throws Exception {
		// alpha 58: the hard disk file of a game on a Windows 95/98 holds only the sectors that differ from the Windows; read
		// together with it, it is the whole disk
		File dir = Files.createTempDirectory("dbglvhd").toFile(), moved = Files.createTempDirectory("dbglvhdmoved").toFile();
		try {
			byte[] windows = Files.readAllBytes(unzipToTemp("win95-hdd.img.gz").toPath());
			File base = new File(dir, "base.vhd"), game = new File(dir, "game.vhd");
			byte[] fixed = Arrays.copyOf(windows, windows.length + 512);
			System.arraycopy("conectix".getBytes(java.nio.charset.StandardCharsets.US_ASCII), 0, fixed, windows.length, 8);
			java.nio.ByteBuffer.wrap(fixed).putLong(windows.length + 48, windows.length).putInt(windows.length + 60, 2);
			Files.write(base.toPath(), fixed);
			assertEquals(2, org.dbgl.util.fat.VhdDisk.type(base));
			// the game changed sectors in three blocks, among them the very last sector, and left the others
			byte[] played = windows.clone();
			for (int sector: new int[] {5000, 5001, 9000, windows.length / 512 - 1})
				Arrays.fill(played, sector * 512, sector * 512 + 512, (byte)(sector % 251 + 1));
			played[4200 * 512 + 17] ^= 0x55; // a single byte
			Files.write(game.toPath(), vhdOfBlocks(windows, played, 4, "X:\\somewhere\\else\\base.vhd", ".\\base.vhd"));
			assertEquals(4, org.dbgl.util.fat.VhdDisk.type(game));
			assertEquals(0, org.dbgl.util.fat.VhdDisk.type(new File(dir, "none.vhd")));
			for (int step: new int[] {512, 4096, 1000, 70000}) { // whole sectors, and reads that begin and end inside one
				org.dbgl.util.fat.BlockDevice d = org.dbgl.util.fat.VhdDisk.open(game);
				try {
					assertEquals(windows.length, d.getSize());
					org.junit.Assert.assertArrayEquals("step " + step, played, readAll(d, step));
				} finally {
					d.close();
				}
			}
			// the Windows on it is found through the file of the game, and "Check profiles" takes the file itself
			assertNotNull(org.dbgl.util.Win9x.read(game));
			org.dbgl.model.conf.Autoexec ofGame = new org.dbgl.model.conf.Autoexec();
			ofGame.load(org.dbgl.util.Win9xSetup.profileLines(game.getPath(), (String)null), null, null);
			assertEquals(List.of(game.getName()), org.dbgl.util.Win9x.hddImages(ofGame.getMountingpoints()).stream().map(File::getName).toList());
			// a fixed VHD and a plain image are read as they are
			org.dbgl.util.fat.BlockDevice plain = org.dbgl.util.fat.VhdDisk.open(base);
			try {
				assertTrue(plain instanceof org.dbgl.util.fat.FileDisk);
			} finally {
				plain.close();
			}
			// the folder moved as a whole: the base is found next to the file, whatever its full path once was
			Files.copy(base.toPath(), new File(moved, "base.vhd").toPath());
			Files.write(new File(moved, "onlyfull.vhd").toPath(), vhdOfBlocks(windows, played, 4, dir.getPath() + "\\nowhere\\base.vhd", null));
			org.dbgl.util.fat.BlockDevice byName = org.dbgl.util.fat.VhdDisk.open(new File(moved, "onlyfull.vhd"));
			try {
				org.junit.Assert.assertArrayEquals(played, readAll(byName, 65536));
			} finally {
				byName.close();
			}
			// no base: told, not read as zeros
			File orphan = new File(moved, "orphan.vhd");
			Files.write(orphan.toPath(), vhdOfBlocks(windows, played, 4, null, ".\\gone.vhd"));
			try {
				org.dbgl.util.fat.VhdDisk.open(orphan).close();
				fail("a file of differences without its base was opened");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("built on"));
			}
			assertNull(org.dbgl.util.Win9x.read(orphan));
			// a dynamic VHD (type 3): what it does not hold is empty
			File dynamic = new File(moved, "dynamic.vhd");
			Files.write(dynamic.toPath(), vhdOfBlocks(null, played, 3, null, null));
			org.dbgl.util.fat.BlockDevice dyn = org.dbgl.util.fat.VhdDisk.open(dynamic);
			try {
				org.junit.Assert.assertArrayEquals(played, readAll(dyn, 8192));
			} finally {
				dyn.close();
			}
			// what DBGL knows of the Windows of a game: the shortcuts the game added to those of its Windows, each as Windows
			// names its file, and whether DBGLSET was run there. Here the "Windows" is an empty disk and the game brought all
			File emptyDir = new File(moved, "WINX");
			assertTrue(emptyDir.mkdirs());
			byte[] nothing = new byte[windows.length + 512];
			System.arraycopy(fixed, windows.length, nothing, windows.length, 512);
			Files.write(new File(emptyDir, "base.vhd").toPath(), nothing);
			File all = new File(emptyDir, "all.vhd");
			Files.write(all.toPath(), vhdOfBlocks(new byte[windows.length], windows, 4, null, ".\\base.vhd"));
			org.dbgl.util.Win9xStart.Inside inside = org.dbgl.util.Win9xStart.inside(all);
			assertNotNull(inside);
			assertFalse(inside.setUp());
			assertEquals("WINDOWS", inside.windir().toUpperCase());
			assertFalse(inside.shortcuts().isEmpty());
			assertTrue(inside.shortcuts().stream().noneMatch(sc -> sc.startup()));
			String aLink = inside.link(inside.shortcuts().get(0));
			assertTrue(aLink, aLink.toUpperCase().startsWith("C:\\WINDOWS\\") && aLink.endsWith(".lnk") && !aLink.contains("\\\\"));
			// the same game on the Windows it really came from: nothing of its own
			assertTrue(org.dbgl.util.Win9xStart.inside(game).shortcuts().isEmpty());
			assertNull(org.dbgl.util.Win9xStart.inside(orphan));

			// the files of a game: what its hard disk file holds that its Windows does not. Here the Windows below lacks one
			// file of the game and has another with an older time; all else is the same in both
			File filesDir = new File(moved, "WINF");
			assertTrue(filesDir.mkdirs());
			byte[] older = Arrays.copyOf(windows, windows.length + 512);
			System.arraycopy(fixed, windows.length, older, windows.length, 512);
			int exe = -1, readme = -1;
			byte[] exeName = "SP2     EXE".getBytes(java.nio.charset.StandardCharsets.US_ASCII), readmeName = "README  TXT".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
			for (int i = 0; i + 32 <= windows.length; i += 32) {
				if (Arrays.equals(Arrays.copyOfRange(windows, i, i + 11), exeName))
					exe = i;
				if (Arrays.equals(Arrays.copyOfRange(windows, i, i + 11), readmeName))
					readme = i;
			}
			assertTrue((exe > 0) && (readme > 0));
			older[exe + 0x16] ^= 0x20; // written at another time
			older[readme] = (byte)0xE5; // not there
			Files.write(new File(filesDir, "base.vhd").toPath(), older);
			File withFiles = new File(filesDir, "game.vhd");
			Files.write(withFiles.toPath(), vhdOfBlocks(Arrays.copyOf(older, windows.length), windows, 4, null, ".\\base.vhd"));
			List<org.dbgl.util.Win9xFiles.Entry> own = org.dbgl.util.Win9xFiles.own(withFiles);
			assertEquals(own.toString(), 2, own.size());
			org.dbgl.util.Win9xFiles.Entry changedFile = own.stream().filter(e -> !e.added()).findFirst().orElseThrow();
			org.dbgl.util.Win9xFiles.Entry addedFile = own.stream().filter(e -> e.added()).findFirst().orElseThrow();
			assertEquals("MAKER\\SP2\\SP2.EXE", changedFile.path().toUpperCase());
			assertEquals("MAKER\\SP2\\README.TXT", addedFile.path().toUpperCase());
			assertEquals("MAKER\\SP2", addedFile.folder().toUpperCase());
			assertEquals(8, addedFile.size());
			assertFalse(addedFile.inWindows());
			File outDir = new File(moved, "out");
			assertEquals(0, org.dbgl.util.Win9xFiles.state(outDir, addedFile));
			assertEquals(2, org.dbgl.util.Win9xFiles.copy(withFiles, own, outDir));
			// against the folder they were copied to: there as they are, until one of the two changes
			assertEquals(2, org.dbgl.util.Win9xFiles.state(outDir, addedFile));
			assertEquals(2, org.dbgl.util.Win9xFiles.state(outDir, changedFile));
			File copiedExe = org.dbgl.util.Win9xFiles.target(outDir, changedFile.path());
			assertTrue(copiedExe.setLastModified(copiedExe.lastModified() - 60000));
			assertEquals(1, org.dbgl.util.Win9xFiles.state(outDir, changedFile));
			File copied = new File(outDir, addedFile.path().replace('\\', File.separatorChar));
			assertEquals("readme\r\n", Files.readString(copied.toPath()));
			assertEquals(64, org.dbgl.util.Win9xFiles.target(outDir, changedFile.path()).length());
			assertFalse(new File(copied.getPath() + ".part").exists());
			// a game that is its Windows unchanged: nothing of its own
			assertTrue(org.dbgl.util.Win9xFiles.own(game).stream().allMatch(e -> !e.added()));
			// the exchange drive: a hard disk image made of a folder of the host, with long names, folders in folders, an
			// empty file and one of several clusters - read back with the reader that reads the images of Windows
			File host = new File(moved, "host"), deep = new File(host, "Saved Games/slot one");
			assertTrue(deep.mkdirs());
			byte[] big = new byte[70000];
			new java.util.Random(7).nextBytes(big);
			Files.write(new File(host, "README.TXT").toPath(), "short".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
			Files.write(new File(host, "My long file name.sav").toPath(), big);
			Files.write(new File(host, "My long file name.bak").toPath(), new byte[0]);
			Files.write(new File(deep, "quick.sav").toPath(), "deep".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
			File exchange = org.dbgl.util.Win9xExchange.of(withFiles);
			assertEquals("game-x.img", exchange.getName());
			assertEquals(4, org.dbgl.util.Win9xExchange.create(host, exchange));
			// a folder with more files in itself than the root folder of the drive holds (512 entries, a long name takes
			// several): told, not written - a Windows 98 showed only a part of a larger root folder. One level down they fit
			File many = new File(moved, "many"), above = new File(moved, "above");
			assertTrue(many.mkdirs() && above.mkdirs());
			for (int i = 0; i < 400; i++)
				Files.write(new File(many, "A file with a long name " + i + ".dat").toPath(), new byte[] {(byte)i});
			File manyImage = new File(moved, "many-x.img");
			try {
				org.dbgl.util.Win9xExchange.create(many, manyImage);
				fail("more than the root folder holds");
			} catch (IOException e) {
				assertTrue(org.dbgl.util.Win9xExchange.isRootFull(e) && !org.dbgl.util.Win9xExchange.isTooMuch(e));
				assertFalse(manyImage.exists());
			}
			Files.move(many.toPath(), new File(above, "many").toPath());
			assertEquals(400, org.dbgl.util.Win9xExchange.create(above, manyImage));
			// as many as fit at the top: all of them there
			assertTrue(many.mkdirs());
			for (int i = 0; i < 400; i++)
				if (i >= 300)
					Files.write(new File(many, "A file with a long name " + i + ".dat").toPath(), new byte[] {(byte)i});
			assertEquals(100, org.dbgl.util.Win9xExchange.create(many, manyImage));
			org.dbgl.util.fat.BlockDevice mDisk = org.dbgl.util.fat.VhdDisk.open(manyImage);
			try {
				org.dbgl.util.fat.FatLfnDirectory mRoot = new org.dbgl.util.fat.FatFileSystem(mDisk).getRoot();
				int seenMany = 0;
				for (java.util.Iterator<org.dbgl.util.fat.FatLfnDirectoryEntry> it = mRoot.iterator(); it.hasNext();)
					if (it.next().isFile())
						seenMany++;
				assertEquals(100, seenMany);
				assertEquals(1, org.dbgl.util.Win9x.find(mRoot, "A file with a long name 399.dat").getLength());
			} finally {
				mDisk.close();
			}
			assertTrue(exchange.length() >= (32L << 20) - (1 << 20));
			assertFalse(new File(exchange.getPath() + ".part").exists());
			org.dbgl.util.fat.BlockDevice xDisk = org.dbgl.util.fat.VhdDisk.open(exchange);
			try {
				org.dbgl.util.fat.FatLfnDirectory xRoot = new org.dbgl.util.fat.FatFileSystem(xDisk).getRoot();
				java.util.Map<String, org.dbgl.util.fat.FatLfnDirectoryEntry> seen = new java.util.HashMap<>();
				for (java.util.Iterator<org.dbgl.util.fat.FatLfnDirectoryEntry> it = xRoot.iterator(); it.hasNext();) {
					org.dbgl.util.fat.FatLfnDirectoryEntry e = it.next();
					seen.put(org.dbgl.util.Win9xFiles.name(e), e);
				}
				assertTrue(seen.keySet().toString(), seen.keySet().containsAll(List.of("README.TXT", "My long file name.sav", "My long file name.bak", "Saved Games")));
				assertEquals("MYLONG~1BAK", seen.get("My long file name.bak").getShortNameAsString());
				assertEquals("MYLONG~1SAV", seen.get("My long file name.sav").getShortNameAsString());
				assertEquals(0, seen.get("My long file name.bak").getLength());
				java.io.ByteArrayOutputStream read = new java.io.ByteArrayOutputStream();
				seen.get("My long file name.sav").copyTo(read);
				org.junit.Assert.assertArrayEquals(big, read.toByteArray());
				org.dbgl.util.fat.FatLfnDirectoryEntry slot = org.dbgl.util.Win9x.find(seen.get("Saved Games").getDirectory(), "slot one");
				assertTrue((slot != null) && slot.isDirectory());
				org.dbgl.util.fat.FatLfnDirectoryEntry quick = org.dbgl.util.Win9x.find(slot.getDirectory(), "quick.sav");
				read.reset();
				quick.copyTo(read);
				assertEquals("deep", read.toString("US-ASCII"));
			} finally {
				xDisk.close();
			}
			// and of a ZIP file: unpacked for the moment, nothing of that left behind
			File zipped = new File(moved, "files.zip");
			try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(Files.newOutputStream(zipped.toPath()))) {
				zos.putNextEntry(new java.util.zip.ZipEntry("Game/Data/level one.dat"));
				zos.write(big, 0, 5000);
				zos.closeEntry();
				zos.putNextEntry(new java.util.zip.ZipEntry("Game/START.EXE"));
				zos.write(1);
				zos.closeEntry();
			}
			long tempBefore;
			try (java.util.stream.Stream<java.nio.file.Path> t = Files.list(new File(System.getProperty("java.io.tmpdir")).toPath())) {
				tempBefore = t.filter(p -> p.getFileName().toString().startsWith("dbgl-x")).count();
			}
			assertEquals(2, org.dbgl.util.Win9xExchange.createFromZip(zipped, exchange));
			try (java.util.stream.Stream<java.nio.file.Path> t = Files.list(new File(System.getProperty("java.io.tmpdir")).toPath())) {
				assertEquals(tempBefore, t.filter(p -> p.getFileName().toString().startsWith("dbgl-x")).count());
			}
			org.dbgl.util.fat.BlockDevice zDisk = org.dbgl.util.fat.VhdDisk.open(exchange);
			try {
				org.dbgl.util.fat.FatLfnDirectoryEntry g = org.dbgl.util.Win9x.find(new org.dbgl.util.fat.FatFileSystem(zDisk).getRoot(), "Game");
				assertNotNull(org.dbgl.util.Win9x.find(g.getDirectory(), "START.EXE"));
				assertEquals(5000, org.dbgl.util.Win9x.find(org.dbgl.util.Win9x.find(g.getDirectory(), "Data").getDirectory(), "level one.dat").getLength());
			} finally {
				zDisk.close();
			}
			assertEquals(withFiles.length() + exchange.length(), org.dbgl.util.DiskUsage.win9xSize(withFiles));
			assertTrue(org.dbgl.util.Win9xSetup.isFiles(host) && org.dbgl.util.Win9xSetup.isFiles(new File("a/Game.ZIP")) && !org.dbgl.util.Win9xSetup.isFiles(new File("a/game.cue")));
			// the checksum of a Windows: none noted, the one noted when it was frozen, another one after a change
			File sumBase = new File(filesDir, "base.vhd");
			assertNull(org.dbgl.util.Win9xSetup.verify(sumBase));
			org.dbgl.util.Win9xSetup.freeze(sumBase);
			assertEquals(Boolean.TRUE, org.dbgl.util.Win9xSetup.verify(sumBase));
			org.dbgl.util.Win9xSetup.Verified details = org.dbgl.util.Win9xSetup.verifyDetails(sumBase, null);
			assertTrue(details.same() && details.noted().equals(details.now()) && (details.noted().length() == 64) && (details.frozenAt() > 0));
			assertNull(org.dbgl.util.Win9xSetup.verifyDetails(new File(moved, "none/base.vhd"), null).same());
			// a path a configuration file can name whatever its charset
			assertTrue(org.dbgl.util.Win9xSetup.isPlainPath(new File("WIN9X/WIN98SE/base.vhd")) && org.dbgl.util.Win9xSetup.isPlainPath(new File("D:\\Games (old)\\w")));
			assertFalse(org.dbgl.util.Win9xSetup.isPlainPath(new File("D:\\testwin\u00f6\\WIN98SE\\base.vhd")));
			// a copy that lost the mark of the file is frozen all the same, by the checksum noted
			assertTrue(sumBase.setWritable(true));
			assertTrue(org.dbgl.util.Win9xSetup.isFrozen(sumBase));
			assertEquals(64, org.dbgl.util.Win9xSetup.checksum(sumBase).length());
			org.dbgl.util.Win9xSetup.unlock(sumBase);
			assertNull(org.dbgl.util.Win9xSetup.verify(sumBase));
			Files.writeString(new File(filesDir, org.dbgl.util.Win9xSetup.CHECKSUM).toPath(), "0".repeat(64) + " *base.vhd\n");
			assertEquals(Boolean.FALSE, org.dbgl.util.Win9xSetup.verify(sumBase));
			assertTrue(new File(filesDir, org.dbgl.util.Win9xSetup.CHECKSUM).delete());
			// the files on the exchange drive: listed with "D:\\" in front and copied into a folder "D"
			List<org.dbgl.util.Win9xFiles.Entry> onD = org.dbgl.util.Win9xFiles.exchange(withFiles);
			assertEquals(onD.toString(), 2, onD.size());
			assertTrue(onD.stream().allMatch(e -> e.path().startsWith("D:\\Game\\") && e.added() && !e.inWindows()));
			File outD = new File(moved, "outD");
			assertEquals(2, org.dbgl.util.Win9xFiles.copy(withFiles, onD, outD));
			assertEquals(5000, new File(outD, "D/Game/Data/level one.dat").length());
			assertEquals(2, org.dbgl.util.Win9xFiles.state(outD, onD.get(0)));
			org.dbgl.util.Win9xExchange.createEmpty(exchange);
			assertTrue(org.dbgl.util.Win9xFiles.exchange(withFiles).isEmpty());
			// to what is on the exchange drive: what is there stays, a file of the same name is replaced
			File moreFiles = new File(moved, "more");
			assertTrue(moreFiles.mkdirs());
			Files.writeString(new File(moreFiles, "NEW.TXT").toPath(), "n");
			assertEquals(4, org.dbgl.util.Win9xExchange.create(host, exchange));
			assertEquals(5, org.dbgl.util.Win9xExchange.createAdding(withFiles, moreFiles));
			Files.writeString(new File(moreFiles, "README.TXT").toPath(), "longer text");
			assertEquals(5, org.dbgl.util.Win9xExchange.createAdding(withFiles, moreFiles));
			List<org.dbgl.util.Win9xFiles.Entry> merged = org.dbgl.util.Win9xFiles.exchange(withFiles);
			assertEquals(11, merged.stream().filter(e -> e.path().equalsIgnoreCase("D:\\README.TXT")).findFirst().orElseThrow().size());
			assertTrue(merged.stream().anyMatch(e -> e.path().equals("D:\\Saved Games\\slot one\\quick.sav")));
			// the files picked as the savegames of the game: copies of them next to its hard disk file, for the backup of the
			// profile; brought up to date only where one is new or changed; none picked: no such folder to work on
			assertNull(org.dbgl.util.Win9xFiles.mirror(withFiles));
			org.dbgl.util.Win9xFiles.Entry onDrive = merged.stream().filter(e -> e.path().equals("D:\\NEW.TXT")).findFirst().orElseThrow();
			org.dbgl.util.Win9xFiles.pick(withFiles, List.of(addedFile, onDrive));
			File copies = org.dbgl.util.Win9xFiles.mirror(withFiles);
			assertEquals("game-saves", copies.getName());
			assertTrue(new File(copies, addedFile.path().replace('\\', File.separatorChar)).isFile() && new File(copies, "D/NEW.TXT").isFile());
			assertEquals(0, org.dbgl.util.Win9xFiles.refreshPicked(withFiles));
			assertEquals(2, org.dbgl.util.SavegameBackup.matching(copies, "**").size());
			assertTrue(new File(copies, "D/NEW.TXT").delete());
			assertEquals(1, org.dbgl.util.Win9xFiles.refreshPicked(withFiles));
			org.dbgl.util.Win9xFiles.pick(withFiles, List.of());
			assertNull(org.dbgl.util.Win9xFiles.mirror(withFiles));
			// DBGLSET was not run in this Windows; the lines that put the floppy disk of a Windows itself into drive A
			assertFalse(org.dbgl.util.Win9xStart.isSetUp(withFiles));
			// the short names of a path in that Windows, for its batch files
			assertNull(org.dbgl.util.Win9xStart.shortPath(withFiles, "D:\\NEW.TXT"));
			assertNull(org.dbgl.util.Win9xStart.shortPath(withFiles, "C:\\NOT\\THERE.EXE"));
			org.dbgl.util.Win9xFiles.Entry spaced = org.dbgl.util.Win9xFiles.own(withFiles).stream().filter(e -> e.path().contains("\\") && e.path().contains(" ")).findFirst().orElse(null);
			if (spaced != null) {
				String shortened = org.dbgl.util.Win9xStart.shortPath(withFiles, "C:\\" + spaced.path());
				assertNotNull(spaced.path(), shortened);
				assertTrue(shortened, shortened.startsWith("C:\\") && !shortened.contains(" ") && shortened.equals(shortened.toUpperCase(java.util.Locale.ROOT)));
			}
			assertEquals(List.of("imgmount -u a", "imgmount a \"W/base-a.img\" -t floppy"), org.dbgl.util.Win9xStart.baseMountLines("W/base-a.img"));
			assertEquals("base-a.img", org.dbgl.util.Win9xStart.floppyOf(new File(filesDir, "base.vhd")).getName());
			String installing = String.join("\n", org.dbgl.util.Win9xSetup.installLines());
			assertEquals(installing + "\nX\nY", org.dbgl.util.Win9xStart.afterHdLabel(installing, "X\nY", "\n")); // the label is their last line
			assertTrue(installing.indexOf("boot a:") < org.dbgl.util.Win9xStart.afterHdLabel(installing, "X", "\n").indexOf("\nX"));
			assertEquals("X", org.dbgl.util.Win9xStart.afterHdLabel("", "X", "\n"));
			assertEquals("rem own\nX", org.dbgl.util.Win9xStart.afterHdLabel("rem own", "X", "\n"));
			org.dbgl.util.Win9xExchange.createEmpty(exchange);
			org.dbgl.util.fat.BlockDevice eDisk = org.dbgl.util.fat.VhdDisk.open(exchange);
			try {
				assertNull(org.dbgl.util.Win9x.find(new org.dbgl.util.fat.FatFileSystem(eDisk).getRoot(), "Game"));
			} finally {
				eDisk.close();
			}
			assertEquals("imgmount 3 \"WIN9X/W/game-x.img\" -t hdd -fs none -ide 1s", org.dbgl.util.Win9xExchange.mountLine("WIN9X/W/game-x.img"));
			// a program for DOS or for Windows, by its header; the start of a file of the game
			byte[] mz = new byte[0x80];
			mz[0] = 'M';
			mz[1] = 'Z';
			assertTrue(org.dbgl.util.Win9xStart.isDosExe(mz));
			mz[0x3C] = 0x40;
			mz[0x40] = 'P';
			mz[0x41] = 'E';
			assertFalse(org.dbgl.util.Win9xStart.isDosExe(mz));
			mz[0x40] = 'X';
			assertTrue(org.dbgl.util.Win9xStart.isDosExe(mz));
			// a small program for DOS has something of its own at the place that tells of the header for Windows
			for (int[] junk: new int[][] {{0x34, 0x12, 0, 0}, {0x21, 0xCD, 0x4C, 0xB4}, {0xFF, 0xFF, 0xFF, 0xFF}, {0, 0, 0, 0x80}, {0x7F, 0, 0, 0}, {0x02, 0, 0, 0}}) {
				for (int i = 0; i < 4; i++)
					mz[0x3C + i] = (byte)junk[i];
				assertTrue(Arrays.toString(junk), org.dbgl.util.Win9xStart.isDosExe(mz));
			}
			for (String kind: List.of("PE0", "NE2", "NE4", "NE0", "NE1", "NE5", "LE0", "LX0")) { // the last: OS/2 and DOS extenders
				byte[] file = new byte[0x100];
				file[0] = 'M';
				file[1] = 'Z';
				file[0x3C] = 0x40;
				file[0x40] = (byte)kind.charAt(0);
				file[0x41] = (byte)kind.charAt(1);
				file[0x40 + 0x36] = (byte)(kind.charAt(2) - '0');
				assertEquals(kind, !List.of("PE0", "NE2", "NE4", "NE0").contains(kind), org.dbgl.util.Win9xStart.isDosExe(file));
			}
			assertTrue(org.dbgl.util.Win9xStart.isDosExe(new byte[] {(byte)0xE9, 0, 0, 0})); // DOS runs that as a .com file
			assertFalse(org.dbgl.util.Win9xStart.isDosExe(null));
			assertTrue(org.dbgl.util.Win9xStart.isDos(withFiles, "C:\\X\\GO.BAT") && org.dbgl.util.Win9xStart.isDos(withFiles, "C:\\WINDOWS\\Start Menu\\Go.pif"));
			assertFalse(org.dbgl.util.Win9xStart.isDos(withFiles, "C:\\WINDOWS\\Start Menu\\Go.lnk"));
			assertEquals("read", new String(org.dbgl.util.Win9xFiles.head(withFiles, addedFile.path(), 4), java.nio.charset.StandardCharsets.US_ASCII));
			assertNull(org.dbgl.util.Win9xFiles.head(withFiles, "NO\\SUCH.EXE", 4));
			// names of the image a host does not take, and the times of DOS
			assertEquals("a_b_", org.dbgl.util.Win9xFiles.hostName("a:b?. "));
			assertEquals("_", org.dbgl.util.Win9xFiles.hostName(".."));
			assertEquals(java.time.LocalDateTime.of(1998, 6, 11, 22, 22, 0), org.dbgl.util.Win9xFiles.time(((long)(((1998 - 1980) << 9) | (6 << 5) | 11) << 16) | (22 << 11) | (22 << 5)));
			assertNull(org.dbgl.util.Win9xFiles.time(0));

			// one built on another one built on the base
			byte[] later = played.clone();
			Arrays.fill(later, 100 * 512, 101 * 512, (byte)7);
			Files.write(new File(dir, "later.vhd").toPath(), vhdOfBlocks(played, later, 4, null, ".\\game.vhd"));
			org.dbgl.util.fat.BlockDevice chain = org.dbgl.util.fat.VhdDisk.open(new File(dir, "later.vhd"));
			try {
				org.junit.Assert.assertArrayEquals(later, readAll(chain, 4096));
			} finally {
				chain.close();
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
			org.apache.commons.io.FileUtils.deleteQuietly(moved);
		}
	}

	/** a registry of Windows 95/98: the keys ("A\\B") with their texts, in the format of SYSTEM.DAT */
	static byte[] registry(java.util.Map<String, java.util.Map<String, String>> keys) {
		java.util.List<String> paths = new java.util.ArrayList<>(List.of(""));
		for (String k: keys.keySet()) {
			String path = "";
			for (String part: k.split("\\\\")) {
				path = path.isEmpty() ? part: path + "\\" + part;
				if (!paths.contains(path))
					paths.add(path);
			}
		}
		java.nio.charset.Charset cs = java.nio.charset.Charset.forName("windows-1252");
		java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(256 * 1024).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		int tree = 0x20 + paths.size() * 28, blockAt = 0x20 + tree;
		b.put("CREG".getBytes(StandardCharsets.US_ASCII)).putInt(0x10000).putInt(blockAt).putInt(0).putShort((short)1);
		b.position(0x20);
		b.put("RGKN".getBytes(StandardCharsets.US_ASCII)).putInt(tree).putInt(0x20);
		for (int i = 0; i < paths.size(); i++) {
			String p = paths.get(i), up = p.contains("\\") ? p.substring(0, p.lastIndexOf('\\')): "";
			java.util.function.Function<String, Integer> at = x -> x == null ? -1: 0x20 + paths.indexOf(x) * 28;
			java.util.function.BiPredicate<String, String> below = (x, of) -> !x.isEmpty() && (x.contains("\\") ? x.substring(0, x.lastIndexOf('\\')): "").equals(of);
			String child = paths.stream().filter(x -> below.test(x, p)).findFirst().orElse(null);
			String next = p.isEmpty() ? null: paths.stream().skip(i + 1L).filter(x -> below.test(x, up)).findFirst().orElse(null);
			b.position(0x40 + i * 28);
			b.putInt(0).putInt(0).putInt(-1).putInt(p.isEmpty() ? -1: at.apply(up)).putInt(at.apply(child)).putInt(at.apply(next)).putShort((short)i).putShort((short)0);
		}
		b.position(blockAt + 0x20);
		for (int i = 0; i < paths.size(); i++) {
			String p = paths.get(i);
			byte[] name = p.substring(p.lastIndexOf('\\') + 1).getBytes(cs);
			java.util.Map<String, String> values = keys.getOrDefault(p, java.util.Map.of());
			int start = b.position();
			b.putInt(0).putShort((short)i).putShort((short)0).putInt(0).putShort((short)name.length).putShort((short)values.size()).putInt(0).put(name);
			values.forEach((k, v) -> {
				byte[] n = k.getBytes(cs), d = v.getBytes(cs);
				b.putInt(1).putInt(0).putShort((short)n.length).putShort((short)d.length).put(n).put(d);
			});
			b.putInt(start, b.position() - start);
		}
		int end = b.position();
		b.position(blockAt);
		b.put("RGDB".getBytes(StandardCharsets.US_ASCII)).putInt(end - blockAt).putInt(0).putShort((short)0).putShort((short)0);
		return Arrays.copyOf(b.array(), end);
	}

	/** alpha 59: what a Windows 95/98 has, from its registry and its files */
	@Test
	public void testWin9xEquipment() throws Exception {
		String cls = "System\\CurrentControlSet\\Services\\Class\\", current = "Software\\Microsoft\\Windows\\CurrentVersion";
		java.util.Map<String, java.util.Map<String, String>> keys = new java.util.LinkedHashMap<>();
		keys.put(current, java.util.Map.of("Version", "Windows 98", "VersionNumber", "4.10.2222", "SubVersionNumber", " A ", "ProductKey", "SECRET-KEY", "RegisteredOwner", "SECRET OWNER"));
		keys.put("Software\\Microsoft\\DirectX", java.util.Map.of("Version", "4.09.00.0904"));
		keys.put(cls + "Display\\0000", java.util.Map.of("DriverDesc", "S3 Inc. Trio32/64 PCI", "ProviderName", "Microsoft", "DriverDate", " 4-23-1999"));
		keys.put(cls + "Display\\0000\\DEFAULT", java.util.Map.of("drv", "s3mm.drv"));
		keys.put(cls + "MEDIA\\0000", java.util.Map.of("DriverDesc", "Creative Sound Blaster 16 Plug & Play"));
		keys.put(cls + "MEDIA\\0001", java.util.Map.of("DriverDesc", "Voodoo by 3Dfx", "MatchingDeviceId", "PCI\\VEN_121A&DEV_0001"));
		keys.put(cls + "MEDIA\\0002", java.util.Map.of("DriverDesc", "Microsoft Kernel Mixer", "MatchingDeviceId", "SW\\{x}"));
		keys.put("Config\\0001\\Display\\Settings", java.util.Map.of("Resolution", "800,600", "BitsPerPixel", "16"));
		byte[] file = registry(keys);
		org.dbgl.util.Win9xRegistry r = new org.dbgl.util.Win9xRegistry(file, java.nio.charset.Charset.forName("windows-1252"));
		assertEquals(List.of("Software", "System", "Config"), r.keys(""));
		assertEquals(List.of("0000", "0001", "0002"), r.keys(cls + "media")); // in any case
		assertEquals("", r.text("Software\\Gone", "x"));
		// cut off or changed anywhere: an answer or an IOException, nothing else, and no endless search
		java.util.Random random = new java.util.Random(59);
		for (int i = 0; i < 3000; i++) {
			byte[] bad = i < 1000 ? Arrays.copyOf(file, random.nextInt(file.length)): file.clone();
			for (int k = 0; (i >= 1000) && (k < 3); k++)
				bad[random.nextInt(bad.length)] = (byte)random.nextInt(256);
			try {
				org.dbgl.util.Win9xEquipment.ofRegistry(new org.dbgl.util.Win9xRegistry(bad, java.nio.charset.Charset.forName("windows-1252")));
			} catch (IOException e) {
				// told so
			}
		}

		// in a hard disk image
		File dir = Files.createTempDirectory("dbgl-w9eq-").toFile();
		try {
			File c = new File(dir, "c"), system = new File(c, "WINDOWS/SYSTEM");
			system.mkdirs();
			Files.write(new File(c, "WINDOWS/SYSTEM.DAT").toPath(), file);
			for (String s: List.of("WINDOWS/WSCRIPT.EXE", "WINDOWS/DBGLGO.VBS", "WINDOWS/SYSTEM/GLIDE2X.DLL", "WINDOWS/SYSTEM/OPENGL32.DLL", "WIN98/PRECOPY1.CAB", "WINDOWS/XCDROM.SYS", "WINDOWS/DEVLOAD.COM", "WINDOWS/COMMAND/MSCDEX.EXE")) {
				new File(c, s).getParentFile().mkdirs();
				Files.write(new File(c, s).toPath(), new byte[] {1});
			}
			File image = new File(dir, "c.img");
			org.dbgl.util.Win9xExchange.create(c, image);
			org.dbgl.util.Win9xEquipment.Report e = org.dbgl.util.Win9xEquipment.read(image, "en", true);
			java.util.Map<org.dbgl.util.Win9xEquipment.What, String> v = e.values();
			assertEquals("Windows 98 4.10.2222 A", v.get(org.dbgl.util.Win9xEquipment.What.VERSION));
			assertEquals("S3 Inc. Trio32/64 PCI (Microsoft, 1999-04-23)", v.get(org.dbgl.util.Win9xEquipment.What.GRAPHICS));
			assertEquals("800 x 600, 16", v.get(org.dbgl.util.Win9xEquipment.What.RESOLUTION));
			assertEquals("Creative Sound Blaster 16 Plug & Play", v.get(org.dbgl.util.Win9xEquipment.What.SOUND));
			assertEquals("Voodoo by 3Dfx", v.get(org.dbgl.util.Win9xEquipment.What.VOODOO));
			assertEquals("2.x", v.get(org.dbgl.util.Win9xEquipment.What.GLIDE));
			assertEquals("9.0c", v.get(org.dbgl.util.Win9xEquipment.What.DIRECTX));
			assertEquals("C:\\WIN98", v.get(org.dbgl.util.Win9xEquipment.What.SETUPFILES));
			assertEquals(org.dbgl.util.Win9xEquipment.YES, v.get(org.dbgl.util.Win9xEquipment.What.DBGLSET));
			assertEquals(org.dbgl.util.Win9xEquipment.YES, v.get(org.dbgl.util.Win9xEquipment.What.DOSCD));
			assertEquals("", v.get(org.dbgl.util.Win9xEquipment.What.DOSMOUSE));
			assertFalse(v.toString(), v.toString().contains("SECRET")); // neither the owner nor the key
			long free = Long.parseLong(v.get(org.dbgl.util.Win9xEquipment.What.FREE).split("/")[0]), total = Long.parseLong(v.get(org.dbgl.util.Win9xEquipment.What.FREE).split("/")[1]);
			assertTrue(free + "/" + total, (free > 0) && (free < total));
			assertEquals(free < (200L << 20) ? List.of(org.dbgl.util.Win9xEquipment.Hint.FREE): List.of(), e.hints());

			// one that has next to nothing
			keys.clear();
			keys.put(cls + "Display\\0000", java.util.Map.of("DriverDesc", "Standard VGA"));
			keys.put(cls + "Display\\0000\\DEFAULT", java.util.Map.of("drv", "vga.drv"));
			Files.write(new File(c, "WINDOWS/SYSTEM.DAT").toPath(), registry(keys));
			org.apache.commons.io.FileUtils.cleanDirectory(system);
			for (String s: List.of("WINDOWS/WSCRIPT.EXE", "WINDOWS/DBGLGO.VBS", "WINDOWS/COMMAND/MSCDEX.EXE"))
				Files.delete(new File(c, s).toPath());
			File bare = new File(dir, "bare.img");
			org.dbgl.util.Win9xExchange.create(c, bare);
			List<org.dbgl.util.Win9xEquipment.Hint> hints = org.dbgl.util.Win9xEquipment.read(bare, "en", true).hints();
			assertTrue(hints.toString(), hints.containsAll(List.of(org.dbgl.util.Win9xEquipment.Hint.GRAPHICS, org.dbgl.util.Win9xEquipment.Hint.VOODOO, org.dbgl.util.Win9xEquipment.Hint.DIRECTX,
				org.dbgl.util.Win9xEquipment.Hint.SOUND, org.dbgl.util.Win9xEquipment.Hint.SCRIPTINGHOST, org.dbgl.util.Win9xEquipment.Hint.DBGLSET)));
			assertEquals("without MSCDEX there is no drive", "", org.dbgl.util.Win9xEquipment.read(bare, "en", true).values().get(org.dbgl.util.Win9xEquipment.What.DOSCD));
			assertFalse(org.dbgl.util.Win9xEquipment.read(bare, "en", false).hints().contains(org.dbgl.util.Win9xEquipment.Hint.VOODOO));
			for (org.dbgl.util.Win9xEquipment.Hint h: org.dbgl.util.Win9xEquipment.Hint.values())
				assertFalse(org.dbgl.service.TextService.getInstance().get("dialog.win9xinfo.hint." + h.name().toLowerCase(java.util.Locale.ROOT)).startsWith("dialog."));
			Files.delete(new File(c, "WINDOWS/SYSTEM.DAT").toPath());
			org.dbgl.util.Win9xExchange.create(c, bare);
			assertNull(org.dbgl.util.Win9xEquipment.read(bare, "en", true));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
		for (String[] d: new String[][] {{"4.08.00.0400", "8.0"}, {"4.09.00.0902", "9.0b"}, {"4.07.00.0716", "7.0a"}, {"4.06.03.0518", "6.1a"}, {"4.05.01.1998", "5.2"}, {"", ""}, {"5.1", "5.1"}})
			assertEquals(d[1], org.dbgl.util.Win9xEquipment.directX(d[0]));
	}

	/** alpha 61: the list of tried settings: all lines can be read, and a title finds only its game */
	@Test
	public void testGameSettings() throws Exception {
		assertTrue(org.dbgl.util.GameSettings.games().size() > 100);
		for (org.dbgl.util.GameSettings.Game g: org.dbgl.util.GameSettings.games()) {
			assertFalse(g.name(), g.settings().isEmpty());
			for (String k: g.settings().keySet())
				assertTrue(g.name() + " " + k, k.matches("cycles|cycles_protected|loadfix|(dosbox|cpu|dos|midi|sblaster|gus|speaker|joystick)\\.[a-z0-9_]+"));
			org.dbgl.util.GameSettings.Game found = org.dbgl.util.GameSettings.find(g.name());
			assertNotNull(g.name(), found);
			assertEquals(g.name(), found.name()); // each one by its own name, and no other one before it
		}
		for (String[] t: new String[][] {{"The Ultimate DOOM", "DOOM"}, {"Doom 2: Hell on Earth", "DOOM II"}, {"Ultima Underworld II: Labyrinth of Worlds", "Ultima Underworld"},
				{"Chaos Engine, The", "The Chaos Engine"}, {"X-Wing (CD)", "Star Wars: X-Wing (CD-ROM)"}, {"Jurassic Park (CD-ROM)", "Jurassic Park (CD-ROM)"}, {"Jurassic Park", "Jurassic Park"}, {"Might & Magic III", "Might and Magic III: Isles of Terra"},
				{"Command and Conquer", "Command & Conquer"}, {"Joe and Mac: Caveman Ninja", "Joe & Mac: Caveman Ninja"}})
			assertEquals(t[0], t[1], org.dbgl.util.GameSettings.find(t[0]).name());
		for (String t: new String[] {"Jurassic Park CD-ROM", "Jurassic Park CDROM", "Jurassic Park (CDROM)", "Jurassic Park - CD", "Jurassic Park [CD]", "Jurassic Park (1993) (CD-Version)", "Jurassic Park - The CD-ROM Edition"})
			assertEquals(t, "Jurassic Park (CD-ROM)", org.dbgl.util.GameSettings.find(t).name());
		assertEquals("Jurassic Park (CD-ROM)", org.dbgl.util.GameSettings.find("Jurassic Park", true).name()); // a CD mounted
		for (String t: new String[] {"Descent II", "Quake II", "Doom 3", "Hexen II", "Alone in the Dark 2", "X-Wing", "Star Wars: X-Wing vs. TIE Fighter (CD-ROM)", "Der Clou! (CD-ROM)", "Grand Prix", ""})
			assertNull(t, org.dbgl.util.GameSettings.find(t));
		String data = System.getProperty("dbgl.testdata", "src/java/org/dbgl/test/data");
		// each setting of the list against the real file of DOSBox Staging 0.83: known there, and none falls out silently
		File real = new File(data, "dosbox-staging-0.83.0.conf");
		if (real.isFile()) {
			File folder = Files.createTempDirectory("dbgl-tried").toFile();
			Files.copy(real.toPath(), new File(folder, "s.conf").toPath());
			org.dbgl.model.aggregate.DosboxVersion version = org.dbgl.model.factory.DosboxVersionFactory.create("t", org.dbgl.service.SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", false, true, false, null, folder.getPath(), "", "", new File(folder, "s.conf").getPath());
			version.resetAndLoadConfiguration();
			for (org.dbgl.util.GameSettings.Game g: org.dbgl.util.GameSettings.games()) {
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(version, (org.dbgl.model.aggregate.Template)null);
				p.setTitle(g.name());
				org.dbgl.util.GameSettings.Proposal proposal = org.dbgl.util.GameSettings.proposal(p);
				for (java.util.Map.Entry<String, String> e: g.settings().entrySet()) {
					String k = e.getKey(), item = k.startsWith("cycles") ? "cpu_" + k: k.substring(k.indexOf('.') + 1);
					if (k.startsWith("cycles") && e.getValue().equals(version.getConfiguration().getValue("cpu", item)))
						continue; // the default already
					if (k.equals("loadfix") || (item.equals("mididevice") && !e.getValue().equals("none")))
						continue;
					assertTrue(g.name() + ": " + k, (proposal != null) && proposal.values().stream().anyMatch(v -> v.item().equals(item)));
				}
			}
			org.apache.commons.io.FileUtils.deleteQuietly(folder);
		}
		// and only values each version takes: the words of its own file, and no more memory than it has
		for (String[] v: new String[][] {{"DOSBox Staging", "0.82.2", data + "/dosbox-staging-0.82.2.conf"}, {"DOSBox", "0.74-3", System.getProperty("dbgl.officialconf", "src/dist/winshared/DOSBox-0.74-3/dosbox.conf")},
				{"DOSBox-X", "2026.12.01", data + "/dosbox-x-2026.10.01.conf"}, {"DOSBox SVN-Daum", "2015.01.25", data + "/dosbox-daum-2015.01.25.conf"}}) {
			assertTrue(v[2], new File(v[2]).isFile());
			File folder = Files.createTempDirectory("dbgl-tried").toFile();
			Files.copy(new File(v[2]).toPath(), new File(folder, "s.conf").toPath());
			org.dbgl.model.aggregate.DosboxVersion version = org.dbgl.model.factory.DosboxVersionFactory.create("t", v[0], v[1], false, true, false, null, folder.getPath(), "", "", new File(folder, "s.conf").getPath());
			version.resetAndLoadConfiguration();
			int values = 0;
			for (org.dbgl.util.GameSettings.Game g: org.dbgl.util.GameSettings.games()) {
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(version, (org.dbgl.model.aggregate.Template)null);
				p.setTitle(g.name());
				org.dbgl.util.GameSettings.Proposal proposal = org.dbgl.util.GameSettings.proposal(p);
				for (org.dbgl.util.GameSettings.Value s: proposal == null ? List.<org.dbgl.util.GameSettings.Value>of(): proposal.values()) {
					values++;
					org.dbgl.model.conf.ConfValueOptions.Options known = version.getConfValueOptions().get(s.section(), s.item());
					String said = v[0] + " " + v[1] + ", " + g.name() + ": " + s;
					if ((known != null) && !known.isFreeForm() && known.getValues().contains("false"))
						assertTrue(said, known.getValues().contains(s.advised()));
					if (java.util.Set.of("true", "false").contains(s.current()))
						assertTrue(said, java.util.Set.of("true", "false", "none").contains(s.advised()));
					if (s.item().equals("memsize") && !v[0].equals("DOSBox Staging") && !v[0].equals("DOSBox-X"))
						assertTrue(said, Integer.parseInt(s.advised()) <= 63);
				}
			}
			assertTrue(v[0], values > 80);
			if (v[1].equals("0.74-3")) {
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(version, (org.dbgl.model.aggregate.Template)null);
				p.setTitle("Pool of Radiance");
				p.setValue("cpu", "cputype", "386");
				assertTrue(org.dbgl.util.GameSettings.proposal(p).values().stream().anyMatch(x -> x.item().equals("cputype") && x.advised().equals("386_slow")));
			}
			org.apache.commons.io.FileUtils.deleteQuietly(folder);
		}
		java.lang.reflect.Method names = org.dbgl.util.GameSettings.class.getDeclaredMethod("candidates", String.class, String.class, boolean.class);
		names.setAccessible(true);
		assertEquals(List.of("386_slow", "386"), names.invoke(null, "386", "auto", false)); // DOSBox 0.74: its "386" is a fast one
		assertEquals(List.of("386"), names.invoke(null, "386", "auto", true));
		assertEquals("off", ((List<?>)names.invoke(null, "false", "impulse", true)).get(0));
		assertEquals("false", ((List<?>)names.invoke(null, "false", "true", true)).get(0)); // DOSBox Staging 0.82
		assertEquals("false", ((List<?>)names.invoke(null, "false", "true", false)).get(0));
	}

	/** alpha 61: the files of the user in the folder of a DOSBox: found, copied, and the paths that name them */
	@Test
	public void testDosboxHandover() throws Exception {
		// the likely one first: the newest older one of its kind
		List<org.dbgl.model.aggregate.DosboxVersion> all = new java.util.ArrayList<>();
		for (String[] v: new String[][] {{"DOSBox", "0.74-3"}, {"DOSBox Staging", "0.82.2"}, {"DOSBox Staging", "0.83.1"}, {"DOSBox Staging", "0.83.0"}, {"DOSBox-X", "2026.12.01"}})
			all.add(org.dbgl.model.factory.DosboxVersionFactory.create(v[1], v[0], v[1], false, true, false, null, "x", "", "", "x/c.conf"));
		assertEquals(List.of("0.83.0", "0.82.2", "0.83.1", "0.74-3", "2026.12.01"), org.dbgl.util.DosboxHandover.sources("DOSBox Staging", "0.83.1", null, all).stream().map(org.dbgl.model.aggregate.DosboxVersion::getVersion).toList());
		java.util.function.BiFunction<Integer, Integer, Boolean> follows = (a, b) -> org.dbgl.util.DosboxHandover.successor(all.get(a), all.get(b));
		assertTrue(follows.apply(1, 2)); // 0.82.2 -> 0.83.1
		assertFalse(follows.apply(2, 1)); // back: the profiles only if the user says so
		assertFalse(follows.apply(0, 2)); // DOSBox 0.74-3 -> DOSBox Staging
		File dir = Files.createTempDirectory("dbgl-handover").toFile().getCanonicalFile();
		try {
			File dosroot = new File(dir, "dosroot"), old = new File(dir, "DOSBox old/0.83.0"), fresh = new File(dir, "DOSBox old/0.83.1");
			java.util.function.BiConsumer<File, String[]> put = (folder, names) -> {
				try {
					for (String n: names) {
						File f = new File(folder, n.substring(0, n.indexOf('=')));
						Files.createDirectories(f.getParentFile().toPath());
						Files.writeString(f.toPath(), n.substring(n.indexOf('=') + 1));
					}
				} catch (java.io.IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
			};
			String[] shipped = {"dosbox.exe=1", "SDL2.dll=1", "resources/glshaders/crt-old.glsl=1", "resources/glshaders/crt.glsl=1", "doc/readme.txt=1"}, next = {"dosbox.exe=2", "SDL2.dll=2", "resources/glshaders/crt.glsl=2"};
			put.accept(old, shipped);
			put.accept(fresh, next);
			put.accept(old, new String[] {"mt32-roms/MT32_CONTROL.ROM=rom", "mt32-roms/MT32_PCM.ROM=pcm", "soundfonts/My font.sf2=font", "glshaders/mine.glsl=s", "plugins/Nuked.clap=p", "dosbox.conf=c",
					"dosbox-staging.conf=c", "stdout.txt=x", "capture/image.png=x", "mapper-sdl2-0.83.0.map=m", "shared.sf2=mine"});
			put.accept(fresh, new String[] {"shared.sf2=theirs", "dosbox.conf=c"});
			put.accept(new File(old, "other"), new String[] {"dosbox.exe=1", "x.rom=1"}); // another DOSBox in it: left out
			String[] mappers = {"mapper-sdl2-0.83.0.map", "mapper-sdl2-0.83.1.map"};
			java.util.function.Function<List<org.dbgl.util.DosboxHandover.Item>, java.util.Map<String, String>> shown = l -> l.stream()
					.collect(java.util.stream.Collectors.toMap(org.dbgl.util.DosboxHandover.Item::name, i -> i.state() + (i.preselected() ? " x": "") + (i.target() == null ? "": " " + i.target()), (a, b) -> a + "," + b, java.util.TreeMap::new));
			// nothing noted of the package: a shader the new one lacks may have come with the old one
			List<org.dbgl.util.DosboxHandover.Item> items = org.dbgl.util.DosboxHandover.files(old, fresh, true, List.of(new File(old, "other"), dosroot, dir), mappers);
			assertEquals("{capture=UNCLEAR, dosbox-staging.conf=PORTABLE x, glshaders=OWN x, mapper-sdl2-0.83.0.map=OWN x mapper-sdl2-0.83.1.map, mt32-roms=OWN x, plugins=OWN x, resources/glshaders=UNCLEAR, shared.sf2=DIFFERENT, soundfonts=OWN x}",
				shown.apply(items).toString());

			// noted: what came with it is known for sure, and what of it was changed
			File zip = new File(dir, "p.zip");
			try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(zip.toPath()))) {
				for (String n: shipped) {
					z.putNextEntry(new java.util.zip.ZipEntry("dosbox-0.83.0/" + n.substring(0, n.indexOf('='))));
					z.write(n.substring(n.indexOf('=') + 1).getBytes(StandardCharsets.UTF_8));
				}
			}
			org.dbgl.util.DosboxInstaller.unpack(zip, old, false);
			assertEquals(5, org.dbgl.util.DosboxPackage.read(old).size());
			put.accept(old, new String[] {"resources/glshaders/crt.glsl=changed by me", "resources/glshaders/mine2.glsl=s", "tool.exe=1"});
			items = org.dbgl.util.DosboxHandover.files(old, fresh, true, List.of(new File(old, "other")), mappers);
			assertEquals("{capture=UNCLEAR, dosbox-staging.conf=PORTABLE x, glshaders=OWN x, mapper-sdl2-0.83.0.map=OWN x mapper-sdl2-0.83.1.map, mt32-roms=OWN x, plugins=OWN x, resources/glshaders=OWN x, resources/glshaders/crt.glsl=DIFFERENT, "
					+ "shared.sf2=DIFFERENT, soundfonts=OWN x, tool.exe=UNCLEAR}", shown.apply(items).toString());

			java.util.concurrent.atomic.AtomicInteger kb = new java.util.concurrent.atomic.AtomicInteger();
			List<org.dbgl.util.DosboxHandover.Item> chosen = items.stream().filter(i -> i.preselected() || i.name().equals("shared.sf2")).toList();
			org.dbgl.util.DosboxHandover.Copied copied = org.dbgl.util.DosboxHandover.copy(old, fresh, chosen, kb, () -> false);
			assertEquals(List.of(), copied.failed());
			assertEquals(9, copied.files());
			assertEquals("rom", Files.readString(new File(fresh, "mt32-roms/MT32_CONTROL.ROM").toPath()));
			assertEquals("mine", Files.readString(new File(fresh, "shared.sf2").toPath()));
			assertEquals("theirs", Files.readString(new File(fresh, "shared.sf2.orig").toPath()));
			assertEquals("m", Files.readString(new File(fresh, "mapper-sdl2-0.83.1.map").toPath()));
			assertTrue(Files.readString(new File(fresh, "dosbox-staging.conf").toPath()).startsWith("# "));
			assertEquals("2", Files.readString(new File(fresh, "resources/glshaders/crt.glsl").toPath()));
			assertTrue(new File(old, "mt32-roms/MT32_CONTROL.ROM").isFile()); // copied, not moved
			assertEquals(List.of("capture", "resources/glshaders/crt.glsl", "tool.exe"), org.dbgl.util.DosboxHandover.files(old, fresh, true, List.of(new File(old, "other")), mappers).stream()
					.map(org.dbgl.util.DosboxHandover.Item::name).sorted().toList()); // what was taken over is not offered again

			// a folder of ROMs that is a link to another place is the user's as well
			File linked = new File(dir, "linked"), real = new File(dir, "real");
			put.accept(real, new String[] {"M.ROM=rom"});
			put.accept(linked, new String[] {"dosbox.exe=1"});
			try {
				Files.createSymbolicLink(new File(linked, "mt32-roms").toPath(), real.toPath());
				items = org.dbgl.util.DosboxHandover.files(linked, new File(dir, "none"), false, List.of(), null);
				assertEquals("[mt32-roms/M.ROM]", items.get(0).files().toString());
				assertTrue(items.get(0).preselected() && items.get(0).forAnyDosbox());
			} catch (java.io.IOException | UnsupportedOperationException e) {
				System.out.println("No links here: " + e);
			}

			// the paths: absolute, relative to the DOSroot, with something behind them; only to what is there
			String s = File.separator, o = old.getPath(), n = fresh.getPath();
			String conf = "[mt32]\r\nromdir = " + o + s + "mt32-roms\r\n[fluidsynth]\r\nsoundfont = " + o + s + "soundfonts" + s + "My font.sf2 50\r\n[render]\r\nglshader=../DOSBox old/0.83.0/glshaders/mine.glsl\r\n"
					+ "[autoexec]\r\nmount u \"" + o + s + "ULTRASND\"\r\nmount v \"" + o + "\"\r\nmount w \"" + o + "0" + s + "mt32-roms\"\r\n";
			assertEquals("[mt32]\r\nromdir = " + n + s + "mt32-roms\r\n[fluidsynth]\r\nsoundfont = " + n + s + "soundfonts" + s + "My font.sf2 50\r\n[render]\r\nglshader=.." + s + "DOSBox old" + s + "0.83.1/glshaders/mine.glsl\r\n"
					+ "[autoexec]\r\nmount u \"" + o + s + "ULTRASND\"\r\nmount v \"" + o + "\"\r\nmount w \"" + o + "0" + s + "mt32-roms\"\r\n", org.dbgl.util.DosboxHandover.movePaths(conf, old, fresh, dosroot));

			// a folder with letters that are two bytes each in the file
			if (!java.nio.charset.Charset.forName(System.getProperty("sun.jnu.encoding", "UTF-8")).newEncoder().canEncode("\u00E4\u00FC"))
				return; // (no such names on this computer)
			File oldU = new File(dir, "Spiel\u00E4/a"), newU = new File(dir, "Spiel\u00E4/b");
			put.accept(newU, new String[] {"roms/\u00FC.rom=1"});
			String utf8 = new String(("romdir = " + oldU.getPath() + s + "roms" + s + "\u00FC.rom\n").getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
			assertEquals("romdir = " + newU.getPath() + s + "roms" + s + "\u00FC.rom\n", new String(org.dbgl.util.DosboxHandover.movePaths(utf8, oldU, newU, dosroot).getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 61: folder and title of the copy of a Windows */
	@Test
	public void testWin9xCopyNames() throws Exception {
		assertEquals("Windows 98 SE (2)", org.dbgl.util.Win9xCopy.freeTitle("Windows 98 SE", List.of("Windows 98 SE")));
		assertEquals("Windows 98 (3)", org.dbgl.util.Win9xCopy.freeTitle("Windows 98 (2)", List.of("Windows 98", "windows 98 (2)")));
		assertEquals("(2) (2)", org.dbgl.util.Win9xCopy.freeTitle("(2)", List.of()));
		File dir = Files.createTempDirectory("dbgl-w9names-").toFile();
		try {
			for (String[] n: new String[][] {{"WIN98SE", "WIN98SE2"}, {"WIN98SE2", "WIN98SE3"}, {"WIN98", "WIN982"}, {"WIN95", "WIN952"}, {"Mine", "Mine2"}}) {
				File f = new File(dir, n[0]);
				f.mkdirs();
				assertEquals(n[1], org.dbgl.util.Win9xCopy.freeFolder(new File(f, "base.vhd")).getName());
				new File(dir, n[1]).mkdirs();
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 61: what DBGLSET says while it copies: in each language that has the characters, no line too long for DOS or the Scripting Host */
	@Test
	public void testWin9xCopyingTexts() throws Exception {
		File dir = Files.createTempDirectory("dbgl-w9copy-").toFile();
		try {
			String english = org.dbgl.util.Win9xStart.texts("en")[3];
			for (String l: List.of("en", "de", "ar", "da", "el", "es", "fi", "fr", "it", "ko", "nl", "pl", "pt_BR", "ru", "sk", "sl", "sv", "zh", "zh_TW")) {
				File f = new File(dir, "base.vhd");
				String text = org.dbgl.util.Win9xStart.plainQuotes(org.dbgl.util.Win9xStart.texts(l)[3]);
				assertEquals(l, 5, text.split("\n\n").length); // the last one is about the button
				assertEquals(l, l.equals("en"), text.equals(org.dbgl.util.Win9xStart.plainQuotes(english)));
				// the word to wait for is the one the last message starts with
				String done = org.dbgl.util.Win9xStart.texts(l)[1].split("\n")[0].replaceAll("[.\u3002]$", "");
				assertTrue(l + " " + done, text.contains('"' + done + '"'));
				org.dbgl.util.Win9xStart.writeFloppy(f, null, l, org.dbgl.util.Win9xStart.texts(l));
				org.dbgl.util.FloppyImage floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(f));
				for (org.dbgl.util.FloppyImage.Entry e: floppy.files()) {
					if (!e.path().startsWith("DBGLSET"))
						continue;
					boolean script = e.path().endsWith(".VBS");
					String all = new String(floppy.read(e), StandardCharsets.ISO_8859_1); // a character a byte
					for (String line: all.split("\r\n"))
						assertTrue(l + " " + e.path() + " " + line.length() + ": " + line, line.length() <= (script ? 500: 127));
					// (Arabic: the DOS of that Windows is written to in English)
					assertEquals(l + " " + e.path(), l.equals("en") || l.equals("ar"), all.contains("IN THE BACKGROUND"));
				}
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 59: DBGLSET copies the files of the setup, but only in the Windows itself */
	@Test
	public void testWin9xSetupFiles() throws Exception {
		String script = org.dbgl.util.Win9xStart.setupScript("Shut down", "Done.", "Copying \"now\"");
		int blocks = 0, loops = 0;
		for (String l: script.split("\r\n")) {
			assertEquals(l, 0, l.chars().filter(x -> x == '"').count() % 2);
			blocks += l.startsWith("If ") && l.endsWith(" Then") ? 1: l.equals("End If") ? -1: 0;
			loops += l.startsWith("For Each ") ? 1: l.equals("Next") ? -1: 0;
			assertTrue(script, (blocks >= 0) && (loops >= 0));
		}
		assertEquals(0, blocks + loops);
		assertTrue(script, script.contains("m = \"Copying \"\"now\"\"\"\r\ns.Popup m, 20, \"DBGL\", 64") && script.contains("f.CopyFile c & \"\\*.*\", z & \"\\\", True")
				&& script.contains("CurrentVersion\\Setup\\SourcePath\", z\r\n") && (script.indexOf("CopyFile c") < script.indexOf("MsgBox")));
		assertFalse(org.dbgl.util.Win9xStart.setupScript("Shut down", "Done.").contains("SourcePath"));
		String batch = org.dbgl.util.Win9xStart.setupBatch("Done.", null, "Copying > now");
		assertTrue(batch, batch.contains("for %%d in (d e) do if exist %%d:\\win98\\precopy1.cab set dbglcd=%%d:\\win98\r\n") && batch.contains("copy %dbglcd%\\*.* c:\\%dbglto% > nul\r\n")
				&& batch.contains("echo \"SourcePath\"=\"C:\\\\%dbglto%\">> %windir%\\dbgl.reg\r\n") && batch.contains("echo Copying   now\r\n"));
		File dir = Files.createTempDirectory("dbgl-w9set-").toFile();
		try {
			for (String name: List.of("base.vhd", "game.vhd")) {
				File f = new File(dir, name);
				org.dbgl.util.Win9xStart.writeFloppy(f, null, "de", org.dbgl.util.Win9xStart.texts("de"));
				org.dbgl.util.FloppyImage floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(f));
				for (org.dbgl.util.FloppyImage.Entry e: floppy.files()) {
					if (e.path().equals("CTMOUSE.EXE"))
						continue;
					String text = new String(floppy.read(e), "windows-1252");
					assertEquals(name + " " + e.path(), name.equals("base.vhd"), text.contains("SourcePath"));
					if (name.equals("base.vhd"))
						assertTrue(text, text.contains(e.path().endsWith(".VBS") ? "werden jetzt IM HINTERGRUND auf Laufwerk C kopiert.": "werden jetzt IM HINTERGRUND auf Laufwerk C")
							&& (text.contains("20 Sekunden") == e.path().endsWith(".VBS")) && text.contains("Fertig."));
				}
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	@Test
	public void testWin9xStart() throws Exception {
		// alpha 58: the floppy disk DBGL hands to the Windows of a game, and the scripts on it
		java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<>();
		byte[] big = new byte[5000];
		for (int i = 0; i < big.length; i++)
			big[i] = (byte)(i * 7);
		files.put("DBGLSET.VBS", "one\r\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
		files.put("BIG.BIN", big);
		files.put("EMPTY.TXT", new byte[0]);
		byte[] image = org.dbgl.util.FloppyWriter.fat12(files, "DBGL");
		assertEquals(1474560, image.length);
		assertTrue(org.dbgl.util.FloppyImage.plausible(Arrays.copyOf(image, 512), image.length));
		org.dbgl.util.FloppyImage read = org.dbgl.util.FloppyImage.of(image);
		assertEquals(List.of("DBGLSET.VBS", "BIG.BIN", "EMPTY.TXT"), read.files().stream().map(e -> e.path()).toList());
		for (org.dbgl.util.FloppyImage.Entry e: read.files())
			org.junit.Assert.assertArrayEquals(e.path(), files.get(e.path()), read.read(e));
		assertEquals(java.time.LocalDate.now().getYear(), read.files().get(0).year());
		// the generic reader of FAT images takes it too, and both tables are the same
		File dir = Files.createTempDirectory("dbglw9start").toFile();
		try {
			File img = new File(dir, "a.img");
			Files.write(img.toPath(), image);
			org.dbgl.util.fat.FileDisk disk = new org.dbgl.util.fat.FileDisk(img);
			try {
				org.dbgl.util.fat.FatLfnDirectory root = new org.dbgl.util.fat.FatFileSystem(disk).getRoot();
				List<String> names = new java.util.ArrayList<>();
				for (java.util.Iterator<org.dbgl.util.fat.FatLfnDirectoryEntry> it = root.iterator(); it.hasNext();)
					names.add(it.next().getName());
				assertTrue(names.toString(), names.stream().anyMatch(n -> n.replace(" ", "").replace(".", "").equalsIgnoreCase("BIGBIN")) && names.stream().anyMatch(n -> n.replace(" ", "").replace(".", "").equalsIgnoreCase("DBGLSETVBS"))); // short names as the entry has them
			} finally {
				disk.close();
			}
			org.junit.Assert.assertArrayEquals(Arrays.copyOfRange(image, 512, 512 + 9 * 512), Arrays.copyOfRange(image, 512 + 9 * 512, 512 + 18 * 512));
			try {
				org.dbgl.util.FloppyWriter.fat12(java.util.Map.of("too long name.txt", new byte[1]), "X");
				fail("a name that is none for a floppy disk was taken");
			} catch (IllegalArgumentException e) {
				// as it should
			}
			try {
				org.dbgl.util.FloppyWriter.fat12(java.util.Map.of("HUGE.BIN", new byte[1474560]), "X");
				fail("more than fits was taken");
			} catch (IllegalArgumentException e) {
				// as it should
			}

			// the names next to the hard disk file of the game, and the choice noted there
			File game = new File(dir, "starplanet.vhd");
			assertEquals("use \"Shut down\" there, \"so\" and \u0027so\u0027", org.dbgl.util.Win9xStart.plainQuotes("use \u201EShut down\u201C there, \u00AB\u00A0so\u00A0\u00BB and \u2018so\u2019"));
			assertEquals("starplanet-a.img", org.dbgl.util.Win9xStart.floppyOf(game).getName());
			assertEquals("starplanet.dbgl", org.dbgl.util.Win9xStart.notesOf(game).getName());
			assertNull(org.dbgl.util.Win9xStart.autostart(game)); // not chosen yet
			String link = "C:\\WINDOWS\\Startmen\u00fc\\Programme\\Maker\\S&P \"Gold\".lnk";
			org.dbgl.util.Win9xStart.setAutostart(game, link);
			assertEquals(link, org.dbgl.util.Win9xStart.autostart(game));
			org.dbgl.util.Win9xStart.setAutostart(game, null);
			assertEquals("", org.dbgl.util.Win9xStart.autostart(game)); // chosen: none

			// the scripts: quotes doubled, lines joined, the names as given
			assertEquals("\"a \"\"b\"\"\" & vbCrLf & \"c\"", org.dbgl.util.Win9xStart.vbs("a \"b\"\nc"));
			String run = org.dbgl.util.Win9xStart.runScript(link);
			// it runs once for each start of the profile: its first act is to take itself off the floppy disk
			assertTrue(run, run.indexOf("DeleteFile WScript.ScriptFullName") > 0 && run.indexOf("DeleteFile WScript.ScriptFullName") < run.indexOf(".Run "));
			// a program itself: started through a shortcut made for it, working in its folder
			String runExe = org.dbgl.util.Win9xStart.runScript("C:\\GAMES\\My Game\\GO.EXE");
			assertTrue(runExe, runExe.contains("l.TargetPath = w & \"\\COMMAND\\START.EXE\"") && runExe.contains("l.Arguments = \"\"\"C:\\GAMES\\My Game\\GO.EXE\"\"\"")
					&& runExe.contains("l.WorkingDirectory = \"C:\\GAMES\\My Game\"") && !runExe.contains("GO.pif"));
			assertTrue(org.dbgl.util.Win9xStart.runScript("C:\\GO.BAT").contains("l.WorkingDirectory = \"C:\\\""));
			assertTrue(run, run.contains(".Run \"\"\"\" & \"C:\\WINDOWS\\Startmen\u00fc\\Programme\\Maker\\S&P \"\"Gold\"\".lnk\" & \"\"\"\", 1, False\r\n"));
			String set = org.dbgl.util.Win9xStart.setupScript("Windows: beenden?", "Fertig.\n\"Windows beenden\" liegt auf dem Desktop.");
			assertTrue(set, set.contains("CreateTextFile(w & \"\\DBGLGO.VBS\", True)"));
			assertTrue(set, set.contains("t.WriteLine \"If f.FileExists(\"\"A:\\DBGLRUN.VBS\"\") Then CreateObject(\"\"WScript.Shell\"\").Run \"\"wscript.exe A:\\DBGLRUN.VBS\"\", 1, False\""));
			assertTrue(set, set.contains("s.SpecialFolders(\"Startup\") & \"\\DBGL.lnk\""));
			assertTrue(set, set.contains("s.SpecialFolders(\"Desktop\") & \"\\\" & \"Windows  beenden\" & \".lnk\")")); // no characters a file name cannot have
			assertTrue(set, set.contains("If f.FileExists(\"C:\\WIN95\\dbgl.inf\") Or f.FileExists(\"C:\\WIN98\\dbgl.inf\") Then\r\nk = \"HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Applets\\Check Drive\\Settings\"\r\nn = &H3B1\r\n")
					&& set.contains("s.RegWrite k, n And Not &H100, \"REG_BINARY\"\r\nOn Error GoTo 0\r\ns.Run \"scandskw.exe c: /n\", 1, True\r\nOn Error Resume Next\r\ns.RegWrite k, n, \"REG_BINARY\"\r\n")
					&& set.contains("ProgramFilesDir\") & \"\\!$!$!$!$.acr\"\r\nIf f.FolderExists(p) Then If f.GetFolder(p).Size = 0 Then f.DeleteFolder p, True\r\nOn Error GoTo 0\r\nEnd If\r\nOn Error Resume Next\r\nw = "));
			assertTrue(set, set.contains("MsgBox \"Fertig.\" & vbCrLf & \"\"\"Windows beenden\"\" liegt auf dem Desktop.\", 64, \"DBGL\""));
			for (String line: set.split("\r\n")) // every line has its quotes in pairs
				assertEquals(line, 0, line.chars().filter(c -> c == '"').count() % 2);

			// the floppy disk of a game: the setup always, the start only with a shortcut chosen; in the characters of its Windows
			String[] texts = {"Windows beenden", "Fertig: \u201eWindows beenden\u201c liegt auf dem Desktop."};
			org.dbgl.util.Win9xStart.writeFloppy(game, link, "de", texts);
			org.dbgl.util.FloppyImage withStart = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
			// (and each as a batch file, for a Windows without the Script Host: Windows 95, a Windows 98 without its accessories)
			assertEquals(List.of("DBGLSET.BAT", "DBGLSET.VBS", "DBGLRUN.VBS", "DBGLRUN.BAT", "CTMOUSE.EXE"), withStart.files().stream().map(e -> e.path()).toList());
			String onDisk = new String(withStart.read(withStart.files().get(2)), "windows-1252");
			assertTrue(onDisk, onDisk.contains("Startmen\u00fc"));
			assertTrue(new String(withStart.read(withStart.files().get(1)), "windows-1252").contains("Fertig: \"\"Windows beenden\"\" liegt"));
			// the script is a hidden file: "DBGLSET" on the disk is the batch file, which starts the script where Windows can run it
			byte[] raw = Files.readAllBytes(org.dbgl.util.Win9xStart.floppyOf(game).toPath());
			int rootAt = 19 * 512;
			assertEquals("DBGLSET BAT", new String(raw, rootAt + 32, 11, StandardCharsets.US_ASCII));
			assertEquals(0x20, raw[rootAt + 32 + 11]);
			assertEquals("DBGLSET VBS", new String(raw, rootAt + 64, 11, StandardCharsets.US_ASCII));
			assertEquals(0x22, raw[rootAt + 64 + 11]);
			String setBat = new String(withStart.read(withStart.files().get(0)), "IBM850");
			assertTrue(setBat, setBat.startsWith("@echo off\r\n"));
			assertTrue(setBat, setBat.contains("if exist %windir%\\wscript.exe goto wsh\r\n") && setBat.endsWith(":wsh\r\nstart a:\\dbglset.vbs\r\n:end\r\ncls\r\n"));
			// the mouse for the MS-DOS mode: by the script where Windows has the Scripting Host, else here, and once only
			assertTrue(setBat, setBat.contains("if not exist %windir%\\ctmouse.exe copy a:\\ctmouse.exe %windir%\\ctmouse.exe > nul\r\n") && setBat.contains("find /i \"ctmouse\" %windir%\\dosstart.bat > nul\r\nif not errorlevel 1 goto mouse\r\n")
					&& setBat.contains(":addmouse\r\necho %windir%\\ctmouse.exe /b>> %windir%\\dosstart.bat\r\n:mouse\r\n") && (setBat.indexOf("\r\n:mouse\r\n") > setBat.indexOf("wscript.exe goto wsh"))
					&& new String(withStart.read(withStart.files().get(1)), "windows-1252").contains("If InStr(UCase(b), \"CTMOUSE\") = 0 Then\r\n"));
			java.util.Set<String> labels = new java.util.HashSet<>();
			for (String line: setBat.split("\r\n"))
				if (line.startsWith(":"))
					assertTrue(line, labels.add(line.substring(1)) && (line.length() <= 9)); // COMMAND.COM looks at eight letters
			for (String line: setBat.split("\r\n"))
				if (!line.startsWith("echo ") && line.contains("goto "))
					assertTrue(line, labels.contains(line.substring(line.indexOf("goto ") + 5)));
			byte[] driver = withStart.read(withStart.files().get(4));
			assertEquals("54269b90198f3ad4390e8454ca24bba6ea775adea34f009ab8fd74c5981c49ff",
				java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(driver))); // as src/ctmouse/DBGL-README.txt says
			assertTrue(setBat, setBat.contains("echo if not exist a:\\dbglrun.bat goto end>> %windir%\\DBGLGO.BAT\r\n"));
			assertTrue(setBat, setBat.contains("echo \"DBGL\"=\"start /m command.com /c dbglgo.bat\">> %windir%\\dbgl.reg\r\nregedit /s %windir%\\dbgl.reg\r\n"));
			// and a batch file on the desktop that shuts Windows down, where the folder of the desktop is one DBGL knows
			assertTrue(setBat, setBat.contains("if exist c:\\win95\\dbgl.inf start /w scandskw c: /n\r\nif exist c:\\win98\\dbgl.inf start /w scandskw c: /n\r\n"));
			// (no batch file that shuts Windows down any more: the text points to the Start menu)
			assertFalse(setBat, setBat.contains("ExitWindows") || setBat.contains("dbglend"));
			assertTrue(setBat, setBat.contains("echo To shut Windows down, use the Start menu.\r\n"));
			assertFalse(org.dbgl.util.Win9xStart.setupBatch("Done.").contains("ExitWindows"));
			assertTrue(setBat, setBat.contains("echo [HKEY_LOCAL_MACHINE\\Software\\Microsoft\\Windows\\CurrentVersion\\Run]>> %windir%\\dbgl.reg"));
			// the batch file that starts the game: the short names where the hard disk file tells them, else the long ones in quotes
			assertEquals("@echo off\r\nrem DBGL: starts the game of this profile. Written anew at each start.\r\nchoice /c:y /t:y,8 /n > nul\r\nstart C:\\WINDOWS\\STARTM~1\\GAME.LNK\r\nchoice /c:y /t:y,5 /n > nul\r\n",
				org.dbgl.util.Win9xStart.runBatch("C:\\WINDOWS\\Startmen\u00fc\\Game.lnk", "C:\\WINDOWS\\STARTM~1\\GAME.LNK"));
			assertTrue(org.dbgl.util.Win9xStart.runBatch("C:\\WINDOWS\\Startmen\u00fc\\My Game.lnk", null).endsWith("\r\nstart \"C:\\WINDOWS\\Startmen\u00fc\\My Game.lnk\"\r\nchoice /c:y /t:y,5 /n > nul\r\n"));
			assertTrue(org.dbgl.util.Win9xStart.runBatch("C:\\GAMES\\My Game\\GO.EXE", "C:\\GAMES\\MYGAME~1\\GO.EXE").endsWith("\r\nC:\r\ncd \\GAMES\\MYGAME~1\r\nstart GO.EXE\r\nchoice /c:y /t:y,5 /n > nul\r\n"));
			assertTrue(org.dbgl.util.Win9xStart.runBatch("C:\\GO.BAT", "C:\\GO.BAT").endsWith("\r\nC:\r\ncd \\\r\nstart GO.BAT\r\nchoice /c:y /t:y,5 /n > nul\r\n"));
			assertTrue(org.dbgl.util.Win9xStart.runBatch("C:\\GAMES\\My Game\\GO.EXE", null).endsWith("\r\nC:\r\ncd \"\\GAMES\\My Game\"\r\nstart \"GO.EXE\"\r\nchoice /c:y /t:y,5 /n > nul\r\n"));
			// a program for DOS is not started: a shortcut to it (a batch file without the Scripting Host) onto the desktop
			assertEquals("GOLD", org.dbgl.util.Win9xStart.deskName("C:\\GAMES\\AXE\\GOLD.EXE"));
			assertEquals("Game", org.dbgl.util.Win9xStart.deskName("C:\\GAMES\\Sp\u00fcl.exe"));
			String desk = org.dbgl.util.Win9xStart.deskScript("C:\\GAMES\\AXE\\GOLD.EXE");
			assertTrue(desk, desk.contains("d = s.SpecialFolders(\"Desktop\")\r\n") && desk.contains("Set l = s.CreateShortcut(d & \"\\GOLD.lnk\")\r\n")
					&& desk.contains("l.WorkingDirectory = \"C:\\GAMES\\AXE\"\r\n") && desk.contains("START.EXE") && !desk.contains("s.Run"));
			assertTrue(desk, desk.contains("DeleteFile WScript.ScriptFullName"));
			assertTrue(org.dbgl.util.Win9xStart.deskScript("C:\\WINDOWS\\Start Menu\\Go.pif").contains("f.CopyFile \"C:\\WINDOWS\\Start Menu\\Go.pif\", d & \"\\\", True\r\n"));
			String deskBat = org.dbgl.util.Win9xStart.deskBatch("C:\\GAMES\\AXE\\GOLD.EXE");
			assertTrue(deskBat, deskBat.contains("if exist %windir%\\Desktop\\nul copy a:\\dbgldos.bat \"%windir%\\Desktop\\GOLD.bat\" > nul\r\n") && !deskBat.contains("start "));
			assertEquals("@echo off\r\nC:\r\ncd \\GAMES\\AXE\r\nGOLD.EXE\r\n", org.dbgl.util.Win9xStart.dosBatch("C:\\GAMES\\AXE\\GOLD.EXE", "C:\\GAMES\\AXE\\GOLD.EXE"));
			assertEquals("@echo off\r\nstart C:\\WINDOWS\\STARTM~1\\GO.PIF\r\n", org.dbgl.util.Win9xStart.dosBatch("C:\\WINDOWS\\Start Menu\\Go.pif", "C:\\WINDOWS\\STARTM~1\\GO.PIF"));
			assertNull(org.dbgl.util.Win9xStart.shortPath(null, "C:\\X"));
			assertEquals("IBM850", org.dbgl.util.Win9xStart.oemCharset("de").name());
			assertEquals("IBM852", org.dbgl.util.Win9xStart.oemCharset("pl").name());
			assertEquals("IBM866", org.dbgl.util.Win9xStart.oemCharset("ru").name());
			org.dbgl.util.Win9xStart.writeFloppy(game, "", "de", texts);
			assertEquals(List.of("DBGLSET.BAT", "DBGLSET.VBS", "CTMOUSE.EXE"), org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game)).files().stream().map(e -> e.path()).toList());
			assertFalse(new File(org.dbgl.util.Win9xStart.floppyOf(game).getPath() + ".part").exists());
			// texts a Windows of that language cannot show: English instead
			org.dbgl.util.Win9xStart.writeFloppy(game, null, "de", new String[] {"\u30b7\u30e3\u30c3\u30c8\u30c0\u30a6\u30f3", "\u5b8c\u4e86"});
			org.dbgl.util.FloppyImage english = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
			assertTrue(new String(english.read(english.files().get(1)), "windows-1252").contains("\"Shut down Windows\" & \".lnk\""));
			assertTrue(new String(english.read(english.files().get(0)), "IBM850").contains("echo DBGL is set up in this Windows.\r\necho.\r\necho From now on DBGL starts the game by itself.\r\necho To shut Windows down, use the Start menu.\r\n"));
			assertEquals("windows-1250", org.dbgl.util.Win9xStart.charset("pl").name());
			assertEquals("windows-1251", org.dbgl.util.Win9xStart.charset("ru").name());
			assertEquals("windows-1252", org.dbgl.util.Win9xStart.charset("pt_BR").name());
			assertEquals("windows-1252", org.dbgl.util.Win9xStart.charset(null).name());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	@Test
	public void testListText() {
		// alpha 58: a text with a list (lines that begin with a dash or a number) is told from one without, so that it is shown
		// where a line that wraps continues below its text, not below the dash
		assertTrue(org.dbgl.gui.controls.ListText.hasList("Before:\n- one\n- two"));
		assertTrue(org.dbgl.gui.controls.ListText.hasList("1. first\n2. second"));
		assertTrue(org.dbgl.gui.controls.ListText.hasList("Steps\r\n\r\n  - indented"));
		assertFalse(org.dbgl.gui.controls.ListText.hasList("A sentence - with a dash - in it.\nAnd 3.5 MB free."));
		assertFalse(org.dbgl.gui.controls.ListText.hasList("-no blank after the dash"));
		assertFalse(org.dbgl.gui.controls.ListText.hasList(null));
		org.eclipse.swt.widgets.Shell shell = new org.eclipse.swt.widgets.Shell(org.eclipse.swt.widgets.Display.getDefault());
		try {
			org.eclipse.swt.custom.StyledText st = org.dbgl.gui.controls.ListText.create(shell, "Before:\n- one item that is long\n12. numbered\nplain");
			assertEquals(0, st.getLineWrapIndent(0));
			assertTrue(st.getLineWrapIndent(1) > 0);
			assertTrue(st.getLineWrapIndent(2) > st.getLineWrapIndent(1)); // as wide as "12. "
			assertEquals(0, st.getLineWrapIndent(3));
			assertFalse(st.getEditable());
			org.dbgl.gui.controls.ListText.setText(st, "no list any more");
			assertEquals(0, st.getLineWrapIndent(0));
		} finally {
			shell.dispose();
		}
	}

	@Test
	public void testWin9xSetupImage() throws Exception {
		// alpha 58 (Windows 95/98, step 2): the hard disk image DOSBox-X creates, the lines of the profile and what the image tells
		assertEquals(List.of("[dosbox]", "startbanner=false", "fastbioslogo=true", "[autoexec]", "imgmake base.vhd -t hd -size 2000", "exit"), org.dbgl.util.Win9xSetup.imageConf(2000));
		assertEquals("WIN98SE", org.dbgl.util.Win9xSetup.folderName(org.dbgl.util.Win9xSetup.Edition.WINDOWS_98_SE));
		assertEquals("1995", org.dbgl.util.Win9xSetup.year(org.dbgl.util.Win9xSetup.Edition.WINDOWS_95));
		File dir = Files.createTempDirectory("dbglw9img").toFile();
		try {
			File free = org.dbgl.util.Win9xSetup.freeFolder(dir, "WIN98SE");
			assertEquals(new File(new File(dir, "WIN9X"), "WIN98SE"), free);
			assertTrue(free.mkdirs());
			assertEquals("WIN98SE2", org.dbgl.util.Win9xSetup.freeFolder(dir, "WIN98SE").getName());

			// a CD whose SETUP.TXT is longer than the head DBGL looks at (64 KB on the real ones): still read, its head tells name and language
			java.util.Map<String, byte[]> shop = new java.util.LinkedHashMap<>();
			for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "WIN98_21.CAB"))
				shop.put(n, new byte[] {1});
			byte[] longText = new byte[2040]; // longer than the head DBGL looks at
			java.util.Arrays.fill(longText, (byte)' ');
			byte[] head = "----------\r\nMicrosoft Windows 98 Zweite Ausgabe\r\n Informationsdatei f\u00fcr die Installation\r\nApril 1999\r\n".getBytes(java.nio.charset.Charset.forName("windows-1252"));
			System.arraycopy(head, 0, longText, 0, head.length);
			shop.put("SETUP.TXT", longText);
			File longIso = new File(dir, "long.iso");
			Files.write(longIso.toPath(), smallCd("WIN98", shop, true));
			org.dbgl.util.Win9xSetup.Source longSource = org.dbgl.util.Win9xSetup.inspect(longIso);
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_98_SE, longSource.edition());
			assertEquals("de", longSource.language());
			assertEquals("Microsoft Windows 98 Zweite Ausgabe", longSource.title());

			// a VHD by the cookie of its last 512 bytes, and big enough
			File vhd = new File(dir, "base.vhd"), plain = new File(dir, "plain.img");
			byte[] disk = new byte[4096];
			Files.write(plain.toPath(), disk);
			System.arraycopy("conectix".getBytes(java.nio.charset.StandardCharsets.US_ASCII), 0, disk, disk.length - 512, 8);
			Files.write(vhd.toPath(), disk);
			assertTrue(org.dbgl.util.Win9xSetup.isVhd(vhd, 4096));
			assertFalse(org.dbgl.util.Win9xSetup.isVhd(vhd, 5000)); // cut short
			assertFalse(org.dbgl.util.Win9xSetup.isVhd(plain, 4096));
			assertFalse(org.dbgl.util.Win9xSetup.isVhd(new File(dir, "none.vhd"), 0));

			// a fixed VHD (type 2) reads like a plain image: "Check profiles" looks into the Windows on it
			assertFalse(org.dbgl.util.Win9xSetup.isFixedVhd(vhd)); // no type
			File fixed = new File(dir, "win.vhd"), diff = new File(dir, "diff.vhd");
			byte[] windows = Files.readAllBytes(unzipToTemp("win95-hdd.img.gz").toPath());
			for (int type: new int[] {2, 4}) {
				byte[] withFooter = Arrays.copyOf(windows, windows.length + 512);
				System.arraycopy("conectix".getBytes(java.nio.charset.StandardCharsets.US_ASCII), 0, withFooter, windows.length, 8);
				withFooter[windows.length + 63] = (byte)type;
				Files.write((type == 2 ? fixed: diff).toPath(), withFooter);
			}
			assertTrue(org.dbgl.util.Win9xSetup.isFixedVhd(fixed));
			assertFalse(org.dbgl.util.Win9xSetup.isFixedVhd(diff));
			assertFalse(org.dbgl.util.Win9xSetup.isFixedVhd(plain));
			for (File image: new File[] {fixed, diff}) {
				org.dbgl.model.conf.Autoexec booting = new org.dbgl.model.conf.Autoexec();
				booting.load(org.dbgl.util.Win9xSetup.profileLines(image.getPath(), (String)null), null, null);
				List<File> images = org.dbgl.util.Win9x.hddImages(booting.getMountingpoints());
				assertEquals(image.getName(), 1, images.size());
				if (image == fixed)
					assertNotNull(org.dbgl.util.Win9x.read(images.get(0)));
				else // marked as a file of differences, but without what makes one: not read (a real one: testVhdDisk)
					assertNull(org.dbgl.util.Win9x.read(images.get(0)));
			}

			// steps 3 and 4: the Windows in dosroot/WIN9X, write-protected with its checksum, and the files of games next to it
			File root = new File(dir, "root"), w98 = new File(new File(root, "WIN9X"), "WIN98SE"), w95 = new File(new File(root, "WIN9X"), "WIN95");
			assertTrue(w98.mkdirs() && w95.mkdirs() && new File(new File(root, "WIN9X"), "EMPTY").mkdirs());
			File base98 = new File(w98, "base.vhd"), base95 = new File(w95, "base.vhd");
			Files.copy(fixed.toPath(), base98.toPath());
			Files.copy(fixed.toPath(), base95.toPath());
			assertEquals(List.of(base95, base98), org.dbgl.util.Win9xSetup.bases(root));
			assertTrue(org.dbgl.util.Win9xSetup.bases(dir).isEmpty());
			// a Windows in another folder than those DBGL looks into: noted, and found from then on (while it is there)
			File elsewhere = new File(new File(dir, "elsewhere"), "WIN98");
			assertTrue(elsewhere.mkdirs());
			File baseElsewhere = new File(elsewhere, "base.vhd");
			Files.copy(fixed.toPath(), baseElsewhere.toPath());
			try {
				assertEquals(List.of(base95, base98), org.dbgl.util.Win9xSetup.allBases(root));
				assertFalse(org.dbgl.util.Win9xSetup.note(new File(elsewhere, "none.vhd")));
				org.dbgl.service.SettingsService.getInstance().setValue(org.dbgl.util.Win9xSetup.SETTING_SECTION, org.dbgl.util.Win9xSetup.SETTING_KNOWN,
					baseElsewhere.getPath() + "|" + new File(elsewhere, "gone.vhd").getPath());
				assertEquals(List.of(base95, base98, baseElsewhere), org.dbgl.util.Win9xSetup.allBases(root));
				assertTrue(baseElsewhere.delete());
				assertEquals(List.of(base95, base98), org.dbgl.util.Win9xSetup.allBases(root));
			} finally {
				org.dbgl.service.SettingsService.getInstance().setValue(org.dbgl.util.Win9xSetup.SETTING_SECTION, org.dbgl.util.Win9xSetup.SETTING_KNOWN, "");
			}
			assertTrue(org.dbgl.util.Win9xSetup.isBase(base98) && !org.dbgl.util.Win9xSetup.isBase(fixed) && !org.dbgl.util.Win9xSetup.isBase(null));
			assertFalse(org.dbgl.util.Win9xSetup.isFrozen(base98));
			String sum = org.dbgl.util.Win9xSetup.freeze(base98);
			try {
				assertTrue(org.dbgl.util.Win9xSetup.isFrozen(base98));
				assertEquals(64, sum.length());
				assertEquals(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(base98.toPath()))), sum);
				assertEquals(sum + " *base.vhd\n", Files.readString(new File(w98, "base.sha256").toPath()));
			} finally {
				org.dbgl.util.Win9xSetup.unlock(base98);
			}
			assertFalse(org.dbgl.util.Win9xSetup.isFrozen(base98));
			assertFalse(new File(w98, "base.sha256").exists());
			// the file of a game: named after its title in plain letters, never "base", never one that is there
			assertEquals("starplanet.vhd", org.dbgl.util.Win9xSetup.freeGame(w98, "Star & Planet").getName());
			assertEquals("game.vhd", org.dbgl.util.Win9xSetup.freeGame(w98, "Base").getName());
			assertEquals("game.vhd", org.dbgl.util.Win9xSetup.freeGame(w98, "\u30b2\u30fc\u30e0").getName());
			assertEquals("zubehor.vhd", org.dbgl.util.Win9xSetup.freeGame(w98, "Zubeh\u00f6r").getName());
			assertEquals(24 + 4, org.dbgl.util.Win9xSetup.freeGame(w98, "A very long title of a game that goes on and on").getName().length());
			File game = org.dbgl.util.Win9xSetup.freeGame(w98, "My Game");
			Files.copy(diff.toPath(), game.toPath());
			assertEquals("mygame2.vhd", org.dbgl.util.Win9xSetup.freeGame(w98, "My Game").getName());
			assertEquals(List.of(game), org.dbgl.util.Win9xSetup.games(base98));
			assertTrue(org.dbgl.util.Win9xSetup.games(base95).isEmpty());
			assertEquals(List.of("[dosbox]", "startbanner=false", "fastbioslogo=true", "[autoexec]", "vhdmake -l base.vhd mygame.vhd", "exit"), org.dbgl.util.Win9xSetup.gameConf("mygame.vhd"));
			assertTrue(org.dbgl.util.Win9xSetup.isDiffVhd(game) && !org.dbgl.util.Win9xSetup.isDiffVhd(base98) && !org.dbgl.util.Win9xSetup.isDiffVhd(plain));
			// "Check profiles" takes the file of a game itself: it is read together with the Windows it is built on (testVhdDisk)
			org.dbgl.model.conf.Autoexec ofGame = new org.dbgl.model.conf.Autoexec();
			ofGame.load(org.dbgl.util.Win9xSetup.profileLines(game.getPath(), (String)null), null, null);
			assertEquals(List.of(game.getCanonicalFile()), org.dbgl.util.Win9x.hddImages(ofGame.getMountingpoints()).stream().map(f -> {
				try {
					return f.getCanonicalFile();
				} catch (java.io.IOException e) {
					return f;
				}
			}).toList());
			// the CD of a game: the .cue next to an .iso (only it tells the audio tracks), else the file as chosen
			File gameIso = new File(dir, "Game.iso"), gameCue = new File(dir, "game.CUE"), other = new File(dir, "other.iso");
			Files.write(gameIso.toPath(), new byte[1]);
			Files.write(other.toPath(), new byte[1]);
			assertEquals(gameIso, org.dbgl.util.Win9xSetup.cdOf(gameIso));
			Files.write(gameCue.toPath(), new byte[1]);
			assertEquals(gameCue.getName(), org.dbgl.util.Win9xSetup.cdOf(gameIso).getName());
			assertEquals(other, org.dbgl.util.Win9xSetup.cdOf(other));
			assertEquals(gameCue, org.dbgl.util.Win9xSetup.cdOf(gameCue));
			assertNull(org.dbgl.util.Win9xSetup.cdOf(null));
			File gameToast = new File(dir, "Game.Toast"), macToast = new File(dir, "mac.toast");
			assertEquals(gameCue.getName(), org.dbgl.util.Win9xSetup.cdOf(gameToast).getName());
			assertEquals(macToast, org.dbgl.util.Win9xSetup.cdOf(macToast));
			// a game on several CDs: all in drive D, in the order given, each as DOSBox-X is to get it
			assertEquals(List.of(gameCue.getName(), other.getName()), org.dbgl.util.Win9xSetup.cdsOf(gameIso.getPath() + "; " + other.getPath() + ";").stream().map(File::getName).toList());
			assertTrue(org.dbgl.util.Win9xSetup.cdsOf(" ").isEmpty() && org.dbgl.util.Win9xSetup.cdsOf(null).isEmpty());
			org.dbgl.model.conf.Autoexec twoCds = new org.dbgl.model.conf.Autoexec();
			twoCds.load(org.dbgl.util.Win9xSetup.profileLines(game.getPath(), List.of(gameCue.getPath(), other.getPath())), null, null);
			assertTrue(twoCds.getUnknownLines().toString(), twoCds.getUnknownLines().isEmpty());
			String twoWritten = twoCds.toString(false, null);
			assertTrue(twoWritten, twoWritten.toLowerCase().contains("game.cue\" \"") && twoWritten.contains("other.iso\"") && twoWritten.contains("boot c:"));
			// the files a CD image refers to: all there, or the missing ones by name
			File audio = new File(dir, "Track02.ogg");
			Files.write(audio.toPath(), new byte[1]);
			Files.writeString(gameCue.toPath(), "FILE \"Game.iso\" BINARY\r\n  TRACK 01 MODE1/2048\r\n    INDEX 01 00:00:00\r\nFILE \"track02.OGG\" OGG\r\n  TRACK 02 AUDIO\r\nFILE \"Track03.ogg\" OGG\r\nFILE plain.bin BINARY\r\n");
			assertEquals(List.of("Track03.ogg", "plain.bin"), org.dbgl.util.Win9xSetup.missingCdFiles(gameCue));
			Files.write(new File(dir, "Track03.ogg").toPath(), new byte[1]);
			Files.write(new File(dir, "plain.bin").toPath(), new byte[1]);
			assertTrue(org.dbgl.util.Win9xSetup.missingCdFiles(gameCue).isEmpty());
			assertTrue(org.dbgl.util.Win9xSetup.missingCdFiles(gameIso).isEmpty());
			assertTrue(org.dbgl.util.Win9xSetup.missingCdFiles(null).isEmpty());
			File mds = new File(dir, "disc.mds"), ccd = new File(dir, "clone.ccd");
			Files.write(mds.toPath(), new byte[1]);
			Files.write(ccd.toPath(), new byte[1]);
			assertEquals(List.of("disc.mdf"), org.dbgl.util.Win9xSetup.missingCdFiles(mds));
			assertEquals(List.of("clone.img"), org.dbgl.util.Win9xSetup.missingCdFiles(ccd));
			Files.write(new File(dir, "DISC.MDF").toPath(), new byte[1]);
			assertTrue(org.dbgl.util.Win9xSetup.missingCdFiles(mds).isEmpty());
			// name and language of a Windows, noted next to its image
			assertEquals(List.of("", ""), List.of(org.dbgl.util.Win9xSetup.info(base95)));
			org.dbgl.util.Win9xSetup.noteInfo(base95, "Microsoft Windows 98 Zweite Ausgabe", "de");
			assertEquals(List.of("Microsoft Windows 98 Zweite Ausgabe", "de"), List.of(org.dbgl.util.Win9xSetup.info(base95)));
			assertEquals(List.of(base95, base98), org.dbgl.util.Win9xSetup.bases(root)); // the note is no Windows

			// what is on the hard disk: nothing (formatted only), Windows, or not readable
			File empty = new File(dir, "empty.img");
			org.dbgl.util.DiskImageMaker.hardDisk(empty, 32, "W98");
			assertEquals(org.dbgl.util.Win9xSetup.State.EMPTY, org.dbgl.util.Win9xSetup.state(empty));
			assertEquals(org.dbgl.util.Win9xSetup.State.WINDOWS, org.dbgl.util.Win9xSetup.state(unzipToTemp("win95-hdd.img.gz")));
			assertEquals(org.dbgl.util.Win9xSetup.State.UNKNOWN, org.dbgl.util.Win9xSetup.state(plain));
			assertEquals(org.dbgl.util.Win9xSetup.State.UNKNOWN, org.dbgl.util.Win9xSetup.state(new File(dir, "none.vhd")));

			// the profile: "boot c:" stays as it is (not the image once more by its file, which a VHD of differences would not
			// survive), the lines that start the CD before it while Windows is installed, and gone afterwards
			String eol = org.dbgl.util.SystemUtils.EOLN;
			org.dbgl.model.conf.Autoexec a = new org.dbgl.model.conf.Autoexec();
			a.load(org.dbgl.util.Win9xSetup.profileLines("WIN9X" + File.separator + "WIN98SE" + File.separator + "base.vhd", new File(dir, "w98.iso").getPath()), null, null);
			assertTrue(a.getUnknownLines().toString(), a.getUnknownLines().isEmpty());
			assertTrue(a.isBooter());
			assertEquals(2, a.getMountingpoints().size());
			a.setCustomSection(1, String.join(eol, org.dbgl.util.Win9xSetup.installLines()));
			String written = a.toString(false, null);
			List<String> lines = Arrays.asList(written.split("\\R"));
			assertTrue(written, lines.get(1).toLowerCase().startsWith("imgmount c ") && lines.get(1).contains("base.vhd") && lines.get(2).toLowerCase().startsWith("imgmount d "));
			assertEquals(written, "boot c:", lines.get(lines.size() - 1));
			int cd = lines.indexOf("boot a:"), check = lines.indexOf("if exist c:\\command.com goto dbglhd"), label = lines.indexOf(":dbglhd");
			assertTrue(written, (check > 2) && (check < lines.indexOf("imgmount a -bootcd d")) && (lines.indexOf("imgmount a -bootcd d") < cd) && (cd < label) && (label < lines.size() - 1));
			// read again as from the file of the profile: the same lines
			org.dbgl.model.conf.Autoexec again = new org.dbgl.model.conf.Autoexec();
			again.load(lines.subList(1, lines.size()), null, null);
			assertTrue(again.getUnknownLines().toString(), again.getUnknownLines().isEmpty());
			assertEquals(written, again.toString(false, null));
			again.setCustomSection(1, "");
			// alpha 61: taken out by themselves, the lines of the user stay; also those for a CD that does not start by itself
			String user = "rem before" + eol, setup = String.join(eol, org.dbgl.util.Win9xSetup.installLines());
			assertEquals("", org.dbgl.util.Win9xSetup.withoutInstallLines(setup, eol));
			assertEquals(user + "rem after", org.dbgl.util.Win9xSetup.withoutInstallLines(user + setup + eol + "rem after", eol));
			assertEquals("rem before", org.dbgl.util.Win9xSetup.withoutInstallLines("rem before", eol));
			assertEquals(":dbglhd", org.dbgl.util.Win9xSetup.withoutInstallLines(":dbglhd", eol));
			assertNull(org.dbgl.util.Win9xSetup.withoutInstallLines(null, eol));
			String done = again.toString(false, null);
			assertTrue(done, done.endsWith("boot c:" + eol) && !done.contains("bootcd") && !done.contains("dbglhd") && !done.contains("boot a:"));

			// "boot -l c" of an image attached by its letter stays too; an image named in the line is written as before
			org.dbgl.model.conf.Autoexec byLetter = new org.dbgl.model.conf.Autoexec();
			byLetter.load(List.of("imgmount c \"games" + File.separator + "hd.img\"", "boot -l c"), null, null);
			assertTrue(byLetter.toString(false, null), byLetter.toString(false, null).contains(eol + "boot -l c" + eol));
			org.dbgl.model.conf.Autoexec named = new org.dbgl.model.conf.Autoexec();
			named.load(List.of("imgmount c \"games" + File.separator + "hd.img\"", "boot \"games" + File.separator + "hd.img\" -l c"), null, null);
			assertTrue(named.toString(false, null), named.toString(false, null).contains("boot \"games" + File.separator + "hd.img\" -l C"));
			// the drive changed afterwards: no longer the line as read
			byLetter.setImgDriveletter("D");
			assertFalse(byLetter.toString(false, null), byLetter.toString(false, null).contains("boot -l c" + eol));

			// the settings: the preset for Windows 95/98 and what the tried configuration had besides, where DOSBox-X has them
			File xDir = new File(dir, "x");
			assertTrue(xDir.mkdirs());
			File xConf = new File(xDir, "dosbox-x.conf");
			Files.copy(new File(DATA_DIR, "dosbox-x-2026.10.01.conf").toPath(), xConf.toPath());
			org.dbgl.model.aggregate.DosboxVersion x = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.10.01", false, true, false, null, xDir.getPath(), "", "",
				xConf.getPath());
			assertTrue(org.dbgl.util.Win9xSetup.isDosboxX(x));
			assertFalse(org.dbgl.util.Win9xSetup.isDosboxX(null));
			x.resetAndLoadConfiguration();
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(x, (org.dbgl.model.aggregate.Template)null);
			org.dbgl.util.Win9xSetup.applySettings(p);
			org.dbgl.model.conf.Configuration c = p.getCombinedConfigurationForReading();
			assertEquals("128", c.getValue("dosbox", "memsize"));
			assertEquals("true", c.getValue("sdl", "autolock"));
			assertEquals("sb16vibra", c.getValue("sblaster", "sbtype"));
			assertEquals("pentium_mmx", c.getValue("cpu", "cputype"));
			assertEquals("true", c.getValue("ide, primary", "int13fakev86io"));
			assertEquals("8", c.getValue("video", "vmemsize"));
			assertEquals("false", c.getValue("dosbox", "startbanner"));
			assertEquals("true", c.getValue("dosbox", "fastbioslogo"));
			// the normal core for the setup of Windows; a game on it gets the dynamic one, where the processor is an x86
			assertEquals("normal", c.getValue("cpu", "core"));
			for (String[] cpu: new String[][] {{"amd64", "dynamic_x86"}, {"x86_64", "dynamic_x86"}, {"aarch64", "normal"}, {null, "normal"}}) {
				org.dbgl.model.aggregate.Profile fast = org.dbgl.model.factory.ProfileFactory.create(x, (org.dbgl.model.aggregate.Template)null);
				org.dbgl.util.Win9xSetup.applyGameSettings(fast, cpu[0]);
				assertEquals(cpu[0], cpu[1], fast.getCombinedConfigurationForReading().getValue("cpu", "core"));
				assertEquals("128", fast.getCombinedConfigurationForReading().getValue("dosbox", "memsize"));
			}
			// DOSBox-X whose configuration file does not list the switches for the disk driver (the file that comes with it):
			// written into the profile all the same, and kept when the profile is read and written again
			File bareDir = new File(dir, "bare");
			assertTrue(bareDir.mkdirs());
			File bareConf = new File(bareDir, "dosbox-x.conf");
			StringBuilder bare = new StringBuilder();
			boolean skip = false;
			for (String l: Files.readAllLines(xConf.toPath())) {
				if (l.startsWith("["))
					skip = l.startsWith("[ide, ") || l.startsWith("[fdc, ");
				if (!skip)
					bare.append(l).append("\r\n");
			}
			Files.writeString(bareConf.toPath(), bare.toString());
			org.dbgl.model.aggregate.DosboxVersion bx = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", false, true, false, null, bareDir.getPath(), "",
				"", bareConf.getPath());
			bx.resetAndLoadConfiguration();
			assertFalse(bx.getConfiguration().hasValue("ide, primary", "int13fakeio"));
			org.dbgl.model.aggregate.Profile bp = org.dbgl.model.factory.ProfileFactory.create(bx, (org.dbgl.model.aggregate.Template)null);
			List<org.dbgl.util.ProfileChecks.Problem> bareFound = new java.util.ArrayList<>();
			org.dbgl.util.Win9x.checkSettings(bp.getCombinedConfigurationForReading(), bx, bareFound);
			assertTrue(bareFound.toString(), bareFound.stream().anyMatch(f -> f.key().equals("win9xide")));
			org.dbgl.util.Win9xSetup.applySettings(bp);
			for (String[] s: org.dbgl.util.Win9x.IDE_SWITCHES)
				assertEquals(s[0] + ' ' + s[1], "true", bp.getConfiguration().getValue(s[0], s[1]));
			assertEquals("4000", bp.getConfiguration().getValue("ide, secondary", "cd-rom insertion delay"));
			assertEquals("true", bp.getConfiguration().getValue("dosbox", "disable graphical splash"));
			bareFound.clear();
			org.dbgl.util.Win9x.checkSettings(bp.getCombinedConfigurationForReading(), bx, bareFound);
			assertTrue(bareFound.toString(), bareFound.stream().noneMatch(f -> f.key().equals("win9xide")));
			String bareWritten = bp.getConfiguration().toString(null);
			assertTrue(bareWritten, bareWritten.contains("[ide, primary]") && bareWritten.contains("int13fakeio=true") && bareWritten.contains("[fdc, primary]"));

			// the output stays as it is - unless the DOSBox version has the text output with TrueType fonts (the file that
			// comes with DOSBox-X): the CD does not start with it
			String outputWas = x.getConfiguration().getValue("sdl", "output");
			assertFalse(p.getConfiguration().hasValue("sdl", "output"));
			Files.writeString(xConf.toPath(), Files.readString(xConf.toPath()).replaceFirst("(?m)^(output\\s*=\\s*)\\S*", "$1ttf"));
			x.resetAndLoadConfiguration();
			assertEquals("ttf", x.getConfiguration().getValue("sdl", "output"));
			org.dbgl.model.aggregate.Profile ttf = org.dbgl.model.factory.ProfileFactory.create(x, (org.dbgl.model.aggregate.Template)null);
			org.dbgl.util.Win9xSetup.applySettings(ttf);
			assertEquals(outputWas, "default", ttf.getCombinedConfigurationForReading().getValue("sdl", "output"));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	@Test
	public void testWin9xSetupSource() throws Exception {
		// alpha 58 (Windows 95/98, step 1): the source of a setup - a folder or a CD image, the files at the top (an OEM CD) or in
		// WIN98 (the CDs sold in shops), which Windows by the cabinets and the head of SETUP.TXT
		File dir = Files.createTempDirectory("dbglw9src").toFile();
		try {
			byte[] one = {1};
			String de = "-------------------------------------------------------------\r\nMicrosoft Windows 98 Zweite Ausgabe\r\n Informationsdatei f\u00fcr die Installation\r\nApril 1999\r\n";
			String en = "-----------\r\nMicrosoft Windows 98\r\n Setup Information\r\n";
			java.util.Map<String, byte[]> oem = new java.util.LinkedHashMap<>();
			for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "PRECOPY2.CAB", "W98SETUP.BIN", "WIN98_21.CAB", "WIN98_22.CAB", "MSBATCH.INF"))
				oem.put(n, one);
			oem.put("SETUP.TXT", de.getBytes(java.nio.charset.Charset.forName("windows-1252")));

			// a CD image with the files at the top, not bootable
			File iso = new File(dir, "w98.iso");
			Files.write(iso.toPath(), smallCd(null, oem, false));
			org.dbgl.util.Win9xSetup.Source s = org.dbgl.util.Win9xSetup.inspect(iso);
			assertEquals(org.dbgl.util.Win9xSetup.Kind.CD, s.kind());
			assertEquals("", s.folder());
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_98_SE, s.edition());
			assertEquals("Microsoft Windows 98 Zweite Ausgabe", s.title());
			assertEquals("de", s.language());
			assertEquals(Boolean.FALSE, s.bootable());
			assertTrue(s.batch() && s.supported());
			// the folder it lies in is as good
			assertEquals(iso, org.dbgl.util.Win9xSetup.inspect(dir).file());

			// a CD from a shop: in WIN98, bootable, English, the first edition, no MSBATCH.INF
			java.util.Map<String, byte[]> shop = new java.util.LinkedHashMap<>(oem);
			shop.remove("MSBATCH.INF");
			shop.put("SETUP.TXT", en.getBytes(StandardCharsets.US_ASCII));
			Files.delete(iso.toPath());
			File iso2 = new File(dir, "shop.iso");
			Files.write(iso2.toPath(), smallCd("WIN98", shop, true));
			s = org.dbgl.util.Win9xSetup.inspect(iso2);
			assertEquals(org.dbgl.util.Win9xSetup.Kind.CD, s.kind());
			assertEquals("WIN98/", s.folder());
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_98, s.edition());
			assertEquals("en", s.language());
			assertEquals(Boolean.TRUE, s.bootable());
			assertFalse(s.batch());
			Files.delete(iso2.toPath());

			// folders: the one with the files, and the one above WIN95
			File flat = new File(dir, "flat");
			flat.mkdirs();
			for (java.util.Map.Entry<String, byte[]> f: oem.entrySet())
				Files.write(new File(flat, f.getKey().toLowerCase()).toPath(), f.getValue());
			s = org.dbgl.util.Win9xSetup.inspect(flat);
			assertEquals(org.dbgl.util.Win9xSetup.Kind.FOLDER, s.kind());
			assertEquals(flat, s.file());
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_98_SE, s.edition());
			assertNull(s.bootable());
			File cd95 = new File(dir, "cd95"), win95 = new File(cd95, "Win95");
			win95.mkdirs();
			for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "WIN95_02.CAB"))
				Files.write(new File(win95, n).toPath(), one);
			s = org.dbgl.util.Win9xSetup.inspect(cd95);
			assertEquals(win95, s.file());
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_95, s.edition());
			assertNull(s.title());
			assertTrue(s.supported());

			// Windows Me is told apart and not taken; a folder without the cabinets is nothing
			File me = new File(dir, "me");
			me.mkdirs();
			for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "WIN_8.CAB"))
				Files.write(new File(me, n).toPath(), one);
			s = org.dbgl.util.Win9xSetup.inspect(me);
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_ME, s.edition());
			assertFalse(s.supported());
			// other languages: the file is called differently and names Windows in the middle of a line (heads as on the CDs)
			String[][] others = {
					{"fr", "INSTALL.TXT", "33,850", "---------\r\n       LISEZ-MOI \u00e0 propos de l'installation \r\n    dans Microsoft Windows 98 Deuxi\u00e8me \u00c9dition        \r\n   Avril 1999\r\n",
							"Microsoft Windows 98 Deuxi\u00e8me \u00c9dition"},
					{"es", "INSTALAR.TXT", "34,850", "-----\r\n        L\u00c9AME de Microsoft Windows 98 Segunda edici\u00f3n\r\n   sobre la instalaci\u00f3n\r\n   Abril 1999\r\n", "Microsoft Windows 98 Segunda edici\u00f3n"},
					{"it", "INSTALLA.TXT", "39,850", "-----\r\n File LEGGIMI di Microsoft Windows 98 Seconda edizione\r\n\t      relativo all'installazione \r\n  Aprile 1999\r\n",
							"Microsoft Windows 98 Seconda edizione"},
					// the same name of the file as in Spanish, and the English name of the edition
					{"pt_BR", "INSTALAR.TXT", "55,850",
							"-----\r\n LEIAME do Microsoft Windows 98 Second Edition\r\n         para o Programa de Instala\u00e7\u00e3o\r\n   Abril de 1999\r\n-----\r\n\r\nPara ver o arquivo\r\n",
							"Microsoft Windows 98 Second Edition"},
					// Portugal: another file again, the name of the edition translated and followed by more in its line
					{"pt", "CONFIG.TXT", "351,850",
							"-----\r\nLEIA-ME do Microsoft Windows 98 Segunda edi\u00e7\u00e3o para o\r\n          Programa de Configura\u00e7\u00e3o\r\n   Abril 1999\r\n-----\r\n\r\nEste ficheiro\r\n",
							"Microsoft Windows 98 Segunda edi\u00e7\u00e3o"},
					{"en", "SETUP.TXT", null, "-----\r\n        Microsoft Windows 98 Second Edition\r\n        README for Setup\r\n   April 1999\r\n", "Microsoft Windows 98 Second Edition"}};
			for (String[] o: others) {
				File lang = new File(dir, o[0]);
				lang.mkdirs();
				for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "WIN98_21.CAB"))
					Files.write(new File(lang, n).toPath(), one);
				Files.write(new File(lang, o[1]).toPath(), o[3].getBytes(java.nio.charset.Charset.forName("windows-1252")));
				s = org.dbgl.util.Win9xSetup.inspect(lang);
				assertEquals(o[0], o[0], s.language());
				assertEquals(o[0], org.dbgl.util.Win9xSetup.Edition.WINDOWS_98_SE, s.edition());
				assertEquals(o[0], o[4], s.title());
				assertEquals(o[0], o[2], org.dbgl.util.Win9xSetup.country(s));
			}
			// more languages: the file in the code page of its Windows (heads as on CDs of Windows 98 Second Edition);
			// the name of Windows may stand at the end of its line (Arabic, Greek, Slovenian)
			String[][] more = {
					{"ar", "SETUP.TXT", "windows-1256", null, "  \u0627\u0644\u0625\u0635\u062f\u0627\u0631 \u0627\u0644\u062b\u0627\u0646\u064a \u0644\u0640 Microsoft Windows 98\r\n             \u0623\u0628\u0631\u064a\u0644 1999", "\u0627\u0644\u0625\u0635\u062f\u0627\u0631 \u0627\u0644\u062b\u0627\u0646\u064a \u0644\u0640 Microsoft Windows 98"},
					{"zh", "SETUP.TXT", "GBK", null, "      Microsoft Windows 98 \u7b2c\u4e8c\u7248\u81ea\u8ff0\u6587\u4ef6\r\n                  1999 \u5e74 4 \u6708", "Microsoft Windows 98 \u7b2c\u4e8c\u7248"},
					{"da", "INSTALL.TXT", "windows-1252", "45,850", "         Microsoft Windows 98, 2. udgave\r\n  Vigtige oplysninger om installation\r\n             april 1999", "Microsoft Windows 98, 2. udgave"},
					{"fi", "ASENNA.TXT", "windows-1252", "358,850", "  Microsoft Windows 98 Second Edition\r\n     Asennuksen LUEMINUT-tiedosto\r\n             Huhtikuu 1999", "Microsoft Windows 98 Second Edition"},
					{"el", "SETUP.TXT", "windows-1253", "30,737", "\u0391\u03c1\u03c7\u03b5\u03af\u03bf README \u03c4\u03b7\u03c2 \u0394\u03b5\u03cd\u03c4\u03b5\u03c1\u03b7\u03c2 \u0388\u03ba\u03b4\u03bf\u03c3\u03b7\u03c2 \u03c4\u03c9\u03bd Microsoft Windows 98\r\n                     \u03a3\u03b5\u03c0\u03c4\u03ad\u03bc\u03b2\u03c1\u03b9\u03bf\u03c2 1999", "Microsoft Windows 98 \u0394\u03b5\u03cd\u03c4\u03b5\u03c1\u03b7 \u0388\u03ba\u03b4\u03bf\u03c3\u03b7"},
					{"he", "SETUP.TXT", "windows-1255", null, "\u05e7\u05d5\u05d1\u05e5 README \u05e9\u05dc Microsoft Windows 98 \u05de\u05d4\u05d3\u05d5\u05e8\u05d4 \u05e9\u05e0\u05d9\u05d4\r\n               \u05d0\u05e4\u05e8\u05d9\u05dc 1999", "Microsoft Windows 98 \u05de\u05d4\u05d3\u05d5\u05e8\u05d4 \u05e9\u05e0\u05d9\u05d4"},
					{"ja", "SETUP.TXT", "windows-31j", null, "         Microsoft Windows 98 Second Edition README\uff1a\u30bb\u30c3\u30c8\u30a2\u30c3\u30d7\r\n                              1999 \u5e74 4 \u6708", "Microsoft Windows 98 Second Edition"},
					{"ko", "SETUP.TXT", "x-windows-949", null, "   Microsoft Windows 98 Second Edition\r\n              \uc124\uce58\uc5d0 \ub300\ud55c \ucd94\uac00 \uc815\ubcf4\r\n                       1999\ub144 4\uc6d4", "Microsoft Windows 98 Second Edition"},
					{"nl", "SETUP.TXT", "windows-1252", "31,850", "  Microsoft Windows 98 Tweede editie\r\n          LEESMIJ voor Setup\r\n             april 1999", "Microsoft Windows 98 Tweede editie"},
					{"no", "INSTALL.TXT", "windows-1252", "47,850", "          Viktig informasjon om installasjon\r\n       for Microsoft Windows 98 Second Edition\r\n                      April 1999", "Microsoft Windows 98 Second Edition"},
					{"pl", "SETUP.TXT", "windows-1250", "48,852", "  Plik README dla Instalatora systemu\r\n       Windows 98 Wydanie drugie\r\n             Kwiecie\u0144 1999", "Microsoft Windows 98 Wydanie drugie"},
					{"ru", "SETUP.TXT", "windows-1251", "7,866", "            Microsoft Windows 98, \u0432\u0442\u043e\u0440\u043e\u0439 \u0432\u044b\u043f\u0443\u0441\u043a\r\n                  \u0421\u0432\u0435\u0434\u0435\u043d\u0438\u044f \u043e\u0431 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0435\r\n                       \u0410\u043f\u0440\u0435\u043b\u044c 1999", "Microsoft Windows 98, \u0432\u0442\u043e\u0440\u043e\u0439 \u0432\u044b\u043f\u0443\u0441\u043a"},
					{"sv", "INSTALL.TXT", "windows-1252", "46,850", "    Viktig information om installation\r\n      f\u00f6r Windows 98, andra utg\u00e5van\r\n             April 1999", "Microsoft Windows 98, andra utg\u00e5van"},
					{"sl", "SETUP.TXT", "windows-1250", "386,852", "     Druga izdaja programa Microsoft Windows 98\r\n\t   BERIME za namestitev\r\n                   april 1999", "Druga izdaja programa Microsoft Windows 98"},
					{"sk", "SETUP.TXT", "windows-1250", "421,852", "     Microsoft Windows 98 Druh\u00e9 vydanie\r\n           S\u00fabor README in\u0161tal\u00e1cia\r\n               Apr\u00edl 1999", "Microsoft Windows 98 Druh\u00e9 vydanie"},
					{"th", "SETUP.TXT", "x-windows-874", null, "  Microsoft Windows 98 Second Edition\r\n           README \u0e2a\u0e33\u0e2b\u0e23\u0e31\u0e1a\u0e01\u0e32\u0e23\u0e15\u0e34\u0e14\u0e15\u0e31\u0e49\u0e07\r\n             \u0e40\u0e21\u0e29\u0e32\u0e22\u0e19 2542\r\n-----\r\n\r\n(c) Copyright Microsoft Corporation, 1999", "Microsoft Windows 98 Second Edition"},
					{"cs", "SETUP.TXT", "windows-1250", "42,852", "Soubor README syst\u00e9mu Microsoft Windows 98 Druh\u00e9 vyd\u00e1n\u00ed\r\n              s informacemi o instalaci\r\n                     Duben 1999", "Microsoft Windows 98 Druh\u00e9 vyd\u00e1n\u00ed"},
					{"tr", "SETUP.TXT", "windows-1254", "90,857", "  Microsoft Windows 98 \u0130kinci S\u00fcr\u00fcm\r\n          Kur i\u00e7in BEN\u0130OKU\r\n             Nisan 1999", "Microsoft Windows 98 \u0130kinci S\u00fcr\u00fcm"},
					{"hu", "SETUP.TXT", "windows-1250", "36,852", "  Microsoft Windows m\u00e1sodik kiad\u00e1s 98 \r\n      FONTOS f\u00e1jl a telep\u00edt\u00e9sr\u0151l \r\n             1999. \u00e1prilis", "Microsoft Windows m\u00e1sodik kiad\u00e1s 98"},
					{"is", "SETUP.TXT", "windows-1252", "354,861", "    \u00d6nnur \u00fatg\u00e1fa Microsoft Windows 98\r\n        LESIST vegna uppsetningar\r\n              Apr\u00edl 1999", "\u00d6nnur \u00fatg\u00e1fa Microsoft Windows 98"},
					{"zh_TW", "SETUP.TXT", "Big5", null, "     Microsoft Windows 98 \u7b2c\u4e8c\u7248\r\n\t      \u5b89\u88dd README \u6a94\u6848\r\n                1999 \u5e74 4 \u6708", "Microsoft Windows 98 \u7b2c\u4e8c\u7248"}};
			for (String[] o: more) {
				File lang = new File(dir, "more-" + o[0]);
				lang.mkdirs();
				for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "WIN98_21.CAB"))
					Files.write(new File(lang, n).toPath(), one);
				Files.write(new File(lang, o[1]).toPath(), ("-----\r\n" + o[4] + "\r\n-----\r\n").getBytes(java.nio.charset.Charset.forName(o[2])));
				s = org.dbgl.util.Win9xSetup.inspect(lang);
				assertEquals(o[0], o[0], s.language());
				assertEquals(o[0], org.dbgl.util.Win9xSetup.Edition.WINDOWS_98_SE, s.edition());
				assertEquals(o[0], o[5], s.title());
				assertEquals(o[0], o[3], org.dbgl.util.Win9xSetup.country(s));
			}
			// Windows 95: its head names no edition, what follows the name in its line is what the file is (heads as on the CDs)
			String[][] of95 = {
					{"de", "SETUP.TXT", "windows-1252", "\t    Microsoft Windows 95 Informationsdatei f\u00fcr Setup\r\n\t\t\t       August 1996"},
					{"fr", "INSTALL.TXT", "windows-1252", "                    Microsoft Windows 95 : Lisez-moi relatif \u00e0 Install\r\n                                   Ao\u00fbt 1996"},
					{"it", "INSTALLA.TXT", "windows-1252", "      File Leggimi di Microsoft Windows 95 relativo all'installazione\r\n                               Agosto 1996"},
					{"pt_BR", "SETUP.TXT", "windows-1252", "                    LEIAME do Microsoft Windows 95 para Instala\u00e7\u00e3o\r\n                               Agosto de 1996"},
					{"pt", "CONFIG.TXT", "windows-1252", "          LEIA-ME do Microsoft Windows 95 para a Configura\u00e7\u00e3o\r\n                             Agosto de 1996"},
					{"es", "INSTALAR.TXT", "windows-1252", "               Microsoft Windows 95 L\u00c9AME para Instalaci\u00f3n\r\n                            Agosto de 1996"},
					{"da", "INSTALL.TXT", "windows-1252", "          Microsoft Windows 95 Vigtige oplysninger om installation\r\n                               August 1996"},
					{"fi", "ASENNA.TXT", "windows-1252", "                    Microsoft Windows 95 Lueminut Asenna\r\n                             elokuu 1996"},
					{"nl", "SETUP.TXT", "windows-1252", "                   Microsoft Windows 95 LEESMIJ voor Setup\r\n                               Augustus 1996"},
					{"sv", "INSTALL.TXT", "windows-1252", "     Microsoft Windows 95 - viktig information om installationen\r\n                           augusti 1996"},
					{"ja", "SETUP.TXT", "windows-31j", "                    Microsoft Windows 95 README\uff1a\u30bb\u30c3\u30c8\u30a2\u30c3\u30d7\r\n                                 1996 \u5e74 8 \u6708"},
					{"zh", "SETUP.TXT", "GBK", "        \t      \tMicrosoft Windows 95 \u5173\u4e8e\u5b89\u88c5\u7684\u81ea\u8ff0\u6587\u4ef6\r\n                \t\t1997 \u5e74 2 \u6708"},
					{"en", "SETUP.TXT", "windows-1252", "                    Microsoft Windows 95 README for Setup\r\n                               August 1995"},
					{"pl", "SETUP.TXT", "windows-1250", "      Microsoft Windows 95 - informacje na temat instalacji\r\n                      Sierpie\u0144 1995"},
					{"ru", "SETUP.TXT", "windows-1251", "     Microsoft Windows 95 README - \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430 \u043e\u043f\u0435\u0440\u0430\u0446\u0438\u043e\u043d\u043d\u043e\u0439 \u0441\u0438\u0441\u0442\u0435\u043c\u044b\r\n                         \u0410\u0432\u0433\u0443\u0441\u0442 1996"},
					{"el", "SETUP.TXT", "windows-1253", "            README \u03b3\u03b9\u03b1 \u03c4\u03b7\u03bd \u0395\u03b3\u03ba\u03b1\u03c4\u03ac\u03c3\u03c4\u03b1\u03c3\u03b7 \u03c4\u03c9\u03bd Microsoft Windows 95\r\n                            \u0391\u03cd\u03b3\u03bf\u03c5\u03c3\u03c4\u03bf\u03c2 1996"},
					{"cs", "SETUP.TXT", "windows-1250", "                Microsoft Windows 95 README pro instalaci\r\n                               Srpen 1996"},
					{"hu", "SETUP.TXT", "windows-1250", "             Microsoft Windows 95 FONTOS f\u00e1jl a telep\u00edt\u00e9shez\r\n                            1996. augusztus"},
					{"sl", "SETUP.TXT", "windows-1250", "        Microsoft Windows 95, datoteka BERIME za name\u0161\u010danje\r\n                            Avgust 1996"}};
			for (String[] o: of95) {
				File lang = new File(dir, "95-" + o[0]);
				lang.mkdirs();
				for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "WIN95_02.CAB"))
					Files.write(new File(lang, n).toPath(), one);
				Files.write(new File(lang, o[1]).toPath(), ("-----\r\n" + o[3] + "\r\n-----\r\n").getBytes(java.nio.charset.Charset.forName(o[2])));
				// a time of SETUP.EXE that is the one of no release: the year of the head tells which Windows 95 it is
				File exe95 = new File(lang, "SETUP.EXE");
				java.time.ZonedDateTime at = java.time.LocalDateTime.of(1996, 10, 18, 3, 0).atZone(java.time.ZoneId.systemDefault());
				assertTrue(exe95.setLastModified(at.toInstant().toEpochMilli()));
				s = org.dbgl.util.Win9xSetup.inspect(lang);
				assertEquals(o[0], o[0], s.language());
				assertEquals(o[0], org.dbgl.util.Win9xSetup.Edition.WINDOWS_95, s.edition());
				assertEquals(o[0], "Microsoft Windows 95" + (o[3].contains("1995") ? "": " B (OSR 2 / 2.1)"), s.title());
				// and the time of a release tells it exactly, whatever the head says
				assertTrue(exe95.setLastModified(at.withHour(12).withMinute(14).toInstant().toEpochMilli()));
				assertEquals(o[0], "Microsoft Windows 95 B (OSR 2.1)", org.dbgl.util.Win9xSetup.inspect(lang).title());
			}
			assertEquals("", org.dbgl.util.Win9xSetup.release95(950, "august 1996"));
			assertEquals("B (OSR 2)", org.dbgl.util.Win9xSetup.release95(1111, ""));
			assertEquals("B (OSR 2)", org.dbgl.util.Win9xSetup.release95(1212, "august 1996"));
			assertEquals("C (OSR 2.5)", org.dbgl.util.Win9xSetup.release95(1216, ""));
			assertEquals("C (OSR 2.5)", org.dbgl.util.Win9xSetup.release95(612, "november 1997\r\n(c) copyright microsoft corporation, 1997"));
			assertEquals("C (OSR 2.5)", org.dbgl.util.Win9xSetup.release95(2106, "1997 \u5e74 12 \u6708"));
			assertEquals("B (OSR 2 / 2.1)", org.dbgl.util.Win9xSetup.release95(-1, "1997 \u5e74 2 \u6708"));
			assertEquals("", org.dbgl.util.Win9xSetup.release95(-1, "august 1995"));
			assertEquals("", org.dbgl.util.Win9xSetup.release95(1750, ""));
			// Windows 95 A: text and time of the first release, its cabinets of the last day of 1995
			assertEquals("A (OSR 1)", org.dbgl.util.Win9xSetup.release95(950, "august 1995", 19951231));
			assertEquals("A (OSR 1)", org.dbgl.util.Win9xSetup.release95(1750, "august 1995", 19951231));
			assertEquals("", org.dbgl.util.Win9xSetup.release95(950, "august 1995", 19951002));
			assertEquals("B (OSR 2)", org.dbgl.util.Win9xSetup.release95(1111, "august 1996", 19951231));
			// a Norwegian CD of Windows 95 A: the program of the setup is INSTALL.EXE, and its head has other words
			File no95 = new File(dir, "95-no");
			no95.mkdirs();
			for (String n: List.of("INSTALL.EXE", "OEMSETUP.EXE", "PRECOPY1.CAB", "WIN95_02.CAB")) {
				Files.write(new File(no95, n).toPath(), one);
				assertTrue(new File(no95, n).setLastModified(java.time.LocalDateTime.of(1995, 12, 31, 9, 50).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()));
			}
			Files.write(new File(no95, "INSTALL.TXT").toPath(),
				"-----\r\n                    Microsoft Windows 95 VIKTIG for installering\r\n                               August 1995\r\n-----\r\n".getBytes(StandardCharsets.ISO_8859_1));
			s = org.dbgl.util.Win9xSetup.inspect(no95);
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_95, s.edition());
			assertEquals("no", s.language());
			assertEquals("Microsoft Windows 95 A (OSR 1)", s.title());
			// Windows 95 C whose text is the one of OSR 2 and whose files have the time of a copy: told by Internet Explorer 4
			assertEquals("C (OSR 2.5)", org.dbgl.util.Win9xSetup.release95(2149, "agosto de 1996", 20101205, true));
			assertEquals("B (OSR 2.1)", org.dbgl.util.Win9xSetup.release95(1214, "agosto de 1996", 19970501, true));
			assertEquals("B (OSR 2 / 2.1)", org.dbgl.util.Win9xSetup.release95(2149, "agosto de 1996", 20101205, false));
			File c95 = new File(dir, "95-es");
			Files.write(new File(c95, "NSIE4.CAB").toPath(), one);
			assertTrue(new File(c95, "SETUP.EXE").setLastModified(java.time.LocalDateTime.of(2010, 12, 5, 21, 49).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()));
			assertEquals("Microsoft Windows 95 C (OSR 2.5)", org.dbgl.util.Win9xSetup.inspect(c95).title());
			// no file about the setup, a setup program of a name not thought of: the cabinets tell the Windows, their time the release
			File bare = new File(dir, "95-bare");
			bare.mkdirs();
			for (String n: List.of("PRECOPY1.CAB", "WIN95_02.CAB")) {
				Files.write(new File(bare, n).toPath(), one);
				assertTrue(new File(bare, n).setLastModified(java.time.LocalDateTime.of(1997, 5, 1, 12, 14).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()));
			}
			s = org.dbgl.util.Win9xSetup.inspect(bare);
			assertEquals(org.dbgl.util.Win9xSetup.Edition.WINDOWS_95, s.edition());
			assertNull(s.language());
			assertEquals("Microsoft Windows 95 B (OSR 2.1)", s.title());
			File a95 = new File(dir, "95-en");
			File cabA = new File(a95, "WIN95_02.CAB");
			assertTrue(cabA.setLastModified(java.time.LocalDateTime.of(1995, 12, 31, 9, 50).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()));
			assertTrue(new File(a95, "SETUP.EXE").setLastModified(cabA.lastModified()));
			assertEquals("Microsoft Windows 95 A (OSR 1)", org.dbgl.util.Win9xSetup.inspect(a95).title());
			// the first edition of Windows 98 (and one more of Windows 95): no name of an edition, the year 1998; the name of
			// Windows may end its line without an edition before it (French, Russian)
			String[][] first = {
					{"en", "SETUP.TXT", "windows-1252", "98", "  Microsoft Windows 98 README for Setup\r\n             April 1998"},
					{"de", "SETUP.TXT", "windows-1252", "98", "   Microsoft Windows 98 Informationsdatei\r\n            f\u00fcr die Installation\r\n                 April 1998"},
					{"fr", "INSTALL.TXT", "windows-1252", "98", "            LISEZ-MOI \u00e0 propos de l'installation\r\n\t\t\tdans Microsoft Windows 98\r\n                         Avril 1998"},
					{"pt_BR", "INSTALAR.TXT", "windows-1252", "98", "  LEIAME do Microsoft Windows 98 para Instala\u00e7\u00e3o\r\n             Abril de 1998"},
					{"pt", "CONFIG.TXT", "windows-1252", "98", "  LEIAME do Microsoft Windows 98 para o\r\n          Programa de Configura\u00e7\u00e3o\r\n             Abril 1998"},
					{"ru", "SETUP.TXT", "windows-1251", "98", "\u0421\u0432\u0435\u0434\u0435\u043d\u0438\u044f \u043e\u0431 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0435 Microsoft Windows 98\r\n\t\t \u0410\u043f\u0440\u0435\u043b\u044c 1998"},
					{"ja", "SETUP.TXT", "windows-31j", "98", "                    Microsoft Windows 98 README\uff1a\u30bb\u30c3\u30c8\u30a2\u30c3\u30d7\r\n                                 1998 \u5e74 6 \u6708"},
					{"ko", "SETUP.TXT", "x-windows-949", "98", "          Microsoft Windows 98 README\r\n                     - \uc124\uce58\r\n                   1998\ub144 4\uc6d4"},
					{"tr", "SETUP.TXT", "windows-1254", "98", "  Microsoft Windows 98 Kur i\u00e7in BEN\u0130OKU\r\n             Nisan 1998"},
					{"tr", "SETUP.TXT", "windows-1254", "95", "                    Kur i\u00e7in Microsoft Windows 95 BEN\u0130OKU\r\n                               A\u011fustos 1996"}};
			for (String[] o: first) {
				File lang = new File(dir, "first-" + o[3] + o[0]);
				lang.mkdirs();
				for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "95".equals(o[3]) ? "WIN95_02.CAB": "WIN98_21.CAB"))
					Files.write(new File(lang, n).toPath(), one);
				Files.write(new File(lang, o[1]).toPath(), ("-----\r\n" + o[4] + "\r\n-----\r\n").getBytes(java.nio.charset.Charset.forName(o[2])));
				s = org.dbgl.util.Win9xSetup.inspect(lang);
				assertEquals(o[0] + o[3], o[0], s.language());
				assertEquals(o[0] + o[3], "95".equals(o[3]) ? org.dbgl.util.Win9xSetup.Edition.WINDOWS_95: org.dbgl.util.Win9xSetup.Edition.WINDOWS_98, s.edition());
				assertTrue(o[0] + o[3], s.title().startsWith("Microsoft Windows " + o[3]));
				assertEquals(o[0] + o[3], "98".equals(o[3]), s.title().equals("Microsoft Windows 98"));
			}
			// a CD that does not start the computer by itself: its files are copied to drive C first, then a boot floppy of the
			// user starts, or the setup is started from the DOS of DOSBox-X - in the country of the CD
			File noBoot = new File(dir, "noboot.iso"), es95 = new File(dir, "es95.iso");
			java.util.Map<String, byte[]> onCd = new java.util.LinkedHashMap<>();
			for (String n: List.of("SETUP.EXE", "PRECOPY1.CAB", "WIN98_21.CAB"))
				onCd.put(n, one);
			onCd.put("SETUP.TXT", "-----\r\nMicrosoft Windows 98 Zweite Ausgabe\r\n Informationsdatei\r\nApril 1999\r\n".getBytes(StandardCharsets.ISO_8859_1));
			Files.write(noBoot.toPath(), smallCd("WIN98", onCd, false));
			org.dbgl.util.Win9xSetup.Source nb = org.dbgl.util.Win9xSetup.inspect(noBoot);
			assertEquals(Boolean.FALSE, nb.bootable());
			assertEquals("SETUP.EXE", nb.program());
			assertEquals("C:\\WIN98\\SETUP", org.dbgl.util.Win9xSetup.setupCommand(nb));
			File boot = new File(dir, "boot.img");
			byte[] disk = new byte[1474560];
			disk[510] = 0x55;
			disk[511] = (byte)0xaa;
			Files.write(boot.toPath(), disk);
			assertTrue(org.dbgl.util.Win9xSetup.isBootFloppy(boot));
			disk[511] = 0;
			File noSector = new File(dir, "nosector.img");
			Files.write(noSector.toPath(), disk);
			assertFalse(org.dbgl.util.Win9xSetup.isBootFloppy(noSector));
			assertFalse(org.dbgl.util.Win9xSetup.isBootFloppy(noBoot));
			assertFalse(org.dbgl.util.Win9xSetup.isBootFloppy(null));
			List<String> byFloppy = org.dbgl.util.Win9xSetup.installLines(nb, boot);
			assertEquals(List.of("if exist c:\\command.com goto dbglhd", "if exist c:\\io.sys goto dbglhd", "if exist c:\\windows\\win.com goto dbglhd", "if exist c:\\win98\\precopy1.cab goto dbglcopied",
				"md c:\\win98", "copy d:\\win98\\*.* c:\\win98", "if exist c:\\win98\\precopy1.cab goto dbglcopied", "echo.", "dir d:\\ /w",
				"echo DBGL: The files of the setup could not be copied from the CD (d:\\win98\\).", "echo DBGL: Is the folder missing in the list above? DOSBox-X does not find names in small",
				"echo DBGL: letters in a CD image: create the image anew with ISO 9660 names in capitals.", "echo DBGL: Nothing was installed. DOSBox-X closes after a key.", "pause", "exit", ":dbglcopied", "imgmount a \"" + boot.getAbsolutePath() + "\" -t floppy", "boot a:", ":dbglhd"), byFloppy);
			List<String> byDos = org.dbgl.util.Win9xSetup.installLines(nb, null);
			assertEquals(List.of("echo [Setup]> c:\\win98\\dbgl.inf", "echo Express=1>> c:\\win98\\dbgl.inf", "echo InstallType=0>> c:\\win98\\dbgl.inf", "echo EBD=0>> c:\\win98\\dbgl.inf",
				"echo ChangeDir=0>> c:\\win98\\dbgl.inf", "echo PenWinWarning=0>> c:\\win98\\dbgl.inf", "echo Uninstall=0>> c:\\win98\\dbgl.inf", "echo ShowEula=0>> c:\\win98\\dbgl.inf",
				"echo [Network]>> c:\\win98\\dbgl.inf", "echo Display=0>> c:\\win98\\dbgl.inf", "c:", "cd \\win98", "setup /is c:\\win98\\dbgl.inf", ":dbglhd"),
				byDos.subList(16, byDos.size()));
			assertEquals(byFloppy.subList(0, 16), byDos.subList(0, 16));
			// the texts DBGL writes into a Windows: in the language of that Windows where DBGL has it, else in English
			assertEquals("Apagar Windows", org.dbgl.util.Win9xStart.texts("es")[0]);
			assertEquals("Windows beenden", org.dbgl.util.Win9xStart.texts("de")[0]);
			assertEquals(org.dbgl.util.Win9xStart.texts("pt_BR")[0], org.dbgl.util.Win9xStart.texts("pt")[0]);
			assertEquals(org.dbgl.util.Win9xStart.texts(null)[0], org.dbgl.util.Win9xStart.texts("no")[0]);
			assertTrue(org.dbgl.util.Win9xStart.texts("es")[1].contains("Apagar Windows"));
			assertTrue(org.dbgl.util.Win9xSetup.compact(nb)); // (German: only what is needed)
			// a Spanish Windows 95, its files at the top of the CD: its own name of the setup, its own folder on drive C
			onCd.clear();
			for (String n: List.of("INSTALAR.EXE", "OEMSETUP.EXE", "PRECOPY1.CAB", "WIN95_02.CAB"))
				onCd.put(n, one);
			Files.write(es95.toPath(), smallCd(null, onCd, false));
			org.dbgl.util.Win9xSetup.Source es = org.dbgl.util.Win9xSetup.inspect(es95);
			// the usual installation where the folders came out right (Spanish), the compact one in German
			assertFalse(org.dbgl.util.Win9xSetup.compact(es));
			assertTrue(String.join("|", org.dbgl.util.Win9xSetup.installLines(es, null)).contains("echo InstallType=1>> "));
			assertEquals("INSTALAR.EXE", es.program());
			assertEquals("C:\\WIN95\\INSTALAR", org.dbgl.util.Win9xSetup.setupCommand(es));
			List<String> esDos = org.dbgl.util.Win9xSetup.installLines(es, null);
			assertTrue(esDos.toString(), esDos.containsAll(List.of("md c:\\win95", "copy d:\\*.* c:\\win95", "cd \\win95", "instalar /is c:\\win95\\dbgl.inf")));
			// a CD that starts by itself: as before, whatever floppy is named
			assertEquals(org.dbgl.util.Win9xSetup.installLines(), org.dbgl.util.Win9xSetup.installLines(org.dbgl.util.Win9xSetup.inspect(flat), boot));
			assertEquals("windows-1256", org.dbgl.util.Win9xStart.charset("ar").name());
			assertEquals("windows-1255", org.dbgl.util.Win9xStart.charset("he").name());
			assertEquals("windows-1250", org.dbgl.util.Win9xStart.charset("sl").name());
			assertEquals("49,850", org.dbgl.util.Win9xSetup.country(org.dbgl.util.Win9xSetup.inspect(flat)));
			assertNull(org.dbgl.util.Win9xSetup.country(org.dbgl.util.Win9xSetup.inspect(cd95)));

			File none = new File(dir, "none");
			none.mkdirs();
			Files.write(new File(none, "SETUP.EXE").toPath(), one);
			assertFalse(org.dbgl.util.Win9xSetup.inspect(none).found());
			assertFalse(org.dbgl.util.Win9xSetup.inspect(new File(dir, "missing")).found());
			assertFalse(org.dbgl.util.Win9xSetup.inspect(null).found());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	@Test
	public void testDaumStates() throws Exception {
		File dir = Files.createTempDirectory("dbgl-daum").toFile();
		java.util.List<org.dbgl.model.aggregate.Profile> profiles = new java.util.ArrayList<>();
		File before = new File(org.dbgl.util.Savestates.root(), org.dbgl.util.DaumStates.BEFORE);
		File shared = null;
		try {
			File conf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
			org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9412, "Daum", SettingsService.DAUM_DOSBOX_FAM.title_, "2015.01.25", false, true, false, null, dir.getPath(), "",
				"", conf.getPath(), null, null, null, 0);
			assertTrue(org.dbgl.util.DaumStates.usesOwn(dbv));
			assertFalse(org.dbgl.util.ExecuteUtils.usesOwnSavestates(dbv)); // no -savedir for Daum
			for (int id: new int[] {9412, 9413}) {
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
				p.setId(id);
				p.setTitle("Game " + id);
				p.setConfigurationFileLocation(new File(dir, id + ".conf").getPath());
				p.setCapturesById();
				org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.Savestates.dir(p));
				profiles.add(p);
			}
			org.dbgl.model.aggregate.Profile a = profiles.get(0), b = profiles.get(1);
			shared = org.dbgl.util.DaumStates.sharedDir(a);
			assertEquals(new File(a.getCanonicalCaptures().getParentFile(), "save"), shared);
			assertEquals(shared, org.dbgl.util.DaumStates.sharedDir(b));
			org.apache.commons.io.FileUtils.deleteQuietly(shared);
			org.apache.commons.io.FileUtils.deleteQuietly(before);
			assertEquals(new File(org.dbgl.util.Savestates.dir(a), "daum"), org.dbgl.util.DaumStates.dir(a));
			assertTrue(org.dbgl.util.ExecuteUtils.shortcutNeedsDbgl(a));
			File owner = new File(shared, "dbgl-owner.txt");

			// a state of no profile is set aside, not given to the first game started
			shared.mkdirs();
			Files.writeString(new File(shared, "1.sav").toPath(), "of nobody");
			Files.writeString(new File(shared, "notes.txt").toPath(), "not a state");
			org.dbgl.util.DaumStates.Handle ha = org.dbgl.util.DaumStates.bringIn(a);
			assertNotNull(ha);
			assertFalse(new File(shared, "1.sav").exists());
			assertEquals("of nobody", Files.readString(new File(before, "1.sav").toPath()));
			assertTrue(new File(shared, "notes.txt").isFile());
			assertTrue(owner.isFile());
			// while it runs, a second game leaves the folder alone
			assertNull(org.dbgl.util.DaumStates.bringIn(b));
			// the profile editor can tell whose game is running
			assertEquals("9412", org.dbgl.util.DaumStates.running(shared));
			assertTrue(org.dbgl.util.DaumStates.isRunning(a));
			assertFalse(org.dbgl.util.DaumStates.isRunning(b));
			// Daum saves two states; after the end they are those of A
			Files.writeString(new File(shared, "1.sav").toPath(), "A1");
			Files.writeString(new File(shared, "10.sav").toPath(), "A10");
			org.dbgl.util.DaumStates.takeOut(ha);
			assertEquals("A1", Files.readString(new File(org.dbgl.util.DaumStates.dir(a), "1.sav").toPath()));
			assertEquals("A10", Files.readString(new File(org.dbgl.util.DaumStates.dir(a), "10.sav").toPath()));
			assertFalse(new File(shared, "1.sav").exists());
			assertFalse(owner.exists());
			assertNull(org.dbgl.util.DaumStates.running(shared));
			assertFalse(org.dbgl.util.DaumStates.isRunning(a));
			assertEquals(2, org.dbgl.util.Savestates.files(a).size()); // counted, backed up and deleted with the profile

			// B starts with none of A
			org.dbgl.util.DaumStates.Handle hb = org.dbgl.util.DaumStates.bringIn(b);
			assertNotNull(hb);
			assertFalse(new File(shared, "1.sav").exists());
			Files.writeString(new File(shared, "1.sav").toPath(), "B1");
			org.dbgl.util.DaumStates.takeOut(hb);
			assertEquals("B1", Files.readString(new File(org.dbgl.util.DaumStates.dir(b), "1.sav").toPath()));
			assertEquals("A1", Files.readString(new File(org.dbgl.util.DaumStates.dir(a), "1.sav").toPath()));

			// a run of B that did not end properly left a state and its number: it goes to B when A starts
			Files.writeString(owner.toPath(), "9413");
			Files.writeString(new File(shared, "2.sav").toPath(), "B2");
			assertNull(org.dbgl.util.DaumStates.running(shared)); // named, but not running
			ha = org.dbgl.util.DaumStates.bringIn(a);
			assertNotNull(ha);
			assertEquals("B2", Files.readString(new File(org.dbgl.util.DaumStates.dir(b), "2.sav").toPath()));
			assertFalse(new File(shared, "2.sav").exists());
			assertEquals("A1", Files.readString(new File(shared, "1.sav").toPath()));
			assertEquals("A10", Files.readString(new File(shared, "10.sav").toPath()));
			// A overwrites slot 1
			Files.writeString(new File(shared, "1.sav").toPath(), "A1 newer");
			org.dbgl.util.DaumStates.takeOut(ha);
			assertEquals("A1 newer", Files.readString(new File(org.dbgl.util.DaumStates.dir(a), "1.sav").toPath()));
			assertEquals("of nobody", Files.readString(new File(before, "1.sav").toPath()));
			// nothing half done is left anywhere
			for (File d: new File[] {shared, org.dbgl.util.DaumStates.dir(a), org.dbgl.util.DaumStates.dir(b)})
				for (String n: d.list())
					assertFalse(n, n.endsWith(".dbgl-part"));
			org.dbgl.util.DaumStates.takeOut(null);
			// the profile is deleted: its states of Daum are among those to choose, and kept ones keep their folder
			File kept = org.dbgl.util.Savestates.keepOfDeleted(a);
			try {
				assertEquals(org.dbgl.util.Savestates.deletedRoot(), kept.getParentFile());
				assertEquals("A1 newer", Files.readString(new File(kept, "daum/1.sav").toPath()));
				assertEquals("A10", Files.readString(new File(kept, "daum/10.sav").toPath()));
				org.dbgl.util.Savestates.deleteAll(a);
				assertFalse(org.dbgl.util.DaumStates.dir(a).exists());
				assertTrue(org.dbgl.util.Savestates.files(a).isEmpty());
			} finally {
				org.apache.commons.io.FileUtils.deleteQuietly(kept);
			}
		} finally {
			for (org.dbgl.model.aggregate.Profile p: profiles)
				org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.Savestates.dir(p));
			org.apache.commons.io.FileUtils.deleteQuietly(before);
			if (shared != null)
				org.apache.commons.io.FileUtils.deleteQuietly(shared);
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	@Test
	public void testSavestatesInBackup() throws Exception {
		File root = org.dbgl.util.Savestates.root();
		File state = new File(root, "9404/slot/x.sav");
		File dir = Files.createTempDirectory("dbgl-ssbak").toFile();
		SettingsService s = SettingsService.getInstance();
		boolean captures = s.getBooleanValue("backup", "captures");
		try {
			state.getParentFile().mkdirs();
			Files.writeString(state.toPath(), "state");
			File with = new File(dir, "with.zip"), without = new File(dir, "without.zip");
			org.dbgl.service.BackupService.backup(with, false, false, true);
			org.dbgl.service.BackupService.backup(without, false, false, false);
			try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(with)) {
				assertNotNull(z.getEntry("savestates/9404/slot/x.sav"));
			}
			try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(without)) {
				assertTrue(z.stream().noneMatch(e -> e.getName().startsWith("savestates/")));
			}
			if (!s.hasValue("backup", "savestates")) { // not set: as the screenshots, which they were part of before
				s.setBooleanValue("backup", "captures", true);
				assertTrue(org.dbgl.service.BackupService.savestatesWanted());
				s.setBooleanValue("backup", "captures", false);
				assertFalse(org.dbgl.service.BackupService.savestatesWanted());
			}
			assertEquals(3, org.dbgl.service.BackupService.capturesSizes().length);
		} finally {
			s.setBooleanValue("backup", "captures", captures);
			org.apache.commons.io.FileUtils.deleteQuietly(new File(root, "9404"));
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 56: Steam entries made by DBGL that give DOSBox-X the earlier folder of the save states get the new one, nothing else */
	@Test
	public void testSteamSavedirsFitted() throws Exception {
		File dir = Files.createTempDirectory("dbgl-steamss").toFile();
		try {
			File config = new File(dir, "config");
			config.mkdirs();
			java.util.Map<String, Object> root = new java.util.LinkedHashMap<>(), shortcuts = new java.util.LinkedHashMap<>();
			java.util.Map<String, Object> ours = new java.util.LinkedHashMap<>(), theirs = new java.util.LinkedHashMap<>(), tags = new java.util.LinkedHashMap<>();
			tags.put("0", "DBGL");
			ours.put("AppName", "Game");
			ours.put("Exe", "\"/x/dosbox-x\"");
			ours.put("LaunchOptions", "-conf \"/p/1.conf\" -savedir \"/data/captures/1/savestates\"");
			ours.put("tags", tags);
			theirs.put("AppName", "Other");
			theirs.put("Exe", "\"/x/dosbox-x\"");
			theirs.put("LaunchOptions", "-savedir \"/data/captures/1/savestates\"");
			shortcuts.put("0", ours);
			shortcuts.put("1", theirs);
			root.put("shortcuts", shortcuts);
			File vdf = new File(config, "shortcuts.vdf");
			Files.write(vdf.toPath(), org.dbgl.util.SteamShortcuts.write(root));
			byte[] before = Files.readAllBytes(vdf.toPath());
			org.dbgl.util.SteamShortcuts.User user = new org.dbgl.util.SteamShortcuts.User(dir, "me");
			java.util.Map<String, String> moved = java.util.Map.of("/data/captures/1/savestates", "/data/savestates/1");
			assertEquals(1, org.dbgl.util.SteamShortcuts.fixSavedirs(user, moved, false)); // Steam runs: only counted
			org.junit.Assert.assertArrayEquals(before, Files.readAllBytes(vdf.toPath()));
			java.util.Set<String> used = new java.util.HashSet<>();
			assertEquals(1, org.dbgl.util.SteamShortcuts.fixSavedirs(user, moved, true, used));
			assertEquals(java.util.Set.of("/data/savestates/1"), used); // to be made: DOSBox-X does not make it
			java.util.Map<String, Object> after = org.dbgl.util.SteamShortcuts.read(Files.readAllBytes(vdf.toPath()));
			java.util.Map<?, ?> all = (java.util.Map<?, ?>)after.get("shortcuts");
			assertEquals("-conf \"/p/1.conf\" -savedir \"/data/savestates/1\"", ((java.util.Map<?, ?>)all.get("0")).get("LaunchOptions"));
			assertEquals("-savedir \"/data/captures/1/savestates\"", ((java.util.Map<?, ?>)all.get("1")).get("LaunchOptions")); // not one of DBGL
			assertTrue(new File(config, "shortcuts.vdf.dbgl-backup").isFile());
			assertEquals(0, org.dbgl.util.SteamShortcuts.fixSavedirs(user, moved, true)); // nothing left
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 55: a profile deleted with its screenshots, its save states of DOSBox-X kept: copied (with the folders below) into savestates\deleted */
	@Test
	public void testSavestatesKeptOfDeleted() throws Exception {
		File dir = Files.createTempDirectory("dbgl-ssdel").toFile();
		org.dbgl.model.aggregate.Profile p = null;
		File kept = null, kept2 = null;
		try {
			File conf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
			org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9401, "Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
				conf.getPath(), null, null, null, 0);
			p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
			p.setId(9401);
			p.setTitle("Game: one/two");
			p.setConfigurationFileLocation(new File(dir, "9401.conf").getPath());
			p.setCapturesById();
			org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures());
			org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.Savestates.dir(p)); // alpha 56: the new place
			// none: nothing to keep, no folder made
			assertTrue(org.dbgl.util.Savestates.files(p).isEmpty());
			assertNull(org.dbgl.util.Savestates.keepOfDeleted(p));
			File states = org.dbgl.util.ExecuteUtils.savestatesDir(p);
			new File(states, "slot").mkdirs();
			Files.writeString(new File(states, "game.sav").toPath(), "state one");
			Files.writeString(new File(states, "slot/2.sav").toPath(), "state two, longer");
			p.getCanonicalCaptures().mkdirs();
			Files.writeString(new File(p.getCanonicalCaptures(), "shot.png").toPath(), "picture"); // a screenshot: not a save state
			assertEquals(2, org.dbgl.util.Savestates.files(p).size());
			assertEquals("state one".length() + "state two, longer".length(), org.dbgl.util.Savestates.size(p));
			kept = org.dbgl.util.Savestates.keepOfDeleted(p);
			assertNotNull(kept);
			assertEquals(org.dbgl.util.Savestates.DELETED, kept.getParentFile().getName());
			assertEquals(org.dbgl.util.Savestates.DIR, kept.getParentFile().getParentFile().getName());
			assertTrue(kept.getName(), kept.getName().startsWith("9401 "));
			assertEquals("state one", Files.readString(new File(kept, "game.sav").toPath()));
			assertEquals("state two, longer", Files.readString(new File(kept, "slot/2.sav").toPath()));
			assertFalse(new File(kept, "shot.png").exists());
			assertFalse(new File(kept, "game.sav.part").exists());
			assertTrue(new File(states, "game.sav").isFile()); // the own folder goes with the screenshots, not before
			// a second time (e.g. the first profile could not be removed after all): a folder of its own, the first one unchanged
			kept2 = org.dbgl.util.Savestates.keepOfDeleted(p);
			org.junit.Assert.assertNotEquals(kept, kept2);
			assertTrue(kept2.getName(), kept2.getName().endsWith(" (2)"));
			assertEquals(2, org.apache.commons.io.FileUtils.listFiles(kept, null, true).size());
		} finally {
			if (p != null) {
				org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures());
				org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.Savestates.dir(p));
			}
			if (kept != null)
				org.apache.commons.io.FileUtils.deleteQuietly(kept);
			if (kept2 != null)
				org.apache.commons.io.FileUtils.deleteQuietly(kept2);
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 52: back from a USB stick: backups of saved games at the earlier place (a stick of an earlier version) and at the new one */
	@Test
	public void testStickReturnSavegames() throws Exception {
		File base = Files.createTempDirectory("dbgl-sticksg").toFile();
		try {
			File data = new File(base, "main"), stick = new File(base, "stick/DBGL");
			File captures = new File(data, "captures/7"), savegames = new File(data, "savegames/7");
			captures.mkdirs();
			savegames.mkdirs();
			Files.writeString(new File(savegames, "20261101-100000.zip").toPath(), "here");
			long created = System.currentTimeMillis() - 100000;
			java.util.Map<Integer, java.util.Map.Entry<org.dbgl.util.StickReturn.Stats, String>> profiles = new java.util.LinkedHashMap<>();
			profiles.put(7, java.util.Map.entry(new org.dbgl.util.StickReturn.Stats(0, 0, 0), "Doom"));
			java.util.Map<String, File> paths = new java.util.LinkedHashMap<>();
			paths.put("captures/7", captures);
			paths.put("savegames/7", savegames);
			new File(stick, "captures/7/savegames").mkdirs();
			new File(stick, "savegames/7").mkdirs();
			Files.write(new File(stick, org.dbgl.util.StickReturn.MANIFEST).toPath(), org.dbgl.util.StickReturn.manifest("stick-sg", created, profiles, paths, data, new File(data, "dosroot")));
			Files.writeString(new File(stick, "savegames/7/20261101-100000.zip").toPath(), "here"); // the same: nothing to do
			Files.writeString(new File(stick, "savegames/7/20261121-100000.zip").toPath(), "made on the stick");
			Files.writeString(new File(stick, "captures/7/savegames/20261120-100000.zip").toPath(), "an earlier version on the stick");
			// alpha 54: a large file with another time on the stick (as after unpacking): compared block by block, the same content
			// is nothing to do
			byte[] big = new byte[(3 << 20) + 17];
			new java.util.Random(54).nextBytes(big);
			File hereBig = new File(savegames, "big.dat"), thereBig = new File(stick, "savegames/7/big.dat");
			Files.write(hereBig.toPath(), big);
			Files.write(thereBig.toPath(), big);
			hereBig.setLastModified(created - 3600000);
			thereBig.setLastModified(created - 7200000);
			org.dbgl.util.StickReturn.Plan plan = org.dbgl.util.StickReturn.plan(stick, java.util.Map.of(7, "Doom"), data, new File(data, "dosroot"));
			java.util.Set<String> to = new java.util.TreeSet<>();
			plan.files().forEach(f -> {
				assertFalse(f.replaces()); // nothing is replaced, nothing deleted
				to.add(data.toPath().relativize(f.to().toPath()).toString().replace(File.separatorChar, '/'));
			});
			assertEquals(java.util.Set.of("captures/7/savegames/20261120-100000.zip", "savegames/7/20261121-100000.zip"), to);
			assertTrue(plan.conflicts().isEmpty());
			// the last byte different, neither side changed since the stick was made: not guessed at
			big[big.length - 1]++;
			Files.write(thereBig.toPath(), big);
			thereBig.setLastModified(created - 7200000);
			assertEquals(java.util.List.of(hereBig), org.dbgl.util.StickReturn.plan(stick, java.util.Map.of(7, "Doom"), data, new File(data, "dosroot")).conflicts());
			// cancelled while comparing (the window of DBGL): stops with an exception
			org.junit.Assert.assertThrows(java.io.InterruptedIOException.class, () -> org.dbgl.util.StickReturn.plan(stick, java.util.Map.of(7, "Doom"), data, new File(data, "dosroot"), () -> true));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(base);
		}
	}

	/** alpha 52: backups of saved games: no big data file suggested, names, kept ones stay, the current state, large ones before a start */
	@Test
	public void testSavegameNamesKeptLarge() throws Exception {
		File dir = Files.createTempDirectory("dbgl-sav52").toFile();
		try {
			File game = new File(dir, "game");
			game.mkdirs();
			Files.write(new File(game, "EDEN.DAT").toPath(), new byte[5 * 1024 * 1024]);
			Files.writeString(new File(game, "SAVE1.SAV").toPath(), "a");
			assertEquals("SAVE1.SAV", org.dbgl.util.SavegameBackup.suggest(game)); // not the 5 MB of the game
			File conf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
			org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9300, "Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
				conf.getPath(), null, null, null, 0);
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
			p.setId(9300);
			p.setConfigurationFileLocation(new File(dir, "9300.conf").getPath());
			p.getConfiguration().getAutoexec().addMount("mount C \"" + game.getPath() + "\"");
			p.setCapturesById();
			org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures()); // left by an earlier run (the captures are in the data folder)
			org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.SavegameBackup.dir(p));
			org.dbgl.util.SavegameBackup.save(p, new org.dbgl.util.SavegameBackup.Config(true, "*.SAV", 2));
			java.util.List<File> made = new java.util.ArrayList<>();
			for (int i = 0; i < 4; i++) {
				Files.writeString(new File(game, "SAVE1.SAV").toPath(), "state " + i);
				new File(game, "SAVE1.SAV").setLastModified(1_700_000_000_000L + i * 1000L);
				File zip = org.dbgl.util.SavegameBackup.backup(p, null);
				assertNotNull(zip);
				made.add(zip);
				if (i == 0) {
					org.dbgl.util.SavegameBackup.setName(p, zip, "before the end");
					org.dbgl.util.SavegameBackup.setKept(p, zip, true);
				}
				Thread.sleep(1100); // a new name (seconds)
			}
			assertTrue(made.get(0).isFile()); // kept, not counted
			assertFalse(made.get(1).isFile()); // the oldest of the others
			assertEquals("before the end", org.dbgl.util.SavegameBackup.nameOf(p, made.get(0)));
			assertEquals(made.get(3), org.dbgl.util.SavegameBackup.current(p));
			org.dbgl.util.SavegameBackup.save(p, new org.dbgl.util.SavegameBackup.Config(true, "*.SAV", 3)); // the names stay
			assertEquals("before the end", org.dbgl.util.SavegameBackup.nameOf(p, made.get(0)));
			// a large one is not made before a start unless allowed
			org.dbgl.util.SavegameBackup.save(p, new org.dbgl.util.SavegameBackup.Config(true, "*.SAV; big.bin", 3));
			try (java.io.RandomAccessFile big = new java.io.RandomAccessFile(new File(game, "big.bin"), "rw")) {
				big.setLength(org.dbgl.util.SavegameBackup.LARGE + 1);
			}
			int before = org.dbgl.util.SavegameBackup.backups(p).size();
			org.dbgl.util.SavegameBackup.beforeStart(p);
			assertEquals(before, org.dbgl.util.SavegameBackup.backups(p).size());
			// a file of an earlier alpha (enabled, no limit then): large ones stay allowed, nothing stops without notice
			File props = new File(org.dbgl.util.SavegameBackup.dir(p), "savegames.properties");
			Files.writeString(props.toPath(), "enabled=true\npatterns=*.SAV; big.bin\nkeep=3\n");
			assertTrue(org.dbgl.util.SavegameBackup.largeAllowed(p));
			org.dbgl.util.SavegameBackup.save(p, new org.dbgl.util.SavegameBackup.Config(true, "*.SAV; big.bin", 3));
			assertTrue(org.dbgl.util.SavegameBackup.largeAllowed(p)); // kept when written by alpha 52
			Files.writeString(props.toPath(), "enabled=false\npatterns=*.SAV\nkeep=3\n");
			assertFalse(org.dbgl.util.SavegameBackup.largeAllowed(p)); // was off: asked when switched on
			org.apache.commons.io.FileUtils.deleteQuietly(p.getCanonicalCaptures());
			org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.SavegameBackup.dir(p));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 52: points 8 to 13 of the list: second backup place, Steam pictures, TV played last, next part, duplicates by content, mixer */
	@Test
	public void testListPointsAlpha52() throws Exception {
		File dir = Files.createTempDirectory("dbgl-list52").toFile();
		try {
			// 8: OneDrive by its variable, Dropbox by its info.json and in the home folder, each once
			File one = new File(dir, "OneDrive"), box = new File(dir, "Dropbox"), home = new File(dir, "home");
			one.mkdirs();
			box.mkdirs();
			new File(home, "Dropbox (Firma)").mkdirs();
			File info = new File(new File(new File(dir, "local"), "Dropbox"), "info.json");
			info.getParentFile().mkdirs();
			Files.writeString(info.toPath(), new org.json.JSONObject().put("personal", new org.json.JSONObject().put("path", box.getPath())).toString());
			java.util.Map<String, File> clouds = org.dbgl.util.SecondBackupPlace.cloudFolders(java.util.Map.of("OneDrive", one.getPath(), "LOCALAPPDATA", new File(dir, "local").getPath()), home);
			assertEquals(java.util.List.of("OneDrive", "Dropbox", "Dropbox (Firma)"), new java.util.ArrayList<>(clouds.keySet()));
			assertEquals("Space Quest III The Pirates", org.dbgl.util.SecondBackupPlace.safe("Space Quest III: The Pirates?"));
			assertEquals("profile", org.dbgl.util.SecondBackupPlace.safe("***"));
			File target = new File(dir, "target");
			for (int i = 1; i <= 4; i++) {
				File zip = new File(dir, "2026110" + i + "-120000.zip");
				Files.writeString(zip.toPath(), "x" + i);
				org.dbgl.util.SecondBackupPlace.copyAndPrune(zip, target, 2, f -> f.getName().endsWith(".zip"));
			}
			assertEquals(java.util.List.of("20261103-120000.zip", "20261104-120000.zip"), java.util.Arrays.stream(target.list()).sorted().toList());
			assertTrue(org.dbgl.service.BackupService.isSavegamePart("12/savegames/20261101-120000.zip"));
			assertFalse(org.dbgl.service.BackupService.isSavegamePart("12/shot0001.png"));
			// 9: how Steam names the pictures of its library
			assertEquals("", org.dbgl.util.SteamShortcuts.artSuffix("banner"));
			assertEquals("_hero", org.dbgl.util.SteamShortcuts.artSuffix("hero"));
			assertEquals("_logo", org.dbgl.util.SteamShortcuts.artSuffix("logo"));
			assertEquals("p", org.dbgl.util.SteamShortcuts.artSuffix("cover"));
			assertNull(org.dbgl.util.SteamShortcuts.artSuffix("icon"));
			assertEquals(org.dbgl.util.searchengine.SteamGridDbSearchEngine.normalized("Commander Keen: Goodbye, Galaxy!"), org.dbgl.util.searchengine.SteamGridDbSearchEngine.normalized("commander keen goodbye galaxy"));
			// 11: the series from the groups of MobyGames, the next part of a series
			assertEquals("Space Quest", org.dbgl.util.searchengine.MobyGamesSearchEngine.seriesOf(java.util.List.of("Gameplay feature: Death", "Series: Space Quest")));
			assertEquals("Commander Keen", org.dbgl.util.searchengine.MobyGamesSearchEngine.seriesOf(java.util.List.of("Commander Keen series")));
			assertEquals("", org.dbgl.util.searchengine.MobyGamesSearchEngine.seriesOf(java.util.List.of("Protagonist: Roger Wilco")));
			File conf = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
			org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9100, "Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
				conf.getPath(), null, null, null, 0);
			List<org.dbgl.model.aggregate.Profile> games = new java.util.ArrayList<>();
			String[][] keen = {{"Commander Keen 1", "1"}, {"Commander Keen 4", "4"}, {"Commander Keen 5", "5"}, {"Space Quest", "1"}};
			for (int i = 0; i < keen.length; i++) {
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
				p.setId(9100 + i);
				p.setTitle(keen[i][0]);
				p.setSeries(i == 3 ? "Space Quest": "Commander Keen", Integer.parseInt(keen[i][1]));
				p.setStats(new org.dbgl.model.GenericStats(new java.util.Date(), new java.util.Date(), i == 0 ? new java.util.Date(1000L): i == 2 ? new java.util.Date(5000L): null, i == 0 || i == 2 ? 1: 0));
				games.add(p);
			}
			assertEquals("Commander Keen 4", org.dbgl.util.SeriesSuggester.nextPart(games, games.get(0)).getTitle());
			assertTrue(org.dbgl.util.SeriesSuggester.neverPlayed(games.get(1)));
			assertNull(org.dbgl.util.SeriesSuggester.nextPart(games, games.get(2))); // the last part
			assertNull(org.dbgl.util.SeriesSuggester.nextPart(games, games.get(3))); // alone in its series
			// 10: played last: only those played, the newest first
			assertEquals(java.util.List.of("Commander Keen 5", "Commander Keen 1"), org.dbgl.gui.tv.TvMode.recent(games).stream().map(org.dbgl.model.aggregate.Profile::getTitle).toList());
			// 12: the same program in two folders by its content; small programs and batch files are not compared
			File a = new File(dir, "a/KEEN4E.EXE"), c = new File(dir, "c/KEEN4E.EXE"), bat = new File(dir, "a/START.BAT"), small = new File(dir, "a/SMALL.EXE");
			a.getParentFile().mkdirs();
			c.getParentFile().mkdirs();
			byte[] data = new byte[20000];
			new java.util.Random(4).nextBytes(data);
			Files.write(a.toPath(), data);
			Files.write(c.toPath(), data);
			Files.write(bat.toPath(), new byte[20000]);
			Files.write(small.toPath(), new byte[100]);
			assertNotNull(org.dbgl.util.DuplicateProfiles.contentSum(a));
			assertEquals(org.dbgl.util.DuplicateProfiles.contentSum(a), org.dbgl.util.DuplicateProfiles.contentSum(c));
			assertNull(org.dbgl.util.DuplicateProfiles.contentSum(bat));
			assertNull(org.dbgl.util.DuplicateProfiles.contentSum(small));
			assertTrue(org.dbgl.util.DuplicateProfiles.startsWindows("WIN.COM")); // many games start Windows first: no duplicates by that
			assertTrue(org.dbgl.util.DuplicateProfiles.startsWindows("win"));
			assertFalse(org.dbgl.util.DuplicateProfiles.startsWindows("WINGS.EXE"));
			// 13: the MIDI channels of DOSBox Staging in the mixer, and what the mixer does not show is kept
			org.dbgl.model.MixerCommand staging = new org.dbgl.model.MixerCommand("master 70:70 mt32 150:150 innovation 50:50",
				new String[] {"master", "pcspeaker", "sb", "gus", "opl", "disney", "cdaudio", "mt32", "fsynth", "soundcanvas"}, new boolean[10]);
			assertEquals(10, staging.getChannelCount());
			assertEquals("master 70:70 mt32 150:150 innovation 50:50", staging.toString());
			org.dbgl.model.MixerCommand classic = new org.dbgl.model.MixerCommand("master 80:80 mt32 150:150", new String[] {"master", "spkr", "sb", "gus", "fm", "disney", "cdaudio"},
				new boolean[7]);
			assertEquals(7, classic.getChannelCount());
			assertEquals("master 80:80 mt32 150:150", classic.toString()); // before, mt32 was lost
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 52: the shader preview: the kinds of the shader field, the test picture and the pictures drawn from it */
	@Test
	public void testShaderPreview() {
		assertEquals("crtauto", org.dbgl.util.ShaderPreview.kindOf("crt-auto"));
		assertEquals("crt", org.dbgl.util.ShaderPreview.kindOf("crt/crt-hyllian:monochrome-hires"));
		assertEquals("sharp", org.dbgl.util.ShaderPreview.kindOf("sharp"));
		assertEquals("nearest", org.dbgl.util.ShaderPreview.kindOf("none"));
		assertNull(org.dbgl.util.ShaderPreview.kindOf("my-own-shader.glsl"));
		assertNull(org.dbgl.util.ShaderPreview.kindOf(""));
		java.awt.image.BufferedImage test = org.dbgl.util.ShaderPreview.testImage();
		assertEquals(320, test.getWidth());
		assertEquals(200, test.getHeight());
		for (String kind: new String[] {"nearest", "bilinear", "interpolation", "sharp", "scanlines", "rgb", "crt", "crtauto", "crtautoarcade", "crtautoarcadesharp", "crtcurved", "advmame",
				"xbr"}) {
			assertTrue(kind, org.dbgl.util.ShaderPreview.supports(kind));
			java.awt.image.BufferedImage img = org.dbgl.util.ShaderPreview.render(kind, 160, 120);
			assertEquals(kind, 160, img.getWidth());
			assertEquals(kind, 120, img.getHeight());
		}
		// without shader the picture stays in its 16 colours; the curved screen has black corners
		java.awt.image.BufferedImage hard = org.dbgl.util.ShaderPreview.render("nearest", 640, 400);
		assertEquals(test.getRGB(10, 10) & 0xFFFFFF, hard.getRGB(20, 20) & 0xFFFFFF);
		assertEquals(0, org.dbgl.util.ShaderPreview.render("crtcurved", 160, 120).getRGB(0, 0) & 0xFFFFFF);
	}

	/** alpha 52: a link to a file that is not there (moved manual, Vogons) says so; web addresses and files that are there do not */
	@Test
	public void testMissingFile() throws java.io.IOException {
		java.io.File there = java.io.File.createTempFile("dbgl-link", ".txt");
		try {
			assertFalse(org.dbgl.util.SystemUtils.missingFile(there.getPath()));
			assertFalse(org.dbgl.util.SystemUtils.missingFile(there.toURI().toString()));
			java.io.File gone = new java.io.File(there.getParentFile(), "dbgl-not-there-" + System.nanoTime() + ".pdf");
			assertTrue(org.dbgl.util.SystemUtils.missingFile(gone.getPath()));
			assertTrue(org.dbgl.util.SystemUtils.missingFile(gone.toURI().toString()));
			assertTrue(org.dbgl.util.SystemUtils.missingFile("docs-not-there-" + System.nanoTime() + "/manual.pdf"));
			assertFalse(org.dbgl.util.SystemUtils.missingFile("https://www.mobygames.com/game/190/alley-cat/"));
			assertFalse(org.dbgl.util.SystemUtils.missingFile("mailto:someone@example.org"));
			assertFalse(org.dbgl.util.SystemUtils.missingFile(""));
		} finally {
			there.delete();
		}
	}

	/** alpha 53: the welcome wizard by itself only at the very first start: never shown and no profiles yet */
	@Test
	public void testWelcomeDue() {
		assertTrue(org.dbgl.gui.dialog.WelcomeWizard.due(false, 0));
		assertFalse(org.dbgl.gui.dialog.WelcomeWizard.due(true, 0)); // shown (or skipped) once
		assertFalse(org.dbgl.gui.dialog.WelcomeWizard.due(false, 12)); // updated from an earlier DBGL: has profiles
	}

	/** alpha 53: games learned from profiles: kept in a file of their own, read back, recognized by the start program */
	@Test
	public void testOwnKnownGames() throws Exception {
		File dir = Files.createTempDirectory("dbgl-ownknown-").toFile();
		File f = org.dbgl.util.OwnKnownGames.file(dir);
		assertTrue(org.dbgl.util.OwnKnownGames.load(f).isEmpty()); // no file yet
		String md5 = "0123456789abcdef0123456789abcdef", other = "fedcba9876543210fedcba9876543210";
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> entries = java.util.List.of(
			new org.dbgl.util.OwnKnownGames.Entry("Ishar: Legend of the Fortress", "Silmarils", "Silmarils", "1992", "RPG",
				java.util.List.of(new org.dbgl.util.OwnKnownGames.KnownFile("ISHAR.EXE", md5, false), new org.dbgl.util.OwnKnownGames.KnownFile("INSTALL.EXE", other, true))));
		org.dbgl.util.OwnKnownGames.save(f, entries);
		assertTrue(f.getPath().replace('\\', '/').endsWith("config/known-games.json"));
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> read = org.dbgl.util.OwnKnownGames.load(f);
		assertEquals(entries, read);
		assertTrue(org.dbgl.util.OwnKnownGames.filenames(read).containsAll(java.util.List.of("ISHAR.EXE", "ishar.exe", "INSTALL.EXE")));
		// the start program with its checksum, in any case; another checksum (another version) is not the game
		assertEquals("Ishar: Legend of the Fortress", org.dbgl.util.OwnKnownGames.match(read, java.util.Map.of("ishar.exe", md5, "README.TXT", other)).title());
		assertNull(org.dbgl.util.OwnKnownGames.match(read, java.util.Map.of("ISHAR.EXE", other)));
		assertNull(org.dbgl.util.OwnKnownGames.match(read, java.util.Map.of("INSTALL.EXE", other))); // the setup program alone is not enough
		// TEST24: the start program changed (another checksum), the setup program the same: still the game; the setup alone is not
		String changed = "00000000000000000000000000000000";
		assertEquals("Ishar: Legend of the Fortress", org.dbgl.util.OwnKnownGames.matchBySetup(read, java.util.Map.of("ISHAR.EXE", changed, "install.exe", other)).title());
		assertNull(org.dbgl.util.OwnKnownGames.matchBySetup(read, java.util.Map.of("INSTALL.EXE", other)));
		// TEST29: several learned games in one folder: all of them
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> wc = java.util.List.of(new org.dbgl.util.OwnKnownGames.Entry("WC2", "", "", "", "", java.util.List.of(new org.dbgl.util.OwnKnownGames.KnownFile("WC2.EXE", md5, false))),
			new org.dbgl.util.OwnKnownGames.Entry("SO1", "", "", "", "", java.util.List.of(new org.dbgl.util.OwnKnownGames.KnownFile("SO1.EXE", other, false))));
		assertEquals(2, org.dbgl.util.OwnKnownGames.matchAll(wc, java.util.Map.of("WC2.EXE", md5, "so1.exe", other)).size());
		assertEquals(java.util.List.of("WC2"), org.dbgl.util.OwnKnownGames.report(wc, java.util.Map.of("WC2.EXE", java.util.Set.of(md5), "SO1.EXE", java.util.Set.of(other)), java.util.Set.of("WC2")).recognized().subList(0, 1));
		assertTrue(org.dbgl.util.OwnKnownGames.report(wc, java.util.Map.of("WC2.EXE", java.util.Set.of(md5), "SO1.EXE", java.util.Set.of(other)), java.util.Set.of("WC2")).changed().isEmpty());
		assertNull(org.dbgl.util.OwnKnownGames.matchBySetup(read, java.util.Map.of("ISHAR.EXE", changed, "INSTALL.EXE", changed)));
		// what became of the learned games in a search
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> two = new java.util.ArrayList<>(read);
		two.add(new org.dbgl.util.OwnKnownGames.Entry("Gone", "", "", "", "", java.util.List.of(new org.dbgl.util.OwnKnownGames.KnownFile("GONE.EXE", md5, false))));
		org.dbgl.util.OwnKnownGames.Report report = org.dbgl.util.OwnKnownGames.report(two, java.util.Map.of("ishar.exe", java.util.Set.of(changed)), java.util.Set.of());
		assertEquals(java.util.List.of("Ishar: Legend of the Fortress (ISHAR.EXE)"), report.changed());
		assertEquals(java.util.List.of("Gone (GONE.EXE)"), report.missing());
		assertEquals(java.util.List.of("Gone"), org.dbgl.util.OwnKnownGames.report(two, java.util.Map.of(), java.util.Set.of("Gone")).recognized());
		// what is no valid entry is left out: no title, a path as name, a bad checksum
		Files.writeString(f.toPath(), "{\"games\":[{\"title\":\"\",\"files\":[{\"name\":\"A.EXE\",\"md5\":\"" + md5 + "\"}]},"
				+ "{\"title\":\"B\",\"files\":[{\"name\":\"..\\\\B.EXE\",\"md5\":\"" + md5 + "\"}]},{\"title\":\"C\",\"files\":[{\"name\":\"C.EXE\",\"md5\":\"xyz\"}]},"
				+ "{\"title\":\"D\",\"files\":[{\"name\":\"D.EXE\",\"md5\":\"" + md5.toUpperCase() + "\"}]}]}");
		assertEquals(java.util.List.of("D"), org.dbgl.util.OwnKnownGames.load(f).stream().map(org.dbgl.util.OwnKnownGames.Entry::title).toList());
		Files.writeString(f.toPath(), "{ damaged");
		assertTrue(org.dbgl.util.OwnKnownGames.load(f).isEmpty());
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/** alpha 53: learning from a profile: start and setup program with checksums, its details; a ScummVM-free, Windows-free game */
	@Test
	public void testOwnKnownGamesLearnFromProfile() throws Exception {
		File dir = Files.createTempDirectory("dbgl-ownlearn-").toFile();
		File dosboxConf = new File(dir, "dosbox.conf");
		Files.copy(new File(DATA_DIR, "dosbox-staging-0.83.0.conf").toPath(), dosboxConf.toPath());
		org.dbgl.model.aggregate.DosboxVersion dbv = DosboxVersionFactory.create(9100, "Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
			dosboxConf.getPath(), null, null, null, 0);
		dbv.resetAndLoadConfiguration();
		File game = new File(dir, "ISHAR");
		game.mkdirs();
		Files.write(new File(game, "ISHAR.EXE").toPath(), program(false));
		Files.write(new File(game, "INSTALL.EXE").toPath(), "setup".getBytes());
		org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(dbv, null);
		p.setTitle("Ishar: Legend of the Fortress");
		assertFalse(org.dbgl.util.OwnKnownGames.worthLearning(p)); // a title alone: perhaps only the name of the folder
		p.setYear("1992");
		assertTrue(org.dbgl.util.OwnKnownGames.worthLearning(p));
		p.setAutoexecSettings(new File(game, "ISHAR.EXE").getAbsolutePath(), "");
		p.setSetupFileLocation(new File(game, "INSTALL.EXE").getAbsolutePath());
		File f = org.dbgl.util.OwnKnownGames.file(dir);
		assertEquals(1, org.dbgl.util.OwnKnownGames.learn(f, java.util.List.of(p)));
		assertEquals(1, org.dbgl.util.OwnKnownGames.learn(f, java.util.List.of(p))); // again: replaced, not twice
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> read = org.dbgl.util.OwnKnownGames.load(f);
		assertEquals(1, read.size());
		assertEquals("ISHAR.EXE", read.get(0).main().name());
		assertEquals(org.dbgl.util.OwnKnownGames.md5(new File(game, "ISHAR.EXE")), read.get(0).main().md5());
		assertEquals("INSTALL.EXE", read.get(0).setupFile().name());
		assertEquals("1992", read.get(0).year());
		assertFalse(Files.readString(f.toPath()).contains(dir.getName())); // no paths kept
		// the import of known games: the folder recognized by the start program learned, with the details and the setup program
		java.util.List<org.apache.commons.lang3.tuple.ImmutablePair<File, byte[]>> files = new java.util.ArrayList<>();
		for (String n: new String[] {"ISHAR.EXE", "INSTALL.EXE"})
			files.add(new org.apache.commons.lang3.tuple.ImmutablePair<>(new File(game, n), org.dbgl.util.FilesUtils.md5(new File(game, n))));
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry e = org.dbgl.gui.dialog.wizard.ImportDirDialog.ownGameDirEntry(game, files, read, "own");
		assertEquals("Ishar: Legend of the Fortress", e.webProfile_.getTitle());
		assertEquals("1992", e.webProfile_.getYear());
		assertEquals(new File(game, "ISHAR.EXE"), e.getMain());
		assertEquals(new File(game, "INSTALL.EXE"), e.getSetup());
		assertEquals(50, e.score_);
		Files.write(new File(game, "ISHAR.EXE").toPath(), program(true)); // another version of the program: not recognized
		files.set(0, new org.apache.commons.lang3.tuple.ImmutablePair<>(new File(game, "ISHAR.EXE"), org.dbgl.util.FilesUtils.md5(new File(game, "ISHAR.EXE"))));
		// TEST24: the setup program still the same: recognized, with a lower score; without the setup program not
		assertEquals(30, org.dbgl.gui.dialog.wizard.ImportDirDialog.ownGameDirEntry(game, files, read, "own").score_);
		assertNull(org.dbgl.gui.dialog.wizard.ImportDirDialog.ownGameDirEntry(game, files.subList(0, 1), read, "own"));
		// the import from a folder: a whole game folder, the start program in a folder below; an unknown folder is not in the result
		File collection = new File(dir, "collection");
		File copy = new File(collection, "Ishar 1/BIN");
		copy.mkdirs();
		Files.write(new File(copy, "ISHAR.EXE").toPath(), program(false)); // the version learned (the one in the game was changed above)
		Files.copy(new File(game, "INSTALL.EXE").toPath(), new File(collection, "Ishar 1/INSTALL.EXE").toPath());
		File other = new File(collection, "Other");
		other.mkdirs();
		Files.write(new File(other, "OTHER.EXE").toPath(), program(false));
		java.util.Map<File, org.dbgl.model.repository.GameFilesRepository.GameDirEntry> rec = org.dbgl.gui.dialog.wizard.ImportDirDialog.recognize(
			List.of(new File(collection, "Ishar 1"), other), read, false, "own");
		assertEquals(java.util.Set.of(new File(collection, "Ishar 1")), rec.keySet());
		assertEquals(new File(copy, "ISHAR.EXE"), rec.get(new File(collection, "Ishar 1")).getMain());
		assertEquals(new File(collection, "Ishar 1/INSTALL.EXE"), rec.get(new File(collection, "Ishar 1")).getSetup());
		assertEquals("Ishar: Legend of the Fortress", rec.get(new File(collection, "Ishar 1")).webProfile_.getTitle());
		// Windows started: not the game
		p.setAutoexecSettings(new File(game, "WIN.COM").getAbsolutePath(), "");
		Files.write(new File(game, "WIN.COM").toPath(), new byte[10]);
		assertNull(org.dbgl.util.OwnKnownGames.fromProfile(p));
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/**
	 * alpha 53: the recognition of known games by the database of DBGL: a folder given up on leaves no scores behind for the next,
	 * and one further file alone is not enough
	 */
	@Test
	public void testKnownGamesScoring() throws Exception {
		java.lang.reflect.Method construct = org.dbgl.gui.dialog.wizard.ImportDirDialog.class.getDeclaredMethod("constructGameDirEntry", File.class, List.class, java.util.Map.class);
		construct.setAccessible(true);
		File dir = Files.createTempDirectory("dbgl-knownscore-").toFile();
		File data = new File(dir, "DATA"); // known files, but no program: given up on
		data.mkdirs();
		Files.write(new File(data, "LEVEL1.DAT").toPath(), "level".getBytes());
		Files.write(new File(data, "LEVEL2.DAT").toPath(), "level2".getBytes());
		File driver = new File(dir, "OTHER"); // only a further file that many games have, and a program of its own
		driver.mkdirs();
		Files.write(new File(driver, "SNDDRV.COM").toPath(), "driver".getBytes());
		Files.write(new File(driver, "OTHER.EXE").toPath(), program(false));
		java.util.function.Function<File, byte[]> md5 = f -> {
			try {
				return org.dbgl.util.FilesUtils.md5(f);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		};
		org.dbgl.model.repository.GameFilesRepository.GameData game = new org.dbgl.model.repository.GameFilesRepository.GameData();
		java.util.Map<String, org.dbgl.model.repository.GameFilesRepository.FileData> set = new java.util.HashMap<>();
		set.put("LEVEL1.DAT", new org.dbgl.model.repository.GameFilesRepository.FileData(org.dbgl.model.repository.GameFilesRepository.FileType.EXTRA, md5.apply(new File(data, "LEVEL1.DAT"))));
		set.put("LEVEL2.DAT", new org.dbgl.model.repository.GameFilesRepository.FileData(org.dbgl.model.repository.GameFilesRepository.FileType.EXTRA, md5.apply(new File(data, "LEVEL2.DAT"))));
		set.put("SNDDRV.COM", new org.dbgl.model.repository.GameFilesRepository.FileData(org.dbgl.model.repository.GameFilesRepository.FileType.EXTRA, md5.apply(new File(driver, "SNDDRV.COM"))));
		game.fileSets_.add(new org.dbgl.model.repository.GameFilesRepository.FileSet(set));
		java.util.Map<Integer, org.dbgl.model.repository.GameFilesRepository.GameData> games = new java.util.HashMap<>(java.util.Map.of(1, game));
		List<org.apache.commons.lang3.tuple.ImmutablePair<File, byte[]>> dataFiles = List.of(
			new org.apache.commons.lang3.tuple.ImmutablePair<>(new File(data, "LEVEL1.DAT"), md5.apply(new File(data, "LEVEL1.DAT"))),
			new org.apache.commons.lang3.tuple.ImmutablePair<>(new File(data, "LEVEL2.DAT"), md5.apply(new File(data, "LEVEL2.DAT"))));
		assertNull(construct.invoke(null, data, dataFiles, games)); // no program in it
		assertEquals(0, game.fileSets_.get(0).getScore()); // before: 20 left behind
		List<org.apache.commons.lang3.tuple.ImmutablePair<File, byte[]>> driverFiles = List.of(
			new org.apache.commons.lang3.tuple.ImmutablePair<>(new File(driver, "SNDDRV.COM"), md5.apply(new File(driver, "SNDDRV.COM"))));
		assertNull(construct.invoke(null, driver, driverFiles, games)); // before: the game of the data files, or of the driver alone
		assertEquals(0, game.fileSets_.get(0).getScore());
		// a start program that two games have (e.g. SIERRA.COM): no game; the setup program alone: no game either
		File sierra = new File(dir, "SQ3");
		sierra.mkdirs();
		Files.write(new File(sierra, "SIERRA.COM").toPath(), program(false));
		Files.write(new File(sierra, "INSTALL.EXE").toPath(), "install".getBytes());
		byte[] loader = md5.apply(new File(sierra, "SIERRA.COM")), install = md5.apply(new File(sierra, "INSTALL.EXE"));
		games.clear();
		for (int id = 1; id <= 2; id++) {
			org.dbgl.model.repository.GameFilesRepository.GameData g = new org.dbgl.model.repository.GameFilesRepository.GameData();
			java.util.Map<String, org.dbgl.model.repository.GameFilesRepository.FileData> fs = new java.util.HashMap<>();
			fs.put("SIERRA.COM", new org.dbgl.model.repository.GameFilesRepository.FileData(org.dbgl.model.repository.GameFilesRepository.FileType.MAIN, loader));
			if (id == 1)
				fs.put("INSTALL.EXE", new org.dbgl.model.repository.GameFilesRepository.FileData(org.dbgl.model.repository.GameFilesRepository.FileType.SETUP, install));
			g.fileSets_.add(new org.dbgl.model.repository.GameFilesRepository.FileSet(fs));
			g.webProfile_.setGameId(100 + id);
			games.put(id, g);
		}
		List<org.apache.commons.lang3.tuple.ImmutablePair<File, byte[]>> sierraFiles = List.of(
			new org.apache.commons.lang3.tuple.ImmutablePair<>(new File(sierra, "SIERRA.COM"), loader),
			new org.apache.commons.lang3.tuple.ImmutablePair<>(new File(sierra, "INSTALL.EXE"), install));
		// two releases of the same game share their start program: that still counts (the map has releases, not games)
		java.util.Map<Integer, org.dbgl.model.repository.GameFilesRepository.GameData> releases = new java.util.HashMap<>(games);
		releases.get(2).webProfile_.setGameId(101);
		java.lang.reflect.Method score = org.dbgl.gui.dialog.wizard.ImportDirDialog.class.getDeclaredMethod("scoreGameDirEntry", File.class, List.class, java.util.Map.class);
		score.setAccessible(true);
		try {
			score.invoke(null, sierra, sierraFiles, releases); // gets as far as the details of the database, which this test does not have
		} catch (java.lang.reflect.InvocationTargetException expected) {
			// fine
		}
		assertEquals(50, releases.get(1).fileSets_.get(0).getScore()); // SIERRA.COM 35 and INSTALL.EXE 15 counted
		releases.values().forEach(x -> x.fileSets_.forEach(y -> y.set_.values().forEach(org.dbgl.model.repository.GameFilesRepository.FileData::resetScore)));
		releases.get(2).webProfile_.setGameId(102);
		assertNull(construct.invoke(null, sierra, sierraFiles, games)); // the loader counts for neither, the setup program (15) alone is too little
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/** alpha 53: the start program guessed for a game recognized by other files */
	@Test
	public void testImportGuessMain() {
		File dir = new File("GAMES", "BLOOD");
		java.util.function.Function<String, File> f = n -> new File(dir, n);
		java.util.function.BiFunction<List<File>, List<String>, String> guess = (exes, names) -> org.dbgl.gui.dialog.wizard.ImportDirDialog.guessMain(dir, exes, names).map(
			x -> dir.toPath().relativize(x.toPath()).toString().replace('\\', '/')).orElse("-");
		// the start program of the database by its name (here patched, so another checksum), in the folder itself before one below
		assertEquals("BLOOD.EXE", guess.apply(List.of(f.apply("3DFX.EXE"), f.apply("BLOOD.EXE"), f.apply("SUB/BLOOD.EXE"), f.apply("SETUP.EXE")), List.of("BLOOD.EXE")));
		assertEquals("SUB/BLOOD.EXE", guess.apply(List.of(f.apply("SETUP.EXE"), f.apply("SUB/BLOOD.EXE")), List.of("blood.exe")));
		// else one named like the folder
		assertEquals("BLOOD.BAT", guess.apply(List.of(f.apply("A.EXE"), f.apply("BLOOD.BAT"), f.apply("SETUP.EXE")), List.of()));
		// else the only program that is no helper
		assertEquals("GAME.EXE", guess.apply(List.of(f.apply("GAME.EXE"), f.apply("SETUP.EXE"), f.apply("DOS4GW.EXE"), f.apply("INSTALL.EXE")), List.of()));
		// two candidates: none guessed
		assertEquals("-", guess.apply(List.of(f.apply("A.EXE"), f.apply("B.EXE"), f.apply("SETUP.EXE")), List.of()));
		assertEquals("-", guess.apply(List.of(f.apply("SETUP.EXE"), f.apply("SUB/GAME.EXE")), List.of()));
	}

	/** alpha 53: DOSBox and ScummVM themselves are no games: their folders are left out of the import from a folder */
	@Test
	public void testUnlinkedLeavesOutDosbox() throws Exception {
		File root = Files.createTempDirectory("dbgl-unlinkeddosbox-").toFile();
		new File(root, "Doom").mkdirs();
		Files.write(new File(root, "Doom/DOOM.EXE").toPath(), program(false));
		new File(root, "dosbox-x/drivez").mkdirs(); // a DOSBox-X with DOS tools of its own
		Files.write(new File(root, "dosbox-x/dosbox-x.exe").toPath(), program(true));
		Files.write(new File(root, "dosbox-x/drivez/MOUSE.COM").toPath(), new byte[100]);
		Files.write(new File(root, "dosbox-x/drivez/BOOTBOX.EXE").toPath(), program(false));
		new File(root, "Staging/tools").mkdirs(); // entered in DBGL: left out whatever it holds
		Files.write(new File(root, "Staging/tools/TOOL.EXE").toPath(), program(false));
		new File(root, "GogGame/DOSBOX").mkdirs(); // a game of GOG with its DOSBox below: counted as before
		Files.write(new File(root, "GogGame/goggame-1.info").toPath(), "{}".getBytes());
		Files.write(new File(root, "GogGame/DOSBOX/dosbox.exe").toPath(), program(true));
		Files.write(new File(root, "GogGame/GAME.EXE").toPath(), program(false));
		org.dbgl.util.UnlinkedGames.Result r = org.dbgl.util.UnlinkedGames.find(root, java.util.List.of(), java.util.List.of(new File(root, "Staging")), null, () -> false);
		assertEquals(java.util.List.of("Doom"), r.games().stream().map(g -> g.dir().getName()).toList());
		assertEquals(1, r.store());
		assertEquals(0, r.empty());
		// a DOSBox in the chosen folder itself or above it (e.g. DBGL's own folder) does not leave everything out
		r = org.dbgl.util.UnlinkedGames.find(root, java.util.List.of(), java.util.List.of(root, root.getParentFile()), null, () -> false);
		assertEquals(java.util.List.of("Doom", "Staging"), r.games().stream().map(g -> g.dir().getName()).toList());
		org.apache.commons.io.FileUtils.deleteDirectory(root);
	}

	/** alpha 53: the import has the newest DOSBox Staging chosen at first, else the default version */
	@Test
	public void testImportPreselectsStaging() {
		org.dbgl.model.aggregate.DosboxVersion plain = org.dbgl.model.factory.DosboxVersionFactory.create("DOSBox 0.74-3", "DOSBox", "0.74-3", true, false, false, null, "a", "", "", "a/dosbox.conf");
		org.dbgl.model.aggregate.DosboxVersion s82 = org.dbgl.model.factory.DosboxVersionFactory.create("DOSBox Staging 0.82.2", "DOSBox Staging", "0.82.2", false, false, false, null, "b", "", "", "b/dosbox.conf");
		org.dbgl.model.aggregate.DosboxVersion s83 = org.dbgl.model.factory.DosboxVersionFactory.create("DOSBox Staging 0.83.1", "DOSBox Staging", "0.83.1", false, false, false, null, "c", "", "", "c/dosbox.conf");
		org.dbgl.model.aggregate.DosboxVersion x = org.dbgl.model.factory.DosboxVersionFactory.create("DOSBox-X 2026.10.01", "DOSBox-X", "2026.10.01", false, false, false, null, "d", "", "", "d/dosbox-x.conf");
		assertSame(s83, org.dbgl.gui.dialog.StoreImportDialog.preselected(java.util.List.of(plain, s83, s82, x), plain));
		assertSame(plain, org.dbgl.gui.dialog.StoreImportDialog.preselected(java.util.List.of(plain, x), plain));
	}

	/** alpha 53: with several profiles at once, a title written a little differently is an exact match when it is the only one */
	@Test
	public void testSearchEngineTitleMatch() {
		java.util.function.Function<String[], java.util.List<org.dbgl.model.WebProfile>> entries = titles -> java.util.Arrays.stream(titles).map(t -> {
			org.dbgl.model.WebProfile w = new org.dbgl.model.WebProfile();
			w.setTitle(t);
			return w;
		}).toList();
		java.util.List<org.dbgl.model.WebProfile> l = entries.apply(new String[] {"Monkey Island 2: LeChuck's Revenge", "Monkey Island 2: LeChuck's Revenge - Special Edition"});
		assertEquals(0, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("monkey island 2 - lechuck's revenge", l));
		assertEquals(0, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("Monkey Island 2 LeChucks Revenge", l));
		assertEquals(1, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("Monkey Island 2: LeChuck's Revenge - Special Edition", l));
		assertEquals(0, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("Lost Vikings", entries.apply(new String[] {"The Lost Vikings"})));
		assertEquals(0, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("Spy vs Spy and more", entries.apply(new String[] {"Spy vs. Spy & More"})));
		assertEquals(0, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("Pokemon", entries.apply(new String[] {"Pokémon"})));
		// two the same that way: none taken
		assertEquals(-1, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("Doom 2", entries.apply(new String[] {"DOOM II", "Doom: 2", "Doom-2"})));
		assertEquals(-1, org.dbgl.util.searchengine.WebSearchEngine.getEntryFirstExactMatchIndex("Doom", entries.apply(new String[] {"Doom II"})));
		assertEquals("", org.dbgl.util.searchengine.WebSearchEngine.comparable("!!"));
	}

	/** alpha 53: the texts inside the program (Help > New features, Changelog) the same as those shipped next to it: the "new" ones missed alpha 51 and 52 */
	@Test
	public void testDocCopiesInSync() throws IOException {
		File root = new File(DATA_DIR).getAbsoluteFile();
		for (int i = 0; i < 6 && root != null; i++)
			root = root.getParentFile();
		org.junit.Assume.assumeTrue("not run in the repository", (root != null) && new File(root, "CHANGELOG-en.txt").isFile());
		String[][] pairs = {{"CHANGELOG-de.txt", "changelog_de.txt"}, {"CHANGELOG-en.txt", "changelog_en.txt"}, {"NEU-IN-DER-EXTENDED-EDITION.txt", "whatsnew_de.txt"},
				{"NEW-IN-EXTENDED-EDITION.txt", "whatsnew_en.txt"}};
		for (String[] pair: pairs)
			org.junit.Assert.assertArrayEquals(pair[0], Files.readAllBytes(new File(root, pair[0]).toPath()), Files.readAllBytes(new File(root, "src/resources/doc/" + pair[1]).toPath()));
	}

	/** alpha 53: the port for "Send to" and Steam only on this computer (it was open to the network; Windows asked about the firewall) */
	@Test
	public void testMessagingOnlyLocal() throws Exception {
		int port;
		try (java.net.ServerSocket probe = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
			port = probe.getLocalPort();
		}
		org.dbgl.connect.Messaging m = new org.dbgl.connect.Messaging(port, null, GenericTextService.getInstance());
		m.setDaemon(true);
		m.start();
		try {
			java.lang.reflect.Field f = org.dbgl.connect.Messaging.class.getDeclaredField("server_");
			f.setAccessible(true);
			java.net.ServerSocket server = null;
			for (int i = 0; (i < 100) && (server == null || !server.isBound()); i++) {
				Thread.sleep(20);
				server = (java.net.ServerSocket)f.get(m);
			}
			assertNotNull(server);
			assertTrue(server.getInetAddress().toString(), server.getInetAddress().isLoopbackAddress());
			try (java.net.Socket s = new java.net.Socket(java.net.InetAddress.getLoopbackAddress(), port)) {
				assertTrue(s.isConnected()); // as RunProfile and SendToProfile connect
			}
		} finally {
			m.close();
		}
	}

	/** alpha 52: a too long publisher (Doom from MobyGames, reported on Vogons) made saving fail: now cut after a whole name, marked */
	/**
	 * Alpha 53: the configurations of DBConf from the database next to DBGL (DBGL 0.100 beta 18 by Ronald Blankendaal), read
	 * read-only; the exact match leaves out longer namesakes.
	 */
	@Test
	public void testDBConfDatabase() throws Exception {
		File dist = new File(DATA_DIR, "../../../../../dist/shared/db");
		File tmp = Files.createTempDirectory("dbgl-dbconf-").toFile();
		try {
			for (String name: new String[] {org.dbgl.service.DBConfDatabaseService.DATA, org.dbgl.service.DBConfDatabaseService.SCRIPT,
					org.dbgl.service.DBConfDatabaseService.PROPERTIES})
				Files.copy(new File(dist, name).toPath(), new File(tmp, name).toPath());
			File script = new File(tmp, org.dbgl.service.DBConfDatabaseService.SCRIPT);
			long before = script.lastModified();
			List<org.dbgl.model.entity.SharedConf> all = org.dbgl.service.DBConfDatabaseService.load(new File(tmp, "dbconf"));
			assertTrue(all.size() >= 270);
			assertTrue(all.stream().allMatch(c -> (c.getGameTitle() != null) && (c.getIncrConf() != null) && (c.getDosboxVersion() != null)));
			// read-only: nothing written, no lock or log left behind
			assertEquals(before, script.lastModified());
			assertEquals(3, tmp.list().length);

			org.dbgl.model.entity.SharedConf doom = new org.dbgl.model.entity.SharedConf(null, "", "Doom", "", "1993", "[cpu]\ncycles=max", "", "x", "DOSBox", "0.74");
			org.dbgl.model.entity.SharedConf doom2 = new org.dbgl.model.entity.SharedConf(null, "", "Doom II: Hell on Earth", "", "1994", "[cpu]\ncycles=max", "", "x", "DOSBox", "0.74");
			org.dbgl.model.entity.SharedConf theDoom = new org.dbgl.model.entity.SharedConf(null, "", "The DOOM", "", "1993", "", "", "x", "DOSBox", "0.74");
			List<org.dbgl.model.entity.SharedConf> confs = List.of(doom2, doom, theDoom);
			assertEquals(List.of(doom, theDoom), org.dbgl.service.DBConfDatabaseService.exact(confs, "doom"));
			assertTrue(org.dbgl.service.DBConfDatabaseService.exact(confs, "").isEmpty());
			assertTrue(org.dbgl.service.DBConfDatabaseService.exact(confs, "Doom 3").isEmpty());
			for (org.dbgl.model.entity.SharedConf c: all)
				assertTrue(org.dbgl.service.DBConfDatabaseService.exact(all, c.getGameTitle()).contains(c));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(tmp);
		}
		assertNotNull(org.dbgl.service.DBConfDatabaseService.load(new File(System.getProperty("java.io.tmpdir"), "no-such-dbconf")));
		assertTrue(org.dbgl.service.DBConfDatabaseService.load(new File(System.getProperty("java.io.tmpdir"), "no-such-dbconf")).isEmpty());
	}

	/** Alpha 53: the note of "Check profiles" from DBConf: DOSBox 0.74 only, exactly the title, only settings of its own */
	@Test
	public void testDBConfAdvice() throws Exception {
		org.dbgl.model.entity.SharedConf demon = new org.dbgl.model.entity.SharedConf(null, "", "3-Demon", "", "1983", "[dosbox]\nmachine=cga\n\n[cpu]\ncycles=750\n[autoexec]\nmount c .", "", "x", "DOSBox", "0.74");
		org.dbgl.model.entity.SharedConf empty = new org.dbgl.model.entity.SharedConf(null, "", "Doom", "", "1993", "", "", "N/A", "DOSBox", "0.74");
		org.dbgl.model.entity.SharedConf other = new org.dbgl.model.entity.SharedConf(null, "", "3-Demon", "", "1983", "[cpu]\ncycles=1000", "", "x", "DOSBox", "0.74");
		assertEquals(2, org.dbgl.util.DBConfAdvice.settings(demon.getIncrConf()).size()); // without [autoexec]
		assertSame(demon, org.dbgl.util.DBConfAdvice.configurationFor(List.of(demon, empty), "3-demon"));
		assertNull(org.dbgl.util.DBConfAdvice.configurationFor(List.of(demon, empty), "Doom")); // no configuration at all
		// nothing of its own: the full configuration says what does (TEST12: Doom with memsize = 8 got no note); settings about
		// the own computer are left out
		org.dbgl.model.entity.SharedConf doom = new org.dbgl.model.entity.SharedConf(null, "", "DOOM", "", "1993", "",
				"[sdl]\nfullscreen=false\noutput=surface\n[dosbox]\nmachine=svga_s3\nmemsize=16\n[dos]\nkeyboardlayout=auto\n[autoexec]\nmount c .", "N/A", "DOSBox", "0.74");
		assertSame(doom, org.dbgl.util.DBConfAdvice.configurationFor(List.of(doom), "Doom"));
		Configuration mine = new Configuration();
		mine.setValue("sdl", "fullscreen", "true");
		mine.setValue("dosbox", "machine", "svga_s3");
		mine.setValue("dosbox", "memsize", "8");
		mine.setValue("dos", "keyboardlayout", "gr");
		assertEquals("[dosbox] memsize = 16", org.dbgl.util.DBConfAdvice.shown(org.dbgl.util.DBConfAdvice.differences(doom, mine), true));

		// loading: DOSBox 0.74 also takes the settings about the game from the full configuration, the others the own ones only
		org.dbgl.model.aggregate.DosboxVersion v74 = DosboxVersionFactory.create("t", SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-3", false, false, false, null, "x", "", "", "x/dosbox.conf");
		org.dbgl.model.aggregate.DosboxVersion st = DosboxVersionFactory.create("t", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", false, false, false, null, "x", "", "", "x/dosbox.conf");
		assertEquals("[dosbox]\nmachine=svga_s3\nmemsize=16\n", org.dbgl.util.DBConfAdvice.toLoad(doom, v74));
		assertEquals("", org.dbgl.util.DBConfAdvice.toLoad(doom, st));
		org.dbgl.model.entity.SharedConf mixed = new org.dbgl.model.entity.SharedConf(null, "", "X", "", "1990", "[cpu]\ncputype=pentium_slow\ncycles=3000\n\n[autoexec]\nmount c .",
				"[dosbox]\nmemsize=16\n[cpu]\ncputype=auto\ncycles=auto\ncore=auto\n[sdl]\nfullscreen=true", "x", "DOSBox", "0.74");
		assertEquals("[cpu]\ncputype=pentium_slow\ncycles=3000\ncore=auto\n\n[dosbox]\nmemsize=16\n\n[autoexec]\nmount c .\n", org.dbgl.util.DBConfAdvice.toLoad(mixed, v74));
		assertEquals("[cpu]\ncputype=pentium\ncycles=3000\n\n[autoexec]\nmount c .\n", org.dbgl.util.DBConfAdvice.toLoad(mixed, st));
		Configuration loaded = new Configuration();
		loaded.loadDataWithAutoexec(GenericTextService.getInstance(), org.dbgl.util.DBConfAdvice.toLoad(mixed, v74), new File("x.conf"), null);
		assertEquals("16", loaded.getValue("dosbox", "memsize"));
		assertEquals("3000", loaded.getValue("cpu", "cycles"));
		assertEquals("auto", loaded.getValue("cpu", "core"));
		assertFalse(loaded.hasValue("sdl", "fullscreen"));
		assertNull(org.dbgl.util.DBConfAdvice.configurationFor(List.of(demon, empty), "3-Demon 2"));
		assertNull(org.dbgl.util.DBConfAdvice.configurationFor(List.of(demon, other), "3-Demon")); // two that do not agree

		Configuration applies = new Configuration();
		applies.setValue("dosbox", "machine", "svga_s3");
		applies.setValue("cpu", "cycles", "750");
		List<org.dbgl.util.DBConfAdvice.Difference> d = org.dbgl.util.DBConfAdvice.differences(demon, applies);
		assertEquals(1, d.size());
		assertEquals("[dosbox] machine = cga", org.dbgl.util.DBConfAdvice.shown(d, true));
		assertEquals("[dosbox] machine = svga_s3", org.dbgl.util.DBConfAdvice.shown(d, false));

		String x = SettingsService.DOSBOX_X_DOSBOX_FAM.title_, staging = SettingsService.STAGING_DOSBOX_FAM.title_;
		assertTrue(org.dbgl.util.DBConfAdvice.forVersion(DosboxVersionFactory.create("t", SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-3", false, false, false, null, "x", "", "", "x/dosbox.conf")));
		assertFalse(org.dbgl.util.DBConfAdvice.forVersion(DosboxVersionFactory.create("t", staging, "0.83.1", false, false, false, null, "x", "", "", "x/dosbox.conf")));
		assertFalse(org.dbgl.util.DBConfAdvice.forVersion(DosboxVersionFactory.create("t", x, "2026.10.01", false, false, false, null, "x", "", "", "x/dosbox.conf")));
		assertFalse(org.dbgl.util.DBConfAdvice.forVersion(DosboxVersionFactory.create("t", "Something else", "1.0", false, false, false, null, "x", "", "", "x/dosbox.conf")));
		assertFalse(org.dbgl.util.DBConfAdvice.forVersion(null));
		// alpha 61: suggested only for the official DOSBox from 0.74 on
		for (String[] v: new String[][] {{SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74", "y"}, {SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-3", "y"}, {SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.73", "n"},
				{staging, "0.83.1", "n"}, {x, "2026.10.01", "n"}, {SettingsService.ECE_DOSBOX_FAM.title_, "r4482", "n"}, {SettingsService.SVN_DOSBOX_FAM.title_, "r4494", "n"}})
			assertEquals(v[0] + " " + v[1], v[2].equals("y"), org.dbgl.util.DBConfAdvice.suggestedFor(DosboxVersionFactory.create("t", v[0], v[1], false, false, false, null, "x", "", "", "x/dosbox.conf")));
		assertFalse(org.dbgl.util.DBConfAdvice.suggestedFor(null));
	}

	/** Alpha 53: a setup program for Windows (Ultima VII Part Two: SETUP.EXE of a screen saver) is not guessed */
	@Test
	public void testNoWindowsSetupGuessed() throws Exception {
		File dir = Files.createTempDirectory("dbgl-winsetup-").toFile();
		try {
			byte[] ne = new byte[0x100];
			ne[0] = 'M';
			ne[1] = 'Z';
			ne[0x3c] = (byte)0x80;
			ne[0x80] = 'N';
			ne[0x81] = 'E';
			ne[0x80 + 0x36] = 2; // Windows
			File setup = new File(dir, "SETUP.EXE"), install = new File(dir, "INSTALL.EXE"), game = new File(dir, "SERPENT.EXE");
			Files.write(setup.toPath(), ne);
			Files.write(install.toPath(), "MZ dos program".getBytes(StandardCharsets.ISO_8859_1));
			Files.write(game.toPath(), "MZ dos program".getBytes(StandardCharsets.ISO_8859_1));
			assertEquals("ne", org.dbgl.util.ProfileChecks.programKind(setup));
			List<File> files = List.of(game, setup, install);
			assertEquals(2, org.dbgl.util.DosGameUtils.findSetupIndex(files)); // INSTALL.EXE, not the SETUP.EXE for Windows
			assertEquals(-1, org.dbgl.util.DosGameUtils.findSetupIndex(List.of(game, setup)));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** a group file of the Program Manager of Windows 3.1 with these items (name, command line), without icons */
	private static byte[] group(String name, String[][] items) {
		java.io.ByteArrayOutputStream strings = new java.io.ByteArrayOutputStream();
		int base = 34 + 2 * items.length + 24 * items.length;
		java.util.function.Function<String, Integer> add = s -> {
			int at = base + strings.size();
			strings.writeBytes(s.getBytes(StandardCharsets.ISO_8859_1));
			strings.write(0);
			return at;
		};
		int pName = add.apply(name);
		byte[] d = new byte[base];
		java.util.function.BiConsumer<Integer, Integer> word = (o, v) -> {
			d[o] = (byte)(v & 0xff);
			d[o + 1] = (byte)(v >> 8);
		};
		d[0] = 'P';
		d[1] = 'M';
		d[2] = 'C';
		d[3] = 'C';
		word.accept(22, pName);
		word.accept(32, items.length);
		for (int i = 0; i < items.length; i++) {
			int off = 34 + 2 * items.length + 24 * i;
			word.accept(34 + 2 * i, off);
			word.accept(off + 18, add.apply(items[i][0]));
			word.accept(off + 20, add.apply(items[i][1]));
			word.accept(off + 22, add.apply(""));
		}
		java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
		all.writeBytes(d);
		all.writeBytes(strings.toByteArray());
		byte[] r = all.toByteArray();
		r[6] = (byte)(r.length & 0xff); // the size of the group: the tags (none) follow
		r[7] = (byte)(r.length >> 8);
		return r;
	}

	/** Alpha 53: a profile that starts Windows 3.x: what it starts, its sound and display drivers against DOSBox */
	@Test
	public void testStagingPrimaryConf() {
		// alpha 53: what of the configuration of DOSBox Staging in the user folder counts: what the files of DBGL do not set, its autoexec
		org.dbgl.util.StagingPrimaryConf.Counts c = org.dbgl.util.StagingPrimaryConf.counts(
			"[sdl]\nfullscreen = true\noutput = opengl\n[cpu]\ncycles = max\n[autoexec]\n# a comment\nmount c d:\\games\n", List.of("[sdl]\nfullscreen=false\n"));
		assertEquals(List.of("[sdl] output = opengl", "[cpu] cycles = max"), c.settings());
		assertEquals(List.of("mount c d:\\games"), c.autoexec());
		assertTrue(c.any());
		assertFalse(org.dbgl.util.StagingPrimaryConf.counts("[sdl]\nfullscreen = true\n[autoexec]\n", List.of("[sdl]\nfullscreen=false\n")).any());
	}

	@Test
	public void testStatisticsExtra() {
		// alpha 53: days in a row, the length of sessions, the age of profiles, short sessions only
		java.time.LocalDate d = java.time.LocalDate.of(2026, 11, 20);
		java.util.Set<java.time.LocalDate> days = new java.util.HashSet<>(List.of(d, d.minusDays(1), d.minusDays(2), d.minusDays(5), d.minusDays(6), d.plusDays(4)));
		org.dbgl.util.StatisticsExtra.Streak s = org.dbgl.util.StatisticsExtra.longestStreak(days);
		assertEquals(3, s.days());
		assertEquals(d.minusDays(2), s.from());
		assertEquals(d, s.to());
		assertNull(org.dbgl.util.StatisticsExtra.longestStreak(List.of()));
		assertEquals(3, org.dbgl.util.StatisticsExtra.currentStreak(days, d));
		assertEquals(3, org.dbgl.util.StatisticsExtra.currentStreak(days, d.plusDays(1))); // not played today yet: up to yesterday
		assertEquals(0, org.dbgl.util.StatisticsExtra.currentStreak(days, d.plusDays(2)));
		assertEquals(0, org.dbgl.util.StatisticsExtra.lengthBucket(60));
		assertEquals(2, org.dbgl.util.StatisticsExtra.lengthBucket(45 * 60));
		assertEquals(5, org.dbgl.util.StatisticsExtra.lengthBucket(5 * 3600));
		assertEquals(0, org.dbgl.util.StatisticsExtra.ageBucket(d.minusDays(10), d));
		assertEquals(3, org.dbgl.util.StatisticsExtra.ageBucket(d.minusMonths(13), d));
		assertEquals(4, org.dbgl.util.StatisticsExtra.ageBucket(d.minusYears(3), d));
		assertNull(org.dbgl.util.ProfileFindings.shortSessions(List.of(60, 70)));
		assertNull(org.dbgl.util.ProfileFindings.shortSessions(List.of(60, 70, 900))); // the newest was long
		org.junit.Assert.assertArrayEquals(new Object[] {3, 3}, org.dbgl.util.ProfileFindings.shortSessions(List.of(900, 1200, 60, 70, 40))); // the newest three short
		org.junit.Assert.assertArrayEquals(new Object[] {3, 3}, org.dbgl.util.ProfileFindings.shortSessions(List.of(60, 70, 40)));
	}

	@Test
	public void testCheckExportAnonymous() throws Exception {
		// alpha 53: the folders and names of the user replaced, paths with \\ and / and in any case
		java.util.Map<String, String> r = new java.util.LinkedHashMap<>();
		r.put("D:\\Games\\DOS\\dosroot", "<DOSROOT>");
		r.put("D:\\Games\\DOS", "<DBGL>");
		r.put("C:\\Users\\Erika", "<HOME>");
		r.put("Erika", "<USER>");
		r.put("ab", "<SHORT>"); // too short to be replaced safely
		java.lang.reflect.Method m = org.dbgl.util.CheckExport.class.getDeclaredMethod("anonymous", String.class, java.util.Map.class);
		m.setAccessible(true);
		String out = (String)m.invoke(null, "mount C \"d:/games/dos/dosroot/KEEN\"\nconf D:\\Games\\DOS\\profiles\\1.conf\nC:\\Users\\Erika\\x erika@example.org Erikas Erika\nabc", r);
		assertEquals("set PATH=<HOME>\\games;<HOME>\\x\n\"<HOME>\"", m.invoke(null, "set PATH=C:\\Users\\Max Muster\\games;/home/max\\x\n\"C:\\Documents and Settings\\Max\"", r));
		assertEquals("mount C \"<DOSROOT>/KEEN\"\nconf <DBGL>\\profiles\\1.conf\n<HOME>\\x <EMAIL> Erikas <USER>\nabc", out);
	}

	@Test
	public void testImportFolderRulesTest26() throws Exception {
		File dir = Files.createTempDirectory("dbgl-import26-").toFile();
		// SMARTDRV.EXE and the like are no start programs
		File g = new File(dir, "Game");
		g.mkdirs();
		Files.write(new File(g, "SMARTDRV.EXE").toPath(), program(false));
		Files.write(new File(g, "GAME.EXE").toPath(), program(false));
		// Windows in the game folder: WIN.COM starts it, Windows starts the game (run= of WIN.INI)
		File w = new File(dir, "WinGame");
		File windows = new File(w, "WINDOWS");
		windows.mkdirs();
		Files.write(new File(windows, "WIN.COM").toPath(), new byte[200]);
		Files.writeString(new File(windows, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n");
		Files.writeString(new File(windows, "WIN.INI").toPath(), "[windows]\r\nrun=C:\\GAME\\PLAY.EXE\r\n");
		Files.write(new File(windows, "SMARTDRV.EXE").toPath(), program(false));
		List<org.dbgl.util.UnlinkedGames.Game> found = org.dbgl.util.UnlinkedGames.find(dir, List.of(), null, null).games();
		assertEquals(2, found.size());
		assertEquals("GAME.EXE", found.get(0).main().getName());
		assertEquals("WIN.COM", found.get(1).main().getName());
		assertEquals("", found.get(1).params()); // Windows starts the game itself
		Files.writeString(new File(windows, "WIN.INI").toPath(), "[windows]\r\n");
		assertEquals("WIN.COM", org.dbgl.util.UnlinkedGames.find(dir, List.of(), null, null).games().get(1).main().getName());
		// the same start program in a folder and one below it: one game, the upper one, with a note
		File sub = new File(g, "COPY");
		sub.mkdirs();
		Files.copy(new File(g, "GAME.EXE").toPath(), new File(sub, "game.exe").toPath());
		org.dbgl.model.WebProfile web = new org.dbgl.model.WebProfile();
		web.setTitle("Game");
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry upper = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(g,
				java.util.Optional.of(new File(g, "GAME.EXE")), java.util.Optional.empty(), List.of(), web, 35, "x");
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry lower = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(sub,
				java.util.Optional.of(new File(sub, "game.exe")), java.util.Optional.empty(), List.of(), web, 35, "y");
		List<org.dbgl.model.repository.GameFilesRepository.GameDirEntry> once = org.dbgl.gui.dialog.wizard.ImportDirDialog.nestedOnce(List.of(lower, upper));
		assertEquals(1, once.size());
		assertEquals(g, once.get(0).dir_);
		assertEquals("x", once.get(0).explanation_); // TEST29: the notes in a list of their own (a column of the import)
		assertTrue(once.get(0).notes_.get(0).contains("COPY"));
		// TEST27: a game recognized in the chosen folder itself gets a note
		List<org.dbgl.model.repository.GameFilesRepository.GameDirEntry> marked = org.dbgl.gui.dialog.wizard.ImportDirDialog.markRoot(List.of(upper,
			new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(dir, java.util.Optional.empty(), java.util.Optional.empty(), List.of(), web, 35, "r")), dir);
		assertEquals("x", marked.get(0).explanation_);
		assertTrue(marked.get(1).untick_ && !marked.get(1).notes_.isEmpty());
		// TEST28: the same title in several folders: one ticked (higher score, then the shorter path), the others told and not ticked
		File copy = new File(dir, "Game - Kopie");
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry other = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(copy,
				java.util.Optional.of(new File(copy, "GAME.EXE")), java.util.Optional.empty(), List.of(), web, 35, "z");
		List<org.dbgl.model.repository.GameFilesRepository.GameDirEntry> titled = org.dbgl.gui.dialog.wizard.ImportDirDialog.sameTitles(List.of(other, upper), dir);
		assertTrue(titled.get(0).untick_);
		assertFalse(titled.get(1).untick_);
		assertTrue(String.join(" ", titled.get(1).notes_).contains("Game - Kopie"));
		// TEST30: a folder with this game alone before one that has another game too; then a folder named like the title
		File coll = new File(dir, "COLL");
		org.dbgl.model.WebProfile otherWeb = new org.dbgl.model.WebProfile();
		otherWeb.setTitle("Collection");
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry inColl = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(coll,
				java.util.Optional.of(new File(coll, "GAME.EXE")), java.util.Optional.empty(), List.of(), web, 35, "c");
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry collItself = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(coll,
				java.util.Optional.of(new File(coll, "COLL.EXE")), java.util.Optional.empty(), List.of(), otherWeb, 35, "d");
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry alone = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(new File(dir, "GAMEFOLDER"),
				java.util.Optional.of(new File(dir, "GAMEFOLDER/GAME.EXE")), java.util.Optional.empty(), List.of(), web, 35, "a");
		org.dbgl.gui.dialog.wizard.ImportDirDialog.sameTitles(List.of(inColl, collItself, alone), dir);
		assertTrue(inColl.untick_);
		assertFalse(alone.untick_);
		assertFalse(collItself.untick_);
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry arger = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(new File(dir, "ARGER"),
				java.util.Optional.of(new File(dir, "ARGER/X.EXE")), java.util.Optional.empty(), List.of(), web, 35, "");
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry named = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(new File(dir, "GAMES"),
				java.util.Optional.of(new File(dir, "GAMES/X.EXE")), java.util.Optional.empty(), List.of(), web, 35, "");
		org.dbgl.gui.dialog.wizard.ImportDirDialog.sameTitles(List.of(arger, named), dir);
		assertTrue(arger.untick_);
		assertFalse(named.untick_);
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	@Test
	public void testProfileCompletion() {
		// alpha 53 (TEST24): the traffic light of "Complete profiles", and what is taken into a profile
		java.util.function.BiFunction<String, Integer, org.dbgl.model.WebProfile> w = (title, id) -> {
			org.dbgl.model.WebProfile p = new org.dbgl.model.WebProfile();
			p.setTitle(title);
			p.setGameId(id);
			return p;
		};
		java.util.function.Function<String, List<org.dbgl.model.WebProfile>> db = t -> t.toLowerCase().contains("monkey")
				? List.of(w.apply("The Secret of Monkey Island", 1), w.apply("Monkey Island 2: LeChuck's Revenge", 2)): List.of();
		assertEquals(org.dbgl.util.ProfileCompletion.State.DONE, org.dbgl.util.ProfileCompletion.assess("MI2", true, db, null).state());
		org.dbgl.util.ProfileCompletion.Assessment found = org.dbgl.util.ProfileCompletion.assess("Secret of Monkey Island", false, db, null);
		assertEquals(org.dbgl.util.ProfileCompletion.State.FOUND, found.state()); // "The" left out: still exactly that title
		org.dbgl.util.ProfileCompletion.Assessment likely = org.dbgl.util.ProfileCompletion.assess("Monkey Island 2", false, db, null);
		assertEquals(org.dbgl.util.ProfileCompletion.State.LIKELY, likely.state());
		assertEquals("Monkey Island 2: LeChuck's Revenge", likely.proposal().getTitle());
		assertEquals(org.dbgl.util.ProfileCompletion.State.NONE, org.dbgl.util.ProfileCompletion.assess("MI2", false, db, null).state());
		assertEquals(org.dbgl.util.ProfileCompletion.State.NONE, org.dbgl.util.ProfileCompletion.assess("Monkey", false, null, null).state());
		// taken: the title, the details only where the profile has none
		org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create((org.dbgl.model.aggregate.DosboxVersion)null, (org.dbgl.model.aggregate.Template)null);
		p.setTitle("MI2");
		p.setYear("1992");
		org.dbgl.model.WebProfile game = w.apply("Monkey Island 2: LeChuck's Revenge", 2);
		game.setYear("1991");
		game.setDeveloperName("LucasArts");
		org.dbgl.util.ProfileCompletion.apply(p, game);
		assertEquals("Monkey Island 2: LeChuck's Revenge", p.getTitle());
		assertEquals("1992", p.getYear());
		assertEquals("LucasArts", p.getDeveloper());
	}

	@Test
	public void testTextTitles() throws Exception {
		// alpha 53 (TEST24): title candidates from the text files of a game folder
		assertTrue(org.dbgl.util.TextTitles.fromText("\r\n   ********************\r\n   WING COMMANDER II\r\n   ********************\r\nPlease read this file.", false)
				.contains("WING COMMANDER II"));
		assertTrue(org.dbgl.util.TextTitles.fromText("Welcome to Ultima Underworld!\r\nThis file tells you how to start.", false).contains("Ultima Underworld"));
		assertTrue(org.dbgl.util.TextTitles.fromText("x\r\ny\r\nz\r\nDOOM v1.9 - the shareware version", false).contains("DOOM"));
		assertTrue(org.dbgl.util.TextTitles.fromText("x\r\ny\r\nz\r\nMaster of Orion (c) 1993 MicroProse", false).contains("Master of Orion"));
		assertEquals("Commander Keen 4", org.dbgl.util.TextTitles.fromText("Commander Keen 4 v1.4\r\nThe galaxy awaits", true).get(0));
		assertTrue(org.dbgl.util.TextTitles.fromText("Please insert the disk into your drive and type INSTALL", false).isEmpty());
		File dir = Files.createTempDirectory("dbgl-texttitles-").toFile();
		File game = new File(dir, "WC2");
		game.mkdirs();
		Files.writeString(game.toPath().resolve("README.TXT"), "\r\n      WING COMMANDER II\r\n\r\nPlease read this file first.\r\n");
		Files.writeString(game.toPath().resolve("LICENSE.TXT"), "Welcome to Something Else\r\n");
		Files.write(game.toPath().resolve("WC2.EXE"), program(false));
		// a CD image with its volume label
		byte[] iso = new byte[50 * 2048];
		System.arraycopy(new byte[] {1, 'C', 'D', '0', '0', '1'}, 0, iso, 16 * 2048, 6);
		byte[] label = String.format("%-32s", "MONKEY_ISLAND_2").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
		System.arraycopy(label, 0, iso, 16 * 2048 + 40, 32);
		Files.write(game.toPath().resolve("CD.ISO"), iso);
		List<String[]> c = org.dbgl.util.TextTitles.candidates(game);
		assertEquals("WING COMMANDER II", c.get(0)[0]);
		assertEquals("README.TXT", c.get(0)[1]);
		assertTrue(c.stream().noneMatch(x -> x[1].equals("LICENSE.TXT"))); // a file not about the game
		assertTrue(c.stream().anyMatch(x -> x[0].equals("MONKEY ISLAND 2") && x[1].equals("CD.ISO")));
		// only a title the database has, of one game: "Wing Commander II" for "Wing Commander II: Vengeance of the Kilrathi"
		java.util.function.BiFunction<String, Integer, org.dbgl.model.WebProfile> w = (title, id) -> {
			org.dbgl.model.WebProfile p = new org.dbgl.model.WebProfile();
			p.setTitle(title);
			p.setGameId(id);
			return p;
		};
		org.dbgl.util.TextTitles.Found f = org.dbgl.util.TextTitles.match(game, t -> t.toUpperCase().contains("WING") ? List.of(w.apply("Wing Commander II: Vengeance of the Kilrathi", 7),
			w.apply("Wing Commander II: Special Operations 1", 8)): List.of());
		assertNull(f); // two games of that name before the colon
		f = org.dbgl.util.TextTitles.match(game, t -> t.toUpperCase().contains("WING") ? List.of(w.apply("Wing Commander II: Vengeance of the Kilrathi", 7)): List.of());
		assertEquals("Wing Commander II: Vengeance of the Kilrathi", f.game().getTitle());
		assertEquals("README.TXT", f.source());
		// the import from a folder: the folders not recognized, with the start program guessed and the title from the text or the folder
		File other = new File(dir, "my_game");
		other.mkdirs();
		Files.write(other.toPath().resolve("PLAY.EXE"), program(false));
		List<org.dbgl.model.repository.GameFilesRepository.GameDirEntry> extra = org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(dir, List.of(), List.of(), List.of(),
			t -> t.toUpperCase().contains("WING") ? List.of(w.apply("Wing Commander II: Vengeance of the Kilrathi", 7)): List.of());
		assertEquals(2, extra.size());
		assertEquals("My Game", extra.get(0).webProfile_.getTitle()); // in the order of the folders
		assertEquals(0, extra.get(0).score_);
		assertEquals(new File(other, "PLAY.EXE").getCanonicalFile(), extra.get(0).getMain().getCanonicalFile()); // Windows: RUNNER~1 or runneradmin
		assertEquals(10, extra.get(1).score_);
		assertEquals("Wing Commander II: Vengeance of the Kilrathi", extra.get(1).webProfile_.getTitle());
		// a folder already recognized (or in one) is not taken twice
		org.dbgl.model.repository.GameFilesRepository.GameDirEntry known = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(game, java.util.Optional.empty(),
				java.util.Optional.empty(), List.of(), w.apply("WC2", 1), 50, "");
		assertEquals(1, org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(dir, List.of(known), List.of(), List.of(), null).size());
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	@Test
	public void testPresetPictureVersion() {
		// alpha 53: the heading of the picture presets names the newest DOSBox Staging set up that has them, else 0.83
		java.util.function.BiFunction<String, String, org.dbgl.model.aggregate.DosboxVersion> v = (family, version) -> DosboxVersionFactory.create("t " + version, family, version, false,
			false, false, null, "x", "", "", "x/dosbox.conf");
		String staging = SettingsService.STAGING_DOSBOX_FAM.title_;
		assertEquals("0.83", org.dbgl.util.Presets.newestStaging(List.of()));
		assertEquals("0.83", org.dbgl.util.Presets.newestStaging(List.of(v.apply(staging, "0.82.2"))));
		assertEquals("0.83.1", org.dbgl.util.Presets.newestStaging(List.of(v.apply(staging, "0.83.0"), v.apply(staging, "0.83.1"), v.apply(staging, "0.82.2"),
			v.apply(SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.10.01"))));
	}

	@Test
	public void testRunIssues() {
		// alpha 53: lines as DOSBox-X 2026.10.01 writes them
		List<org.dbgl.util.RunIssues.Issue> found = org.dbgl.util.RunIssues.scan(List.of("LOG: SETUP: mkdir_recursive failed: Permission denied",
			"LOG: \"\" is not a valid value for variable: enable supermegazeux tweakmode.", "It might now be reset to the default value: ",
			"LOG: \"\" is not a valid value for variable: enable supermegazeux tweakmode.", "LOG: WinPcap has to be installed for the NE2000 to work.",
			"LOG: ETHERNET: NE2000 Ethernet emulation backend selected: ethnet"));
		assertEquals(3, found.size());
		assertEquals("runmkdir", found.get(0).key());
		assertEquals(List.of("", "enable supermegazeux tweakmode"), found.get(1).args());
		assertEquals("runpcap", found.get(2).key());
		// with -savedir and that folder there: the mkdir message is DOSBox-X itself, not told
		String saveDir = System.getProperty("java.io.tmpdir");
		assertEquals(2, org.dbgl.util.RunIssues.withoutSaveDirNoise(found, List.of("dosbox-x.exe", "-conf", "x.conf", "-savedir", saveDir)).size());
		assertEquals(3, org.dbgl.util.RunIssues.withoutSaveDirNoise(found, List.of("dosbox-x.exe", "-conf", "x.conf")).size());
		assertTrue(org.dbgl.util.RunIssues.scan(List.of("LOG: MT32: Found ROM pair in ./: CM32L_CONTROL.ROM and CM32L_PCM.ROM")).isEmpty());
		// where the value is: an empty one in the configuration of the DOSBox version (TEST22, dosbox-x.conf), not elsewhere
		try {
			java.io.File conf = java.io.File.createTempFile("dbgl-badvalue", ".conf");
			conf.deleteOnExit();
			java.nio.file.Files.writeString(conf.toPath(), "[video]\r\nenable supermegazeux tweakmode = \r\nvmemsize = 4\r\n");
			assertTrue(org.dbgl.util.ProfileChecks.hasLine(conf, "enable supermegazeux tweakmode", ""));
			assertFalse(org.dbgl.util.ProfileChecks.hasLine(conf, "enable supermegazeux tweakmode", "true"));
			assertFalse(org.dbgl.util.ProfileChecks.hasLine(conf, "vmemsize", ""));
			assertFalse(org.dbgl.util.ProfileChecks.hasLine(null, "vmemsize", "4"));
		} catch (java.io.IOException e) {
			fail(e.toString());
		}
		// the notes that can be switched off in the settings (DOSBox), off at first
		org.dbgl.service.SettingsService settings = org.dbgl.service.SettingsService.getInstance();
		boolean before = settings.getBooleanValue("dosbox", "hideshortsessions");
		settings.setBooleanValue("dosbox", "hideshortsessions", true);
		assertTrue(org.dbgl.util.ProfileFindings.hidden("shortsessions"));
		settings.setBooleanValue("dosbox", "hideshortsessions", false);
		assertFalse(org.dbgl.util.ProfileFindings.hidden("shortsessions"));
		settings.setBooleanValue("dosbox", "hideshortsessions", before);
		assertFalse(org.dbgl.util.ProfileFindings.hidden("runbadvalue"));
		// the ROMs of the MT-32 not found: DOSBox Staging 0.83.1 names the folders it looked in, DOSBox-X does not
		List<org.dbgl.util.RunIssues.Issue> staging = org.dbgl.util.RunIssues.scan(List.of("2026-11-24 20:40:20.491 | MPU-401: Running in intelligent mode on ports 330h and 331h",
			"2026-11-24 20:40:20.491 | MT32: Failed to find ROMs for model auto in:", "2026-11-24 20:40:20.491 | MT32:  |- D:\\Games\\DOSBox-Staging\\mt32-roms",
			"2026-11-24 20:40:20.491 | MT32:  `- C:\\mt32-rom-data\\", "2026-11-24 20:40:20.491 | MIDI: Error opening MIDI device 'mt32'; using 'port'"));
		assertEquals(1, staging.size());
		assertEquals("runmt32", staging.get(0).key());
		assertEquals("D:\\Games\\DOSBox-Staging\\mt32-roms, C:\\mt32-rom-data\\", staging.get(0).args().get(0));
		List<org.dbgl.util.RunIssues.Issue> x = org.dbgl.util.RunIssues.scan(List.of("LOG: MT32: failed to locate ROMs.", "LOG: MT32 emulation requires the PCM and CONTROL ROM files."));
		assertEquals(List.of(new org.dbgl.util.RunIssues.Issue("runmt32", List.of(""))), x);
	}

	@Test
	public void testTitledEntityTidy() {
		// alpha 53: MobyGames gives names with no-break spaces; they are kept with normal ones and found as the same entry
		assertEquals("Accolade, Inc.", org.dbgl.model.repository.TitledEntityRepository.tidy("Accolade,\u00a0Inc."));
		assertEquals("Core Design Ltd.", org.dbgl.model.repository.TitledEntityRepository.tidy("  Core\u00a0\u00a0Design  Ltd. "));
		assertTrue(org.dbgl.model.repository.TitledEntityRepository.same("Role-playing (RPG)", "Role-Playing (RPG)"));
		assertTrue(org.dbgl.model.repository.TitledEntityRepository.same("ORIGIN\u00a0Systems,\u00a0Inc.", "ORIGIN Systems, Inc."));
		assertFalse(org.dbgl.model.repository.TitledEntityRepository.same("Sierra On-Line", "Sierra On-Line, Inc."));
		assertNull(org.dbgl.model.repository.TitledEntityRepository.tidy(null));
		// similar, not the same: offered by hand after the cleanup
		java.util.function.BinaryOperator<String> k = org.dbgl.model.repository.TitledEntityRepository::similarKey;
		assertEquals(k.apply("DEVELOPERS", "Sierra On-Line, Inc."), k.apply("DEVELOPERS", "Sierra Online"));
		assertEquals(k.apply("PUBLISHERS", "Logic Factory, Inc., The"), k.apply("PUBLISHERS", "The Logic Factory"));
		assertEquals(k.apply("PUBLISHERS", "Max Design GmbH & Co."), k.apply("PUBLISHERS", "Max Design"));
		assertFalse(k.apply("DEVELOPERS", "Impressions").equals(k.apply("DEVELOPERS", "Impressions Games")));
		assertEquals(k.apply("GENRES", "Simulation, Strategy/Tactics"), k.apply("GENRES", "Strategy, Simulation"));
		assertEquals(k.apply("GENRES", "Role-Playing (RPG), Add-on"), k.apply("GENRES", "Role-playing (RPG), DLC / Add-on"));
		assertFalse(k.apply("GENRES", "Action").equals(k.apply("GENRES", "Action, Adventure")));
	}

	@Test
	public void testWin9x() throws Exception {
		// alpha 53: Windows 95 in a hard disk image (MBR, FAT16 at sector 63, long names), see data/make_win95_hdd.py
		File img = unzipToTemp("win95-hdd.img.gz");
		org.dbgl.util.Win9x.Report r = org.dbgl.util.Win9x.read(img);
		assertNotNull(r);
		java.util.Map<String, org.dbgl.util.Win9x.Shortcut> byName = new java.util.HashMap<>();
		for (org.dbgl.util.Win9x.Shortcut s: r.shortcuts())
			byName.put(s.name(), s);
		assertEquals(6, r.shortcuts().size());
		assertEquals("C:\\MAKER\\SP2\\SP2.EXE", byName.get("Star Planet 2").target());
		assertEquals("Startmenü\\Programme", byName.get("Star Planet 2").folder());
		assertEquals("D:\\SETUP.EXE", byName.get("CD Game").target());
		assertTrue(byName.get("Tool").startup());
		assertFalse(byName.get("Star Planet 2").startup());
		assertEquals(List.of("C:\\TOOLS\\CLOCK.EXE"), r.run());
		// alpha 55: what it starts by itself, for the profile editor: the startup folder, then WIN.INI
		List<org.dbgl.util.Win3x.From> starts = org.dbgl.util.Win9x.startedFrom(r);
		assertEquals(2, starts.size());
		assertEquals(new org.dbgl.util.Win3x.From(byName.get("Tool").target(), "startup", "Tool"), starts.get(0));
		assertEquals(new org.dbgl.util.Win3x.From("C:\\TOOLS\\CLOCK.EXE", "winini", null), starts.get(1));
		List<org.dbgl.util.ProfileChecks.Problem> found = new java.util.ArrayList<>();
		org.dbgl.util.Win9x.check(r, found);
		java.util.Map<String, String> byKey = new java.util.HashMap<>();
		for (org.dbgl.util.ProfileChecks.Problem p: found)
			byKey.put(p.key(), String.valueOf(p.args()[0]));
		// the programs of Windows itself (Editor, Zubehör) and documents (Readme) are left out; D: (the CD) counts as there
		assertEquals(java.util.Set.of("win9xstartup", "win9xprograms", "win9xgone"), byKey.keySet());
		assertTrue(byKey.get("win9xprograms"), byKey.get("win9xprograms").contains("Star Planet 2 (C:\\MAKER\\SP2\\SP2.EXE)"));
		assertTrue(byKey.get("win9xprograms").contains("CD Game"));
		assertFalse(byKey.get("win9xprograms").contains("Editor"));
		assertFalse(byKey.get("win9xprograms").contains("Readme"));
		assertTrue(byKey.get("win9xgone").contains("Gone Game (C:\\GAMES\\GONE.EXE)"));
		assertTrue(byKey.get("win9xstartup").contains("Tool"));
		assertTrue(byKey.get("win9xstartup").contains("CLOCK.EXE"));
		img.delete();

		// no Windows 9x (a DOS hard disk image, no VMM32.VXD), no FAT, no shortcut
		File hdi = unzipToTemp("pc98-512.hdi.gz");
		assertNull(org.dbgl.util.Win9x.read(hdi));
		hdi.delete();
		assertNull(org.dbgl.util.Win9x.linkTarget(new byte[10]));
		assertNull(org.dbgl.util.Win9x.linkTarget("MZ not a shortcut, long enough to be read as one, but no header of 0x4C at its start......".getBytes()));
	}

	/** alpha 56: what a CHD file holds, from its header and metadata tags (DOSBox-X mounts only a CD with CHT2) */
	@Test
	public void testChdKinds() throws Exception {
		File dir = Files.createTempDirectory("dbgl-chd-").toFile();
		try {
			assertEquals(org.dbgl.util.ChdImage.Kind.CD, org.dbgl.util.ChdImage.kindOf(chd(dir, "cd.chd", 5, "CHT2", "CHT2")));
			assertEquals(org.dbgl.util.ChdImage.Kind.CD, org.dbgl.util.ChdImage.kindOf(chd(dir, "cd4.chd", 4, "CHT2")));
			assertEquals(org.dbgl.util.ChdImage.Kind.OLD_CD, org.dbgl.util.ChdImage.kindOf(chd(dir, "old.chd", 4, "CHTR")));
			assertEquals(org.dbgl.util.ChdImage.Kind.HARDDISK, org.dbgl.util.ChdImage.kindOf(chd(dir, "hd.chd", 5, "GDDD", "IDNT")));
			assertEquals(org.dbgl.util.ChdImage.Kind.HARDDISK, org.dbgl.util.ChdImage.kindOf(chd(dir, "hd2.chd", 2)));
			assertEquals(org.dbgl.util.ChdImage.Kind.DVD, org.dbgl.util.ChdImage.kindOf(chd(dir, "dvd.chd", 5, "DVD ")));
			assertEquals(org.dbgl.util.ChdImage.Kind.GDROM, org.dbgl.util.ChdImage.kindOf(chd(dir, "gd.chd", 5, "CHGD", "CHGD")));
			assertEquals(org.dbgl.util.ChdImage.Kind.OTHER, org.dbgl.util.ChdImage.kindOf(chd(dir, "none.chd", 5)));
			File notChd = new File(dir, "iso.chd");
			Files.write(notChd.toPath(), new byte[4096]);
			assertEquals(org.dbgl.util.ChdImage.Kind.OTHER, org.dbgl.util.ChdImage.kindOf(notChd));
			assertEquals(org.dbgl.util.ChdImage.Kind.OTHER, org.dbgl.util.ChdImage.kindOf(new File(dir, "missing.chd")));
			// a chain that points back to itself ends
			File loop = chd(dir, "loop.chd", 5, "GDDD");
			try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(loop, "rw")) {
				f.seek(124 + 8);
				f.writeLong(124);
			}
			assertEquals(org.dbgl.util.ChdImage.Kind.HARDDISK, org.dbgl.util.ChdImage.kindOf(loop));
			assertNull(org.dbgl.util.ChdImage.problemKey(org.dbgl.util.ChdImage.Kind.CD));
			assertEquals("chdharddisk", org.dbgl.util.ChdImage.problemKey(org.dbgl.util.ChdImage.Kind.HARDDISK));
			for (org.dbgl.util.ChdImage.Kind k: org.dbgl.util.ChdImage.Kind.values())
				if (k != org.dbgl.util.ChdImage.Kind.CD)
					assertTrue(k.name(), org.dbgl.service.TextService.getInstance().get("dialog.checkprofiles." + org.dbgl.util.ChdImage.problemKey(k), new Object[] {"x.chd", "x"}).contains("x.chd"));

			// in "Profile prüfen": a hard disk of MAME mounted as a CD, and a CD that DOSBox-X reads
			org.dbgl.model.aggregate.DosboxVersion vx = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", false, true, false, null,
				dir.getPath(), "", "", new File(dir, "dosbox-x.conf").getPath());
			for (String[] c: new String[][] {{"hd.chd", "chdharddisk"}, {"cd.chd", null}}) {
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(vx, null);
				p.setConfigurationFileLocation(new File(dir, "game.conf").getPath());
				p.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount c \"" + dir.getPath() + "\"\nimgmount d \"" + new File(dir, c[0]).getPath() + "\" -t iso\n", new File(dir, "game.conf"));
				List<String> keys = org.dbgl.util.ProfileChecks.check(p).stream().map(org.dbgl.util.ProfileChecks.Problem::key).filter(k -> k.startsWith("chd")).toList();
				assertEquals(c[0], c[1] == null ? List.of(): List.of(c[1]), keys);
			}
			// switched from DOSBox Staging 0.83 ("mount D game.chd -t cdrom") to DOSBox-X: IMGMOUNT, as the switch dialog does it
			// before its preview (test4: the preview did not show it)
			org.dbgl.model.aggregate.DosboxVersion vs = DosboxVersionFactory.create(91, "DOSBox Staging 0.83.1", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", false, true, false, null,
				dir.getPath(), "", "", new File(dir, "dosbox.conf").getPath(), null, null, null, 0);
			org.dbgl.model.aggregate.DosboxVersion vx2 = DosboxVersionFactory.create(92, "DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", false, true, false, null,
				dir.getPath(), "", "", new File(dir, "dosbox-x.conf").getPath(), null, null, null, 0);
			Files.writeString(new File(dir, "dosbox-x.conf").toPath(), "[sdl]\nfullscreen=false\n[dosbox]\nmachine=svga_s3\n[autoexec]\n");
			Files.writeString(new File(dir, "dosbox.conf").toPath(), "[sdl]\nfullscreen=false\n[dosbox]\nmachine=svga_s3\n[autoexec]\n");
			org.dbgl.model.aggregate.Profile ps = org.dbgl.model.factory.ProfileFactory.create(vs, null);
			ps.setConfigurationFileLocation(new File(dir, "staging.conf").getPath());
			ps.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount d \"" + new File(dir, "cd.chd").getPath() + "\" -t cdrom\n", new File(dir, "staging.conf"));
			assertEquals("mount", ((org.dbgl.model.conf.mount.ImageMount)ps.getConfiguration().getAutoexec().getMountingpoints().get(0)).getCommand());
			ps.switchToDosboxVersion(vx2);
			assertTrue(ps.adaptImageMountsToDosbox());
			String switched = ps.getConfiguration().getAutoexec().toString(false, null);
			assertTrue(switched, switched.toLowerCase().contains("imgmount d ") && switched.contains("-t iso"));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 56: the front cover for the page "Info"; the logs of an update that worked go to the folder "logs" */
	@Test
	public void testFrontCoverAndUpdateLogs() throws Exception {
		File dir = Files.createTempDirectory("dbgl-a56-").toFile();
		try {
			File caps = new File(dir, "captures");
			caps.mkdirs();
			assertNull(org.dbgl.util.FrontCover.of(caps));
			Files.write(new File(caps, "000-Title screen.png").toPath(), new byte[1]);
			assertNull(org.dbgl.util.FrontCover.of(caps)); // a screenshot is no cover
			Files.write(new File(caps, "001-Back Cover.jpg").toPath(), new byte[1]);
			assertNull(org.dbgl.util.FrontCover.of(caps)); // the back is no front cover
			Files.write(new File(caps, "003-Box.jpg").toPath(), new byte[1]);
			assertEquals("003-Box.jpg", org.dbgl.util.FrontCover.of(caps).getName());
			Files.write(new File(caps, "1-cover.jpg").toPath(), new byte[1]);
			assertEquals("1-cover.jpg", org.dbgl.util.FrontCover.of(caps).getName()); // "cover" in its name
			Files.write(new File(caps, "002-Front Cover.jpg").toPath(), new byte[1]);
			assertEquals("002-Front Cover.jpg", org.dbgl.util.FrontCover.of(caps).getName());
			Files.write(new File(caps, "Cover.PNG").toPath(), new byte[1]);
			assertEquals("Cover.PNG", org.dbgl.util.FrontCover.of(caps).getName());
			assertNull(org.dbgl.util.FrontCover.of(new File(dir, "none")));

			File work = new File(dir, "update"), logs = new File(dir, "logs");
			work.mkdirs();
			Files.writeString(new File(work, "update-log.txt").toPath(), "Installed dbgl.jar\nFailed\n");
			assertTrue(org.dbgl.util.EditionUpdater.moveLogs(work, logs).isEmpty()); // failed: stays to see what went wrong
			Files.writeString(new File(work, "update-log.txt").toPath(), "Installed dbgl.jar\nDone\n");
			Files.writeString(new File(work, "updater-output.txt").toPath(), "");
			Files.write(new File(work, "dbgl-0.101-update.zip").toPath(), new byte[1]);
			assertTrue(org.dbgl.util.EditionUpdater.moveLogs(work, logs).isEmpty()); // not cleaned up yet
			new File(work, "dbgl-0.101-update.zip").delete();
			List<File> moved = org.dbgl.util.EditionUpdater.moveLogs(work, logs);
			assertEquals(2, moved.size());
			assertFalse(work.exists());
			for (File f: moved) {
				assertTrue(f.getName(), f.isFile() && org.dbgl.util.OldFiles.isDiagnostic(f.getName()));
				assertEquals(logs, f.getParentFile());
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 56: the template for Windows 95/98 is known in every language (made twice only if wanted) */
	@Test
	public void testWindows9xTemplateKnown() throws Exception {
		List<String> titles = List.of("Windows 95/98 (Pentium, 64 MB, S3, SB16, Booter)", "Windows 95/98 (Pentium, 64 Mo, S3, SB16, amorçage)",
			"Windows 95/98 (Pentium, 64 МБ, S3, SB16, загрузка)", "Windows 95/98（Pentium，64 MB，S3，SB16，引导）", "Windows 95/98 (Pentium، 64 ميغابايت، S3، SB16، إقلاع)");
		org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("DOSBox", SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-3", false, false, false, null, "", "", "", "");
		for (String t: titles)
			assertTrue(t, org.dbgl.gui.dialog.MainWindow.isWindows9xTemplate(org.dbgl.model.factory.TemplateFactory.create(t, v)));
		assertFalse(org.dbgl.gui.dialog.MainWindow.isWindows9xTemplate(org.dbgl.model.factory.TemplateFactory.create("Windows 3.11", v)));
	}

	/** a CHD file of the given version with metadata entries of the given tags, nothing else */
	private static File chd(File dir, String name, int version, String... tags) throws IOException {
		java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(124 + 32 * tags.length);
		b.put("MComprHD".getBytes(StandardCharsets.US_ASCII)).putInt(124).putInt(version);
		long first = tags.length == 0 ? 0: 124;
		if ((version == 3) || (version == 4))
			b.putLong(36, first);
		else if (version == 5)
			b.putLong(48, first);
		for (int i = 0; i < tags.length; i++) {
			int at = 124 + 32 * i;
			b.position(at);
			b.put(tags[i].getBytes(StandardCharsets.US_ASCII)).putInt(16).putLong(i + 1 < tags.length ? at + 32: 0);
		}
		File f = new File(dir, name);
		Files.write(f.toPath(), b.array());
		return f;
	}

	/** alpha 54: the start sound of Windows 3.x with a program started at the same time; lines of the autoexec whose program is nowhere */
	@Test
	public void testWin3StartSoundAndMissingCommands() throws Exception {
		File root = Files.createTempDirectory("dbgl-win3s-").toFile();
		try {
			File win = new File(root, "WINDOWS"), sb = new File(root, "SB16");
			win.mkdirs();
			sb.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ dos program".getBytes(StandardCharsets.ISO_8859_1));
			Files.write(new File(sb, "DIAGNOSE.EXE").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n[drivers]\r\nWave=sb16snd.drv\r\n[sndblst.drv]\r\nPort=220\r\nInt=7\r\n", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nrun=D:\\congo.exe\r\n[Sounds]\r\nSystemStart=xylophon.wav, Windows-Start\r\n", StandardCharsets.ISO_8859_1);
			org.dbgl.util.Win3x.Install in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			assertEquals("xylophon.wav", org.dbgl.util.Win3x.startSound(in));
			List<org.dbgl.model.conf.mount.Mount> mounts = List.of(org.dbgl.model.factory.MountFactory.create("mount C \"" + root.getPath() + "\""));
			List<org.dbgl.util.ProfileChecks.Problem> found = new java.util.ArrayList<>();
			org.dbgl.util.Win3x.check(in, "", new Configuration(), mounts, found);
			assertTrue(found.toString(), found.stream().anyMatch(p -> p.key().equals("win3startsound") && p.args()[1].equals("D:\\congo.exe")));
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nrun=D:\\congo.exe\r\n[Sounds]\r\nSystemStart=(Kein), Windows-Start\r\n", StandardCharsets.ISO_8859_1);
			found.clear();
			org.dbgl.util.Win3x.check(org.dbgl.util.Win3x.of(new File(win, "WIN.COM")), "", new Configuration(), mounts, found);
			assertTrue(found.toString(), found.stream().noneMatch(p -> p.key().equals("win3startsound")));

			// the line "C" (a typo for "C:"): on no drive; the others are there, commands of DOSBox, or found through PATH and "cd"
			List<String> lines = List.of("@ECHO OFF", "keyb.com gr 850", "SET PATH=Z:\\;C:\\;C:\\WINDOWS;", "C:\\SB16\\DIAGNOSE /S", "C:\\SB16\\MIXERSET /P /Q", "C", "cd \\SB16",
				"diagnose", "win", "D:", "setup");
			assertEquals(List.of("C:\\SB16\\MIXERSET /P /Q", "C"), org.dbgl.util.ProfileChecks.missingCommands(lines, mounts, win));
			// on a drive of an image nothing is told: DBGL cannot look into it
			List<org.dbgl.model.conf.mount.Mount> withCd = List.of(mounts.get(0), org.dbgl.model.factory.MountFactory.create("mount D \"" + new File(root, "cd.iso").getPath() + "\" -t iso"));
			assertEquals(List.of("C:\\SB16\\MIXERSET /P /Q", "C"), org.dbgl.util.ProfileChecks.missingCommands(lines, withCd, win));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(root);
		}
	}

	/** alpha 54: the size of a game whose C: holds only its saved games and whose program is on D: (Crusaders of the Dark Savant) */
	@Test
	public void testDiskUsageFolderWithProgram() throws Exception {
		File root = Files.createTempDirectory("dbgl-du-").toFile();
		try {
			File saves = new File(root, "Wiz7" + File.separator + "WIZ-CD"), game = new File(root, "W7");
			saves.mkdirs();
			game.mkdirs();
			Files.write(new File(game, "DS.EXE").toPath(), new byte[5000]);
			Files.write(new File(saves, "PCFILE.DBS").toPath(), new byte[10]);
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create((org.dbgl.model.aggregate.DosboxVersion)null, (org.dbgl.model.aggregate.Template)null);
			p.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + new File(root, "Wiz7").getPath() + "\"\nmount d \"" + root.getPath() + "\"\nd:\ncd W7\nds\nexit\n",
				new File("game.conf"));
			File c = new File(root, "Wiz7").getCanonicalFile();
			assertEquals(root.getCanonicalFile(), org.dbgl.util.DiskUsage.folderWithProgram(p, c, game.getCanonicalFile()).getCanonicalFile());
			assertEquals(c, org.dbgl.util.DiskUsage.folderWithProgram(p, c, saves.getCanonicalFile()).getCanonicalFile()); // in C: itself: C: counts
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(root);
		}
	}

	/** alpha 55: the backup before an update has ScummVM as an option of its own, apart from the DOSBox versions */
	@Test
	public void testFullBackupScummvmApart() throws Exception {
		File root = Files.createTempDirectory("dbgl-fb-").toFile();
		try {
			File svm = new File(root, "scummvm"), dbx = new File(root, "dosbox");
			svm.mkdirs();
			dbx.mkdirs();
			File exe = new File(svm, "scummvm.exe"), ini = new File(svm, "scummvm.ini");
			Files.write(exe.toPath(), new byte[1]);
			Files.write(ini.toPath(), new byte[1]);
			Files.write(new File(dbx, "dosbox.conf").toPath(), new byte[1]);
			org.dbgl.model.aggregate.DosboxVersion s = DosboxVersionFactory.create("ScummVM", org.dbgl.util.Scummvm.FAMILY, "", false, false, false, null, svm.getPath(), exe.getPath(), "", ini.getPath());
			org.dbgl.model.aggregate.DosboxVersion d = DosboxVersionFactory.create("DOSBox Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, false, false, null, dbx.getPath(), "", "",
				new File(dbx, "dosbox.conf").getPath());
			List<org.dbgl.util.FullBackup.Item> items = org.dbgl.util.FullBackup.items(List.of(s, d), null);
			assertTrue(items.toString(), items.stream().anyMatch(i -> (i.part() == org.dbgl.util.FullBackup.Part.SCUMMVM) && i.file().getAbsoluteFile().toPath().normalize().endsWith("scummvm")));
			assertTrue(items.toString(), items.stream().anyMatch(i -> (i.part() == org.dbgl.util.FullBackup.Part.DOSBOX) && i.file().getAbsoluteFile().toPath().normalize().endsWith("dosbox")));
			assertTrue(items.toString(), items.stream().noneMatch(i -> (i.part() == org.dbgl.util.FullBackup.Part.DOSBOX) && i.file().getPath().contains("scummvm")));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(root);
		}
	}

	/** alpha 55: a game of Windows 3.x learned (the program behind WIN, marked) and imported again as "WIN C:\GAME\SPIEL.EXE" */
	@Test
	public void testKnownWindowsGames() throws Exception {
		File root = Files.createTempDirectory("dbgl-kw-").toFile();
		try {
			File win = new File(root, "WINDOWS"), game = new File(root, "GAME");
			win.mkdirs();
			game.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ dos program".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n", StandardCharsets.ISO_8859_1);
			File spiel = new File(game, "SPIEL.EXE");
			Files.write(spiel.toPath(), "MZ windows game".getBytes(StandardCharsets.ISO_8859_1));
			String md5 = org.dbgl.util.OwnKnownGames.md5(spiel);

			// learned: the program Windows is given, marked as one of Windows
			assertEquals("C:\\GAME\\SPIEL.EXE", org.dbgl.util.OwnKnownGames.programOf("/3 C:\\GAME\\SPIEL.EXE"));
			assertNull(org.dbgl.util.OwnKnownGames.programOf(" /3 "));
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create((org.dbgl.model.aggregate.DosboxVersion)null, (org.dbgl.model.aggregate.Template)null);
			// C: the folder of the game, WIN.COM the program, the game in its parameters ("WIN SPIEL.EXE")
			p.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + root.getPath() + "\"\nC:\ncd \\WINDOWS\nWIN.COM C:\\GAME\\SPIEL.EXE\nexit\n", new File("game.conf"));
			p.setTitle("Ein Spiel");
			p.setDeveloper("Jemand");
			org.dbgl.util.OwnKnownGames.Entry learned = org.dbgl.util.OwnKnownGames.fromProfile(p);
			assertNotNull(learned);
			assertEquals("SPIEL.EXE", learned.main().name());
			assertEquals(md5, learned.main().md5());
			assertTrue(learned.main().windows());

			// kept in the file and read back
			File f = new File(root, "known.json");
			org.dbgl.util.OwnKnownGames.save(f, List.of(learned));
			assertTrue(Files.readString(f.toPath()).contains("\"windows\": true"));
			assertTrue(org.dbgl.util.OwnKnownGames.load(f).get(0).main().windows());

			// imported: Windows in the folder starts it
			List<org.apache.commons.lang3.tuple.ImmutablePair<File, byte[]>> files = List.of(new org.apache.commons.lang3.tuple.ImmutablePair<>(spiel, java.util.HexFormat.of().parseHex(md5)));
			org.dbgl.model.repository.GameFilesRepository.GameDirEntry e = org.dbgl.gui.dialog.wizard.ImportDirDialog.ownGameDirEntry(root, files, List.of(learned), "own");
			assertEquals("WIN.COM", e.getMain().getName());
			assertEquals("C:\\GAME\\SPIEL.EXE", e.params_);
			assertFalse(e.untick_);
			// Windows starts a program itself (run=): WIN alone, as the import of games without profile has it
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nrun=C:\\GAME\\SPIEL.EXE\r\n", StandardCharsets.ISO_8859_1);
			e = org.dbgl.gui.dialog.wizard.ImportDirDialog.ownGameDirEntry(root, files, List.of(learned), "own");
			assertEquals("WIN.COM", e.getMain().getName());
			assertEquals("", e.params_);
			// no Windows in the folder: the program as it is, not ticked, with a note
			org.apache.commons.io.FileUtils.deleteDirectory(win);
			e = org.dbgl.gui.dialog.wizard.ImportDirDialog.ownGameDirEntry(root, files, List.of(learned), "own");
			assertEquals("SPIEL.EXE", e.getMain().getName());
			assertTrue(e.untick_);
			assertEquals(1, e.notes_.size());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(root);
		}
	}

	/** alpha 55: the drivers of a setup file of Windows 3.x and the lines of SYSTEM.INI for them */
	@Test
	public void testWin3Inf() throws Exception {
		String setup = "[display]\r\n; profile = driver, description, resolution, 286 grabber, logo code, VDD, 386 grabber, ega.sys, logo data, work section\r\n"
				+ "vga      = 2:vga.drv,     \"VGA\",    \"100,96,96\",   2:vgacolor.2gr, 2:vgalogo.lgo, 2:*vddvga,   2:vga.3gr,   , 2:vgalogo.rle\r\n"
				+ "8514     = 1:8514.drv,    \"8514/A\", \"100,120,120\", 2:vgacolor.2gr, 2:vgalogo.lgo, 2:vdd8514.386, 2:8514.3gr, , 2:vgalogo.rle ; a comment\r\n"
				+ "[sysfonts]\r\n1:vgasys.fon,\"VGA (640x480) resolution System Font\", \"100,96,96\"\r\n1:8514sys.fon,\"8514/a System Font\", \"100,120,120\"\r\n"
				+ "[fixedfonts]\r\n1:vgafix.fon,\"VGA Fixed\", \"100,96,96\"\r\n[oemfonts]\r\n1:vgaoem.fon,\"VGA Terminal\", \"100,96,96\"\r\n";
		String oem = "[disks]\r\n1 = ., \"S3 Drivers, Disk 1\", disk1\r\n[display]\r\n"
				+ "s3-800-8 = 1:s3.drv, \"S3 800x600, 256 colors; small fonts\", \"100,96,96\", 1:vgacolor.2gr, 1:vgalogo.lgo, 1:vdds3.386, 1:s3.3gr, , 1:vgalogo.rle, s3-800-8\r\n"
				+ "[s3-800-8]\r\n1:s3helper.dll,0:system,,,,\r\n,,system.ini,s3.drv,\"WIDTH=\",\"WIDTH=800\"\r\n,,system.ini,s3.drv,\"COLORS=\",\"COLORS=256\"\r\n,,win.ini,x,\"a=\",\"a=1\"\r\n"
				+ "[Installable.Drivers]\r\nsb16snd = 1:sb16snd.drv, \"Wave,MIDI,Aux,Mixer\", \"Creative Sound Blaster 16 Wave and MIDI\", \"1:vsbpd.386\",,\r\n";
		// the drivers of Windows itself: its fonts by the resolution, the VDD within WIN386 is no file
		List<org.dbgl.util.Win3Inf.Driver> own = org.dbgl.util.Win3Inf.displays(setup, null, null);
		assertEquals(List.of("VGA", "8514/A"), own.stream().map(d -> d.description()).toList());
		assertEquals("[[boot] display.drv=vga.drv, [boot] 386grabber=vga.3gr, [boot] 286grabber=vgacolor.2gr, [boot] fonts.fon=vgasys.fon, [boot] fixedfon.fon=vgafix.fon, "
				+ "[boot] oemfonts.fon=vgaoem.fon, [386Enh] display=*vddvga, [boot.description] display.drv=VGA]", own.get(0).changes().toString());
		assertEquals(List.of("vga.drv", "vga.3gr", "vgacolor.2gr", "vgasys.fon", "vgafix.fon", "vgaoem.fon"), own.get(0).files());
		assertTrue(own.get(1).files().contains("vdd8514.386"));
		assertTrue(own.get(1).changes().toString().contains("fonts.fon=8514sys.fon"));
		// a driver disk: a comma and a semicolon within the description, the fonts from Windows, the work section
		List<org.dbgl.util.Win3Inf.Driver> s3 = org.dbgl.util.Win3Inf.displays(oem, setup, new File("OEMSETUP.INF"));
		assertEquals(1, s3.size());
		assertEquals("S3 800x600, 256 colors; small fonts", s3.get(0).description());
		String lines = s3.get(0).changes().toString();
		assertTrue(lines, lines.contains("[boot] display.drv=s3.drv") && lines.contains("[boot] 386grabber=s3.3gr") && lines.contains("[386Enh] display=vdds3.386")
				&& lines.contains("[boot] fonts.fon=vgasys.fon") && lines.contains("[s3.drv] WIDTH=800") && lines.contains("[s3.drv] COLORS=256") && !lines.contains("a=1"));
		assertTrue(s3.get(0).files().containsAll(List.of("s3.drv", "s3.3gr", "vdds3.386", "s3helper.dll")));
		// the sound driver: a line of [drivers] for each type, its VxD as one more device=
		List<org.dbgl.util.Win3Inf.Driver> sound = org.dbgl.util.Win3Inf.installable(oem, null);
		assertEquals("[[drivers] Wave=sb16snd.drv, [drivers] MIDI=sb16snd.drv, [drivers] Aux=sb16snd.drv, [drivers] Mixer=sb16snd.drv, [386Enh] device=vsbpd.386]",
			sound.get(0).changes().toString());
		assertEquals("Creative Sound Blaster 16 Wave and MIDI", sound.get(0).description());
		// the files: in SYSTEM, next to the setup file (to copy), only packed, or nowhere
		File root = Files.createTempDirectory("dbgl-inf-").toFile().getCanonicalFile();
		try {
			File system = new File(root, "SYSTEM"), disk = new File(root, "disk");
			system.mkdirs();
			disk.mkdirs();
			for (String n: new String[] {"VGACOLOR.2GR", "VGASYS.FON", "VGAFIX.FON", "VGAOEM.FON"})
				Files.write(new File(system, n).toPath(), new byte[] {0});
			for (String n: new String[] {"OEMSETUP.INF", "S3.DRV", "s3.3gr", "VDDS3.38_"})
				Files.write(new File(disk, n).toPath(), new byte[] {0});
			assertFalse(org.dbgl.util.Win3Inf.isPacked(new File(disk, "VDDS3.38_"))); // packed by its name only: not as COMPRESS.EXE does
			assertEquals(List.of(new File(disk, "OEMSETUP.INF")), org.dbgl.util.Win3Inf.infs(disk));
			org.dbgl.util.Win3Inf.Driver d = org.dbgl.util.Win3Inf.displays(oem, setup, new File(disk, "OEMSETUP.INF")).get(0);
			org.dbgl.util.Win3Inf.Files_ files = org.dbgl.util.Win3Inf.files(d, List.of(system));
			assertEquals(List.of(new File(disk, "S3.DRV"), new File(disk, "s3.3gr")), files.toCopy());
			assertEquals(List.of("VDDS3.386"), files.packed());
			assertEquals(List.of("S3HELPER.DLL"), files.missing());
			assertFalse(files.complete());
			assertTrue(files.toExpand().isEmpty());
			// alpha 55: packed as COMPRESS.EXE of Microsoft does ("SZDD"): DBGL unpacks it. Three bytes as they are, then a
			// piece of the window (position 4080, where the three went; length 6): "ABCABCABC"
			byte[] szdd = {'S', 'Z', 'D', 'D', (byte)0x88, (byte)0xF0, 0x27, 0x33, 'A', '6', 9, 0, 0, 0, 0x07, 'A', 'B', 'C', (byte)0xF0, (byte)0xF3};
			Files.write(new File(disk, "VDDS3.38_").toPath(), szdd);
			Files.write(new File(disk, "S3HELPER.DL_").toPath(), new byte[] {'S', 'Z', 'D', 'D', (byte)0x88, (byte)0xF0, 0x27, 0x33, 'A', 'L', 4, 0, 0, 0, 0x0F, 'M', 'Z', 1, 2});
			assertTrue(org.dbgl.util.Win3Inf.isPacked(new File(disk, "VDDS3.38_")));
			assertEquals("ABCABCABC", new String(org.dbgl.util.Win3Inf.expand(new File(disk, "VDDS3.38_")), StandardCharsets.ISO_8859_1));
			org.junit.Assert.assertArrayEquals(new byte[] {'M', 'Z', 1, 2}, org.dbgl.util.Win3Inf.expand(new File(disk, "S3HELPER.DL_")));
			files = org.dbgl.util.Win3Inf.files(d, List.of(system));
			assertEquals("[VDDS3.386, S3HELPER.DLL]", files.toExpand().keySet().toString());
			assertTrue(files.packed().isEmpty() && files.missing().isEmpty() && files.complete());
			// damaged: said, not unpacked to something wrong
			Files.write(new File(disk, "BAD.DR_").toPath(), java.util.Arrays.copyOf(szdd, szdd.length - 2));
			try {
				org.dbgl.util.Win3Inf.expand(new File(disk, "BAD.DR_"));
				fail("a damaged file was unpacked");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("BAD.DR_"));
			}
			try {
				org.dbgl.util.Win3Inf.expand(new File(disk, "S3.DRV"));
				fail("a file not packed was unpacked");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("SZDD"));
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(root);
		}
	}

	/** alpha 55 (W3-1): one Windows 3.x for many games, an overlay per profile */
	@Test
	public void testWin3Shared() throws Exception {
		File root = Files.createTempDirectory("dbgl-w3sh-").toFile().getCanonicalFile();
		try {
			File drive = new File(root, "WIN31"), win = new File(drive, "WINDOWS"), game = new File(root, "games/CONGO"), inC = new File(drive, "GAMES/MYST");
			win.mkdirs();
			game.mkdirs();
			inC.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			Files.write(new File(game, "Congo.exe").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			Files.write(new File(inC, "MYST.EXE").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			// Windows: the folder chosen, or WINDOWS in it
			assertEquals(win, org.dbgl.util.Win3Shared.windowsDir(drive));
			assertEquals(win, org.dbgl.util.Win3Shared.windowsDir(win));
			assertNull(org.dbgl.util.Win3Shared.windowsDir(game));
			// the overlay folder by the title, a number if it is there
			File overlays = new File(root, "WIN3OVL");
			assertEquals(new File(overlays, "Congo_Descent"), org.dbgl.util.Win3Shared.newOverlayDir(overlays, "Congo: Descent"));
			new File(overlays, "Congo_Descent").mkdirs();
			assertEquals(new File(overlays, "Congo_Descent_2"), org.dbgl.util.Win3Shared.newOverlayDir(overlays, "Congo: Descent"));
			// a game elsewhere: D:
			org.dbgl.util.Win3Shared.Plan plan = org.dbgl.util.Win3Shared.plan(drive, new File(game, "Congo.exe"), new File(overlays, "Congo"));
			assertEquals(drive, plan.drive());
			assertEquals(game, plan.gameDir());
			assertEquals("D:\\CONGO.EXE", org.dbgl.util.Win3Shared.dosPath(plan, new File(game, "Congo.exe")));
			// a name DOS does not have: as DOSBox calls it
			Files.write(new File(game, "Congo Descent.exe").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			assertEquals("D:\\CONGOD~1.EXE", org.dbgl.util.Win3Shared.dosPath(plan, new File(game, "Congo Descent.exe")));
			List<org.dbgl.model.conf.mount.Mount> mounts = org.dbgl.util.Win3Shared.mounts(plan);
			assertEquals(3, mounts.size());
			assertTrue(mounts.get(1) instanceof org.dbgl.model.conf.mount.OverlayMount);
			assertEquals('C', Character.toUpperCase(mounts.get(1).getDrive()));
			assertEquals('D', Character.toUpperCase(mounts.get(2).getDrive()));
			// a game in the folder of Windows: on C:, no D:
			plan = org.dbgl.util.Win3Shared.plan(win, new File(inC, "MYST.EXE"), new File(overlays, "Myst"));
			assertTrue(plan.gameOnC());
			assertEquals("C:\\GAMES\\MYST\\MYST.EXE", org.dbgl.util.Win3Shared.dosPath(plan, new File(inC, "MYST.EXE")));
			assertEquals(2, org.dbgl.util.Win3Shared.mounts(plan).size());
			assertNull(org.dbgl.util.Win3Shared.plan(game, new File(game, "Congo.exe"), overlays)); // no Windows
			// the Windows folder as the profile sees it through its overlay: a file there counts first, changes go there
			plan = org.dbgl.util.Win3Shared.plan(drive, new File(game, "Congo.exe"), new File(overlays, "Congo"));
			mounts = org.dbgl.util.Win3Shared.mounts(plan);
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\ndisplay.drv=vga.drv\r\n", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nrun=\r\n", StandardCharsets.ISO_8859_1);
			File over = org.dbgl.util.Win3x.overlayOf(win, mounts, false);
			assertEquals(new File(overlays, "Congo/WINDOWS"), over);
			// DOSBox-X keeps the files of the overlay of a folder in the folder itself, as DOSBox Staging does (folder\C_DRIVE is
			// only where it keeps what is written to a mounted ZIP archive)
			assertEquals(new File(overlays, "Congo/WINDOWS"), org.dbgl.util.Win3x.overlayOf(win, mounts, true));
			org.dbgl.util.Win3x.Install in = org.dbgl.util.Win3x.over(org.dbgl.util.Win3x.of(new File(win, "WIN.COM")), over);
			assertEquals("vga.drv", in.system().get("boot", "display.drv"));
			// a change: the copy in the overlay is made and changed, the shared file stays
			File seen = org.dbgl.util.Win3x.file(in, "SYSTEM.INI");
			assertEquals(new File(win, "SYSTEM.INI"), seen);
			File own = org.dbgl.gui.dialog.Win3IniDialog.forWriting(seen, over);
			assertEquals(new File(over, "SYSTEM.INI"), own);
			org.dbgl.gui.dialog.Win3IniDialog.write(own, "[boot]\r\ndisplay.drv=s3.drv\r\n");
			assertTrue(Files.readString(new File(win, "SYSTEM.INI").toPath()).contains("vga.drv"));
			in = org.dbgl.util.Win3x.over(org.dbgl.util.Win3x.of(new File(win, "WIN.COM")), over);
			assertEquals("s3.drv", in.system().get("boot", "display.drv"));
			assertEquals(own, org.dbgl.gui.dialog.Win3IniDialog.forWriting(org.dbgl.util.Win3x.file(in, "SYSTEM.INI"), over)); // no second copy
			// DOS paths: a file from the overlay first, the folder of Windows from the drive itself
			assertEquals(own, org.dbgl.util.Win3x.resolve("C:\\WINDOWS\\SYSTEM.INI", null, mounts));
			assertEquals(new File(win, "WIN.INI"), org.dbgl.util.Win3x.resolve("C:\\WINDOWS\\WIN.INI", null, mounts));
			assertEquals(win, org.dbgl.util.Win3x.resolvePath("C:\\WINDOWS", null, mounts));
			// a driver the game installed into the overlay is found
			new File(over, "SYSTEM").mkdirs();
			Files.write(new File(over, "SYSTEM/SB16SND.DRV").toPath(), new byte[] {0});
			assertNotNull(org.dbgl.util.Win3Drivers.sb16(in, "sb16", java.util.Map.of("sbbase", "220")));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(root);
		}
	}

	/** alpha 55 (W9-2): the settings Windows 95/98 booted from an image needs */
	@Test
	public void testWin9xSettings() throws Exception {
		org.dbgl.model.conf.Configuration c = new org.dbgl.model.conf.Configuration();
		c.setValue("dosbox", "memsize", "8");
		c.setValue("dosbox", "machine", "vgaonly");
		c.setValue("cpu", "cputype", "386");
		c.setValue("cpu", "core", "dynamic");
		List<org.dbgl.util.ProfileChecks.Problem> found = new java.util.ArrayList<>();
		org.dbgl.util.Win9x.checkSettings(c, null, found);
		// the core is judged with DOSBox Staging only (its guide: the dynamic one), and there the normal one is the fault
		assertEquals("win9xmemory [dosbox] memsize 64 8|win9xcpu [cpu] cputype pentium_mmx 386|win9xmachine [dosbox] machine svga_s3 vgaonly",
			found.stream().map(p -> p.key() + " " + java.util.Arrays.stream(p.args()).map(String::valueOf).collect(java.util.stream.Collectors.joining(" "))).collect(java.util.stream.Collectors.joining("|")));
		// as Windows 95/98 wants it: nothing; more than 512 MB: too much
		c.setValue("dosbox", "memsize", "1024");
		c.setValue("dosbox", "machine", "svga_s3");
		c.setValue("cpu", "cputype", "pentium_mmx");
		c.setValue("cpu", "core", "normal");
		found.clear();
		org.dbgl.util.Win9x.checkSettings(c, null, found);
		assertEquals(1, found.size());
		assertEquals("win9xmemorylarge", found.get(0).key());
		assertEquals("512", found.get(0).args()[1]);
		c.setValue("dosbox", "memsize", "64");
		found.clear();
		org.dbgl.util.Win9x.checkSettings(c, null, found);
		assertTrue(found.isEmpty());
		// a card Windows 98 has no driver for
		c.setValue("dosbox", "machine", "svga_et4000");
		org.dbgl.util.Win9x.checkSettings(c, null, found);
		assertEquals("win9xmachine", found.get(0).key());
		c.setValue("dosbox", "machine", "svga_s3");
		// DOSBox Staging: the normal core is the fault, the dynamic one and auto are right; DOSBox-X: not judged
		org.dbgl.model.aggregate.DosboxVersion staging = DosboxVersionFactory.create("st", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, false, false, null, "", "", "", "");
		org.dbgl.model.aggregate.DosboxVersion x = DosboxVersionFactory.create("x", "DOSBox-X", "2026.10.01", false, false, false, null, "", "", "", "");
		found.clear();
		org.dbgl.util.Win9x.checkSettings(c, staging, found);
		// with DOSBox Staging always told: Windows 9x can corrupt the image there (its own guide)
		assertEquals(List.of("win9xstaging", "win9xcore"), found.stream().map(p -> p.key()).toList());
		assertEquals("dynamic", found.get(1).args()[1]);
		found.clear();
		org.dbgl.util.Win9x.checkSettings(c, x, found);
		// the core is not judged; the switches for the disk driver are missing, also for a DOSBox-X whose file does not list them
		assertEquals(List.of("win9xide"), found.stream().map(p -> p.key()).toList());
		for (String core: new String[] {"dynamic", "auto"}) {
			c.setValue("cpu", "core", core);
			found.clear();
			org.dbgl.util.Win9x.checkSettings(c, staging, found);
			assertEquals(core, List.of("win9xstaging"), found.stream().map(p -> p.key()).toList());
		}
		// the preset Windows 95/98: the dynamic core with DOSBox Staging, as it is with others
		org.dbgl.util.Presets.Preset win9x = org.dbgl.util.Presets.BUILT_IN.get(0);
		java.util.function.Function<org.dbgl.util.Presets.Preset, String> coreOf = p -> p.entries().stream().filter(e -> e.item().equals("core")).findFirst().orElseThrow().candidates()[0];
		assertEquals("dynamic", coreOf.apply(org.dbgl.util.Presets.forVersion(win9x, staging)));
		assertEquals("normal", coreOf.apply(org.dbgl.util.Presets.forVersion(win9x, x)));

		// alpha 58: a DOSBox-X as it is (its settings known): without the switches for the disk driver of Windows drive C runs in
		// the MS-DOS compatibility mode - one finding, and the preset sets them
		File xDir = Files.createTempDirectory("dbgl-w9x").toFile();
		try {
			org.dbgl.model.aggregate.DosboxVersion realX = DosboxVersionFactory.create(9414, "x", "DOSBox-X", "2026.10.01", false, true, false, null, xDir.getPath(), "", "",
				new File(DATA_DIR, "dosbox-x-2026.10.01.conf").getPath(), null, null, null, 0);
			realX.resetAndLoadConfiguration();
			c.setValue("cpu", "core", "normal");
			found.clear();
			org.dbgl.util.Win9x.checkSettings(c, realX, found);
			assertEquals(List.of("win9xide"), found.stream().map(p -> p.key()).toList());
			assertEquals("[ide, primary] int13fakeio|true|false", java.util.Arrays.stream(found.get(0).args()).map(String::valueOf).collect(java.util.stream.Collectors.joining("|")));
			org.dbgl.model.aggregate.Profile wp = org.dbgl.model.factory.ProfileFactory.create(realX, null);
			java.util.List<String> changed = org.dbgl.util.Presets.preview(wp, win9x).stream().map(a -> a[0] + "=" + a[2]).toList();
			for (String[] s: org.dbgl.util.Win9x.IDE_SWITCHES)
				assertTrue(changed.toString(), changed.contains("[" + s[0] + "] " + s[1] + "=true"));
			assertTrue(changed.toString(), changed.contains("[dos] hard drive data rate limit=0"));
			assertTrue(changed.toString(), changed.contains("[ide, secondary] cd-rom insertion delay=4000"));
			org.dbgl.util.Presets.apply(wp, win9x);
			found.clear();
			org.dbgl.util.Win9x.checkSettings(wp.getCombinedConfigurationForReading(), realX, found);
			assertTrue(found.toString(), found.isEmpty());
			// one of them taken back by hand: found again
			wp.setValue("ide, secondary", "int13fakev86io", "false");
			found.clear();
			org.dbgl.util.Win9x.checkSettings(wp.getCombinedConfigurationForReading(), realX, found);
			assertEquals("[ide, secondary] int13fakev86io", found.get(0).args()[0]);
			// DOSBox Staging has no such settings: nothing of it in the preset as applied there, no finding
			assertTrue(org.dbgl.util.Presets.preview(org.dbgl.model.factory.ProfileFactory.create(staging, null), win9x).stream().noneMatch(a -> a[0].contains("int13")));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(xDir);
		}
	}

	@Test
	public void testWin3StartedFrom() throws Exception {
		// alpha 55 (W3-2): what Windows starts and where that is set, each program once, the Program Manager as shell left out
		File root = Files.createTempDirectory("dbgl-w3s-").toFile().getCanonicalFile();
		try {
			File win = new File(root, "WINDOWS");
			win.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nrun=CLOCK.EXE C:\\GAME\\GAME.EXE\r\nload=NOTES.EXE\r\n", StandardCharsets.ISO_8859_1);
			org.dbgl.util.Win3x.Install in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			assertEquals("[From[program=C:\\GAME\\GAME.EXE, kind=win, group=null], From[program=CLOCK.EXE, kind=run, group=null], From[program=NOTES.EXE, kind=load, group=null]]",
				org.dbgl.util.Win3x.startedFrom(in, "C:\\GAME\\GAME.EXE /x", List.of()).toString());
			assertEquals(List.of("C:\\GAME\\GAME.EXE", "CLOCK.EXE", "NOTES.EXE"), org.dbgl.util.Win3x.started(in, "C:\\GAME\\GAME.EXE /x"));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=C:\\GAME\\MENU.EXE /s\r\n", StandardCharsets.ISO_8859_1);
			in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			assertEquals("[From[program=CLOCK.EXE, kind=run, group=null], From[program=C:\\GAME\\GAME.EXE, kind=run, group=null], From[program=NOTES.EXE, kind=load, group=null], From[program=C:\\GAME\\MENU.EXE, kind=shell, group=null]]",
				org.dbgl.util.Win3x.startedFrom(in, "/3", null).toString());
			// the program of the editor: WIN without its extension - WIN.COM, not WIN.INI or WIN.CNF next to it, in whichever
			// order the file system lists them
			Files.write(new File(win, "WIN.CNF").toPath(), new byte[] {0});
			Files.write(new File(win, "WIN.BAT").toPath(), new byte[] {0});
			assertEquals(win, org.dbgl.util.Win3x.ofMain(new File(win, "WIN").getPath()).dir());
			assertNull(org.dbgl.util.Win3x.ofMain(new File(win, "SYSTEM.INI").getPath()));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(root);
		}
	}

	/** alpha 55 (W3-3): SYSTEM.INI fitted to DOSBox: the values of the sound (safe), S3 and SB16 entered (experimental) */
	@Test
	public void testWin3Drivers() throws Exception {
		// writing into an INI file: a key where it is (any case, keeps the rest of the line before =), else at the end of its
		// section, a new section at the end, "add" not twice, the line ends kept
		String ini = "[boot]\r\nshell=progman.exe\r\nDisplay.drv=vga.drv\r\n\r\n[386Enh]\r\ndevice=*vpicd\r\n";
		String out = org.dbgl.util.Win3Drivers.apply(ini, List.of(new org.dbgl.util.Win3Drivers.Change("boot", "display.drv", "s3vsnd.drv", false),
			new org.dbgl.util.Win3Drivers.Change("boot", "386grabber", "s3911grb.3gr", false), new org.dbgl.util.Win3Drivers.Change("386Enh", "device", "vsbpd.386", true),
			new org.dbgl.util.Win3Drivers.Change("386Enh", "device", "*vpicd", true), new org.dbgl.util.Win3Drivers.Change("sndblst.drv", "port", "220", false)));
		assertEquals("[boot]\r\nshell=progman.exe\r\nDisplay.drv=s3vsnd.drv\r\n386grabber=s3911grb.3gr\r\n\r\n[386Enh]\r\ndevice=*vpicd\r\ndevice=vsbpd.386\r\n\r\n[sndblst.drv]\r\nport=220\r\n", out);

		File root = Files.createTempDirectory("dbgl-w3d-").toFile().getCanonicalFile();
		try {
			File win = new File(root, "WINDOWS"), system = new File(win, "SYSTEM");
			system.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(),
				"[boot]\r\ndisplay.drv=vga.drv\r\n[drivers]\r\nwave=sndblst2.drv\r\n[sndblst.drv]\r\nport=240\r\nint=5\r\ndmachannel=1\r\n", StandardCharsets.ISO_8859_1);
			org.dbgl.util.Win3x.Install in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			java.util.Map<String, String> dosbox = java.util.Map.of("sbbase", "220", "irq", "7", "dma", "1", "hdma", "5");
			// safe: port and IRQ to those of DOSBox, DMA as it is, no high DMA where the driver has none
			assertEquals("[[sndblst.drv] port=220, [sndblst.drv] int=7]", org.dbgl.util.Win3Drivers.soundToDosbox(in, dosbox).toString());
			// experimental, without the files of the drivers: nothing to offer
			assertNull(org.dbgl.util.Win3Drivers.s3(in));
			assertNull(org.dbgl.util.Win3Drivers.sb16(in, "sb16", dosbox)); // a Sound Blaster driver is there already
			// with them: S3 with its grabber and the driver of the 386 mode
			for (String f: new String[] {"S3VSND.DRV", "S3911GRB.3GR", "VDDS3VSN.386", "SB16SND.DRV", "SB16FM.DRV", "VSBPD.386"})
				Files.write(new File(system, f).toPath(), new byte[4]);
			assertEquals("[[boot] display.drv=s3vsnd.drv, [boot] 386grabber=s3911grb.3gr, [386Enh] display=vdds3vsn.386, [boot.description] display.drv=S3 (DBGL, s3vsnd.drv)]",
				org.dbgl.util.Win3Drivers.s3(in).toString());
			// SB16: only with no Sound Blaster driver in Windows and a Sound Blaster 16 in DOSBox
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\ndisplay.drv=vga.drv\r\n[drivers]\r\ntimer=timer.drv\r\n", StandardCharsets.ISO_8859_1);
			in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			assertNull(org.dbgl.util.Win3Drivers.sb16(in, "sbpro2", dosbox));
			assertEquals("[[drivers] wave=sb16snd.drv, [drivers] midi=sb16fm.drv, [sndblst.drv] port=220, [sndblst.drv] int=7, [sndblst.drv] dmachannel=1, [sndblst.drv] hdmachannel=5, [386Enh] device=vsbpd.386]",
				org.dbgl.util.Win3Drivers.sb16(in, "sb16", dosbox).toString());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(root);
		}
	}

	/** a program file as Windows has it: MZ, the offset of the new header at 0x3C, there "PE\0\0" or "NE" */
	static byte[] program(String kind) {
		byte[] b = new byte[0x200];
		b[0] = 'M';
		b[1] = 'Z';
		b[0x3c] = (byte)0x80;
		if (kind.equals("PE")) {
			b[0x80] = 'P';
			b[0x81] = 'E';
		} else if (kind.equals("NE")) {
			b[0x80] = 'N';
			b[0x81] = 'E';
		}
		return b;
	}

	/** alpha 55 (W3-4): a game that needs Win32s, Video for Windows or QuickTime, and a Windows 3.x that lacks or has them */
	@Test
	public void testWin3Needs() throws Exception {
		assertEquals("PE", org.dbgl.util.Win3x.kind(program("PE")));
		assertEquals("NE", org.dbgl.util.Win3x.kind(program("NE")));
		assertEquals("MZ", org.dbgl.util.Win3x.kind(program("MZ")));
		assertNull(org.dbgl.util.Win3x.kind("no program at all".getBytes(StandardCharsets.ISO_8859_1)));
		File root = Files.createTempDirectory("dbgl-w3n-").toFile().getCanonicalFile();
		try {
			File win = new File(root, "WINDOWS"), system = new File(win, "SYSTEM"), game = new File(root, "GAME"), movies = new File(game, "MOVIES");
			system.mkdirs();
			movies.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), program("MZ"));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n", StandardCharsets.ISO_8859_1);
			Files.write(new File(game, "GAME32.EXE").toPath(), program("PE"));
			Files.write(new File(game, "GAME16.EXE").toPath(), program("NE"));
			Files.write(new File(movies, "INTRO.AVI").toPath(), new byte[16]);
			Files.write(new File(movies, "END.MOV").toPath(), new byte[16]);
			org.dbgl.util.Win3x.Install in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			List<org.dbgl.model.conf.mount.Mount> mounts = List.of(org.dbgl.model.factory.MountFactory.create("mount C \"" + root.getPath() + "\""));
			// lacking all three: told for the 32-bit program, its videos AVI and MOV
			List<org.dbgl.util.ProfileChecks.Problem> found = new java.util.ArrayList<>();
			org.dbgl.util.Win3x.needs(in, List.of("C:\\GAME\\GAME32.EXE"), mounts, found);
			assertEquals(List.of("win3needwin32s", "win3needvfw", "win3needqt"), found.stream().map(org.dbgl.util.ProfileChecks.Problem::key).toList());
			assertEquals("INTRO.AVI", found.get(1).args()[1]);
			assertEquals("END.MOV", found.get(2).args()[1]);
			// a program of Windows 3.x itself (NE): no Win32s needed
			found.clear();
			org.dbgl.util.Win3x.needs(in, List.of("C:\\GAME\\GAME16.EXE"), mounts, found);
			assertFalse(found.stream().anyMatch(p -> p.key().equals("win3needwin32s")));
			// with Win32s, Video for Windows and QuickTime in SYSTEM: nothing told
			for (String f: new String[] {"W32SYS.DLL", "MSVIDEO.DLL", "MCIAVI.DRV", "QTIM.DLL"})
				Files.write(new File(system, f).toPath(), new byte[4]);
			found.clear();
			org.dbgl.util.Win3x.needs(in, List.of("C:\\GAME\\GAME32.EXE"), mounts, found);
			assertTrue(found.stream().map(p -> p.key() + java.util.Arrays.toString(p.args())).toList().toString(), found.isEmpty());
			// a program of Windows (in its own folder): its programs are not looked at for videos of a game
			Files.delete(new File(system, "MCIAVI.DRV").toPath());
			Files.write(new File(win, "CLOCK.EXE").toPath(), program("NE"));
			Files.write(new File(win, "DEMO.AVI").toPath(), new byte[16]);
			found.clear();
			org.dbgl.util.Win3x.needs(in, List.of("C:\\WINDOWS\\CLOCK.EXE"), mounts, found);
			assertTrue(found.isEmpty());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(root);
		}
	}

	/** TEST a55-7: a start program on a drive already (WINDOWS\WIN.COM with the game folder as C:): no second mount, no error */
	@Test
	public void testRequiredMountAlreadyThere() throws Exception {
		File game = Files.createTempDirectory("dbgl-mnt-").toFile().getCanonicalFile();
		try {
			File win = new File(game, "WINDOWS");
			win.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create((org.dbgl.model.aggregate.DosboxVersion)null, (org.dbgl.model.aggregate.Template)null);
			p.addRequiredMount(false, new File(game, "WIN.COM").getPath(), false); // the game folder as C:, as the import does
			p.addRequiredMount(false, new File(win, "WIN.COM").getPath(), false); // on C: already
			assertEquals(1, p.getNettoMountingPoints().size());
			p.getConfiguration().getAutoexec().addMount(null); // nothing to add
			assertEquals(1, p.getNettoMountingPoints().size());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(game);
		}
	}

	/** TEST a55-6: the folder of one game chosen for the import (WINDOWS, CD, SB16 ... in it): asked, and then one game */
	@Test
	public void testImportFolderAsOneGame() throws Exception {
		File base = Files.createTempDirectory("dbgl-one-").toFile().getCanonicalFile();
		try {
			File game = new File(base, "congo2"), win = new File(game, "WINDOWS"), cd = new File(game, "CD"), sb = new File(game, "SB16"), tool = new File(game, "BATSH220");
			for (File d: new File[] {win, cd, sb, tool, new File(game, "CONGO")})
				d.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ dos program".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n", StandardCharsets.ISO_8859_1);
			Files.write(new File(sb, "DIAGNOSE.EXE").toPath(), "MZ sound".getBytes(StandardCharsets.ISO_8859_1));
			Files.write(new File(tool, "BATSH.EXE").toPath(), "MZ tool".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(new File(game, "CONGO"), "README.TXT").toPath(), "read me");
			byte[] exe = "MZ the game on its cd".getBytes(StandardCharsets.ISO_8859_1);
			File iso = new File(cd, "congo.iso");
			writeIso(iso, "CDGAME.EXE", exe);
			String md5 = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("MD5").digest(exe));
			org.dbgl.util.OwnKnownGames.Entry learned = new org.dbgl.util.OwnKnownGames.Entry("Ein Spiel auf CD", "", "", "1995", "Adventure",
				List.of(new org.dbgl.util.OwnKnownGames.KnownFile("CDGAME.EXE", md5, false, true, true)));

			// it looks like one game; the folder above it does not
			assertTrue(org.dbgl.util.UnlinkedGames.looksLikeOneGame(game));
			assertFalse(org.dbgl.util.UnlinkedGames.looksLikeOneGame(base));
			// alpha 56: a CD image in CHD format counts as well
			File chdGame = new File(base, "chdgame");
			new File(chdGame, "CD").mkdirs();
			Files.writeString(new File(new File(chdGame, "CD"), "game.chd").toPath(), "MComprHD");
			assertTrue(org.dbgl.util.UnlinkedGames.looksLikeOneGame(chdGame));
			org.apache.commons.io.FileUtils.deleteQuietly(chdGame);

			// as before (No): each folder in it a game of its own
			List<org.dbgl.model.repository.GameFilesRepository.GameDirEntry> each = org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(game, List.of(), List.of(), List.of(), null, null,
				List.of(learned), x -> "own", false);
			assertTrue(each.size() >= 2);

			// as one game (Yes): the folder itself, Windows starting the learned game from its CD
			List<org.dbgl.model.repository.GameFilesRepository.GameDirEntry> one = org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(game, List.of(), List.of(), List.of(), null, null,
				List.of(learned), x -> "own", true);
			assertEquals(1, one.size());
			assertEquals(game, one.get(0).dir_);
			assertEquals("Ein Spiel auf CD", one.get(0).webProfile_.getTitle());
			assertEquals("WIN.COM", one.get(0).getMain().getName());
			assertEquals("D:\\CDGAME.EXE", one.get(0).params_);
			assertEquals(iso, one.get(0).cdImage_);
			// one game without a learned one: Windows in it as the start program, the title from the folder
			one = org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(game, List.of(), List.of(), List.of(), null, null, List.of(), x -> "own", true);
			assertEquals(1, one.size());
			assertEquals(game, one.get(0).dir_);
			assertEquals("WIN.COM", one.get(0).getMain().getName());

			// of several found in it, a learned one wins over others (a program of the sound card recognized by the database)
			org.dbgl.model.repository.GameFilesRepository.GameDirEntry other = new org.dbgl.model.repository.GameFilesRepository.GameDirEntry(sb, java.util.Optional.of(new File(sb, "DIAGNOSE.EXE")),
				java.util.Optional.empty(), List.of(), new org.dbgl.model.WebProfile(), 90, "database");
			org.dbgl.model.repository.GameFilesRepository.GameDirEntry fromCd = org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(game, List.of(), List.of(), List.of(), null, null,
				List.of(learned), x -> "own", true).get(0);
			List<org.dbgl.model.repository.GameFilesRepository.GameDirEntry> merged = org.dbgl.gui.dialog.wizard.ImportDirDialog.asOneGame(new java.util.ArrayList<>(List.of(other, fromCd)), game);
			assertEquals(1, merged.size());
			assertEquals(game, merged.get(0).dir_);
			assertEquals("WIN.COM", merged.get(0).getMain().getName());
			assertEquals(iso, merged.get(0).cdImage_);
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(base);
		}
	}

	/** alpha 55: settings.conf moves into the folder config; older versions keep working as far as they can */
	@Test
	public void testSettingsIntoConfig() throws Exception {
		File base = Files.createTempDirectory("dbgl-set-").toFile();
		try {
			File top = new File(base, "settings.conf"), inConfig = new File(new File(base, "config"), "settings.conf");
			// the first start of alpha 55: moved, nothing left at the top
			Files.writeString(top.toPath(), "[gui]\nold=1\n");
			SettingsService.Placement p = SettingsService.place(top, inConfig, ".", false, "X");
			assertEquals(inConfig, p.file());
			assertNull(p.olderRenamed());
			assertTrue(inConfig.isFile() && !top.isFile());
			assertTrue(p.moved()); // told once, with what it means for older versions
			assertEquals("[gui]\nold=1\n", Files.readString(inConfig.toPath()));
			// the next start: as it is
			p = SettingsService.place(top, inConfig, ".", false, "X");
			assertEquals(inConfig, p.file());
			assertNull(p.olderRenamed());
			assertFalse(p.moved());
			// an older version ran meanwhile and wrote its defaults at the top: the one in config stays, the other is renamed
			Files.writeString(top.toPath(), "[gui]\ndefaults=1\n");
			p = SettingsService.place(top, inConfig, ".", false, "20261130-120000");
			assertEquals(inConfig, p.file());
			assertEquals(new File(base, "settings.conf.older-version-20261130-120000"), p.olderRenamed());
			assertFalse(top.isFile());
			assertEquals("[gui]\nold=1\n", Files.readString(inConfig.toPath()));
			// with the copy for older versions: the one at the top is that copy and stays
			Files.writeString(top.toPath(), "[gui]\nold=1\n");
			p = SettingsService.place(top, inConfig, ".", true, "Y");
			assertEquals(inConfig, p.file());
			assertNull(p.olderRenamed());
			assertTrue(top.isFile());
			// the first start with the copy wanted (set in the old file): copied, the old one stays for the older versions
			Files.delete(inConfig.toPath());
			p = SettingsService.place(top, inConfig, ".", true, "Y");
			assertEquals(inConfig, p.file());
			assertTrue(top.isFile() && inConfig.isFile());
			// the data in another folder: settings.conf says where, it stays at the top
			Files.delete(inConfig.toPath());
			p = SettingsService.place(top, inConfig, "D:\\DBGL-Daten", false, "Z");
			assertEquals(top, p.file());
			assertTrue(top.isFile() && !inConfig.isFile());
			// a new installation (no settings yet, data as by default): into config from the start
			Files.delete(top.toPath());
			p = SettingsService.place(top, inConfig, ".", false, "Z");
			assertEquals(inConfig, p.file());
			assertFalse(inConfig.isFile()); // written when saved
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(base);
		}
	}

	/** a CD image (ISO 9660) with one file in its root folder, for the tests */
	static void writeIso(File iso, String name, byte[] data) throws IOException {
		final int S = 2048;
		byte[] img = new byte[S * 20];
		java.util.function.BiConsumer<Integer, long[]> both32 = (at, v) -> {
			for (int i = 0; i < 4; i++) {
				img[at + i] = (byte)(v[0] >> (8 * i));
				img[at + 7 - i] = (byte)(v[0] >> (8 * i));
			}
		};
		// a directory record at "at": extent, size, flags, name
		java.util.function.Function<Object[], Integer> record = r -> {
			int at = (Integer)r[0];
			byte[] id = (byte[])r[4];
			int len = 33 + id.length + ((id.length % 2 == 0) ? 1: 0);
			img[at] = (byte)len;
			both32.accept(at + 2, new long[] {(Integer)r[1]});
			both32.accept(at + 10, new long[] {(Integer)r[2]});
			img[at + 25] = (byte)(int)(Integer)r[3];
			img[at + 28] = 1;
			img[at + 31] = 1;
			img[at + 32] = (byte)id.length;
			System.arraycopy(id, 0, img, at + 33, id.length);
			return len;
		};
		int pvd = 16 * S;
		img[pvd] = 1;
		System.arraycopy("CD001".getBytes(StandardCharsets.US_ASCII), 0, img, pvd + 1, 5);
		img[pvd + 6] = 1;
		both32.accept(pvd + 80, new long[] {20});
		img[pvd + 128] = 0;
		img[pvd + 129] = 8; // 2048, little endian
		img[pvd + 130] = 8;
		img[pvd + 131] = 0; // big endian
		record.apply(new Object[] {pvd + 156, 18, S, 2, new byte[] {0}});
		img[17 * S] = (byte)255;
		System.arraycopy("CD001".getBytes(StandardCharsets.US_ASCII), 0, img, 17 * S + 1, 5);
		img[17 * S + 6] = 1;
		int at = 18 * S;
		at += record.apply(new Object[] {at, 18, S, 2, new byte[] {0}});
		at += record.apply(new Object[] {at, 18, S, 2, new byte[] {1}});
		record.apply(new Object[] {at, 19, data.length, 0, (name + ";1").getBytes(StandardCharsets.US_ASCII)});
		System.arraycopy(data, 0, img, 19 * S, data.length);
		Files.write(iso.toPath(), img);
	}

	/** alpha 55: a game of Windows 3.x on its CD ("WIN D:\CONGO.EXE", D: an image): learned from the image, imported with it */
	@Test
	public void testKnownWindowsGameOnCd() throws Exception {
		// a folder of its own for the search, with its full path (Windows on GitHub: the temp folder is C:\Users\RUNNER~1\...,
		// the import gives the full path of the game folders)
		File base = Files.createTempDirectory("dbgl-kwcd-").toFile().getCanonicalFile();
		File root = new File(base, "GAME");
		root.mkdirs();
		try {
			File win = new File(root, "WINDOWS"), cd = new File(root, "CD");
			win.mkdirs();
			cd.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ dos program".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n", StandardCharsets.ISO_8859_1);
			byte[] game = "MZ a game of windows on its cd".getBytes(StandardCharsets.ISO_8859_1);
			File iso = new File(cd, "game.iso");
			writeIso(iso, "CDGAME.EXE", game);
			String md5 = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("MD5").digest(game));
			assertEquals(md5, org.dbgl.util.OwnKnownGames.md5InCdImage(iso, "\\CDGAME.EXE"));
			assertEquals(md5, org.dbgl.util.OwnKnownGames.md5InCdImage(iso, "cdgame.exe")); // any case
			assertNull(org.dbgl.util.OwnKnownGames.md5InCdImage(iso, "OTHER.EXE"));

			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create((org.dbgl.model.aggregate.DosboxVersion)null, (org.dbgl.model.aggregate.Template)null);
			p.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + root.getPath() + "\"\nimgmount D \"" + iso.getPath() + "\" -t iso\nC:\ncd \\WINDOWS\nWIN.COM D:\\CDGAME.EXE\nexit\n",
				new File("game.conf"));
			p.setTitle("Ein Spiel auf CD");
			org.dbgl.util.OwnKnownGames.Entry learned = org.dbgl.util.OwnKnownGames.fromProfile(p);
			assertNotNull(learned);
			assertEquals("CDGAME.EXE", learned.main().name());
			assertEquals(md5, learned.main().md5());
			assertTrue(learned.main().windows() && learned.main().cd());
			File f = new File(root, "known.json");
			org.dbgl.util.OwnKnownGames.save(f, List.of(learned));
			assertTrue(org.dbgl.util.OwnKnownGames.load(f).get(0).main().cd());
			// the same with the image mounted as DOSBox Staging 0.83 does it, and own lines before WIN (drivers of the sound card)
			org.dbgl.model.aggregate.Profile st = org.dbgl.model.factory.ProfileFactory.create((org.dbgl.model.aggregate.DosboxVersion)null, (org.dbgl.model.aggregate.Template)null);
			st.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\n@ECHO OFF\nkeyb.com gr 850\nmount C \"" + root.getPath() + "\"\nmount D \"" + iso.getPath()
					+ "\" -t cdrom\nC:\ncd \\WINDOWS\nSET PATH=Z:\\;C:\\;C:\\WINDOWS;\nSET BLASTER=A220 I7 D1 H5 P330 T6\nC:\\SB16\\DIAGNOSE /S\nWIN.COM D:\\CDGAME.EXE\nexit\n", new File("game.conf"));
			st.setTitle("Ein Spiel auf CD");
			org.dbgl.util.OwnKnownGames.Entry learnedSt = org.dbgl.util.OwnKnownGames.fromProfile(st);
			assertNotNull(learnedSt);
			assertTrue(learnedSt.main().cd());
			assertEquals(md5, learnedSt.main().md5());

			// found again on the image of the folder, and imported as WIN.COM with the image as D:
			org.dbgl.util.OwnKnownGames.OnCd found = org.dbgl.util.OwnKnownGames.findOnCd(root, List.of(learned));
			assertNotNull(found);
			assertEquals(iso, found.image());
			org.dbgl.model.repository.GameFilesRepository.GameDirEntry e = org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(base, List.of(), List.of(), List.of(), null, null,
				List.of(learned), x -> "own").stream().filter(g -> g.dir_.equals(root)).findFirst().orElse(null);
			assertNotNull(e);
			assertEquals("Ein Spiel auf CD", e.webProfile_.getTitle());
			assertEquals("WIN.COM", e.getMain().getName());
			assertEquals("D:\\CDGAME.EXE", e.params_);
			assertEquals(iso, e.cdImage_);

			// TEST a55-2: WIN alone, the game from "run=" of WIN.INI, or from the startup group of the Program Manager
			org.dbgl.model.aggregate.Profile alone = org.dbgl.model.factory.ProfileFactory.create((org.dbgl.model.aggregate.DosboxVersion)null, (org.dbgl.model.aggregate.Template)null);
			alone.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + root.getPath() + "\"\nmount D \"" + iso.getPath() + "\" -t cdrom\nC:\ncd \\WINDOWS\nWIN.COM\nexit\n",
				new File("game.conf"));
			alone.setTitle("Ein Spiel auf CD");
			assertNull(org.dbgl.util.OwnKnownGames.fromProfile(alone)); // Windows starts nothing of its own yet
			File winIni = new File(win, "WIN.INI");
			Files.writeString(winIni.toPath(), "[windows]\r\nrun=D:\\CDGAME.EXE\r\n", StandardCharsets.ISO_8859_1);
			org.dbgl.util.OwnKnownGames.Entry byRun = org.dbgl.util.OwnKnownGames.fromProfile(alone);
			assertNotNull(byRun);
			assertTrue(byRun.main().cd() && md5.equals(byRun.main().md5()));
			Files.delete(winIni.toPath());
			File progman = new File(win, "PROGMAN.INI");
			Files.writeString(progman.toPath(), "[Groups]\r\nGroup1=C:\\WINDOWS\\AUTOSTRT.GRP\r\n", StandardCharsets.ISO_8859_1);
			Files.write(new File(win, "AUTOSTRT.GRP").toPath(), group("Autostart", new String[][] {{"Ein Spiel", "D:\\CDGAME.EXE"}}));
			org.dbgl.util.OwnKnownGames.Entry byStartup = org.dbgl.util.OwnKnownGames.fromProfile(alone);
			assertNotNull(byStartup);
			assertTrue(byStartup.main().cd() && md5.equals(byStartup.main().md5()));
			// imported: Windows starts it by itself, so WIN gets nothing (else it ran twice), the image is still D:
			e = org.dbgl.gui.dialog.wizard.ImportDirDialog.unrecognizedFolders(base, List.of(), List.of(), List.of(), null, null, List.of(learned), x -> "own").stream().filter(
				g -> g.dir_.equals(root)).findFirst().orElse(null);
			assertNotNull(e);
			assertEquals("", e.params_);
			assertEquals(iso, e.cdImage_);
			Files.delete(progman.toPath());

			// TEST a55-2: the image of the CD for DOSBox Staging 0.83 and newer as "mount D ... -t cdrom", for others as imgmount
			File stagingDir = new File(root, "staging");
			stagingDir.mkdirs();
			Files.writeString(new File(stagingDir, "dosbox.conf").toPath(), "# This is the configuration file for DOSBox Staging (0.83.0).\n[dosbox]\nmemsize = 16\n[autoexec]\n");
			org.dbgl.model.aggregate.DosboxVersion staging = DosboxVersionFactory.create("DOSBox Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, false, false, null,
				stagingDir.getPath(), "", "", new File(stagingDir, "dosbox.conf").getPath());
			staging.resetAndLoadConfiguration();
			org.dbgl.model.aggregate.Profile imported = org.dbgl.model.factory.ProfileFactory.create(staging, (org.dbgl.model.aggregate.Template)null);
			imported.getConfiguration().getAutoexec().addMount("imgmount D \"" + iso.getPath() + "\" -t iso");
			imported.adaptImageMountsToDosbox();
			String mount = String.join("|", imported.getMountStringsForUI());
			assertTrue(mount, mount.startsWith("mount D ") && mount.contains("-t cdrom"));
			// another checksum on the CD: not this game
			writeIso(iso, "CDGAME.EXE", "MZ another one".getBytes(StandardCharsets.ISO_8859_1));
			assertNull(org.dbgl.util.OwnKnownGames.findOnCd(root, List.of(learned)));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(base);
		}
	}

	/** alpha 54: the INI files of Windows 3.x edited in DBGL: bytes as they were, line ends kept, the file before next to it */
	@Test
	public void testWin3IniWrite() throws Exception {
		File dir = Files.createTempDirectory("dbgl-win3ini-").toFile();
		try {
			File ini = new File(dir, "WIN.INI");
			Files.write(ini.toPath(), "[windows]\r\nrun=D:\\congo.exe\r\n[Sounds]\r\nSystemStart=xylophon.wav, Windows-Start\r\nSchl\u00fcssel=\u00e4\r\n".getBytes(StandardCharsets.ISO_8859_1));
			String text = org.dbgl.gui.dialog.Win3IniDialog.read(ini).replace("\r\n", "\n").replace("xylophon.wav", "(Kein)");
			File backup = org.dbgl.gui.dialog.Win3IniDialog.write(ini, text);
			assertEquals("WIN.INI.dbgl-bak", backup.getName());
			assertTrue(new String(Files.readAllBytes(backup.toPath()), StandardCharsets.ISO_8859_1).contains("xylophon.wav"));
			assertEquals("[windows]\r\nrun=D:\\congo.exe\r\n[Sounds]\r\nSystemStart=(Kein), Windows-Start\r\nSchl\u00fcssel=\u00e4\r\n", new String(Files.readAllBytes(ini.toPath()), StandardCharsets.ISO_8859_1));
			assertEquals(List.of("WIN.INI"), org.dbgl.gui.dialog.Win3IniDialog.filesIn(dir));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 54: the preview of the configuration file before saving: what goes and what comes, nothing when only empty lines differ */
	@Test
	public void testConfPreviewLines() {
		List<String> lines = org.dbgl.gui.dialog.EditSingleProfileDialog.confPreviewLines("[cpu]\ncycles=max\n[autoexec]\nmount c .\nC\nwin.com\n",
			"[cpu]\ncycles=max\n[autoexec]\nmount c .\nwin.com\n");
		assertTrue(lines.toString(), lines.contains("- C") && lines.contains("[autoexec]") && lines.stream().noneMatch(l -> l.startsWith("+ ")));
		assertTrue(org.dbgl.gui.dialog.EditSingleProfileDialog.confPreviewLines("[cpu]\ncycles=max\n", "[cpu]\n\ncycles=max\n").isEmpty());
		// the programs before and after DOSBox (kept in the database): told under their heading when they change
		List<org.dbgl.model.NativeCommand> before = new java.util.ArrayList<>();
		org.dbgl.model.NativeCommand.insertDosboxCommand(before);
		List<org.dbgl.model.NativeCommand> after = new java.util.ArrayList<>(before);
		after.add(0, new org.dbgl.model.NativeCommand("tool.exe", "/x", ".", false, 0));
		List<String> nat = org.dbgl.gui.dialog.EditSingleProfileDialog.nativeCommandLines(before, after, "Programs");
		assertEquals("[Programs]", nat.get(0));
		assertTrue(nat.toString(), nat.stream().anyMatch(l -> l.startsWith("+ ") && l.contains("tool.exe /x")));
		assertTrue(org.dbgl.gui.dialog.EditSingleProfileDialog.nativeCommandLines(before, new java.util.ArrayList<>(before), "Programs").isEmpty());
	}

	@Test
	public void testWin3x() throws Exception {
		File root = Files.createTempDirectory("dbgl-win3-").toFile();
		try {
			File win = new File(root, "WINDOWS"), game = new File(root, "GAME");
			win.mkdirs();
			game.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), "MZ dos program".getBytes(StandardCharsets.ISO_8859_1));
			Files.write(new File(game, "GAME.EXE").toPath(), "MZ".getBytes(StandardCharsets.ISO_8859_1));
			Files.writeString(new File(win, "system.ini").toPath(), "[boot]\r\ndisplay.drv=s3vsnd.drv\r\nshell=progman.exe\r\n[drivers]\r\nWave=sb16snd.drv\r\n[sndblst.drv]\r\nPort=220\r\nInt=5\r\nDmaChannel=1\r\nHDmaChannel=5\r\n",
				StandardCharsets.ISO_8859_1);
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nload=\r\nrun=C:\\game\\game.exe\r\n", StandardCharsets.ISO_8859_1);
			org.dbgl.util.Win3x.Install in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			assertNotNull(in);
			assertNull(org.dbgl.util.Win3x.of(new File(game, "GAME.EXE"))); // no start of Windows
			assertEquals(List.of("C:\\game\\game.exe"), org.dbgl.util.Win3x.started(in, ""));
			assertEquals(List.of("C:\\GAME\\GAME.EXE", "C:\\game\\game.exe"), org.dbgl.util.Win3x.started(in, "C:\\GAME\\GAME.EXE /s"));
			assertEquals(List.of("C:\\game\\game.exe"), org.dbgl.util.Win3x.started(in, "/3")); // a switch of WIN.COM, no program
			List<org.dbgl.model.conf.mount.Mount> mounts = List.of(org.dbgl.model.factory.MountFactory.create("mount C \"" + root.getPath() + "\""));
			assertEquals(new File(game, "GAME.EXE").getCanonicalFile(), org.dbgl.util.Win3x.resolve("C:\\game\\game", win, mounts).getCanonicalFile());
			assertNull(org.dbgl.util.Win3x.resolve("D:\\GAME\\GAME.EXE", win, mounts));
			assertEquals(java.util.Map.of("sbbase", "220", "irq", "5", "dma", "1", "hdma", "5"), org.dbgl.util.Win3x.sound(in));

			Configuration applies = new Configuration();
			applies.setValue("dosbox", "machine", "svga_et4000");
			applies.setValue("sblaster", "sbtype", "sb16");
			applies.setValue("sblaster", "sbbase", "220");
			applies.setValue("sblaster", "irq", "7");
			applies.setValue("sblaster", "dma", "1");
			applies.setValue("sblaster", "hdma", "5");
			List<org.dbgl.util.ProfileChecks.Problem> found = new java.util.ArrayList<>();
			org.dbgl.util.Win3x.check(in, "", applies, mounts, found);
			assertEquals(List.of("win3start", "win3sound", "win3display"), found.stream().map(org.dbgl.util.ProfileChecks.Problem::key).toList());
			org.junit.Assert.assertArrayEquals(new Object[] {"[sblaster] irq", "5", "7"}, found.get(1).args());
			applies.setValue("dosbox", "machine", "svga_s3");
			applies.setValue("sblaster", "irq", "5");
			found.clear();
			org.dbgl.util.Win3x.check(in, "C:\\NOTHERE.EXE", applies, mounts, found);
			assertEquals(List.of("win3start", "win3startmissing"), found.stream().map(org.dbgl.util.ProfileChecks.Problem::key).toList());
			// started by own lines of the autoexec, as many profiles do it ("C:", "cd \\WINDOWS", "win")
			assertEquals(win.getCanonicalFile(), org.dbgl.util.Win3x.fromAutoexec(List.of("@echo off", "C:", "cd \\WINDOWS", "SET TEMP=C:\\TEMP", "win"), mounts, null).install().dir().getCanonicalFile());
			assertEquals(win.getCanonicalFile(), org.dbgl.util.Win3x.fromAutoexec(List.of("cls", "win /3"), mounts, win).install().dir().getCanonicalFile()); // where DBGL left it
			assertEquals("/3", org.dbgl.util.Win3x.fromAutoexec(List.of("C:\\WINDOWS\\WIN.COM /3"), mounts, null).params());
			assertNull(org.dbgl.util.Win3x.fromAutoexec(List.of("C:", "cd \\GAME", "win"), mounts, null)); // no Windows there
			assertNull(org.dbgl.util.Win3x.fromAutoexec(List.of("winmine"), mounts, win));

			// a profile for a program of Windows: the line that starts Windows starts it right away
			assertEquals("[sdl]\r\nwin=x\r\n[autoexec]\r\nC:\r\ncd \\WINDOWS\r\n@win C:\\GAME\\GAME.EXE\r\nexit", org.dbgl.util.Win3x.withProgram(
				"[sdl]\r\nwin=x\r\n[autoexec]\r\nC:\r\ncd \\WINDOWS\r\n@win\r\nexit", "C:\\GAME\\GAME.EXE"));
			assertEquals("[autoexec]\nC:\\WINDOWS\\WIN.COM C:\\GAME\\GAME.EXE\n", org.dbgl.util.Win3x.withProgram("[autoexec]\nC:\\WINDOWS\\WIN.COM /3\n", "C:\\GAME\\GAME.EXE"));
			assertNull(org.dbgl.util.Win3x.withProgram("[autoexec]\nwinmine\n", "C:\\GAME\\GAME.EXE"));

			// the groups of the Program Manager: a group file of Windows 3.1 ("PMCC") with two items
			Files.writeString(new File(win, "PROGMAN.INI").toPath(), "[Groups]\r\nGroup1=C:\\WINDOWS\\GAMES.GRP\r\n;Group2=C:\\WINDOWS\\OLD.GRP\r\n", StandardCharsets.ISO_8859_1);
			Files.write(new File(win, "GAMES.GRP").toPath(), group("Games", new String[][] {{"My Game", "C:\\GAME\\GAME.EXE /x"}, {"Clock", "CLOCK.EXE"}, {"Gone", "C:\\OLD\\OLD.EXE"}}));
			List<org.dbgl.util.Win3x.GroupItem> items = org.dbgl.util.Win3x.groups(in, mounts);
			assertEquals(3, items.size());
			assertEquals("Games", items.get(0).group());
			assertEquals("C:\\GAME\\GAME.EXE", items.get(0).program());
			found.clear();
			applies.setValue("sblaster", "sbtype", "sb16");
			org.dbgl.util.Win3x.check(in, "", applies, mounts, found);
			assertEquals(List.of("win3start", "win3programs", "win3itemsgone"), found.stream().map(org.dbgl.util.ProfileChecks.Problem::key).toList());
			assertEquals("My Game (C:\\GAME\\GAME.EXE)", found.get(1).args()[0]);
			assertEquals("Gone (C:\\OLD\\OLD.EXE)", found.get(2).args()[0]);

			applies.setValue("sblaster", "sbtype", "none");
			found.clear();
			org.dbgl.util.Win3x.check(in, "", applies, mounts, found);
			org.junit.Assert.assertArrayEquals(new Object[] {"[sblaster] sbtype", "sb16", "none"}, found.stream().filter(x -> x.key().equals("win3nosound")).findFirst().get().args());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(root);
		}
	}

	@Test
	public void testFitIntoColumn() throws Exception {
		StringBuilder pubs = new StringBuilder();
		for (int i = 1; pubs.length() < 400; i++)
			pubs.append(i > 1 ? ", " : "").append("Publisher Number ").append(i).append(" Inc.");
		String fit = org.dbgl.model.repository.TitledEntityRepository.fit(pubs.toString());
		assertTrue(fit.length() <= 256);
		assertTrue(fit, fit.endsWith(" Inc....") && pubs.toString().startsWith(fit.substring(0, fit.length() - 3)));
		assertEquals("id Software", org.dbgl.model.repository.TitledEntityRepository.fit("id Software"));
		assertNull(org.dbgl.model.repository.TitledEntityRepository.fit(null));
		assertEquals(256, org.dbgl.model.repository.TitledEntityRepository.fit("x".repeat(300)).length());
		// alpha 53, as in beta 18 (remax): paths and parameters cut at the width of their column, without "..."
		assertEquals("C:\\" + "d".repeat(253), org.dbgl.model.repository.TitledEntityRepository.cut("C:\\" + "d".repeat(300)));
		assertEquals("SETUP.EXE", org.dbgl.model.repository.TitledEntityRepository.cut("SETUP.EXE"));
		assertNull(org.dbgl.model.repository.TitledEntityRepository.cut(null));
		// the code: every path and parameter of profiles, templates and DOSBox versions goes through it, links and filters do not
		String repo = Files.readString(new File(DATA_DIR).toPath().resolve("../../model/repository/ProfileRepository.java").normalize());
		assertTrue(repo.contains("cut(profile.getSetupString())") && repo.contains("cut(profile.getAltExeParams()[i])") && repo.contains("cut(cmd.getCwd().getPath())"));
		assertFalse(repo.contains("cut(profile.getLinks()[i].getDestination())")); // links hold 2048 since database 0.103
		String dbv = Files.readString(new File(DATA_DIR).toPath().resolve("../../model/repository/DosboxVersionRepository.java").normalize());
		assertEquals(12, dbv.split("TitledEntityRepository.cut\\(", -1).length - 1);
		assertFalse(Files.readString(new File(DATA_DIR).toPath().resolve("../../model/repository/FilterRepository.java").normalize()).contains("cut(filter.getFilter())")); // LONGVARCHAR
		// a network share whose computer has "_" in its name: commons-io gave null, DBGL showed "null" (reported on Vogons)
		assertEquals("\\\\nas_box\\games\\x.iso", org.dbgl.util.FilesUtils.concat("C:\\dosroot", "\\\\nas_box\\games\\x.iso"));
		// as before (commons-io writes it with the separator of the system: \\nas\games on Windows, //nas/games elsewhere)
		assertEquals("//nas/games/x.iso", org.dbgl.util.FilesUtils.concat("C:\\dosroot", "\\\\nas\\games\\x.iso").replace('\\', '/'));
	}

	/** alpha 52: the changelog in the update window from the version running on; the exported table; the TV background readable */
	@Test
	public void testChangelogSinceAndListTable() {
		String log = "DBGL Extended Edition - changes\n================\n\nIntro.\n\n0.101 alpha 53 (2026-12-01)\n---------------------------\nNew\n- c\n\n"
				+ "0.101 alpha 52 (2026-11-21)\n---------------------------\nNew\n- b\n\n0.101 alpha 51 (2026-11-18)\n---------------------------\nNew\n- a\n";
		String since = org.dbgl.util.EditionUpdateChecker.newerPart(log, "0.101alpha51");
		assertTrue(since, since.contains("alpha 53") && since.contains("alpha 52") && !since.contains("alpha 51") && since.startsWith("DBGL Extended Edition"));
		assertFalse(org.dbgl.util.EditionUpdateChecker.newerPart(log, "0.101alpha52").contains("alpha 52"));
		assertNull(org.dbgl.util.EditionUpdateChecker.newerPart(log, "0.101alpha53"));
		assertNull(org.dbgl.util.EditionUpdateChecker.changelogUrl("v0.101-alpha52/../x", "de"));
		assertTrue(org.dbgl.util.EditionUpdateChecker.changelogUrl("v0.101-alpha52", "de").endsWith("/v0.101-alpha52/CHANGELOG-de.txt"));
		assertTrue(org.dbgl.util.EditionUpdateChecker.changelogUrl("v0.101-alpha52", "fr").endsWith("/CHANGELOG-en.txt"));
		// alpha 55: the version as the update check gives it (as shown): the tag of the release again
		assertEquals("v0.101-alpha54", org.dbgl.util.EditionUpdateChecker.tagOf("0.101 alpha 54"));
		assertEquals("v0.101-alpha54", org.dbgl.util.EditionUpdateChecker.tagOf(org.dbgl.util.EditionUpdateChecker.readable("v0.101-alpha54")));
		assertEquals("v0.101-alpha54", org.dbgl.util.EditionUpdateChecker.tagOf("v0.101-alpha54"));
		assertTrue(org.dbgl.util.EditionUpdateChecker.changelogUrl("0.101 alpha 54", "de").endsWith("/v0.101-alpha54/CHANGELOG-de.txt"));
		assertNull(org.dbgl.util.EditionUpdateChecker.changelogUrl("0.101 alpha 54/../x", "de"));

		java.util.List<org.dbgl.gui.dialog.DocumentDialog.Block> blocks = org.dbgl.gui.dialog.DocumentDialog.blocks(log);
		assertEquals(2, org.dbgl.gui.dialog.DocumentDialog.firstSections(blocks, 2).stream().filter(b -> b.kind() == org.dbgl.gui.dialog.DocumentDialog.Kind.SECTION).count());
		assertEquals(blocks.size(), org.dbgl.gui.dialog.DocumentDialog.firstSections(blocks, 3).size());

		String csv = org.dbgl.util.ListTable.csv(java.util.Locale.GERMANY, java.util.List.of("Titel", "Setup"), java.util.List.of(java.util.List.of("Monkey; Island \"2\"", "Ja")));
		assertEquals("﻿Titel;Setup\r\n\"Monkey; Island \"\"2\"\"\";Ja\r\n", csv);
		assertTrue(org.dbgl.util.ListTable.csv(java.util.Locale.US, java.util.List.of("a", "b"), java.util.List.of()).startsWith("﻿a,b"));
		String html = org.dbgl.util.ListTable.html("DBGL", "today", java.util.List.of("Title"), java.util.List.of(java.util.List.of("<b>&</b>")));
		assertTrue(html.contains("<td>&lt;b&gt;&amp;&lt;/b&gt;</td>"));
		String txt = org.dbgl.util.ListTable.txt("DBGL", "today", java.util.List.of("Title", "Year"), java.util.List.of(java.util.List.of("Doom", "1993"), java.util.List.of("x".repeat(80), "")));
		String[] lines = txt.split("\r\n");
		assertEquals("Title" + " ".repeat(55) + "  Year", lines[3]);
		assertEquals("-".repeat(60) + "  ----", lines[4]);
		assertEquals("Doom" + " ".repeat(56) + "  1993", lines[5]);
		assertEquals("x".repeat(57) + "...", lines[6]); // cut, no spaces at the end

		org.eclipse.swt.graphics.RGB white = org.dbgl.gui.tv.TvMode.readable(new org.eclipse.swt.graphics.RGB(255, 255, 255));
		assertTrue(white.red <= 72 && white.red == white.green);
		assertEquals(new org.eclipse.swt.graphics.RGB(18, 18, 20), org.dbgl.gui.tv.TvMode.readable(new org.eclipse.swt.graphics.RGB(18, 18, 20)));
		assertTrue(org.dbgl.gui.dialog.ScummvmDialog.naturalCompare("Indy 2", "Indy 10") < 0);
		assertTrue(org.dbgl.gui.dialog.ScummvmDialog.naturalCompare("b", "A") > 0);
	}

	/** alpha 52: Java along with the update: what Adoptium offers, the version of a Java folder, unpacking the archive for Linux safely */
	@Test
	public void testJavaRuntime() throws Exception {
		String json = "[{\"binary\":{\"architecture\":\"x64\",\"image_type\":\"jre\",\"os\":\"windows\",\"package\":{\"checksum\":\"" + "ab".repeat(32)
				+ "\",\"link\":\"https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.9%2B10/OpenJDK21U-jre_x64_windows_hotspot_21.0.9_10.zip\","
				+ "\"name\":\"OpenJDK21U-jre_x64_windows_hotspot_21.0.9_10.zip\",\"size\":48123456}},\"release_name\":\"jdk-21.0.9+10\",\"vendor\":\"eclipse\","
				+ "\"version\":{\"major\":21,\"openjdk_version\":\"21.0.9+10-LTS\",\"semver\":\"21.0.9+10.0.LTS\"}}]";
		org.dbgl.util.JavaRuntime.Offer offer = org.dbgl.util.JavaRuntime.parse(json);
		assertEquals("21.0.9+10-LTS", offer.version());
		assertEquals("ab".repeat(32), offer.sha256());
		assertEquals(48123456L, offer.size());
		assertTrue(offer.name().endsWith(".zip"));
		try {
			org.dbgl.util.JavaRuntime.parse(json.replace("https://", "http://")); // only over https
			fail();
		} catch (IOException e) {
			// fine
		}
		String other = "[{\"binaries\":[{\"package\":{\"checksum\":\"" + "cd".repeat(32) + "\",\"link\":\"https://example.org/OpenJDK21U-jre_x64_linux_hotspot_21.0.9_10.tar.gz\",\"name\":\"OpenJDK21U-jre_x64_linux_hotspot_21.0.9_10.tar.gz\",\"size\":1}}],\"version_data\":{\"openjdk_version\":\"21.0.9+10-LTS\"}}]";
		assertEquals("21.0.9+10-LTS", org.dbgl.util.JavaRuntime.parse(other).version()); // the shape of the other lists of the API
		assertTrue(org.dbgl.util.JavaRuntime.newer("21.0.9+10-LTS", "21.0.5+11-LTS"));
		assertFalse(org.dbgl.util.JavaRuntime.newer("21.0.9+10-LTS", "21.0.9+10-LTS"));
		assertFalse(org.dbgl.util.JavaRuntime.newer("21.0.5+11-LTS", "21.0.9+10-LTS"));
		assertTrue(org.dbgl.util.JavaRuntime.newer("21.0.9+10-LTS", null));

		File dir = Files.createTempDirectory("dbgl-jre-").toFile();
		java.util.List<String> names = org.dbgl.util.JavaRuntime.untar(new File(DATA_DIR, "jre-test.tar.gz"), dir);
		if (org.dbgl.util.SystemUtils.IS_WINDOWS) // the test archive is the Java for Linux (bin/java); on Windows DBGL looks for bin\java.exe
			Files.write(new File(dir, "jdk-21.0.9+10-jre/bin/java.exe").toPath(), new byte[] {0});
		assertTrue(names.toString(), names.contains("jdk-21.0.9+10-jre/lib/" + "a".repeat(120) + ".txt")); // a name longer than 100 characters
		File home = org.dbgl.util.JavaRuntime.homeIn(dir);
		assertEquals(new File(dir, "jdk-21.0.9+10-jre").getCanonicalFile(), home.getCanonicalFile());
		assertEquals("21.0.9+10-LTS", org.dbgl.util.JavaRuntime.versionIn(home));
		assertNull(org.dbgl.util.JavaRuntime.versionIn(dir));
		if (!org.dbgl.util.SystemUtils.IS_WINDOWS) {
			assertTrue(new File(home, "bin/java").canExecute());
			assertTrue(Files.isSymbolicLink(new File(home, "legal/release-link").toPath()));
		}
		assertFalse(Files.exists(new File(home, "legal/outside").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)); // a link out of the folder: left out
		File evil = Files.createTempDirectory("dbgl-jre-evil-").toFile();
		try {
			org.dbgl.util.JavaRuntime.untar(new File(DATA_DIR, "jre-evil.tar.gz"), new File(evil, "in"));
			fail();
		} catch (IOException e) {
			assertFalse(new File(evil, "evil.txt").exists());
		}
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
		org.apache.commons.io.FileUtils.deleteDirectory(evil);
	}

	/** a DOS program (only the MZ header) or a Windows program (its stub says so, then the PE header) for the tests */
	private static byte[] program(boolean windows) {
		byte[] b = new byte[2048];
		b[0] = 'M';
		b[1] = 'Z';
		b[2] = 0; // last page full
		b[4] = 4; // 4 pages of 512 bytes
		b[8] = 4; // header: 4 paragraphs
		if (windows) {
			b[0x3C] = (byte)0x80;
			byte[] stub = "This program cannot be run in DOS mode.".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
			System.arraycopy(stub, 0, b, 0x40, stub.length);
			b[0x80] = 'P';
			b[0x81] = 'E';
		}
		return b;
	}

	/** alpha 52: the game folders no profile uses: the start file guessed, the setup found, linked, Windows and GOG folders left out */
	@Test
	public void testUnlinkedGames() throws Exception {
		File root = Files.createTempDirectory("dbgl-unlinked-").toFile();
		new File(root, "Doom").mkdirs();
		Files.write(new File(root, "Doom/SETUP.EXE").toPath(), program(false));
		Files.write(new File(root, "Doom/DOS4GW.EXE").toPath(), program(false));
		Files.write(new File(root, "Doom/DOOM.EXE").toPath(), program(false));
		Files.write(new File(root, "Doom/dosbox.conf").toPath(), "[cpu]\r\ncycles=fixed 20000\r\n[autoexec]\r\nmount c .\r\nc:\r\ndoom\r\n".getBytes());
		new File(root, "keen_4/KEEN4").mkdirs();
		Files.write(new File(root, "keen_4/KEEN4/KEEN4E.EXE").toPath(), program(false));
		Files.write(new File(root, "keen_4/KEEN4/UNINST.EXE").toPath(), program(false));
		new File(root, "WinGame").mkdirs();
		Files.write(new File(root, "WinGame/GAME.EXE").toPath(), program(true));
		new File(root, "GogGame/DOSBOX").mkdirs();
		Files.write(new File(root, "GogGame/goggame-1207658.info").toPath(), "{}".getBytes());
		Files.write(new File(root, "GogGame/GAME.EXE").toPath(), program(false));
		new File(root, "Linked").mkdirs();
		Files.write(new File(root, "Linked/GAME.EXE").toPath(), program(false));
		new File(root, "Docs").mkdirs();
		Files.write(new File(root, "Docs/readme.txt").toPath(), "x".getBytes());
		// a profile with its program in Linked, one that mounts the whole folder as C: (that does not count for the folders in it)
		java.util.List<File> used = java.util.List.of(new File(root, "Linked"), root);
		org.dbgl.util.UnlinkedGames.Result r = org.dbgl.util.UnlinkedGames.find(root, used, null, () -> false);
		assertEquals(r.games().stream().map(g -> g.dir().getName()).toList().toString(), java.util.List.of("Doom", "keen_4"), r.games().stream().map(g -> g.dir().getName()).toList());
		assertEquals(1, r.linked());
		assertEquals(1, r.windows());
		assertEquals(1, r.store());
		assertEquals(1, r.empty());
		org.dbgl.util.UnlinkedGames.Game doom = r.games().get(0), keen = r.games().get(1);
		assertEquals("DOOM.EXE", doom.main().getName());
		assertEquals("SETUP.EXE", doom.setup().getName());
		assertEquals("KEEN4E.EXE", keen.main().getName());
		assertNull(keen.setup());
		assertEquals("Keen 4", org.dbgl.util.UnlinkedGames.titleOf(keen.dir()));
		assertEquals("WinGame", org.dbgl.util.UnlinkedGames.titleOf(new File(root, "WinGame")));

		File work = Files.createTempDirectory("dbgl-unlinkedwork-").toFile();
		org.dbgl.util.StoreGameImport.Found f = org.dbgl.util.UnlinkedGames.toFound(doom, work, "Ordner");
		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", dosboxConfFile.getAbsolutePath());
		v083.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.Profile p = org.dbgl.util.StoreGameImport.toProfile(f, v083, GenericTextService.getInstance());
		assertEquals("Doom", p.getTitle());
		assertEquals(new File(root, "Doom/DOOM.EXE").getCanonicalFile(), new File(p.getConfiguration().getAutoexec().getMain()).getCanonicalFile());
		assertEquals(new File(root, "Doom/SETUP.EXE").getCanonicalFile(), new File(p.getSetupString()).getCanonicalFile());
		assertEquals("20000", p.getConfiguration().getValue("cpu", "cpu_cycles")); // its own dosbox.conf, for Staging
		assertTrue(p.getNotes(), p.getNotes().endsWith("Ordner: " + doom.dir().getPath()));
		org.apache.commons.io.FileUtils.deleteDirectory(root);
		org.apache.commons.io.FileUtils.deleteDirectory(work);
	}

	private static File canonical(File f) {
		try {
			return f.getCanonicalFile();
		} catch (IOException e) {
			return f.getAbsoluteFile();
		}
	}

	/** alpha 52: the search for music files: SoundFonts and Ultrasound patches found, a Sound Canvas folder without its ROMs not, system folders at the top left out, copies never overwrite */
	@Test
	public void testSoundScan() throws IOException {
		File root = Files.createTempDirectory("dbgl-scan-").toFile();
		new File(root, "Games/Doom/sf").mkdirs();
		Files.write(new File(root, "Games/Doom/sf/Arachno.sf2").toPath(), new byte[] {1, 2});
		Files.write(new File(root, "Games/Doom/sf/Other.SF3").toPath(), new byte[] {3});
		new File(root, "ULTRASND/MIDI").mkdirs();
		Files.write(new File(root, "ULTRASND/MIDI/acpiano.pat").toPath(), new byte[] {1});
		Files.write(new File(root, "ULTRASND/MIDI/britepno.pat").toPath(), new byte[] {1});
		Files.write(new File(root, "ULTRASND/ULTRASND.INI").toPath(), "# Ver:     2.1\r\n[Ultrasound]\r\n".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
		new File(root, "roms/SC-55-v1.00").mkdirs(); // a model folder with nothing in it: no find
		Files.write(new File(root, "roms/SC-55-v1.00/wrong.bin").toPath(), new byte[] {1});
		new File(root, "windows").mkdirs(); // at the top: left out
		Files.write(new File(root, "windows/system.sf2").toPath(), new byte[] {1});
		new File(root, "Games/Doom/windows").mkdirs(); // a game folder of that name: looked into
		Files.write(new File(root, "Games/Doom/windows/game.sf2").toPath(), new byte[] {1});
		new File(root, "$RECYCLE.BIN").mkdirs();
		Files.write(new File(root, "$RECYCLE.BIN/gone.sf2").toPath(), new byte[] {1});
		java.util.List<File> looked = new java.util.ArrayList<>();
		java.util.List<org.dbgl.util.SoundScan.Find> found = org.dbgl.util.SoundScan.scan(java.util.List.of(root), looked::add, () -> false);
		java.util.Map<String, org.dbgl.util.SoundScan.Find> byDir = new java.util.HashMap<>();
		// the folders found are canonical: on Windows the temp folder can come as a short name (RUNNER~1), compared canonically
		java.nio.file.Path rootPath = root.getCanonicalFile().toPath();
		for (org.dbgl.util.SoundScan.Find f: found)
			byDir.put(rootPath.relativize(f.dir().getCanonicalFile().toPath()).toString().replace('\\', '/'), f);
		assertEquals(byDir.keySet().toString(), java.util.Set.of("Games/Doom/sf", "ULTRASND", "Games/Doom/windows"), byDir.keySet());
		assertEquals(org.dbgl.util.SoundScan.Kind.SOUNDFONT, byDir.get("Games/Doom/sf").kind());
		assertEquals(2, byDir.get("Games/Doom/sf").files());
		assertEquals(org.dbgl.util.SoundScan.Kind.ULTRASND, byDir.get("ULTRASND").kind());
		assertEquals(2, byDir.get("ULTRASND").files());
		assertEquals(java.util.List.of("2.1"), byDir.get("ULTRASND").details());
		assertFalse(looked.stream().anyMatch(l -> rootPath.resolve("windows").toFile().equals(canonical(l)))); // canonical, as above
		assertTrue(org.dbgl.util.SoundScan.scan(java.util.List.of(root), null, () -> true).isEmpty()); // stopped at once

		File to = Files.createTempDirectory("dbgl-scanto-").toFile();
		Files.write(new File(to, "Arachno.sf2").toPath(), new byte[] {9}); // there already: kept
		assertEquals(1, org.dbgl.util.SoundScan.copy(byDir.get("Games/Doom/sf"), to));
		org.junit.Assert.assertArrayEquals(new byte[] {9}, Files.readAllBytes(new File(to, "Arachno.sf2").toPath()));
		assertTrue(new File(to, "Other.SF3").isFile());
		assertTrue(new File(root, "Games/Doom/sf/Arachno.sf2").isFile()); // copied, not moved
		File gus = new File(to, "ULTRASND");
		assertEquals(3, org.dbgl.util.SoundScan.copy(byDir.get("ULTRASND"), gus));
		assertTrue(new File(gus, "MIDI/acpiano.pat").isFile());
		org.apache.commons.io.FileUtils.deleteDirectory(root);
		org.apache.commons.io.FileUtils.deleteDirectory(to);
	}

	/** alpha 52: the SoundFonts to choose from: in the folder chosen in DBGL (and one level below), in soundfont_dir, beside DOSBox */
	@Test
	public void testSoundFonts() throws IOException {
		File mine = Files.createTempDirectory("dbgl-sf-").toFile();
		Files.write(new File(mine, "GeneralUser GS.sf2").toPath(), new byte[] {1});
		new File(mine, "more/deeper").mkdirs();
		Files.write(new File(mine, "more/Arachno.SF3").toPath(), new byte[] {1});
		Files.write(new File(mine, "more/deeper/too deep.sf2").toPath(), new byte[] {1});
		Files.write(new File(mine, "readme.txt").toPath(), new byte[] {1});
		File dosbox = Files.createTempDirectory("dbgl-sfdb-").toFile();
		new File(dosbox, "soundfonts").mkdirs();
		Files.write(new File(dosbox, "soundfonts/FluidR3_GM.sf2").toPath(), new byte[] {1});
		File own = new File(dosbox, "sf");
		own.mkdirs();
		Files.write(new File(own, "Roland SC-55.sf2").toPath(), new byte[] {1});
		File exe = new File(dosbox, "dosbox");
		Files.write(exe.toPath(), new byte[] {1});
		org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dosbox.getPath(), exe.getPath(), "",
			new File(dosbox, "dosbox.conf").getPath());
		SettingsService settings = SettingsService.getInstance();
		String before = settings.hasValue("gui", org.dbgl.util.SoundFonts.SETTING) ? settings.getValue("gui", org.dbgl.util.SoundFonts.SETTING): null;
		try {
			settings.setValue("gui", org.dbgl.util.SoundFonts.SETTING, mine.getPath());
			org.dbgl.util.SoundFonts.Found found = org.dbgl.util.SoundFonts.find(v, "sf"); // relative to DOSBox
			java.util.List<String> names = found.files().stream().map(File::getName).toList();
			assertTrue(names.toString(), names.containsAll(java.util.List.of("GeneralUser GS.sf2", "Arachno.SF3", "FluidR3_GM.sf2", "Roland SC-55.sf2")));
			assertFalse(names.contains("too deep.sf2"));
			assertFalse(names.contains("readme.txt"));
			assertEquals(mine.getAbsoluteFile(), found.folders().get(0));
			assertEquals(own.getAbsoluteFile(), found.folders().get(1));
			assertEquals(new File(dosbox, "soundfonts").getAbsoluteFile(), found.folders().get(2));
		} finally {
			settings.setValue("gui", org.dbgl.util.SoundFonts.SETTING, before == null ? "": before);
		}
	}

	/** alpha 52: the description below the shader field, by the name of the shader, in every language */
	@Test
	public void testShaderInfo() {
		String p = "dialog.template.glshader.info.";
		assertEquals(p + "crtauto", org.dbgl.util.ShaderInfo.keyOf("crt-auto"));
		assertEquals(p + "crtautoarcadesharp", org.dbgl.util.ShaderInfo.keyOf("crt-auto-arcade-sharp"));
		assertEquals(p + "sharp", org.dbgl.util.ShaderInfo.keyOf("interpolation/sharp"));
		assertEquals(p + "nearest", org.dbgl.util.ShaderInfo.keyOf("none"));
		assertEquals(p + "crtcurved", org.dbgl.util.ShaderInfo.keyOf("crt/geom"));
		assertEquals(p + "crtcurved", org.dbgl.util.ShaderInfo.keyOf("crt-lottes.glsl"));
		assertEquals(p + "crt", org.dbgl.util.ShaderInfo.keyOf("crt/easymode-flat"));
		assertEquals(p + "crt", org.dbgl.util.ShaderInfo.keyOf("crt/vga-1080p"));
		assertEquals(p + "xbr", org.dbgl.util.ShaderInfo.keyOf("scaler/xbr-lv3"));
		assertEquals(p + "advmame", org.dbgl.util.ShaderInfo.keyOf("advinterp3x"));
		assertEquals(p + "scanlines", org.dbgl.util.ShaderInfo.keyOf("TV2X"));
		assertEquals(p + "interpolation", org.dbgl.util.ShaderInfo.keyOf("interpolation/catmull-rom"));
		assertNull(org.dbgl.util.ShaderInfo.keyOf("C:\\shaders\\mine.glsl"));
		assertNull(org.dbgl.util.ShaderInfo.keyOf(""));
		for (String kind: new String[] {"nearest", "bilinear", "sharp", "crtauto", "crtautomachine", "crtautoarcade", "crtautoarcadesharp", "scanlines", "rgb", "advmame", "xbr",
				"interpolation", "crtcurved", "crt"})
			for (String lang: new String[] {"", "_de", "_fr", "_es", "_it", "_nl", "_pt_BR", "_da", "_sv", "_fi", "_pl", "_sk", "_sl", "_ru", "_el", "_ar", "_ko", "_zh", "_zh_TW"}) {
				java.util.ResourceBundle b = java.util.ResourceBundle.getBundle("i18n/MessagesBundle", lang.isEmpty() ? java.util.Locale.ROOT: java.util.Locale.forLanguageTag(lang.substring(1).replace('_', '-')));
				assertTrue(kind + lang, b.getString(p + kind).length() > 10);
			}
	}

	/** alpha 48: empty images DOSBox can use at once: formatted, read again by DBGL's own FAT reader, the geometry as said */
	@Test
	public void testDiskImageMaker() throws IOException {
		File dir = Files.createTempDirectory("dbgl-img-").toFile();
		for (org.dbgl.util.DiskImageMaker.Floppy t: org.dbgl.util.DiskImageMaker.Floppy.values()) {
			File f = new File(dir, t.name() + ".img");
			org.dbgl.util.DiskImageMaker.floppy(f, t, "Spiel 1");
			assertEquals(t.kb() * 1024L, f.length());
			org.dbgl.util.fat.FileDisk d = new org.dbgl.util.fat.FileDisk(f);
			assertNotNull(new org.dbgl.util.fat.FatFileSystem(d).getRoot());
			d.close();
			byte[] b = Files.readAllBytes(f.toPath());
			assertEquals("SPIEL 1    ", new String(b, 0x2b, 11, StandardCharsets.US_ASCII));
		}
		for (int mb: new int[] {32, 250, 2047}) {
			File f = new File(dir, "hd" + mb + ".img");
			org.dbgl.util.DiskImageMaker.hardDisk(f, mb, "");
			org.dbgl.util.DiskGeometry.Result g = org.dbgl.util.DiskGeometry.of(f);
			assertNotNull(g);
			assertEquals(org.dbgl.util.DiskImageMaker.geometry(mb).toString(), g.size().toString());
			org.dbgl.util.fat.FileDisk d = new org.dbgl.util.fat.FileDisk(f);
			assertNotNull(new org.dbgl.util.fat.FatFileSystem(d).getRoot());
			d.close();
		}
		try {
			org.dbgl.util.DiskImageMaker.hardDisk(new File(dir, "hd32.img"), 32, "");
			fail("an image there already must not be overwritten");
		} catch (IOException e) {
			// as it should
		}
	}

	/** alpha 48: the picture presets of DOSBox Staging 0.83 as a whole on 0.83, nothing of them on 0.82 */
	@Test
	public void testStaging083PicturePresets() throws IOException {
		java.util.Map<String, org.dbgl.util.Presets.Preset> byKey = new java.util.HashMap<>();
		org.dbgl.util.Presets.BUILT_IN.forEach(p -> byKey.put(p.key(), p));
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, "s", "", "",
			new File(DATA_DIR, "dosbox-staging-0.83.0.conf").getAbsolutePath());
		v083.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		assertEquals(10, org.dbgl.util.Presets.apply(p, byKey.get("dialog.preset.monogreen")));
		assertEquals("crt/crt-hyllian:monochrome-hires", p.getConfiguration().getValue("render", "shader"));
		assertEquals("125", p.getConfiguration().getValue("render", "green_gain"));
		assertEquals(1, org.dbgl.util.Presets.apply(p, byKey.get("dialog.preset.fmv")));
		assertEquals("on", p.getConfiguration().getValue("render", "deinterlacing"));
		assertEquals(1, org.dbgl.util.Presets.apply(p, byKey.get("dialog.preset.ega")));
		assertTrue(org.dbgl.util.Presets.apply(p, byKey.get("dialog.preset.win31")) >= 5);
		assertEquals("on", p.getConfiguration().getValue("sdl", "keyboard_capture"));

		org.dbgl.model.aggregate.DosboxVersion v082 = DosboxVersionFactory.create("DOSBox Staging 0.82.2", SettingsService.STAGING_DOSBOX_FAM.title_, "0.82.2", false, true, false, null, "s", "", "",
			new File(DATA_DIR, "dosbox-staging-0.82.2.conf").getAbsolutePath());
		v082.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.Profile old = org.dbgl.model.factory.ProfileFactory.create(v082, null);
		for (String k: new String[] {"dialog.preset.crt", "dialog.preset.monogreen", "dialog.preset.monoamber", "dialog.preset.fmv", "dialog.preset.ega"})
			assertEquals(k, 0, org.dbgl.util.Presets.apply(old, byKey.get(k)));
		assertFalse(old.getConfiguration().hasValue("render", "shader"));
	}

	/** alpha 48: a DFendX game archive (ZIP: .prof and .conf next to VirtualHD), read like D-Fend Reloaded; an unsafe ZIP is stopped */
	@Test
	public void testDFendXArchive() throws Exception {
		File tmp = java.nio.file.Files.createTempDirectory("dfx").toFile();
		try {
			File zip = new File(tmp, "Game X.zip");
			try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(zip))) {
				z.putNextEntry(new java.util.zip.ZipEntry("Game X.prof"));
				z.write(("[Extra]\r\nExe=.\\VirtualHD\\GAME\\GAME.EXE\r\nNrOfMounts=1\r\n0=.\\VirtualHD;Drive;C;False;;\r\nProfileMode=DOSBox\r\n"
						+ "[ExtraInfo]\r\nGenre=Action\r\nDeveloper=Dev\r\nYear=1993\r\nName=Game X\r\n[dosbox]\r\ncaptures=.\\Capture\\Game X\\\r\n").getBytes("windows-1252"));
				z.putNextEntry(new java.util.zip.ZipEntry("Game X.conf"));
				z.write("[dosbox]\r\nmemsize=16\r\n[autoexec]\r\nmount C \".\\VIRTUA~1\\\"\r\nC:\r\nGAME.EXE\r\n".getBytes("windows-1252"));
				z.putNextEntry(new java.util.zip.ZipEntry("VirtualHD/GAME/GAME.EXE"));
				z.write(1);
			}
			File dir = org.dbgl.model.conf.dfend.DFendXArchive.freeTargetDir(tmp, zip);
			assertEquals("Game X", dir.getName());
			org.dbgl.model.conf.dfend.DFendXArchive.extract(zip, dir);
			assertEquals("Game X (2)", org.dbgl.model.conf.dfend.DFendXArchive.freeTargetDir(tmp, zip).getName());
			java.util.List<File> profs = org.dbgl.model.conf.dfend.DFendXArchive.profFiles(dir);
			assertEquals(1, profs.size());

			org.dbgl.model.conf.dfend.DFendReloadedConfiguration cfg = new org.dbgl.model.conf.dfend.DFendReloadedConfiguration(new File(dir, "-none-"));
			cfg.loadArchive(profs);
			cfg.loadProfile(profs.get(0));
			// the sections of a .prof keep their case (read as a Configuration, they were lower case since alpha 46: no title)
			assertEquals("Game X", cfg.getValue(profs.get(0), "ExtraInfo", "name"));
			assertEquals("Dev", cfg.getValue(profs.get(0), "ExtraInfo", "developer"));
			assertTrue(cfg.hasConf(profs.get(0)));

			String conv = org.dbgl.model.conf.dfend.DFendProfConverter.convert(cfg.getProf(profs.get(0)), dir).conf();
			String conf = org.dbgl.gui.thread.DFendReloadedImportThread.withAutoexecOf(cfg.getConf(profs.get(0)), conv);
			assertTrue(conf, conf.contains("memsize=16"));
			assertFalse(conf, conf.contains("VIRTUA~1"));
			assertTrue(conf, conf.contains("mount C \"" + new File(dir, "VirtualHD").getPath() + "\""));
			assertEquals(1, org.apache.commons.lang3.StringUtils.countMatches(conf, "[autoexec]"));
			assertEquals(new File(new File(dir, "Capture"), "Game X"), org.dbgl.model.conf.dfend.DFendProfConverter.hostPath(dir, ".\\Capture\\Game X\\"));

			File evil = new File(tmp, "evil.zip");
			try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(evil))) {
				z.putNextEntry(new java.util.zip.ZipEntry("../outside.txt"));
				z.write(1);
			}
			try {
				org.dbgl.model.conf.dfend.DFendXArchive.extract(evil, new File(tmp, "evil"));
				fail("unsafe entry not stopped");
			} catch (java.io.IOException e) {
				// expected
			}
			assertFalse(new File(tmp, "outside.txt").exists());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(tmp);
		}
	}

	/** alpha 48 (wish 11): which files are saved games: patterns (* ? ** and folders), the suggestion */
	@Test
	public void testSavegamePatterns() throws Exception {
		assertTrue(org.dbgl.util.SavegameBackup.glob("*.SAV").matcher("game1.sav").matches());
		assertFalse(org.dbgl.util.SavegameBackup.glob("*.SAV").matcher("saves/game1.sav").matches());
		assertTrue(org.dbgl.util.SavegameBackup.glob("**/*.sav").matcher("saves/game1.sav").matches());
		assertTrue(org.dbgl.util.SavegameBackup.glob("SAVES/").matcher("saves/a/b.dat").matches());
		assertTrue(org.dbgl.util.SavegameBackup.glob("SAVEGAME.?").matcher("savegame.1").matches());
		assertTrue(org.dbgl.util.SavegameBackup.glob("\\SAVES\\*").matcher("saves/x").matches());
		File tmp = Files.createTempDirectory("sg").toFile();
		try {
			long old = System.currentTimeMillis() - 400L * 24 * 3600 * 1000;
			for (String n: new String[] {"GAME.EXE", "DATA.DAT", "SOUND.CFG", "MAP.DAT"}) {
				File f = new File(tmp, n);
				Files.writeString(f.toPath(), n);
				f.setLastModified(old);
			}
			new File(tmp, "SAVES").mkdirs();
			for (int i = 1; i <= 5; i++)
				Files.writeString(new File(tmp, "SAVES/SLOT" + i + ".DAT").toPath(), "s");
			Files.writeString(new File(tmp, "RESUME.GAM").toPath(), "r");
			Files.writeString(new File(tmp, "ASCEND.CFG").toPath(), "c");
			String suggestion = org.dbgl.util.SavegameBackup.suggest(tmp);
			assertEquals("SAVES/**; RESUME.GAM", suggestion);
			java.util.Map<String, File> m = org.dbgl.util.SavegameBackup.matching(tmp, suggestion);
			assertEquals(6, m.size());
			assertTrue(m.containsKey("SAVES/SLOT1.DAT"));
			assertTrue(org.dbgl.util.SavegameBackup.matching(tmp, " ; ").isEmpty());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(tmp);
		}
	}

	/** alpha 48: the USB stick: the package of Adoptium with its own checksum (not that of the installer), images with their tracks */
	@Test
	public void testPortableJavaAndImages() throws Exception {
		String sumMsi = "a".repeat(64), sumZip = "b".repeat(64);
		String json = "[{\"binary\":{\"image_type\":\"jre\",\"installer\":{\"checksum\":\"" + sumMsi + "\",\"link\":\"https://x/OpenJDK21U-jre_x64_windows_hotspot.msi\"},"
				+ "\"package\":{\"checksum\":\"" + sumZip + "\",\"link\":\"https://x/OpenJDK21U-jre_x64_windows_hotspot.zip\"}}}]";
		String[] pkg = org.dbgl.util.PortableExport.adoptiumPackage(json);
		assertNotNull(pkg);
		assertEquals("https://x/OpenJDK21U-jre_x64_windows_hotspot.zip", pkg[0]);
		assertEquals(sumZip, pkg[1]);
		assertNull(org.dbgl.util.PortableExport.adoptiumPackage("[]"));
		assertNull(org.dbgl.util.PortableExport.adoptiumPackage("not json"));

		File tmp = Files.createTempDirectory("img").toFile();
		try {
			Files.writeString(new File(tmp, "Game.cue").toPath(), "FILE \"Game.bin\" BINARY\n  TRACK 01 MODE1/2352\nFILE \"music 2.wav\" WAVE\nFILE \"../outside.bin\" BINARY\n");
			for (String n: new String[] {"Game.bin", "music 2.wav", "other.iso"})
				Files.writeString(new File(tmp, n).toPath(), n);
			Files.writeString(new File(tmp.getParentFile(), "outside.bin").toPath(), "x");
			java.util.Set<String> names = new java.util.TreeSet<>();
			for (File f: org.dbgl.util.PortableExport.imageFiles(new File(tmp, "Game.cue").getCanonicalFile()))
				names.add(f.getName());
			assertEquals(new java.util.TreeSet<>(List.of("Game.cue", "Game.bin", "music 2.wav")), names);
			new File(tmp.getParentFile(), "outside.bin").delete();
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(tmp);
		}
	}

	/** alpha 48: Steam's binary shortcuts.vdf (read, add, write, nothing lost), the paths of the LaunchBox data, the controller directions */
	@Test
	public void testSteamShortcutsAndExoPaths() throws Exception {
		File tmp = java.nio.file.Files.createTempDirectory("steam").toFile();
		try {
			// a file as Steam writes it: one game of the user with a field this class does not know
			java.util.Map<String, Object> game = new java.util.LinkedHashMap<>();
			game.put("appid", 0x9a2b3c4d);
			game.put("AppName", "Other game");
			game.put("Exe", "\"C:\\Games\\other.exe\"");
			game.put("UnknownField", "kept");
			java.util.Map<String, Object> tags = new java.util.LinkedHashMap<>();
			tags.put("0", "favorite");
			game.put("tags", tags);
			java.util.Map<String, Object> list = new java.util.LinkedHashMap<>();
			list.put("0", game);
			java.util.Map<String, Object> root = new java.util.LinkedHashMap<>();
			root.put("shortcuts", list);
			byte[] bytes = org.dbgl.util.SteamShortcuts.write(root);
			assertEquals(0x00, bytes[0]);
			assertEquals(0x08, bytes[bytes.length - 1]);
			assertEquals(0x08, bytes[bytes.length - 2]);
			assertEquals(root, org.dbgl.util.SteamShortcuts.read(bytes));

			File config = new File(tmp, "userdata/123/config");
			config.mkdirs();
			java.nio.file.Files.write(new File(config, "shortcuts.vdf").toPath(), bytes);
			File cover = new File(tmp, "cover.png");
			java.nio.file.Files.write(cover.toPath(), new byte[] {1, 2, 3});
			org.dbgl.util.SteamShortcuts.User user = new org.dbgl.util.SteamShortcuts.User(new File(tmp, "userdata/123"), "Me");
			org.dbgl.util.SteamShortcuts.Game doom = new org.dbgl.util.SteamShortcuts.Game("Doom", new File(tmp, "dosbox.exe"), tmp, "-conf \"x.conf\"", cover);
			org.dbgl.util.SteamShortcuts.Result r = org.dbgl.util.SteamShortcuts.add(user, java.util.List.of(doom), true);
			assertEquals(1, r.added());
			r = org.dbgl.util.SteamShortcuts.add(user, java.util.List.of(doom), true); // the same again: updated, not twice
			assertEquals(0, r.added());
			assertEquals(1, r.updated());
			java.util.Map<String, Object> after = org.dbgl.util.SteamShortcuts.read(java.nio.file.Files.readAllBytes(new File(config, "shortcuts.vdf").toPath()));
			@SuppressWarnings("unchecked")
			java.util.Map<String, Object> shortcuts = (java.util.Map<String, Object>)after.get("shortcuts");
			assertEquals(2, shortcuts.size());
			assertEquals(game, shortcuts.get("0")); // the game of the user as it was
			@SuppressWarnings("unchecked")
			java.util.Map<String, Object> added = (java.util.Map<String, Object>)shortcuts.get("1");
			assertEquals("Doom", added.get("AppName"));
			assertEquals("-conf \"x.conf\"", added.get("LaunchOptions"));
			long appId = org.dbgl.util.SteamShortcuts.appId("\"" + doom.exe().getPath() + "\"", "Doom");
			assertEquals((int)appId, added.get("appid"));
			assertTrue(appId >= 0x80000000L);
			assertTrue(new File(config, "grid/" + appId + "p.png").isFile());
			assertTrue(new File(config, "shortcuts.vdf.dbgl-backup").isFile());
			// cut off or wrong: an error, not a broken file
			try {
				org.dbgl.util.SteamShortcuts.read(java.util.Arrays.copyOf(bytes, 10));
				fail("cut off file read");
			} catch (java.io.IOException e) {
				// expected
			}

			// the paths of the LaunchBox data stay in the collection
			File manual = new File(tmp, "Manuals/MS-DOS/Doom.pdf");
			manual.getParentFile().mkdirs();
			java.nio.file.Files.write(manual.toPath(), new byte[] {1});
			assertEquals(manual.getCanonicalFile(), org.dbgl.util.ExoImport.insideForTest(tmp, "Manuals\\MS-DOS\\Doom.pdf"));
			assertNull(org.dbgl.util.ExoImport.insideForTest(tmp, "..\\outside.pdf"));
			assertNull(org.dbgl.util.ExoImport.insideForTest(tmp, "C:\\Windows\\win.ini"));
			assertNull(org.dbgl.util.ExoImport.insideForTest(tmp, "/etc/passwd"));
			assertNull(org.dbgl.util.ExoImport.insideForTest(tmp, "Manuals/MS-DOS/Missing.pdf"));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(tmp);
		}
	}

	/** alpha 49: DOSBox Staging 0.83.1: known, same settings as 0.83.0, but "auto" is no value of keyboard_layout and country any more */
	@Test
	public void testConfTakeover() throws Exception {
		String ref = Files.readString(new File(DATA_DIR, "dosbox-staging-0.83.0.conf").toPath(), StandardCharsets.UTF_8).replace("\r\n", "\n");
		String german = Files.readString(new File(DATA_DIR, "dosbox-staging-0.83.0-de.conf").toPath(), StandardCharsets.UTF_8);
		// the defaults of 0.83.0 come from the list of DBGL: also for a file with German comments
		assertEquals(193, org.dbgl.util.ConfTakeover.shipped("staging-0.83.0").size());
		assertEquals(193, org.dbgl.util.ConfTakeover.shipped("staging-0.83.1").size());
		assertEquals(172, org.dbgl.util.ConfTakeover.shipped("staging-0.82.2").size());
		assertEquals(64, org.dbgl.util.ConfTakeover.shipped("dosbox-0.74-3").size());
		assertEquals("staging-0.82.0", org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox Staging (0.82.0)."));
		assertEquals("staging-0.82.2", org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox Staging (0.82.1)."));
		assertEquals("staging-0.81.2", org.dbgl.util.ConfTakeover.listFor("# Dies ist die Konfigurationsdatei f\u00fcr dosbox-staging (0.81.1)."));
		assertEquals("false", org.dbgl.util.ConfTakeover.shipped("staging-0.82.0").get("voodoo\nvoodoo_bilinear_filtering"));
		assertEquals("true", org.dbgl.util.ConfTakeover.shipped("staging-0.82.2").get("voodoo\nvoodoo_bilinear_filtering"));
		assertFalse(org.dbgl.util.ConfTakeover.shipped("staging-0.81.0").isEmpty());
		assertEquals("staging-0.81.0", org.dbgl.util.ConfTakeover.listFor("# DOSBox Staging 0.81.0 - plik konfiguracyjny."));
		// DOSBox-X in other languages
		assertEquals("dosbox-x", org.dbgl.util.ConfTakeover.listFor("# Dies ist die Konfig-Datei fuer DOSBox-X 2026.10.01. (Verwende bitte die neuste Version von DOSBox-X)"));
		assertEquals("dosbox-x", org.dbgl.util.ConfTakeover.listFor("??? ???? ???????????? ??? DOSBox-X 2026.10.01. (??????????)"));
		assertNull(org.dbgl.util.ConfTakeover.listFor("# a note about DOSBox-X and its files"));
		String germanX = "# Dies ist die Konfig-Datei fuer DOSBox-X 2026.10.01. (Verwende bitte die neuste Version von DOSBox-X)\n[sdl]\n#     output: Welches Videosystem\n#               Moegliche Werte: default, surface.\noutput = default\n";
		org.dbgl.model.conf.ConfValueOptions.Options xOut = org.dbgl.model.conf.ConfValueOptions.parse(germanX).get("sdl", "output");
		assertTrue(xOut.getValues().contains("ttf") && xOut.getValues().contains("opengl"));
		assertEquals("48000 || 49716", String.join(" || ", new java.util.TreeSet<>(java.util.Arrays.asList(org.dbgl.util.ConfTakeover.shipped("dosbox-x").get("sblaster\noplrate").split(" \\|\\| ")))));
		assertEquals("staging-0.82.2", org.dbgl.util.ConfTakeover.listFor("# DOSBox Staging (0.82.2) - plik konfiguracyjny."));
		assertEquals("staging-0.83.1", org.dbgl.util.ConfTakeover.listFor("# Dies ist die Konfigurationsdatei für dosbox-staging (0.83.1)."));
		assertEquals("dosbox-0.74-3", org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox 0.74-2. (Please use the latest version of DOSBox)"));
		assertEquals("dosbox-x", org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox-X 2026.10.01. (Please use the latest version of DOSBox-X)"));
		assertEquals("dosbox-daum", org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox SVN-Daum. (Please use the latest version of DOSBox)"));
		assertEquals("dosbox-ece", org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox ECE. (Please use the latest version of DOSBox)"));
		assertNull(org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox Pure."));
		// alpha 50: DOSBox 0.71 to 0.73, as they name themselves ("configurationfile")
		assertEquals("dosbox-0.73", org.dbgl.util.ConfTakeover.listFor("# This is the configurationfile for DOSBox 0.73."));
		assertEquals("dosbox-0.72", org.dbgl.util.ConfTakeover.listFor("# This is the configurationfile for DOSBox 0.71."));
		assertEquals("dosbox-0.74-3", org.dbgl.util.ConfTakeover.listFor("# This is the configurationfile for DOSBox 0.74. (Please use the latest version of DOSBox)"));
		assertEquals("22050", org.dbgl.util.ConfTakeover.shipped("dosbox-0.73").get("mixer\nrate"));
		assertEquals("vga", org.dbgl.util.ConfTakeover.shipped("dosbox-0.72").get("dosbox\nmachine"));
		// a file in another language: the values from the list of the version, not from its comments
		String germanMidi = "# Dies ist die Konfigurationsdatei f\u00fcr dosbox-staging (0.83.1).\n[midi]\n# Legt fest ...\n#\n#   Port:   Ein MIDI-Port\n#   mt32:   Der interne\n#\nmididevice = port\n";
		org.dbgl.model.conf.ConfValueOptions.Options midi = org.dbgl.model.conf.ConfValueOptions.parse(germanMidi).get("midi", "mididevice");
		assertTrue(midi.getValues().contains("port") && midi.getValues().contains("fluidsynth") && !midi.getValues().contains("Port"));
		assertNotNull(org.dbgl.model.conf.ConfValueOptions.parse(germanMidi).get("sdl", "output")); // also for a setting the file does not have
		// an English file is read as it is
		String english = "# This is the configuration file for DOSBox Staging (0.83.1).\n[midi]\n# Possible values:\n#\n#   port:   x\n#   mine:   x\n#\nmididevice = port\n";
		assertEquals(java.util.List.of("port", "mine"), org.dbgl.model.conf.ConfValueOptions.parse(english).get("midi", "mididevice").getValues());
		assertEquals("dosbox-svn", org.dbgl.util.ConfTakeover.listFor("# This is the configuration file for DOSBox SVN. (Please use the latest version of DOSBox)"));
		assertEquals(66, org.dbgl.util.ConfTakeover.shipped("dosbox-svn").size());
		assertEquals(108, org.dbgl.util.ConfTakeover.shipped("dosbox-ece").size());
		// DOSBox ECE with more memory and a scaler, into DOSBox Staging: the memory is taken over, the scaler is gone there
		List<org.dbgl.util.ConfTakeover.Row> fromEce = org.dbgl.util.ConfTakeover.compare(Files.readString(new File(DATA_DIR, "dosbox-ece-r4482.conf").toPath(), StandardCharsets.ISO_8859_1),
			Files.readString(new File(DATA_DIR, "dosbox-staging-0.83.0.conf").toPath(), StandardCharsets.UTF_8));
		assertTrue(fromEce.toString(), fromEce.stream().anyMatch(r -> r.item().equals("memsize") && r.oldValue().equals("512") && r.preselected()));
		assertTrue(fromEce.stream().anyMatch(r -> r.item().equals("scaler") && (r.state() == org.dbgl.util.ConfTakeover.State.REMOVED)));
		assertTrue(fromEce.stream().noneMatch(r -> r.item().equals("mapperfile") || (r.state() == org.dbgl.util.ConfTakeover.State.UNKNOWN)));
		assertTrue(org.dbgl.util.ConfTakeover.shipped("dosbox-x").size() > 800);
		assertTrue(org.dbgl.util.ConfTakeover.shipped("dosbox-daum").size() > 400);
		// DOSBox-X and SVN-Daum as they come: nothing of them is a change of the user (not the hundreds of settings the other
		// DOSBox does not have, not the name of the mapper file); only what was changed shows
		String daum = Files.readString(new File(DATA_DIR, "dosbox-daum-2015.01.25.conf").toPath(), StandardCharsets.ISO_8859_1);
		String dosboxX = Files.readString(new File(DATA_DIR, "dosbox-x-2026.10.01.conf").toPath(), StandardCharsets.ISO_8859_1);
		for (String[] pair: new String[][] {{daum, ref}, {dosboxX, ref}, {daum, dosboxX}, {dosboxX, daum}}) {
			List<org.dbgl.util.ConfTakeover.Row> none = org.dbgl.util.ConfTakeover.compare(pair[0], pair[1]);
			assertTrue(none.toString(), none.stream().noneMatch(r -> r.preselected() || !r.selectable()));
		}
		// the language of DOSBox Staging ("de") is no file of translations of DOSBox-X: shown, not chosen
		assertTrue(org.dbgl.util.ConfTakeover.compare(ref.replace("\nlanguage = auto", "\nlanguage = de"), dosboxX).stream()
				.anyMatch(r -> r.item().equals("language") && (r.state() == org.dbgl.util.ConfTakeover.State.NOT_LISTED) && !r.preselected()));
		List<org.dbgl.util.ConfTakeover.Row> changedX = org.dbgl.util.ConfTakeover.compare(
			dosboxX.replaceFirst("(?m)^output( *)= *default", "output$1= ttf").replaceFirst("(?m)^memsize( *)= *16", "memsize$1= 64").replaceFirst("(?m)^cycles( *)= *auto", "cycles$1= fixed 20000"), ref);
		assertEquals(changedX.toString(), 2, changedX.stream().filter(org.dbgl.util.ConfTakeover.Row::preselected).count()); // not "ttf" of its setup
		assertTrue(changedX.stream().anyMatch(r -> r.item().equals("cpu_cycles") && r.oldValue().equals("20000") && r.preselected()));
		assertTrue(changedX.stream().anyMatch(r -> r.item().equals("memsize") && r.oldValue().equals("64") && r.preselected()));
		assertEquals("", org.dbgl.util.ConfTakeover.defaultIn("File (empty by default)."));
		assertEquals("off", org.dbgl.util.ConfTakeover.defaultIn("Web server (disabled by default)."));
		assertTrue(org.dbgl.util.ConfTakeover.shipped("staging-9.9.9").isEmpty());
		// the older file: fullscreen and the sensitivity changed, commands in [autoexec]
		String older = ref.replace("\nfullscreen = off", "\nfullscreen = true").replace("\nmouse_sensitivity = 100", "\nmouse_sensitivity = 55 98") + "mount c /games\nc:\n";
		// the newer file, as 0.83.1 writes it: other defaults, a setting less, its version in the name of the mapper file
		String newer = ref.replace("(0.83.0)", "(0.83.1)").replace("\nblocksize = 512", "\nblocksize = 1024").replace("\nkeyboard_layout = auto", "\nkeyboard_layout = us")
				.replace("mapper-sdl2-0.83.0.map", "mapper-sdl2-0.83.1.map").replace("\nvoodoo_threads = auto", "").replace("\n", "\r\n");
		assertFalse(ref.replace("\n", "\r\n").equals(newer));
		List<org.dbgl.util.ConfTakeover.Row> rows = org.dbgl.util.ConfTakeover.compare(older, newer);
		java.util.Map<String, org.dbgl.util.ConfTakeover.State> states = new java.util.LinkedHashMap<>();
		rows.forEach(r -> states.put(r.item(), r.state()));
		assertEquals(org.dbgl.util.ConfTakeover.State.OWN, states.get("fullscreen"));
		assertEquals(org.dbgl.util.ConfTakeover.State.OWN, states.get("mouse_sensitivity"));
		assertEquals(org.dbgl.util.ConfTakeover.State.OLD_DEFAULT, states.get("blocksize")); // the newer default stays
		assertEquals(org.dbgl.util.ConfTakeover.State.OLD_DEFAULT, states.get("keyboard_layout")); // "auto" is not taken over
		assertEquals(org.dbgl.util.ConfTakeover.State.AUTOEXEC, states.get(""));
		assertFalse(states.toString(), states.containsKey("mapperfile")); // each version names its own file
		assertFalse(states.toString(), states.containsKey("voodoo_threads")); // gone, but it was the default anyway
		assertEquals(states.toString(), 5, states.size());
		assertEquals(3, rows.stream().filter(org.dbgl.util.ConfTakeover.Row::preselected).count());
		// the same from a file with German comments ("on" and "true" are one value)
		String olderGerman = german.replace("\r\n", "\n").replaceAll("\nfullscreen *= *\\S+", "\nfullscreen = on");
		assertTrue(org.dbgl.util.ConfTakeover.compare(olderGerman, newer).stream()
				.anyMatch(r -> r.item().equals("fullscreen") && (r.state() == org.dbgl.util.ConfTakeover.State.OWN) && r.newValue().equals("off")));
		assertTrue(org.dbgl.util.ConfTakeover.compare(olderGerman, newer).stream().noneMatch(r -> r.state() == org.dbgl.util.ConfTakeover.State.UNKNOWN));
		// a version of DOSBox Staging DBGL has no list for: the English comments say the defaults
		assertEquals(org.dbgl.util.ConfTakeover.State.OLD_DEFAULT, org.dbgl.util.ConfTakeover.compare(ref.replace("(0.83.0)", "(0.84.7)"), newer).stream()
				.filter(r -> r.item().equals("blocksize")).findFirst().get().state());
		assertEquals("opengl", org.dbgl.util.ConfTakeover.defaultIn("Rendering backend ('opengl' by default). Only"));
		assertEquals("0", org.dbgl.util.ConfTakeover.defaultIn("Number of display (0 by default)."));
		assertEquals("", org.dbgl.util.ConfTakeover.defaultIn("Path (unset by default)."));
		assertNull(org.dbgl.util.ConfTakeover.defaultIn("(standardmäßig 'opengl')"));
		// a file that does not say which DOSBox wrote it: nothing known about its defaults; what became of older settings
		String classic = "[sdl]\nfullscreen=true\nsensitivity=150\nfulldouble=true\npriority = higher normal\nfullresolution=1280x1024\ncapture_mouse=seamless middlegame\n"
				+ "[mixer]\nblocksize=1024\n[speaker]\ndisney=true\n[mouse]\ndos_mouse_driver=false\n";
		List<org.dbgl.util.ConfTakeover.Row> fromClassic = org.dbgl.util.ConfTakeover.compare(classic, ref);
		assertEquals(fromClassic.toString(), 9, fromClassic.size());
		assertEquals(org.dbgl.util.ConfTakeover.State.UNKNOWN, fromClassic.get(0).state());
		assertEquals("mouse_sensitivity", fromClassic.get(1).item()); // under its new name, in its new section
		assertEquals("mouse", fromClassic.get(1).section());
		assertEquals("[sdl] sensitivity", fromClassic.get(1).from());
		assertEquals(org.dbgl.util.ConfTakeover.State.MISSING, fromClassic.get(2).state()); // fulldouble: not known to DBGL
		assertFalse(fromClassic.get(2).selectable());
		assertEquals(org.dbgl.util.ConfTakeover.State.REMOVED, fromClassic.get(3).state()); // priority
		assertEquals(org.dbgl.util.ConfTakeover.State.MANUAL, fromClassic.get(4).state()); // fullresolution
		assertEquals("[sdl] fullscreen_mode", fromClassic.get(4).from());
		assertFalse(fromClassic.get(4).selectable());
		assertEquals("[mouse] mouse_capture=seamless", "[" + fromClassic.get(5).section() + "] " + fromClassic.get(5).item() + "=" + fromClassic.get(5).oldValue());
		assertEquals("blocksize", fromClassic.get(6).item());
		assertEquals("lpt_dac=disney", fromClassic.get(7).item() + "=" + fromClassic.get(7).oldValue());
		assertEquals("builtin_dos_mouse_driver=off", fromClassic.get(8).item() + "=" + fromClassic.get(8).oldValue());
		String fromClassicApplied = org.dbgl.util.ConfTakeover.apply(ref, fromClassic);
		assertTrue(fromClassicApplied.contains("\nmouse_capture = seamless\n") && fromClassicApplied.contains("\nlpt_dac = disney\n"));
		assertFalse(fromClassicApplied.contains("priority") || fromClassicApplied.contains("fulldouble"));
		// a target that is not DOSBox Staging: no guess about what became of a setting
		assertTrue(org.dbgl.util.ConfTakeover.compare("[sdl]\nsensitivity=150\npriority=higher,normal\n", "[sdl]\nfullscreen=false\n[mouse]\nmouse_sensitivity=100\n").stream()
				.allMatch(r -> r.state() == org.dbgl.util.ConfTakeover.State.MISSING));
		// a file of 0.82 written on Windows, set out in columns: the sound buffer of Windows is no change of the user
		String win082 = "# This is the configuration file for DOSBox Staging (0.82.2).\r\n[sdl]\r\nfullscreen          = true\r\npriority            = auto auto\r\n"
				+ "[mixer]\r\nblocksize  = 1024\r\nnegotiate  = false\r\n[dos]\r\nver = 6.22\r\n";
		List<org.dbgl.util.ConfTakeover.Row> from082 = org.dbgl.util.ConfTakeover.compare(win082, ref);
		assertEquals(from082.toString(), 4, from082.size());
		assertEquals(org.dbgl.util.ConfTakeover.State.OWN, from082.get(0).state()); // fullscreen
		assertEquals(org.dbgl.util.ConfTakeover.State.OLD_DEFAULT, from082.get(1).state()); // blocksize: the default on Windows
		assertEquals(org.dbgl.util.ConfTakeover.State.OLD_DEFAULT, from082.get(2).state()); // negotiate
		assertEquals(org.dbgl.util.ConfTakeover.State.OWN, from082.get(3).state()); // ver
		// a file of DOSBox 0.74: its own defaults are known; what DOSBox Staging takes in another form is written in that form
		String classic074 = "# This is the configurationfile for DOSBox 0.74. (Please use the latest version of DOSBox)\n[sdl]\nfullscreen=true\nwindowresolution=960x600\n"
				+ "output=surface\nmapperfile=mapper-0.74.map\n[dosbox]\nlanguage=german-0.74.lang\nmemsize=32\n[render]\naspect=true\nscaler=advinterp2x\n"
				+ "[cpu]\ncore=dynamic\ncycles=max\n[mixer]\nrate=44100\nprebuffer=20\n[gus]\ngus=true\n[autoexec]\n# Lines in this section will be run at startup.\nmount c c:\\games\n";
		java.util.Map<String, String> from074 = new java.util.LinkedHashMap<>();
		List<org.dbgl.util.ConfTakeover.Row> rows074 = org.dbgl.util.ConfTakeover.compare(classic074, ref);
		rows074.forEach(r -> from074.put(r.item(), r.oldValue() + " " + r.state() + (r.preselected() ? " x": "")));
		assertEquals("on OWN x", from074.get("fullscreen"));
		assertEquals("960x600 OWN x", from074.get("window_size"));
		assertEquals("surface OLD_DEFAULT", from074.get("output"));
		assertFalse(from074.toString(), from074.containsKey("mapperfile"));
		assertEquals("de OWN x", from074.get("language"));
		assertEquals("32 OWN x", from074.get("memsize"));
		assertEquals("on OWN x", from074.get("aspect"));
		assertEquals("advinterp2x REMOVED", from074.get("scaler"));
		assertEquals("dynamic OWN x", from074.get("core"));
		assertEquals("max OWN x", from074.get("cpu_cycles"));
		assertEquals("44100 OLD_DEFAULT", from074.get("rate"));
		assertFalse(from074.toString(), from074.containsKey("prebuffer")); // 20 here as there
		assertEquals("on OWN x", from074.get("gus"));
		assertEquals(from074.toString(), 12, from074.size()); // and [autoexec]
		assertEquals("german-0.74.lang", rows074.stream().filter(r -> r.item().equals("language")).findFirst().get().from());
		String applied074 = org.dbgl.util.ConfTakeover.apply(ref, rows074.stream().filter(org.dbgl.util.ConfTakeover.Row::preselected).toList());
		assertTrue(applied074.contains("\nlanguage = de\n") && applied074.contains("\ncpu_cycles = max\n") && applied074.contains("\naspect = on\n"));
		assertTrue(applied074.endsWith("\nmount c c:\\games\n"));
		assertFalse(applied074.contains("Lines in this section will be run")); // the comment of the older file is not taken
		assertEquals("de", org.dbgl.util.ConfTakeover.languageCode("C:\\DOSBox\\german-0.74.lang"));
		assertNull(org.dbgl.util.ConfTakeover.languageCode("klingon.lang"));
		assertEquals(org.dbgl.util.ConfTakeover.State.MANUAL, org.dbgl.util.ConfTakeover.compare("[cpu]\ncycles=auto 5000 80% limit 20000\n", ref).get(0).state());
		// taken over into a file set out in columns: the line keeps its form
		assertEquals("[sdl]\r\nfullscreen          = on\r\n", org.dbgl.util.ConfTakeover.apply("[sdl]\r\nfullscreen          = false\r\n",
			org.dbgl.util.ConfTakeover.compare("[sdl]\nfullscreen=on\n", "[sdl]\r\nfullscreen          = false\r\n")));
		// taking over: the lines keep their form, the comments and the line ends stay
		String result = org.dbgl.util.ConfTakeover.apply(newer, rows.stream().filter(org.dbgl.util.ConfTakeover.Row::preselected).toList());
		assertTrue(result.contains("\r\nfullscreen = on\r\n"));
		assertTrue(result.contains("\r\nmouse_sensitivity = 55 98\r\n"));
		assertTrue(result.contains("\r\nblocksize = 1024\r\n")); // not chosen
		assertTrue(result.endsWith("\r\nmount c /games\r\nc:\r\n"));
		assertFalse(result.replace("\r\n", "").contains("\n"));
		assertEquals(newer.split("\r\n").length + 3, result.split("\r\n").length); // the empty line at the end, and the two commands
		assertTrue(result.contains("[autoexec]\r\n\r\n# Each line in this section")); // the comment of the section stays
		assertTrue(org.dbgl.util.ConfTakeover.compare(older, result).stream().noneMatch(org.dbgl.util.ConfTakeover.Row::preselected));
		// test 16: the preview: the lines that change below their section, or the whole file
		List<org.dbgl.util.ProfileFindings.DiffLine> shortPreview = org.dbgl.util.ConfTakeover.preview(newer, result, false);
		StringBuilder shown = new StringBuilder();
		shortPreview.forEach(l -> shown.append(l.kind()).append(l.text()).append('|'));
		assertEquals(" [sdl]|-fullscreen = off|+fullscreen = on| [mouse]|-mouse_sensitivity = 100|+mouse_sensitivity = 55 98| [autoexec]|+mount c /games|+c:|", shown.toString());
		List<org.dbgl.util.ProfileFindings.DiffLine> fullPreview = org.dbgl.util.ConfTakeover.preview(newer, result, true);
		assertEquals(4, fullPreview.stream().filter(l -> l.kind() == '+').count());
		assertEquals(2, fullPreview.stream().filter(l -> l.kind() == '-').count());
		assertTrue(org.dbgl.util.ConfTakeover.preview(newer, newer, false).isEmpty());
		// [autoexec] replaced, not added to; a file without the section gets one
		assertTrue(org.dbgl.util.ConfTakeover.withAutoexec("[sdl]\na=1\n[autoexec]\n# comment\nold\n", List.of("# other comment", "new")).endsWith("[autoexec]\n# comment\nnew\n"));
		assertEquals("[sdl]\na=1\n\n[autoexec]\nnew\n", org.dbgl.util.ConfTakeover.withAutoexec("[sdl]\na=1\n", List.of("new")));
		// written with a copy of the file as it was
		File dir = Files.createTempDirectory("dbgltakeover").toFile();
		File conf = new File(dir, "dosbox-staging.conf");
		Files.write(conf.toPath(), newer.getBytes(StandardCharsets.UTF_8));
		File backup = org.dbgl.util.ConfTakeover.write(conf, org.dbgl.util.ConfTakeover.apply(org.dbgl.util.ConfTakeover.read(conf), rows));
		assertEquals(newer, Files.readString(backup.toPath(), StandardCharsets.UTF_8));
		assertTrue(backup.getName().startsWith("dosbox-staging.conf.") && backup.getName().endsWith(".bak"));
		assertTrue(Files.readString(conf.toPath(), StandardCharsets.UTF_8).contains("\r\nkeyboard_layout = auto\r\n")); // all rows: also the old default
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	@Test
	public void testStaging0831() throws Exception {
		assertTrue(SettingsService.STAGING_DOSBOX_FAM.versions_.contains("0.83.1"));
		assertEquals(Generation.staging_0830, gen(SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1"));
		String conf083 = Files.readString(new File(DATA_DIR, "dosbox-staging-0.83.0.conf").toPath(), StandardCharsets.UTF_8);
		File confFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		org.dbgl.model.aggregate.DosboxVersion[] versions = new org.dbgl.model.aggregate.DosboxVersion[3];
		String[] numbers = {"0.83.0", "0.83.1", "0.84.0 (abc12)"};
		for (int i = 0; i < 3; i++) {
			versions[i] = DosboxVersionFactory.create("DOSBox Staging " + numbers[i], SettingsService.STAGING_DOSBOX_FAM.title_, numbers[i], false, true, false, null, "staging", "", "",
				"staging/dosbox.conf");
			// as 0.83.1 writes its configuration: a value instead of "auto"
			versions[i].loadConfigurationData(GenericTextService.getInstance(),
				i == 0 ? conf083: conf083.replace("keyboard_layout = auto", "keyboard_layout = us").replace("country = auto", "country = 1"), confFile);
		}
		assertFalse(org.dbgl.util.ProfileChecks.staging0831(versions[0]));
		assertTrue(org.dbgl.util.ProfileChecks.staging0831(versions[1]));
		assertTrue(org.dbgl.util.ProfileChecks.staging0831(versions[2]));
		assertFalse(org.dbgl.util.ProfileChecks.staging0831(DosboxVersionFactory.create("X", "DOSBox-X", "2026.10.01", false, true, false, null, "x", "", "", "x/dosbox.conf")));
		for (int i = 0; i < 2; i++) {
			org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(versions[i], null);
			profile.getConfiguration().setValue("dos", "keyboard_layout", "auto");
			profile.getConfiguration().setValue("dos", "country", "49");
			profile.getConfiguration().setValue("dos", "locale_period", "modern"); // a value that stays (only "native" went)
			List<org.dbgl.util.ProfileChecks.StagingChange> changes = org.dbgl.util.ProfileChecks.stagingChanges(profile);
			if (i == 0) {
				assertTrue(changes.toString(), changes.isEmpty()); // 0.83.0 knows "auto"
			} else {
				assertEquals(1, changes.size()); // only the setting that says auto
				assertTrue(org.dbgl.util.ProfileChecks.applyStagingChange(profile, "dos", "keyboard_layout"));
				assertFalse(profile.getConfiguration().hasValue("dos", "keyboard_layout")); // gone: the value of the DOSBox version counts
				assertEquals("49", profile.getConfiguration().getValue("dos", "country")); // a real value stays
				assertTrue(org.dbgl.util.ProfileChecks.stagingChanges(profile).isEmpty());
			}
			// test 15: the old name with "auto": for 0.83.0 renamed to keyboard_layout = auto, for 0.83.1 the value goes
			org.dbgl.model.aggregate.Profile oldName = org.dbgl.model.factory.ProfileFactory.create(versions[i], null);
			oldName.getConfiguration().setValue("dos", "keyboardlayout", "auto");
			List<org.dbgl.util.ProfileChecks.StagingChange> renamed = org.dbgl.util.ProfileChecks.stagingChanges(oldName);
			assertEquals(1, renamed.size());
			assertEquals(i == 0 ? "rename": "autogone", renamed.get(0).old().kind());
			assertTrue(org.dbgl.util.ProfileChecks.applyStagingChange(oldName, "dos", "keyboardlayout"));
			assertFalse(oldName.getConfiguration().hasValue("dos", "keyboardlayout"));
			assertEquals(i == 0, oldName.getConfiguration().hasValue("dos", "keyboard_layout"));
			// another value under the old name is renamed for both
			oldName.getConfiguration().setValue("dos", "keyboardlayout", "gr");
			assertEquals("rename", org.dbgl.util.ProfileChecks.stagingChanges(oldName).get(0).old().kind());
		}
		// test 16: a profile switched from 0.83.0 to 0.83.1: "auto" goes with the switch, other values stay
		org.dbgl.model.aggregate.Profile switched = org.dbgl.model.factory.ProfileFactory.create(versions[0], null);
		switched.getConfiguration().setValue("dos", "keyboard_layout", "auto");
		switched.getConfiguration().setValue("dos", "country", "49");
		assertTrue(org.dbgl.util.ProfileChecks.removeGone0831(switched).isEmpty()); // 0.83.0: nothing to do
		switched.setDosboxVersion(versions[1]);
		List<String[]> goneNow = org.dbgl.util.ProfileChecks.removeGone0831(switched);
		assertEquals(1, goneNow.size());
		assertEquals("[dos] keyboard_layout=auto", goneNow.get(0)[0] + "=" + goneNow.get(0)[1]);
		assertFalse(switched.getConfiguration().hasValue("dos", "keyboard_layout"));
		assertEquals("49", switched.getConfiguration().getValue("dos", "country"));
		assertTrue(org.dbgl.util.ProfileChecks.removeGone0831(switched).isEmpty());
		// test 15: the version chosen in DBGL says 0.83.0, its configuration file was written by 0.83.1: that one counts
		File dir = Files.createTempDirectory("dbgl0831").toFile();
		File written = new File(dir, "dosbox.conf");
		Files.writeString(written.toPath(), conf083.replace("(0.83.0)", "(0.83.1)"), StandardCharsets.UTF_8);
		assertTrue(org.dbgl.util.ProfileChecks.staging0831(DosboxVersionFactory.create("Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
			written.getPath())));
		long writtenBefore = written.lastModified();
		Files.writeString(written.toPath(), conf083, StandardCharsets.UTF_8);
		// same length, and on a fast machine written within the same millisecond: DBGL tells a changed file by time and size
		assertTrue(written.setLastModified(writtenBefore + 2000));
		assertFalse(org.dbgl.util.ProfileChecks.staging0831(DosboxVersionFactory.create("Staging", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
			written.getPath())));
		// test 17: values written in the file of a profile that are the same as in its DOSBox version: read from the file, DBGL
		// does not hold them. Switched to 0.83.1 with other values there: "memsize = 16" stays, "auto" is told as gone
		File newDir = new File(dir, "new");
		newDir.mkdirs();
		File newConf = new File(newDir, "dosbox.conf");
		Files.writeString(newConf.toPath(), conf083.replace("(0.83.0)", "(0.83.1)").replaceFirst("(?m)^memsize = 16", "memsize = 32").replace("keyboard_layout = auto", "keyboard_layout = gr"),
			StandardCharsets.UTF_8);
		org.dbgl.model.aggregate.DosboxVersion oldVersion = DosboxVersionFactory.create("Old", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "",
			written.getPath());
		org.dbgl.model.aggregate.DosboxVersion newVersion = DosboxVersionFactory.create("New", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", false, true, false, null, newDir.getPath(), "", "",
			newConf.getPath());
		oldVersion.setId(9001);
		newVersion.setId(9002);
		oldVersion.resetAndLoadConfiguration();
		newVersion.resetAndLoadConfiguration();
		File profileFile = new File(dir, "profile.conf");
		Files.writeString(profileFile.toPath(), "[dosbox]\nmemsize = 16\n[dos]\nkeyboard_layout = auto\n[cpu]\ncore = normal\n[autoexec]\n", StandardCharsets.UTF_8);
		org.dbgl.model.aggregate.Profile fromFile = org.dbgl.model.factory.ProfileFactory.create(oldVersion, null);
		fromFile.setConfigurationFileLocation(profileFile.getPath());
		fromFile.resetAndLoadConfiguration();
		assertFalse(fromFile.getConfiguration().hasValue("dosbox", "memsize")); // the same as in the DOSBox version: not held
		assertEquals("normal", fromFile.getConfiguration().getValue("cpu", "core"));
		assertTrue(org.dbgl.util.ProfileChecks.gone0831InFile(profileFile, oldVersion).isEmpty());
		List<String[]> inFile = org.dbgl.util.ProfileChecks.gone0831InFile(profileFile, newVersion);
		assertEquals(1, inFile.size());
		assertEquals("[dos] keyboard_layout=auto", inFile.get(0)[0] + "=" + inFile.get(0)[1]);
		assertTrue(org.dbgl.util.ProfileChecks.keepWrittenValues(profileFile, oldVersion, fromFile).isEmpty()); // not switched: nothing to do
		fromFile.switchToDosboxVersion(newVersion);
		assertTrue(org.dbgl.util.ProfileChecks.removeGone0831(fromFile).isEmpty());
		List<String[]> keptValues = org.dbgl.util.ProfileChecks.keepWrittenValues(profileFile, oldVersion, fromFile);
		assertEquals(1, keptValues.size());
		assertEquals("[dosbox] memsize=16 (32)", keptValues.get(0)[0] + "=" + keptValues.get(0)[1] + " (" + keptValues.get(0)[2] + ")");
		assertEquals("16", fromFile.getConfiguration().getValue("dosbox", "memsize"));
		assertFalse(fromFile.getConfiguration().hasValue("dos", "keyboard_layout")); // "auto" is not put back
		assertTrue(org.dbgl.util.ProfileChecks.keepWrittenValues(profileFile, oldVersion, fromFile).isEmpty());
		// test 18: what the profiles take from their DOSBox version and the new one has otherwise: memsize, not "auto" (no
		// value of 0.83.1); kept in a profile only when chosen, and only where the profile has no value of its own
		List<org.dbgl.util.SwitchChoices.Choice> inherited = org.dbgl.util.SwitchChoices.inherited(oldVersion, newVersion);
		assertEquals(1, inherited.size());
		assertEquals("dosbox.memsize 16 -> 32", inherited.get(0).section() + "." + inherited.get(0).item() + " " + inherited.get(0).oldText() + " -> " + inherited.get(0).newText());
		assertFalse(inherited.get(0).defaultKeep());
		assertTrue(org.dbgl.util.SwitchChoices.inherited(oldVersion, oldVersion).isEmpty());
		assertTrue(org.dbgl.util.SwitchChoices.inherited(oldVersion, DosboxVersionFactory.create("X", "DOSBox-X", "2026.10.01", false, true, false, null, "x", "", "", "x/dosbox.conf")).isEmpty());
		org.dbgl.model.aggregate.Profile plain = org.dbgl.model.factory.ProfileFactory.create(oldVersion, null);
		plain.switchToDosboxVersion(newVersion);
		assertTrue(org.dbgl.util.SwitchChoices.applyInherited(plain, inherited, c -> false).isEmpty());
		assertFalse(plain.getConfiguration().hasValue("dosbox", "memsize")); // not chosen: 32 from the new version
		assertEquals(1, org.dbgl.util.SwitchChoices.applyInherited(plain, inherited, c -> true).size());
		assertEquals("16", plain.getConfiguration().getValue("dosbox", "memsize"));
		org.dbgl.model.aggregate.Profile own = org.dbgl.model.factory.ProfileFactory.create(oldVersion, null);
		own.getConfiguration().setValue("dosbox", "memsize", "8");
		own.switchToDosboxVersion(newVersion);
		assertTrue(org.dbgl.util.SwitchChoices.applyInherited(own, inherited, c -> true).isEmpty());
		assertEquals("8", own.getConfiguration().getValue("dosbox", "memsize")); // its own value stays
		org.apache.commons.io.FileUtils.deleteDirectory(dir);
	}

	/** alpha 49: where the toolbar is broken into two rows */
	@Test
	public void testToolbarSplit() {
		// test 18: the window opened with a toolbar button gets the picture of the menu entry of the same function
		assertEquals("new.png", org.dbgl.gui.abstractdialog.BaseDialog.menuPicture(org.dbgl.service.ImageService.IMG_TB_NEW));
		assertEquals("about.png", org.dbgl.gui.abstractdialog.BaseDialog.menuPicture(org.dbgl.service.ImageService.IMG_TB_ABOUT));
		assertEquals(org.dbgl.service.ImageService.IMG_TB_SETTINGS, org.dbgl.gui.abstractdialog.BaseDialog.menuPicture(org.dbgl.service.ImageService.IMG_TB_SETTINGS));
		assertEquals(org.dbgl.service.ImageService.IMG_TB_ADDGAMEWIZARD, org.dbgl.gui.abstractdialog.BaseDialog.menuPicture(org.dbgl.service.ImageService.IMG_TB_ADDGAMEWIZARD));
		assertEquals(org.dbgl.service.ImageService.IMG_USB, org.dbgl.gui.abstractdialog.BaseDialog.menuPicture(org.dbgl.service.ImageService.IMG_USB));
		assertNull(org.dbgl.gui.abstractdialog.BaseDialog.menuPicture(null));
		// a b | c d | e : each button 100 wide, a line 10
		List<int[]> widths = Arrays.asList(new int[] {100, 0}, new int[] {100, 0}, new int[] {10, 1}, new int[] {100, 0}, new int[] {100, 0}, new int[] {10, 1}, new int[] {100, 0});
		List<String> keys = Arrays.asList("a", "b", null, "c", "d", null, "e");
		assertEquals("e", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(widths, keys, 450)); // the first row as full as it gets
		assertEquals("e", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(widths, keys, 410));
		assertEquals("c", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(widths, keys, 400)); // a b | c d does not fit: a b, then c d | e
		assertEquals("c", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(widths, keys, 310));
		assertNull(org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(widths, keys, 300)); // c d | e needs 310
		assertNull(org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(widths, keys, 150));
		// test 15: a wide group after the last line that fits: the row goes on into the group rather than ending far from the edge
		List<int[]> wide = Arrays.asList(new int[] {100, 0}, new int[] {10, 1}, new int[] {300, 0}, new int[] {300, 0}, new int[] {300, 0});
		List<String> wideKeys = Arrays.asList("a", null, "b", "c", "d");
		assertEquals("d", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(wide, wideKeys, 720)); // a | b c, then d
		assertEquals("c", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(wide, wideKeys, 700)); // a | b, then c d
		assertNull(org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(wide, wideKeys, 500));
		// the toolbar of test 15 at 1440: the first row ended after "random game" (1141), it can go on to "boxes" (1351)
		int[] real = {82, 76, 74, 71, -12, 78, 106, -12, 100, 71, -12, 46, 86, 50, -12, 86, 55, -12, 100, -12, 66, 35, 53, 44, 100, -12, 90, 73, -12, 61, 91, -12, 45};
		List<int[]> realWidths = new java.util.ArrayList<>();
		List<String> realKeys = new java.util.ArrayList<>();
		for (int i = 0; i < real.length; i++) {
			realWidths.add(new int[] {Math.abs(real[i]), real[i] < 0 ? 1: 0});
			realKeys.add(real[i] < 0 ? null: "k" + i);
		}
		assertEquals("k24", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(realWidths, realKeys, 1430)); // the detail view starts the second row
		assertEquals("k20", org.dbgl.gui.controls.ToolbarCustomizer.bestSplit(realWidths, realKeys, 1250)); // near enough to a line: there
		List<String> built = Arrays.asList("a", "b", "|", "c", ">", "d", "|", "e");
		assertEquals("[a, b, >, c, d, |, e]", org.dbgl.gui.controls.ToolbarCustomizer.splitAt(built, "c").toString());
		assertEquals("[a, b, |, c, d, >, e]", org.dbgl.gui.controls.ToolbarCustomizer.splitAt(built, "e").toString());
		assertEquals("[a, b, |, c, >, d, |, e]", org.dbgl.gui.controls.ToolbarCustomizer.splitAt(built, "d").toString());
		assertNull(org.dbgl.gui.controls.ToolbarCustomizer.splitAt(built, "x"));
	}

	/** alpha 49: the backups in the window that manages them: kind and version from the name, locked ones stay */
	@Test
	public void testBackupCatalog() throws Exception {
		org.dbgl.util.BackupCatalog.Kind auto = org.dbgl.util.BackupCatalog.Kind.AUTO;
		String[][] names = {{"dbgl-backup-20261114-153000.zip", "AUTO", ""}, {"dbgl-backup-2026-11-14.zip", "MANUAL", ""},
				{"before-0.101alpha49-from-0.101alpha48-20261114-153000.zip", "VERSION", "0.101alpha48"}, {"before-0.101alpha49-from-older-20261114-153000.zip", "VERSION", "older"},
				{"dbgl-backup-before-update-0.101alpha48-2026-11-14_15-30.zip", "UPDATE_DATA", "0.101alpha48"}, {"dbgl-program-0.101alpha48-2026-11-14_15-30.zip", "UPDATE_PROGRAM", "0.101alpha48"},
				{"dbgl-full-backup-before-update-0.101alpha48-2026-11-14_15-30.zip", "FULL", "0.101alpha48"}, {"dbgl-ee-0.101alpha49-update.zip", "INSTALLER", "ee-0.101alpha49"}};
		for (String[] n: names) {
			org.dbgl.util.BackupCatalog.Kind kind = org.dbgl.util.BackupCatalog.kindOf(n[0]);
			assertEquals(n[0], n[1], String.valueOf(kind));
			assertEquals(n[0], n[2], org.dbgl.util.BackupCatalog.versionInName(n[0], kind));
		}
		assertNull(org.dbgl.util.BackupCatalog.kindOf("holiday.zip"));
		assertEquals("0.101 alpha 48", org.dbgl.util.BackupCatalog.pretty("0.101alpha48"));
		assertEquals("0.101 alpha 49", org.dbgl.util.BackupCatalog.pretty("ee-0.101alpha49"));
		assertEquals("0.101 alpha 48", org.dbgl.util.BackupCatalog.pretty("0.101 alpha 48"));
		assertEquals("0.93 \u2013 0.98", org.dbgl.util.BackupCatalog.pretty("0.93-0.98")); // alpha 51
		assertEquals("< 0.92", org.dbgl.util.BackupCatalog.pretty("pre0.92"));
		assertEquals("0.99 \u2013 0.100", org.dbgl.util.BackupCatalog.pretty("0.99-0.100"));
		assertEquals("0.101 alpha", org.dbgl.util.BackupCatalog.pretty("0.101alpha"));
		assertEquals("older", org.dbgl.util.BackupCatalog.pretty("older"));
		assertNull(org.dbgl.util.BackupCatalog.kindOf("dbgl-backup-20261114-153000.zip.part"));
		assertTrue(auto.restorable());
		assertFalse(org.dbgl.util.BackupCatalog.Kind.FULL.restorable());
		File dir = Files.createTempDirectory("backups").toFile();
		try {
			File a = new File(dir, "dbgl-backup-20261101-100000.zip"), b = new File(dir, "dbgl-backup-20261102-100000.zip"), other = new File(dir, "notes.txt");
			for (File f: new File[] {a, b, other})
				Files.write(f.toPath(), new byte[123]);
			assertTrue(a.setLastModified(1000000L));
			assertTrue(b.setLastModified(2000000L));
			List<org.dbgl.util.BackupCatalog.Backup> list = org.dbgl.util.BackupCatalog.list(List.of(dir));
			assertEquals(2, list.size());
			assertEquals(b, list.get(0).file()); // the newest first
			assertEquals(123, list.get(0).size());
			assertFalse(list.get(0).locked());
			org.dbgl.util.BackupCatalog.setLocked(a, true);
			assertTrue(org.dbgl.util.BackupCatalog.isLocked(a));
			assertTrue(org.dbgl.util.BackupCatalog.list(List.of(dir)).get(1).locked());
			assertFalse(org.dbgl.util.BackupCatalog.delete(a)); // locked: stays
			assertTrue(a.isFile());
			assertTrue(org.dbgl.util.BackupCatalog.delete(b));
			assertFalse(b.exists());
			org.dbgl.util.BackupCatalog.setLocked(a, false);
			assertFalse(new File(dir, org.dbgl.util.BackupCatalog.LOCKED).exists()); // no list of nothing
			assertTrue(org.dbgl.util.BackupCatalog.delete(a));
			assertTrue(other.isFile()); // not ours: never touched
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 49: the disk space of a game folder and how it is written; the tooltips of the settings */
	@Test
	public void testDiskUsageAndSettingsTips() throws Exception {
		java.util.Locale de = java.util.Locale.GERMAN, en = java.util.Locale.ENGLISH;
		assertEquals("0 B", org.dbgl.util.DiskUsage.format(0, en));
		assertEquals("0 B", org.dbgl.util.DiskUsage.format(-5, en));
		assertEquals("1023 B", org.dbgl.util.DiskUsage.format(1023, en));
		assertEquals("1 KB", org.dbgl.util.DiskUsage.format(1024, en));
		assertEquals("740 KB", org.dbgl.util.DiskUsage.format(740 * 1024, en));
		assertEquals("1.5 MB", org.dbgl.util.DiskUsage.format(1536 * 1024, en));
		assertEquals("1,5 MB", org.dbgl.util.DiskUsage.format(1536 * 1024, de));
		assertEquals("4 MB", org.dbgl.util.DiskUsage.format(4L << 20, de));
		assertEquals("250 MB", org.dbgl.util.DiskUsage.format((250L << 20) + (300L << 10), en));
		assertEquals("1.2 GB", org.dbgl.util.DiskUsage.format((long)(1.2 * (1L << 30)), en));
		assertEquals("2048 TB", org.dbgl.util.DiskUsage.format(1L << 51, null));
		File tmp = Files.createTempDirectory("disk").toFile();
		try {
			Files.write(new File(tmp, "a.bin").toPath(), new byte[1000]);
			File sub = new File(tmp, "sub/deeper");
			assertTrue(sub.mkdirs());
			Files.write(new File(sub, "b.bin").toPath(), new byte[2345]);
			assertEquals(3345, org.dbgl.util.DiskUsage.folderSize(tmp, () -> false));
			assertEquals(0, org.dbgl.util.DiskUsage.folderSize(new File(tmp, "missing"), () -> false));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(tmp);
		}
		// one folder with many games mounted as C: (dosroot): each game counts its own folder in it
		String sep = File.separator, root = sep + "dos", other = sep + "games";
		java.util.Map<Integer, String[]> mounted = new java.util.LinkedHashMap<>();
		mounted.put(1, new String[] {root, "KEEN"});
		mounted.put(2, new String[] {root, "DOOM"});
		mounted.put(3, new String[] {root, ""}); // started from dosroot itself
		mounted.put(4, new String[] {other + sep + "ULTIMA", "BIN"}); // a folder of its own, the program in a folder of it
		mounted.put(5, new String[] {other + sep + "shared", "A"});
		mounted.put(6, new String[] {other + sep + "shared", "B"});
		mounted.put(7, new String[] {"", ""});
		assertEquals("{1=" + root + sep + "KEEN, 2=" + root + sep + "DOOM, 3=" + root + ", 4=" + other + sep + "ULTIMA, 5=" + other + sep + "shared" + sep + "A, 6=" + other + sep
				+ "shared" + sep + "B, 7=}", org.dbgl.util.DiskUsage.gameFolders(mounted, java.util.Set.of(), root).toString());
		// a single profile of a shared folder, the other one found before
		mounted.clear();
		mounted.put(8, new String[] {other + sep + "shared", "C"});
		assertEquals("{8=" + other + sep + "shared" + sep + "C}", org.dbgl.util.DiskUsage.gameFolders(mounted, java.util.Set.of(other + sep + "shared" + sep + "A"), null).toString());
		assertEquals("{8=" + other + sep + "shared}", org.dbgl.util.DiskUsage.gameFolders(mounted, java.util.Set.of(), null).toString());
		// the games folders: where the game folders of two or more profiles lie directly; not one inside another
		assertEquals("[" + root + ", " + other + "]", org.dbgl.util.DiskUsage.rootPaths(List.of(root + sep + "KEEN", root + sep + "DOOM", other + sep + "A", other + sep + "B",
			sep + "single" + sep + "GAME", root + sep + "KEEN" + sep + "ADDON1", root + sep + "KEEN" + sep + "ADDON2", "")).toString());
		assertEquals("[]", org.dbgl.util.DiskUsage.rootPaths(List.of(root + sep + "KEEN", other + sep + "A")).toString());
		// alpha 55: the DOSroot counts in any case; a games folder inside it is part of it, one that holds it takes it in
		assertEquals("[" + other + "]", org.dbgl.util.DiskUsage.rootPaths(List.of(root + sep + "KEEN"), other).toString());
		assertEquals("[" + root + "]", org.dbgl.util.DiskUsage.rootPaths(List.of(root + sep + "SUB" + sep + "A", root + sep + "SUB" + sep + "B"), root).toString());
		assertEquals("[" + root + "]", org.dbgl.util.DiskUsage.rootPaths(List.of(root + sep + "KEEN", root + sep + "DOOM"), root + sep + "KEEN").toString());
		File tree = Files.createTempDirectory("disk2").toFile();
		try {
			assertTrue(new File(tree, "A/sub").mkdirs());
			assertTrue(new File(tree, "B").mkdirs());
			Files.write(new File(tree, "loose.txt").toPath(), new byte[10]);
			Files.write(new File(tree, "A/a.bin").toPath(), new byte[100]);
			Files.write(new File(tree, "A/sub/s.bin").toPath(), new byte[1000]);
			Files.write(new File(tree, "B/b.bin").toPath(), new byte[10000]);
			String t = tree.getCanonicalPath();
			File canon = new File(t);
			assertEquals(11110, org.dbgl.util.DiskUsage.folderSize(canon, false, java.util.Set.of(), () -> false));
			assertEquals(1110, org.dbgl.util.DiskUsage.folderSize(canon, false, java.util.Set.of(t + sep + "B", t), () -> false)); // without the other game in it
			assertEquals(10, org.dbgl.util.DiskUsage.folderSize(canon, true, java.util.Set.of(), () -> false)); // dosroot: only its own files
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(tree);
		}
		// the label of an option leads to its tooltip: the whole text, or what stands around a name that was filled in
		List<String[]> tips = Arrays.asList(new String[] {"Height", null, "tip height"}, new String[] {"\"", "\" links to the page", "tip link"});
		assertEquals("tip height", org.dbgl.gui.dialog.SettingsDialog.tipFor("Height", tips));
		assertEquals("tip link", org.dbgl.gui.dialog.SettingsDialog.tipFor("\"Link 1\" links to the page", tips));
		assertNull(org.dbgl.gui.dialog.SettingsDialog.tipFor("Height of the column", tips));
		assertNull(org.dbgl.gui.dialog.SettingsDialog.tipFor("\"\" links to the page", tips));
	}

	/** alpha 49: configuration files in the profile folder that no profile uses: found by DBGL's own names only, moved, never deleted */
	@Test
	public void testOrphanConfs() throws Exception {
		File dir = Files.createTempDirectory("dbgl-orphans").toFile();
		for (String n: new String[] {"0.conf", "7.conf", "109.conf", "12.CONF", "template.conf", "setup.conf", "7.conf.bak", "x9.conf", "notes.txt"})
			Files.writeString(new File(dir, n).toPath(), "[cpu]\n# " + n);
		new File(dir, "history/109").mkdirs();
		Files.writeString(new File(dir, "history/109/original.conf").toPath(), "x");
		new File(dir, "55.conf").mkdirs(); // a folder of that name is none
		java.util.List<File> used = java.util.Arrays.asList(new File(dir, "0.conf"), new File(new File(dir, "history").getParentFile(), "./12.conf"), null, new File(dir, "elsewhere/3.conf"));
		java.util.List<File> found = org.dbgl.util.ProfileChecks.orphanConfs(dir, used);
		assertEquals(java.util.List.of("7.conf", "109.conf"), found.stream().map(File::getName).toList()); // by number, not by text
		assertTrue(org.dbgl.util.ProfileChecks.orphanConfs(new File(dir, "nothing here"), used).isEmpty());
		assertTrue(org.dbgl.util.ProfileChecks.orphanConfs(null, used).isEmpty());

		java.util.List<org.dbgl.util.ProfileFindings.Finding> told = org.dbgl.util.ProfileFindings.orphans(found, GenericTextService.getInstance());
		assertEquals(2, told.size());
		assertTrue(told.get(0).hint() && !told.get(0).fixable() && told.get(0).profile() == null && told.get(0).version() == null);
		assertEquals(org.dbgl.util.ProfileFindings.ORPHAN, told.get(0).kind());
		org.junit.Assert.assertNotEquals(told.get(0).dismissKey(), told.get(1).dismissKey());

		File sub = new File(dir, org.dbgl.util.ProfileChecks.ORPHANS_DIR);
		sub.mkdirs();
		Files.writeString(new File(sub, "7.conf").toPath(), "moved earlier"); // stays what it is
		java.util.List<File> moved = org.dbgl.util.ProfileChecks.moveOrphans(found, dir);
		assertEquals(2, moved.size());
		assertEquals("moved earlier", Files.readString(new File(sub, "7.conf").toPath()));
		assertTrue(moved.get(0).getName(), moved.get(0).getName().matches("7\\.\\d{8}-\\d{6}\\.conf"));
		assertEquals("[cpu]\n# 7.conf", Files.readString(moved.get(0).toPath()));
		assertEquals(new File(sub, "109.conf"), moved.get(1));
		assertFalse(new File(dir, "7.conf").exists() || new File(dir, "109.conf").exists());
		for (String n: new String[] {"0.conf", "12.CONF", "template.conf", "setup.conf", "7.conf.bak", "x9.conf", "notes.txt", "history/109/original.conf"})
			assertTrue(n, new File(dir, n).isFile()); // everything else where it was
		assertTrue(org.dbgl.util.ProfileChecks.orphanConfs(dir, used).isEmpty()); // the folder they went to is not looked into
		org.apache.commons.io.FileUtils.deleteQuietly(dir);
	}

	/** alpha 49: the report of switching to another DOSBox version saved as a page in the colors of the window */
	@Test
	public void testSwitchReportHtml() {
		String html = org.dbgl.util.ProfileReports.reportHtml("== Doom <II> & more\r\n[cpu]\r\n- cycles=max\r\n+ cpu_cycles=max\r\n= core=auto\r\n! check \"this\"\r\nplain line\r\n  + indented\r\n-not a change", "Title & <b>");
		assertTrue(html, html.startsWith("<!DOCTYPE html>") && html.contains("<meta charset=\"utf-8\">") && html.contains("<title>Title &amp; &lt;b&gt;</title>"));
		assertTrue(html, html.contains("<span class=\"prof\">== Doom &lt;II&gt; &amp; more</span>\n"));
		assertTrue(html, html.contains("<span class=\"sec\">[cpu]</span>\n<span class=\"del\">- cycles=max</span>\n<span class=\"add\">+ cpu_cycles=max</span>\n<span class=\"same\">= core=auto</span>\n"));
		assertTrue(html, html.contains("<span class=\"warn\">! check &quot;this&quot;</span>\nplain line\n<span class=\"add\">  + indented</span>\n-not a change\n</pre>"));
		assertFalse(html, html.contains("\r"));
		assertTrue(org.dbgl.util.ProfileReports.reportHtml("!! missing\ni  for information\n  # a comment", "t").contains("<span class=\"warn\">!! missing</span>\n<span class=\"same\">i  for information</span>\n<span class=\"same\">  # a comment</span>"));
		// the colors of a window (lighter in the dark theme) as the fixed colors of the page, by their hue
		assertEquals("#b00020", org.dbgl.util.ProfileReports.printColor(128, 0, 0));
		assertEquals("#b00020", org.dbgl.util.ProfileReports.printColor(255, 120, 120));
		assertEquals("#17731a", org.dbgl.util.ProfileReports.printColor(0, 128, 0));
		assertEquals("#17731a", org.dbgl.util.ProfileReports.printColor(120, 220, 120));
		assertEquals("#a35f00", org.dbgl.util.ProfileReports.printColor(128, 128, 0));
		assertEquals("#0b6e75", org.dbgl.util.ProfileReports.printColor(0, 128, 128));
		assertEquals("#767676", org.dbgl.util.ProfileReports.printColor(128, 128, 128));
		assertEquals("#767676", org.dbgl.util.ProfileReports.printColor(200, 200, 205));
		assertNull(org.dbgl.util.ProfileReports.printColor(-1, -1, -1));
		String styled = org.dbgl.util.ProfileReports.styledHtml("Doom <1>\r\n- a=1\r\n+ a=2\r\nplain\r\n", java.util.List.of(new int[] {17, 5, 120, 220, 120, 0}, new int[] {0, 8, -1, -1, -1, 1},
			new int[] {10, 5, 255, 120, 120, 1}, new int[] {900, 5, 0, 0, 0, 0}), "T");
		assertTrue(styled, styled.contains("<pre><span style=\"font-weight:bold\">Doom &lt;1&gt;</span>\n<span style=\"color:#b00020;font-weight:bold\">- a=1</span>\n"
			+ "<span style=\"color:#17731a\">+ a=2</span>\nplain\n</pre>"));
		assertFalse(styled, styled.contains("\r"));
		String print = org.dbgl.util.ProfileReports.forPrinting(styled, "dbgl-switch-report-2026-11-15_12-30");
		assertTrue(print, print.contains("<title>dbgl-switch-report-2026-11-15_12-30</title>") && print.contains("window.print()") && print.endsWith("</body></html>\n"));
		assertEquals("dbgl-switch-report-2026-11-15_12-30.html", org.dbgl.gui.controls.ReportSave.name("dbgl-switch-report", "html", java.time.LocalDateTime.of(2026, 11, 15, 12, 30, 59)));
		assertTrue(org.dbgl.util.ProfileReports.reportHtml("", null).contains("<pre>\n</pre>"));
	}

	/** alpha 49: a remembered setting is not offered again when the DOSBox version says the same in other words ("true" and "on") */
	@Test
	public void testSwitchMemorySameValue() throws Exception {
		org.dbgl.model.aggregate.DosboxVersion v083 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null,
			"staging083", "", "", "staging083/dosbox.conf");
		File dosboxConfFile = new File(DATA_DIR, "dosbox-staging-0.83.0.conf");
		v083.loadConfigurationData(GenericTextService.getInstance(), Files.readString(dosboxConfFile.toPath(), StandardCharsets.UTF_8), dosboxConfFile);
		org.dbgl.model.aggregate.Profile profile = org.dbgl.model.factory.ProfileFactory.create(v083, null);
		int fam = org.dbgl.model.entity.GenerationAwareConfigurable.familyIdx(profile.getGeneration());
		String on = v083.getConfiguration().getValue("dos", "ems"), off = v083.getConfiguration().getValue("ipx", "ipx");
		assertTrue(on + " " + off, org.dbgl.util.ConfTakeover.same("true", on) && org.dbgl.util.ConfTakeover.same("false", off));
		java.util.Properties memory = new java.util.Properties();
		for (String[] kv: new String[][] {{"dos|ems", "true"}, {"dos|xms", "ON"}, {"ipx|ipx", "false"}, {"dos|umb", " " + v083.getConfiguration().getValue("dos", "umb") + " "}})
			memory.setProperty(fam + "|" + kv[0], kv[1]);
		assertTrue(org.dbgl.util.SwitchMemory.restoresFrom(memory, profile).toString(), org.dbgl.util.SwitchMemory.restoresFrom(memory, profile).isEmpty());
		memory.setProperty(fam + "|dos|ems", "false"); // really another value: offered
		java.util.List<org.dbgl.util.SwitchChoices.Choice> offered = org.dbgl.util.SwitchMemory.restoresFrom(memory, profile);
		assertEquals(offered.toString(), 1, offered.size());
		assertEquals("ems", offered.get(0).item());
		assertEquals("false", offered.get(0).oldText());
	}

	/** alpha 49: what a profile only inherits from its new DOSBox version: not what it set itself, not what it keeps */
	@Test
	public void testInheritedByProfile() {
		java.util.List<org.dbgl.util.SwitchChoices.Choice> inherited = java.util.List.of(
			new org.dbgl.util.SwitchChoices.Choice(0, org.dbgl.util.SwitchChoices.Kind.INHERITED, "cpu", "core", "auto", "dynamic", -1, false),
			new org.dbgl.util.SwitchChoices.Choice(0, org.dbgl.util.SwitchChoices.Kind.INHERITED, "sdl", "window_size", "default", "960x600", -1, false),
			new org.dbgl.util.SwitchChoices.Choice(0, org.dbgl.util.SwitchChoices.Kind.INHERITED, "midi", "midiconfig", "", "0", -1, false));
		// a profile with its own core (also when it is the value of the new version: it did not take it from there)
		java.util.List<org.dbgl.util.SwitchChoices.Choice> got = org.dbgl.util.SwitchChoices.inheritedBy("[CPU]\r\nCore = dynamic\r\ncpu_cycles=20000\r\n\r\n[autoexec]\r\nmidiconfig=9\r\n", inherited, c -> false);
		assertEquals(java.util.List.of("window_size", "midiconfig"), got.stream().map(org.dbgl.util.SwitchChoices.Choice::item).toList());
		// the previous value kept for all profiles (ticked): not inherited
		got = org.dbgl.util.SwitchChoices.inheritedBy("[cpu]\ncpu_cycles=20000\n", inherited, c -> c.item().equals("core"));
		assertEquals(java.util.List.of("window_size", "midiconfig"), got.stream().map(org.dbgl.util.SwitchChoices.Choice::item).toList());
		assertEquals(3, org.dbgl.util.SwitchChoices.inheritedBy(null, inherited, c -> false).size());
		assertTrue(org.dbgl.util.SwitchChoices.inheritedBy("[cpu]\ncore=auto\n", java.util.List.of(), c -> false).isEmpty());
	}

	/** alpha 49: the log of DOSBox: lines that differ only in numbers count as the same, hexadecimal values without a digit too */
	@Test
	public void testLogSimilarLines() {
		String a = org.dbgl.gui.DosboxStatusWindow.similarityKey("LOG:  829029616 ERROR CPU:Write 0 to rom at lin=e00a0 phys=e00a0");
		assertEquals(a, org.dbgl.gui.DosboxStatusWindow.similarityKey("LOG:  829029616 ERROR CPU:Write ffff to rom at lin=e00a2 phys=e00a2"));
		assertEquals(a, org.dbgl.gui.DosboxStatusWindow.similarityKey("LOG: 1734466030 ERROR CPU:Write 20 to rom at lin=c142347e phys=c247e"));
		assertEquals(a, org.dbgl.gui.DosboxStatusWindow.similarityKey("LOG: 1 ERROR CPU:Write FFFFFFFF to rom at lin=0xC000 phys=1"));
		assertEquals("# ERROR CPU:Write # to rom at lin=# phys=#", a);
		assertFalse(a.equals(org.dbgl.gui.DosboxStatusWindow.similarityKey("LOG:  829029616 ERROR CPU:Read 0 from rom at lin=e00a0 phys=e00a0")));
		// words stay words
		assertEquals("MIDI:Opened device:mt32".replace("mt32", "mt32"), org.dbgl.gui.DosboxStatusWindow.similarityKey("LOG: MIDI:Opened device:mt32"));
		assertEquals("Loaded config file added", org.dbgl.gui.DosboxStatusWindow.similarityKey("Loaded config file added"));
	}

	/** alpha 49: what a profile inherits, listed like the other values; the file manager command; the preview of a switch in the editor */
	@Test
	public void testSwitchPreviewLines() throws Exception {
		java.util.List<org.dbgl.util.SwitchChoices.Choice> takes = java.util.List.of(
			new org.dbgl.util.SwitchChoices.Choice(0, org.dbgl.util.SwitchChoices.Kind.INHERITED, "cpu", "core", "auto", "dynamic", -1, false),
			new org.dbgl.util.SwitchChoices.Choice(0, org.dbgl.util.SwitchChoices.Kind.INHERITED, "sdl", "window_size", "default", "960x600", -1, false),
			new org.dbgl.util.SwitchChoices.Choice(0, org.dbgl.util.SwitchChoices.Kind.INHERITED, "cpu", "cpu_cycles", "3000", "20000", -1, false));
		assertEquals(java.util.List.of("[cpu]", "> core=dynamic           from X (auto)", "> cpu_cycles=20000       from X (3000)", "[sdl]", "> window_size=960x600    from X (default)"),
			org.dbgl.util.SwitchChoices.inheritedLines(takes, c -> "from X (" + c.oldText() + ")"));
		assertTrue(org.dbgl.util.SwitchChoices.inheritedLines(java.util.List.of(), c -> "").isEmpty());

		org.junit.Assert.assertArrayEquals(new String[] {"explorer.exe", "/select," + new File("a b/x.zip").getAbsolutePath()}, org.dbgl.util.SystemUtils.showInFolderCommand(new File("a b/x.zip"), true, false));
		org.junit.Assert.assertArrayEquals(new String[] {"open", "-R", new File("x.zip").getAbsolutePath()}, org.dbgl.util.SystemUtils.showInFolderCommand(new File("x.zip"), false, true));
		assertNull(org.dbgl.util.SystemUtils.showInFolderCommand(new File("x.zip"), false, false));

		assertEquals(org.eclipse.swt.SWT.COLOR_DARK_RED, org.dbgl.gui.controls.ChangePreview.colorOf("   - a=1"));
		assertEquals(org.eclipse.swt.SWT.COLOR_DARK_GREEN, org.dbgl.gui.controls.ChangePreview.colorOf("+ a=2"));
		assertEquals(org.eclipse.swt.SWT.COLOR_DARK_CYAN, org.dbgl.gui.controls.ChangePreview.colorOf("> core=dynamic    inherited"));
		assertEquals(org.eclipse.swt.SWT.COLOR_DARK_GRAY, org.dbgl.gui.controls.ChangePreview.colorOf("[cpu]"));
		assertEquals(0, org.dbgl.gui.controls.ChangePreview.colorOf("no changes"));

		// a profile of DOSBox Staging 0.83.0 with "auto" for the keyboard, switched to 0.83.1 with other defaults: nothing changes in the profile itself
		String conf = Files.readString(new File(DATA_DIR, "dosbox-staging-0.83.0.conf").toPath(), StandardCharsets.UTF_8);
		File dir = Files.createTempDirectory("dbgl-switchpreview").toFile();
		File c0 = new File(dir, "s0.conf"), c1 = new File(dir, "s1.conf");
		Files.writeString(c0.toPath(), conf, StandardCharsets.UTF_8);
		Files.writeString(c1.toPath(), conf.replace("(0.83.0)", "(0.83.1)").replaceFirst("(?m)^core = auto", "core = dynamic"), StandardCharsets.UTF_8);
		org.dbgl.model.aggregate.DosboxVersion v0 = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", false, true, false, null, dir.getPath(), "", "", c0.getPath());
		v0.setId(1);
		v0.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.DosboxVersion v1 = DosboxVersionFactory.create("DOSBox Staging 0.83.1", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", false, true, false, null, dir.getPath(), "", "", c1.getPath());
		v1.setId(2);
		v1.resetAndLoadConfiguration();
		org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(v0, null);
		p.getConfiguration().setValue("dos", "keyboard_layout", "auto");
		p.getConfiguration().setValue("cpu", "cpu_cycles", "20000");
		String before = p.getConfiguration().toString(null);
		java.util.List<String> lines = org.dbgl.gui.dialog.EditSingleProfileDialog.switchPreviewLines(p, v0, v1, true, GenericTextService.getInstance());
		assertEquals(before, p.getConfiguration().toString(null));
		org.junit.Assert.assertSame(v0, p.getDosboxVersion());
		assertTrue(lines.toString(), lines.stream().anyMatch(l -> l.startsWith("- ") && l.contains("keyboard_layout")));
		assertTrue(lines.toString(), lines.stream().anyMatch(l -> l.startsWith("> core=dynamic")));
		assertTrue(lines.toString(), lines.stream().anyMatch(l -> l.startsWith("! ")));
		assertFalse(lines.toString(), lines.stream().anyMatch(l -> l.contains("cpu_cycles")));
		org.apache.commons.io.FileUtils.deleteQuietly(dir);
	}

	/** alpha 49: files of earlier versions put in order: only the ones DBGL knows by name; the size cache moved to "cache" */
	@Test
	public void testOldFiles() throws Exception {
		File root = Files.createTempDirectory("dbgl-oldfiles").toFile();
		File program = new File(root, "program"), data = new File(root, "data"), logs = new File(data, "logs");
		new File(program, "docs").mkdirs();
		data.mkdirs();
		for (String n: new String[] {"CHANGELOG-de.txt", "CHANGELOG-en.txt", "NEU-IN-DER-EXTENDED-EDITION.txt", "NEW-IN-EXTENDED-EDITION.txt", "UPDATE-LIESMICH.txt", "COPYING", "readme.txt", "changelog.txt",
				"dbgl.jar", "freeze-20261115-123133.txt", "docs/changelog-de.txt", "docs/changelog-en.txt", "docs/whats-new-de.txt", "update-readme.txt"})
			Files.writeString(new File(program, n).toPath(), n);
		for (String n: new String[] {"freeze-20261114-010203.txt", "freeze-notes.txt", "freeze-20261114-010203.txt.bak", "menubar-check.txt", "toolbar-metrics.txt", "settings.conf", "my-notes.txt",
				"disksizes.properties"})
			Files.writeString(new File(data, n).toPath(), n);
		new File(data, "freeze-20260101-000000.txt").mkdirs(); // a folder of that name is none
		org.dbgl.util.OldFiles.Found found = org.dbgl.util.OldFiles.find(program, data);
		assertEquals(java.util.List.of("freeze-20261114-010203.txt", "menubar-check.txt", "toolbar-metrics.txt", "freeze-20261115-123133.txt"), found.toLogs().stream().map(File::getName).toList());
		// the English "what is new" has no successor in "docs" yet: it stays
		assertEquals(java.util.List.of("CHANGELOG-de.txt", "CHANGELOG-en.txt", "NEU-IN-DER-EXTENDED-EDITION.txt", "UPDATE-LIESMICH.txt"), found.toDelete().stream().map(File::getName).toList());
		assertEquals(8, found.all().size());
		assertTrue(org.dbgl.util.OldFiles.clean(found, logs).isEmpty());
		assertEquals("freeze-20261115-123133.txt", Files.readString(new File(logs, "freeze-20261115-123133.txt").toPath()));
		for (String n: new String[] {"freeze-20261114-010203.txt", "menubar-check.txt", "toolbar-metrics.txt"})
			assertTrue(n, new File(logs, n).isFile() && !new File(data, n).exists());
		for (String n: new String[] {"NEW-IN-EXTENDED-EDITION.txt", "COPYING", "readme.txt", "changelog.txt", "dbgl.jar", "docs/changelog-de.txt", "docs/changelog-en.txt", "docs/whats-new-de.txt", "update-readme.txt"})
			assertTrue(n, new File(program, n).isFile());
		for (String n: new String[] {"freeze-notes.txt", "freeze-20261114-010203.txt.bak", "settings.conf", "my-notes.txt", "disksizes.properties"})
			assertTrue(n, new File(data, n).isFile());
		assertFalse(new File(program, "CHANGELOG-de.txt").exists() || new File(program, "NEU-IN-DER-EXTENDED-EDITION.txt").exists());
		assertTrue(org.dbgl.util.OldFiles.find(program, data).isEmpty()); // nothing left, also not what is in "logs" now
		// a portable DBGL: program and data in one folder, each file once; without a program folder only the data folder
		Files.writeString(new File(data, "menubar-check.txt").toPath(), "x");
		assertEquals(1, org.dbgl.util.OldFiles.find(data, data).toLogs().size());
		assertEquals(1, org.dbgl.util.OldFiles.find(null, data).all().size());
		assertTrue(org.dbgl.util.OldFiles.find(null, null).isEmpty());
		// the old "how to install" stays as long as the new one is not there
		Files.writeString(new File(program, "UPDATE-LIESMICH.txt").toPath(), "x");
		new File(program, "update-readme.txt").delete();
		assertTrue(org.dbgl.util.OldFiles.find(program, null).toDelete().isEmpty());
		assertEquals(4, org.dbgl.util.OldFiles.DOCS.size());

		// the sizes of the game folders: from the data folder into its folder "cache", once
		java.lang.reflect.Method file = org.dbgl.util.DiskUsage.class.getDeclaredMethod("file", File.class);
		file.setAccessible(true);
		File moved = (File)file.invoke(null, data);
		assertEquals(new File(new File(data, "cache"), "disksizes.properties"), moved);
		assertEquals("disksizes.properties", Files.readString(moved.toPath()));
		assertFalse(new File(data, "disksizes.properties").exists());
		Files.writeString(new File(data, "disksizes.properties").toPath(), "older");
		assertEquals(moved, file.invoke(null, data));
		assertEquals("disksizes.properties", Files.readString(moved.toPath())); // the one in "cache" stays, the other one goes
		assertFalse(new File(data, "disksizes.properties").exists());
		org.apache.commons.io.FileUtils.deleteQuietly(root);
	}
	/** alpha 50: letters typed in the list of profiles (a virtual table does not search by itself) */
	@Test
	public void testListTypeAhead() {
		String[] titles = {"Alone in the Dark", "Doom", "Doom II", "Duke Nukem 3D", "Dune", null, "Wolfenstein 3D"};
		java.util.function.IntFunction<String> label = i -> titles[i];
		StringBuilder typed = new StringBuilder();
		// one letter: the next row with it after the selected one, going round
		assertEquals(1, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'd', -1, titles.length, label));
		assertEquals(2, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'D', 1, titles.length, label));
		assertEquals(3, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'd', 2, titles.length, label));
		assertEquals(4, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'd', 3, titles.length, label));
		assertEquals(1, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'd', 4, titles.length, label));
		// more letters: the beginning typed so far, from the selected row on (it stays if it fits)
		typed.setLength(0);
		assertEquals(1, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'd', 0, titles.length, label));
		assertEquals(3, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'u', 1, titles.length, label));
		assertEquals(4, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'n', 3, titles.length, label));
		assertEquals("dun", typed.toString());
		// a letter nothing begins with is dropped, the list stays where it is
		assertEquals(-1, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'x', 4, titles.length, label));
		assertEquals("dun", typed.toString());
		assertEquals(4, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'e', 4, titles.length, label));
		// nothing with the letter at all, an empty list, a row without a text
		typed.setLength(0);
		assertEquals(-1, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'z', 2, titles.length, label));
		typed.setLength(0);
		assertEquals(-1, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'a', -1, 0, label));
		typed.setLength(0);
		assertEquals(6, org.dbgl.gui.controls.ProfilesList.typeAhead(typed, 'w', 4, titles.length, label));
		assertEquals(0, org.dbgl.gui.controls.ProfilesList.typeAhead(new StringBuilder(), '\u00c4', 3, 1, x -> "\u00e4rger"));
	}
	/** alpha 50: values of DOSBox 0.74 that DOSBox Staging has under another name, taken over as what they mean there */
	@Test
	public void testTakeoverClassicValues() {
		String target = "# This is the configuration file for dosbox-staging (0.83.0).\n[sdl]\noutput = opengl\n[cpu]\n# CPU type. Possible values:\n#\n#   auto:  x\n#   386:  x\n#   386_fast:  x\n#   486:  x\n#   pentium:  x\n#\ncputype = auto\n"
				+ "[midi]\n# Possible values:\n#\n#   port:  x\n#   mt32:  x\n#   none:  x\n#\nmididevice = port\n[joystick]\n# Possible values:\n#\n#   auto:  x\n#   hidden:  x\n#   disabled:  x\n#\njoysticktype = auto\n[mouse]\nmouse_capture = onclick\n";
		String classic = "# This is the configuration file for DOSBox 0.74-3. (Please use the latest version of DOSBox)\n[sdl]\nautolock=false\n[cpu]\ncputype=%s\n[midi]\nmididevice=%s\n[joystick]\njoysticktype=%s\n";
		java.util.function.BiFunction<String, String, org.dbgl.util.ConfTakeover.Row> row = (text, item) -> org.dbgl.util.ConfTakeover.compare(text, target).stream().filter(r -> r.item().equals(item))
				.findFirst().orElse(null);
		String[][] cpu = {{"386_slow", "386"}, {"486_slow", "486"}, {"pentium_slow", "pentium"}}; // as DOSBox Staging 0.83.1 says in its log
		for (String[] c: cpu) {
			org.dbgl.util.ConfTakeover.Row r = row.apply(String.format(classic, c[0], "default", "auto"), "cputype");
			assertEquals(c[1], r.oldValue());
			assertEquals(c[0], r.from()); // told as "earlier ..."
			assertEquals(org.dbgl.util.ConfTakeover.State.OWN, r.state());
		}
		assertEquals("port", row.apply(String.format(classic, "auto", "win32", "auto"), "mididevice") == null ? "port": "changed"); // the same as the new file has: nothing to take over
		String otherPort = target.replace("mididevice = port", "mididevice = mt32");
		org.dbgl.util.ConfTakeover.Row midi = org.dbgl.util.ConfTakeover.compare(String.format(classic, "auto", "alsa", "auto"), otherPort).stream().filter(r -> r.item().equals("mididevice")).findFirst().orElse(null);
		assertEquals("port", midi.oldValue());
		assertEquals("alsa", midi.from());
		org.dbgl.util.ConfTakeover.Row joy = row.apply(String.format(classic, "auto", "default", "none"), "joysticktype");
		assertEquals("disabled", joy.oldValue());
		// "386" DOSBox Staging takes as its own "386", without a word: so does DBGL
		org.dbgl.util.ConfTakeover.Row plain = row.apply(String.format(classic, "386", "default", "auto"), "cputype");
		assertEquals("386", plain.oldValue());
		assertNull(plain.from());
		// output, machine, pcspeaker: what DOSBox Staging uses for them
		String more = "# This is the configuration file for dosbox-staging (0.83.1).\n[sdl]\n# Possible values:\n#\n#   opengl:  x\n#   texture:  x\n#\noutput = texture\n[dosbox]\n# Possible values:\n#\n#   svga_s3:  x\n#   svga_paradise:  x\n#\nmachine = svga_s3\n"
				+ "[speaker]\n# Possible values:\n#\n#   impulse:  x\n#   discrete:  x\n#   none:  x\n#   off:  x\n#\npcspeaker = impulse\n";
		String classic2 = "# This is the configuration file for DOSBox 0.74-3. (Please use the latest version of DOSBox)\n[sdl]\noutput=%s\n[dosbox]\nmachine=vgaonly\n[speaker]\npcspeaker=false\n";
		org.dbgl.util.ConfTakeover.Row nb = org.dbgl.util.ConfTakeover.compare(String.format(classic2, "openglnb"), more).stream().filter(x -> x.item().equals("output")).findFirst().orElse(null);
		assertEquals("opengl", nb.oldValue());
		assertEquals("openglnb", nb.from());
		// "surface" is the default of DOSBox 0.74: an old default is shown as that and not converted
		org.dbgl.util.ConfTakeover.Row surface = org.dbgl.util.ConfTakeover.compare(String.format(classic2, "surface"), more).stream().filter(x -> x.item().equals("output")).findFirst().orElse(null);
		assertEquals(org.dbgl.util.ConfTakeover.State.OLD_DEFAULT, surface.state());
		List<org.dbgl.util.ConfTakeover.Row> rows2 = org.dbgl.util.ConfTakeover.compare(String.format(classic2, "ddraw"), more);
		assertEquals("svga_paradise", rows2.stream().filter(x -> x.item().equals("machine")).findFirst().get().oldValue());
		assertEquals("off", rows2.stream().filter(x -> x.item().equals("pcspeaker")).findFirst().get().oldValue());
		org.dbgl.util.ConfTakeover.Row ddraw = rows2.stream().filter(x -> x.item().equals("output")).findFirst().get();
		assertEquals("ddraw", ddraw.oldValue()); // invalid for DOSBox Staging: not converted, not preselected
		assertEquals(org.dbgl.util.ConfTakeover.State.NOT_LISTED, ddraw.state());
		// a new file that still has the old name keeps it (DOSBox Staging 0.81: "pentium_slow")
		String target081 = "# This is the configuration file for dosbox-staging (0.81.2).\n[cpu]\n# CPU type. Possible values:\n#\n#   auto:  x\n#   386:  x\n#   pentium_slow:  x\n#   pentium:  x\n#\ncputype = auto\n";
		org.dbgl.util.ConfTakeover.Row old081 = org.dbgl.util.ConfTakeover.compare(String.format(classic, "pentium_slow", "default", "auto"), target081).stream().filter(r -> r.item().equals("cputype")).findFirst().orElse(null);
		assertEquals("pentium_slow", old081.oldValue());
		assertNull(old081.from());
		// a value without a twin stays as it is: not among the values of the new file
		org.dbgl.util.ConfTakeover.Row prefetch = row.apply(String.format(classic, "386_prefetch", "default", "auto"), "cputype");
		assertEquals("386_prefetch", prefetch.oldValue());
		assertEquals(org.dbgl.util.ConfTakeover.State.NOT_LISTED, prefetch.state());
		// "autolock = false": shown with mouse_capture, to be set by hand
		org.dbgl.util.ConfTakeover.Row lock = row.apply(String.format(classic, "auto", "default", "auto"), "autolock");
		assertEquals(org.dbgl.util.ConfTakeover.State.MANUAL, lock.state());
		assertEquals("[mouse] mouse_capture", lock.from());
		// from a file of DOSBox Staging itself nothing is renamed: its "386" is the "386" of the new file
		String staging = "# This is the configuration file for dosbox-staging (0.82.2).\n[cpu]\ncputype = 386\n";
		org.dbgl.util.ConfTakeover.Row same = org.dbgl.util.ConfTakeover.compare(staging, target).stream().filter(r -> r.item().equals("cputype")).findFirst().orElse(null);
		assertEquals("386", same.oldValue());
		assertNull(same.from());
	}

	/** alpha 50: the configuration file of a DOSBox version names an older version than its entry */
	@Test
	public void testDosboxConfOlder() throws Exception {
		File dir = Files.createTempDirectory("dbglolder").toFile();
		File conf = new File(dir, "dosbox-staging.conf");
		Files.writeString(conf.toPath(), "# This is the configuration file for dosbox-staging (0.83.0).\n[sdl]\nfullscreen = off\n", StandardCharsets.UTF_8);
		java.util.function.Function<String, Boolean> told = version -> {
			org.dbgl.model.aggregate.DosboxVersion db = DosboxVersionFactory.create("Staging", SettingsService.STAGING_DOSBOX_FAM.title_, version, false, true, false, null, dir.getPath(), "", "", conf.getPath());
			return org.dbgl.util.ProfileChecks.dosboxVersionHints(db).stream().anyMatch(p -> p.key().equals("dosboxconfolder"));
		};
		assertTrue(told.apply("0.83.1"));
		assertFalse(told.apply("0.83.0"));
		assertFalse(told.apply("0.83.0-abc12")); // the same release
		assertFalse(told.apply("0.82.2")); // a newer file under an older entry: put right at the start of DBGL
		assertEquals("0.83.0", org.dbgl.util.ProfileChecks.releaseOf("0.83.0 (git)"));
		assertEquals("2026.10.01", org.dbgl.util.ProfileChecks.releaseOf("2026.10.01 SDL2"));
		assertFalse(told.apply("r4483")); // no release number to compare
	}
	/** alpha 55: the languages of a game in one form, and the fields of a profile */
	@Test
	public void testGameVersionAndLanguages() {
		assertEquals("De,En,Fr", org.dbgl.model.aggregate.Profile.normalizeLanguages("de, EN; fr"));
		assertEquals("De", org.dbgl.model.aggregate.Profile.normalizeLanguages(" DE "));
		assertEquals("De,En", org.dbgl.model.aggregate.Profile.normalizeLanguages("De/En De"));
		// the same order for every profile, and codes of ISO 639-1 only
		assertEquals("De,En,Fr", org.dbgl.model.aggregate.Profile.normalizeLanguages("fr en de"));
		assertEquals("De", org.dbgl.model.aggregate.Profile.normalizeLanguages("deutsch, de, ger, xx"));
		assertEquals(List.of("deutsch", "ger", "xx"), org.dbgl.model.aggregate.Profile.invalidLanguages("deutsch, de, ger, xx"));
		assertTrue(org.dbgl.model.aggregate.Profile.invalidLanguages("De,En").isEmpty());
		assertEquals("", org.dbgl.model.aggregate.Profile.normalizeLanguages(" , "));
		// the two columns are shown by default: an order of the columns saved before them is fitted, not refused
		org.junit.Assert.assertArrayEquals(new int[] {2, 0, 1, 3, 4}, org.dbgl.gui.controls.ProfilesList.validOrder(new int[] {2, 0, 1}, 5));
		org.junit.Assert.assertArrayEquals(new int[] {1, 0}, org.dbgl.gui.controls.ProfilesList.validOrder(new int[] {3, 1, 1, 0, 7}, 2));
		org.junit.Assert.assertArrayEquals(new int[] {0, 1, 2}, org.dbgl.gui.controls.ProfilesList.validOrder(null, 3));
		org.dbgl.model.aggregate.Profile p = new org.dbgl.model.aggregate.Profile();
		assertNull(p.getGameVersion()); // not read: left as it is when saving
		assertEquals("", p.getGameVersionText());
		p.setGameVersionText(" patched 1.07 ");
		p.setLanguagesText("en,de");
		assertEquals("patched 1.07", p.getGameVersion());
		assertEquals("De,En", p.getLanguages());
	}

	/** alpha 50: the condition of a filter in words */
	@Test
	public void testFilterInWords() {
		org.dbgl.service.ITextService text = org.dbgl.service.TextService.getInstance();
		java.util.Map<String, String> names = java.util.Map.of("GAM.TITLE", "Title", "DEV.NAME", "Developer", "GAM.FAVORITE", "Favorite", "GAM.SETUP", "Setup", "GAM.STATS_LASTRUN", "Last run", "SER.NAME",
			"Series", "GAM.DBVERSION_ID", "DOSBox version", "YR.YEAR", "Year", "INF.VERSION", "Version", "INF.LANGUAGES", "Languages");
		java.util.function.Function<String, String> words = c -> org.dbgl.util.FilterText.readable(c, names::get, id -> id == 3 ? "Staging 0.83": null, text);
		String and = text.get("dialog.filter.read.and"), or = text.get("dialog.filter.read.or");
		assertEquals(text.get("dialog.filter.read.contains", new Object[] {"Title", "JURASSIC"}), words.apply("UPPER(GAM.TITLE) LIKE '%JURASSIC%'"));
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"Developer", "id Software"}), words.apply("DEV.NAME='id Software'"));
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"Developer", "Sid's"}), words.apply("DEV.NAME='Sid''s'"));
		assertEquals(text.get("dialog.filter.read.empty", new Object[] {"Developer"}), words.apply("DEV.NAME=''"));
		assertEquals(text.get("dialog.filter.read.yes", new Object[] {"Favorite"}), words.apply("GAM.FAVORITE=true"));
		assertEquals(text.get("dialog.filter.read.no", new Object[] {"Favorite"}), words.apply("GAM.FAVORITE=false"));
		assertEquals(text.get("dialog.filter.read.notempty", new Object[] {"Setup"}), words.apply("GAM.SETUP<>''"));
		assertEquals(text.get("dialog.filter.read.empty", new Object[] {"Setup"}), words.apply("(GAM.SETUP IS NULL OR GAM.SETUP='')"));
		assertEquals(text.get("dialog.filter.read.empty", new Object[] {"Last run"}), words.apply("GAM.STATS_LASTRUN IS NULL"));
		assertEquals(text.get("dialog.filter.read.on", new Object[] {"Last run", "2026-11-05"}), words.apply("YEAR(GAM.STATS_LASTRUN)=2026 AND MONTH(GAM.STATS_LASTRUN)=11 AND DAYOFMONTH(GAM.STATS_LASTRUN)=5"));
		assertEquals(text.get("dialog.filter.read.selected", new Object[] {"3"}), words.apply("GAM.ID IN (4,17,23)"));
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"Series", "Commander Keen"}), words.apply("GAM.ID IN (SELECT SER.GAME_ID FROM SERIES SER WHERE SER.NAME='Commander Keen')"));
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"DOSBox version", "Staging 0.83"}), words.apply("GAM.DBVERSION_ID=3"));
		// alpha 55: the version of the game and one of its languages
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"Version", "patched 1.07"}), words.apply("GAM.ID IN (SELECT INF.GAME_ID FROM GAMEINFO INF WHERE INF.VERSION='patched 1.07')"));
		assertEquals(text.get("dialog.filter.read.contains", new Object[] {"Languages", "De"}),
			words.apply("GAM.ID IN (SELECT INF.GAME_ID FROM GAMEINFO INF WHERE ','||INF.LANGUAGES||',' LIKE '%,De,%')"));
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"DOSBox version", "8"}), words.apply("GAM.DBVERSION_ID=8")); // not known: its number
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"Year", "1993"}), words.apply("YR.YEAR='1993'"));
		// joined as the window writes them, over several lines
		String a = text.get("dialog.filter.read.is", new Object[] {"Developer", "Apogee"}), b = text.get("dialog.filter.read.is", new Object[] {"Developer", "Sierra"}),
				c = text.get("dialog.filter.read.contains", new Object[] {"Title", "QUEST"});
		assertEquals("(" + a + " " + or + " " + b + ") " + and + " (" + c + ")", words.apply("(DEV.NAME='Apogee'\n\tOR DEV.NAME='Sierra')\nAND\n(UPPER(GAM.TITLE) LIKE '%QUEST%')"));
		// a field without a name for the user keeps its own
		assertEquals(text.get("dialog.filter.read.is", new Object[] {"GAM.CUSTOM9", "5"}), words.apply("GAM.CUSTOM9=5"));
		// "AND" inside a value is a value
		assertEquals(text.get("dialog.filter.read.contains", new Object[] {"Title", "ROCK AND ROLL"}), words.apply("UPPER(GAM.TITLE) LIKE '%ROCK AND ROLL%'"));
		// what this class does not know is not guessed at
		assertNull(words.apply("GAM.STATS_RUNS > 10"));
		assertNull(words.apply("UPPER(GAM.TITLE) LIKE '%DOOM%' AND NOT GAM.FAVORITE=true"));
		assertNull(words.apply("LENGTH(GAM.TITLE) = 4"));
		assertNull(words.apply(""));
		assertNull(words.apply(null));
		assertNull(words.apply("/* dbgl: profiles with problems */"));
	}
	/** alpha 50: the way back from a USB stick: play time, new and changed files; what changed on both sides stays */
	@Test
	public void testStickReturn() throws Exception {
		File base = Files.createTempDirectory("dbglstick").toFile();
		File stick = new File(base, "stick/DBGL"), game = new File(base, "main/games/DOOM"), captures = new File(base, "main/captures/7"), data = new File(base, "main/data");
		File image = new File(base, "main/images/cd.iso");
		for (File d: new File[] {new File(stick, "dosroot/DOOM"), new File(stick, "captures/7"), new File(stick, "dosroot/img"), game, captures, data, image.getParentFile()})
			assertTrue(d.mkdirs());
		long created = System.currentTimeMillis() - 3_600_000L, old = created - 86_400_000L, later = created + 600_000L;
		java.util.function.BiConsumer<File, String> write = (f, s) -> {
			try {
				Files.writeString(f.toPath(), s, StandardCharsets.UTF_8);
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
		};
		// as the stick was made: the same files on both sides, older than the stick
		String[] names = {"DOOM.EXE", "SAVE0.DSG", "BOTH.DSG", "HERE.CFG", "MOVED.DAT"};
		for (String n: names) {
			write.accept(new File(game, n), "as it was " + n);
			write.accept(new File(stick, "dosroot/DOOM/" + n), "as it was " + n);
			assertTrue(new File(game, n).setLastModified(old) && new File(stick, "dosroot/DOOM/" + n).setLastModified(old));
		}
		write.accept(image, "image");
		write.accept(new File(stick, "dosroot/img/cd.iso"), "image");
		assertTrue(image.setLastModified(old) && new File(stick, "dosroot/img/cd.iso").setLastModified(old));
		// played on the stick: a saved game changed, a new one, a screenshot
		write.accept(new File(stick, "dosroot/DOOM/SAVE0.DSG"), "played on the stick");
		assertTrue(new File(stick, "dosroot/DOOM/SAVE0.DSG").setLastModified(later));
		write.accept(new File(stick, "dosroot/DOOM/SAVE1.DSG"), "new on the stick");
		write.accept(new File(stick, "captures/7/doom_001.png"), "picture");
		// changed on both sides
		write.accept(new File(stick, "dosroot/DOOM/BOTH.DSG"), "stick");
		write.accept(new File(game, "BOTH.DSG"), "here!");
		assertTrue(new File(stick, "dosroot/DOOM/BOTH.DSG").setLastModified(later) && new File(game, "BOTH.DSG").setLastModified(later + 5000));
		// changed only here: stays
		write.accept(new File(game, "HERE.CFG"), "changed here");
		assertTrue(new File(game, "HERE.CFG").setLastModified(later));
		// the same content with another time (a tool that sets the time when it unpacks): no change
		assertTrue(new File(stick, "dosroot/DOOM/MOVED.DAT").setLastModified(later));

		java.util.Map<Integer, java.util.Map.Entry<org.dbgl.util.StickReturn.Stats, String>> profiles = new java.util.LinkedHashMap<>();
		profiles.put(7, java.util.Map.entry(new org.dbgl.util.StickReturn.Stats(3, 1000, old), "Doom | the first"));
		profiles.put(8, java.util.Map.entry(new org.dbgl.util.StickReturn.Stats(1, 50, old), "Gone"));
		profiles.put(9, java.util.Map.entry(new org.dbgl.util.StickReturn.Stats(0, 0, 0), "Not played"));
		java.util.Map<String, File> paths = new java.util.LinkedHashMap<>();
		paths.put("dosroot/DOOM/", game);
		paths.put("captures/7", captures);
		paths.put("dosroot/img/cd.iso", image);
		assertFalse(org.dbgl.util.StickReturn.isStick(stick));
		Files.write(new File(stick, org.dbgl.util.StickReturn.MANIFEST).toPath(), org.dbgl.util.StickReturn.manifest("stick-1", created, profiles, paths, data, new File(base, "main/games")));
		assertTrue(org.dbgl.util.StickReturn.isStick(stick));
		// what lies in the DOSroot is written from there on, what lies elsewhere with its whole path
		String written = Files.readString(new File(stick, org.dbgl.util.StickReturn.MANIFEST).toPath());
		assertTrue(written.contains("dosroot/DOOM|@dosroot/DOOM") && written.contains("captures/7|") && !written.contains("@dosroot/cd.iso"));
		java.util.Map<Integer, String> here = java.util.Map.of(7, "Doom | the first", 8, "Another game with this number", 9, "Not played");

		// DBGL on the stick has not said anything yet: the files only
		org.dbgl.util.StickReturn.Plan plan = org.dbgl.util.StickReturn.plan(stick, here, data, new File(base, "main/games"));
		assertFalse(plan.stateThere());
		assertTrue(plan.stats().isEmpty());
		assertEquals(3, plan.files().size());

		java.util.Map<Integer, org.dbgl.util.StickReturn.Stats> played = new java.util.LinkedHashMap<>();
		played.put(7, new org.dbgl.util.StickReturn.Stats(5, 4600, later));
		played.put(8, new org.dbgl.util.StickReturn.Stats(2, 80, later));
		played.put(9, new org.dbgl.util.StickReturn.Stats(0, 0, 0));
		org.dbgl.util.StickReturn.writeState(stick, played);
		org.dbgl.util.StickReturn.writeState(data, played); // no stick: nothing is written
		assertFalse(new File(data, org.dbgl.util.StickReturn.STATE).exists());

		plan = org.dbgl.util.StickReturn.plan(stick, here, data, new File(base, "main/games"));
		assertTrue(plan.stateThere());
		assertEquals(1, plan.stats().size());
		assertEquals(7, plan.stats().get(0).id());
		assertEquals(2, plan.stats().get(0).runs());
		assertEquals(3600, plan.stats().get(0).seconds());
		assertEquals("Doom | the first", plan.stats().get(0).title());
		assertEquals(java.util.List.of("Gone"), plan.gone()); // the number is another profile here now
		java.util.Map<String, Boolean> actions = new java.util.TreeMap<>();
		plan.files().forEach(f -> actions.put(f.to().getName(), f.replaces()));
		assertEquals("{SAVE0.DSG=true, SAVE1.DSG=false, doom_001.png=false}", actions.toString());
		assertEquals(java.util.List.of(new File(game, "BOTH.DSG")), plan.conflicts());
		// alpha 50, the preview: groups with an empty line between them; only the play times and the files can be chosen
		// a group per game: the folder of its program and that of its screenshots tell which file belongs to it
		java.util.Map<File, String> gameFolders = java.util.Map.of(game, "Doom | the first", captures, "Doom | the first");
		List<org.dbgl.gui.controls.StickReturnPreview.Row> preview = org.dbgl.gui.controls.StickReturnPreview.rows(plan, org.dbgl.service.TextService.getInstance(), gameFolders, data, new File(base, "main/games"));
		assertEquals("HEADING STAT NEW NEW CHANGED CONFLICT EMPTY HEADING GONE", preview.stream().map(r -> r.kind().name()).collect(java.util.stream.Collectors.joining(" ")));
		assertEquals("Doom | the first", preview.get(0).text());
		assertEquals(4, preview.stream().filter(r -> r.what() != null).count());
		assertTrue(preview.stream().allMatch(r -> (r.size() >= 0) == (r.what() instanceof org.dbgl.util.StickReturn.FileAction)));
		assertEquals("new on the stick".length(), preview.stream().filter(r -> r.text().endsWith("SAVE1.DSG")).findFirst().get().size());
		// nothing known about the games: the files in a group of their own, what was played under its title
		preview = org.dbgl.gui.controls.StickReturnPreview.rows(plan, org.dbgl.service.TextService.getInstance(), java.util.Map.of(), data, new File(base, "main/games"));
		assertEquals("HEADING STAT EMPTY HEADING NEW NEW CHANGED CONFLICT EMPTY HEADING GONE", preview.stream().map(r -> r.kind().name()).collect(java.util.stream.Collectors.joining(" ")));
		// which game: the nearest folder of a game above; else the folder above that holds one game only; not above the stops
		File g = new File(base, "g").getAbsoluteFile();
		java.util.Map<File, String> owners = java.util.Map.of(new File(g, "A/BIN"), "A", new File(g, "B"), "B", new File(g, "B/ADDON"), "B addon");
		assertEquals("A", org.dbgl.gui.controls.StickReturnPreview.gameOf(new File(g, "A/BIN/SUB/x.sav"), owners, g));
		assertEquals("A", org.dbgl.gui.controls.StickReturnPreview.gameOf(new File(g, "A/SAVE/x.sav"), owners, g));
		assertEquals("B addon", org.dbgl.gui.controls.StickReturnPreview.gameOf(new File(g, "B/ADDON/x.sav"), owners, g));
		assertEquals("B", org.dbgl.gui.controls.StickReturnPreview.gameOf(new File(g, "B/x.sav"), owners, g));
		assertNull(org.dbgl.gui.controls.StickReturnPreview.gameOf(new File(g, "x.sav"), owners, g));
		assertNull(org.dbgl.gui.controls.StickReturnPreview.gameOf(new File(g, "C/x.sav"), owners, g));
		assertNull(org.dbgl.gui.controls.StickReturnPreview.gameOf(new File(g, "x.sav"), java.util.Map.of(new File(g, "A"), "A"), g)); // the stop itself is not asked
		assertEquals("captures" + File.separator + "7" + File.separator + "a.png", org.dbgl.gui.controls.StickReturnPreview.shown(new File(g, "captures/7/a.png"), g, new File(g, "dosroot")));
		assertEquals("games" + File.separator + "A" + File.separator + "a.sav", org.dbgl.gui.controls.StickReturnPreview.shown(new File(base, "elsewhere/games/A/a.sav").getAbsoluteFile(), g, new File(base, "elsewhere/games").getAbsoluteFile()));
		assertEquals(java.util.Set.of(7, 8, 9), org.dbgl.util.StickReturn.profilesOf(stick));
		assertTrue(preview.stream().allMatch(r -> (r.what() != null) == java.util.EnumSet.of(org.dbgl.gui.controls.StickReturnPreview.Kind.STAT, org.dbgl.gui.controls.StickReturnPreview.Kind.NEW, org.dbgl.gui.controls.StickReturnPreview.Kind.CHANGED).contains(r.kind())));
		org.dbgl.util.StickReturn.Plan part = org.dbgl.gui.controls.StickReturnPreview.chosen(plan, java.util.List.of(plan.files().get(0)));
		assertTrue(part.stats().isEmpty());
		assertEquals(java.util.List.of(plan.files().get(0)), part.files());
		assertEquals(plan.conflicts(), part.conflicts());
		assertEquals(plan.gone(), part.gone());
		assertEquals(plan.stickId(), part.stickId());
		part = org.dbgl.gui.controls.StickReturnPreview.chosen(plan, java.util.List.of());
		assertTrue(part.stats().isEmpty() && part.files().isEmpty());
		List<Object> all = new java.util.ArrayList<>(plan.stats());
		all.addAll(plan.files());
		part = org.dbgl.gui.controls.StickReturnPreview.chosen(plan, all);
		assertEquals(plan.stats(), part.stats());
		assertEquals(plan.files(), part.files());

		File backup = new File(data, "backups/stick-return-test");
		assertTrue(org.dbgl.util.StickReturn.copy(plan, backup).isEmpty());
		assertEquals("played on the stick", Files.readString(new File(game, "SAVE0.DSG").toPath()));
		assertEquals("new on the stick", Files.readString(new File(game, "SAVE1.DSG").toPath()));
		assertEquals("picture", Files.readString(new File(captures, "doom_001.png").toPath()));
		assertEquals("here!", Files.readString(new File(game, "BOTH.DSG").toPath()));
		assertEquals("changed here", Files.readString(new File(game, "HERE.CFG").toPath()));
		// the file that was replaced is kept, under its path
		File kept = new File(backup, org.dbgl.util.StickReturn.backupName(new File(game, "SAVE0.DSG")));
		assertEquals("as it was SAVE0.DSG", Files.readString(kept.toPath()));
		assertEquals("C/Games/SAVE.DSG", org.dbgl.util.StickReturn.backupName(new File("C:\\Games\\SAVE.DSG")).replaceFirst("^.*?C/", "C/"));
		org.dbgl.util.StickReturn.remember(plan, data, java.util.List.of(7));

		// again: nothing is added twice, the files are the same now; the conflict is still told
		plan = org.dbgl.util.StickReturn.plan(stick, here, data, new File(base, "main/games"));
		assertTrue(plan.stats().isEmpty());
		assertTrue(plan.files().isEmpty());
		assertEquals(1, plan.conflicts().size());
		// played on: only what came since
		played.put(7, new org.dbgl.util.StickReturn.Stats(6, 5000, later + 1000));
		org.dbgl.util.StickReturn.writeState(stick, played);
		plan = org.dbgl.util.StickReturn.plan(stick, here, data, new File(base, "main/games"));
		assertEquals(1, plan.stats().get(0).runs());
		assertEquals(400, plan.stats().get(0).seconds());
		// a folder that is no stick
		assertFalse(org.dbgl.util.StickReturn.isStick(base));
		assertNull(org.dbgl.util.StickReturn.Stats.of("nonsense"));
		org.apache.commons.io.FileUtils.deleteQuietly(base);
	}
	/** alpha 50: which program starts a game and which one sets it up, for the wizard */
	@Test
	public void testGameFileDetection() {
		java.util.function.BiFunction<String, String[], String> main = (title, names) -> {
			List<File> files = java.util.Arrays.stream(names).map(n -> new File("C:/tmp/game/" + n)).collect(java.util.stream.Collectors.toList());
			int i = org.dbgl.util.DosGameUtils.findMostLikelyMainIndex(title, files);
			return i < 0 ? null: names[i];
		};
		java.util.function.Function<String[], String> setup = names -> {
			List<File> files = java.util.Arrays.stream(names).map(n -> new File("C:/tmp/game/" + n)).collect(java.util.stream.Collectors.toList());
			int i = org.dbgl.util.DosGameUtils.findSetupIndex(files);
			return i < 0 ? null: names[i];
		};
		assertEquals("KEEN4E.EXE", main.apply("Commander Keen 4: Secret of the Oracle", new String[] {"CATALOG.EXE", "KEEN4E.EXE", "ORDER.FRM.EXE"}));
		assertEquals("UW.EXE", main.apply("Ultima Underworld: The Stygian Abyss", new String[] {"UINSTALL.EXE", "UW.EXE", "UWSOUND.EXE", "DATA/CNV.EXE"}));
		assertEquals("DOOM2.EXE", main.apply("Doom II", new String[] {"DM.EXE", "DOOM2.EXE", "DWANGO.EXE", "IPXSETUP.EXE", "SERSETUP.EXE", "SETUP.EXE"}));
		assertEquals("MONKEY.EXE", main.apply("The Secret of Monkey Island", new String[] {"INSTALL.EXE", "MONKEY.EXE", "IMUSE.EXE"}));
		assertEquals("WAR2.EXE", main.apply("Warcraft II: Tides of Darkness", new String[] {"DOS4GW.EXE", "SETUP.EXE", "WAR2.EXE", "WAR2DAT.EXE"}));
		assertEquals("SC2000.EXE", main.apply("SimCity 2000", new String[] {"DOS4GW.EXE", "INSTALL.EXE", "SC2000.EXE", "WILLTV.EXE"}));
		assertEquals("SQ4.BAT", main.apply("Space Quest IV", new String[] {"INSTALL.EXE", "SCIV.EXE", "SIERRA.COM", "SQ4.BAT"}));
		assertEquals("TENTACLE.EXE", main.apply("Day of the Tentacle", new String[] {"INSTALL.EXE", "TENTACLE.EXE", "DOSBOX.EXE", "UNINS000.EXE"}));
		assertEquals("DOTT.EXE", main.apply("Day of the Tentacle", new String[] {"DOTT.EXE", "IMUSE.EXE"}));
		assertEquals("UFO.BAT", main.apply("X-COM: UFO Defense", new String[] {"GEOSCAPE.EXE", "GO.BAT", "SETUP.EXE", "TACTICAL.EXE", "UFO.BAT"}));
		assertEquals("PRINCE.EXE", main.apply("Prince of Persia", new String[] {"PRINCE.EXE"}));
		// the same name at the top and in a folder: the one at the top; a program before a batch file of the same name
		assertEquals("DOOM.EXE", main.apply("Doom", new String[] {"OLD/DOOM.EXE", "DOOM.EXE", "DOOM.BAT"}));
		// nothing but helpers: one of them, not nothing
		assertEquals("SETUP.EXE", main.apply("Some Game", new String[] {"SETUP.EXE"}));
		assertNull(main.apply("Some Game", new String[] {}));
		// the title run together and cut off after eight letters
		assertEquals("SIMCITY2.EXE", main.apply("SimCity 2000", new String[] {"README.EXE", "SIMCITY2.EXE", "VESA.EXE"}));

		// set up: in capitals too, SETUP before INSTALL whichever comes first
		assertEquals("SETUP.EXE", setup.apply(new String[] {"DOOM2.EXE", "INSTALL.EXE", "SETUP.EXE"}));
		assertEquals("setup.exe", setup.apply(new String[] {"install.exe", "setup.exe"}));
		assertEquals("INSTALL.EXE", setup.apply(new String[] {"MONKEY.EXE", "INSTALL.EXE"}));
		assertEquals("UWSOUND.EXE", setup.apply(new String[] {"UINSTALL.EXE", "UW.EXE", "UWSOUND.EXE"}));
		assertEquals("SETUP.EXE", setup.apply(new String[] {"SUB/SETUP.EXE", "SETUP.EXE"}));
		assertNull(setup.apply(new String[] {"KEEN4E.EXE", "CATALOG.EXE"}));
		assertEquals(java.util.List.of("simcity", "2000"), org.dbgl.util.DosGameUtils.titleWords("SimCity 2000"));
		assertEquals(java.util.List.of("space", "quest", "4"), org.dbgl.util.DosGameUtils.titleWords("Space Quest IV"));

		// DOSBox 0.62 to 0.70 do not name themselves in their file
		String c063 = "[sdl]\nfullscreen=false\nfullfixed=false\n[midi]\nmpu401=true\ndevice=default\n[modem]\nmodem=false\n", c065 = "[sdl]\nfullscreen=false\n[midi]\ndevice=default\n[bios]\njoysticktype=2axis\n",
				c070 = "[sdl]\nfullscreen=false\n[midi]\ndevice=default\n[joystick]\njoysticktype=auto\n", c074 = "[sdl]\nfullscreen=false\n[midi]\nmididevice=default\n[joystick]\njoysticktype=auto\n";
		assertEquals("0.63", org.dbgl.util.ConfTakeover.classicByContent(c063));
		assertEquals("0.65", org.dbgl.util.ConfTakeover.classicByContent(c065));
		assertEquals("0.70", org.dbgl.util.ConfTakeover.classicByContent(c070));
		assertNull(org.dbgl.util.ConfTakeover.classicByContent(c074)); // a later one without its comments: not guessed at
		assertNull(org.dbgl.util.ConfTakeover.classicByContent("[sdl]\noutput=opengl\n"));
		assertEquals("1024x768", org.dbgl.util.ConfTakeover.shipped("dosbox-0.63").get("sdl\nfullresolution"));
		// "version v0.79.1"
		assertEquals("0.79.1", org.dbgl.util.DosboxVersionDetector.parse("2026-11-15 21:52:04.072 | dosbox-staging version v0.79.1").version_);
		assertEquals("0.75.0", org.dbgl.util.DosboxVersionDetector.parse("dosbox-staging version 0.75.0").version_);
		// the programs of DOSBox 0.62 to 0.73: no version in the name of the mapper file, but in the greeting of the modem
		String old065 = "x\0DOSBox 0.65\0" + "0.65\0mapper.txt\0Modem compiled for DosBox version 0.65\0";
		org.dbgl.util.DosboxVersionDetector.Result r065 = org.dbgl.util.DosboxVersionDetector.scanClassicExecutableText(old065);
		assertEquals("Official 0.65", r065.family_ + " " + r065.version_);
		assertEquals("0.63", org.dbgl.util.DosboxVersionDetector.scanClassicExecutableText(old065.replace("0.65", "0.62")).version_); // the settings of 0.63
		assertEquals("0.73", org.dbgl.util.DosboxVersionDetector.scanClassicExecutableText(old065.replace("0.65", "0.73")).version_);
		assertNull(org.dbgl.util.DosboxVersionDetector.scanClassicExecutableText(old065.replace("mapper.txt", "other.txt")));
		assertNull(org.dbgl.util.DosboxVersionDetector.scanClassicExecutableText(old065.replace("0.65", "0.99")));
		assertEquals("0.74-3", org.dbgl.util.DosboxVersionDetector.scanClassicExecutableText("DOSBox\0mapper-0.74-3.map\0Modem compiled for DosBox version 0.74-3\0").version_);
		// what DOSBox Staging uses for a value of DOSBox 0.74
		assertEquals("svga_paradise", org.dbgl.util.ConfTakeover.stagingValueFor("dosbox", "machine", "VGAONLY"));
		assertNull(org.dbgl.util.ConfTakeover.stagingValueFor("sdl", "output", "ddraw"));
	}

	/**
	 * alpha 50: settings that do not go together, what the game itself is set to against the profile, a CD image nobody
	 * mounts, and the games with a documented need.
	 */
	@Test
	public void testGameHints() throws Exception {
		java.util.function.Function<String, Configuration> conf = text -> {
			try {
				Configuration c = new Configuration();
				c.loadDataWithAutoexec(GenericTextService.getInstance(), text, null, null);
				return c;
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
		};
		java.util.function.Function<List<org.dbgl.util.ProfileChecks.Problem>, String> told = list -> list.stream()
				.map(pr -> pr.key() + java.util.Arrays.toString(pr.args())).collect(java.util.stream.Collectors.joining(" | "));
		String defaults = "[sblaster]\nsbtype=sb16\nsbbase=220\nirq=7\ndma=1\nhdma=5\n[gus]\ngus=false\ngusbase=240\ngusirq=5\ngusdma=3\n[cpu]\ncore=auto\ncputype=auto\n[midi]\nmididevice=default\n";

		// the two cards on the same IRQ, DMA channel, port: only with both switched on
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(defaults), true)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(defaults.replace("irq=7", "irq=5")), true))); // the GUS is off
		String gusOn = defaults.replace("gus=false", "gus=true");
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(gusOn), true)));
		assertEquals("deviceconflict[[sblaster] irq, [gus] gusirq, 5]", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(gusOn.replace("irq=7", "irq=5")), true)));
		assertEquals("deviceconflict[[sblaster] hdma, [gus] gusdma, 5]", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(gusOn.replace("gusdma=3", "gusdma=5")), true)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(gusOn.replace("gusdma=3", "gusdma=5").replace("sb16", "sbpro2")), true))); // no high DMA
		assertEquals("deviceconflict[[sblaster] sbbase, [gus] gusbase, 240]", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(gusOn.replace("sbbase=220", "sbbase=240")), true)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(gusOn.replace("irq=7", "irq=5").replace("sb16", "none")), true)));
		// DOSBox 0.74 quits: "prefetch queue emulation requires the normal core setting."
		String prefetch = defaults.replace("cputype=auto", "cputype=386_prefetch");
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(prefetch), true)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(prefetch.replace("core=auto", "core=normal")), true)));
		assertEquals("prefetchcore[[cpu] core, 386_prefetch, dynamic]", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(prefetch.replace("core=auto", "core=dynamic")), true)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(prefetch.replace("core=auto", "core=dynamic")), false))); // only known of DOSBox 0.74

		// the files the setup of a game writes
		org.dbgl.util.GameHints.Sound dig = org.dbgl.util.GameHints.milesIni("DIG.INI",
			";\r\n;AIL 3 digital audio configuration file\r\n;\r\n\r\nDRIVER      SB16.DIG\r\nDEVICE      Creative Labs Sound Blaster 16 or AWE32\r\nIO_ADDR     220h\r\nIRQ         5\r\nDMA_8_bit   1\r\nDMA_16_bit  5\r\n");
		assertEquals("sb A220 I5 D1 H5", dig.device() + " " + dig.blaster());
		assertEquals("sb A220 I7", org.dbgl.util.GameHints.milesIni("DIG.INI", "DRIVER SBPRO2.DIG\nIO_ADDR 220h\nIRQ 7\nDMA_8_bit -1\n").device() + " "
				+ org.dbgl.util.GameHints.milesIni("DIG.INI", "DRIVER SBPRO2.DIG\nIO_ADDR 220h\nIRQ 7\nDMA_8_bit -1\n").blaster());
		assertEquals("gus", org.dbgl.util.GameHints.milesIni("DIG.INI", "DRIVER ULTRA.DIG\n").device());
		assertEquals("mt32", org.dbgl.util.GameHints.milesIni("MDI.INI", "DRIVER      MT32MPU.MDI\nDEVICE Roland MT-32 or compatible with MPU-401\nIO_ADDR 330h\n").device());
		assertNull(org.dbgl.util.GameHints.milesIni("MDI.INI", "DRIVER SBAWE32.MDI\nIO_ADDR 620h\n")); // music on the card: nothing to compare
		assertNull(org.dbgl.util.GameHints.milesIni("DIG.INI", "; nothing chosen\n"));
		org.dbgl.util.GameHints.Sound doom = org.dbgl.util.GameHints.doomCfg("DEFAULT.CFG", "mouse_sensitivity\t\t5\nsnd_musicdevice\t\t3\nsnd_sfxdevice\t\t3\nsnd_sbport\t\t544\nsnd_sbirq\t\t5\nsnd_sbdma\t\t1\nsnd_mport\t\t816\n");
		assertEquals("sb ", doom.device() + " " + doom.blaster()); // its port, IRQ and DMA are not compared: the game looks for the card itself
		assertEquals("gus", org.dbgl.util.GameHints.doomCfg("DEFAULT.CFG", "snd_sfxdevice 5\n").device());
		assertNull(org.dbgl.util.GameHints.doomCfg("DEFAULT.CFG", "snd_sfxdevice 1\nsnd_sbirq 5\n")); // the PC speaker
		assertEquals("mt32", org.dbgl.util.GameHints.sierraCfg("RESOURCE.CFG", "videoDrv = VGA320.DRV\r\nsoundDrv = MTBLAST.DRV\r\naudioDrv = AUDBLAST.DRV\r\n").device());
		assertEquals("adlib", org.dbgl.util.GameHints.sierraCfg("RESOURCE.CFG", "soundDrv = ADL.DRV\n").device());
		assertEquals("midi", org.dbgl.util.GameHints.sierraCfg("RESOURCE.CFG", "soundDrv = GENMIDI.DRV\n").device());
		assertNull(org.dbgl.util.GameHints.sierraCfg("RESOURCE.CFG", "soundDrv = STD.DRV\n"));
		assertNull(org.dbgl.util.GameHints.sierraCfg("RESOURCE.CFG", "soundDrv = MT540.DRV\n")); // a Casio, not the MT-32
		assertEquals("A220 I5 D1 H5", org.dbgl.util.GameHints.blasterLine("x", "@SET BLASTER=A220 I5 D1 H5 P330 T6").blaster());
		assertNull(org.dbgl.util.GameHints.blasterLine("x", "set path=c:\\blaster"));
		assertNull(org.dbgl.util.GameHints.blasterLine("x", "rem set blaster=A220 I5"));

		// against the profile: only what both sides name is compared, the high DMA only with a Sound Blaster 16
		assertEquals("soundmismatch[DIG.INI, A220 I5 D1 H5, A220 I7 D1 H5, , 5, , ]", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(dig), conf.apply(defaults), false)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(dig), conf.apply(defaults.replace("irq=7", "irq=5")), false)));
		assertEquals("soundcardtype[DIG.INI, Sound Blaster 16, [sblaster] sbtype = sbpro2]",
			told.apply(org.dbgl.util.GameHints.soundProblems(List.of(dig), conf.apply(defaults.replace("irq=7", "irq=5").replace("hdma=5", "hdma=7").replace("sb16", "sbpro2")), false)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(doom), conf.apply(defaults), false)));
		assertEquals("sounddeviceoff[DEFAULT.CFG, Sound Blaster, [sblaster] sbtype = none]", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(doom), conf.apply(defaults.replace("sb16", "none")), false)));
		assertEquals("sounddeviceoff[DIG.INI, Sound Blaster, [sblaster] sbtype = none]", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(dig, doom), conf.apply(defaults.replace("sb16", "none")), false)));
		org.dbgl.util.GameHints.Sound gus = org.dbgl.util.GameHints.doomCfg("DEFAULT.CFG", "snd_sfxdevice 5\n"), mt32 = org.dbgl.util.GameHints.sierraCfg("RESOURCE.CFG", "soundDrv=MT32.DRV\n");
		assertEquals("sounddeviceoff[DEFAULT.CFG, Gravis Ultrasound, [gus] gus = false]", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(gus), conf.apply(defaults), false)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(gus), conf.apply(gusOn), false)));
		assertEquals("gamewantsmt32[RESOURCE.CFG, [midi] mididevice = default]", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(mt32), conf.apply(defaults), true)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(mt32), conf.apply(defaults), false))); // DOSBox 0.74: the device is outside
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(mt32), conf.apply(defaults.replace("mididevice=default", "mididevice=mt32")), true)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(dig), conf.apply("[cpu]\ncore=auto\n"), true))); // a version without these settings

		// as the setup of Heroes of Might and Magic II writes it: capitals, -1 for "found by the game itself" - nothing to compare
		org.dbgl.util.GameHints.Sound homm2 = org.dbgl.util.GameHints.milesIni("SOUND\\DIG.INI",
			";\n;Miles Sound System V3.50E of 24-Sep-96\n;\nDEVICE Creative Labs Sound Blaster 16 or AWE32\nDRIVER SB16.DIG\nIO_ADDR 220h\nIRQ -1\nDMA_8_BIT -1\nDMA_16_BIT -1\n");
		assertEquals("A220", homm2.blaster());
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(homm2), conf.apply(defaults), false)));
		// a value DOSBox does not take (IRQ 2): told, without a solution that would set it
		assertEquals("soundmismatch[DIG.INI, A220 I2 D1, A220 I7 D1]", told.apply(org.dbgl.util.GameHints.soundProblems(
			List.of(org.dbgl.util.GameHints.milesIni("DIG.INI", "DRIVER SBPRO2.DIG\nIO_ADDR 220h\nIRQ 2\nDMA_8_bit 1\n")), conf.apply(defaults), false)));
		// a line that sets BLASTER or ULTRASND: DOSBox sets them itself; a line of the profile can go, one of the game is told
		org.dbgl.util.GameHints.Sound ownLine = org.dbgl.util.GameHints.blasterLine("[autoexec] set BLASTER=A220 I5 D1 T4", "  set BLASTER=A220 I5 D1 T4"),
				batLine = org.dbgl.util.GameHints.blasterLine("GO.BAT: SET BLASTER=A240 I7 D1", "SET BLASTER=A240 I7 D1"),
				ultra = org.dbgl.util.GameHints.blasterLine("[autoexec] SET ULTRASND=220,1,1,11,11", "SET ULTRASND=220,1,1,11,11");
		assertEquals("soundvariable[set BLASTER=A220 I5 D1 T4, A220 I5 D1, A220 I7 D1, BLASTER, profile] | soundvariable[GO.BAT: SET BLASTER=A240 I7 D1, A240 I7 D1, A220 I7 D1, BLASTER, ]",
			told.apply(org.dbgl.util.GameHints.soundProblems(List.of(ownLine, batLine), conf.apply(defaults), false)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(ownLine), conf.apply(defaults.replace("irq=7", "irq=5")), false))); // the same values: harmless
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(ownLine), conf.apply(defaults.replace("sb16", "none")), false)));
		assertEquals("gus A220 I11 D1", ultra.device() + " " + ultra.blaster());
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(ultra), conf.apply(defaults), false))); // the GUS is off
		assertEquals("soundvariable[SET ULTRASND=220,1,1,11,11, A220 I11 D1, A240 I5 D3, ULTRASND, profile]", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(ultra), conf.apply(gusOn), false)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(org.dbgl.util.GameHints.blasterLine("x", "set ultrasnd=240,3,3,5,5")), conf.apply(gusOn), false)));
		assertEquals("sounddeviceoff[DIG.INI, Sound Blaster, [sblaster] sbtype = off]", told.apply(org.dbgl.util.GameHints.soundProblems(List.of(dig), conf.apply(defaults.replace("sb16", "off")), false)));
		// the names DOSBox 0.72 and older have: "base" for both cards (0.63), "irq1" and "dma1" of the Gravis Ultrasound
		String old063 = "[sblaster]\ntype=sb16\nsbtype=sb16\nbase=220\nirq=5\ndma=1\nhdma=5\n[gus]\ngus=true\nbase=240\nirq1=5\nirq2=5\ndma1=3\ndma2=3\n";
		assertEquals("deviceconflict[[sblaster] irq, [gus] irq1, 5]", told.apply(org.dbgl.util.GameHints.conflicts(conf.apply(old063), true)));
		assertEquals("soundmismatch[DIG.INI, A240 I5 D1 H5, A220 I5 D1 H5, 240, , , ]", told.apply(org.dbgl.util.GameHints.soundProblems(
			List.of(org.dbgl.util.GameHints.milesIni("DIG.INI", "DRIVER SB16.DIG\nIO_ADDR 240h\nIRQ 5\nDMA_8_bit 1\nDMA_16_bit 5\n")), conf.apply(old063), false)));
		assertEquals("base", org.dbgl.util.GameHints.itemOf(conf.apply(old063), "sblaster", "sbbase", "base"));
		assertEquals("sbbase", org.dbgl.util.GameHints.itemOf(conf.apply(defaults), "sblaster", "sbbase", "base"));

		// the files of a game: DIG.INI in SOUND, the BLASTER variable in the batch file, a CD image nobody mounts
		File game = Files.createTempDirectory("dbgl-hints").toFile();
		try {
			File sound = new File(game, "Sound");
			assertTrue(sound.mkdir());
			Files.writeString(new File(sound, "dig.ini").toPath(), "DRIVER SB16.DIG\r\nIO_ADDR 220h\r\nIRQ 5\r\nDMA_8_bit 1\r\nDMA_16_bit 5\r\n", StandardCharsets.ISO_8859_1);
			File bat = new File(game, "GO.BAT");
			Files.writeString(bat.toPath(), "@echo off\r\nset blaster=A240 I7 D1\r\ngame.exe\r\n", StandardCharsets.ISO_8859_1);
			List<org.dbgl.util.GameHints.Sound> found = org.dbgl.util.GameHints.soundOf(bat);
			assertEquals("Sound" + File.separator + "dig.ini=A220 I5 D1 H5, GO.BAT: set blaster=A240 I7 D1=A240 I7 D1",
				found.stream().map(s -> s.file() + "=" + s.blaster()).collect(java.util.stream.Collectors.joining(", ")));
			assertNull(org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of()));
			Files.writeString(new File(game, "game.bin").toPath(), "x", StandardCharsets.ISO_8859_1);
			// by what is in the file, not by its name: games have files of their own with these endings (an ".ins" of 25 bytes)
			Files.writeString(new File(game, "SETUP.INS").toPath(), "C:\\GAME\\DATA\r\nSOUND=1\r\n", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(game, "DATA.ISO").toPath(), "not an image", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(game, "X.MDS").toPath(), "something", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(game, "X.CHD").toPath(), "something", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(game, "X.CCD").toPath(), "some settings of the game", StandardCharsets.ISO_8859_1);
			Files.writeString(new File(game, "EMPTY.CUE").toPath(), "REM nothing in it\r\n", StandardCharsets.ISO_8859_1);
			assertNull(org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of()));
			Files.writeString(new File(game, "GOG.INS").toPath(), "FILE \"game.gog\" BINARY\r\n  TRACK 01 MODE1/2352\r\n    INDEX 01 00:00:00\r\n", StandardCharsets.ISO_8859_1);
			assertEquals("GOG.INS", org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of()));
			assertTrue(new File(game, "GOG.INS").delete());
			byte[] iso = new byte[17 * 2048];
			System.arraycopy("\u0001CD001".getBytes(StandardCharsets.ISO_8859_1), 0, iso, 16 * 2048, 6);
			Files.write(new File(game, "REAL.ISO").toPath(), iso);
			assertEquals("REAL.ISO", org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of()));
			assertTrue(new File(game, "REAL.ISO").renameTo(new File(game, "REAL.TOAST")));
			assertEquals("REAL.TOAST", org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of()));
			assertTrue(new File(game, "REAL.TOAST").delete());
			Files.writeString(new File(game, "GAME.CUE").toPath(), "FILE \"game.bin\" BINARY\r\n  TRACK 01 MODE1/2352\r\n", StandardCharsets.ISO_8859_1);
			assertEquals("GAME.CUE", org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of("echo hello")));
			assertNull(org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of("imgmount D \"x.iso\" -t iso")));
			assertNull(org.dbgl.util.GameHints.unusedCdImage(bat, List.of(), List.of("mount D \"D:\\\" -t cdrom")));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(game);
		}

		// games with a documented need, by title or by program
		assertEquals("ultima vii the black gate", org.dbgl.util.GameHints.titleKey("Ultima VII: The Black Gate"));
		assertEquals("contra", org.dbgl.util.GameHints.titleKey("Contra (1988)"));
		assertEquals("quake", org.dbgl.util.GameHints.titleKey(" Quake [CD] (id Software) "));
		assertEquals("the terminator", org.dbgl.util.GameHints.titleKey("Terminator, The"));
		assertEquals("x men madness in murderworld", org.dbgl.util.GameHints.titleKey("X-Men: Madness in Murderworld"));
		Configuration normal = conf.apply("[dosbox]\nmemsize=16\n[cpu]\ncore=auto\ncputype=auto\ncycles=auto\n[dos]\nems=true\n");
		assertEquals("gameadvice[[dos] ems, Ultima VII: The Black Gate, [dos] ems = false, dosbox.com, Wiki, [dos] ems = true, false]",
			told.apply(org.dbgl.util.GameHints.advice("Ultima VII: The Black Gate", null, null, normal)));
		assertEquals("gameadvice[[dos] ems, Ultima VII: The Black Gate, [dos] ems = false, dosbox.com, Wiki, [dos] ems = true, false]",
			told.apply(org.dbgl.util.GameHints.advice("U7", new File("C:/games/u7/ULTIMA7.COM"), null, normal)));
		// the value as the DOSBox version writes it: 0.83.1 has "off", but no "false"
		assertEquals("false", org.dbgl.util.GameHints.switchFor("true", "false"));
		assertEquals("off", org.dbgl.util.GameHints.switchFor("on", "false"));
		assertEquals("on", org.dbgl.util.GameHints.switchFor("off", "true"));
		assertEquals("32", org.dbgl.util.GameHints.switchFor("off", "32"));
		assertEquals("gameadvice[[dos] ems, Ultima VII: The Black Gate, [dos] ems = off, dosbox.com, Wiki, [dos] ems = on, off]",
			told.apply(org.dbgl.util.GameHints.advice("Ultima VII", null, null, conf.apply("[dos]\nems=on\n"))));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Ultima VII Part Two: Serpent Isle", new File("C:/games/si/SERPENT.COM"), null, normal)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Ultima VII", null, null, conf.apply("[dos]\nems=false\n"))));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Ultima VII", null, null, conf.apply("[dos]\nems=off\n")))); // as DOSBox Staging writes it
		assertEquals("gameadvice[[dosbox] memsize, Quake, [dosbox] memsize = 32, dosbox-staging.org, Manual, [dosbox] memsize = 16, 32]",
			told.apply(org.dbgl.util.GameHints.advice("Quake", null, null, normal)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Quake", null, null, conf.apply("[dosbox]\nmemsize=63\n"))));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Quake II", null, null, normal))); // another game
		assertTrue(told.apply(org.dbgl.util.GameHints.advice("Quake (1996)", null, null, normal)).startsWith("gameadvice[[dosbox] memsize, Quake,"));
		assertTrue(told.apply(org.dbgl.util.GameHints.advice("Terminator, The", null, null, normal)).startsWith("gameadvice[[cpu] cputype, The Terminator,"));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Terminator 2: Judgment Day", null, null, normal)));
		assertEquals(Character.valueOf('D'), org.dbgl.util.GameHints.freeDrive(List.of(), List.of()));
		assertEquals("gameadvice[[cpu] cputype, Contra, [cpu] cputype = 386_prefetch, dosbox-staging.org, Manual, [cpu] cputype = auto, 386_prefetch]",
			told.apply(org.dbgl.util.GameHints.advice("Contra", null, null, normal)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Contra", null, null, conf.apply("[cpu]\ncputype=386_prefetch\n"))));
		assertEquals("gameadvice[[cpu] cycles, Alley Cat, [cpu] cycles = 140 ... 300, dosbox-staging.org, Manual, [cpu] cycles = auto, ]",
			told.apply(org.dbgl.util.GameHints.advice("Alley Cat", null, null, normal)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Alley Cat", null, null, conf.apply("[cpu]\ncycles=fixed 250\n"))));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Alley Cat", null, null, conf.apply("[cpu]\ncycles=170\n"))));
		// DOSBox Staging 0.82 and later: "cpu_cycles", unless the profile itself still says "cycles"
		Configuration staging = conf.apply("[cpu]\ncpu_cycles=3000\n"), ownCycles = conf.apply("[cpu]\ncycles=200\n"), both = conf.apply("[cpu]\ncpu_cycles=3000\ncycles=200\n");
		assertEquals("gameadvice[[cpu] cpu_cycles, Sopwith, [cpu] cpu_cycles = 140 ... 300, dosbox-staging.org, Manual, [cpu] cpu_cycles = 3000, ]",
			told.apply(org.dbgl.util.GameHints.advice("Sopwith", null, conf.apply("[cpu]\ncore=auto\n"), staging)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Sopwith", null, ownCycles, both)));
		assertEquals("", told.apply(org.dbgl.util.GameHints.advice("Some other game", new File("C:/games/x/GAME.EXE"), null, normal)));
	}

	/**
	 * alpha 50, before the release: a DOSBox version DBGL does not know yet and the report on it; the logs and what may be
	 * deleted among them; the folders of a USB stick brought back among the backups; the preview of bringing a stick back; the
	 * note on Java 21 at the top of the newest part of the changelog.
	 */
	@Test
	public void testFineTuningAlpha50() throws Exception {
		// a version newer than the newest one of its family is "newer"; one not in the list but older is not
		assertTrue(org.dbgl.util.DosboxSupport.compare("0.84.0", "0.83.1") > 0);
		assertTrue(org.dbgl.util.DosboxSupport.compare("0.83.10", "0.83.9") > 0);
		assertEquals(0, org.dbgl.util.DosboxSupport.compare("0.83", "0.83.0"));
		assertTrue(org.dbgl.util.DosboxSupport.compare("2027.01.01", "2026.10.01") > 0);
		assertTrue(org.dbgl.util.DosboxSupport.compare("0.74-4", "0.74-3") > 0);
		assertEquals(org.dbgl.util.DosboxSupport.Status.KNOWN, org.dbgl.util.DosboxSupport.status("DOSBox Staging", "0.83.1"));
		assertEquals(org.dbgl.util.DosboxSupport.Status.NEWER, org.dbgl.util.DosboxSupport.status("DOSBox Staging", "0.84.0"));
		assertEquals(org.dbgl.util.DosboxSupport.Status.NEWER, org.dbgl.util.DosboxSupport.status("dosbox staging", "1.0.0"));
		assertEquals(org.dbgl.util.DosboxSupport.Status.OTHER, org.dbgl.util.DosboxSupport.status("DOSBox Staging", "0.80.1")); // older than the list
		assertEquals(org.dbgl.util.DosboxSupport.Status.NEWER, org.dbgl.util.DosboxSupport.status("Official", "0.74-4"));
		assertEquals(org.dbgl.util.DosboxSupport.Status.NEWER, org.dbgl.util.DosboxSupport.status("DOSBox-X", "2031.01.01"));
		assertEquals(org.dbgl.util.DosboxSupport.Status.OTHER, org.dbgl.util.DosboxSupport.status("Some other DOSBox", "9.9"));
		assertEquals(org.dbgl.util.DosboxSupport.Status.OTHER, org.dbgl.util.DosboxSupport.status("DOSBox Staging", ""));
		assertEquals("0.83.1", org.dbgl.util.DosboxSupport.newestKnown("DOSBox Staging"));
		assertEquals("0.74-3", org.dbgl.util.DosboxSupport.newestKnown("Official"));
		assertEquals("staging-0.83.1", org.dbgl.util.DosboxSupport.listOf("DOSBox Staging"));
		assertNotNull(Dbgl0102Tests.class.getResourceAsStream("/confdefaults/" + org.dbgl.util.DosboxSupport.listOf("DOSBox Staging") + ".txt"));
		assertNotNull(Dbgl0102Tests.class.getResourceAsStream("/confdefaults/" + org.dbgl.util.DosboxSupport.listOf("Official") + ".txt"));
		assertNotNull(Dbgl0102Tests.class.getResourceAsStream("/confdefaults/" + org.dbgl.util.DosboxSupport.listOf("DOSBox-X") + ".txt"));
		// the report: new, gone, another value - and no [autoexec]
		java.util.Map<String, String> conf = org.dbgl.util.DosboxSupport.settingsOf("# a comment\r\n[sdl]\r\noutput = opengl\r\nfancy_new = on\r\n[newsection]\r\nthing=1\r\n[cpu]\r\ncore = normal\r\n[autoexec]\r\nmount c \"C:\\Users\\someone\\games\"\r\n");
		assertEquals("{sdl|output=opengl, sdl|fancy_new=on, newsection|thing=1, cpu|core=normal}", conf.toString());
		java.util.Map<String, String> known = new java.util.LinkedHashMap<>();
		known.put("sdl|output", "opengl");
		known.put("sdl|old_one", "x");
		known.put("cpu|core", "auto || dynamic");
		String report = org.dbgl.util.DosboxSupport.report("0.101 alpha 50", "DOSBox Staging", "0.84.0", "0.83.1", "staging-0.83.1", known, conf);
		assertTrue(report, report.contains("DOSBox version:   DOSBox Staging 0.84.0") && report.contains("Treated as:       DOSBox Staging 0.83.1"));
		assertTrue(report, report.contains("New sections: newsection") && report.contains("New settings (2):\n  [sdl] fancy_new = on\n  [newsection] thing = 1"));
		assertTrue(report, report.contains("Settings that are gone (1):\n  [sdl] old_one"));
		assertTrue(report, report.contains("[cpu] core = normal    (default known to DBGL: auto or dynamic)"));
		assertFalse(report, report.contains("someone") || report.contains("autoexec"));
		assertTrue(org.dbgl.util.DosboxSupport.report("x", "DOSBox Staging", "0.84.0", new File("no-such-file.conf")).contains("could not be read"));

		File logs = Files.createTempDirectory("dbgl-logs").toFile();
		try {
			// the logs of two profiles, a diagnostic file of DBGL, and things a user put there
			// (no colon in the name of a folder: Windows does not take one, the test failed there)
			File one = new File(logs, "Game One (12)"), two = new File(logs, "Other - Game (7)"), foreign = new File(logs, "my notes");
			assertTrue(one.mkdir() && two.mkdir() && foreign.mkdir());
			for (int i = 1; i <= 5; i++)
				Files.writeString(new File(one, "2026-11-0" + i + "_10-00-00.log").toPath(), "x" + i);
			Files.writeString(new File(two, "2026-11-09_10-00-00.log").toPath(), "yy");
			Files.writeString(new File(one, "readme.txt").toPath(), "of the user");
			Files.writeString(new File(foreign, "2026-11-09_10-00-00.log").toPath(), "of the user");
			Files.writeString(new File(logs, "menubar-check.txt").toPath(), "d");
			Files.writeString(new File(logs, "freeze-20261109-101500.txt").toPath(), "d");
			Files.writeString(new File(logs, "holiday.txt").toPath(), "of the user");
			List<org.dbgl.util.DosboxLog.Entry> entries = org.dbgl.util.DosboxLog.list(logs);
			assertEquals(8, entries.size());
			assertEquals(6, entries.stream().filter(e -> !e.profile().isEmpty()).count());
			assertTrue(entries.stream().noneMatch(e -> e.file().getName().equals("holiday.txt") || e.file().getName().equals("readme.txt") || e.file().getParentFile().equals(foreign)));
			// only what DBGL wrote is deleted
			assertFalse(org.dbgl.util.DosboxLog.delete(logs, new File(logs, "holiday.txt")));
			assertFalse(org.dbgl.util.DosboxLog.delete(logs, new File(one, "readme.txt")));
			assertFalse(org.dbgl.util.DosboxLog.delete(logs, new File(foreign, "2026-11-09_10-00-00.log")));
			assertTrue(new File(logs, "holiday.txt").isFile() && new File(one, "readme.txt").isFile() && new File(foreign, "2026-11-09_10-00-00.log").isFile());
			assertTrue(org.dbgl.util.DosboxLog.delete(logs, new File(logs, "menubar-check.txt")));
			assertFalse(new File(logs, "menubar-check.txt").exists());
			assertEquals(3, org.dbgl.util.DosboxLog.removeOld(logs, 2)); // of the five of the first profile the two newest stay
			assertEquals("2026-11-04_10-00-00.log,2026-11-05_10-00-00.log,readme.txt", java.util.Arrays.stream(one.list()).sorted().collect(java.util.stream.Collectors.joining(",")));
			assertTrue(org.dbgl.util.DosboxLog.delete(logs, new File(two, "2026-11-09_10-00-00.log")));
			assertFalse(two.exists()); // the folder of a profile goes with its last log
			assertTrue(foreign.isDirectory());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(logs);
		}

		File backups = Files.createTempDirectory("dbgl-backups").toFile();
		try {
			// the folder of the files that were replaced when a stick was brought back: listed, deleted only by its exact name
			File stick = new File(backups, "stick-return-20261116-101500"), other = new File(backups, "stick-return-mine"), sub = new File(stick, "dosroot");
			assertTrue(sub.mkdirs() && other.mkdir());
			Files.writeString(new File(sub, "SAVE.DAT").toPath(), "12345");
			Files.writeString(new File(other, "keep.txt").toPath(), "of the user");
			assertEquals(org.dbgl.util.BackupCatalog.Kind.STICK_RETURN, org.dbgl.util.BackupCatalog.kindOf("stick-return-20261116-101500"));
			assertNull(org.dbgl.util.BackupCatalog.kindOf("stick-return-mine"));
			assertNull(org.dbgl.util.BackupCatalog.kindOf("stick-return-20261116-101500.txt"));
			List<org.dbgl.util.BackupCatalog.Backup> listed = org.dbgl.util.BackupCatalog.list(List.of(backups));
			assertEquals(1, listed.size());
			assertEquals(org.dbgl.util.BackupCatalog.Kind.STICK_RETURN, listed.get(0).kind());
			assertEquals(5, listed.get(0).size());
			assertFalse(listed.get(0).kind().restorable());
			assertFalse(org.dbgl.util.BackupCatalog.delete(other)); // not one of DBGL: stays
			assertTrue(new File(other, "keep.txt").isFile());
			assertTrue(org.dbgl.util.BackupCatalog.delete(stick));
			assertFalse(stick.exists());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(backups);
		}

		// the part of alpha 51 (where Java 21 became necessary) starts with the note on Java 21, in both languages; alpha 52 on: the
		// newer parts do not repeat it (decided at alpha 52)
		for (String[] doc: new String[][] {{"changelog_de.txt", "Wichtig"}, {"changelog_en.txt", "Important"}}) {
			String text;
			try (java.io.InputStream in = org.dbgl.gui.dialog.DocumentDialog.class.getResourceAsStream("/doc/" + doc[0])) {
				text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
			}
			java.util.regex.Matcher first = java.util.regex.Pattern.compile("(?m)^0\\.101 alpha 51 .*\\n-+\\n").matcher(text);
			assertTrue(doc[0], first.find());
			String part = text.substring(first.end());
			assertTrue(doc[0], part.startsWith(doc[1] + "\n") && part.substring(0, 400).contains("Java 21") && part.substring(0, 600).contains("https://adoptium.net/temurin/releases/?version=21"));
		}
	}

	/**
	 * alpha 50: Dungeon Master II with an emulated Sound Blaster 16: the hint to choose "Sound Blaster Pro" in its setup; with
	 * SKULL.CFG beside the program only while another Sound Blaster is chosen there
	 */
	@Test
	public void testSetupAdviceDungeonMaster2() throws Exception {
		org.dbgl.model.conf.Configuration sb16 = new org.dbgl.model.conf.Configuration(), pro = new org.dbgl.model.conf.Configuration(), none = new org.dbgl.model.conf.Configuration();
		sb16.setValue("sblaster", "sbtype", "sb16");
		pro.setValue("sblaster", "sbtype", "sbpro1");
		for (String title: new String[] {"Dungeon Master II: The Legend of Skullkeep", "Dungeon Master 2", "dungeon master ii (1995)"}) {
			org.dbgl.util.ProfileChecks.Problem p = org.dbgl.util.GameHints.setupAdvice(title, sb16, null);
			assertNotNull(title, p);
			assertEquals("dm2sbpro", p.key());
			assertEquals("[sblaster] sbtype = sb16", p.args()[1]);
		}
		assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", pro, null));
		assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", none, null));
		assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master", sb16, null));
		assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Keeper 2", sb16, null));
		assertFalse(org.dbgl.service.TextService.getInstance().get("dialog.checkprofiles.dm2sbpro", new Object[] {"X", "Y"}).contains("dm2sbpro"));

		String cfg = "\r\n[DIGITAL]\r\nDeviceName  = %s\r\nDeviceIRQ   = 7\r\nDeviceDMA   = 1\r\nDevicePort  = 0x220\r\nDeviceID    = %s\r\n\r\n[MIDI]\r\nDeviceName  = Sound Blaster 16\r\nDevicePort  = 0x388\r\nDeviceID    = 0xa009\r\n";
		assertEquals("e001", org.dbgl.util.GameHints.hmiDigitalId(String.format(cfg, "Sound Blaster Pro", "0xe001")));
		assertEquals("e015", org.dbgl.util.GameHints.hmiDigitalId(String.format(cfg, "Sound Blaster 16", "0xE015")));
		assertNull(org.dbgl.util.GameHints.hmiDigitalId("[MIDI]\r\nDeviceID = 0xa009\r\n"));
		File dir = Files.createTempDirectory("dbgl-dm2").toFile();
		try {
			File main = new File(dir, "DM2.EXE");
			Files.writeString(main.toPath(), "x");
			assertNotNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", sb16, main)); // no file of the setup yet
			File skull = new File(dir, "skull.cfg");
			Files.writeString(skull.toPath(), String.format(cfg, "Sound Blaster Pro", "0xe001"), StandardCharsets.ISO_8859_1);
			assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", sb16, main)); // done: no hint
			Files.writeString(skull.toPath(), String.format(cfg, "Sound Blaster 16", "0xe015"), StandardCharsets.ISO_8859_1);
			assertNotNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", sb16, main));
			assertNotNull(org.dbgl.util.GameHints.setupAdvice("DM2 (my copy)", sb16, main)); // the file tells the game
			assertNull(org.dbgl.util.GameHints.setupAdvice("DM2 (my copy)", pro, main));
			Files.writeString(skull.toPath(), "[MIDI]\r\nDeviceID = 0xa009\r\n", StandardCharsets.ISO_8859_1);
			assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", sb16, main)); // no digital sound chosen
			Files.writeString(skull.toPath(), String.format(cfg, "Sound Blaster", "0xe000"), StandardCharsets.ISO_8859_1);
			assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", sb16, main)); // another one: nothing known about it
			// the file in a folder of the game, or the program in a folder of the game and the file above it
			assertTrue(skull.delete());
			File sub = new File(dir, "DATA"), deep = new File(dir, "BIN");
			assertTrue(sub.mkdir() && deep.mkdir());
			Files.writeString(new File(sub, "SKULL.CFG").toPath(), String.format(cfg, "Sound Blaster Pro", "0xe001"), StandardCharsets.ISO_8859_1);
			assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", sb16, main));
			assertTrue(new File(sub, "SKULL.CFG").delete());
			Files.writeString(new File(dir, "SKULL.CFG").toPath(), String.format(cfg, "Sound Blaster Pro", "0xe001"), StandardCharsets.ISO_8859_1);
			File inBin = new File(deep, "DM2.EXE");
			Files.writeString(inBin.toPath(), "x");
			assertNull(org.dbgl.util.GameHints.setupAdvice("Dungeon Master II", sb16, inBin));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 50: 1942: The Pacific Air War wants the memory manager JEMMEX loaded before it; the hint goes once that is so */
	@Test
	public void testMemoryManagerAdvice1942() throws Exception {
		List<String> plain = List.of("@echo off", "C:", "cd \\", "1942.EXE"), done = List.of("cd \\", "JEMMEX.EXE FRAME=E000 LOAD", "1942.EXE");
		for (String title: new String[] {"1942: The Pacific Air War", "1942 - The Pacific Air War (1994)", "1942 Pacific Air War Gold"}) {
			org.dbgl.util.ProfileChecks.Problem p = org.dbgl.util.GameHints.memoryManagerAdvice(title, null, plain);
			assertNotNull(title, p);
			assertEquals("paw1942jemmex", p.key());
			assertNull(title, org.dbgl.util.GameHints.memoryManagerAdvice(title, null, done));
		}
		assertNotNull(org.dbgl.util.GameHints.memoryManagerAdvice("PAW", new File("1942.exe"), plain)); // the program tells the game
		assertNull(org.dbgl.util.GameHints.memoryManagerAdvice("PAW", new File("1942.exe"), List.of("c:\\tools\\jemmex frame=e000 load")));
		assertNull(org.dbgl.util.GameHints.memoryManagerAdvice("PAW", new File("1942.exe"), List.of("@LH JEMMEX LOAD")));
		assertNotNull(org.dbgl.util.GameHints.memoryManagerAdvice("PAW", new File("1942.exe"), List.of("rem JEMMEX.EXE FRAME=E000 LOAD", "echo jemmex")));
		assertNull(org.dbgl.util.GameHints.memoryManagerAdvice("1942", null, plain)); // another game of that name
		assertNull(org.dbgl.util.GameHints.memoryManagerAdvice("Pacific Strike", new File("PS.EXE"), plain));
		File dir = Files.createTempDirectory("dbgl-1942").toFile();
		try {
			File bat = new File(dir, "START.BAT");
			Files.writeString(bat.toPath(), "@echo off\r\n1942.EXE\r\n");
			assertNotNull(org.dbgl.util.GameHints.memoryManagerAdvice("1942: The Pacific Air War", bat, List.of()));
			Files.writeString(bat.toPath(), "@echo off\r\nJEMMEX.EXE FRAME=E000 LOAD\r\n1942.EXE\r\n");
			assertNull(org.dbgl.util.GameHints.memoryManagerAdvice("1942: The Pacific Air War", bat, List.of()));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
		assertFalse(org.dbgl.service.TextService.getInstance().get("dialog.checkprofiles.paw1942jemmex", new Object[] {"X", "Y"}).contains("paw1942jemmex"));
	}

	/** alpha 51: the ZIP file with the pictures of the windows is one of the diagnostic files of DBGL: listed, and it can go */
	@Test
	public void testWindowTourFile() throws Exception {
		assertTrue(org.dbgl.util.OldFiles.isDiagnostic("window-tour-20261117-062743.zip"));
		assertTrue(org.dbgl.util.OldFiles.isDiagnostic("restart-output.txt"));
		assertFalse(org.dbgl.util.OldFiles.isDiagnostic("window-tour-mine.zip"));
		// alpha 59: what each kind of file is, in every language; the output of a start from outside is listed too
		java.util.Map<String, String> kinds = java.util.Map.ofEntries(java.util.Map.entry("window-tour-20261117-062743.zip", "pictures"), java.util.Map.entry("restart-output.txt", "restart"),
			java.util.Map.entry("dbgl-output.txt", "output"), java.util.Map.entry("dbgl-output-previous.txt", "previous"), java.util.Map.entry("dbgl-run-output.txt", "run"),
			java.util.Map.entry("freeze-20261117-062743.txt", "freeze"), java.util.Map.entry("update-log-20261117-062743.txt", "update"),
			java.util.Map.entry("updater-output-20261117-062743.txt", "updater"), java.util.Map.entry("menubar-check.txt", "menubar"), java.util.Map.entry("toolbar-metrics.txt", "toolbar"));
		kinds.forEach((file, kind) -> {
			assertTrue(file, org.dbgl.util.OldFiles.isDiagnostic(file));
			assertEquals(kind, org.dbgl.util.OldFiles.logType(file));
			assertFalse(kind, org.dbgl.service.TextService.getInstance().get("dialog.logs.type." + kind).contains("dialog.logs"));
		});
		org.dbgl.util.DosboxLog.Entry ofGame = new org.dbgl.util.DosboxLog.Entry(new File("2026-11-17_06-27-43.log"), "Game (1)", 1L, 1L);
		assertEquals(org.dbgl.service.TextService.getInstance().get("dialog.logs.type.dosbox"),
			org.dbgl.gui.controls.LogManager.row(org.dbgl.service.TextService.getInstance(), ofGame, java.util.Locale.ENGLISH)[1]);
		assertFalse(org.dbgl.util.OldFiles.isDiagnostic("window-tour-20261117-062743.zip.bak"));
		assertFalse(org.dbgl.util.OldFiles.isDiagnostic("holiday.zip"));
		File logs = Files.createTempDirectory("dbgl-tour").toFile();
		try {
			File zip = new File(logs, "window-tour-20261117-062743.zip"), other = new File(logs, "holiday.zip");
			Files.writeString(zip.toPath(), "x");
			Files.writeString(other.toPath(), "of the user");
			assertEquals(1, org.dbgl.util.DosboxLog.list(logs).size());
			assertFalse(org.dbgl.util.DosboxLog.delete(logs, other));
			assertTrue(org.dbgl.util.DosboxLog.delete(logs, zip));
			assertTrue(other.isFile() && !zip.exists());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(logs);
		}
		// no text of the windows of the tour is missing in any language
		for (String key: new String[] {"dialog.main.menu.windowtour", "dialog.windowtour.confirm", "dialog.windowtour.done", "dialog.windowtour.failed"})
			assertFalse(key, org.dbgl.service.TextService.getInstance().get(key, new Object[] {1, "x"}).contains(key));
	}

	/**
	 * alpha 51: the class the jar starts with tells an older Java that Java 21 is needed; it is compiled for Java 8 so that
	 * such a Java can run it at all
	 */
	@Test
	public void testStartNeedsJava21() throws Exception {
		assertEquals(8, org.dbgl.gui.Start.feature("1.8"));
		assertEquals(11, org.dbgl.gui.Start.feature("11"));
		assertEquals(17, org.dbgl.gui.Start.feature("17"));
		assertEquals(21, org.dbgl.gui.Start.feature("21"));
		assertEquals(21, org.dbgl.gui.Start.feature("21.0.2"));
		assertEquals(25, org.dbgl.gui.Start.feature(" 25-ea"));
		assertEquals(0, org.dbgl.gui.Start.feature(""));
		assertEquals(0, org.dbgl.gui.Start.feature(null));
		assertEquals(0, org.dbgl.gui.Start.feature("x"));
		assertTrue(org.dbgl.gui.Start.feature(System.getProperty("java.specification.version")) >= org.dbgl.gui.Start.JAVA_NEEDED);
		String de = org.dbgl.gui.Start.message(17, "C:\\Java\\jre17", "de"), en = org.dbgl.gui.Start.message(8, null, "fr");
		assertTrue(de, de.contains("ben\u00f6tigt Java 21") && de.contains("Java 17 (C:\\Java\\jre17)") && de.contains(org.dbgl.gui.Start.JAVA_PAGE));
		assertTrue(en, en.contains("needs Java 21") && en.contains("Found: Java 8.") && en.contains(org.dbgl.gui.Start.JAVA_PAGE));
		assertTrue(org.dbgl.gui.Start.message(0, null, "en").contains("Found: Java ?."));
		// the class file is one of Java 8 (52), the others are of Java 21 (65)
		try (java.io.InputStream in = org.dbgl.gui.Start.class.getResourceAsStream("Start.class"); java.io.InputStream other = org.dbgl.gui.Launcher.class.getResourceAsStream("Launcher.class")) {
			assertEquals(52, in.readNBytes(8)[7]);
			assertEquals(65, other.readNBytes(8)[7]);
		}
		// and the jar starts with it: as written in build.xml
		String build = Files.readString(new File(System.getProperty("dbgl.testdata")).toPath().resolve("../../../../../../build.xml").normalize());
		assertTrue(build.contains("<attribute name=\"Main-Class\" value=\"org.dbgl.gui.Start\"/>") && build.contains("includes=\"org/dbgl/gui/Start.java\" release=\"8\""));
		assertTrue(build.contains("<attribute name=\"Enable-Native-Access\" value=\"ALL-UNNAMED\"/>")); // no warning for SWT from Java 24 on
	}

	/** alpha 51: another file of a release whose name ends with "update" is not taken for the update zip */
	@Test
	public void testUpdateZipName() {
		String json = "[{\"tag_name\":\"v0.101-alpha52\",\"draft\":false,\"prerelease\":true,\"html_url\":\"u52\",\"assets\":["
				+ "{\"name\":\"dbgl-0.101alpha52-update.zip\",\"browser_download_url\":\"https://x/dbgl-0.101alpha52-update.zip\"},"
				+ "{\"name\":\"DBGL-Extended-Edition-0.101alpha52-source-update.zip\",\"browser_download_url\":\"https://x/source.zip\"},"
				+ "{\"name\":\"SHA256SUMS.txt\",\"browser_download_url\":\"https://x/SHA256SUMS.txt\"}]}]";
		assertEquals("https://x/dbgl-0.101alpha52-update.zip", org.dbgl.util.EditionUpdateChecker.newest(json, "0.101alpha51", true).updateZip());
	}

	/** alpha 51: a backup "before ... from older" tells the DBGL of its database (0.99, 0.100) */
	@Test
	public void testVersionBackupFromDatabase() throws Exception {
		File dir = java.nio.file.Files.createTempDirectory("dbglver").toFile();
		try {
			String[][] cases = {{"INSERT INTO VERSION VALUES(0,99)", "0.99-0.100"}, {"INSERT INTO VERSION VALUES(0,103)", "0.101alpha"},
					{"INSERT INTO PUBLIC.VERSION VALUES(0,101)", "0.101alpha"}, {"INSERT INTO VERSION VALUES(0,104)", null}, {"INSERT INTO VERSION VALUES(0,94)", "0.93-0.98"},
					{"INSERT INTO VERSION VALUES(0,92)", "0.92"}, {"INSERT INTO VERSION VALUES(0,75)", "pre0.92"}, {"INSERT INTO VERSION VALUES(0,50)", "pre0.92"},
					{"INSERT INTO VERSION VALUES(0,20)", null}, {"", null}};
			int i = 0;
			for (String[] c: cases) {
				File zip = new File(dir, "before-0.101alpha51-from-older-" + (i++) + ".zip");
				try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(zip))) {
					out.putNextEntry(new java.util.zip.ZipEntry("db/database.script"));
					out.write(("SET DATABASE UNIQUE NAME HSQLDB\nCREATE MEMORY TABLE VERSION(MAJORVERSION INTEGER)\n" + c[0] + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
					out.closeEntry();
				}
				assertEquals(c[0], c[1], org.dbgl.util.VersionBackup.dbglInBackup(zip));
			}
			assertNull(org.dbgl.util.VersionBackup.dbglInBackup(new File(dir, "missing.zip")));
			// in the list: a name a test version wrote ("0.75") is told anew from the database, a version of the Extended Edition stays
			File list = new File(dir, "list");
			list.mkdirs();
			for (String n: new String[] {"before-0.101alpha51-from-0.75-20261118-120000.zip", "before-0.101alpha51-from-0.101alpha50-20261118-120001.zip"})
				try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(new File(list, n)))) {
					out.putNextEntry(new java.util.zip.ZipEntry("db/database.script"));
					out.write("INSERT INTO VERSION VALUES(0,75)\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
					out.closeEntry();
				}
			java.util.Map<String, String> versions = new java.util.HashMap<>();
			for (org.dbgl.util.BackupCatalog.Backup b: org.dbgl.util.BackupCatalog.list(java.util.List.of(list)))
				versions.put(b.file().getName(), b.version());
			assertEquals("pre0.92", versions.get("before-0.101alpha51-from-0.75-20261118-120000.zip"));
			assertEquals("0.101alpha50", versions.get("before-0.101alpha51-from-0.101alpha50-20261118-120001.zip"));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 51: the database of DBGL 0.91 or older (HSQLDB 1.8) is recognised, also as the cause of another exception */
	@Test
	public void testOldDatabaseFormat() {
		java.sql.SQLException old = new java.sql.SQLException("wrong database file version: unsupported old database version");
		assertTrue(org.dbgl.service.DatabaseService.isOldFormat(old));
		assertTrue(org.dbgl.service.DatabaseService.isOldFormat(new java.sql.SQLException("x", old)));
		assertFalse(org.dbgl.service.DatabaseService.isOldFormat(new java.sql.SQLException("user lacks privilege or object not found: GAMES")));
		assertFalse(org.dbgl.service.DatabaseService.isOldFormat(new java.sql.SQLException((String)null)));
	}

	/** alpha 51: the program backup of an update also keeps the libraries the new version makes superfluous */
	@Test
	public void testLibrariesReplacedByUpdate() throws Exception {
		File dir = java.nio.file.Files.createTempDirectory("dbgllibs").toFile();
		try {
			File lib = new File(dir, "lib");
			lib.mkdirs();
			for (String n: new String[] {"gallery_1.0.0.202509131601.jar", "hsqldb-2.7.4.jar", "swtwin64.jar", "my-own-tool.jar"})
				java.nio.file.Files.writeString(new File(lib, n).toPath(), n);
			File jar = new File(dir, "new-dbgl.jar");
			java.util.jar.Manifest mf = new java.util.jar.Manifest();
			mf.getMainAttributes().put(java.util.jar.Attributes.Name.MANIFEST_VERSION, "1.0");
			mf.getMainAttributes().put(java.util.jar.Attributes.Name.CLASS_PATH, "lib/gallery_1.1.0.202606141240.jar lib/hsqldb-2.7.4.jar lib/swtwin64.jar ./");
			try (java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(new java.io.FileOutputStream(jar), mf)) {
				// only the manifest
			}
			assertEquals(java.util.List.of("lib/gallery_1.0.0.202509131601.jar"), org.dbgl.util.EditionUpdater.librariesReplacedBy(jar, dir));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 51: launch.exe of an update is installed on Windows only */
	@Test
	public void testUpdateWindowsOnly() throws Exception {
		File dir = java.nio.file.Files.createTempDirectory("dbglupd").toFile();
		try {
			for (String n: new String[] {"dbgl.jar", "launch.exe", "lib/json.jar"}) {
				File f = new File(dir, n);
				f.getParentFile().mkdirs();
				java.nio.file.Files.writeString(f.toPath(), n);
			}
			java.util.List<String> all = java.util.List.of("dbgl.jar", "launch.exe", "lib/json.jar");
			assertEquals(all, org.dbgl.util.EditionUpdater.onlyForThisSystem(all, dir, true));
			assertTrue(new File(dir, "launch.exe").isFile());
			assertEquals(java.util.List.of("dbgl.jar", "lib/json.jar"), org.dbgl.util.EditionUpdater.onlyForThisSystem(all, dir, false));
			assertFalse(new File(dir, "launch.exe").exists()); // not installed on Linux or macOS
			assertTrue(new File(dir, "dbgl.jar").isFile());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 51: after an update with SWT of two systems, the one of the other system goes before SWT is loaded */
	@Test
	public void testRemoveForeignSwt() throws Exception {
		File lib = Files.createTempDirectory("dbgl-lib").toFile();
		try {
			for (String n: new String[] {"swtwin64.jar", "swtlin64.jar", "gallery_1.1.0.jar", "mine.jar"})
				Files.writeString(new File(lib, n).toPath(), "x");
			assertEquals(List.of(), org.dbgl.gui.Start.removeForeignSwt(lib, "Mac OS X")); // the own one is not there: nothing goes
			assertEquals(List.of(), org.dbgl.gui.Start.removeForeignSwt(lib, "SunOS"));
			assertEquals(List.of(), org.dbgl.gui.Start.removeForeignSwt(null, "Linux"));
			assertEquals(List.of("swtwin64.jar"), org.dbgl.gui.Start.removeForeignSwt(lib, "Linux"));
			assertEquals("gallery_1.1.0.jar,mine.jar,swtlin64.jar", java.util.Arrays.stream(lib.list()).sorted().collect(java.util.stream.Collectors.joining(",")));
			Files.writeString(new File(lib, "swtwin64.jar").toPath(), "x");
			assertEquals(List.of("swtlin64.jar"), org.dbgl.gui.Start.removeForeignSwt(lib, "Windows 10"));
			assertEquals(List.of(), org.dbgl.gui.Start.removeForeignSwt(lib, "Windows 11"));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(lib);
		}
		// what the pictures of the windows paint over
		assertTrue(org.dbgl.gui.controls.WindowTour.looksLikeKey("8364ae0f983f8484afbb70a4d1030292"));
		assertTrue(org.dbgl.gui.controls.WindowTour.looksLikeKey(" abcDEF123456ghijkl "));
		assertFalse(org.dbgl.gui.controls.WindowTour.looksLikeKey("D:\\Games\\DOS\\dosroot"));
		assertFalse(org.dbgl.gui.controls.WindowTour.looksLikeKey("https://www.mobygames.com/game/123"));
		assertFalse(org.dbgl.gui.controls.WindowTour.looksLikeKey("DOSBox Staging 0.83.1"));
		assertFalse(org.dbgl.gui.controls.WindowTour.looksLikeKey("DOSBox-Staging-0.83.1"));
		assertFalse(org.dbgl.gui.controls.WindowTour.looksLikeKey("abcdefghijklmnopqrstuvwxyz"));
		assertFalse(org.dbgl.gui.controls.WindowTour.looksLikeKey(""));
		assertFalse(org.dbgl.gui.controls.WindowTour.looksLikeKey(null));
	}

	/** alpha 53: the calendar of the days played takes its colours from classes, so that the dark mode of the page has its own */
	@Test
	public void testHeatmapColoursByClass() {
		java.time.LocalDate from = java.time.LocalDate.of(2026, 11, 1);
		String html = org.dbgl.util.StatisticsExtra.heatmapHtml(from, from.plusDays(13), java.util.Map.of(from.plusDays(2), 600L, from.plusDays(3), 3600L), java.util.Locale.GERMANY);
		assertFalse(html, html.contains("background"));
		assertTrue(html.contains("class=\"h0\""));
		assertTrue(html.contains("class=\"h5\"")); // the longest day
		assertTrue(html.contains("class=\"h1\"")); // a sixth of it
		String dark = org.dbgl.util.StatisticsExtra.heatCss(org.dbgl.util.StatisticsExtra.HEAT_DARK, false);
		assertTrue(dark.contains("td.h0{background:#2b3036}"));
		assertTrue(org.dbgl.util.StatisticsExtra.heatCss(org.dbgl.util.StatisticsExtra.HEAT_LIGHT, true).contains("print-color-adjust:exact"));
	}

	/** alpha 55: a preset shown and confirmed is not shown again at OK when the same settings are saved, in whatever order */
	@Test
	public void testSameSettingsForPreview() throws Exception {
		java.lang.reflect.Method m = org.dbgl.gui.dialog.EditSingleProfileDialog.class.getDeclaredMethod("sameSettings", String.class, String.class);
		m.setAccessible(true);
		String a = "[cpu]\ncputype=486\ncore=normal\n\n[autoexec]\nmount C x\nC:\n", b = "[cpu]\r\ncore=normal\r\ncputype=486\r\n[autoexec]\r\nmount C x\r\nC:\r\n";
		assertTrue((Boolean)m.invoke(null, a, b));
		assertFalse((Boolean)m.invoke(null, a, b.replace("486", "pentium")));
		assertFalse((Boolean)m.invoke(null, a, "[cpu]\ncore=normal\ncputype=486\n[autoexec]\nC:\nmount C x\n")); // the order of the autoexec counts
	}

	/** alpha 55: the texts of all message boxes are set in paragraphs */
	@Test
	public void testMessagesInParagraphs() {
		java.util.function.UnaryOperator<String> f = org.dbgl.gui.controls.Mess_.Builder::spaced;
		// a path that is announced gets a blank line above it; the paragraph that was there stays
		assertEquals("A game is being installed under this Windows:\n\nD:\\DOS\\WINDOWS\n\nPlease finish it first.",
			f.apply("A game is being installed under this Windows:\nD:\\DOS\\WINDOWS\n\nPlease finish it first."));
		// the question at the end of a longer text gets its own paragraph
		assertEquals("The installation was not finished; files of the game may still be in the shared Windows.\n\nClose anyway?",
			f.apply("The installation was not finished; files of the game may still be in the shared Windows. Close anyway?"));
		assertEquals("\u5b89\u88c5\u5c1a\u672a\u5b8c\u6210\uff1b\u5171\u4eab\u7684 Windows \u4e2d\u53ef\u80fd\u4ecd\u6709\u6b64\u6e38\u620f\u7684\u6587\u4ef6\uff0c\u5176\u4ed6\u914d\u7f6e\u6587\u4ef6\u4e0d\u5e94\u4f7f\u7528\u6b64 Windows\uff0c\u76f4\u5230\u5b89\u88c5\u5b8c\u6210\u6216\u653e\u5f03\u4e3a\u6b62\uff0c\u5426\u5219\u53ef\u80fd\u635f\u574f\u3002\n\n\u4ecd\u8981\u5173\u95ed\u5417\uff1f",
			f.apply("\u5b89\u88c5\u5c1a\u672a\u5b8c\u6210\uff1b\u5171\u4eab\u7684 Windows \u4e2d\u53ef\u80fd\u4ecd\u6709\u6b64\u6e38\u620f\u7684\u6587\u4ef6\uff0c\u5176\u4ed6\u914d\u7f6e\u6587\u4ef6\u4e0d\u5e94\u4f7f\u7528\u6b64 Windows\uff0c\u76f4\u5230\u5b89\u88c5\u5b8c\u6210\u6216\u653e\u5f03\u4e3a\u6b62\uff0c\u5426\u5219\u53ef\u80fd\u635f\u574f\u3002\u4ecd\u8981\u5173\u95ed\u5417\uff1f"));
		// short texts, texts in paragraphs already, lists, version numbers and abbreviations are left alone
		for (String same: new String[] {"Delete the file?", "Really remove the profile Doom? It cannot be undone.", "One.\n\nTwo?",
				"These files are missing:\n\n- A.DLL\n- B.DLL\n- C.DLL", "Changes:\n\n- [cpu] core = auto.\n- [cpu] cycles = max.\n\nSave them?", null, "",
				"The profile uses the shared Windows 3.x of another profile and cannot be started for the time being, is that fine?",
				"Dieses Profil nutzt mehrere Abbilder und braucht daher zum Wechseln eine Taste, z. B. Strg+F4, ist das in Ordnung so?"})
			assertEquals(same, f.apply(same));
		// a list after its announcement; its lines stay together
		assertEquals("These files are missing:\n\n- A.DLL\n- B.DLL", f.apply("These files are missing:\n- A.DLL\n- B.DLL"));
		assertEquals("Done.\n\nThe folder is next to it.", f.apply("Done.\nThe folder is next to it."));
		// set twice it stays the same
		String once = f.apply("Under this Windows a game is being installed:\nC:\\WIN\nPlease finish the installation or give it up before the folder is put back. Go on?");
		assertEquals(once, f.apply(once));
	}

	/** alpha 55: language files in plugins/i18n that are not the ones of this version are found and put aside */
	@Test
	public void testPluginTexts() throws Exception {
		File dir = new File(Files.createTempDirectory("plugintexts").toFile(), "i18n");
		dir.mkdirs();
		assertNull(org.dbgl.util.PluginTexts.check(dir, java.util.Locale.GERMAN)); // none there
		for (String name: List.of("MessagesBundle.properties", "MessagesBundle_de.properties", "MessagesBundle_fr.properties"))
			try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("i18n/" + name)) {
				Files.copy(in, new File(dir, name).toPath());
			}
		Files.writeString(new File(dir, "MessagesBundle_xx.properties").toPath(), "button.ok = OK of a language of the user\n");
		assertNull(org.dbgl.util.PluginTexts.check(dir, java.util.Locale.GERMAN)); // the same as shipped
		// blanks at the end of a text are no difference (the files in dbgl.jar have them taken off by the build)
		File general = new File(dir, "MessagesBundle.properties");
		Files.writeString(general.toPath(), Files.readString(general.toPath(), StandardCharsets.UTF_8).replaceFirst("(?m)^(button\\.ok\\s*=.*?)\\r?$", "$1  "), StandardCharsets.UTF_8);
		assertNull(org.dbgl.util.PluginTexts.check(dir, java.util.Locale.GERMAN));
		// an older German file: one text reads differently, one is missing; the French one differs too, but is not in use
		File de = new File(dir, "MessagesBundle_de.properties");
		List<String> lines = new java.util.ArrayList<>(Files.readAllLines(de.toPath(), StandardCharsets.UTF_8));
		int at = -1, gone = -1;
		for (int i = 0; i < lines.size(); i++) {
			// (with or without blanks around "=": the files in the jar the build makes are written compactly)
			if (lines.get(i).matches("dialog\\.win3install\\.pending\\s*=.*"))
				at = i;
			if (lines.get(i).matches("dialog\\.win3install\\.later\\s*=.*"))
				gone = i;
		}
		lines.set(at, "dialog.win3install.pending = an older text");
		lines.remove(gone);
		Files.write(de.toPath(), lines, StandardCharsets.UTF_8);
		Files.writeString(new File(dir, "MessagesBundle_fr.properties").toPath(), "button.ok = autre\n");
		org.dbgl.util.PluginTexts.Difference d = org.dbgl.util.PluginTexts.check(dir, java.util.Locale.GERMAN);
		assertEquals(1, d.changed());
		assertEquals(1, d.missing());
		// all files dbgl.jar has too go aside together, also the general one that does not differ: left alone, DBGL would read
		// it from the folder for a German user whose German file is gone - everything in English
		assertEquals(List.of("MessagesBundle.properties", "MessagesBundle_de.properties", "MessagesBundle_fr.properties"), d.files().stream().map(File::getName).toList());
		assertNull(org.dbgl.util.PluginTexts.check(dir, java.util.Locale.ENGLISH)); // English reads the general file only
		assertEquals(List.of("MessagesBundle.properties", "MessagesBundle_es.properties", "MessagesBundle_es_.properties", "MessagesBundle_es__Capitalizado.properties"),
			org.dbgl.util.PluginTexts.chain(java.util.Locale.of("es", "", "Capitalizado")));
		File aside = org.dbgl.util.PluginTexts.setAside(dir, d, "STAMP");
		assertEquals(new File(dir.getParentFile(), "i18n-old-STAMP").getAbsoluteFile(), aside);
		assertTrue(new File(aside, "MessagesBundle_de.properties").isFile() && new File(aside, "MessagesBundle_fr.properties").isFile());
		assertTrue(new File(aside, "MessagesBundle.properties").isFile() && !new File(dir, "MessagesBundle.properties").exists());
		assertTrue(new File(dir, "MessagesBundle_xx.properties").isFile()); // a language of the user's own: not touched
		assertNull(org.dbgl.util.PluginTexts.check(dir, java.util.Locale.GERMAN));
	}

	/** alpha 54: a game in a ZIP: unpacked for DOSBox versions without archives, DOSBox-X's own mount with an overlay */
	@Test
	public void testZipStart() throws Exception {
		File dir = Files.createTempDirectory("zipstart").toFile();
		File zip = new File(dir, "GAME.ZIP"), zip7 = new File(dir, "GAME.7Z");
		try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(zip))) {
			for (String[] e: new String[][] {{"GAME.EXE", "MZ"}, {"DATA/LEVEL.DAT", "level 1"}, {"../EVIL.TXT", "outside"}}) {
				java.util.zip.ZipEntry ze = new java.util.zip.ZipEntry(e[0]);
				ze.setTime(System.currentTimeMillis() - 86_400_000L);
				out.putNextEntry(ze);
				out.write(e[1].getBytes(StandardCharsets.US_ASCII));
			}
		}
		Files.write(zip7.toPath(), new byte[] {'7', 'z'});
		int id = 424242;
		File changes = org.dbgl.util.ZipStart.ownChangesDir(id);
		org.apache.commons.io.FileUtils.deleteQuietly(changes);
		try {
			org.dbgl.model.aggregate.DosboxVersion staging = DosboxVersionFactory.create("DOSBox Staging 0.83.1", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", false, true, false,
				null, new File(DATA_DIR).getAbsolutePath(), "", "", new File(DATA_DIR, "dosbox-staging-0.83.0.conf").getAbsolutePath());
			org.dbgl.model.aggregate.DosboxVersion x = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2024.03.01", false, true, false, null,
				new File(DATA_DIR).getAbsolutePath(), "", "", new File(DATA_DIR, "dosbox-staging-0.83.0.conf").getAbsolutePath());
			assertEquals(org.dbgl.util.ZipStart.Way.UNPACK, org.dbgl.util.ZipStart.wayFor(staging));
			assertEquals(org.dbgl.util.ZipStart.Way.DOSBOX_X, org.dbgl.util.ZipStart.wayFor(x));
			assertEquals(org.dbgl.util.ZipStart.Way.UNPACK, org.dbgl.util.ZipStart.wayFor(DosboxVersionFactory.create("X old", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "0.82.20", false, true,
				false, null, "x", "", "", "x/dosbox.conf")));
			assertEquals(org.dbgl.util.ZipStart.Way.AS_IS, org.dbgl.util.ZipStart.wayFor(DosboxVersionFactory.create("Daum", SettingsService.DAUM_DOSBOX_FAM.title_, "2015.01.25", false, true,
				false, null, "x", "", "", "x/dosbox.conf")));
			java.util.function.Function<File, org.dbgl.model.aggregate.Profile> profile = archive -> {
				try {
					org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(staging, null);
					p.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + archive.getPath() + ":\\\"\nC:\nGAME.EXE\n", new File(dir, "game.conf"));
					return p;
				} catch (IOException e) {
					throw new IllegalStateException(e);
				}
			};
			// alpha 55: the game in a folder with a long name in the archive: DOS knows it by its short name only
			File zipLong = new File(dir, "LONG.ZIP");
			try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(zipLong))) {
				for (String e: new String[] {"LONGFOLDERX/", "LONGFOLDERX/GAME.EXE", "LONGFOLDERY/OTHER.DAT"}) {
					out.putNextEntry(new java.util.zip.ZipEntry(e));
					out.write(e.endsWith("/") ? new byte[0]: new byte[] {'M', 'Z'});
				}
			}
			assertEquals(List.of("LONGFO~1", "GAME.EXE"), org.dbgl.model.conf.DosboxShortNames.toDosPath(zipLong, new File("LONGFOLDERX/GAME.EXE")));
			assertEquals(List.of("LONGFO~2", "OTHER.DAT"), org.dbgl.model.conf.DosboxShortNames.toDosPath(zipLong, new File("LONGFOLDERY/OTHER.DAT")));
			assertEquals(new File(zipLong, "LONGFOLDERX/GAME.EXE"), org.dbgl.model.conf.DosboxShortNames.toHostPath(zipLong, "LONGFO~1\\GAME.EXE"));
			for (org.dbgl.model.aggregate.DosboxVersion v: List.of(x, staging)) {
				org.dbgl.model.aggregate.Profile pl = org.dbgl.model.factory.ProfileFactory.create(staging, null);
				pl.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + zipLong.getPath() + ":\\\"\nC:\ncd \\LONGFOLDERX\nGAME.EXE\n", new File(dir, "long.conf"));
				List<org.dbgl.util.ZipStart.Unpacked> ul = org.dbgl.util.ZipStart.prepare(pl, v, id);
				String auto = pl.getConfiguration().getAutoexec().toString();
				// also unpacked: the path in the work folder. There the two long folders get their numbers in the order the
				// file system lists them (as DOSBox numbers them), which is not the same everywhere: ~1 or ~2. In the archive
				// it is the order of the entries.
				assertTrue(auto, auto.contains(v == x ? "cd \\LONGFO~1": "cd \\LONGFO~") && !auto.contains("LONGFOLDERX"));
				org.dbgl.util.ZipStart.finish(ul, null);
			}
			org.dbgl.model.aggregate.Profile p = profile.apply(zip);
			assertTrue(p.getConfiguration().getAutoexec().getMountingpoints().toString(), org.dbgl.util.ZipStart.needsAdapting(p, staging));
			// alpha 55: a shortcut of a game in an archive starts it by DBGL (the profile file alone does not start), others as before
			assertTrue(org.dbgl.util.ExecuteUtils.shortcutNeedsDbgl(p));
			org.dbgl.model.aggregate.Profile plain = org.dbgl.model.factory.ProfileFactory.create(staging, null);
			plain.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\nmount C \"" + dir.getPath() + "\"\nC:\nGAME.EXE\n", new File(dir, "plain.conf"));
			assertFalse(org.dbgl.util.ExecuteUtils.shortcutNeedsDbgl(plain));

			// DOSBox Staging: unpacked into a work folder, nothing outside of it
			List<org.dbgl.util.ZipStart.Unpacked> u = org.dbgl.util.ZipStart.prepare(p, staging, id);
			assertEquals(1, u.size());
			File work = u.get(0).work();
			assertEquals("mount C \"" + work.getPath() + "\"", p.getConfiguration().getAutoexec().getMountingpoints().get(0).toString(false));
			assertTrue(new File(work, "GAME.EXE").isFile() && new File(work, "DATA/LEVEL.DAT").isFile());
			assertFalse(new File(work.getParentFile(), "EVIL.TXT").exists());
			// the game writes: a new file and a changed one
			Files.writeString(new File(work, "SAVE.DAT").toPath(), "saved");
			Files.writeString(new File(work, "DATA/LEVEL.DAT").toPath(), "level 2 reached");
			assertEquals(2, org.dbgl.util.ZipStart.finish(u, null));
			assertFalse(work.exists());
			File drive = org.dbgl.util.ZipStart.driveDir(changes, 'C');
			assertEquals("saved", Files.readString(new File(drive, "SAVE.DAT").toPath()));
			assertEquals("level 2 reached", Files.readString(new File(drive, "DATA/LEVEL.DAT").toPath()));
			assertFalse(new File(drive, "GAME.EXE").exists());

			// the next start has them again; a start whose end DBGL did not see is taken over by the next one
			p = profile.apply(zip);
			u = org.dbgl.util.ZipStart.prepare(p, staging, id);
			work = u.get(0).work();
			assertEquals("saved", Files.readString(new File(work, "SAVE.DAT").toPath()));
			assertEquals("level 2 reached", Files.readString(new File(work, "DATA/LEVEL.DAT").toPath()));
			Thread.sleep(20);
			Files.writeString(new File(work, "SAVE2.DAT").toPath(), "second");
			p = profile.apply(zip);
			u = org.dbgl.util.ZipStart.prepare(p, staging, id); // the left work folder: SAVE2.DAT kept, the folder gone
			assertFalse(work.exists());
			assertEquals("second", Files.readString(new File(drive, "SAVE2.DAT").toPath()));
			assertEquals(0, org.dbgl.util.ZipStart.finish(u, null));

			// DOSBox-X: its own mount of the archive, what the game writes into an overlay
			p = profile.apply(zip);
			assertTrue(org.dbgl.util.ZipStart.prepare(p, x, id).isEmpty());
			List<org.dbgl.model.conf.mount.Mount> m = p.getConfiguration().getAutoexec().getMountingpoints();
			assertEquals("mount C \"" + zip.getPath() + ":\\\"", m.get(0).toString(false));
			assertEquals("mount C \"" + changes.getPath() + "\" -t overlay", m.get(1).toString(false));

			// TEST2: what the game wrote into its ZIP (DOSBox-X's own notes not), a copy of the archive kept first
			Files.writeString(new File(drive, ".DBOVERLAY_DEL_OLD.TXT").toPath(), "");
			byte[] original = Files.readAllBytes(zip.toPath());
			List<org.dbgl.util.ZipStart.WriteBack> wb = org.dbgl.util.ZipStart.pendingWriteBacks(profile.apply(zip), id);
			assertEquals(1, wb.size());
			assertEquals(List.of("DATA/LEVEL.DAT", "SAVE.DAT", "SAVE2.DAT"), wb.get(0).files());
			assertFalse(org.dbgl.util.ZipStart.isRunning(id));
			File backup = org.dbgl.util.ZipStart.writeBack(wb.get(0), id);
			org.junit.Assert.assertArrayEquals(original, Files.readAllBytes(backup.toPath()));
			assertFalse(drive.exists());
			try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(zip)) {
				assertEquals("MZ", new String(z.getInputStream(z.getEntry("GAME.EXE")).readAllBytes(), StandardCharsets.US_ASCII));
				assertEquals("level 2 reached", new String(z.getInputStream(z.getEntry("DATA/LEVEL.DAT")).readAllBytes(), StandardCharsets.US_ASCII));
				assertEquals("saved", new String(z.getInputStream(z.getEntry("SAVE.DAT")).readAllBytes(), StandardCharsets.US_ASCII));
				assertNotNull(z.getEntry("SAVE2.DAT"));
				assertNull(z.getEntry(".DBOVERLAY_DEL_OLD.TXT"));
			}
			assertTrue(org.dbgl.util.ZipStart.pendingWriteBacks(profile.apply(zip), id).isEmpty());
			org.apache.commons.io.FileUtils.deleteQuietly(org.dbgl.util.ZipStart.backupDir(id));

			// a new profile for the ZIP: its most likely program, the archive as drive C (as the profile dialog makes it)
			assertEquals("GAME.EXE", org.dbgl.util.ZipStart.mainIn(zip));
			assertFalse(org.dbgl.util.ZipStart.isDbglExport(zip));
			File keen = new File(dir, "KEEN4.ZIP");
			try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(keen))) {
				for (String[] e: new String[][] {{"SETUP.EXE", "MZ setup that is the biggest file of all"}, {"KEEN4/KEEN4E.EXE", "MZ"}, {"KEEN4/GO.BAT", "keen4e"}}) {
					out.putNextEntry(new java.util.zip.ZipEntry(e[0]));
					out.write(e[1].getBytes(StandardCharsets.US_ASCII));
				}
			}
			assertEquals("KEEN4" + File.separator + "KEEN4E.EXE", org.dbgl.util.ZipStart.mainIn(keen));
			org.dbgl.model.aggregate.Profile fresh = org.dbgl.model.factory.ProfileFactory.create(staging, null);
			fresh.loadConfigurationData(GenericTextService.getInstance(), "[autoexec]\n", new File(dir, "new.conf"));
			String main = keen.getPath() + File.separator + org.dbgl.util.ZipStart.mainIn(keen);
			fresh.addRequiredMount(false, main, false);
			fresh.setAutoexecSettings(main, "");
			assertTrue(fresh.getConfigurationString(), fresh.getConfigurationString().contains("mount C \"" + keen.getPath() + ":\\\""));
			assertTrue(fresh.getConfigurationString(), fresh.getConfigurationString().contains("KEEN4E.EXE"));
			assertTrue(org.dbgl.util.ZipStart.needsAdapting(fresh, staging));

			// 7z: only DOSBox-X
			p = profile.apply(zip7);
			try {
				org.dbgl.util.ZipStart.prepare(p, staging, id);
				fail("7z unpacked");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("GAME.7Z"));
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(changes);
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
			File[] left = org.dbgl.util.ZipStart.workRoot().listFiles((d, n) -> n.startsWith(id + "-"));
			if (left != null)
				for (File f: left)
					org.apache.commons.io.FileUtils.deleteQuietly(f);
		}
	}

	/** alpha 54: another folder for the backups: DBGL's own backups move along, other files and a name already there stay */
	@Test
	public void testMoveBackups() throws Exception {
		File from = Files.createTempDirectory("backups-from").toFile(), to = Files.createTempDirectory("backups-to").toFile();
		try {
			for (String n: new String[] {"dbgl-backup-20261101-120000.zip", "dbgl-backup-before-update-x.zip", "before-0.101alpha53-from-0.101alpha52-20261125-100000.zip", "locked.txt",
					"stick-return-20261120-101010", "notes.txt", "photo.jpg", "dbgl-backup-2026-11-02.zip"})
				if (n.startsWith("stick-return-")) {
					new File(from, n).mkdirs();
					Files.writeString(new File(from, n + "/x.dat").toPath(), "x");
				} else {
					Files.writeString(new File(from, n).toPath(), n);
				}
			Files.writeString(new File(to, "dbgl-backup-2026-11-02.zip").toPath(), "there already");
			List<File> own = org.dbgl.service.BackupService.ownBackupsIn(from);
			assertEquals(own.toString(), 6, own.size());
			assertEquals(5, org.dbgl.service.BackupService.moveBackups(from, to));
			assertTrue(new File(to, "dbgl-backup-20261101-120000.zip").isFile() && new File(to, "locked.txt").isFile() && new File(to, "stick-return-20261120-101010/x.dat").isFile());
			assertEquals("there already", Files.readString(new File(to, "dbgl-backup-2026-11-02.zip").toPath()));
			assertTrue(new File(from, "dbgl-backup-2026-11-02.zip").isFile() && new File(from, "notes.txt").isFile() && new File(from, "photo.jpg").isFile());
			assertFalse(new File(from, "locked.txt").exists());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(from);
			org.apache.commons.io.FileUtils.deleteQuietly(to);
		}
	}

	/** alpha 54 (TEST5): the tooltip of a message in "Check" wrapped at spaces */
	@Test
	public void testCheckMessageWrapped() {
		String w = org.dbgl.gui.dialog.CheckProfilesDialog.wrapped("one two three four five six", 9);
		assertEquals("one two\nthree\nfour five\nsix", w);
		assertEquals("short", org.dbgl.gui.dialog.CheckProfilesDialog.wrapped("short", 100));
	}

	/** alpha 54 (Ctrl+K): words in any order, any case, without accents; the name starting with the word first */
	@Test
	public void testCommandSearch() {
		Runnable r = () -> {};
		java.util.List<org.dbgl.gui.dialog.CommandSearchDialog.Command> all = java.util.List.of(
			new org.dbgl.gui.dialog.CommandSearchDialog.Command("Sicherungen verwalten", "Datei", "", r),
			new org.dbgl.gui.dialog.CommandSearchDialog.Command("Automatische Sicherung", "Einstellungen › Allgemein", "", r),
			new org.dbgl.gui.dialog.CommandSearchDialog.Command("Größe der Bildschirmfotos", "Einstellungen › Oberfläche", "", r),
			new org.dbgl.gui.dialog.CommandSearchDialog.Command("Profil löschen", "Profile", "Strg+R", null),
			new org.dbgl.gui.dialog.CommandSearchDialog.Command("Importieren", "Profile › Sicherung", "", r));
		java.util.List<org.dbgl.gui.dialog.CommandSearchDialog.Command> found = org.dbgl.gui.dialog.CommandSearchDialog.find(all, "sich", 10);
		assertEquals(3, found.size());
		assertEquals("Sicherungen verwalten", found.get(0).name()); // the name starts with it
		assertEquals("Automatische Sicherung", found.get(1).name()); // a word of the name
		assertEquals("Importieren", found.get(2).name()); // only the place
		assertEquals("Größe der Bildschirmfotos", org.dbgl.gui.dialog.CommandSearchDialog.find(all, "GROSSE bild", 10).get(0).name());
		assertEquals("Größe der Bildschirmfotos", org.dbgl.gui.dialog.CommandSearchDialog.find(all, "grö", 10).get(0).name());
		assertEquals(1, org.dbgl.gui.dialog.CommandSearchDialog.find(all, "oberflache", 10).size());
		assertEquals(5, org.dbgl.gui.dialog.CommandSearchDialog.find(all, "", 10).size());
		assertEquals(2, org.dbgl.gui.dialog.CommandSearchDialog.find(all, "", 2).size());
		assertTrue(org.dbgl.gui.dialog.CommandSearchDialog.find(all, "xyz", 10).isEmpty());
		// what can be done now before what cannot, with the same score
		java.util.List<org.dbgl.gui.dialog.CommandSearchDialog.Command> two = java.util.List.of(
			new org.dbgl.gui.dialog.CommandSearchDialog.Command("Profil löschen", "Profile", "", null),
			new org.dbgl.gui.dialog.CommandSearchDialog.Command("Profil bearbeiten", "Profile", "", r));
		assertEquals("Profil bearbeiten", org.dbgl.gui.dialog.CommandSearchDialog.find(two, "profil", 10).get(0).name());
		// the texts of menus and settings as shown
		assertEquals("Import & Export", org.dbgl.gui.dialog.SettingsDialog.placeText("&Import && Export"));
		assertEquals("Thema", org.dbgl.gui.dialog.SettingsDialog.placeText(" Thema: "));
		assertNull(org.dbgl.gui.dialog.SettingsDialog.placeText("px"));
		assertNull(org.dbgl.gui.dialog.SettingsDialog.placeText("12345"));
		assertNull(org.dbgl.gui.dialog.SettingsDialog.placeText("x".repeat(81)));
		assertNull(org.dbgl.gui.dialog.SettingsDialog.placeText(null));
	}

	/** alpha 54: lists of known games of others taken over, the list of the community before the own one */
	@Test
	public void testKnownGamesCommunity() throws Exception {
		String md5a = "0123456789abcdef0123456789abcdef", md5b = "fedcba9876543210fedcba9876543210";
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> own = new java.util.ArrayList<>(org.dbgl.util.OwnKnownGames.parse("{\"format\":1,\"games\":[{\"title\":\"Own\",\"files\":[{\"name\":\"GAME.EXE\",\"md5\":\"" + md5a + "\"}]}]}"));
		assertEquals(1, own.size());
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> other = org.dbgl.util.OwnKnownGames.parse("{\"games\":[{\"title\":\"Other title\",\"files\":[{\"name\":\"game.exe\",\"md5\":\"" + md5a.toUpperCase()
				+ "\"}]},{\"title\":\"New\",\"year\":\"1993\",\"files\":[{\"name\":\"NEW.EXE\",\"md5\":\"" + md5b + "\"},{\"name\":\"SETUP.EXE\",\"md5\":\"" + md5a + "\",\"setup\":true}]},"
				+ "{\"title\":\"Bad\",\"files\":[{\"name\":\"../X.EXE\",\"md5\":\"" + md5b + "\"}]},{\"title\":\"\",\"files\":[]}]}");
		assertEquals(2, other.size()); // the path and the game without a title are left out
		assertEquals(1, org.dbgl.util.OwnKnownGames.merge(own, other)); // the same start program (any case) stays the own one
		assertEquals(2, own.size());
		assertEquals("Own", own.get(0).title());
		assertEquals("1993", own.get(1).year());
		assertEquals("SETUP.EXE", own.get(1).setupFile().name());
		assertEquals(0, org.dbgl.util.OwnKnownGames.merge(own, other));
		assertTrue(org.dbgl.util.OwnKnownGames.parse("not json").isEmpty());

		// the import: an own game wins over the same one in the list of the community, and says where it is from
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> community = org.dbgl.util.OwnKnownGames.parse("{\"games\":[{\"title\":\"Community\",\"files\":[{\"name\":\"GAME.EXE\",\"md5\":\"" + md5a
				+ "\"}]},{\"title\":\"Only there\",\"files\":[{\"name\":\"ONLY.EXE\",\"md5\":\"" + md5b + "\"}]}]}");
		java.util.List<org.dbgl.util.OwnKnownGames.Entry> known = org.dbgl.util.OwnKnownGames.withCommunity(own.subList(0, 1), community);
		assertEquals("Own", org.dbgl.util.OwnKnownGames.match(known, java.util.Map.of("GAME.EXE", md5a)).title());
		java.util.function.Function<org.dbgl.util.OwnKnownGames.Entry, String> source = org.dbgl.gui.dialog.wizard.ImportDirDialog.sourceOf(community, "own", "community");
		assertEquals("own", source.apply(org.dbgl.util.OwnKnownGames.match(known, java.util.Map.of("GAME.EXE", md5a))));
		assertEquals("community", source.apply(org.dbgl.util.OwnKnownGames.match(known, java.util.Map.of("ONLY.EXE", md5b))));

		// saved and read again as it was (also the file of the repository)
		File dir = java.nio.file.Files.createTempDirectory("dbgl-community").toFile();
		try {
			File f = new File(dir, "export.json");
			org.dbgl.util.OwnKnownGames.save(f, own);
			assertEquals(own, org.dbgl.util.OwnKnownGames.load(f));
			File repoList = new File("community/known-games.json");
			if (repoList.isFile())
				assertTrue(new org.json.JSONObject(java.nio.file.Files.readString(repoList.toPath())).has("games"));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
		}
	}

	/** alpha 54: on Windows "D:\GAMES" and "D:\Games" are the same folder (a start file in a mounted folder needs no mount of its own) */
	@Test
	public void testSamePathIgnoresCaseOnWindows() throws Exception {
		java.lang.reflect.Method m = org.dbgl.util.FilesUtils.class.getDeclaredMethod("samePath", File.class, File.class, boolean.class);
		m.setAccessible(true);
		assertTrue((Boolean)m.invoke(null, new File("/D/GAMES/BADMOJO"), new File("/D/Games/BADMOJO"), true));
		assertFalse((Boolean)m.invoke(null, new File("/D/GAMES/BADMOJO"), new File("/D/Games/BADMOJO"), false));
		assertTrue((Boolean)m.invoke(null, new File("/D/Games/BADMOJO"), new File("/D/Games/BADMOJO"), false));
		assertFalse((Boolean)m.invoke(null, new File("/D/Games/BADMOJO"), new File("/D/Games/BADMOJ"), true));
		if (org.dbgl.util.SystemUtils.IS_WINDOWS) {
			assertTrue(org.dbgl.util.FilesUtils.areRelated(new File("D:\\GAMES\\BADMOJO"), new File("D:\\Games\\BADMOJO\\WINDOWS\\WIN.COM")));
			assertEquals(new File("WINDOWS\\WIN.COM"), org.dbgl.util.FilesUtils.makeRelativeTo(new File("D:\\GAMES\\BADMOJO"), new File("D:\\Games\\BADMOJO\\WINDOWS\\WIN.COM")));
		} else {
			assertTrue(org.dbgl.util.FilesUtils.areRelated(new File("/d/games/badmojo"), new File("/d/games/badmojo/WINDOWS/WIN.COM")));
			assertFalse(org.dbgl.util.FilesUtils.areRelated(new File("/d/GAMES/badmojo"), new File("/d/games/badmojo/WINDOWS/WIN.COM")));
		}
	}

	/** alpha 54: DOSBox SVN of the macOS package found by itself, as family SVN with its configuration next to the folder */
	@Test
	public void testFindsSvnOfMacPackage() throws Exception {
		File dir = java.nio.file.Files.createTempDirectory("dbgl-svnmac").toFile();
		try {
			org.dbgl.service.FileLocationService fls = org.dbgl.service.FileLocationService.getInstance();
			assertNull(fls.svnMacIn(dir));
			File exe = new File(new File(dir, "DOSBox-SVN"), "dosbox");
			exe.getParentFile().mkdirs();
			java.nio.file.Files.write(exe.toPath(), new byte[] {1});
			org.dbgl.model.SearchResult r = fls.svnMacIn(dir);
			assertEquals(org.dbgl.model.SearchResult.ResultType.COMPLETE, r.result_);
			assertEquals("DOSBox SVN", r.dosbox_.getFamily());
			assertEquals("r4494", r.dosbox_.getVersion());
			assertEquals(exe.getCanonicalFile(), r.dosbox_.getCanonicalExe().getCanonicalFile());
			assertEquals(new File(dir, "dosbox-SVN.conf").getCanonicalFile(), r.dosbox_.getConfigurationCanonicalFile().getCanonicalFile());
			if (!org.dbgl.util.SystemUtils.IS_OSX)
				assertNull(fls.findSvnMac());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
		}
	}

	/** alpha 54 (TEST14): the table of scummvm --detect, old (3 columns) and new (4), also with a description too long */
	@Test
	public void testScummvmDetectParsed() {
		File root = new File("games").getAbsoluteFile(); // as ScummVM prints it on this system (D:\\... on Windows)
		String r = root.getPath() + File.separator;
		String old = "GameID                         Description                                                Full path\n"
				+ "------------------------------ ---------------------------------------------------------- ---------------------------------------------------------\n"
				+ "monkey2                        Monkey Island 2: LeChuck's Revenge (DOS/English)           " + r + "MI2\n";
		List<org.dbgl.util.Scummvm.Detected> a = org.dbgl.util.Scummvm.parseDetect(old, root);
		assertEquals(1, a.size());
		assertEquals("monkey2", a.get(0).id());
		assertEquals("Monkey Island 2: LeChuck's Revenge (DOS/English)", a.get(0).description());
		assertEquals(new File(root, "MI2"), a.get(0).path());
		String desc = "A very long description of a game that is much longer than the column for it (DOS/English/CD)";
		String neu = "EngineID       GameID          Description                                                Full Path\r\n"
				+ "-------------- --------------- ---------------------------------------------------------- ---------------------------------------------------------\r\n"
				+ "scumm          ft              Full Throttle (DOS/English)                                " + r + "Full Throttle\r\n"
				+ "sky            sky             " + desc + " " + r + "BASS\r\n" + "\r\nsome other line\r\n";
		List<org.dbgl.util.Scummvm.Detected> b = org.dbgl.util.Scummvm.parseDetect(neu, root);
		assertEquals(2, b.size());
		assertEquals("scumm:ft", b.get(0).id());
		assertEquals(new File(root, "Full Throttle"), b.get(0).path());
		assertEquals("sky:sky", b.get(1).id());
		assertEquals(desc, b.get(1).description());
		assertEquals(new File(root, "BASS"), b.get(1).path());
		assertTrue(org.dbgl.util.Scummvm.parseDetect("No games found\n", root).isEmpty());
	}

	/** alpha 54 (TEST14): detect and add with a stand-in for ScummVM (a script): the new target read from the scummvm.ini */
	@Test
	public void testScummvmDetectAndAdd() throws Exception {
		if (org.dbgl.util.SystemUtils.IS_WINDOWS)
			return;
		File dir = java.nio.file.Files.createTempDirectory("dbgl-scummvm").toFile();
		try {
			File games = new File(dir, "games/MI2");
			games.mkdirs();
			File exe = new File(dir, "scummvm");
			java.nio.file.Files.writeString(exe.toPath(), "#!/bin/sh\n"
					+ "case \"$*\" in\n"
					+ "  *--detect*) printf 'GameID   Description              Full path\\n-------- ------------------------ ---------\\nmonkey2  Monkey Island 2 (DOS)    " + games.getPath() + "\\n';;\n"
					+ "  *--add*) for a; do case \"$a\" in --config=*) c=\"${a#--config=}\";; esac; done; printf '[monkey2]\\ndescription=Monkey Island 2 (DOS)\\ngameid=monkey2\\npath=" + games.getPath() + "\\n' >> \"$c\";;\n"
					+ "esac\n");
			exe.setExecutable(true);
			File ini = new File(dir, "scummvm.ini");
			java.nio.file.Files.writeString(ini.toPath(), "[scummvm]\nversioninfo=2.9.0\n");
			List<org.dbgl.util.Scummvm.Detected> found = org.dbgl.util.Scummvm.detect(exe, new File(dir, "games"));
			assertEquals(1, found.size());
			assertEquals("monkey2", found.get(0).id());
			List<org.dbgl.util.Scummvm.Game> added = org.dbgl.util.Scummvm.add(exe, ini, found.get(0));
			assertEquals(1, added.size());
			assertEquals("monkey2", added.get(0).target());
			assertEquals(games, added.get(0).path());
			assertTrue(org.dbgl.util.Scummvm.add(exe, ini, found.get(0)).size() <= 1);
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
		}
	}

	/** alpha 54 (TEST15): the scummvm.ini of a USB stick: no paths of this computer, saves next to it, the games relative */
	@Test
	public void testScummvmStickIni() throws Exception {
		String host = "[scummvm]\nversioninfo=2.9.0\ngfx_mode=opengl\nsavepath=C:\\Users\\me\\Saves\nthemepath=/usr/share/scummvm\nfullscreen=true\n\n"
				+ "[monkey2]\ndescription=Monkey Island 2 (DOS)\ngameid=monkey2\npath=D:\\Games\\MI2\nsavepath=D:\\MI2saves\nlanguage=de\n\n[other]\ngameid=sky\npath=/x\n";
		String stick = org.dbgl.util.Scummvm.stickIni(host, java.util.Map.of("monkey2", "../../dosroot/MI2"));
		assertTrue(stick.contains("[scummvm]\r\nversioninfo=2.9.0\r\ngfx_mode=opengl\r\nfullscreen=true\r\nsavepath=saves\r\n"));
		assertTrue(stick.contains("[monkey2]\r\ndescription=Monkey Island 2 (DOS)\r\ngameid=monkey2\r\nlanguage=de\r\npath=../../dosroot/MI2\r\n"));
		assertFalse(stick.contains("[other]"));
		assertFalse(stick.contains("C:\\") || stick.contains("D:\\") || stick.contains("/usr/share"));
		// what it reads back: the game with its folder on the stick
		File dir = java.nio.file.Files.createTempDirectory("dbgl-scummvm-stick").toFile();
		try {
			File ini = new File(dir, "scummvm.ini");
			java.nio.file.Files.writeString(ini.toPath(), stick);
			List<org.dbgl.util.Scummvm.Game> games = org.dbgl.util.Scummvm.readIni(ini);
			assertEquals(1, games.size());
			assertEquals("monkey2", games.get(0).target());
			java.nio.file.Files.writeString(ini.toPath(), host);
			assertEquals(new File("D:\\MI2saves"), org.dbgl.util.Scummvm.saveDir(ini, "monkey2"));
			assertEquals(new File("C:\\Users\\me\\Saves"), org.dbgl.util.Scummvm.saveDir(ini, "other"));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
		}
	}

	/** alpha 54: ScummVM profiles get the 0.73 generation without a message, an unknown DOSBox version the message only once */
	@Test
	public void testGenerationMessageOnce() {
		java.io.PrintStream before = System.err;
		java.io.ByteArrayOutputStream err = new java.io.ByteArrayOutputStream();
		System.setErr(new java.io.PrintStream(err, true));
		try {
			for (int i = 0; i < 3; i++)
				assertEquals(Generation.official_073, gen(org.dbgl.util.Scummvm.FAMILY, "2.9.1"));
			assertEquals("", err.toString());
			for (int i = 0; i < 3; i++)
				assertEquals(Generation.official_073, gen("Some DOSBox", "test-once"));
			assertEquals(1, err.toString().split("could not be determined", -1).length - 1);
		} finally {
			System.setErr(before);
		}
	}

	/** alpha 54: the output log: the console gets everything, the file at most MAX bytes and a line that says the rest is missing */
	@Test
	public void testOutputLogLimited() throws Exception {
		java.io.ByteArrayOutputStream console = new java.io.ByteArrayOutputStream(), file = new java.io.ByteArrayOutputStream();
		java.io.OutputStream tee = new org.dbgl.util.OutputLog.Tee(console, new org.dbgl.util.OutputLog.Limited(file));
		byte[] chunk = new byte[1 << 20];
		java.util.Arrays.fill(chunk, (byte)'x');
		for (int i = 0; i < 6; i++)
			tee.write(chunk, 0, chunk.length);
		tee.write('y');
		tee.flush();
		assertEquals(6L * chunk.length + 1, console.size());
		String f = file.toString(StandardCharsets.US_ASCII);
		assertTrue(f.startsWith("xxx"));
		assertTrue(f.contains("output log is full"));
		assertEquals(org.dbgl.util.OutputLog.MAX, f.indexOf("\n[DBGL"));
		assertTrue(f.endsWith("console]\n")); // the y after the limit is not there
		assertTrue(org.dbgl.util.OldFiles.isDiagnostic(org.dbgl.util.OutputLog.NAME)); // listed in Manage log files
	}

	/** alpha 54: on a Mac a profile of DOSBox 0.74-3 in full screen is told (0.74-3 closes there on newer macOS), not elsewhere */
	@Test
	public void testMacFullscreen0743() throws Exception {
		File dir = Files.createTempDirectory("dbgl-mac0743").toFile();
		try {
			File conf = new File(dir, "dosbox-0.74-3.conf");
			Files.writeString(conf.toPath(), "[sdl]\nfullscreen=false\noutput=surface\n");
			org.dbgl.model.aggregate.DosboxVersion v = DosboxVersionFactory.create("DOSBox 0.74-3", SettingsService.OFFICIAL_DOSBOX_FAM.title_, "0.74-3", false, true, false, null, dir.getPath(), "",
				"", conf.getPath());
			v.loadConfigurationData(GenericTextService.getInstance(), Files.readString(conf.toPath(), StandardCharsets.UTF_8), conf);
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(v, null);
			assertFalse(org.dbgl.util.ProfileChecks.fullscreenCrashOnMac(p, true));
			p.getConfiguration().setValue("sdl", "fullscreen", "true");
			assertTrue(org.dbgl.util.ProfileChecks.fullscreenCrashOnMac(p, true));
			assertFalse(org.dbgl.util.ProfileChecks.fullscreenCrashOnMac(p, false)); // Windows, Linux: no crash known
			org.dbgl.model.aggregate.DosboxVersion svn = DosboxVersionFactory.create("DOSBox SVN", SettingsService.SVN_DOSBOX_FAM.title_, "r4494", false, true, false, null, dir.getPath(), "", "",
				conf.getPath());
			p.setDosboxVersion(svn);
			assertFalse(org.dbgl.util.ProfileChecks.fullscreenCrashOnMac(p, true));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 54 (TEST16): the portable ZIP of ScummVM for Windows and the checksum next to it; a part per DOSBox version */
	@Test
	public void testScummvmDownloadAsset() {
		String[] a = org.dbgl.util.DosboxUpdateChecker.scummvmWindowsAsset("2026.4.0");
		assertEquals("scummvm-2026.4.0-win32-x86_64.zip", a[0]);
		assertEquals("https://downloads.scummvm.org/frs/scummvm/2026.4.0/scummvm-2026.4.0-win32-x86_64.zip", a[1]);
		assertEquals("fb60cfc0828ed86ef24a60c04b9390676493ab85892d81c56d1de90367d56736",
			org.dbgl.util.DosboxUpdateChecker.sha256Of("FB60CFC0828ED86EF24A60C04B9390676493AB85892D81C56D1DE90367D56736  scummvm-2026.4.0-win32-x86_64.zip\n"));
		assertNull(org.dbgl.util.DosboxUpdateChecker.sha256Of("<html>not found</html>"));
		assertTrue(org.dbgl.util.DosboxInstaller.candidates(java.util.List.<String[]>of(a), true, false, false).size() == 1);
		assertEquals(java.util.List.of("scummvm.exe", "scummvm"), org.dbgl.util.DosboxInstaller.executableNames(org.dbgl.util.Scummvm.FAMILY));
	}

	/**
	 * alpha 55: a game installed under the shared Windows 3.x: the setup runs on the shared Windows itself; afterwards what is
	 * new or changed is in the overlay of the profile and the shared Windows is as before
	 */
	@Test
	public void testWin3SharedInstall() throws Exception {
		File root = Files.createTempDirectory("dbgl-win3install-").toFile();
		try {
			File drive = new File(root, "WIN"), win = new File(drive, "WINDOWS"), sys = new File(win, "SYSTEM"), other = new File(drive, "TOOLS");
			sys.mkdirs();
			other.mkdirs();
			Files.writeString(new File(win, "WIN.COM").toPath(), "com");
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nload=\r\n");
			Files.writeString(new File(win, "PROGMAN.INI").toPath(), "[Groups]\r\n");
			Files.writeString(new File(sys, "OLD.DLL").toPath(), "old");
			Files.writeString(new File(sys, "GONE.DLL").toPath(), "gone");
			Files.writeString(new File(drive, "AUTOEXEC.BAT").toPath(), "path c:\\windows\r\n");
			Files.writeString(new File(other, "TOOL.DAT").toPath(), "data");
			File overlay = new File(new File(root, "WIN3OVL"), "Game");
			org.dbgl.util.Win3Shared.Plan plan = org.dbgl.util.Win3Shared.planToInstall(drive, overlay);
			assertEquals(win, plan.windows());
			assertTrue(plan.gameOnC());
			assertNull(org.dbgl.util.Win3Shared.planToInstall(other, overlay)); // no Windows there
			assertTrue(org.dbgl.util.Win3Shared.pendingIn(overlay.getParentFile()).isEmpty());

			org.dbgl.util.Win3Shared.Pending p = org.dbgl.util.Win3Shared.beginInstall(plan, 7, false, null);
			assertEquals(7, p.profileId());
			assertEquals(1, org.dbgl.util.Win3Shared.pendingIn(overlay.getParentFile()).size());
			assertEquals(overlay.getAbsoluteFile(), p.overlayRoot());

			// what a setup does: a folder with the game, a line in WIN.INI, a new and a replaced DLL, one deleted, a group, the
			// start file changed, an empty folder; and a file elsewhere on the drive changed
			File game = new File(drive, "GAME");
			new File(game, "SAVE").mkdirs();
			Files.writeString(new File(game, "GAME.EXE").toPath(), "exe");
			Files.writeString(new File(game, "GAME.DAT").toPath(), "dat");
			Files.writeString(new File(win, "WIN.INI").toPath(), "[windows]\r\nload=\r\n[game]\r\npath=c:\\game\r\n");
			Files.writeString(new File(sys, "NEW.DLL").toPath(), "new");
			Files.writeString(new File(sys, "OLD.DLL").toPath(), "newer");
			Files.writeString(new File(win, "GAME.GRP").toPath(), "grp");
			Files.writeString(new File(win, "GSETUP.EXE").toPath(), "uninstall");
			new File(sys, "GONE.DLL").delete();
			Files.writeString(new File(drive, "AUTOEXEC.BAT").toPath(), "path c:\\windows;c:\\game\r\n");
			Files.writeString(new File(other, "TOOL.DAT").toPath(), "changed!");
			Files.writeString(new File(win, "WIN386.SWP").toPath(), "swap"); // comes and goes: not the profile's

			// DOSBox with the setup is noted by its process: a DBGL started later can tell that it still runs
			assertFalse(org.dbgl.util.Win3Shared.setupRunning(p));
			org.dbgl.util.Win3Shared.noteRunning(p, ProcessHandle.current().pid());
			assertTrue(org.dbgl.util.Win3Shared.setupRunning(p));
			Files.writeString(new File(p.dir(), "running.txt").toPath(), "999999999\n0\n"); // no such process
			assertFalse(org.dbgl.util.Win3Shared.setupRunning(p));
			org.dbgl.util.Win3Shared.noteRunning(p, ProcessHandle.current().pid());
			org.dbgl.util.Win3Shared.noteNotRunning(p);
			assertFalse(org.dbgl.util.Win3Shared.setupRunning(p));
			// a profile made for an installation never begun: noted as such, holds nothing back, forgotten when given up
			File overlayNew = new File(new File(root, "WIN3OVL"), "Fresh");
			org.dbgl.util.Win3Shared.Plan planNew = org.dbgl.util.Win3Shared.planToInstall(drive, overlayNew);
			org.dbgl.util.Win3Shared.notePlanned(planNew, 77, false);
			org.dbgl.util.Win3Shared.Pending fresh = org.dbgl.util.Win3Shared.pending(org.dbgl.util.Win3Shared.installDir(overlayNew));
			assertTrue(fresh.fresh() && !fresh.choosing() && (fresh.profileId() == 77));
			// the note of another DBGL that uses the same DOSroot is none of ours (its number means another profile here)
			File stateNew = new File(org.dbgl.util.Win3Shared.installDir(overlayNew), "install.properties");
			String ours = Files.readString(stateNew.toPath(), StandardCharsets.UTF_8);
			assertTrue(ours, ours.contains("owner="));
			Files.writeString(stateNew.toPath(), ours.replaceFirst("(?m)^owner=.*$", "owner=/another/dbgl"), StandardCharsets.UTF_8);
			assertNull(org.dbgl.util.Win3Shared.pending(org.dbgl.util.Win3Shared.installDir(overlayNew)));
			Files.writeString(stateNew.toPath(), ours, StandardCharsets.UTF_8);
			assertEquals(planNew.windows().getAbsoluteFile(), org.dbgl.util.Win3Shared.planOf(fresh).windows().getAbsoluteFile());
			assertEquals(overlayNew.getAbsoluteFile(), org.dbgl.util.Win3Shared.planOf(fresh).overlay());
			assertEquals(0, org.dbgl.util.Win3Shared.newFiles(fresh));
			org.dbgl.util.Win3Shared.abortInstall(fresh, null);
			assertFalse(org.dbgl.util.Win3Shared.installDir(overlayNew).exists());
			// opened again before it is taken over: the setup has written (new files; the swap file is none)
			assertFalse(p.choosing());
			assertTrue(org.dbgl.util.Win3Shared.newFiles(p) > 0);
			// a lasting backup of the Windows folder, on request: a ZIP archive with the folder in it, without swap files
			File backups = new File(root, "backups");
			assertNull(org.dbgl.util.Win3Shared.lastWindowsBackup(win, backups));
			File zip = org.dbgl.util.Win3Shared.backupWindows(win, backups, null);
			assertEquals(zip, org.dbgl.util.Win3Shared.lastWindowsBackup(win, backups));
			assertEquals(backups.getAbsoluteFile(), zip.getAbsoluteFile().getParentFile()); // among the backups, a kind of its own, locked
			assertEquals(org.dbgl.util.BackupCatalog.Kind.WINDOWS3X, org.dbgl.util.BackupCatalog.kindOf(zip.getName()));
			assertTrue(org.dbgl.util.BackupCatalog.locked(backups).contains(zip.getName()));
			// it says where it is from, and is put back there: the folder there now is renamed, not deleted
			assertEquals(win.getAbsoluteFile(), org.dbgl.util.Win3Shared.restoreTarget(zip));
			File winCopy = new File(root, "RESTORE/WINDOWS");
			winCopy.mkdirs();
			Files.writeString(new File(winCopy, "NOW.TXT").toPath(), "the folder before the backup is put back");
			File aside = org.dbgl.util.Win3Shared.restoreWindows(zip, winCopy, "STAMP", null);
			assertEquals(new File(root, "RESTORE/WINDOWS.before-restore-STAMP").getAbsoluteFile(), aside);
			assertTrue(new File(aside, "NOW.TXT").isFile() && !new File(winCopy, "NOW.TXT").exists());
			org.junit.Assert.assertArrayEquals(Files.readAllBytes(new File(win, "WIN.INI").toPath()), Files.readAllBytes(new File(winCopy, "WIN.INI").toPath()));
			assertTrue(new File(winCopy, "SYSTEM").isDirectory());
			assertNull(org.dbgl.util.Win3Shared.restoreWindows(zip, new File(root, "RESTORE/NEWPLACE"), "STAMP", null)); // none there before
			assertTrue(new File(root, "RESTORE/NEWPLACE/WIN.INI").isFile());
			try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(zip)) {
				assertNotNull(z.getEntry(win.getName() + "/WIN.INI"));
				assertNull(z.getEntry(win.getName() + "/WIN386.SWP"));
			}
			org.dbgl.util.Win3Shared.Installed done = org.dbgl.util.Win3Shared.finishInstall(p, null);
			// the shared Windows as before
			assertEquals("[windows]\r\nload=\r\n", Files.readString(new File(win, "WIN.INI").toPath()));
			assertEquals("old", Files.readString(new File(sys, "OLD.DLL").toPath()));
			assertEquals("gone", Files.readString(new File(sys, "GONE.DLL").toPath()));
			assertEquals("path c:\\windows\r\n", Files.readString(new File(drive, "AUTOEXEC.BAT").toPath()));
			assertFalse(game.exists());
			assertFalse(new File(sys, "NEW.DLL").exists());
			assertFalse(new File(win, "GAME.GRP").exists());
			// the overlay: what is new and what changed
			assertEquals("exe", Files.readString(new File(overlay, "GAME/GAME.EXE").toPath()));
			assertTrue(new File(overlay, "GAME/SAVE").isDirectory());
			assertTrue(Files.readString(new File(overlay, "WINDOWS/WIN.INI").toPath()).contains("[game]"));
			assertEquals("new", Files.readString(new File(overlay, "WINDOWS/SYSTEM/NEW.DLL").toPath()));
			assertEquals("newer", Files.readString(new File(overlay, "WINDOWS/SYSTEM/OLD.DLL").toPath()));
			assertTrue(Files.readString(new File(overlay, "AUTOEXEC.BAT").toPath()).contains("c:\\game"));
			assertFalse(new File(overlay, "WINDOWS/PROGMAN.INI").exists()); // not changed
			assertFalse(new File(overlay, "WINDOWS/WIN386.SWP").exists());
			// told: the programs (the game before those in Windows), what was deleted, what changed elsewhere
			assertEquals(List.of("C:\\GAME\\GAME.EXE", "C:\\WINDOWS\\GSETUP.EXE"), done.programs());
			assertEquals(List.of("WINDOWS/SYSTEM/GONE.DLL"), done.deleted());
			assertEquals(List.of("TOOLS/TOOL.DAT"), done.changedElsewhere());
			assertEquals("changed!", Files.readString(new File(other, "TOOL.DAT").toPath()));
			assertEquals(4, done.restored()); // WIN.INI, OLD.DLL, AUTOEXEC.BAT, GONE.DLL
			// taken over, but not finished: the program of the game is not chosen yet. The folder of the installation says so
			// (without backup and snapshot) and has the programs to choose from, until the choice is confirmed
			List<org.dbgl.util.Win3Shared.Pending> left = org.dbgl.util.Win3Shared.pendingIn(overlay.getParentFile());
			assertEquals(1, left.size());
			assertTrue(left.get(0).choosing());
			assertEquals(done.programs(), left.get(0).programs());
			assertEquals(p.profileId(), left.get(0).profileId());
			assertEquals(p.begun(), left.get(0).begun());
			assertEquals(0, org.dbgl.util.Win3Shared.newFiles(left.get(0)));
			assertEquals(1, org.dbgl.util.Win3Shared.installDir(overlay).list().length);
			org.dbgl.util.Win3Shared.forget(left.get(0));
			assertTrue(org.dbgl.util.Win3Shared.pendingIn(overlay.getParentFile()).isEmpty());
			assertFalse(org.dbgl.util.Win3Shared.installDir(overlay).exists());
			// with DOSBox-X as with DOSBox Staging the files are in the folder itself
			assertEquals(overlay, org.dbgl.util.Win3Shared.overlayRoot(overlay, true));
			assertEquals(overlay, org.dbgl.util.Win3Shared.overlayRoot(overlay, false));
			// the mounts: while the setup runs no overlay; afterwards C:, its overlay and what it was installed from
			assertEquals(1, org.dbgl.util.Win3Shared.installMounts(plan, null).size());
			assertEquals(2, org.dbgl.util.Win3Shared.installedMounts(plan, null).size());
			assertTrue(org.dbgl.util.Win3Shared.installedMounts(plan, null).get(1) instanceof org.dbgl.model.conf.mount.OverlayMount);
			// given up instead of finished: what the setup wrote is deleted (nothing goes into the overlay), Windows as before
			File overlay3 = new File(new File(root, "WIN3OVL"), "Three");
			org.dbgl.util.Win3Shared.Pending p3 = org.dbgl.util.Win3Shared.beginInstall(org.dbgl.util.Win3Shared.planToInstall(drive, overlay3), 9, false, null);
			assertEquals(overlay3.getAbsoluteFile(), org.dbgl.util.Win3Shared.overlayOf(p3));
			new File(drive, "GAME3/DATA").mkdirs();
			Files.writeString(new File(drive, "GAME3/GAME3.EXE").toPath(), "exe");
			Files.writeString(new File(win, "WIN.INI").toPath(), "changed by the setup");
			Files.writeString(new File(sys, "THREE.DLL").toPath(), "new");
			new File(sys, "OLD.DLL").delete();
			org.dbgl.util.Win3Shared.Installed gone = org.dbgl.util.Win3Shared.abortInstall(p3, null);
			assertFalse(new File(drive, "GAME3").exists());
			assertFalse(new File(sys, "THREE.DLL").exists());
			assertEquals("[windows]\r\nload=\r\n", Files.readString(new File(win, "WIN.INI").toPath()));
			assertEquals("old", Files.readString(new File(sys, "OLD.DLL").toPath()));
			assertFalse(overlay3.exists()); // nothing kept
			assertFalse(org.dbgl.util.Win3Shared.installDir(overlay3).exists());
			assertEquals(List.of("WINDOWS/SYSTEM/OLD.DLL"), gone.deleted());
			assertTrue(org.dbgl.util.Win3Shared.pendingIn(overlay3.getParentFile()).isEmpty());
			// Windows in the DOSroot itself: the folder of the overlays is on its drive then and no part of it (neither the
			// backup being made nor the overlays of other games are taken for files of the setup)
			File overlay2 = new File(new File(drive, "WIN3OVL"), "Two");
			new File(drive, "WIN3OVL/Other/GAME2").mkdirs();
			Files.writeString(new File(drive, "WIN3OVL/Other/GAME2/TWO.EXE").toPath(), "other");
			org.dbgl.util.Win3Shared.Pending p2 = org.dbgl.util.Win3Shared.beginInstall(org.dbgl.util.Win3Shared.planToInstall(drive, overlay2), 8, false, null);
			Files.writeString(new File(drive, "NEW.EXE").toPath(), "new");
			Files.writeString(new File(drive, "WIN3OVL/Other/GAME2/SAVE.DAT").toPath(), "written meanwhile");
			// DOSBox with the setup has ended: what is new now is the setup's. A file another game writes on the drive before
			// the installation is finished (a saved game; the drive may be a whole DOSroot) is not, and stays where it is
			org.dbgl.util.Win3Shared.noteSetupEnded(p2);
			new File(drive, "OTHERGAME").mkdirs();
			Files.writeString(new File(drive, "OTHERGAME/SAVE1.DAT").toPath(), "saved meanwhile");
			Files.writeString(new File(win, "LATER.INI").toPath(), "in Windows: taken anyway");
			// a finish that stopped halfway had taken a program over already: it is still in the list when it is tried again
			Files.writeString(new File(p2.dir(), "programs.txt").toPath(), "OLDRUN/EARLY.EXE\n");
			org.dbgl.util.Win3Shared.Installed done2 = org.dbgl.util.Win3Shared.finishInstall(p2, null);
			assertEquals(List.of("C:\\NEW.EXE", "C:\\OLDRUN\\EARLY.EXE"), done2.programs());
			assertFalse(new File(p2.dir(), "programs.txt").exists());
			assertTrue(new File(drive, "OTHERGAME/SAVE1.DAT").isFile());
			assertFalse(new File(overlay2, "OTHERGAME/SAVE1.DAT").exists());
			assertTrue(done2.changedElsewhere().contains("OTHERGAME/SAVE1.DAT"));
			assertTrue(new File(overlay2, "WINDOWS/LATER.INI").isFile() && !new File(win, "LATER.INI").exists());
			// given up after it was taken over (the program not chosen): only the note goes, nothing is on the shared Windows
			org.dbgl.util.Win3Shared.Pending chosen2 = org.dbgl.util.Win3Shared.pending(org.dbgl.util.Win3Shared.installDir(overlay2));
			assertTrue(chosen2.choosing());
			org.dbgl.util.Win3Shared.abortInstall(chosen2, null);
			assertFalse(org.dbgl.util.Win3Shared.installDir(overlay2).exists());
			assertEquals(2, done2.moved()); // NEW.EXE and LATER.INI
			assertTrue(new File(overlay2, "NEW.EXE").isFile());
			assertFalse(new File(overlay2, "WIN3OVL").exists());
			assertTrue(new File(drive, "WIN3OVL/Other/GAME2/SAVE.DAT").isFile());
			assertTrue(done2.changedElsewhere().equals(List.of("OTHERGAME/SAVE1.DAT")) && done2.deleted().isEmpty());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(root);
		}
	}

	/**
	 * alpha 55: DOSBox-X does not read an .mds CD image ("Could not load image file: ...CivNet.mds", 2026.12.01): it gets the
	 * .mdf next to it; DOSBox Staging keeps the .mds
	 */
	@Test
	public void testMdsBecomesMdfForDosboxX() throws IOException {
		File dir = Files.createTempDirectory("dbgl-mds-").toFile();
		try {
			File mds = new File(dir, "Game.mds"), mdf = new File(dir, "Game.MDF"), alone = new File(dir, "Alone.mds");
			Files.writeString(mds.toPath(), "mds");
			Files.writeString(mdf.toPath(), "mdf");
			Files.writeString(alone.toPath(), "mds");
			assertEquals(mdf, org.dbgl.util.FilesUtils.mdfOf(mds));
			assertNull(org.dbgl.util.FilesUtils.mdfOf(alone));
			assertNull(org.dbgl.util.FilesUtils.mdfOf(mdf));
			String autoexec = "[autoexec]\nimgmount D \"" + mds.getPath() + "\" -t cdrom\nimgmount E \"" + alone.getPath() + "\" -t cdrom\n";
			org.dbgl.model.aggregate.DosboxVersion vx = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", false, true, false, null, "dosboxx", "",
				"", "dosboxx/dosbox-x.conf");
			org.dbgl.model.aggregate.Profile px = org.dbgl.model.factory.ProfileFactory.create(vx, null);
			px.getConfiguration().loadDataWithAutoexec(GenericTextService.getInstance(), autoexec, null, null);
			assertTrue(px.adaptImageMountsToDosbox());
			List<org.dbgl.model.conf.mount.Mount> mx = px.getConfiguration().getAutoexec().getMountingpoints();
			assertEquals(mdf.getPath(), ((org.dbgl.model.conf.mount.ImageMount)mx.get(0)).getImgPathStrings()[0]);
			assertTrue(mx.get(0).toString(), mx.get(0).toString().contains("Game.MDF") && mx.get(0).toString().toLowerCase().startsWith("imgmount d "));
			assertEquals(alone.getPath(), ((org.dbgl.model.conf.mount.ImageMount)mx.get(1)).getImgPathStrings()[0]); // no .mdf: as it is
			assertFalse(px.adaptImageMountsToDosbox()); // nothing left to change
			org.dbgl.model.aggregate.DosboxVersion vs = DosboxVersionFactory.create("DOSBox Staging 0.83.1", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.1", false, true, false, null,
				"staging", "", "", "staging/dosbox.conf");
			org.dbgl.model.aggregate.Profile ps = org.dbgl.model.factory.ProfileFactory.create(vs, null);
			ps.getConfiguration().loadDataWithAutoexec(GenericTextService.getInstance(), autoexec, null, null);
			ps.adaptImageMountsToDosbox();
			assertEquals(mds.getPath(), ((org.dbgl.model.conf.mount.ImageMount)ps.getConfiguration().getAutoexec().getMountingpoints().get(0)).getImgPathStrings()[0]);
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
		}
	}

	/**
	 * alpha 55, with a real driver disk (S3 Trio64V 1.70.04) and the Windows for Workgroups 3.11 it was installed in: the
	 * copy of the setup file in SYSTEM (OEM0.INF) names files that are not there and not needed (the grabber for standard
	 * mode, a font this Windows has under another name) and files that are in the folder of Windows itself (INI files)
	 */
	@Test
	public void testWin3InfFilesOfAnInstalledDriver() throws IOException {
		String inf = "[display]\r\nD608 = 1:s3trio.drv, \"S3 640x480 256\",\"100,96,96\", 1:vgacolor.2gr, 1:vgalogo.lgo, 1:vdds3764.386, 1:vga_eng.3gr,, 1:vgalogo.rle, D0608\r\n"
				+ "[D0608]\r\n1:8811_swc.ini, 0:\r\n1:dciman.dll, 0:system\r\n1:udh.dll,    0:system, system.ini, DRIVERS, \"VIDS.DRAW\", \"VIDS.DRAW=UDH.DLL\"\r\n"
				+ ",,system.ini, DISPLAY, \"screen-size\", \"screen-size=640\"\r\n"
				+ "[sysfonts]\r\n1:vgasys.fon,\"System\", \"100,96,96\"\r\n[fixedfonts]\r\n1:vgafix.fon,\"Fixed\", \"100,96,96\"\r\n[oemfonts]\r\n1:vgaoem.fon,\"Terminal\", \"100,96,96\",1\r\n";
		File root = Files.createTempDirectory("dbgl-inf2-").toFile().getCanonicalFile();
		try {
			File win = new File(root, "WINDOWS"), system = new File(win, "SYSTEM"), disk = new File(root, "disk");
			system.mkdirs();
			disk.mkdirs();
			for (String n: new String[] {"S3TRIO.DRV", "VGA_ENG.3GR", "VDDS3764.386", "VGASYS.FON", "VGAFIX.FON", "VGA850.FON", "DCIMAN.DLL", "UDH.DLL", "OEM0.INF"})
				Files.write(new File(system, n).toPath(), new byte[] {0});
			Files.write(new File(win, "8811_SWC.INI").toPath(), new byte[] {0});
			org.dbgl.util.Win3Inf.Driver d = org.dbgl.util.Win3Inf.displays(inf, null, new File(system, "OEM0.INF")).get(0);
			assertEquals(java.util.Set.of("8811_swc.ini"), d.toWindows());
			assertEquals("286grabber", d.optional().get("vgacolor.2gr"));
			assertEquals("oemfonts.fon", d.optional().get("vgaoem.fon"));
			assertFalse(d.optional().containsKey("s3trio.drv") || d.optional().containsKey("vga_eng.3gr") || d.optional().containsKey("udh.dll"));
			org.dbgl.util.Win3Inf.Files_ files = org.dbgl.util.Win3Inf.files(d, List.of(system), List.of(win));
			assertTrue(files.missing().toString(), files.complete());
			assertEquals(List.of("VGACOLOR.2GR", "VGAOEM.FON"), files.skipped());
			assertTrue(files.toCopy().isEmpty() && files.toExpand().isEmpty());
			// the lines of what was skipped stay as Windows has them; the others are entered
			String lines = org.dbgl.util.Win3Inf.changes(d, files).toString();
			assertFalse(lines, lines.contains("286grabber") || lines.contains("oemfonts.fon"));
			assertTrue(lines, lines.contains("display.drv=s3trio.drv") && lines.contains("fonts.fon=vgasys.fon") && lines.contains("screen-size=640") && lines.contains("VIDS.DRAW=UDH.DLL"));
			// without the folder of Windows the INI file counts as missing; a file the driver needs is never skipped
			assertEquals(List.of("8811_SWC.INI"), org.dbgl.util.Win3Inf.files(d, List.of(system)).missing());
			new File(system, "UDH.DLL").delete();
			assertEquals(List.of("UDH.DLL"), org.dbgl.util.Win3Inf.files(d, List.of(system), List.of(win)).missing());
			// from the driver disk: what is there is brought, also the font and the grabber; the INI file is for the folder of Windows
			for (String n: new String[] {"OEMSETUP.INF", "VGACOLOR.2GR", "udh.dll", "8811_swc.ini"})
				Files.write(new File(disk, n).toPath(), new byte[] {0});
			org.dbgl.util.Win3Inf.Driver fromDisk = org.dbgl.util.Win3Inf.displays(inf, null, new File(disk, "OEMSETUP.INF")).get(0);
			new File(win, "8811_SWC.INI").delete();
			files = org.dbgl.util.Win3Inf.files(fromDisk, List.of(system), List.of(win));
			assertEquals(List.of("VGACOLOR.2GR", "8811_swc.ini", "udh.dll"), files.toCopy().stream().map(File::getName).toList());
			assertEquals(List.of("VGAOEM.FON"), files.skipped());
			assertTrue(org.dbgl.util.Win3Inf.changes(fromDisk, files).toString().contains("286grabber=vgacolor.2gr"));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(root);
		}
	}

	/** a program of 16-bit Windows that imports the modules named (the least of an NE header that says so) */
	private static byte[] neProgram(String... modules) {
		byte[] b = new byte[0x200];
		b[0] = 'M';
		b[1] = 'Z';
		b[0x3c] = 0x40;
		int ne = 0x40, table = 0x40, names = 0x80; // the tables, counted from the NE header
		b[ne] = 'N';
		b[ne + 1] = 'E';
		b[ne + 0x1e] = (byte)modules.length;
		b[ne + 0x28] = (byte)table;
		b[ne + 0x2a] = (byte)names;
		int at = 1; // the first byte of the table of names is empty
		for (int i = 0; i < modules.length; i++) {
			b[ne + table + 2 * i] = (byte)at;
			b[ne + names + at] = (byte)modules[i].length();
			System.arraycopy(modules[i].getBytes(StandardCharsets.ISO_8859_1), 0, b, ne + names + at + 1, modules[i].length());
			at += 1 + modules[i].length();
		}
		return b;
	}

	/** alpha 55: a game of Windows 3.x that needs WinG (WING.DLL) and a Windows that has none: told by "Check profiles" */
	@Test
	public void testWin3NeedsWinG() throws Exception {
		assertEquals(List.of("kernel", "gdi", "user", "wing"), org.dbgl.util.Win3x.neImports(neProgram("KERNEL", "GDI", "USER", "WING")));
		assertTrue(org.dbgl.util.Win3x.neImports(program("PE")).isEmpty());
		assertTrue(org.dbgl.util.Win3x.neImports(new byte[] {'M', 'Z', 0}).isEmpty());
		assertTrue(org.dbgl.util.Win3x.neImports(null).isEmpty());
		File root = Files.createTempDirectory("dbgl-wing-").toFile().getCanonicalFile();
		try {
			File win = new File(root, "WINDOWS"), system = new File(win, "SYSTEM"), game = new File(root, "CIVNET"), other = new File(root, "OTHER"), own = new File(root, "OWN");
			system.mkdirs();
			game.mkdirs();
			other.mkdirs();
			own.mkdirs();
			Files.write(new File(win, "WIN.COM").toPath(), program("MZ"));
			Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n", StandardCharsets.ISO_8859_1);
			Files.write(new File(game, "CIVNET.EXE").toPath(), neProgram("KERNEL", "GDI", "WING", "MMSYSTEM"));
			Files.write(new File(other, "PLAIN.EXE").toPath(), neProgram("KERNEL", "GDI", "USER")); // its library draws with WinG
			Files.write(new File(other, "DRAW.DLL").toPath(), neProgram("KERNEL", "WING"));
			Files.write(new File(own, "OWN.EXE").toPath(), neProgram("KERNEL", "WING")); // brings its own WING.DLL
			Files.write(new File(own, "WING.DLL").toPath(), neProgram("KERNEL"));
			Files.write(new File(root, "NOWING.EXE").toPath(), neProgram("KERNEL", "GDI", "USER"));
			org.dbgl.util.Win3x.Install in = org.dbgl.util.Win3x.of(new File(win, "WIN.COM"));
			List<org.dbgl.model.conf.mount.Mount> mounts = List.of(org.dbgl.model.factory.MountFactory.create("mount C \"" + root.getPath() + "\""));
			List<org.dbgl.util.ProfileChecks.Problem> found = new java.util.ArrayList<>();
			org.dbgl.util.Win3x.needs(in, List.of("C:\\CIVNET\\CIVNET.EXE"), mounts, found);
			assertEquals(List.of("win3needwing"), found.stream().map(org.dbgl.util.ProfileChecks.Problem::key).toList());
			assertEquals("CIVNET.EXE", found.get(0).args()[1]);
			found.clear();
			org.dbgl.util.Win3x.needs(in, List.of("C:\\OTHER\\PLAIN.EXE"), mounts, found);
			assertEquals("DRAW.DLL", found.get(0).args()[1]);
			found.clear();
			org.dbgl.util.Win3x.needs(in, List.of("C:\\OWN\\OWN.EXE", "C:\\NOWING.EXE"), mounts, found);
			assertTrue(found.toString(), found.isEmpty());
			// WinG installed in this Windows: nothing told
			Files.write(new File(system, "WING.DLL").toPath(), neProgram("KERNEL"));
			org.dbgl.util.Win3x.needs(in, List.of("C:\\CIVNET\\CIVNET.EXE", "C:\\OTHER\\PLAIN.EXE"), mounts, found);
			assertTrue(found.toString(), found.isEmpty());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(root);
		}
	}

	@Test
	public void testWindowsSetupEntry() {
		// alpha 57: the version of the entry of the setup under "Apps", numbered as tools/mkinstaller.py does
		assertEquals("0.101.57", org.dbgl.util.WindowsSetupEntry.numericVersion("0.101alpha57"));
		assertEquals("0.101.203", org.dbgl.util.WindowsSetupEntry.numericVersion("0.101beta3"));
		assertEquals("0.101.401", org.dbgl.util.WindowsSetupEntry.numericVersion("0.101rc1"));
		assertEquals("0.101.999", org.dbgl.util.WindowsSetupEntry.numericVersion("0.101"));
		assertNull(org.dbgl.util.WindowsSetupEntry.numericVersion("?.?"));
		String out = "\r\nHKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\{DD5E3EB1-B99A-45C1-B2E7-6DE716B93917}_is1\r\n"
				+ "    DisplayVersion    REG_SZ    0.101.56\r\n\r\n";
		assertEquals("0.101.56", org.dbgl.util.WindowsSetupEntry.value(out, "DisplayVersion"));
		assertEquals("C:\\Users\\Name\\AppData\\Local\\Programs\\DBGL Extended Edition\\",
			org.dbgl.util.WindowsSetupEntry.value("    InstallLocation    REG_SZ    C:\\Users\\Name\\AppData\\Local\\Programs\\DBGL Extended Edition\\\r\n", "InstallLocation"));
		assertNull(org.dbgl.util.WindowsSetupEntry.value(out, "InstallLocation"));
	}
	@Test
	public void testWin3ExtrasSkipped() throws Exception {
		// alpha 57: files of an archive left out for their names are counted, so the windows can say it
		File dir = Files.createTempDirectory("dbglskip").toFile();
		try {
			File zip = new File(dir, "d.zip");
			try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(zip))) {
				for (String name: List.of("DRV/OEMSETUP.INF", "DRV/NUL", "DRV/com1.txt", "DRV/\u00e4.drv", "../out.txt", "DRV/")) {
					out.putNextEntry(new java.util.zip.ZipEntry(name));
					out.closeEntry();
				}
			}
			assertEquals(4, org.dbgl.util.Win3Extras.skipped(zip));
			// alpha 58: one folder named in two ways of capitals becomes one folder, on every system
			File two = new File(dir, "two.zip");
			try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(two))) {
				for (String name: List.of("Disk1/OEMSETUP.INF", "DISK1/S3.DRV", "disk1/Sub/A.TXT", "DISK1/SUB/B.TXT")) {
					out.putNextEntry(new java.util.zip.ZipEntry(name));
					out.write("[display]\r\n".getBytes(StandardCharsets.US_ASCII));
					out.closeEntry();
				}
			}
			org.dbgl.util.Win3Extras.Found twice = org.dbgl.util.Win3Extras.inspect(two);
			assertNotNull(twice);
			File placed = new File(dir, "placed");
			org.dbgl.util.Win3Extras.place(twice, placed);
			assertEquals(1, placed.list().length);
			File disk = placed.listFiles()[0];
			assertEquals(3, disk.list().length); // OEMSETUP.INF, S3.DRV and the one folder Sub
			assertTrue(new File(disk, "OEMSETUP.INF").isFile() && new File(disk, "S3.DRV").isFile());
			assertEquals(2, new File(disk, "Sub").list().length);
			assertEquals(0, org.dbgl.util.Win3Extras.skipped(dir));
			assertEquals(0, org.dbgl.util.Win3Extras.skipped(new File(dir, "none.zip")));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
		}
	}

	@Test
	public void testWin3SetupFolderOfCd() throws Exception {
		// alpha 57: a folder like a CD - one folder with the files of all disks next to others - is that one folder, not
		// each folder a disk; folders of single disks stay disks
		File cd = Files.createTempDirectory("dbglcd").toFile();
		try {
			for (String d: List.of("WIN311", "DOS622")) {
				new File(cd, d).mkdirs();
				Files.write(new File(cd, d + "/README.TXT").toPath(), new byte[] {1});
			}
			Files.write(new File(cd, "WIN311/SETUP.EXE").toPath(), new byte[] {'M', 'Z'});
			Files.write(new File(cd, "WIN311/SETUP.INF").toPath(), new byte[] {1});
			assertEquals(org.dbgl.util.Win3Setup.Kind.DISK_FOLDERS, org.dbgl.util.Win3Setup.inspect(cd).kind());
			Files.write(new File(cd, "WIN311/KRNL386.EX_").toPath(), new byte[4 * 1024 * 1024]);
			org.dbgl.util.Win3Setup.Source source = org.dbgl.util.Win3Setup.inspect(cd);
			assertEquals(org.dbgl.util.Win3Setup.Kind.FILES, source.kind());
			assertEquals(List.of(new File(cd, "WIN311")), source.parts());
			assertTrue(org.dbgl.service.FileLocationService.sameFile(cd, new File(cd, "WIN311/..")));
			assertFalse(org.dbgl.service.FileLocationService.sameFile(cd, new File(cd, "none")));
			if (!org.dbgl.util.SystemUtils.IS_OSX)
				assertTrue(org.dbgl.service.FileLocationService.spotlightApps("dosbox").isEmpty());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(cd);
		}
	}

	@Test
	public void testWin3SetupFromCdImage() throws Exception {
		// alpha 57: a CD image as the source - the folder with SETUP.EXE and SETUP.INF is found in it, its files are copied,
		// and the time of SETUP.INF (3:11) tells Windows 3.11 from 3.1 as on disks
		File dir = Files.createTempDirectory("dbglw3cd").toFile();
		try {
			final int S = 2048;
			byte[] img = new byte[24 * S];
			java.util.function.BiConsumer<Integer, Integer> both32 = (at, v) -> {
				for (int i = 0; i < 4; i++) {
					img[at + i] = (byte)(v >> (8 * i));
					img[at + 7 - i] = (byte)(v >> (8 * i));
				}
			};
			// a directory record: where, extent, size, flags, name; recorded 1993-11-08 3:11
			java.util.function.Function<Object[], Integer> record = r -> {
				int at = (Integer)r[0];
				byte[] id = (byte[])r[4];
				int len = 33 + id.length + ((id.length % 2 == 0) ? 1: 0);
				img[at] = (byte)len;
				both32.accept(at + 2, (Integer)r[1]);
				both32.accept(at + 10, (Integer)r[2]);
				img[at + 18] = 93;
				img[at + 19] = 11;
				img[at + 20] = 8;
				img[at + 21] = 3;
				img[at + 22] = 11;
				img[at + 25] = (byte)(int)(Integer)r[3];
				img[at + 28] = 1;
				img[at + 31] = 1;
				img[at + 32] = (byte)id.length;
				System.arraycopy(id, 0, img, at + 33, id.length);
				return len;
			};
			byte[] inf = "[setup]\r\n    help = setup.hlp\r\n[data]\r\n    Version = \"3.10\"\r\n    startup = WIN.COM\r\n    welcome = \"Microsoft Windows 3.1\"\r\n    deflang = deu\r\n".getBytes(StandardCharsets.US_ASCII);
			int pvd = 16 * S;
			img[pvd] = 1;
			System.arraycopy("CD001".getBytes(StandardCharsets.US_ASCII), 0, img, pvd + 1, 5);
			img[pvd + 6] = 1;
			both32.accept(pvd + 80, 24);
			img[pvd + 129] = 8;
			img[pvd + 130] = 8;
			record.apply(new Object[] {pvd + 156, 18, S, 2, new byte[] {0}});
			img[17 * S] = (byte)255;
			System.arraycopy("CD001".getBytes(StandardCharsets.US_ASCII), 0, img, 17 * S + 1, 5);
			img[17 * S + 6] = 1;
			int at = 18 * S; // the root: itself, its parent, the folder WIN311, a file
			at += record.apply(new Object[] {at, 18, S, 2, new byte[] {0}});
			at += record.apply(new Object[] {at, 18, S, 2, new byte[] {1}});
			at += record.apply(new Object[] {at, 22, 4, 0, "README.TXT;1".getBytes(StandardCharsets.US_ASCII)});
			record.apply(new Object[] {at, 19, S, 2, "WIN311".getBytes(StandardCharsets.US_ASCII)});
			at = 19 * S; // WIN311: itself, its parent, three files
			at += record.apply(new Object[] {at, 19, S, 2, new byte[] {0}});
			at += record.apply(new Object[] {at, 18, S, 2, new byte[] {1}});
			at += record.apply(new Object[] {at, 20, 2, 0, "SETUP.EXE;1".getBytes(StandardCharsets.US_ASCII)});
			at += record.apply(new Object[] {at, 21, inf.length, 0, "SETUP.INF;1".getBytes(StandardCharsets.US_ASCII)});
			record.apply(new Object[] {at, 22, 4, 0, "WIN.CNF;1".getBytes(StandardCharsets.US_ASCII)});
			img[20 * S] = 'M';
			img[20 * S + 1] = 'Z';
			System.arraycopy(inf, 0, img, 21 * S, inf.length);
			System.arraycopy(new byte[] {1, 2, 3, 4}, 0, img, 22 * S, 4);
			File iso = new File(dir, "windows.iso");
			Files.write(iso.toPath(), img);

			org.dbgl.util.Win3Setup.Source source = org.dbgl.util.Win3Setup.inspect(iso);
			assertEquals(org.dbgl.util.Win3Setup.Kind.CD, source.kind());
			assertEquals(org.dbgl.util.Win3Setup.Kind.CD, org.dbgl.util.Win3Setup.inspect(dir).kind()); // the folder it lies in
			org.dbgl.util.Win3Setup.Windows w = org.dbgl.util.Win3Setup.peek(source);
			assertNotNull(w);
			assertEquals("3.11", w.shortVersion());
			File out = new File(dir, "out");
			assertEquals(3, org.dbgl.util.Win3Setup.gather(source, out, null));
			assertTrue(new File(out, "SETUP.EXE").isFile() && new File(out, "WIN.CNF").isFile() && !new File(out, "README.TXT").exists());
			org.junit.Assert.assertArrayEquals(inf, Files.readAllBytes(new File(out, "SETUP.INF").toPath()));
			assertNotNull(org.dbgl.util.Win3Setup.windows(out));
			// the images of Toast and of Disk Utility on the Mac are ISO images under another name
			for (String ending: List.of("windows.toast", "WINDOWS.CDR")) {
				File mac = new File(new File(dir, "mac"), ending);
				mac.getParentFile().mkdirs();
				Files.write(mac.toPath(), img);
				assertEquals(org.dbgl.util.Win3Setup.Kind.CD, org.dbgl.util.Win3Setup.inspect(mac).kind());
				assertEquals("3.11", org.dbgl.util.Win3Setup.peek(org.dbgl.util.Win3Setup.inspect(mac)).shortVersion());
				Files.delete(mac.toPath());
			}
			// a CD image without the setup of Windows is none
			File other = new File(dir, "other.iso");
			byte[] none = img.clone();
			none[19 * S + 34 + 34 + 33] = 'X'; // SETUP.EXE -> XETUP.EXE
			Files.write(other.toPath(), none);
			assertEquals(org.dbgl.util.Win3Setup.Kind.NONE, org.dbgl.util.Win3Setup.inspect(other).kind());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(dir);
		}
	}

	@Test
	public void testFindMacFork() throws Exception {
		// alpha 57: the apps of DOSBox Staging and DOSBox-X on macOS (the program in Contents/MacOS), else those of a package manager
		File apps = Files.createTempDirectory("dbglmac").toFile(), own = Files.createTempDirectory("dbglmac").toFile(), bin = Files.createTempDirectory("dbglmac").toFile();
		try {
			List<File> folders = List.of(apps, own);
			List<String> bins = List.of(bin.getPath());
			assertTrue(org.dbgl.service.FileLocationService.findMacForksIn(folders, bins).isEmpty());
			File official = new File(apps, "DOSBox.app/Contents/MacOS/DOSBox"); // the official DOSBox is no fork
			official.getParentFile().mkdirs();
			Files.write(official.toPath(), new byte[] {1});
			official.setExecutable(true);
			assertTrue(org.dbgl.service.FileLocationService.findMacForksIn(folders, bins).isEmpty());
			File x = new File(own, "dosbox-x.app/Contents/MacOS/DosBox-X");
			x.getParentFile().mkdirs();
			Files.write(x.toPath(), new byte[] {1});
			x.setExecutable(true);
			Files.write(new File(x.getParentFile(), "readme.txt").toPath(), new byte[] {1});
			assertEquals(List.of(x), org.dbgl.service.FileLocationService.findMacForksIn(folders, bins));
			File brew = new File(bin, "dosbox-staging"), brewX = new File(bin, "dosbox-x");
			for (File b: List.of(brew, brewX)) {
				Files.write(b.toPath(), new byte[] {1});
				b.setExecutable(true);
			}
			assertEquals(List.of(brew, x), org.dbgl.service.FileLocationService.findMacForksIn(folders, bins)); // the app before the package manager
			File s = new File(apps, "DOSBox Staging.app/Contents/MacOS/dosbox");
			s.getParentFile().mkdirs();
			Files.write(s.toPath(), new byte[] {1});
			s.setExecutable(true);
			assertEquals(List.of(s, x), org.dbgl.service.FileLocationService.findMacForksIn(folders, bins));
			assertTrue(org.dbgl.service.FileLocationService.isDosboxX("DOSBox-X.app") && org.dbgl.service.FileLocationService.isDosboxX("dosbox-x")
					&& !org.dbgl.service.FileLocationService.isDosboxX("DOSBox Staging.app") && !org.dbgl.service.FileLocationService.isDosboxX("dosbox"));
		} finally {
			for (File d: List.of(apps, own, bin))
				org.apache.commons.io.FileUtils.deleteDirectory(d);
		}
	}

	@Test
	public void testFindLinuxFork() throws Exception {
		// alpha 57: a DOSBox Staging or DOSBox-X of the system, by the names of their programs; Staging first; not a file that cannot be run
		File a = Files.createTempDirectory("dbglfork").toFile(), b = Files.createTempDirectory("dbglfork").toFile();
		try {
			List<String> dirs = List.of(a.getPath(), b.getPath());
			assertTrue(org.dbgl.service.FileLocationService.findForksIn(dirs).isEmpty());
			File x = new File(b, "dosbox-x");
			Files.write(x.toPath(), new byte[] {1});
			x.setExecutable(false);
			if (!x.canExecute()) // (as root every file can be run)
				assertTrue(org.dbgl.service.FileLocationService.findForksIn(dirs).isEmpty());
			x.setExecutable(true);
			assertEquals(List.of(x), org.dbgl.service.FileLocationService.findForksIn(dirs));
			File s = new File(b, "dosbox-staging");
			Files.write(s.toPath(), new byte[] {1});
			s.setExecutable(true);
			assertEquals(List.of(s, x), org.dbgl.service.FileLocationService.findForksIn(dirs));
			new File(a, "dosbox").mkdir();
			assertEquals(List.of(s, x), org.dbgl.service.FileLocationService.findForksIn(dirs));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(a);
			org.apache.commons.io.FileUtils.deleteDirectory(b);
		}
	}
	@Test
	public void testFirstWindowSize() {
		// alpha 57: a new installation: maximized, but not on a very wide screen; the size of the window fits the screen
		org.junit.Assert.assertArrayEquals(new int[] {1280, 800, 1}, org.dbgl.gui.dialog.MainWindow.firstWindowSize(1920, 1040));
		org.junit.Assert.assertArrayEquals(new int[] {1092, 582, 1}, org.dbgl.gui.dialog.MainWindow.firstWindowSize(1366, 728));
		org.junit.Assert.assertArrayEquals(new int[] {1280, 800, 0}, org.dbgl.gui.dialog.MainWindow.firstWindowSize(5120, 1400));
		org.junit.Assert.assertArrayEquals(new int[] {1280, 800, 0}, org.dbgl.gui.dialog.MainWindow.firstWindowSize(3440, 1400));
		org.junit.Assert.assertArrayEquals(new int[] {904, 475, 1}, org.dbgl.gui.dialog.MainWindow.firstWindowSize(800, 560));
	}
	/** alpha 57: a FAT12 disk image of 720 KB with these files (path with "/", one folder deep at most) */
	private static byte[] floppy(java.util.Map<String, byte[]> files) {
		int bps = 512, spc = 2, reserved = 1, fats = 2, rootEntries = 112, total = 1440, spf = 3;
		byte[] d = new byte[total * bps];
		d[11] = 0; d[12] = 2; d[13] = (byte)spc; d[14] = (byte)reserved; d[16] = (byte)fats; d[17] = (byte)rootEntries; d[19] = (byte)(total & 0xFF); d[20] = (byte)(total >> 8);
		d[21] = (byte)0xF9; d[22] = (byte)spf; d[510] = 0x55; d[511] = (byte)0xAA;
		int fat = reserved * bps, root = fat + fats * spf * bps, data = root + rootEntries * 32, cluster = spc * bps;
		int[] next = {2}, rootAt = {root};
		java.util.Map<String, int[]> dirs = new java.util.HashMap<>(); // folder -> {offset of its next entry}
		java.util.function.BiConsumer<Integer, Integer> link = (c, v) -> {
			int at = fat + c * 3 / 2, old = (d[at] & 0xFF) | ((d[at + 1] & 0xFF) << 8);
			int val = (c & 1) == 1 ? (old & 0x000F) | (v << 4): (old & 0xF000) | v;
			d[at] = (byte)val; d[at + 1] = (byte)(val >> 8);
		};
		java.util.function.Function<Integer, Integer> alloc = n -> {
			int first = next[0];
			for (int k = 0; k < n; k++)
				link.accept(next[0] + k, k == n - 1 ? 0xFFF: next[0] + k + 1);
			next[0] += n;
			return first;
		};
		class Dir {
			void entry(int at, String name, int attr, int start, int size) {
				String base = name.contains(".") ? name.substring(0, name.indexOf('.')): name, ext = name.contains(".") ? name.substring(name.indexOf('.') + 1): "";
				byte[] n = String.format("%-8s%-3s", base, ext).getBytes(java.nio.charset.StandardCharsets.US_ASCII);
				System.arraycopy(n, 0, d, at, 11);
				d[at + 11] = (byte)attr; d[at + 26] = (byte)start; d[at + 27] = (byte)(start >> 8);
				d[at + 28] = (byte)size; d[at + 29] = (byte)(size >> 8); d[at + 30] = (byte)(size >> 16);
			}
		}
		Dir dir = new Dir();
		for (java.util.Map.Entry<String, byte[]> f: files.entrySet()) {
			String path = f.getKey();
			int[] where = rootAt;
			if (path.contains("/")) {
				String folder = path.substring(0, path.indexOf('/'));
				if (!dirs.containsKey(folder)) {
					int c = alloc.apply(1);
					dir.entry(rootAt[0], folder, 0x10, c, 0);
					rootAt[0] += 32;
					dirs.put(folder, new int[] {data + (c - 2) * cluster});
				}
				where = dirs.get(folder);
				path = path.substring(path.indexOf('/') + 1);
			}
			int n = Math.max(1, (f.getValue().length + cluster - 1) / cluster), c = alloc.apply(n);
			System.arraycopy(f.getValue(), 0, d, data + (c - 2) * cluster, f.getValue().length);
			dir.entry(where[0], path, 0x20, c, f.getValue().length);
			where[0] += 32;
		}
		return d;
	}

	private static byte[] sshString(byte[]... parts) {
		int size = 0;
		for (byte[] p: parts)
			size += 4 + p.length;
		java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(size);
		for (byte[] p: parts)
			b.putInt(p.length).put(p);
		return b.array();
	}

	/** alpha 59: the signature of the sums of a release, as ssh-keygen makes it, and what the update takes */
	@Test
	public void testReleaseSignature() throws Exception {
		java.security.KeyPair pair = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair(), stranger = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
		byte[] type = "ssh-ed25519".getBytes(StandardCharsets.US_ASCII), none = new byte[0], sha512 = "sha512".getBytes(StandardCharsets.US_ASCII);
		java.util.function.Function<java.security.KeyPair, byte[]> blob = k -> {
			byte[] x509 = k.getPublic().getEncoded();
			return sshString(type, java.util.Arrays.copyOfRange(x509, x509.length - 32, x509.length));
		};
		interface Signer {
			String sign(java.security.KeyPair k, String text, String namespace) throws Exception;
		}
		Signer signer = (k, text, namespace) -> {
			byte[] space = namespace.getBytes(StandardCharsets.UTF_8), magic = "SSHSIG".getBytes(StandardCharsets.US_ASCII);
			java.security.Signature s = java.security.Signature.getInstance("Ed25519");
			s.initSign(k.getPrivate());
			s.update(magic);
			s.update(sshString(space, none, sha512, java.security.MessageDigest.getInstance("SHA-512").digest(text.getBytes(StandardCharsets.UTF_8))));
			java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
			all.write(magic);
			all.write(new byte[] {0, 0, 0, 1});
			all.write(sshString(blob.apply(k), space, none, sha512, sshString(type, s.sign())));
			return "-----BEGIN SSH SIGNATURE-----\n" + java.util.Base64.getMimeEncoder(70, new byte[] {10}).encodeToString(all.toByteArray()) + "\n-----END SSH SIGNATURE-----\n";
		};
		String zip = "dbgl-0.101alpha60-update.zip", sums = "0123  " + zip + "\n", use = org.dbgl.util.ReleaseSignature.NAMESPACE;
		List<String> keys = List.of("ssh-ed25519 " + java.util.Base64.getEncoder().encodeToString(blob.apply(pair)) + " a name");
		String good = signer.sign(pair, sums, use);
		byte[] text = sums.getBytes(StandardCharsets.UTF_8);
		assertTrue(org.dbgl.util.ReleaseSignature.verify(text, good, use, keys));
		assertTrue(org.dbgl.util.ReleaseSignature.verify(text, good.replace("\n", "\r\n"), use, keys));
		// another text, another key, another use, no key, nothing, cut off, one bit
		assertFalse(org.dbgl.util.ReleaseSignature.verify((sums + "4567  other.zip\n").getBytes(StandardCharsets.UTF_8), good, use, keys));
		assertFalse(org.dbgl.util.ReleaseSignature.verify(text, signer.sign(stranger, sums, use), use, keys));
		assertFalse(org.dbgl.util.ReleaseSignature.verify(text, signer.sign(pair, sums, "git"), use, keys));
		assertFalse(org.dbgl.util.ReleaseSignature.verify(text, good, use, List.of()));
		assertFalse(org.dbgl.util.ReleaseSignature.verify(text, "", use, keys));
		String[] lines = good.split("\n");
		assertFalse(org.dbgl.util.ReleaseSignature.verify(text, lines[0] + "\n" + lines[1] + "\n" + lines[lines.length - 1], use, keys));
		byte[] raw = java.util.Base64.getMimeDecoder().decode(good.replaceAll("-----[^-]+-----", ""));
		raw[raw.length - 1] ^= 1;
		assertFalse(org.dbgl.util.ReleaseSignature.verify(text, lines[0] + "\n" + java.util.Base64.getEncoder().encodeToString(raw) + "\n" + lines[lines.length - 1], use, keys));
		// what the update does with it: also the file of another version is refused, signed or not
		java.lang.reflect.Method check = org.dbgl.util.EditionUpdater.class.getDeclaredMethod("checkSigned", String.class, String.class, String.class, String.class, List.class);
		check.setAccessible(true);
		check.invoke(null, sums, good, zip, "0.101 alpha 60", keys);
		for (String[] wrong: new String[][] {{"", zip, "0.101 alpha 60"}, {good, zip, "0.101 alpha 61"}, {good, "other.zip", "0.101 alpha 60"}})
			try {
				check.invoke(null, sums, wrong[0], wrong[1], wrong[2], keys);
				fail("taken: " + wrong[1] + ", " + wrong[2]);
			} catch (java.lang.reflect.InvocationTargetException e) {
				assertTrue(e.getCause() instanceof org.dbgl.util.EditionUpdater.NotSigned);
				assertEquals(org.dbgl.service.TextService.getInstance().get("dialog.main.editionupdate.problem.signature"), org.dbgl.util.EditionUpdateChecker.describe(e.getCause()));
			}
		// the keys in the program: each one a key (none yet, or as in a .pub file)
		assertNotNull("without the file nothing would be checked", org.dbgl.util.ReleaseSignature.class.getResource("/release-keys.txt"));
		for (String key: org.dbgl.util.ReleaseSignature.keys())
			assertTrue(key, key.matches("ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAI[A-Za-z0-9+/]{43}( .*)?"));
	}

	/** alpha 58: what a boot floppy is, read from its files */
	@Test
	public void testBootFloppyInspected() throws Exception {
		File dir = Files.createTempDirectory("dbgl-bootfloppy").toFile();
		try {
			java.nio.charset.Charset latin = StandardCharsets.ISO_8859_1;
			java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<>();
			files.put("IO.SYS", "....Starting Windows 98.......".getBytes(latin));
			files.put("COMMAND.COM", "....Befehl oder Dateiname nicht gefunden....".getBytes(latin));
			File w98 = new File(dir, "a long name with blanks.img");
			Files.write(w98.toPath(), org.dbgl.util.FloppyWriter.fat12(files, "BOOT"));
			assertEquals(new org.dbgl.util.Win9xSetup.Floppy(true, true, "Windows 98", "de"), org.dbgl.util.Win9xSetup.floppy(w98));
			// a floppy of Windows 95 whose language is not told; one of a DOS that names no Windows
			files.put("IO.SYS", "Starting Windows 95...".getBytes(latin));
			files.put("COMMAND.COM", "nothing known".getBytes(latin));
			File w95 = new File(dir, "w95.img");
			Files.write(w95.toPath(), org.dbgl.util.FloppyWriter.fat12(files, "BOOT"));
			assertEquals(new org.dbgl.util.Win9xSetup.Floppy(true, true, "Windows 95", ""), org.dbgl.util.Win9xSetup.floppy(w95));
			files.put("IO.SYS", "Starting MS-DOS...".getBytes(latin));
			files.put("COMMAND.COM", "Bad command or file name".getBytes(latin));
			File dos = new File(dir, "dos.img");
			Files.write(dos.toPath(), org.dbgl.util.FloppyWriter.fat12(files, "BOOT"));
			assertEquals(new org.dbgl.util.Win9xSetup.Floppy(true, true, "MS-DOS", "en"), org.dbgl.util.Win9xSetup.floppy(dos));
			// a floppy with files, but none of a system: read, and told so
			File data = new File(dir, "data.img");
			Files.write(data.toPath(), org.dbgl.util.FloppyWriter.fat12(java.util.Map.of("README.TXT", new byte[] {1}), "DATA"));
			assertTrue(org.dbgl.util.Win9xSetup.isBootFloppy(data));
			assertEquals(new org.dbgl.util.Win9xSetup.Floppy(true, false, "", ""), org.dbgl.util.Win9xSetup.floppy(data));
			// no floppy at all, and one that is no FAT: not read (the second may start all the same)
			File none = new File(dir, "none.img");
			Files.write(none.toPath(), new byte[100]);
			assertFalse(org.dbgl.util.Win9xSetup.floppy(none).readable());
			byte[] raw = new byte[1474560];
			raw[510] = 0x55;
			raw[511] = (byte)0xAA;
			File other = new File(dir, "other.img");
			Files.write(other.toPath(), raw);
			assertTrue(org.dbgl.util.Win9xSetup.isBootFloppy(other));
			assertFalse(org.dbgl.util.Win9xSetup.floppy(other).readable());
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 58: what a profile that stays uses as well (a copy of a profile) - not to be deleted with another profile */
	@Test
	public void testFilesSharedByProfiles() throws Exception {
		File dir = Files.createTempDirectory("dbgl-shared").toFile();
		try {
			org.dbgl.model.aggregate.DosboxVersion x = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", false, true, false, null, "x", "",
				"", "x/dosbox-x.conf");
			File game = new File(dir, "game.vhd"), alone = new File(dir, "alone.vhd");
			Files.write(game.toPath(), new byte[1024]);
			Files.write(alone.toPath(), new byte[1024]);
			org.dbgl.model.aggregate.Profile original = org.dbgl.model.factory.ProfileFactory.create(x, null), copy = org.dbgl.model.factory.ProfileFactory.create(x, null),
					third = org.dbgl.model.factory.ProfileFactory.create(x, null);
			original.setTitle("Original");
			copy.setTitle("Copy");
			third.setTitle("Third");
			original.getConfiguration().getAutoexec().load(org.dbgl.util.Win9xSetup.profileLines(game.getPath(), (String)null), null, null);
			copy.getConfiguration().getAutoexec().load(org.dbgl.util.Win9xSetup.profileLines(game.getPath(), (String)null), null, null);
			third.getConfiguration().getAutoexec().load(org.dbgl.util.Win9xSetup.profileLines(alone.getPath(), (String)null), null, null);
			assertEquals(game.getCanonicalFile(), org.dbgl.util.Win9xSetup.canonical(org.dbgl.util.Win9xSetup.driveC(original)));
			// deleting the original: the copy stays and uses the same file; the file of the third is its own
			java.util.Map<File, String> staying = org.dbgl.util.Win9xSetup.usedBy(List.of(copy, third), new File(dir, "WIN3OVL"));
			assertEquals("Copy", staying.get(org.dbgl.util.Win9xSetup.canonical(game)));
			assertEquals("Third", staying.get(org.dbgl.util.Win9xSetup.canonical(alone)));
			assertEquals(2, staying.size());
			// deleting both the original and its copy: nobody else uses it
			assertNull(org.dbgl.util.Win9xSetup.usedBy(List.of(third), new File(dir, "WIN3OVL")).get(org.dbgl.util.Win9xSetup.canonical(game)));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 58: the stick - what goes along with a game on a Windows 95/98, and what counts as the folder of a game */
	@Test
	public void testStickWin9xAndGameFolders() throws Exception {
		File dir = Files.createTempDirectory("dbgl-stick9x").toFile().getCanonicalFile();
		try {
			File windows = new File(dir, "WIN98"), game = new File(windows, "game.vhd");
			assertTrue(windows.mkdirs());
			for (String name: new String[] {"game.vhd", org.dbgl.util.Win9xSetup.BASE, org.dbgl.util.Win9xSetup.CHECKSUM, "other.vhd"})
				Files.write(new File(windows, name).toPath(), new byte[] {1});
			Files.write(org.dbgl.util.Win9xExchange.of(game).toPath(), new byte[] {1});
			// the Windows it is built on, its checksum and the exchange drive; not what is not there, not another game
			assertEquals(java.util.Set.of(new File(windows, org.dbgl.util.Win9xSetup.BASE), new File(windows, org.dbgl.util.Win9xSetup.CHECKSUM), org.dbgl.util.Win9xExchange.of(game)),
				new java.util.HashSet<>(org.dbgl.util.PortableExport.win9xCompanions(game)));
			// a folder with an image next to DBGL is the folder of a game; one that DBGL itself is in is not - only the image
			File above = new File(dir, "above"), program = new File(above, "DBGL"), data = new File(above, "data"), games = new File(dir, "games");
			assertTrue(program.mkdirs() && data.mkdirs() && games.mkdirs());
			File cd = new File(above, "cd.iso"), cue = new File(above, "cd.cue");
			assertEquals(List.of(games), org.dbgl.util.PortableExport.gameFolder(games, java.util.Set.of(new File(games, "g.iso")), program, data));
			assertEquals(java.util.Set.of(cd, cue), new java.util.HashSet<>(org.dbgl.util.PortableExport.gameFolder(above, java.util.Set.of(cd, cue), program, data)));
			assertEquals(List.of(cd), org.dbgl.util.PortableExport.gameFolder(dir, java.util.Set.of(cd), program, new File(dir, "elsewhere")));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	@Test
	public void testFloppyImage() throws Exception {
		// alpha 57: the files of a disk image (FAT12): in the root and in a folder, over several clusters, byte for byte
		byte[] big = new byte[5000];
		for (int i = 0; i < big.length; i++)
			big[i] = (byte)(i * 7);
		java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<>();
		files.put("DISK1", "disk1 \r\n".getBytes());
		files.put("SETUP.EXE", big);
		files.put("SUB/README.TXT", "in a folder".getBytes());
		byte[] img = floppy(files);
		assertTrue(org.dbgl.util.FloppyImage.plausible(img, img.length));
		org.dbgl.util.FloppyImage f = org.dbgl.util.FloppyImage.of(img);
		java.util.Map<String, byte[]> read = new java.util.LinkedHashMap<>();
		for (org.dbgl.util.FloppyImage.Entry e: f.files())
			read.put(e.path(), f.read(e));
		assertEquals(files.keySet(), read.keySet());
		for (String k: files.keySet())
			org.junit.Assert.assertArrayEquals(k, files.get(k), read.get(k));
		// not an image: text, a file too small or too large, numbers that make no sense
		assertFalse(org.dbgl.util.FloppyImage.plausible("just some text".getBytes(), 14));
		assertFalse(org.dbgl.util.FloppyImage.plausible(new byte[512], 512 * 1440));
		assertFalse(org.dbgl.util.FloppyImage.plausible(img, 64L * 1024 * 1024));
		byte[] broken = img.clone();
		broken[13] = 3; // sectors per cluster not a power of two
		assertFalse(org.dbgl.util.FloppyImage.plausible(broken, broken.length));
		// a chain of clusters that runs in a circle ends, and a size beyond the disk gives only what is there
		byte[] loop = img.clone();
		int fat = 512;
		loop[fat + 4] = 0x03; loop[fat + 5] = (byte)(loop[fat + 5] & 0xF0); // cluster 3 -> 3
		org.dbgl.util.FloppyImage l = org.dbgl.util.FloppyImage.of(loop);
		for (org.dbgl.util.FloppyImage.Entry e: l.files())
			assertTrue(l.read(e).length <= e.size());
	}

	/** alpha 57: drivers, runtime programs and their archives are told by their files, recommended archives by their SHA-256 */
	@Test
	public void testWin3Extras() throws Exception {
		File tmp = Files.createTempDirectory("dbgl-w3x").toFile();
		try {
			java.util.function.BiConsumer<File, String[]> files = (dir, names) -> {
				dir.mkdirs();
				for (String n: names)
					try {
						File f = new File(dir, n);
						f.getParentFile().mkdirs();
						Files.write(f.toPath(), n.getBytes());
					} catch (java.io.IOException e) {
						throw new RuntimeException(e);
					}
			};
			File all = new File(tmp, "all");
			files.accept(new File(all, "VFW11E"), new String[] {"SETUP.EXE", "MSVIDEO.DL_", "SETUP.INF"});
			files.accept(new File(all, "wing"), new String[] {"wsetup.exe", "wing.dl_"});
			files.accept(new File(all, "QTEASY16"), new String[] {"QTINSTAL.EXE", "README16.TXT"});
			files.accept(new File(all, "joy/IBMJOY"), new String[] {"IBMJOY.DRV", "OEMSETUP.INF"}); // one folder deeper
			files.accept(new File(all, "other"), new String[] {"SETUP.EXE", "README.TXT"}); // some setup: not known
			// archives: Win32s as a ZIP file (with a name that tries to leave the folder), a sound driver in a folder of a ZIP
			try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(new File(all, "Win32s.zip").toPath()))) {
				for (String n: new String[] {"SETUP.EXE", "W32S.386", "../../EVIL.TXT", "sub/../UP.TXT"}) {
					z.putNextEntry(new java.util.zip.ZipEntry(n));
					z.write(n.getBytes());
					z.closeEntry();
				}
			}
			try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(new File(all, "sound.zip").toPath()))) {
				for (String n: new String[] {"SB16/INSTALL.EXE", "SB16/INSTALL.PVL", "README.TXT"}) {
					z.putNextEntry(new java.util.zip.ZipEntry(n));
					z.write(n.getBytes());
					z.closeEntry();
				}
			}
			Files.write(new File(all, "notes.exe").toPath(), "no archive".getBytes());
			java.util.Map<org.dbgl.util.Win3Extras.Kind, org.dbgl.util.Win3Extras.Found> found = new java.util.EnumMap<>(org.dbgl.util.Win3Extras.Kind.class);
			for (org.dbgl.util.Win3Extras.Found f: org.dbgl.util.Win3Extras.scan(all))
				found.put(f.kind(), f);
			assertEquals(java.util.EnumSet.of(org.dbgl.util.Win3Extras.Kind.VFW, org.dbgl.util.Win3Extras.Kind.WING, org.dbgl.util.Win3Extras.Kind.QUICKTIME,
				org.dbgl.util.Win3Extras.Kind.JOYSTICK, org.dbgl.util.Win3Extras.Kind.WIN32S, org.dbgl.util.Win3Extras.Kind.SOUND), found.keySet());
			assertTrue(found.get(org.dbgl.util.Win3Extras.Kind.WIN32S).archive() && !found.get(org.dbgl.util.Win3Extras.Kind.WIN32S).recognized());
			assertFalse(found.get(org.dbgl.util.Win3Extras.Kind.VFW).archive());
			assertNull(org.dbgl.util.Win3Extras.known(new File(all, "Win32s.zip"))); // not the recommended archive: its SHA-256 differs
			assertEquals(9, org.dbgl.util.Win3Extras.KNOWN.size());
			assertEquals(9, org.dbgl.util.Win3Extras.KNOWN.stream().map(org.dbgl.util.Win3Extras.Known::sha256).distinct().count());
			// display drivers: all of a folder are found (a Windows can have those of several graphics cards), each with a folder
			File cards = new File(tmp, "cards");
			files.accept(new File(cards, "s3"), new String[] {"OEMSETUP.INF", "S3TRIO.DRV"});
			files.accept(new File(cards, "tseng"), new String[] {"OEMSETUP.INF", "VGA448.DRV"});
			List<org.dbgl.util.Win3Extras.Found> two = org.dbgl.util.Win3Extras.scan(cards);
			assertEquals(2, two.size());
			assertTrue(two.stream().allMatch(f -> f.kind() == org.dbgl.util.Win3Extras.Kind.DISPLAY));
			assertEquals("DRIVERS/VIDEO", org.dbgl.util.Win3Extras.displayFolder(two.get(0), 0));
			assertEquals("DRIVERS/VIDEO2", org.dbgl.util.Win3Extras.displayFolder(two.get(1), 1));
			assertNull(org.dbgl.util.Win3Extras.machine(two.get(0))); // their setup files name no card
			Files.write(new File(cards, "s3/OEMSETUP.INF").toPath(), "[display]\r\ns3a = 1:s3trio.drv, \"S3 Trio64V 1.70.04 1024x768 64K C SF\"\r\n".getBytes());
			Files.write(new File(cards, "tseng/OEMSETUP.INF").toPath(), "[display]\r\nsvga448 = t:vga448.drv, \"ET4000 640x480 256 col.\", vgas3x\r\n".getBytes());
			two = org.dbgl.util.Win3Extras.scan(cards);
			assertEquals("svga_s3", org.dbgl.util.Win3Extras.machine(two.get(0)));
			assertNull(org.dbgl.util.Win3Extras.machine(two.get(1)));
			assertTrue(org.dbgl.util.Win3Extras.KNOWN.stream().allMatch(k -> k.sha256().matches("[0-9a-f]{64}")));
			// placed on the new drive C: the folder with the setup program, nothing outside
			File drive = new File(tmp, "drive");
			File win32s = org.dbgl.util.Win3Extras.place(found.get(org.dbgl.util.Win3Extras.Kind.WIN32S), new File(drive, "TOOLS/WIN32S"));
			assertEquals(new File(drive, "TOOLS/WIN32S"), win32s);
			assertTrue(new File(win32s, "W32S.386").isFile() && !new File(tmp, "EVIL.TXT").exists() && !new File(drive, "EVIL.TXT").exists() && !new File(drive, "TOOLS/EVIL.TXT").exists());
			File sound = org.dbgl.util.Win3Extras.place(found.get(org.dbgl.util.Win3Extras.Kind.SOUND), new File(drive, "DRIVERS/SOUND"));
			assertEquals(new File(drive, "DRIVERS/SOUND/SB16"), sound);
			assertEquals("C:\\DRIVERS\\SOUND\\SB16\\INSTALL.EXE", org.dbgl.util.Win3Extras.dosPath(drive, new File(sound, "INSTALL.EXE")));
			File joy = org.dbgl.util.Win3Extras.place(found.get(org.dbgl.util.Win3Extras.Kind.JOYSTICK), new File(drive, "DRIVERS/IBMJOY"));
			assertTrue(new File(joy, "IBMJOY.DRV").isFile());
			assertNull(org.dbgl.util.Win3Extras.dosPath(drive, new File(drive, "a long name/SETUP.EXE")));
			assertNull(org.dbgl.util.Win3Extras.inspect(new File(all, "other")));
			assertNull(org.dbgl.util.Win3Extras.inspect(new File(all, "notes.exe")));
			// a display driver: a setup file with a driver file next to it
			assertEquals(org.dbgl.util.Win3Extras.Kind.DISPLAY, org.dbgl.util.Win3Extras.kindOf(java.util.Set.of("oemsetup.inf", "S3TRIO.DRV")));
			assertNull(org.dbgl.util.Win3Extras.kindOf(java.util.Set.of("OEMSETUP.INF")));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(tmp);
		}
		// the version a file of Windows names for itself: text of one byte a character (16 bit) or of two (32 bit)
		byte[] narrow = "MZ....VS_VERSION_INFO\0\0FileDescription\0Video\0\0\0FileVersion\0\0\0\0001.10.00.0026\0\0ProductVersion\0001.1\0".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
		assertEquals("1.10.00.0026", org.dbgl.util.Win3Extras.fileVersion(narrow));
		assertEquals("1, 30, 172, 0".replace(", ", "."), org.dbgl.util.Win3Extras.fileVersion("xxFileVersion\0001, 30, 172, 0\0".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)));
		assertEquals("4.0.1381", org.dbgl.util.Win3Extras.fileVersion("..FileVersion\0\0004.0.1381\0".getBytes(java.nio.charset.StandardCharsets.UTF_16LE)));
		assertEquals("", org.dbgl.util.Win3Extras.fileVersion("no version here, FileVersion\0\0\0\0\0\0\0\0\0\0\0\0".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)));
		// what a Windows has: the programs by a file in SYSTEM, the two drivers by their lines in SYSTEM.INI
		File win = Files.createTempDirectory("dbgl-w3i").toFile();
		try {
			new File(win, "SYSTEM").mkdirs();
			Files.write(new File(win, "system.ini").toPath(), "[drivers]\r\ntimer=timer.drv\r\n[mci]\r\nCDAudio=mcicda.drv\r\n".getBytes());
			Files.write(new File(win, "SYSTEM/msvideo.dll").toPath(), new byte[] {1});
			Files.write(new File(win, "SYSTEM/MCIQTW.DRV").toPath(), new byte[] {1});
			assertTrue(org.dbgl.util.Win3Extras.installed(org.dbgl.util.Win3Extras.Kind.VFW, win) && org.dbgl.util.Win3Extras.installed(org.dbgl.util.Win3Extras.Kind.QUICKTIME, win));
			assertFalse(org.dbgl.util.Win3Extras.installed(org.dbgl.util.Win3Extras.Kind.WING, win) || org.dbgl.util.Win3Extras.installed(org.dbgl.util.Win3Extras.Kind.WIN32S, win)
					|| org.dbgl.util.Win3Extras.installed(org.dbgl.util.Win3Extras.Kind.JOYSTICK, win));
			assertFalse(org.dbgl.util.Win3Extras.cdAudioInstalled(win)); // the line without the file plays nothing
			assertFalse(org.dbgl.util.Win3Extras.windows30(win)); // not a Windows at all
			Files.write(new File(win, "SYSTEM/USER.EXE").toPath(), new byte[] {1});
			assertTrue(org.dbgl.util.Win3Extras.windows30(win));
			Files.write(new File(win, "SYSTEM/ver.dll").toPath(), new byte[] {1});
			assertFalse(org.dbgl.util.Win3Extras.windows30(win));
			Files.write(new File(win, "SYSTEM/MCICDA.DRV").toPath(), new byte[] {1});
			assertTrue(org.dbgl.util.Win3Extras.cdAudioInstalled(win));
			assertEquals("svga_et4000", org.dbgl.util.Win3Extras.machineOf("ET4000 1024x768    256 col. (Small fonts)"));
			assertEquals("svga_paradise", org.dbgl.util.Win3Extras.machineOf("Paradise VGA 640x480 256-color"));
			assertEquals("svga_s3", org.dbgl.util.Win3Extras.machineOf("S3 Trio64V 1.70.04 1024x768 64K C SF"));
			assertNull(org.dbgl.util.Win3Extras.machineOf("VGA"));
			Files.write(new File(win, "system.ini").toPath(), org.dbgl.util.Win3Extras.joystickSystem("[drivers]\r\ntimer=timer.drv\r\n").getBytes());
			assertTrue(org.dbgl.util.Win3Extras.installed(org.dbgl.util.Win3Extras.Kind.JOYSTICK, win) && !org.dbgl.util.Win3Extras.cdAudioInstalled(win));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(win);
		}
		// the joystick driver and the driver for audio CDs, entered as the Control Panel and Windows Setup do
		String system = "[boot]\r\nshell=progman.exe\r\n\r\n[drivers]\r\ntimer=timer.drv\r\n\r\n[mci]\r\nWaveAudio=mciwave.drv\r\n";
		String joy = org.dbgl.util.Win3Extras.joystickSystem(system);
		assertTrue(joy.contains("timer=timer.drv\r\njoystick=ibmjoy.drv\r\n") && joy.contains("[ibmjoy.drv]\r\nAxes=2"));
		assertEquals(joy, org.dbgl.util.Win3Extras.joystickSystem(joy));
		String control = org.dbgl.util.Win3Extras.joystickControl("[drivers.desc]\r\nmidimap.drv=MIDI Mapper\r\n");
		assertTrue(control.contains("ibmjoy.drv=Driver for Joystick") && control.contains("[Userinstallable.drivers]\r\njoystick=ibmjoy.drv") && control.contains("[related.desc]\r\njoystick="));
		assertFalse(org.dbgl.util.Win3Extras.hasCdAudio(system));
		assertTrue(org.dbgl.util.Win3Extras.hasCdAudio(org.dbgl.util.Win3Extras.cdAudio(system)));
		assertTrue(org.dbgl.util.Win3Extras.cdAudio(system).contains("WaveAudio=mciwave.drv\r\nCDAudio=mcicda.drv"));
		assertFalse(org.dbgl.util.Win3Extras.hasCdAudio("[drivers]\r\ncdaudio=x\r\n")); // only in [mci]
	}

	/** alpha 57: a new Windows 3.x opens its Program Manager maximized, and its sounds at start and exit can be turned off */
	@Test
	public void testWin3SetupIniChanges() {
		String progman = "[Settings]\r\nWindow=68 48 580 384 1\r\ndisplay.drv=vga.drv\r\n\r\n[Groups]\r\nGroup1=C:\\WINDOWS\\MAIN.GRP\r\n";
		assertEquals(progman.replace("384 1", "384 3"), org.dbgl.util.Win3Setup.maximizeProgman(progman));
		assertEquals(progman.replace("384 1", "384 3"), org.dbgl.util.Win3Setup.maximizeProgman(progman.replace("384 1", "384 3")));
		assertTrue(org.dbgl.util.Win3Setup.maximizeProgman("[Groups]\r\nGroup1=X\r\n").contains("[Settings]\r\nWindow=0 0 640 480 3"));
		String win = "[windows]\r\nBeep=yes\r\n\r\n[Sounds]\r\nSystemDefault=ding.wav, Default Beep\r\nSystemStart=chimes.wav, Windows Start\r\nSystemExit=chimes.wav, Windows-Ende\r\n\r\n[ports]\r\n";
		String silent = org.dbgl.util.Win3Setup.silence(win);
		assertTrue(silent.contains("SystemStart=,Windows Start\r\n") && silent.contains("SystemExit=,Windows-Ende\r\n")); // the description stays
		assertTrue(silent.contains("SystemDefault=ding.wav, Default Beep\r\n") && silent.endsWith("[ports]\r\n"));
		assertEquals(silent, org.dbgl.util.Win3Setup.silence(silent));
	}

	/** alpha 57: a driver file packed without a changed name (the ET4000 driver disk) is unpacked, not copied as it is */
	@Test
	public void testWin3InfPackedWithFullName() throws Exception {
		File tmp = Files.createTempDirectory("dbgl-w3p").toFile();
		try {
			File disk = new File(tmp, "disk"), system = new File(tmp, "SYSTEM");
			disk.mkdirs();
			system.mkdirs();
			Files.write(new File(disk, "VGA448.DRV").toPath(), new byte[] {'S', 'Z', 'D', 'D', (byte)0x88, (byte)0xF0, 0x27, 0x33, 'A', 0, 2, 0, 0, 0, (byte)0xFF, 'M', 'Z'});
			Files.write(new File(disk, "PLAIN.386").toPath(), new byte[] {'M', 'Z'});
			org.dbgl.util.Win3Inf.Driver d = new org.dbgl.util.Win3Inf.Driver("x", "Card", List.of(), List.of("vga448.drv", "plain.386"), new File(disk, "OEMSETUP.INF"));
			org.dbgl.util.Win3Inf.Files_ f = org.dbgl.util.Win3Inf.files(d, List.of(system));
			assertTrue(f.complete());
			assertEquals(List.of(new File(disk, "PLAIN.386")), f.toCopy());
			assertEquals(new File(disk, "VGA448.DRV"), f.toExpand().get("VGA448.DRV"));
			org.junit.Assert.assertArrayEquals(new byte[] {'M', 'Z'}, org.dbgl.util.Win3Inf.expand(f.toExpand().get("VGA448.DRV")));
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(tmp);
		}
	}

	/** alpha 57: files packed the "KWAJ" way (the disks of Windows 3.11): not packed, inverted, LZSS, and LZSS with Huffman codes */
	@Test
	public void testWin3Kwaj() throws Exception {
		java.util.function.BiFunction<Integer, byte[], byte[]> file = (method, data) -> {
			byte[] head = {'K', 'W', 'A', 'J', (byte)0x88, (byte)0xF0, 0x27, (byte)0xD1, (byte)(int)method, 0, 18, 0, 1, 0, 7, 0, 0, 0};
			byte[] all = java.util.Arrays.copyOf(head, head.length + data.length);
			System.arraycopy(data, 0, all, head.length, data.length);
			return all;
		};
		byte[] plain = "MZABABA".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
		org.junit.Assert.assertArrayEquals(plain, org.dbgl.util.Win3Kwaj.expand(file.apply(0, plain), "x"));
		byte[] inverted = plain.clone();
		for (int i = 0; i < inverted.length; i++)
			inverted[i] = (byte)~inverted[i];
		org.junit.Assert.assertArrayEquals(plain, org.dbgl.util.Win3Kwaj.expand(file.apply(1, inverted), "x"));
		// LZSS as in SZDD: four bytes as they are, then three from the window (it starts 16 before its end)
		org.junit.Assert.assertArrayEquals(plain, org.dbgl.util.Win3Kwaj.expand(file.apply(2, new byte[] {0x0F, 'M', 'Z', 'A', 'B', (byte)0xF2, (byte)0xF0}), "x"));
		// with Huffman codes, all five tables of the plain kind: a run of 4 literals, then a match of 3 two bytes back
		String bits = "0000" + "0000" + "0000" + "0000" + "0000" + "0000" // how the tables are written
				+ "0000" + "00011" + "01001101" + "01011010" + "01000001" + "01000010" // no match; 4 literals: M Z A B
				+ "0001" + "000000" + "000010"; // after literals: a match of 1 + 2, offset 0 * 64 + 2
		byte[] packed = new byte[(bits.length() + 7) / 8];
		for (int i = 0; i < bits.length(); i++)
			if (bits.charAt(i) == '1')
				packed[i / 8] |= (byte)(0x80 >> (i % 8));
		org.junit.Assert.assertArrayEquals(plain, org.dbgl.util.Win3Kwaj.expand(file.apply(3, packed), "x"));
		// cut short: not the size the header names
		try {
			org.dbgl.util.Win3Kwaj.expand(file.apply(3, java.util.Arrays.copyOf(packed, 5)), "x");
			fail();
		} catch (java.io.IOException e) {
			assertTrue(e.getMessage().contains("damaged"));
		}
		// as a file: known as packed, unpacked by the same call as the SZDD kind; a driver that does not start with MZ is refused
		File tmp = Files.createTempDirectory("dbgl-kwaj").toFile();
		try {
			File f = new File(tmp, "MCICDA.DR_");
			Files.write(f.toPath(), file.apply(3, packed));
			assertTrue(org.dbgl.util.Win3Inf.isPacked(f));
			org.junit.Assert.assertArrayEquals(plain, org.dbgl.util.Win3Inf.expand(f));
			byte[] other = "XZABABA".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
			Files.write(f.toPath(), file.apply(0, other));
			try {
				org.dbgl.util.Win3Inf.expand(f);
				fail();
			} catch (java.io.IOException e) {
				assertTrue(e.getMessage().contains("wrongly"));
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(tmp);
		}
		// the header of a real file of the disks of Windows 3.11: method 3, the size and the name read
		byte[] real = {'K', 'W', 'A', 'J', (byte)0x88, (byte)0xF0, 0x27, (byte)0xD1, 3, 0, 0x1D, 0, 0x19, 0, 0, 0x38, 0, 0, 'M', 'C', 'I', 'C', 'D', 'A', 0, 'D', 'R', 'V', 0, 0x22, 0x12, 0x20};
		assertTrue(org.dbgl.util.Win3Kwaj.is(real));
		try {
			org.dbgl.util.Win3Kwaj.expand(real, "MCICDA.DR_");
			fail();
		} catch (java.io.IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("damaged")); // (only its start is here)
		}
	}

	/** alpha 57: MCI drivers of a setup file go into [mci]; files not next to the setup file are taken from the Windows disks */
	@Test
	public void testWin3InfMciAndMoreSources() throws Exception {
		File tmp = Files.createTempDirectory("dbgl-w3m").toFile();
		try {
			File system = new File(tmp, "SYSTEM"), install = new File(tmp, "INSTALL");
			system.mkdirs();
			install.mkdirs();
			File inf = new File(system, "SETUP.INF");
			String text = "[Installable.Drivers]\r\nmpu401 = 7:mpu401.drv, \"MIDI\", \"Roland MPU-401\",,\r\ncdaudio = 7:mcicda.drv, \"CDAudio\", \"[MCI] CD Audio\",,\r\n";
			List<org.dbgl.util.Win3Inf.Driver> list = org.dbgl.util.Win3Inf.installable(text, inf);
			assertEquals("drivers", list.get(0).changes().get(0).section());
			assertEquals("mci", list.get(1).changes().get(0).section());
			assertEquals("CDAudio", list.get(1).changes().get(0).key());
			assertFalse(org.dbgl.util.Win3Inf.files(list.get(1), List.of(system), List.of()).complete());
			Files.write(new File(install, "MCICDA.DR_").toPath(), new byte[] {'S', 'Z', 'D', 'D', (byte)0x88, (byte)0xF0, 0x27, 0x33, 'A', 'V', 2, 0, 0, 0, (byte)0xFF, 'M', 'Z'});
			org.dbgl.util.Win3Inf.Files_ f = org.dbgl.util.Win3Inf.files(list.get(1), List.of(system), List.of(), List.of(install));
			assertTrue(f.complete());
			assertEquals(new File(install, "MCICDA.DR_"), f.toExpand().get("MCICDA.DRV"));
			Files.write(new File(install, "MPU401.DRV").toPath(), new byte[] {'M', 'Z'});
			assertEquals(List.of(new File(install, "MPU401.DRV")), org.dbgl.util.Win3Inf.files(list.get(0), List.of(system), List.of(), List.of(install)).toCopy());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(tmp);
		}
	}

	/** alpha 57: the display driver the assistant suggests of a driver folder: 1024 x 768, rather 64K colours, rather small fonts */
	@Test
	public void testWin3DisplaySuggestion() {
		File folder = new File("DRIVERS/VIDEO"), other = new File("WINDOWS/SYSTEM");
		java.util.function.BiFunction<String, File, org.dbgl.util.Win3Inf.Driver> d = (text, dir) -> new org.dbgl.util.Win3Inf.Driver("x", text, List.of(), List.of(),
			new File(dir, "OEMSETUP.INF"));
		List<org.dbgl.util.Win3Inf.Driver> all = List.of(d.apply("Card 1.0 640x480 256 C", folder), d.apply("Card 1.0 1024x768 32K C SF", folder),
			d.apply("Card 1.0 1024x768 64K C LF", folder), d.apply("Card 1.0 1024x768 64K C SF", folder), d.apply("Card 1.0 1280x1024 64K C SF", folder),
			d.apply("Other 1024x768 64K C SF", other));
		assertEquals(3, org.dbgl.util.Win3Inf.suggest(all, folder));
		assertEquals(1, org.dbgl.util.Win3Inf.suggest(all.subList(0, 2), folder));
		assertEquals(0, org.dbgl.util.Win3Inf.suggest(all.subList(0, 1), folder)); // the only one
		// a card whose driver has 256 colours only in 640 x 480 (Paradise): colours count more than the resolution
		List<org.dbgl.util.Win3Inf.Driver> paradise = List.of(d.apply("Paradise VGA 640x480 256-color", folder), d.apply("Paradise VGA 800x600 16-color", folder),
			d.apply("Paradise VGA 1024x768 16-color", folder));
		assertEquals(0, org.dbgl.util.Win3Inf.suggest(paradise, folder));
		List<org.dbgl.util.Win3Inf.Driver> tseng = List.of(d.apply("ET4000  640x480  65535 col.", folder), d.apply("ET4000 1024x768    256 col. (Large fonts)", folder),
			d.apply("ET4000 1024x768    256 col. (Small fonts)", folder), d.apply("ET4000 1280x1024    16 col. (Small fonts)", folder));
		assertEquals(2, org.dbgl.util.Win3Inf.suggest(tseng, folder));
		// by the graphics card of the profile
		assertTrue(org.dbgl.util.Win3Inf.card("svga_s3").matcher("S3 Trio64V 1.70.04 1024x768 64K C SF").find());
		assertTrue(org.dbgl.util.Win3Inf.card("svga_et4000").matcher("ET4TURBO 1024x768  256 col.").find() && !org.dbgl.util.Win3Inf.card("svga_et4000").matcher("S3 Trio64V").find());
		assertTrue(org.dbgl.util.Win3Inf.card("svga_paradise").matcher("Paradise VGA 640x480 256-color").find());
		assertNull(org.dbgl.util.Win3Inf.card("vgaonly"));
		assertEquals(1, org.dbgl.util.Win3Inf.suggest(List.of(tseng.get(0), paradise.get(0)), x -> org.dbgl.util.Win3Inf.card("svga_paradise").matcher(x.description()).find()));
		assertEquals(-1, org.dbgl.util.Win3Inf.suggest(all.subList(5, 6), folder)); // not of this folder
	}

	@Test
	public void testWin3Setup() throws Exception {
		// alpha 57: the disks of Windows 3.x found as files, as a folder for each disk, as disk images and in a ZIP file; their
		// files gathered in one folder; the Windows read from SETUP.INF; the answer file; the folder name
		byte[] inf = "[data]\r\n    startup   = WIN.COM\r\n    welcome   = \"Microsoft Windows f\u00fcr Workgroups 3.11\"\r\n    Version   = \"3.11.050\"\r\n    deflang   = deu\r\n".getBytes("windows-1252");
		java.util.Map<String, byte[]> d1 = new java.util.LinkedHashMap<>(), d2 = new java.util.LinkedHashMap<>();
		d1.put("DISK1", "disk1".getBytes());
		d1.put("SETUP.EXE", new byte[] {'M', 'Z', 1, 2});
		d1.put("SETUP.INF", inf);
		d2.put("DISK2", "disk2".getBytes());
		d2.put("VGA.DR_", new byte[3000]);
		File tmp = Files.createTempDirectory("dbglw3s").toFile();
		try {
			// 1. files in one folder
			File flat = new File(tmp, "flat");
			flat.mkdirs();
			for (java.util.Map<String, byte[]> d: List.of(d1, d2))
				for (java.util.Map.Entry<String, byte[]> e: d.entrySet())
					Files.write(new File(flat, e.getKey().toLowerCase()).toPath(), e.getValue());
			org.dbgl.util.Win3Setup.Source s = org.dbgl.util.Win3Setup.inspect(flat);
			assertEquals(org.dbgl.util.Win3Setup.Kind.FILES, s.kind());
			org.dbgl.util.Win3Setup.Windows w = org.dbgl.util.Win3Setup.windows(flat);
			assertEquals("Windows f\u00fcr Workgroups 3.11", w.name());
			assertEquals("WIN311", w.folder());
			assertEquals("3.11", w.shortVersion()); // for the fields of the profile
			assertEquals("1993", w.year());
			assertEquals("de", w.language());
			assertEquals("1992", new org.dbgl.util.Win3Setup.Windows("Windows 3.1", "3.10", "").year());
			assertEquals("", new org.dbgl.util.Win3Setup.Windows("Windows 3.x", "", "").year());
			// Windows 3.0: the number only in the name, and no setup that takes an answer file
			org.dbgl.util.Win3Setup.Windows w30 = new org.dbgl.util.Win3Setup.Windows("Windows 3.0", "", "");
			assertEquals("3.0", w30.shortVersion());
			assertEquals("1990", w30.year());
			assertEquals("WIN30", w30.folder());
			// as its SETUP.INF has it: "Windows Version 3.00", the language by the names of 3.0
			byte[] inf30 = "[data]\r\n    startup = WIN.COM\r\n    welcome = \"Microsoft Windows Version 3.00\"\r\n    deflang = ger\r\n".getBytes();
			File dir30 = new File(tmp, "w30");
			dir30.mkdirs();
			Files.write(new File(dir30, "SETUP.EXE").toPath(), new byte[] {'M', 'Z'});
			Files.write(new File(dir30, "SETUP.INF").toPath(), inf30);
			org.dbgl.util.Win3Setup.Windows real30 = org.dbgl.util.Win3Setup.windows(dir30);
			assertEquals("Windows 3.0", real30.name()); // (shown as everywhere else, not as the file has it)
			assertEquals("WIN30", real30.folder());
			assertEquals("de", real30.language());
			assertEquals("3.0", real30.shortVersion());
			assertEquals("1990", real30.year());
			assertFalse(real30.unattended());
			Files.write(new File(dir30, "SETUP.INF").toPath(), new String(inf30).replace("ger", "usa").getBytes());
			assertEquals("en", org.dbgl.util.Win3Setup.windows(dir30).language());
			assertFalse(w30.unattended());
			assertTrue(w.unattended() && new org.dbgl.util.Win3Setup.Windows("Windows 3.1", "3.10", "").unattended());
			// Windows 3.11 has the SETUP.INF of 3.1: told by the time of its files (3:11, from the end of 1993)
			org.dbgl.util.Win3Setup.Windows w31 = new org.dbgl.util.Win3Setup.Windows("Windows 3.1", "3.10", "de");
			assertEquals("Windows 3.11", org.dbgl.util.Win3Setup.refine(w31, 1993, 11).name());
			assertEquals("3.11", org.dbgl.util.Win3Setup.refine(w31, 1993, 11).shortVersion());
			assertEquals("1993", org.dbgl.util.Win3Setup.refine(w31, 1993, 11).year());
			assertSame(w31, org.dbgl.util.Win3Setup.refine(w31, 1992, 10));
			assertSame(w31, org.dbgl.util.Win3Setup.refine(w31, 2026, 11)); // copied today at eleven past: no sign
			assertSame(w, org.dbgl.util.Win3Setup.refine(w, 1993, 11)); // for Workgroups says 3.11 itself
			File dated = new File(tmp, "dated");
			dated.mkdirs();
			Files.write(new File(dated, "SETUP.EXE").toPath(), new byte[] {'M', 'Z'});
			Files.write(new File(dated, "SETUP.INF").toPath(), "[data]\r\n startup = WIN.COM\r\n welcome = \"Microsoft Windows 3.1\"\r\n Version = \"3.10\"\r\n".getBytes());
			assertEquals("Windows 3.1", org.dbgl.util.Win3Setup.windows(dated).name());
			new File(dated, "SETUP.INF").setLastModified(java.time.LocalDateTime.of(1993, 12, 31, 3, 11).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());
			assertEquals("Windows 3.11", org.dbgl.util.Win3Setup.windows(dated).name());
			assertEquals("WIN311", org.dbgl.util.Win3Setup.windows(dated).folder());
			File out1 = new File(tmp, "out1");
			assertEquals(5, org.dbgl.util.Win3Setup.gather(s, out1, null));
			assertTrue(new File(out1, "SETUP.INF").isFile() && new File(out1, "VGA.DR_").isFile()); // in capitals
			// 2. a folder for each disk, DISK10 after DISK2
			File perDisk = new File(tmp, "perdisk");
			for (String n: new String[] {"disk1", "disk2", "disk10"})
				new File(perDisk, n).mkdirs();
			for (java.util.Map.Entry<String, byte[]> e: d1.entrySet())
				Files.write(new File(perDisk, "disk1/" + e.getKey()).toPath(), e.getValue());
			Files.write(new File(perDisk, "disk2/VGA.DR_").toPath(), new byte[] {2});
			Files.write(new File(perDisk, "disk10/VGA.DR_").toPath(), new byte[] {10});
			s = org.dbgl.util.Win3Setup.inspect(perDisk);
			assertEquals(org.dbgl.util.Win3Setup.Kind.DISK_FOLDERS, s.kind());
			assertEquals(List.of("disk1", "disk2", "disk10"), s.parts().stream().map(File::getName).toList());
			File out2 = new File(tmp, "out2");
			assertEquals(4, org.dbgl.util.Win3Setup.gather(s, out2, null));
			org.junit.Assert.assertArrayEquals(new byte[] {2}, Files.readAllBytes(new File(out2, "VGA.DR_").toPath())); // the first stays
			// 3. disk images, whatever their names end in, and a ZIP file with an image and a file in a folder
			File images = new File(tmp, "images");
			images.mkdirs();
			Files.write(new File(images, "Disk 1.ima").toPath(), floppy(d1));
			Files.write(new File(images, "notes.txt").toPath(), "not a disk".getBytes());
			try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(Files.newOutputStream(new File(images, "disk 2.imz").toPath()))) {
				z.putNextEntry(new java.util.zip.ZipEntry("DISK2.IMA"));
				z.write(floppy(d2));
				z.closeEntry();
				z.putNextEntry(new java.util.zip.ZipEntry("extra/../../EVIL.TXT")); // only its name counts, it stays inside
				z.write("x".getBytes());
				z.closeEntry();
			}
			s = org.dbgl.util.Win3Setup.inspect(images);
			assertEquals(org.dbgl.util.Win3Setup.Kind.IMAGES, s.kind());
			assertEquals(2, s.parts().size());
			assertEquals("Windows f\u00fcr Workgroups 3.11", org.dbgl.util.Win3Setup.peek(s).name()); // named before anything is copied
			assertEquals("de", org.dbgl.util.Win3Setup.peek(s).language());
			assertNull(org.dbgl.util.Win3Setup.peek(new org.dbgl.util.Win3Setup.Source(org.dbgl.util.Win3Setup.Kind.IMAGES, s.parts().subList(1, 2)))); // the disk without SETUP.INF
			File out3 = new File(tmp, "out3");
			assertEquals(6, org.dbgl.util.Win3Setup.gather(s, out3, null));
			assertTrue(new File(out3, "EVIL.TXT").isFile() && !new File(tmp, "EVIL.TXT").exists());
			org.junit.Assert.assertArrayEquals(inf, Files.readAllBytes(new File(out3, "SETUP.INF").toPath()));
			assertEquals("3.11.050", org.dbgl.util.Win3Setup.windows(out3).version());
			// 4. nothing to read: a folder with other files, and no Windows without SETUP.EXE
			File other = new File(tmp, "other");
			other.mkdirs();
			Files.write(new File(other, "readme.txt").toPath(), "x".getBytes());
			assertEquals(org.dbgl.util.Win3Setup.Kind.NONE, org.dbgl.util.Win3Setup.inspect(other).kind());
			assertNull(org.dbgl.util.Win3Setup.windows(other));
			// the answer file: as tried by the maintainer, in a file with a DOS name; the folder: the next free name
			String answer = new String(Files.readAllBytes(org.dbgl.util.Win3Setup.writeAnswer(out3).toPath()), java.nio.charset.StandardCharsets.US_ASCII);
			assertTrue(answer.contains("[windir]\r\nc:\\windows\r\n") && answer.contains("endopt      = exit") && answer.contains("showsysinfo=no"));
			assertEquals("/H:C:\\INSTALL\\DBGL.SHH", org.dbgl.util.Win3Setup.setupParameter());
			assertEquals("out3_2", org.dbgl.util.Win3Setup.freeFolder(tmp, "out3").getName());
			assertNull(org.dbgl.util.Win3Setup.installed(out3));
			new File(out3, "WINDOWS").mkdirs();
			Files.write(new File(out3, "WINDOWS/win.com").toPath(), new byte[] {1});
			assertNull(org.dbgl.util.Win3Setup.installed(out3));
			Files.write(new File(out3, "WINDOWS/SYSTEM.INI").toPath(), new byte[] {1});
			assertEquals("win.com", org.dbgl.util.Win3Setup.installed(out3).getName());
			// a setup by hand may put Windows elsewhere: found in another folder of the drive, never in the installation files
			File hand = new File(tmp, "hand");
			new File(hand, "INSTALL").mkdirs();
			Files.write(new File(hand, "INSTALL/WIN.COM").toPath(), new byte[] {1});
			Files.write(new File(hand, "INSTALL/SYSTEM.INI").toPath(), new byte[] {1});
			assertNull(org.dbgl.util.Win3Setup.installed(hand));
			new File(hand, "WIN30").mkdirs();
			Files.write(new File(hand, "WIN30/WIN.COM").toPath(), new byte[] {1});
			Files.write(new File(hand, "WIN30/SYSTEM.INI").toPath(), new byte[] {1});
			assertEquals("WIN30", org.dbgl.util.Win3Setup.installed(hand).getParentFile().getName());
			assertEquals("C:\\WIN30", org.dbgl.util.Win3Setup.dosPath(hand, new File(hand, "WIN30")));
			assertEquals(List.of("SET PATH=%PATH%;C:\\WIN30", "SET TEMP=C:\\WIN30\\TEMP"), org.dbgl.util.Win3Setup.prelaunch("C:\\WIN30"));
			assertEquals(org.dbgl.util.Win3Setup.prelaunch("C:\\WINDOWS"), org.dbgl.util.Win3Setup.prelaunch());
		} finally {
			org.apache.commons.io.FileUtils.deleteDirectory(tmp);
		}
	}

	@Test
	public void testWin9xGameStillFitsItsWindows() throws Exception {
		File dir = Files.createTempDirectory("dbglfits").toFile();
		try {
			File base = new File(dir, org.dbgl.util.Win9xSetup.BASE), game = new File(dir, "game.vhd"), old = new File(dir, "old.vhd");
			long now = System.currentTimeMillis() / 1000 * 1000, day = 86400000L;
			Files.write(base.toPath(), vhdFooter(2, 0));
			Files.write(game.toPath(), vhdFooter(4, now));
			Files.write(old.toPath(), vhdFooter(4, now - 30 * day)); // made long ago, copied here now
			assertTrue(base.setLastModified(now - 60 * day));
			String sum = org.dbgl.util.Win9xSetup.freeze(base);
			assertEquals(sum, org.dbgl.util.Win9xSetup.notedChecksum(base));
			// nothing noted (an older DBGL): by the times
			assertEquals(org.dbgl.util.Win9xSetup.Fit.YES, org.dbgl.util.Win9xSetup.fits(base, game));
			assertEquals(org.dbgl.util.Win9xSetup.Fit.YES, org.dbgl.util.Win9xSetup.fits(base, old));
			assertTrue(base.setWritable(true) && base.setLastModified(now - 30 * day + 3600000L));
			assertEquals(org.dbgl.util.Win9xSetup.Fit.UNSURE, org.dbgl.util.Win9xSetup.fits(base, old)); // within the hours of the time zones
			assertTrue(base.setLastModified(now - 10 * day));
			assertEquals(org.dbgl.util.Win9xSetup.Fit.NO, org.dbgl.util.Win9xSetup.fits(base, old));
			assertEquals(org.dbgl.util.Win9xSetup.Fit.YES, org.dbgl.util.Win9xSetup.fits(base, game));
			// unlocking notes it with the games that fit; they do until the Windows is written to
			org.dbgl.util.Win9xSetup.unlock(base);
			assertNull(org.dbgl.util.Win9xSetup.notedChecksum(base));
			assertEquals(org.dbgl.util.Win9xSetup.Fit.YES, org.dbgl.util.Win9xSetup.fits(base, game));
			byte[] changed = Files.readAllBytes(base.toPath());
			changed[7] = 1;
			Files.write(base.toPath(), changed);
			assertTrue(base.setLastModified(now));
			assertEquals(org.dbgl.util.Win9xSetup.Fit.NO, org.dbgl.util.Win9xSetup.fits(base, game));
			org.dbgl.util.Win9xSetup.freeze(base); // write-protected again: still another one
			assertEquals(org.dbgl.util.Win9xSetup.Fit.NO, org.dbgl.util.Win9xSetup.fits(base, game));
			// the old state back (from a backup), whatever its time: fits again
			assertTrue(base.setWritable(true));
			changed[7] = 0;
			Files.write(base.toPath(), changed);
			org.dbgl.util.Win9xSetup.freeze(base);
			assertEquals(org.dbgl.util.Win9xSetup.Fit.YES, org.dbgl.util.Win9xSetup.fits(base, game));
			// and a program to start noted or forgotten leaves it
			org.dbgl.util.Win9xStart.forgetAutostart(game);
			assertEquals(org.dbgl.util.Win9xSetup.Fit.YES, org.dbgl.util.Win9xSetup.fits(base, game));
		} finally {
			for (File f: dir.listFiles()) {
				f.setWritable(true);
				f.delete();
			}
			dir.delete();
		}
	}

	private static byte[] vhdFooter(int type, long made) {
		byte[] image = new byte[4096 + 512];
		System.arraycopy("conectix".getBytes(StandardCharsets.US_ASCII), 0, image, 4096, 8);
		java.nio.ByteBuffer.wrap(image).putInt(4096 + 60, type).putInt(4096 + 24, made == 0 ? 0: (int)(made / 1000 - 946684800L));
		return image;
	}

	@Test
	public void testWin3StartedWithoutItsGame() throws Exception {
		File dir = Files.createTempDirectory("dbglwin3").toFile().getCanonicalFile();
		File win = new File(dir, "WINDOWS");
		Files.createDirectories(win.toPath());
		for (String n: List.of("WIN.COM", "SETUP.EXE", "GAME.EXE"))
			Files.write(new File(win, n).toPath(), new byte[] {1});
		Files.writeString(new File(win, "SYSTEM.INI").toPath(), "[boot]\r\nshell=progman.exe\r\n");
		org.dbgl.model.aggregate.DosboxVersion version = DosboxVersionFactory.create("DOSBox Staging 0.83.0", SettingsService.STAGING_DOSBOX_FAM.title_, "0.83.0", true, true, false,
			new java.util.LinkedHashMap<>(), "staging", "", "", "staging/dosbox-staging.conf");
		org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(version, null);
		p.getConfiguration().getAutoexec().addMount("mount C \"" + dir.getPath() + "\"");
		p.setAutoexecSettings(new File(win, "WIN.COM").getPath(), "/3 C:\\GAME\\GAME.EXE /x");
		org.dbgl.util.Win3x.Alone alone = org.dbgl.util.Win3x.alone(p);
		assertEquals("WIN.COM", alone.winCom().getName());
		assertEquals("/3", alone.switches());
		assertFalse(alone.setupIsWindows() || alone.setupIsWindowsSetup());
		p.setAutoexecSettings(new File(win, "WIN.COM").getPath(), "C:\\GAME\\GAME.EXE");
		p.setSetupFileLocation(new File(win, "WIN.COM").getPath());
		p.setSetupParams("");
		alone = org.dbgl.util.Win3x.alone(p);
		assertTrue(alone.setupIsWindows());
		assertEquals("", alone.switches());
		p.setSetupParams("C:\\GAME\\SETUP.EXE"); // the setup of the game, run in Windows
		assertFalse(org.dbgl.util.Win3x.alone(p).setupIsWindows());
		p.setAutoexecSettings(new File(win, "WIN.COM").getPath(), ""); // Windows itself: the profile starts it already
		p.setSetupFileLocation(new File(win, "SETUP.EXE").getPath());
		alone = org.dbgl.util.Win3x.alone(p);
		assertNull(alone.winCom());
		assertTrue(alone.setupIsWindowsSetup());
		p.setAutoexecSettings(new File(win, "GAME.EXE").getPath(), ""); // no Windows
		assertEquals(org.dbgl.util.Win3x.Alone.NONE, org.dbgl.util.Win3x.alone(p));
		assertEquals(org.dbgl.util.Win3x.Alone.NONE, org.dbgl.util.Win3x.alone(null));
	}

	@Test
	public void testWin9xDiskNotShutDownOrDamaged() throws Exception {
		byte[] disk = Files.readAllBytes(unzipToTemp("win95-hdd.img.gz").toPath());
		java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(disk).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		int partition = b.getInt(446 + 8) * 512, fat = partition + (b.getShort(partition + 14) & 0xffff) * 512;
		boolean fat32 = b.getShort(partition + 22) == 0;
		int second = fat + (fat32 ? 4: 2);
		File image = Files.createTempFile("dbgldisk", ".img").toFile();
		try {
			if (fat32)
				b.putInt(second, 0x0FFFFFFF);
			else
				b.putShort(second, (short)0xFFFF);
			Files.write(image.toPath(), disk);
			assertTrue(org.dbgl.util.Win9xSetup.wasShutDown(image));
			if (fat32)
				b.putInt(second, 0x07FFFFFF);
			else
				b.putShort(second, (short)0x7FFF);
			Files.write(image.toPath(), disk);
			assertFalse(org.dbgl.util.Win9xSetup.wasShutDown(image));
			assertTrue(org.dbgl.util.Win9xSetup.wasShutDown(new File(image.getPath() + ".none"))); // not to be told: no question
			// every chain of clusters leads back into itself, as on the disk of a game whose Windows was changed: an error, no endless loop
			int entries = b.getShort(partition + 22) == 0 ? 4000: (b.getShort(partition + 22) & 0xffff) * 512 / 2;
			for (int c = 2; c < entries; c++)
				if (fat32 ? b.getInt(fat + c * 4) != 0: b.getShort(fat + c * 2) != 0)
					if (fat32)
						b.putInt(fat + c * 4, c);
					else
						b.putShort(fat + c * 2, (short)c);
			Files.write(image.toPath(), disk);
			Thread reader = new Thread(() -> {
				org.dbgl.util.Win9x.read(image);
				org.dbgl.util.Win9xStart.isSetUp(image);
				org.dbgl.util.Win9xEquipment.read(image, "en", false);
			});
			reader.setDaemon(true);
			reader.start();
			reader.join(20000);
			assertFalse("still reading a damaged disk", reader.isAlive());
		} finally {
			image.delete();
		}
	}

	@Test
	public void testWin9xStartsByDbglAndDamagedFilesLeaveTheOthers() throws Exception {
		File dir = Files.createTempDirectory("dbglw9x").toFile().getCanonicalFile(), out = new File(dir, "out");
		try {
			File base = new File(dir, org.dbgl.util.Win9xSetup.BASE), game = new File(dir, "game.vhd");
			Files.write(base.toPath(), vhdFooter(2, 0));
			Files.write(game.toPath(), vhdFooter(4, 0));
			org.dbgl.model.aggregate.DosboxVersion x = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", true, true, false,
				new java.util.LinkedHashMap<>(), "x", "", "", "x/dosbox-x.conf");
			for (File image: new File[] {base, game}) { // a shortcut or Steam would pass by the write protection and the exchange drive
				org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(x, null);
				p.getConfiguration().getAutoexec().load(org.dbgl.util.Win9xSetup.profileLines(image.getPath(), (String)null), null, null);
				assertTrue(image.getName(), org.dbgl.util.ExecuteUtils.shortcutNeedsDbgl(p));
			}
			// one file whose clusters lead nowhere: told, the others are copied
			byte[] disk = Files.readAllBytes(unzipToTemp("win95-hdd.img.gz").toPath());
			Files.write(game.toPath(), disk);
			List<org.dbgl.util.Win9xFiles.Entry> all = new java.util.ArrayList<>();
			for (String path: List.of("WINDOWS\\WIN.INI", "WINDOWS\\SYSTEM.INI"))
				if (org.dbgl.util.Win9xFiles.head(game, path, 10) != null)
					all.add(new org.dbgl.util.Win9xFiles.Entry(path, 10, null, true, true));
			assertFalse(all.isEmpty());
			assertEquals(all.size(), org.dbgl.util.Win9xFiles.copy(game, all, out));
			java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(disk).order(java.nio.ByteOrder.LITTLE_ENDIAN);
			int partition = b.getInt(446 + 8) * 512, fat = partition + (b.getShort(partition + 14) & 0xffff) * 512, sectors = b.getShort(partition + 22) & 0xffff;
			int data = fat + b.get(partition + 16) * sectors * 512;
			for (int at = data; at < data + (1 << 20); at += 32) // the entry of WIN.INI: its first cluster far behind the end
				if (new String(disk, at, 11, StandardCharsets.US_ASCII).equals("WIN     INI"))
					b.putShort(at + 26, (short)0xFFF0);
			Files.write(game.toPath(), disk);
			try {
				org.dbgl.util.Win9xFiles.copy(game, all, new File(dir, "out2"));
				fail("a damaged file was not told");
			} catch (org.dbgl.util.Win9xFiles.PartlyCopied e) {
				assertEquals(List.of("WINDOWS\\WIN.INI"), e.failed());
				assertEquals(all.size() - 1, e.copied());
			}
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 59: the .pif file for the MS-DOS mode, by the places a Windows 98 SE puts it all */
	@Test
	public void testPifForMsdosMode() throws Exception {
		byte[] pif = org.dbgl.util.PifFile.msdosMode("GO", "C:\\GAMES\\GO.EXE");
		java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(pif).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		assertEquals(967, pif.length);
		assertEquals("GO                            ", new String(pif, 2, 30, StandardCharsets.US_ASCII));
		assertEquals("C:\\GAMES\\GO.EXE\0", new String(pif, 0x24, 16, StandardCharsets.US_ASCII));
		assertEquals("C:\\GAMES\0", new String(pif, 0x65, 9, StandardCharsets.US_ASCII));
		assertEquals("MICROSOFT PIFEX\0", new String(pif, 0x171, 16, StandardCharsets.US_ASCII));
		assertEquals("WINDOWS 386 3.0\0", new String(pif, 0x187, 16, StandardCharsets.US_ASCII));
		assertEquals("WINDOWS VMM 4.0\0", new String(pif, 0x205, 16, StandardCharsets.US_ASCII));
		assertEquals(0x10821002, b.getInt(0x1AD)); // MS-DOS mode, no warning
		assertEquals("C:\\\0", new String(org.dbgl.util.PifFile.msdosMode("GO", "C:\\GO.EXE"), 0x65, 4, StandardCharsets.US_ASCII));
		// one Windows wrote: only the two settings are added
		b.putInt(0x1AD, 0x00021002);
		byte[] added = org.dbgl.util.PifFile.withMsdosMode(pif);
		org.junit.Assert.assertArrayEquals(org.dbgl.util.PifFile.msdosMode("GO", "C:\\GAMES\\GO.EXE"), added);
		// none: too long a path, no short names, no such file, one with a configuration of its own, one that runs in circles
		assertNull(org.dbgl.util.PifFile.msdosMode("GO", null));
		assertNull(org.dbgl.util.PifFile.msdosMode("GO", "C:\\MY GAMES\\GO.EXE"));
		assertNull(org.dbgl.util.PifFile.msdosMode("GO", "C:\\" + "ABCDEFGH\\".repeat(7) + "GO.EXE"));
		assertNull(org.dbgl.util.PifFile.withMsdosMode(null));
		assertNull(org.dbgl.util.PifFile.withMsdosMode(new byte[100]));
		byte[] own = pif.clone();
		System.arraycopy("AUTOEXECBAT 4.0".getBytes(StandardCharsets.US_ASCII), 0, own, 0x205, 15);
		assertNull(org.dbgl.util.PifFile.withMsdosMode(own));
		byte[] circle = pif.clone();
		circle[0x205 + 0x10] = (byte)0x87;
		circle[0x205 + 0x11] = 1;
		assertNotNull(org.dbgl.util.PifFile.withMsdosMode(circle)); // it ends
	}

	@Test
	public void testWin9xProgramToStartIsAskedForOnce() throws Exception {
		File dir = Files.createTempDirectory("dbglask").toFile().getCanonicalFile();
		try {
			File base = new File(dir, org.dbgl.util.Win9xSetup.BASE), game = new File(dir, "game.vhd");
			byte[] windows = Files.readAllBytes(unzipToTemp("win95-hdd.img.gz").toPath()), played = windows.clone();
			byte[] fixed = Arrays.copyOf(windows, windows.length + 512);
			System.arraycopy("conectix".getBytes(StandardCharsets.US_ASCII), 0, fixed, windows.length, 8);
			java.nio.ByteBuffer.wrap(fixed).putLong(windows.length + 48, windows.length).putInt(windows.length + 60, 2);
			Files.write(base.toPath(), fixed);
			Files.write(game.toPath(), vhdOfBlocks(windows, played, 4, base.getPath(), ".\\base.vhd"));
			org.dbgl.model.aggregate.DosboxVersion x = DosboxVersionFactory.create("DOSBox-X", SettingsService.DOSBOX_X_DOSBOX_FAM.title_, "2026.12.01", true, true, false,
				new java.util.LinkedHashMap<>(), "x", "", "", "x/dosbox-x.conf");
			org.dbgl.model.aggregate.Profile p = org.dbgl.model.factory.ProfileFactory.create(x, null);
			p.getConfiguration().getAutoexec().load(org.dbgl.util.Win9xSetup.profileLines(game.getPath(), (String)null), null, null);
			p.getConfiguration().getAutoexec().addMount(org.dbgl.util.Win9xStart.mountLine(org.dbgl.util.Win9xStart.floppyOf(game).getPath()));
			assertNull("nothing installed: nothing to ask", org.dbgl.util.Win9xStart.toChooseFrom(p));
			// a game for DOS copied into its Windows: no shortcut, but a program (here one renamed on the disk)
			for (int at = 0; at < played.length - 32; at += 32)
				if (new String(played, at, 11, StandardCharsets.US_ASCII).equals("SP2     EXE"))
					System.arraycopy("DOSGAME ".getBytes(StandardCharsets.US_ASCII), 0, played, at, 8);
			Files.write(game.toPath(), vhdOfBlocks(windows, played, 4, base.getPath(), ".\\base.vhd"));
			org.dbgl.util.Win9xStart.Inside inside = org.dbgl.util.Win9xStart.toChooseFrom(p);
			assertNotNull(inside);
			assertEquals(List.of("C:\\MAKER\\SP2\\DOSGAME.EXE"), inside.programs());
			// an exchange drive that cannot be read is no empty one: nothing is put in its place unasked
			File exchange = org.dbgl.util.Win9xExchange.of(game);
			Files.write(exchange.toPath(), new byte[5000]);
			assertTrue(org.dbgl.util.Win9xFiles.exchange(game).isEmpty());
			try {
				org.dbgl.util.Win9xExchange.createAdding(game, dir.toPath().resolve("none").toFile());
				fail("a damaged exchange drive was replaced");
			} catch (IOException e) {
				assertEquals(5000, exchange.length());
			}
			// answered, "none" too: not again; forgotten by a reset: asked again
			org.dbgl.util.Win9xStart.setAutostart(game, "");
			assertNull(org.dbgl.util.Win9xStart.toChooseFrom(p));
			org.dbgl.util.Win9xStart.forgetAutostart(game);
			assertNotNull(org.dbgl.util.Win9xStart.toChooseFrom(p));
			// a program for DOS: its shortcut starts it in the MS-DOS mode, unless the user does not want that
			String link = "C:\\MAKER\\SP2\\DOSGAME.EXE", name = "DOSGAME (MS-DOS).pif";
			assertTrue(org.dbgl.util.Win9xStart.isDos(game, link));
			// the same with something at 3Ch that points behind its end, as a small program for DOS may have it
			byte[] other = played.clone();
			java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(other).order(java.nio.ByteOrder.LITTLE_ENDIAN);
			int partition = b.getInt(446 + 8) * 512, entry = 0;
			while (!new String(other, entry, 11, StandardCharsets.US_ASCII).equals("DOSGAME EXE"))
				entry += 32;
			int start = partition + (b.getShort(partition + 14) + other[partition + 16] * (b.getShort(partition + 22) & 0xFFFF)) * 512 + (b.getShort(partition + 17) & 0xFFFF) * 32
					+ ((b.getShort(entry + 26) & 0xFFFF) - 2) * other[partition + 13] * 512;
			other[start] = 'M';
			other[start + 1] = 'Z';
			b.putInt(start + 0x3C, 0x1234);
			Files.write(game.toPath(), vhdOfBlocks(windows, other, 4, base.getPath(), ".\\base.vhd"));
			assertEquals("MZ", new String(org.dbgl.util.Win9xFiles.head(game, link.substring(3), 2), StandardCharsets.US_ASCII));
			assertTrue(org.dbgl.util.Win9xStart.isDos(game, link));
			Files.write(game.toPath(), vhdOfBlocks(windows, played, 4, base.getPath(), ".\\base.vhd"));
			assertTrue(org.dbgl.util.Win9xStart.isDosMode(game));
			org.dbgl.util.Win9xStart.setDosMode(game, true);
			assertTrue(org.dbgl.util.Win9xStart.isDosMode(game));
			assertEquals(link, org.dbgl.util.Win9xStart.shortPath(game, link));
			org.dbgl.util.Win9xStart.writeFloppy(game, link, "de", org.dbgl.util.Win9xStart.texts("de"));
			java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<>();
			org.dbgl.util.FloppyImage floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
			for (org.dbgl.util.FloppyImage.Entry e: floppy.files())
				files.put(e.path(), floppy.read(e));
			assertEquals(java.util.Set.of("DBGLSET.BAT", "DBGLSET.VBS", "DBGLRUN.VBS", "DBGLRUN.BAT", "DBGLDOS.PIF", "CTMOUSE.EXE"), files.keySet());
			org.junit.Assert.assertArrayEquals(org.dbgl.util.PifFile.msdosMode("DOSGAME (MS-DOS)", link), files.get("DBGLDOS.PIF"));
			String script = new String(files.get("DBGLRUN.VBS"), "windows-1252"), batch = new String(files.get("DBGLRUN.BAT"), "IBM850");
			assertTrue(script, script.contains("f.CopyFile \"A:\\DBGLDOS.PIF\", d & \"\\" + name + "\", True\r\n") && script.contains("If Right(t, 10) = \"\\START.EXE\" Then\r\nf.DeleteFile o, True\r\nEnd If"));
			// and the mouse, also in a Windows where DBGLSET was run by an older DBGL
			assertTrue(script, script.contains("f.CopyFile \"A:\\CTMOUSE.EXE\", w & \"\\CTMOUSE.EXE\"\r\n") && script.contains("If InStr(UCase(b), \"CTMOUSE\") = 0 Then\r\nSet t = f.OpenTextFile(w & \"\\DOSSTART.BAT\", 8, True)\r\n")
					&& script.contains("t.WriteLine w & \"\\ctmouse.exe /b\"\r\n"));
			int open = 0;
			for (String line: script.split("\r\n")) {
				assertEquals(line, 0, line.chars().filter(c -> c == '"').count() % 2);
				open += line.startsWith("If ") && line.endsWith(" Then") ? 1: line.equals("End If") ? -1: 0;
				assertTrue(script, open >= 0);
			}
			assertEquals(script, 0, open);
			assertTrue(batch, batch.contains("copy a:\\ctmouse.exe %windir%\\ctmouse.exe > nul\r\n") && (batch.indexOf("\r\n:mouse\r\n") < batch.indexOf("dbgldos.pif")));
			assertTrue(batch, batch.contains("if exist %windir%\\Desktop\\nul copy a:\\dbgldos.pif \"%windir%\\Desktop\\" + name + "\" > nul\r\n"));
			// with the title of the profile, as far as that Windows can write it; the one with the name before goes
			assertEquals("Spa\u00df (Teil 2) (MS-DOS)", org.dbgl.util.Win9xStart.dosModeName("Spa\u00df: (Teil 2)?", link, "de"));
			assertEquals("Spass Cafe (MS-DOS)", org.dbgl.util.Win9xStart.dosModeName("Spa\u00df Caf\u00e9", link, ""));
			assertEquals("DOSGAME (MS-DOS)", org.dbgl.util.Win9xStart.dosModeName("\u6e38\u620f", link, "de"));
			assertEquals("DOSGAME (MS-DOS)", org.dbgl.util.Win9xStart.dosModeName(" ?* ", link, "de"));
			assertEquals(60 + 9, org.dbgl.util.Win9xStart.dosModeName("x".repeat(200), link, "de").length());
			for (String[] step: new String[][] {{"First \"title\"", "DOSGAME (MS-DOS)"}, {"Second", "First title (MS-DOS)"}}) {
				org.dbgl.util.Win9xStart.writeFloppy(game, link, "de", org.dbgl.util.Win9xStart.texts("de"), step[0], false);
				floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
				String now = step[0].replace("\"", "") + " (MS-DOS)";
				for (org.dbgl.util.FloppyImage.Entry e: floppy.files()) {
					String text = new String(floppy.read(e), StandardCharsets.ISO_8859_1);
					if (e.path().equals("DBGLRUN.VBS"))
						assertTrue(text, text.contains("d & \"\\" + now + ".pif\", True\r\n") && text.contains("f.DeleteFile d & \"\\" + step[1] + ".pif\", True\r\n") && !text.contains("DeleteFile d & \"\\" + now));
					if (e.path().equals("DBGLRUN.BAT"))
						assertTrue(text, text.contains("\\" + now + ".pif\" > nul\r\n") && text.contains(" del \"%windir%\\Desktop\\" + step[1] + ".pif\"\r\n") && !text.contains(" del \"%windir%\\Desktop\\" + now));
				}
			}
			// a profile with a CD: the MS-DOS mode gets a drive for it, else not
			for (boolean cd: new boolean[] {true, false}) {
				org.dbgl.util.Win9xStart.writeFloppy(game, link, "de", org.dbgl.util.Win9xStart.texts("de"), "First title", cd);
				floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
				files.clear();
				for (org.dbgl.util.FloppyImage.Entry e: floppy.files())
					files.put(e.path(), floppy.read(e));
				assertEquals(cd, files.containsKey("XCDROM.SYS") && files.containsKey("DEVLOAD.COM"));
				String run = new String(files.get("DBGLRUN.VBS"), "windows-1252"), runBat = new String(files.get("DBGLRUN.BAT"), "windows-1252");
				assertEquals(run, cd, run.contains("If InStr(UCase(b), \"XCDROM\") = 0 Then\r\n")
						&& run.contains("t.WriteLine w & \"\\devload.com /q \" & w & \"\\xcdrom.sys /d:DBGLCD /ux\"\r\nt.WriteLine w & \"\\command\\mscdex.exe /d:DBGLCD\"\r\n"));
				assertEquals(runBat, cd, runBat.contains("echo %windir%\\devload.com /q %windir%\\xcdrom.sys /d:DBGLCD /ux>> %windir%\\dosstart.bat\r\necho %windir%\\command\\mscdex.exe /d:DBGLCD>> %windir%\\dosstart.bat\r\n:cd\r\n"));
				assertTrue(run.contains("DBGLDOS.PIF") && !run.contains("\0"));
				if (cd)
					for (String[] sum: new String[][] {{"XCDROM.SYS", "df47166f481cedabcdcaeab0617bc71dcedf27a871d1dfdbe79fd2280c40332e"}, {"DEVLOAD.COM", "fdb305baf928bfa72186ac18159e4f88ef71822019cbfcb155b3ab0e76761d35"}})
						assertEquals(sum[1], java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(files.get(sum[0]))));
			}
			org.dbgl.util.Win9xStart.setDosMode(game, false);
			org.dbgl.util.Win9xStart.writeFloppy(game, link, "de", org.dbgl.util.Win9xStart.texts("de"));
			floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
			files.clear();
			for (org.dbgl.util.FloppyImage.Entry e: floppy.files())
				files.put(e.path(), floppy.read(e));
			assertTrue(files.containsKey("DBGLDOS.BAT") && !files.containsKey("DBGLDOS.PIF"));
			script = new String(files.get("DBGLRUN.VBS"), "windows-1252");
			assertTrue(script, script.contains("CreateShortcut(d & \"\\DOSGAME.lnk\")") && script.contains("f.DeleteFile d & \"\\" + name + "\", True"));
			// then a program for Windows, or none: what DBGL put onto the desktop goes; not when Windows is started for its settings
			org.dbgl.util.Win9xStart.setNote(game, "msdosshortcut", "First title (MS-DOS)");
			for (String next: new String[] {"C:\\MAKER\\GAME.LNK", "", null}) {
				org.dbgl.util.Win9xStart.writeFloppy(game, next, "de", org.dbgl.util.Win9xStart.texts("de"));
				floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
				files.clear();
				for (org.dbgl.util.FloppyImage.Entry e: floppy.files())
					files.put(e.path(), floppy.read(e));
				assertEquals(next != null, files.containsKey("DBGLRUN.VBS") && files.containsKey("DBGLRUN.BAT"));
				if (next == null)
					continue;
				String gone = new String(files.get("DBGLRUN.VBS"), "windows-1252"), goneBat = new String(files.get("DBGLRUN.BAT"), "windows-1252");
				assertEquals(gone, !next.isEmpty(), gone.contains(".Run "));
				assertTrue(gone, gone.contains("f.DeleteFile d & \"\\First title (MS-DOS).pif\", True\r\n") && gone.contains("o = d & \"\\DOSGAME.lnk\"\r\n") && gone.indexOf(".Run ") < gone.indexOf("DeleteFile d &"));
				assertTrue(goneBat, goneBat.contains("if exist \"%windir%\\Desktop\\First title (MS-DOS).pif\" del \"%windir%\\Desktop\\First title (MS-DOS).pif\"\r\n")
						&& goneBat.contains("\\Desktop\\DOSGAME.bat\" del "));
			}
			// a program for Windows waits until the sound Windows starts with is over; what one for DOS puts onto the desktop does not
			for (String next: new String[] {"C:\\MAKER\\GAME.LNK", link}) {
				org.dbgl.util.Win9xStart.writeFloppy(game, next, "de", org.dbgl.util.Win9xStart.texts("de"));
				floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
				for (org.dbgl.util.FloppyImage.Entry e: floppy.files()) {
					String text = new String(floppy.read(e), "windows-1252");
					if (e.path().equals("DBGLRUN.VBS"))
						assertEquals(text, !next.equals(link), text.contains("On Error GoTo 0\r\nOn Error Resume Next\r\nCreateObject(\"WScript.Shell\").Run \"command.com /c choice /c:y /t:y,8 /n > nul\", 0, True\r\nOn Error GoTo 0\r\n")
								&& (text.indexOf("choice") < text.indexOf(".Run \"\"\"\"")));
					if (e.path().equals("DBGLRUN.BAT"))
						assertEquals(text, !next.equals(link), text.contains("choice /c:y /t:y,8 /n > nul\r\n") && (text.indexOf("choice /c:y /t:y,8") < text.indexOf("start C:")));
				}
			}
			// a shortcut (.lnk) of the Start menu to a program for DOS is one for DOS: here a file of the disk becomes one
			byte[] linked = other.clone();
			byte[] lnk = shortcutTo("C:\\MAKER\\SP2\\DOSGAME.EXE", "/x 1");
			assertEquals(new org.dbgl.util.Win9x.Link("C:\\MAKER\\SP2\\DOSGAME.EXE", "/x 1"), org.dbgl.util.Win9x.link(lnk));
			assertEquals("C:\\MAKER\\SP2\\DOSGAME.EXE", org.dbgl.util.Win9x.linkTarget(lnk));
			byte[] pifOf = org.dbgl.util.PifFile.msdosMode("t", "C:\\GO.EXE", "/x 1");
			assertEquals("/x 1\0", new String(pifOf, 0xA5, 5, StandardCharsets.US_ASCII));
			assertEquals("/x 1\0", new String(pifOf, 0x1C5, 5, StandardCharsets.US_ASCII));
			assertNull(org.dbgl.util.PifFile.msdosMode("t", "C:\\GO.EXE", "x".repeat(64)));
			java.nio.ByteBuffer l = java.nio.ByteBuffer.wrap(linked).order(java.nio.ByteOrder.LITTLE_ENDIAN);
			int next = entry + 32; // the next file of its folder, or the free place there
			while ((linked[next] == (byte)0xE5) || (linked[next + 11] == 0x0F))
				next += 32;
			int cluster = (l.getShort(entry + 26) & 0xFFFF), at = start + (1 * linked[partition + 13] * 512);
			System.arraycopy(linked, entry, linked, next, 32);
			System.arraycopy("GO      LNK".getBytes(StandardCharsets.US_ASCII), 0, linked, next, 11);
			l.putShort(next + 26, (short)(cluster + 1)).putInt(next + 28, lnk.length); // (a cluster of that program lends its place)
			System.arraycopy(lnk, 0, linked, at, lnk.length);
			Files.write(game.toPath(), vhdOfBlocks(windows, linked, 4, base.getPath(), ".\\base.vhd"));
			String menu = "C:\\MAKER\\SP2\\GO.LNK";
			assertTrue(org.dbgl.util.Win9xStart.isDos(game, menu));
			org.dbgl.util.Win9xStart.setDosMode(game, true);
			org.dbgl.util.Win9xStart.writeFloppy(game, menu, "de", org.dbgl.util.Win9xStart.texts("de"));
			floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
			files.clear();
			for (org.dbgl.util.FloppyImage.Entry e: floppy.files())
				files.put(e.path(), floppy.read(e));
			String inPif = new String(files.get("DBGLDOS.PIF"), StandardCharsets.ISO_8859_1);
			assertTrue(inPif.startsWith("C:\\MAKER\\SP2\\DOSGAME.EXE\0", 0x24) && inPif.startsWith("/x 1\0", 0xA5));
			assertTrue(inPif, inPif.startsWith("GO (MS-DOS)", 2));
			org.dbgl.util.Win9xStart.writeFloppy(game, menu, "de", org.dbgl.util.Win9xStart.texts("de"), "B\u00e4r & Fu\u00df", false);
			floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
			for (org.dbgl.util.FloppyImage.Entry e: floppy.files())
				if (e.path().equals("DBGLDOS.PIF"))
					assertTrue(new String(floppy.read(e), StandardCharsets.ISO_8859_1).startsWith("Bar & Fuss (MS-DOS)", 2));
			org.dbgl.util.Win9xStart.setDosMode(game, false);
			org.dbgl.util.Win9xStart.writeFloppy(game, menu, "de", org.dbgl.util.Win9xStart.texts("de"));
			floppy = org.dbgl.util.FloppyImage.open(org.dbgl.util.Win9xStart.floppyOf(game));
			files.clear();
			for (org.dbgl.util.FloppyImage.Entry e: floppy.files())
				files.put(e.path(), floppy.read(e));
			script = new String(files.get("DBGLRUN.VBS"), "windows-1252");
			assertTrue(script, script.contains("f.CopyFile \"" + menu + "\", d & \"\\\", False\r\n") && !script.contains(".Run "));
			assertTrue(new String(files.get("DBGLDOS.BAT"), StandardCharsets.ISO_8859_1).contains("start " + menu));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
	}

	/** alpha 59: CD images of the Mac (.toast, .cdr) are taken wherever an .iso is, and listed by the windows to choose a file */
	@Test
	public void testToastImages() throws Exception {
		for (String name: List.of("Game.toast", "GAME.TOAST", "game.cdr")) {
			assertTrue(org.dbgl.util.FilesUtils.isCdImageFile(name));
			assertTrue(org.dbgl.util.FilesUtils.isMountableCdImage(name));
			assertTrue(org.dbgl.util.FilesUtils.isDiskImage(name));
		}
		assertTrue(List.of(org.dbgl.util.FilesUtils.CDI_FILTER.split(";")).containsAll(List.of("*.iso", "*.toast", "*.TOAST", "*.cdr", "*.CDR")));
		File dir = Files.createTempDirectory("dbgltoast").toFile();
		try {
			assertFalse(org.dbgl.util.UnlinkedGames.looksLikeOneGame(dir));
			for (int i = 1; i <= 2; i++)
				Files.write(new File(dir, "GAME_CD" + i + ".toast").toPath(), new byte[1]);
			assertTrue(org.dbgl.util.UnlinkedGames.looksLikeOneGame(dir));
			assertEquals(2, org.dbgl.util.FilesUtils.findImageSeries(new File(dir, "GAME_CD1.toast")).size());
			String inside = new File(dir, "GAME_CD1.toast").getPath() + File.separator + "GO.EXE";
			assertEquals(new File(dir, "GAME_CD1.toast"), org.dbgl.util.FilesUtils.determineMainFile(new File(inside)));
		} finally {
			org.apache.commons.io.FileUtils.deleteQuietly(dir);
		}
		// whether a profile has a CD: by its mounts and by lines of the user, an empty drive is none
		java.lang.reflect.Method hasCd = org.dbgl.util.Win9xStart.class.getDeclaredMethod("hasCd", List.class, String.class);
		hasCd.setAccessible(true);
		for (String cd: List.of("imgmount d \"game.toast\" -t iso", "mount d \"cd\" -t cdrom", "imgmount d \"game.iso\" -t iso -ide 2m"))
			assertEquals(cd, true, hasCd.invoke(null, List.of(org.dbgl.model.factory.MountFactory.create(cd)), ""));
		// as DBGL writes them itself for a game on a Windows 95/98: without -t, but for those DOSBox-X does not know by their ending
		for (String cd: List.of("my game.iso", "game.cue", "game.CHD", "game.toast", "game.cdr")) {
			org.dbgl.model.conf.Autoexec own = new org.dbgl.model.conf.Autoexec();
			own.load(org.dbgl.util.Win9xSetup.profileLines("game.vhd", List.of(cd, "second.iso")), null, null);
			assertEquals(cd, true, hasCd.invoke(null, own.getMountingpoints(), ""));
			assertEquals(cd, cd.matches(".*(toast|cdr)"), own.toString(false, null).contains("-t iso"));
		}
		org.dbgl.model.conf.Autoexec noCd = new org.dbgl.model.conf.Autoexec();
		noCd.load(org.dbgl.util.Win9xSetup.profileLines("game.iso.vhd", (String)null), null, null);
		assertEquals(false, hasCd.invoke(null, noCd.getMountingpoints(), ""));
		for (String none: List.of("mount c \"game\"", "imgmount c \"game.vhd\" -t hdd", "imgmount a \"game.img\" -t floppy"))
			assertEquals(none, false, hasCd.invoke(null, List.of(org.dbgl.model.factory.MountFactory.create(none)), ""));
		assertEquals(true, hasCd.invoke(null, List.of(), "echo on\nimgmount d x.iso -t iso"));
		assertEquals(false, hasCd.invoke(null, List.of(), "imgmount d empty -t iso -ide 2m\nrem imgmount d x.iso -t iso"));
	}

	/** alpha 60: the solutions for sound, a game without a sound card, a game in a disk image */
	@Test
	public void testSoundSolutions() throws Exception {
		java.lang.reflect.Method toSet = org.dbgl.util.GameHints.class.getDeclaredMethod("toSet", org.dbgl.util.ProfileChecks.Problem.class, Configuration.class, Configuration.class, boolean.class, boolean.class, boolean.class);
		toSet.setAccessible(true);
		Configuration version = new Configuration(), silent = new Configuration(), oldCard = new Configuration();
		for (String[] v: new String[][] {{"midi", "mpu401", "intelligent"}, {"midi", "mididevice", "port"}, {"sblaster", "sbtype", "sb16"}, {"sblaster", "oplmode", "auto"}, {"gus", "gus", "off"}})
			version.setValue(v[0], v[1], v[2]);
		for (String[] v: new String[][] {{"midi", "mpu401", "none"}, {"midi", "mididevice", "none"}, {"sblaster", "sbtype", "none"}, {"sblaster", "oplmode", "none"}, {"gus", "gus", "off"}})
			silent.setValue(v[0], v[1], v[2]);
		for (String[] v: new String[][] {{"midi", "mpu401", "intelligent"}, {"midi", "mididevice", "auto"}, {"sblaster", "sbtype", "sbpro2"}, {"sblaster", "oplmode", "none"}, {"gus", "gus", "off"}})
			oldCard.setValue(v[0], v[1], v[2]);
		java.util.function.BiFunction<String[], Object[], String> set = (what, with) -> {
			org.dbgl.util.GameHints.Sound s = new org.dbgl.util.GameHints.Sound("X.CFG", what[0], what.length > 1 ? Integer.valueOf(what[1], 16): null, null, null, null, null, null, what.length > 2);
			Configuration conf = (Configuration)with[0];
			StringBuilder sb = new StringBuilder();
			for (org.dbgl.util.ProfileChecks.Problem pr: org.dbgl.util.GameHints.soundProblems(List.of(s), conf, true))
				try {
					for (Object v: (List<?>)toSet.invoke(null, pr, version, conf, true, with[1], with[2]))
						sb.append(sb.isEmpty() ? "": ", ").append(String.join(" ", (String[])v));
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
			return sb.toString();
		};
		assertEquals("midi mpu401 intelligent, midi mididevice port", set.apply(new String[] {"midi"}, new Object[] {silent, false, false})); // both were off
		assertEquals("sblaster sbtype sb16", set.apply(new String[] {"sb"}, new Object[] {silent, false, false}));
		assertEquals("sblaster oplmode opl2", set.apply(new String[] {"adlib"}, new Object[] {silent, false, false}));
		assertEquals("sblaster oplmode auto", set.apply(new String[] {"adlib"}, new Object[] {oldCard, false, false}));
		assertEquals("gus gus on", set.apply(new String[] {"gus"}, new Object[] {silent, false, false})); // as this version writes it
		version.setValue("gus", "gus", "false");
		assertEquals("gus gus true", set.apply(new String[] {"gus"}, new Object[] {silent, false, false}));
		version.setValue("midi", "mididevice", "none");
		assertEquals("midi mpu401 intelligent, midi mididevice auto", set.apply(new String[] {"midi"}, new Object[] {silent, false, false}));
		version.setValue("sdl", "fullscreen_mode", "standard"); // DOSBox Staging 0.83 has no "auto" there
		assertEquals("midi mpu401 intelligent, midi mididevice port", set.apply(new String[] {"midi"}, new Object[] {silent, false, false}));
		assertEquals("a=1\n  b=2\nc", org.dbgl.util.GameHints.withoutBlankLines("\r\n\n  \t\na=1\r\n\r\n  b=2\r \rc"));
		assertEquals("", org.dbgl.util.GameHints.withoutBlankLines(" \n\n"));
		Configuration ess = new Configuration();
		ess.setValue("sblaster", "sbtype", "ess"); // a card like the Sound Blaster Pro
		assertEquals("sblaster sbtype sb16", set.apply(new String[] {"sb", "220", "16"}, new Object[] {ess, false, false}));
		assertEquals("sblaster sbtype sb16", set.apply(new String[] {"sb", "220", "16"}, new Object[] {oldCard, false, false}));
		assertEquals("", set.apply(new String[] {"midi", "300"}, new Object[] {oldCard, false, false})); // only DOSBox-X can move it
		assertEquals("midi mpubase 300", set.apply(new String[] {"midi", "300"}, new Object[] {oldCard, true, false}));
		assertEquals("", set.apply(new String[] {"mt32"}, new Object[] {oldCard, false, false})); // no ROMs
		assertEquals("midi mididevice mt32", set.apply(new String[] {"mt32"}, new Object[] {oldCard, false, true}));

		File dir = Files.createTempDirectory("dbgl-image").toFile(), game = new File(dir, "disk/GAMES/DOOM"), other = new File(dir, "disk/RIVA");
		assertTrue(game.mkdirs() && new File(other, "DATA").mkdirs());
		File main = new File(game, "DOOM.EXE");
		Files.writeString(main.toPath(), "MZ");
		// nothing chosen: only with both off, and when no other file of the game says otherwise
		java.util.function.Function<File, String> told = f -> org.dbgl.util.GameHints.soundProblems(org.dbgl.util.GameHints.soundOf(f), oldCard, true).stream().map(p -> p.key() + Arrays.toString(p.args()))
			.collect(java.util.stream.Collectors.joining(", "));
		Files.writeString(new File(game, "DEFAULT.CFG").toPath(), "snd_musicdevice\t\t0\nsnd_sfxdevice\t\t0\n");
		assertEquals("gamenosound[DEFAULT.CFG]", told.apply(main));
		Files.writeString(new File(game, "DEFAULT.CFG").toPath(), "snd_musicdevice\t\t0\nsnd_sfxdevice\t\t3\n");
		assertEquals("", told.apply(main));
		Files.writeString(new File(other, "RIVA.EXE").toPath(), "MZ");
		Files.writeString(new File(other, "DATA/HMISET.CFG").toPath(), "[DIGITAL]\nDeviceID = -1\n[MIDI]\nDeviceID = 0xffffffff\n");
		assertEquals("gamenosound[DATA" + File.separator + "HMISET.CFG]", told.apply(new File(other, "RIVA.EXE")));
		Files.writeString(new File(other, "DATA/HMISET.CFG").toPath(), "[DIGITAL]\nDeviceID = 0xe016\nDevicePort = 0x220\nDeviceIRQ = 5\n[MIDI]\nDeviceID = -1\n");
		assertEquals("soundcardtype[DATA" + File.separator + "HMISET.CFG, Sound Blaster 16, [sblaster] sbtype = sbpro2]", told.apply(new File(other, "RIVA.EXE")));

		// the same games in a disk image
		File image = new File(dir, "GAMES.IMG");
		org.dbgl.util.Win9xExchange.create(new File(dir, "disk"), image);
		assertEquals("sb", org.dbgl.util.GameHints.soundOf(new File(image, "GAMES\\DOOM\\DOOM.EXE")).stream().map(s -> (s.device() + " " + s.blaster()).trim()).collect(java.util.stream.Collectors.joining(", ")));
		assertEquals("sb A220 I5", org.dbgl.util.GameHints.soundOf(new File(image, "RIVA" + File.separator + "RIVA.EXE")).stream().map(s -> (s.device() + " " + s.blaster()).trim()).collect(java.util.stream.Collectors.joining(", ")));
		assertEquals(0, org.dbgl.util.GameHints.soundOf(new File(image, "NOTHERE" + File.separator + "X.EXE")).size());
		org.dbgl.model.conf.Autoexec boot = new org.dbgl.model.conf.Autoexec();
		boot.load(List.of("imgmount c \"" + image.getPath() + "\" -t hdd", "c:", "cd \\RIVA", "RIVA.EXE"), null, null);
		java.lang.reflect.Method imageMain = org.dbgl.util.ProfileChecks.class.getDeclaredMethod("imageMain", org.dbgl.model.conf.Autoexec.class);
		imageMain.setAccessible(true);
		assertEquals(true, boot.isDos());
		assertEquals(1, org.dbgl.util.GameHints.soundOf((File)imageMain.invoke(null, boot)).size());
	}

	/** alpha 60: which game a profile of ScummVM starts */
	@Test
	public void testScummvmChecks() throws Exception {
		File dir = Files.createTempDirectory("dbgl-scummvm").toFile(), games = new File(dir, "games"), ini = new File(dir, "scummvm.ini");
		assertTrue(games.mkdir());
		StringBuilder text = new StringBuilder("[scummvm]\nversioninfo=2026.4.0\n\n");
		String[][] list = {{"queen", "queen", "Flight of the Amazon Queen (Floppy/DOS/German)"}, {"dreamweb-de", "dreamweb", "DreamWeb (CD/DOS/German)"}, {"ecoquest2-de", "ecoquest2", "EcoQuest II: Lost Secret of the Rainforest (Floppy/DOS/German)"},
			{"monkey", "monkey", "The Secret of Monkey Island (CD/DOS/English)"}, {"monkey-1", "monkey", "Mein Monkey auf Deutsch"}, {"sword1", "sword1", "Broken Sword: The Shadow of the Templars (DOS/German)"}};
		for (String[] g: list)
			text.append("[" + g[0] + "]\ngameid=" + g[1] + "\ndescription=" + g[2] + "\npath=" + (g[0].equals("sword1") ? new File(dir, "gone"): games).getPath() + "\n\n");
		Files.writeString(ini.toPath(), text);
		List<org.dbgl.util.Scummvm.Game> known = org.dbgl.util.Scummvm.readIni(ini);
		String[][] profiles = {
			{"DreamWeb", "queen", "scummvmother[Flight of the Amazon Queen (Floppy/DOS/German), queen, dreamweb-de]"},
			{"Flight of the Amazon Queen", "queen", ""},
			{"EcoQuest: The Search for Cetus", "ecoquest2-de", "scummvmsame[EcoQuest II: Lost Secret of the Rainforest (Floppy/DOS/German), ecoquest2-de, EcoQuest II: Lost Secret of the Rainforest]"},
			{"EcoQuest II: Lost Secret of the Rainforest", "ecoquest2-de", ""},
			{"The Secret of Monkey Island", "monkey-1", ""}, // the same game, named by the user
			{"The Secret of Monkey Island (CD)", "monkey", ""},
			{"Baphomets Fluch", "sword1", "scummvmpath[Broken Sword: The Shadow of the Templars (DOS/German), " + new File(dir, "gone").getPath() + "]"}, // another language: not told for its title
			{"Loom", "loom-fm", "scummvmnotarget[loom-fm, " + ini.getPath() + "]"}};
		Class<?> checks = Class.forName("org.dbgl.util.ScummvmChecks"), entry = Class.forName("org.dbgl.util.ScummvmChecks$Entry");
		java.lang.reflect.Constructor<?> make = entry.getDeclaredConstructor(String.class, String.class, File.class, List.class);
		make.setAccessible(true);
		List<Object> all = new java.util.ArrayList<>();
		for (String[] p: profiles)
			all.add(make.newInstance(p[0], p[1], ini, known));
		java.lang.reflect.Method check = checks.getDeclaredMethod("check", entry, List.class);
		check.setAccessible(true);
		for (int i = 0; i < profiles.length; i++) {
			StringBuilder told = new StringBuilder();
			for (Object o: (List<?>)check.invoke(null, all.get(i), all))
				told.append(((org.dbgl.util.ProfileChecks.Problem)o).key()).append(Arrays.toString(((org.dbgl.util.ProfileChecks.Problem)o).args()));
			assertEquals(profiles[i][0], profiles[i][2], told.toString());
		}
	}

	/** alpha 60: a solution does not write what the DOSBox version has anyway */
	@Test
	public void testSolutionLeavesOutDefaults() {
		Configuration ofVersion = new Configuration();
		ofVersion.setValue("sblaster", "irq", "7");
		ofVersion.setValue("sblaster", "dma", "1");
		ofVersion.setValue("dosbox", "memsize", "16");
		org.dbgl.util.ProfileFindings.ConfText t = org.dbgl.util.ProfileFindings.ConfText.of("[cpu]\ncycles=5000\n\n[sblaster]\nirq=3\nirq=5\n\n[autoexec]\nexit\n");
		t.setRaw("sblaster", "irq", "7");
		t.dropDefaults(ofVersion);
		assertEquals("[cpu]\ncycles=5000\n\n[autoexec]\nexit\n", t.text());
		// another value is written, a setting the version does not list too, and a line nobody asked to change stays
		t = org.dbgl.util.ProfileFindings.ConfText.of("[dosbox]\nmemsize=16\n\n[sblaster]\nirq=5\n\n[autoexec]\nexit\n");
		t.setRaw("sblaster", "irq", "10");
		t.setRaw("sblaster", "dma", "1");
		t.setRaw("sblaster", "hdma", "5");
		t.dropDefaults(ofVersion);
		assertEquals("[dosbox]\nmemsize=16\n\n[sblaster]\nirq=10\nhdma=5\n\n[autoexec]\nexit\n", t.text());
	}

	/** alpha 60: a mount line replaced in a file of either charset, the other lines as they were */
	@Test
	public void testMountLineReplaced() {
		String line = "imgmount d \"CDs S\u00FCd/game.iso\" -t iso";
		for (java.nio.charset.Charset cs: List.of(StandardCharsets.UTF_8, StandardCharsets.ISO_8859_1)) {
			String raw = new String(("[autoexec]\n@" + line + "\necho \u00FC\n").getBytes(cs), StandardCharsets.ISO_8859_1);
			org.dbgl.util.ProfileFindings.ConfText t = org.dbgl.util.ProfileFindings.ConfText.of(raw, cs);
			assertFalse(t.replaceMountLine(line.replace("game", "other"), "x"));
			String mount;
			try {
				mount = org.dbgl.model.factory.MountFactory.create(line).toString();
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			assertTrue(t.replaceMountLine(mount, line.replace(".iso\"", ".cue\"")));
			assertEquals("[autoexec]\n@" + line.replace(".iso\"", ".cue\"") + "\necho \u00FC\n", new String(t.text().getBytes(StandardCharsets.ISO_8859_1), cs));
		}
	}

	/** alpha 60: more files of games about sound, with their contents as the setup of the games writes them */
	@Test
	public void testSoundFormats() throws Exception {
		File dir = Files.createTempDirectory("dbgl-formats").toFile();
		File main = new File(dir, "GAME.EXE");
		String ssi = "3003ffffffffffff69002002070001000100660001006d7433326d70752e61647600000073626469672e6164760000000000030003000600020000";
		String[][] files = {
			{"DESCENT.CFG", "DigiDeviceID=0xe016\nDigiPort=0x220\nDigiIrq=7\nDigiDma=1\nMidiDeviceID=0xa001\nMidiPort=0x330\n", "midi A330, sb A220 I7 D1 (16)"},
			{"HMISET.CFG", "[DIGITAL]\nDeviceIRQ = 7\nDeviceDMA = 1\nDevicePort = 0x220\nDeviceID = 0xe001\n[MIDI]\nDeviceName = Sound Blaster 16\nDevicePort = 0x388\nDeviceID = 0xa009\n", "adlib, sb A220 I7 D1"},
			{"CONFIG.INI", "SoundCard=0xe016\nSoundPort=0x220\nSoundIRQ=7\nSoundDMA=1\nMusicCard=0xa001\nMusicPort=0x330\n", "midi A330, sb A220 I7 D1 (16)"},
			{"CONQUER.INI", "[Sound]\nName=119\nCard=e017\nPort=220\nIRQ=7\nDMA=5\n", "sb A220 I7 H5 (16)"},
			{"CONFIG", "sound=E016\nmusic=A001\nsoundio=220\nmusicio=330\ndma=1\nirq=7\n#MUSIC_DISABLED\n", "sb A220 I7 D1 (16), midi A330"},
			{"RESOURCE.CFG", "soundDrv  = ADL.DRV\n[SoundFX]\nDriver#=E015\nDMA=1\nIRQ=7\nPortAddress=220\n[Music]\nDriver#=A001\nPortAddress=330\n", "midi A330, sb A220 I7 D1 (16)"},
			{"DUKE3D.CFG", "[Sound Setup]\nFXDevice = 6\nMusicDevice = 4\nMidiPort = 0x330\nBlasterInterrupt = 7\n", "sb, midi A330"},
			{"DUKE3D.CFG", "[Sound Setup]\nFXDevice = 13\nMusicDevice = 13\nMidiPort = 0x330\n", "none"},
			{"SW.CFG", "[Sound Setup]\nFXDevice = 6\nMusicDevice = 13\n", "sb"}, // music from the CD
			{"SW.CFG", "[Sound Setup]\nFXDevice = 13\nMusicDevice = 4\nMidiPort = 0x330\n", "midi A330"},
			{"SETUP.CFG", "[Sound Setup]\nFXDevice = 0\nMusicDevice = 0\n", "adlib, sb"},
			{"COTS.INI", "[midi]\nport=816\ndriver=D:\\AUDIO\\MT32.MDV\n[digital]\nHDMA=5\nDMA=1\nIRQ=7\nport=544\ndriver=D:\\AUDIO\\SB16.SDV\n", "sb A220 I7 D1 H5 (16), midi A330"},
			{"SC2000.CFG", "[Musik]\nMUSICNAME=MPU-401 General MIDI\nMUSICADDRESS=*\n[Sound Effekte]\nSFXDRIVER=A32SBPDG.DLL\nSFXADDRESS=220\nSFXIRQ=7\nSFXDMA=1\n", "midi, sb A220 I7 D1"},
			{"LEGEND.INI", "MUSIC=MPU401.MDI GM\nSOUND=SB16.DIG\n", "midi, sb (16)"},
			{"SNDSETUP.INF", "SOUNDFX = SB16 220 7 1\nMUSIC = GENERAL 330 0 0\n", "sb A220 I7 D1 (16), midi A330"},
			{"U7.CFG", "R\n220 7 1\n", "sb A220 I7 D1"},
			{"UW.CFG", "6 -1 -1 -1 sound\n2 7 220 1 speech\n", "sb A220 I7 D1"},
			{"GAME.CFG", "[WAVEDRV]\nSBWAVE 220 07 1\n", "sb A220 I7 D1"},
			{"ARMADA.CFG", "=data.tre\n-mg330\n-ds271\n", "midi A330, sb A220 I7 D1"},
			{"SOUND.ROT", "; 8  -  General Midi\nMusicMode          8\nMidiAddress        $330\n", "midi A330"},
			{"SOUND.CFG", ssi, "midi A330, sb A220 I7 D1"},
			{"SNDSTUP.DAT", "4d5433324d50552e4144560000003003ffffffffffff5342504449472e414456000000002002070001 00ffff".replace(" ", ""), "midi A330, sb A220 I7 D1"},
			{"SOUND.CFG", "2002070001 00ffff0000000000000000000000000000000003 00736231362e6469670000000000003003ffffffffffff000000000000000000000000000000000800 6d70753430312e6d64690000000001 00".replace(" ", ""),
				"sb A220 I7 D1 (16), midi A330"},
			{"SOUND.CFG", "16e02002070101a0300313000500", "sb A220 I7 D1 (16), midi A330"},
			{"SOUND.CFG", "16e02002070100002002", "sb A220 I7 D1 (16)"},
			{"SOUND.CFG", "18e0200207000500000000000000", "sb A220 I7 H5 (16)"},
			{"SOUND.CFG", "000020020700010003003003080000000000", "sb A220 I7 D1, midi A330"},
			{"SOUND.CFG", "0200ffffffffffff0200ffff080000000000", "gus"},
			{"SOUND.CFG", "cdcdcdcd20020700000000000000000000000000", "sb A220 I7"},
			{"SOUND.CFG", "4755532e53445200000000000000", "gus"},
			{"SOUND.CFG", "00000000000000000000000000000000000000ff", ""},
			{"GAME.INI", "[Sound]\nCard=5\nPort=80\nIRQ=7\n[Music]\nname=x\n", ""}};
		for (String[] f: files) {
			File file = new File(dir, f[0]);
			byte[] bytes = f[1].matches("(?:[0-9a-f]{2})+") ? java.util.HexFormat.of().parseHex(f[1]): f[1].getBytes(StandardCharsets.ISO_8859_1);
			Files.write(file.toPath(), bytes);
			assertEquals(f[0] + ' ' + f[1], f[2], org.dbgl.util.GameHints.soundOf(main).stream().map(s -> (s.device() + " " + s.blaster()).trim() + (s.sb16() ? " (16)": "")).distinct()
				.collect(java.util.stream.Collectors.joining(", ")));
			Files.delete(file.toPath());
		}
		File bat = new File(dir, "GO.BAT");
		Files.writeString(bat.toPath(), "@gmain >nul: /iirq7  /idma1 /iio$220\r\n@A -sa:220 -si:7 -sd:1 -ma:330 -mq:2 -md:1 -ssbdig.adv -mgenmidi.adv\r\n");
		assertEquals("sb A220 I7 D1, sb A220 I7 D1, midi A330",
			org.dbgl.util.GameHints.soundOf(bat).stream().map(s -> (s.device() + " " + s.blaster()).trim()).collect(java.util.stream.Collectors.joining(", ")));
	}

	/** alpha 60: General MIDI, AdLib, the port of the MPU-401; the files in an overlay before those of the game; the export */
	@Test
	public void testSoundMidiOverlayExport() throws Exception {
		java.util.function.BiFunction<org.dbgl.util.GameHints.Sound, String, String> told = (s, c) -> {
			Configuration conf = new Configuration();
			for (String l: c.split("\n")) {
				String[] kv = l.split("[ =]", 3);
				conf.setValue(kv[0], kv[1], kv[2]);
			}
			return org.dbgl.util.GameHints.soundProblems(List.of(s), conf, true).stream().map(p -> p.key() + Arrays.toString(p.args())).collect(java.util.stream.Collectors.joining(" | "));
		};
		org.dbgl.util.GameHints.Sound midi = org.dbgl.util.GameHints.milesIni("MDI.INI", "DRIVER MPU401.MDI\nIO_ADDR 330h\nIRQ -1\n"), at300 = org.dbgl.util.GameHints.milesIni("MDI.INI", "DRIVER MPU401.MDI\nIO_ADDR 300h\n"),
				fm = org.dbgl.util.GameHints.milesIni("MDI.INI", "DRIVER ADLIB.MDI\nIO_ADDR 388h\n"), mt32 = org.dbgl.util.GameHints.milesIni("MDI.INI", "DRIVER MT32MPU.MDI\nIO_ADDR 330h\n");
		String on = "midi mpu401=intelligent\nmidi mididevice=auto";
		assertEquals("", told.apply(midi, on));
		assertEquals("", told.apply(midi, on + "\nmidi mpubase=0"));
		assertEquals("sounddeviceoff[MDI.INI, General MIDI (MPU-401), [midi] mpu401 = none]", told.apply(midi, "midi mpu401=none\nmidi mididevice=none"));
		assertEquals("sounddeviceoff[MDI.INI, General MIDI, [midi] mididevice = none]", told.apply(midi, "midi mpu401=uart\nmidi mididevice=none"));
		assertEquals("sounddeviceoff[MDI.INI, Roland MT-32 (MPU-401), [midi] mpu401 = none]", told.apply(mt32, "midi mpu401=none\nmidi mididevice=mt32"));
		assertEquals("gamewantsmt32[MDI.INI, [midi] mididevice = auto]", told.apply(mt32, on));
		assertEquals("gamemidiport[MDI.INI, 300, 330]", told.apply(at300, on));
		assertEquals("", told.apply(at300, on + "\nmidi mpubase=300"));
		assertEquals("", told.apply(midi, "cpu core=auto")); // a version without these settings
		assertEquals("", told.apply(fm, "sblaster sbtype=sb16\nsblaster oplmode=auto"));
		assertEquals("", told.apply(fm, "sblaster sbtype=none\nsblaster oplmode=opl2")); // the AdLib alone
		assertEquals("sounddeviceoff[MDI.INI, AdLib (OPL), [sblaster] oplmode = none]", told.apply(fm, "sblaster sbtype=sb16\nsblaster oplmode=none"));
		assertEquals("sounddeviceoff[MDI.INI, AdLib (OPL), [sblaster] sbtype = none, oplmode = auto]", told.apply(fm, "sblaster sbtype=none\nsblaster oplmode=auto"));
		assertEquals(Integer.valueOf(0x330), org.dbgl.util.GameHints.doomMusic("DEFAULT.CFG", "snd_musicdevice\t\t8\nsnd_mport\t\t816\n").port());
		assertEquals("adlib", org.dbgl.util.GameHints.doomMusic("DEFAULT.CFG", "snd_musicdevice\t\t3\n").device());
		assertNull(org.dbgl.util.GameHints.doomMusic("DEFAULT.CFG", "snd_musicdevice 0\n"));

		File dir = Files.createTempDirectory("dbgl-sound").toFile();
		File game = new File(dir, "C/GAME"), over = new File(dir, "OVER");
		assertTrue(new File(game, "SOUND").mkdirs());
		assertTrue(new File(over, "GAME/sound").mkdirs());
		File main = new File(game, "GAME.EXE");
		Files.writeString(main.toPath(), "MZ");
		Files.writeString(new File(game, "SOUND/DIG.INI").toPath(), "DRIVER SBPRO2.DIG\nIRQ 7\n");
		Files.writeString(new File(game, "GAME.CFG").toPath(), "[Video]\nmode=3\n[Musik]\nMidiCard=0xa001\nPlayer=somebody\n");
		Files.write(new File(game, "SOUND.SET").toPath(), new byte[] {1, 0, 32, 2, 'S', 'B'});
		Files.writeString(new File(game, "README.TXT").toPath(), "sound blaster needed");
		List<org.dbgl.model.conf.mount.Mount> mounts = List.of(org.dbgl.model.factory.MountFactory.create("mount C \"" + new File(dir, "C").getPath() + "\""),
			org.dbgl.model.factory.MountFactory.create("mount C \"" + over.getPath() + "\" -t overlay"));
		List<File> layers = org.dbgl.util.GameHints.overlaysOf(main, mounts);
		assertEquals(List.of(new File(over, "GAME").getCanonicalFile()), layers.stream().map(f -> f.toPath().toFile()).map(f -> {
			try {
				return f.getCanonicalFile(); // Windows on GitHub: the temporary folder has a short name (RUNNER~1)
			} catch (java.io.IOException e) {
				return f;
			}
		}).toList());
		try { // the same folder under two names: the mount by a link (as with a short name on Windows), the game by its own, and the other way round
			File link = new File(dir, "LINK");
			Files.createSymbolicLink(link.toPath(), new File(dir, "C").toPath());
			assertEquals(1, org.dbgl.util.GameHints.overlaysOf(main, List.of(org.dbgl.model.factory.MountFactory.create("mount C \"" + link.getPath() + "\""), mounts.get(1))).size());
			assertEquals(1, org.dbgl.util.GameHints.overlaysOf(new File(link, "GAME/GAME.EXE"), mounts).size());
			// a game folder that is a link itself and leads out of the mounted one
			Files.createDirectories(new File(dir, "ELSEWHERE").toPath());
			Files.createSymbolicLink(new File(dir, "C/GAME2").toPath(), new File(dir, "ELSEWHERE").toPath());
			assertEquals("GAME2", org.dbgl.util.GameHints.overlaysOf(new File(dir, "C/GAME2/GAME.EXE"), mounts).get(0).getName());
		} catch (java.io.IOException | UnsupportedOperationException e) {
			// Windows without the right to make links
		}
		assertEquals("I7", org.dbgl.util.GameHints.soundOf(main, layers).get(0).blaster()); // nothing in the overlay yet
		Files.writeString(new File(over, "GAME/sound/dig.ini").toPath(), "DRIVER SBPRO2.DIG\nIRQ 5\n");
		assertEquals(1, org.dbgl.util.GameHints.soundOf(main, layers).size());
		assertEquals("I5", org.dbgl.util.GameHints.soundOf(main, layers).get(0).blaster());
		assertEquals("I7", org.dbgl.util.GameHints.soundOf(main).get(0).blaster());

		java.lang.reflect.Method m = org.dbgl.util.CheckExport.class.getDeclaredMethod("soundFiles", File.class, List.class);
		m.setAccessible(true);
		String out = ((String)m.invoke(null, main, layers)).replace('\\', '/');
		assertTrue(out, out.contains("sound understood: SOUND/DIG.INI = sb I5\n"));
		assertTrue(out, out.contains("sound file: GAME.CFG (55)\n  [Musik]\n  MidiCard=0xa001\n"));
		assertTrue(out, out.contains("sound file: SOUND.SET (6)\n  hex 01 00 20 02 53 42\n  text |.. .SB|\n"));
		assertFalse(out, out.contains("Player") || out.contains("README") || out.contains(dir.getName()));
		m = org.dbgl.util.CheckExport.class.getDeclaredMethod("decode", byte[].class);
		m.setAccessible(true);
		assertEquals("w\u00E4hlen", m.invoke(null, (Object)"w\u00E4hlen".getBytes(StandardCharsets.UTF_8)));
		assertEquals("w\u00E4hlen", m.invoke(null, (Object)"w\u00E4hlen".getBytes(StandardCharsets.ISO_8859_1)));
	}

	/** alpha 60: the tooltip of a DOSBox setting: its name first, the values in it recognised, wrapped lines put together */
	@Test
	public void testSettingTip() {
		org.dbgl.gui.SettingTip tip = new org.dbgl.gui.SettingTip("cpu", "core", "Core type", "What it does.", "Default: auto");
		assertEquals("core   [cpu]   Core type\n\nWhat it does.\n\nDefault: auto", tip.plain());
		assertEquals("core   [cpu]", new org.dbgl.gui.SettingTip("cpu", "core", null, "", null).plain());
		assertEquals("Video memory", org.dbgl.gui.SettingTip.english("&Video memory:", "Grafikspeicher", "vmemsize"));
		assertNull(org.dbgl.gui.SettingTip.english("Cycles", "Cycles", "cpu_cycles"));
		assertNull(org.dbgl.gui.SettingTip.english("Core", "Kern", "core"));
		assertNull(org.dbgl.gui.SettingTip.english("Wait on error", "Bei Fehler warten", "waitonerror"));

		// what is shown bold: the value; nothing when in doubt
		for (String[] v: new String[][] {{"auto: the best", "auto"}, {"'auto': the best", "'auto'"}, {"sb1, sb2: old", "sb1, sb2"}, {"-1: auto", "-1"}, {"<Wert>: eine Zahl", "<Wert>"},
				{"Coarse = 1, etwas gröber", "Coarse = 1"}, {"pse36=PSE with 36 bits", "pse36"}, {"none = don't", "none"}, {"std33.3   33.333MHz", "std33.3"},
				{"Hinweis: Neustart", ""}, {"Zum Beispiel: x", ""}, {"RAM in Megabyte.", ""}, {"for joystick 2", ""}, {"WP=WordPerfect", ""}})
			assertEquals(v[0], v[1], org.dbgl.gui.SettingTip.lines(v[0]).get(0).text().substring(0, org.dbgl.gui.SettingTip.lines(v[0]).get(0).bold()));

		assertEquals(List.of("One sentence that goes on in the next line.", "auto: a value, too", "off: none", "Possible values: auto, off."),
			org.dbgl.gui.SettingTip.lines("One sentence that goes on\nin the next line.\n  auto:  a value,\n         too\n  off:   none\nPossible values: auto, off.").stream()
				.map(org.dbgl.gui.SettingTip.Line::text).toList());
		// a word before a colon that only ends the sentence of the line above it
		assertEquals(0, org.dbgl.gui.SettingTip.lines("The backend to use ('opengl' by default). Possible\nvalues:\nauto: x").get(0).bold());
		// no text gets lost, in no language
		for (String language: List.of("de", "fr", "ru", "zh", "ar")) {
			java.util.ResourceBundle b = java.util.ResourceBundle.getBundle("i18n.MessagesBundle", java.util.Locale.of(language));
			for (String key: b.keySet())
				if (key.startsWith("dialog.template") && key.endsWith(".tooltip")) {
					String text = b.getString(key);
					assertEquals(language + ' ' + key, text.replaceAll("\\s+", ""),
						org.dbgl.gui.SettingTip.lines(text).stream().map(org.dbgl.gui.SettingTip.Line::text).collect(java.util.stream.Collectors.joining()).replaceAll("\\s+", ""));
				}
		}
	}

	/** the tooltips follow the DOSBox version chosen: its values, its name, its own explanation where DBGL's is about other values */
	@Test
	public void testSettingTipForVersion() {
		String trueOrFalse = "Set to \"true\" for EMS (=false: none), untrue";
		assertEquals("Set to \"on\" for EMS (=off: none), untrue", org.dbgl.gui.SettingTip.forVersion(trueOrFalse, List.of("on", "off"), "on", null, "DOSBox Staging"));
		assertEquals("without a list of values, the one it has tells", "Set to \"on\" for EMS (=off: none), untrue", org.dbgl.gui.SettingTip.forVersion(trueOrFalse, null, "off", null, "DOSBox Staging"));
		assertEquals(trueOrFalse, org.dbgl.gui.SettingTip.forVersion(trueOrFalse, List.of("true", "emsboard", "false"), "true", null, "DOSBox-X"));
		assertEquals("Switch 'true' for more, depending on the game\ntrue: x\nfalse: y", org.dbgl.gui.SettingTip.forVersion("Switch 'on' for more, depending on the game\non: x\noff: y", null, "false", null, "DOSBox"));
		String vsync = "Vertical sync:\nauto: sometimes\non: always\noff: never";
		assertEquals("a value this version does not have", "its own help", org.dbgl.gui.SettingTip.forVersion(vsync, List.of("off", "on", "force", "host"), "off", "its own help", "DOSBox-X"));
		assertEquals(vsync, org.dbgl.gui.SettingTip.forVersion(vsync, List.of("off", "on", "auto", "yield"), "off", "its own help", "DOSBox Staging"));
		assertEquals("no help there", vsync, org.dbgl.gui.SettingTip.forVersion(vsync, List.of("off", "on"), "off", null, "DOSBox"));
		assertEquals("not all values are known", vsync, org.dbgl.gui.SettingTip.forVersion(vsync, null, "off", "its own help", "DOSBox"));
		assertEquals("The title of DOSBox", org.dbgl.gui.SettingTip.forVersion("The title of DOSBox-X", null, "", null, "DOSBox Staging"));
		assertEquals("The title of DOSBox-X", org.dbgl.gui.SettingTip.forVersion("The title of DOSBox-X", null, "", null, "DOSBox-X"));
		assertNull(org.dbgl.gui.SettingTip.forVersion(null, null, "", null, "DOSBox"));
		assertNull(org.dbgl.gui.SettingTip.staging083Text("output"));
		// the texts for Staging 0.83 explain the values it has, in every language
		java.util.Map<String, List<String>> values = java.util.Map.of("vsync", List.of("off", "on", "fullscreen-only"), "presentation_mode", List.of("auto", "dos-rate", "host-rate"),
			"fullscreen_mode", List.of("standard", "forced-borderless"), "window_size", List.of("default", "small", "medium", "large"));
		for (String language: "en de ar da el es fi fr it ko nl pl pt-BR ru sk sl sv zh zh-TW".split(" ")) {
			java.util.ResourceBundle b = java.util.ResourceBundle.getBundle("i18n.MessagesBundle", java.util.Locale.forLanguageTag(language));
			values.forEach((item, all) -> {
				String explained = org.dbgl.gui.SettingTip.lines(b.getString(org.dbgl.gui.SettingTip.staging083Text(item))).stream().map(l -> l.text().substring(0, l.bold())).collect(java.util.stream.Collectors.joining(", "));
				for (String v: all)
					assertTrue(language + ' ' + item + ' ' + v + ": " + explained, List.of(explained.split(", ")).contains(v));
			});
		}
	}

	/** a shortcut as Windows 95/98 writes it: item list, link information with the path, folder and parameters */
	private static byte[] shortcutTo(String target, String parameters) {
		java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(512).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		b.putInt(0, 0x4C).putInt(0x14, 0x01 | 0x02 | 0x10 | 0x20).position(0x4C);
		b.putShort((short)4).putInt(0);
		b.putInt(0x1C + target.length() + 1).putInt(0x1C).putInt(1).putInt(0).putInt(0x1C).putInt(0).putInt(0x1C + target.length());
		b.put(target.getBytes(StandardCharsets.US_ASCII)).put((byte)0);
		for (String s: new String[] {target.substring(0, target.lastIndexOf('\\')), parameters})
			b.putShort((short)s.length()).put(s.getBytes(StandardCharsets.US_ASCII));
		return Arrays.copyOf(b.array(), b.position());
	}
}
